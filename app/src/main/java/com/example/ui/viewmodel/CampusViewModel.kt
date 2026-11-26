package com.example.ui.viewmodel

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.alarms.AlarmScheduler
import com.example.data.firebase.Agent1Output
import com.example.data.firebase.Agent2Output
import com.example.data.firebase.Agent3Output
import com.example.data.firebase.AgentPipelineRepository
import com.example.data.firebase.CampusRepository
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.local.AppPreferencesStore
import com.example.data.local.CampusDatabase
import com.example.data.local.LocalAlarmEntity
import com.example.data.local.LocalLandmarkEntity
import com.example.data.local.PendingIncidentDraftEntity
import com.example.data.model.CampusDataset
import com.example.data.model.CampusNotification
import com.example.data.model.EvidenceAttachment
import com.example.data.model.Incident
import com.example.data.model.IncidentStatus
import com.example.data.model.LandmarkTag
import com.example.data.model.RoutePoint
import com.example.data.model.SafetyAlarm
import com.example.data.model.SharedRoute
import com.example.data.model.TimelineEvent
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.location.LocationIntelligenceManager
import com.example.notifications.CampusNotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AgentStepStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED
}

data class AgentPipelineUiState(
    val incidentId: String = "",
    val incidentCode: String = "",
    val agent1Status: AgentStepStatus = AgentStepStatus.PENDING,
    val agent1Output: Agent1Output? = null,
    val agent1Error: String? = null,
    val agent2Status: AgentStepStatus = AgentStepStatus.PENDING,
    val agent2Output: Agent2Output? = null,
    val agent2Error: String? = null,
    val agent3Status: AgentStepStatus = AgentStepStatus.PENDING,
    val agent3Output: Agent3Output? = null,
    val agent3Error: String? = null,
    val isFinished: Boolean = false
)

data class RouteTrackingState(
    val isTracking: Boolean = false,
    val routeName: String = "Evening Safety Walk",
    val shareCode: String = "SHIELD-${(1000..9999).random()}",
    val points: List<RoutePoint> = emptyList(),
    val totalDistanceMeters: Double = 0.0,
    val importedFriendRouteName: String? = null,
    val importedFriendPoints: List<RoutePoint> = emptyList()
)

class CampusViewModel(
    private val repository: CampusRepository,
    private val agentPipeline: AgentPipelineRepository,
    private val localDb: CampusDatabase,
    private val prefs: AppPreferencesStore,
    private val currentUserId: String,
    private val initialEmail: String,
    private val initialDisplayName: String
) : ViewModel() {

    companion object {
        private const val TAG = "CampusViewModel"
        private const val STOP_TIMEOUT_MS = 5000L
    }

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _agentState = MutableStateFlow(AgentPipelineUiState())
    val agentState: StateFlow<AgentPipelineUiState> = _agentState.asStateFlow()

    private val _routeState = MutableStateFlow(RouteTrackingState())
    val routeState: StateFlow<RouteTrackingState> = _routeState.asStateFlow()

    private val _selectedIncidentId = MutableStateFlow<String?>(null)
    val selectedIncidentId: StateFlow<String?> = _selectedIncidentId.asStateFlow()

    val themeMode: StateFlow<String> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "system")

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val privateInfoState: StateFlow<UiState<UserPrivateInfo?>> = repository.observePrivateInfo(currentUserId)
        .map<UserPrivateInfo?, UiState<UserPrivateInfo?>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing private info", root)
            emit(UiState.Error(root.message ?: "Failed to load account settings"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val incidentsState: StateFlow<UiState<List<Incident>>> = repository.observeCampusIncidents()
        .map<List<Incident>, UiState<List<Incident>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing incidents", root)
            emit(UiState.Error(root.message ?: "Failed to observe incidents"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<CampusNotification>>> = repository.observeCampusNotifications()
        .map<List<CampusNotification>, UiState<List<CampusNotification>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing notifications", root)
            emit(UiState.Error(root.message ?: "Failed to observe notifications"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val alarmsState: StateFlow<UiState<List<SafetyAlarm>>> = repository.observeUserAlarms(currentUserId)
        .map<List<SafetyAlarm>, UiState<List<SafetyAlarm>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing alarms", root)
            emit(UiState.Error(root.message ?: "Failed to observe alarms"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val localAlarms: StateFlow<List<LocalAlarmEntity>> = localDb.localAlarmDao().observeByUser(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val pendingDrafts: StateFlow<List<PendingIncidentDraftEntity>> = localDb.pendingIncidentDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val landmarksState: StateFlow<UiState<List<LandmarkTag>>> = repository.observeCampusLandmarks()
        .map<List<LandmarkTag>, UiState<List<LandmarkTag>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing landmarks", root)
            emit(UiState.Error(root.message ?: "Failed to observe landmarks"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val sharedRoutesState: StateFlow<UiState<List<SharedRoute>>> = repository.observeSharedRoutes()
        .map<List<SharedRoute>, UiState<List<SharedRoute>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing shared routes", root)
            emit(UiState.Error(root.message ?: "Failed to observe shared routes"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedIncidentTimeline: StateFlow<List<TimelineEvent>> = _selectedIncidentId
        .flatMapLatest { incId ->
            if (incId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeIncidentTimeline(incId).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun selectIncident(incidentId: String) {
        _selectedIncidentId.value = incidentId
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            prefs.setThemeMode(mode)
            val current = (userProfileState.value as? UiState.Success)?.data
            if (current != null) {
                repository.saveUserProfile(current.copy(themeMode = mode))
            }
        }
    }

    fun monitorNewNotificationsForDevice(context: Context) {
        viewModelScope.launch {
            notificationsState.collect { state ->
                if (state is UiState.Success) {
                    val seen = prefs.seenNotificationIds.first()
                    val fresh = state.data.filter { it.id.isNotBlank() && it.id !in seen }
                    if (fresh.isNotEmpty()) {
                        fresh.take(3).forEach { notif ->
                            CampusNotificationHelper.showIncidentNotification(
                                context = context,
                                notificationId = notif.id,
                                incidentId = notif.incidentId,
                                title = notif.title,
                                body = notif.body
                            )
                        }
                        prefs.markNotificationsSeen(fresh.map { it.id }.toSet())
                    }
                }
            }
        }
    }

    // --- PROFILE & ACCOUNT CREATION / VERIFICATION ---

    fun saveUserProfile(
        displayName: String,
        username: String,
        role: UserRole,
        department: String,
        campusId: String,
        bio: String,
        avatarColorHex: String,
        avatarIcon: String,
        recoveryEmail: String,
        phone: String,
        notifyIncidents: Boolean,
        notifyAlarms: Boolean,
        sharePreciseGps: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val currentTheme = themeMode.value
            val profile = UserProfile(
                userId = currentUserId,
                displayName = displayName.ifBlank { initialDisplayName.ifBlank { "Campus Member" } },
                username = username.ifBlank { "user_${currentUserId.take(6)}" },
                role = role.label,
                department = department.ifBlank { role.defaultDepartment },
                campusId = campusId,
                bio = bio,
                avatarColorHex = avatarColorHex,
                avatarIcon = avatarIcon,
                accountVerified = true,
                themeMode = currentTheme
            )
            val existingPrivate = (privateInfoState.value as? UiState.Success)?.data
            val privateInfo = UserPrivateInfo(
                userId = currentUserId,
                email = initialEmail,
                recoveryEmail = recoveryEmail.ifBlank { existingPrivate?.recoveryEmail ?: initialEmail },
                phone = phone,
                verificationCode = existingPrivate?.verificationCode ?: "VER-${currentUserId.take(8).uppercase()}",
                notifyIncidents = notifyIncidents,
                notifyAlarms = notifyAlarms,
                sharePreciseGps = sharePreciseGps
            )
            val res = repository.saveUserProfile(profile, privateInfo)
            if (res.isSuccess) {
                _events.tryEmit("Profile saved & synchronized.")
                onComplete(true)
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to save profile.")
                onComplete(false)
            }
        }
    }

    fun markAccountVerifiedViaDeepLink(code: String?) {
        viewModelScope.launch {
            val current = (userProfileState.value as? UiState.Success)?.data ?: UserProfile(
                userId = currentUserId,
                displayName = initialDisplayName.ifBlank { "Campus Member" },
                username = "user_${currentUserId.take(6)}",
                role = UserRole.STUDENT.label,
                department = UserRole.STUDENT.defaultDepartment,
                accountVerified = true
            )
            val res = repository.saveUserProfile(current.copy(accountVerified = true))
            if (res.isSuccess) {
                _events.tryEmit("Account verified via secure link${if (!code.isNullOrBlank()) " ($code)" else ""}.")
            }
        }
    }

    // --- INCIDENT SUBMISSION + 3-AGENT PIPELINE + OFFLINE QUEUE ---

    fun submitIncident(
        context: Context,
        title: String,
        description: String,
        category: String,
        severity: String,
        building: String,
        floor: String,
        room: String,
        zone: String,
        landmark: String,
        indoor: Boolean,
        latitude: Double?,
        longitude: Double?,
        accuracyMeters: Double?,
        locationSource: String,
        attachments: List<EvidenceAttachment>,
        onQueuedOffline: () -> Unit,
        onSubmittedOnline: (String) -> Unit
    ) {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val facilities = CampusDataset.resolveNearestFacilities(building, latitude, longitude)
            val evidenceSummary = attachments.joinToString(" | ") {
                "${it.filename} (${if (it.isVideo) "Video" else "Photo"}, SHA256:${it.sha256Hash.take(12)}...)"
            }
            val primaryHash = attachments.firstOrNull()?.sha256Hash ?: ""
            val incidentCode = "INC-${(1000..9999).random()}"

            if (!isNetworkAvailable(context)) {
                val localId = "draft_${UUID.randomUUID().toString().take(10)}"
                val evidenceJson = JSONArray().apply {
                    attachments.forEach { att ->
                        put(JSONObject().apply {
                            put("filename", att.filename)
                            put("mimeType", att.mimeType)
                            put("hash", att.sha256Hash)
                            put("isVideo", att.isVideo)
                        })
                    }
                }.toString()
                localDb.pendingIncidentDao().upsert(
                    PendingIncidentDraftEntity(
                        localId = localId,
                        title = title,
                        description = description,
                        category = category,
                        severity = severity,
                        building = building,
                        floor = floor,
                        room = room,
                        zone = zone,
                        landmark = landmark,
                        indoor = indoor,
                        latitude = latitude,
                        longitude = longitude,
                        accuracyMeters = accuracyMeters,
                        locationSource = locationSource,
                        evidenceJson = evidenceJson,
                        evidenceCount = attachments.size,
                        evidenceHash = primaryHash,
                        syncStatus = "PENDING_SYNC"
                    )
                )
                _events.tryEmit("Offline: Saved locally to sync queue. Will submit when connected.")
                onQueuedOffline()
                return@launch
            }

            val incident = Incident(
                incidentCode = incidentCode,
                reporterId = currentUserId,
                reporterName = profile?.displayName?.ifBlank { initialDisplayName } ?: initialDisplayName.ifBlank { "Campus Member" },
                reporterRole = profile?.role ?: UserRole.STUDENT.label,
                title = title,
                description = description,
                category = category,
                severity = severity,
                status = IncidentStatus.SUBMITTED.code,
                building = building,
                floor = floor,
                room = room,
                zone = zone,
                landmark = landmark,
                indoor = indoor,
                latitude = latitude,
                longitude = longitude,
                accuracyMeters = accuracyMeters,
                locationSource = locationSource,
                nearestMedical = facilities.nearestMedical,
                nearestExit = facilities.nearestExit,
                nearestSecurity = facilities.nearestSecurity,
                nearestAssembly = facilities.nearestAssembly,
                evidenceCount = attachments.size.toLong(),
                evidenceSummary = evidenceSummary,
                evidenceHash = primaryHash
            )

            val createRes = repository.createIncident(incident)
            if (createRes.isFailure) {
                _events.tryEmit(createRes.exceptionOrNull()?.localizedMessage ?: "Failed to submit incident.")
                return@launch
            }
            val createdId = createRes.getOrThrow()
            val savedIncident = incident.copy(id = createdId)
            val firstImagePath = attachments.firstOrNull { !it.isVideo }?.localPath

            onSubmittedOnline(createdId)
            runThreeAgentPipeline(savedIncident, firstImagePath)
        }
    }

    fun saveIncidentDraft(
        title: String,
        description: String,
        category: String,
        severity: String,
        building: String,
        floor: String,
        room: String,
        zone: String,
        landmark: String,
        indoor: Boolean,
        latitude: Double?,
        longitude: Double?,
        accuracyMeters: Double?,
        locationSource: String
    ) {
        viewModelScope.launch {
            localDb.pendingIncidentDao().upsert(
                PendingIncidentDraftEntity(
                    localId = "draft_${UUID.randomUUID().toString().take(8)}",
                    title = title.ifBlank { "Untitled Draft" },
                    description = description,
                    category = category,
                    severity = severity,
                    building = building,
                    floor = floor,
                    room = room,
                    zone = zone,
                    landmark = landmark,
                    indoor = indoor,
                    latitude = latitude,
                    longitude = longitude,
                    accuracyMeters = accuracyMeters,
                    locationSource = locationSource,
                    evidenceJson = "[]",
                    evidenceCount = 0,
                    evidenceHash = "",
                    syncStatus = "DRAFT"
                )
            )
            _events.tryEmit("Draft saved locally for offline access.")
        }
    }

    fun syncPendingQueue(context: Context) {
        viewModelScope.launch {
            if (!isNetworkAvailable(context)) {
                _events.tryEmit("Still offline. Pending reports stay safely queued.")
                return@launch
            }
            val queue = localDb.pendingIncidentDao().getPendingQueue()
            if (queue.isEmpty()) {
                _events.tryEmit("All reports are synchronized.")
                return@launch
            }
            var syncedCount = 0
            val profile = (userProfileState.value as? UiState.Success)?.data
            queue.forEach { draft ->
                val facilities = CampusDataset.resolveNearestFacilities(draft.building, draft.latitude, draft.longitude)
                val inc = Incident(
                    incidentCode = "INC-${(1000..9999).random()}",
                    reporterId = currentUserId,
                    reporterName = profile?.displayName ?: initialDisplayName.ifBlank { "Campus Member" },
                    reporterRole = profile?.role ?: UserRole.STUDENT.label,
                    title = draft.title,
                    description = draft.description,
                    category = draft.category,
                    severity = draft.severity,
                    building = draft.building,
                    floor = draft.floor,
                    room = draft.room,
                    zone = draft.zone,
                    landmark = draft.landmark,
                    indoor = draft.indoor,
                    latitude = draft.latitude,
                    longitude = draft.longitude,
                    accuracyMeters = draft.accuracyMeters,
                    locationSource = draft.locationSource,
                    nearestMedical = facilities.nearestMedical,
                    nearestExit = facilities.nearestExit,
                    nearestSecurity = facilities.nearestSecurity,
                    nearestAssembly = facilities.nearestAssembly,
                    evidenceCount = draft.evidenceCount.toLong(),
                    evidenceHash = draft.evidenceHash
                )
                val res = repository.createIncident(inc)
                if (res.isSuccess) {
                    localDb.pendingIncidentDao().deleteById(draft.localId)
                    syncedCount++
                    runThreeAgentPipeline(inc.copy(id = res.getOrThrow()), null)
                }
            }
            _events.tryEmit("Synchronized $syncedCount queued incident(s).")
        }
    }

    fun deleteDraft(localId: String) {
        viewModelScope.launch {
            localDb.pendingIncidentDao().deleteById(localId)
        }
    }

    fun runThreeAgentPipeline(incident: Incident, imagePath: String? = null) {
        viewModelScope.launch {
            _agentState.value = AgentPipelineUiState(
                incidentId = incident.id,
                incidentCode = incident.incidentCode,
                agent1Status = AgentStepStatus.PROCESSING,
                agent2Status = AgentStepStatus.PENDING,
                agent3Status = AgentStepStatus.PENDING
            )

            // Agent 1 — Detection & Classification
            val a1Res = agentPipeline.runAgent1(incident, imagePath)
            if (a1Res.isFailure) {
                val err = a1Res.exceptionOrNull()?.localizedMessage ?: "Agent 1 failed."
                _agentState.value = _agentState.value.copy(
                    agent1Status = AgentStepStatus.FAILED,
                    agent1Error = err,
                    isFinished = true
                )
                return@launch
            }
            val a1 = a1Res.getOrThrow()
            _agentState.value = _agentState.value.copy(
                agent1Status = AgentStepStatus.COMPLETED,
                agent1Output = a1,
                agent2Status = AgentStepStatus.PROCESSING
            )

            // Agent 2 — Response Planning
            val a2Res = agentPipeline.runAgent2(incident, a1)
            if (a2Res.isFailure) {
                val err = a2Res.exceptionOrNull()?.localizedMessage ?: "Agent 2 failed."
                _agentState.value = _agentState.value.copy(
                    agent2Status = AgentStepStatus.FAILED,
                    agent2Error = err,
                    isFinished = true
                )
                return@launch
            }
            val a2 = a2Res.getOrThrow()
            _agentState.value = _agentState.value.copy(
                agent2Status = AgentStepStatus.COMPLETED,
                agent2Output = a2,
                agent3Status = AgentStepStatus.PROCESSING
            )

            // Agent 3 — Communication & Coordination
            val a3Res = agentPipeline.runAgent3(incident, a1, a2)
            if (a3Res.isFailure) {
                val err = a3Res.exceptionOrNull()?.localizedMessage ?: "Agent 3 failed."
                _agentState.value = _agentState.value.copy(
                    agent3Status = AgentStepStatus.FAILED,
                    agent3Error = err,
                    isFinished = true
                )
                return@launch
            }
            val a3 = a3Res.getOrThrow()
            _agentState.value = _agentState.value.copy(
                agent3Status = AgentStepStatus.COMPLETED,
                agent3Output = a3,
                isFinished = true
            )

            // Persist all 3 agent outputs to Firestore (incident remains SUBMITTED awaiting official verification)
            val missingSuffix = if (a1.missingInfo.isNotEmpty()) "\nNeeds review: ${a1.missingInfo.joinToString(", ")}" else ""
            val actionsWithPrecautions = buildString {
                a2.actions.forEachIndexed { idx, act -> appendLine("${idx + 1}. $act") }
                append("Precaution: ${a2.precautionaryGuidance}")
            }
            repository.attachAgentOutputs(
                incidentId = incident.id,
                agent1Category = a1.category,
                agent1Severity = a1.severity,
                agent1Confidence = a1.confidence,
                agent1Summary = "${a1.summary}$missingSuffix",
                agent1Status = "Completed",
                agent2Priority = a2.priority,
                agent2Department = a2.recommendedDepartment,
                agent2ActionsText = actionsWithPrecautions,
                agent2Status = "Completed",
                agent3NotificationTitle = a3.notificationTitle,
                agent3NotificationBody = "${a3.notificationBody} | Depts: ${a3.targetDepartments.joinToString(", ")} (SLA ${a3.slaMinutes}m)",
                agent3Status = "Completed"
            )
        }
    }

    // --- OFFICIAL VERIFICATION & RESPONSE ---

    fun performOfficialAction(
        incident: Incident,
        newStatus: IncidentStatus,
        assignedDepartment: String,
        remarks: String,
        responderNotes: String = incident.responderNotes
    ) {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val name = profile?.displayName ?: initialDisplayName.ifBlank { "Official" }
            val role = profile?.role ?: UserRole.SECURITY.label
            val res = repository.performOfficialAction(
                incident = incident,
                newStatus = newStatus,
                officialName = name,
                officialRole = role,
                assignedDepartment = assignedDepartment,
                remarks = remarks,
                responderNotes = responderNotes
            )
            if (res.isSuccess) {
                _events.tryEmit("Incident ${incident.incidentCode} updated to ${newStatus.displayLabel}.")
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Action failed — verify official role permissions.")
            }
        }
    }

    // --- ALARMS (ROOM + FIRESTORE + ALARMMANAGER) ---

    fun saveAlarm(
        context: Context,
        existingId: String?,
        title: String,
        hour: Int,
        minute: Int,
        enabled: Boolean,
        repeatDays: List<String>,
        soundId: String,
        soundLabel: String,
        soundUri: String?,
        vibrate: Boolean,
        alarmType: String,
        note: String
    ) {
        viewModelScope.launch {
            val alarmId = existingId ?: "alarm_${UUID.randomUUID().toString().take(10)}"
            val local = LocalAlarmEntity(
                alarmId = alarmId,
                userId = currentUserId,
                title = title.ifBlank { "Safety Check-In" },
                hour = hour,
                minute = minute,
                enabled = enabled,
                repeatDaysCsv = repeatDays.joinToString(","),
                soundId = soundId,
                soundLabel = soundLabel,
                soundUri = soundUri,
                vibrate = vibrate,
                alarmType = alarmType,
                note = note
            )
            localDb.localAlarmDao().upsert(local)
            AlarmScheduler.scheduleAlarm(context, local)

            val remote = SafetyAlarm(
                id = alarmId,
                userId = currentUserId,
                title = local.title,
                hour = hour.toLong(),
                minute = minute.toLong(),
                enabled = enabled,
                repeatDays = repeatDays,
                soundId = soundId,
                soundLabel = soundLabel,
                soundUri = soundUri,
                vibrate = vibrate,
                alarmType = alarmType,
                note = note
            )
            val res = repository.upsertAlarm(remote)
            if (res.isSuccess) {
                _events.tryEmit("Alarm saved & scheduled for %02d:%02d.".format(hour, minute))
            } else {
                _events.tryEmit("Saved locally & scheduled; cloud sync pending.")
            }
        }
    }

    fun toggleAlarm(context: Context, alarm: SafetyAlarm, enabled: Boolean) {
        saveAlarm(
            context = context,
            existingId = alarm.id,
            title = alarm.title,
            hour = alarm.hour.toInt(),
            minute = alarm.minute.toInt(),
            enabled = enabled,
            repeatDays = alarm.repeatDays,
            soundId = alarm.soundId,
            soundLabel = alarm.soundLabel,
            soundUri = alarm.soundUri,
            vibrate = alarm.vibrate,
            alarmType = alarm.alarmType,
            note = alarm.note
        )
    }

    fun deleteAlarm(context: Context, alarmId: String) {
        viewModelScope.launch {
            AlarmScheduler.cancelAlarm(context, alarmId)
            localDb.localAlarmDao().deleteById(alarmId)
            repository.deleteAlarm(alarmId)
            _events.tryEmit("Alarm deleted.")
        }
    }

    // --- LIVE MAP: LANDMARKS & ROUTE TRACKING + JSON SHARING ---

    fun addLandmarkTag(
        name: String,
        category: String,
        building: String,
        floor: String,
        notes: String,
        mapX: Float,
        mapY: Float,
        latitude: Double?,
        longitude: Double?
    ) {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val lm = LandmarkTag(
                ownerId = currentUserId,
                ownerName = profile?.displayName ?: initialDisplayName.ifBlank { "Campus Member" },
                name = name,
                category = category,
                building = building,
                floor = floor,
                notes = notes,
                latitude = latitude,
                longitude = longitude,
                mapX = mapX.toDouble(),
                mapY = mapY.toDouble()
            )
            localDb.localLandmarkDao().upsert(
                LocalLandmarkEntity(
                    landmarkId = "lm_${UUID.randomUUID().toString().take(8)}",
                    ownerId = currentUserId,
                    ownerName = lm.ownerName,
                    name = lm.name,
                    category = lm.category,
                    building = lm.building,
                    floor = lm.floor,
                    notes = lm.notes,
                    latitude = lm.latitude,
                    longitude = lm.longitude,
                    mapX = lm.mapX,
                    mapY = lm.mapY
                )
            )
            val res = repository.addLandmark(lm)
            if (res.isSuccess) {
                _events.tryEmit("Landmark '${name}' tagged on live campus map.")
            } else {
                _events.tryEmit("Landmark saved offline.")
            }
        }
    }

    fun startOrToggleRouteTracking(routeName: String) {
        val current = _routeState.value
        if (current.isTracking) {
            _routeState.value = current.copy(isTracking = false)
            _events.tryEmit("Route tracking paused (${current.points.size} checkpoints).")
        } else {
            _routeState.value = current.copy(
                isTracking = true,
                routeName = routeName.ifBlank { current.routeName }
            )
            _events.tryEmit("Live route tracking active.")
        }
    }

    fun clearTrackedRoute() {
        _routeState.value = RouteTrackingState(
            isTracking = false,
            shareCode = "SHIELD-${(1000..9999).random()}"
        )
    }

    fun appendRouteCheckpoint(mapX: Float, mapY: Float, lat: Double?, lng: Double?, label: String) {
        val current = _routeState.value
        val newPoint = RoutePoint(
            mapX = mapX,
            mapY = mapY,
            latitude = lat,
            longitude = lng,
            label = label.ifBlank { "Point ${current.points.size + 1}" }
        )
        val updatedPoints = current.points + newPoint
        val dist = LocationIntelligenceManager.computeRouteDistanceMeters(updatedPoints)
        _routeState.value = current.copy(
            points = updatedPoints,
            totalDistanceMeters = dist
        )
    }

    fun syncTrackedRouteToCloud() {
        viewModelScope.launch {
            val st = _routeState.value
            if (st.points.isEmpty()) {
                _events.tryEmit("Tap on the map or record GPS checkpoints before sharing.")
                return@launch
            }
            val profile = (userProfileState.value as? UiState.Success)?.data
            val latest = st.points.last()
            val route = SharedRoute(
                id = "rt_${st.shareCode}",
                ownerId = currentUserId,
                ownerName = profile?.displayName ?: initialDisplayName.ifBlank { "Friend" },
                routeName = st.routeName,
                shareCode = st.shareCode,
                pointsJson = LocationIntelligenceManager.encodePointsArray(st.points),
                totalDistanceMeters = st.totalDistanceMeters,
                activeTracking = st.isTracking,
                lastLat = latest.latitude,
                lastLng = latest.longitude
            )
            val res = repository.saveSharedRoute(route)
            if (res.isSuccess) {
                _events.tryEmit("Live route synced (Code: ${st.shareCode}).")
            } else {
                _events.tryEmit("Could not sync route right now.")
            }
        }
    }

    fun importFriendRouteJson(jsonText: String) {
        val pts = LocationIntelligenceManager.parsePointsJson(jsonText)
        if (pts.isEmpty()) {
            _events.tryEmit("Invalid JSON location/route payload.")
            return
        }
        val title = try {
            val obj = JSONObject(jsonText)
            "${obj.optString("ownerName", "Friend")}: ${obj.optString("routeName", "Shared Route")}"
        } catch (_: Exception) {
            "Imported Shared Route"
        }
        _routeState.value = _routeState.value.copy(
            importedFriendRouteName = title,
            importedFriendPoints = pts
        )
        _events.tryEmit("Loaded friend's route (${pts.size} points) onto live map.")
    }

    fun loadCloudSharedRoute(route: SharedRoute) {
        val pts = LocationIntelligenceManager.parsePointsJson(route.pointsJson)
        if (pts.isNotEmpty()) {
            _routeState.value = _routeState.value.copy(
                importedFriendRouteName = "${route.ownerName}: ${route.routeName}",
                importedFriendPoints = pts
            )
            _events.tryEmit("Showing ${route.ownerName}'s route on map.")
        }
    }

    // --- NOTIFICATIONS & DEMO DATA ---

    fun acknowledgeNotification(notification: CampusNotification) {
        viewModelScope.launch {
            repository.acknowledgeNotification(notification)
        }
    }

    fun seedDemoRecords() {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data ?: UserProfile(
                userId = currentUserId,
                displayName = initialDisplayName.ifBlank { "Demo User" },
                role = UserRole.STUDENT.label
            )
            val res = repository.seedDemoIncidents(profile)
            if (res.isSuccess) {
                _events.tryEmit("Loaded ${res.getOrNull()} labeled DEMO campus incidents.")
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to load demo data.")
            }
        }
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
