package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.CampusNotification
import com.example.data.model.Incident
import com.example.data.model.IncidentStatus
import com.example.data.model.LandmarkTag
import com.example.data.model.SafetyAlarm
import com.example.data.model.SharedRoute
import com.example.data.model.TimelineEvent
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CampusRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- USER PROFILE & PRIVATE INFO ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation" }
        val docPath = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.GET, docPath)
                    }
                    throw error
                }
        )
    }

    fun observePrivateInfo(userId: String): Flow<UserPrivateInfo?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user private info observation" }
        val docPath = "users/$uid/private/info"
        emitAll(
            db.collection("users").document(uid).collection("private").document("info")
                .snapshots()
                .map { it.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.GET, docPath)
                    }
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(profile: UserProfile, privateInfo: UserPrivateInfo? = null): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid)
        return try {
            val existing = docRef.get().await()
            val cleanName = profile.displayName.trim().ifBlank { "Campus Member" }.take(60)
            val cleanUsername = profile.username.trim().ifBlank { "user_${uid.take(6)}" }.take(30)
            val cleanDept = profile.department.trim().ifBlank { "Campus Community" }.take(60)

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "username" to cleanUsername,
                    "role" to profile.role,
                    "department" to cleanDept,
                    "campusId" to profile.campusId.take(40),
                    "bio" to profile.bio.take(200),
                    "avatarColorHex" to profile.avatarColorHex.take(16),
                    "avatarIcon" to profile.avatarIcon.take(30),
                    "accountVerified" to profile.accountVerified,
                    "themeMode" to profile.themeMode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updatePayload = mapOf(
                    "displayName" to cleanName,
                    "username" to cleanUsername,
                    "role" to profile.role,
                    "department" to cleanDept,
                    "campusId" to profile.campusId.take(40),
                    "bio" to profile.bio.take(200),
                    "avatarColorHex" to profile.avatarColorHex.take(16),
                    "avatarIcon" to profile.avatarIcon.take(30),
                    "accountVerified" to profile.accountVerified,
                    "themeMode" to profile.themeMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }

            if (privateInfo != null) {
                savePrivateInfo(privateInfo).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun savePrivateInfo(info: UserPrivateInfo): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("private").document("info")
        return try {
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to info.email.take(120),
                    "recoveryEmail" to info.recoveryEmail.take(120),
                    "phone" to info.phone.take(30),
                    "verificationCode" to info.verificationCode.take(64),
                    "notifyIncidents" to info.notifyIncidents,
                    "notifyAlarms" to info.notifyAlarms,
                    "sharePreciseGps" to info.sharePreciseGps,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "email" to info.email.take(120),
                    "recoveryEmail" to info.recoveryEmail.take(120),
                    "phone" to info.phone.take(30),
                    "verificationCode" to info.verificationCode.take(64),
                    "notifyIncidents" to info.notifyIncidents,
                    "notifyAlarms" to info.notifyAlarms,
                    "sharePreciseGps" to info.sharePreciseGps,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (info.recoveryRequestedAt != null) {
                    updatePayload["recoveryRequestedAt"] = FieldValue.serverTimestamp()
                }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- INCIDENTS (REAL-TIME COLLABORATION) ---

    fun observeCampusIncidents(): Flow<List<Incident>> = flow {
        val uid = requireUserId()
        val path = "incidents"
        emitAll(
            db.collection("incidents")
                .whereEqualTo("visibility", "campus")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Incident::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeIncidentTimeline(incidentId: String): Flow<List<TimelineEvent>> = flow {
        val uid = requireUserId()
        val path = "incidents/$incidentId/timeline"
        emitAll(
            db.collection("incidents").document(incidentId).collection("timeline")
                .whereEqualTo("visibility", "campus")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TimelineEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createIncident(incident: Incident): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = if (incident.id.isNotBlank()) {
            db.collection("incidents").document(incident.id)
        } else {
            db.collection("incidents").document()
        }
        return try {
            val payload = mutableMapOf<String, Any>(
                "incidentCode" to incident.incidentCode.take(30),
                "reporterId" to uid,
                "reporterName" to incident.reporterName.ifBlank { "Campus Member" }.take(60),
                "reporterRole" to incident.reporterRole.ifBlank { "Student" }.take(40),
                "title" to incident.title.trim().take(140),
                "description" to incident.description.trim().take(2000),
                "category" to incident.category.ifBlank { "Other campus safety concern" }.take(60),
                "severity" to incident.severity,
                "status" to IncidentStatus.SUBMITTED.code,
                "visibility" to "campus",
                "building" to incident.building.take(80),
                "floor" to incident.floor.take(40),
                "room" to incident.room.take(60),
                "zone" to incident.zone.take(80),
                "landmark" to incident.landmark.take(120),
                "indoor" to incident.indoor,
                "locationSource" to incident.locationSource.ifBlank { "Manual Selection" }.take(60),
                "evidenceCount" to incident.evidenceCount.coerceIn(0L, 20L),
                "evidenceSummary" to incident.evidenceSummary.take(1000),
                "evidenceHash" to incident.evidenceHash.take(128),
                "nearestMedical" to incident.nearestMedical.take(100),
                "nearestExit" to incident.nearestExit.take(100),
                "nearestSecurity" to incident.nearestSecurity.take(100),
                "nearestAssembly" to incident.nearestAssembly.take(100),
                "isDemo" to incident.isDemo,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            incident.latitude?.let { payload["latitude"] = it }
            incident.longitude?.let { payload["longitude"] = it }
            incident.accuracyMeters?.let { payload["accuracyMeters"] = it }

            docRef.set(payload).await()

            addTimelineEvent(
                incidentId = docRef.id,
                reporterId = uid,
                actorName = incident.reporterName.ifBlank { "Campus Member" },
                actorRole = incident.reporterRole.ifBlank { "Student" },
                action = "INCIDENT_SUBMITTED",
                details = "Reported ${incident.category} (${incident.severity}) at ${incident.building.ifBlank { "Campus" }}."
            )

            createNotification(
                incidentId = docRef.id,
                incidentCode = incident.incidentCode,
                title = "New Incident: ${incident.title.take(60)}",
                body = "${incident.category} (${incident.severity}) reported at ${incident.building.ifBlank { "Campus" }}. Awaiting official verification.",
                category = incident.category,
                severity = incident.severity,
                targetRole = "ALL"
            )

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun attachAgentOutputs(
        incidentId: String,
        agent1Category: String,
        agent1Severity: String,
        agent1Confidence: Double,
        agent1Summary: String,
        agent1Status: String,
        agent2Priority: String,
        agent2Department: String,
        agent2ActionsText: String,
        agent2Status: String,
        agent3NotificationTitle: String,
        agent3NotificationBody: String,
        agent3Status: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("incidents").document(incidentId)
        return try {
            val payload = mapOf(
                "agent1Category" to agent1Category.take(60),
                "agent1Severity" to agent1Severity.take(30),
                "agent1Confidence" to agent1Confidence.coerceIn(0.0, 1.0),
                "agent1Summary" to agent1Summary.take(1500),
                "agent1Status" to agent1Status.take(30),
                "agent2Priority" to agent2Priority.take(30),
                "agent2Department" to agent2Department.take(80),
                "agent2ActionsText" to agent2ActionsText.take(2000),
                "agent2Status" to agent2Status.take(30),
                "agent3NotificationTitle" to agent3NotificationTitle.take(160),
                "agent3NotificationBody" to agent3NotificationBody.take(1500),
                "agent3Status" to agent3Status.take(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            addTimelineEvent(
                incidentId = incidentId,
                reporterId = uid,
                actorName = "CampusShield 3-Agent Pipeline",
                actorRole = "AI System",
                action = "AGENTS_COMPLETED",
                details = "Agent 1: $agent1Category ($agent1Severity) -> Agent 2: $agent2Department -> Agent 3: Notification staged."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun performOfficialAction(
        incident: Incident,
        newStatus: IncidentStatus,
        officialName: String,
        officialRole: String,
        assignedDepartment: String,
        remarks: String,
        responderNotes: String = incident.responderNotes,
        newSeverity: String = incident.severity
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("incidents").document(incident.id)
        return try {
            val updateMap = mutableMapOf<String, Any>(
                "status" to newStatus.code,
                "severity" to newSeverity,
                "assignedDepartment" to assignedDepartment.take(80),
                "verificationRemarks" to remarks.take(500),
                "responderNotes" to responderNotes.take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == IncidentStatus.VERIFIED || newStatus == IncidentStatus.DEPARTMENTS_NOTIFIED || newStatus == IncidentStatus.REJECTED) {
                updateMap["verifiedByUid"] = uid
                updateMap["verifiedByName"] = officialName.take(60)
                updateMap["verifiedByRole"] = officialRole.take(40)
            }
            if (newStatus == IncidentStatus.ACKNOWLEDGED || newStatus == IncidentStatus.IN_PROGRESS) {
                updateMap["acknowledgedByName"] = officialName.take(60)
            }
            docRef.update(updateMap).await()

            addTimelineEvent(
                incidentId = incident.id,
                reporterId = incident.reporterId,
                actorName = officialName,
                actorRole = officialRole,
                action = "STATUS_${newStatus.code}",
                details = remarks.ifBlank { "Updated status to ${newStatus.displayLabel}." }
            )

            if (newStatus == IncidentStatus.VERIFIED || newStatus == IncidentStatus.ESCALATED || newStatus == IncidentStatus.RESOLVED) {
                createNotification(
                    incidentId = incident.id,
                    incidentCode = incident.incidentCode,
                    title = "${newStatus.displayLabel}: ${incident.incidentCode}",
                    body = "${incident.category} at ${incident.building.ifBlank { "Campus" }} — Assigned to ${assignedDepartment.ifBlank { "Response Team" }}. $remarks",
                    category = incident.category,
                    severity = newSeverity,
                    targetRole = assignedDepartment.ifBlank { "ALL" }
                )
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addTimelineEvent(
        incidentId: String,
        reporterId: String,
        actorName: String,
        actorRole: String,
        action: String,
        details: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("incidents").document(incidentId).collection("timeline").document()
        return try {
            docRef.set(
                mapOf(
                    "incidentId" to incidentId,
                    "reporterId" to reporterId,
                    "visibility" to "campus",
                    "actorId" to uid,
                    "actorName" to actorName.ifBlank { "User" }.take(60),
                    "actorRole" to actorRole.ifBlank { "Member" }.take(40),
                    "action" to action.take(80),
                    "details" to details.take(1000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- ALARMS (REAL-TIME SYNC) ---

    fun observeUserAlarms(userId: String): Flow<List<SafetyAlarm>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user alarm observation" }
        val path = "users/$uid/alarms"
        emitAll(
            db.collection("users").document(uid).collection("alarms")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SafetyAlarm::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy({ it.hour }, { it.minute }))
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertAlarm(alarm: SafetyAlarm): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val alarmId = alarm.id.ifBlank { "alarm_${UUID.randomUUID().toString().take(12)}" }
        val docRef = db.collection("users").document(uid).collection("alarms").document(alarmId)
        return try {
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "title" to alarm.title.ifBlank { "Safety Alarm" }.take(80),
                    "hour" to alarm.hour.coerceIn(0L, 23L),
                    "minute" to alarm.minute.coerceIn(0L, 59L),
                    "enabled" to alarm.enabled,
                    "repeatDays" to alarm.repeatDays.take(7),
                    "soundId" to alarm.soundId.take(60),
                    "soundLabel" to alarm.soundLabel.take(80),
                    "vibrate" to alarm.vibrate,
                    "alarmType" to alarm.alarmType,
                    "note" to alarm.note.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                alarm.soundUri?.take(500)?.let { payload["soundUri"] = it }
                docRef.set(payload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "title" to alarm.title.ifBlank { "Safety Alarm" }.take(80),
                    "hour" to alarm.hour.coerceIn(0L, 23L),
                    "minute" to alarm.minute.coerceIn(0L, 59L),
                    "enabled" to alarm.enabled,
                    "repeatDays" to alarm.repeatDays.take(7),
                    "soundId" to alarm.soundId.take(60),
                    "soundLabel" to alarm.soundLabel.take(80),
                    "vibrate" to alarm.vibrate,
                    "alarmType" to alarm.alarmType,
                    "note" to alarm.note.take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                alarm.soundUri?.take(500)?.let { updatePayload["soundUri"] = it }
                docRef.update(updatePayload).await()
            }
            Result.success(alarmId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAlarm(alarmId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("users").document(uid).collection("alarms").document(alarmId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- LANDMARKS & ROUTE SHARING ---

    fun observeCampusLandmarks(): Flow<List<LandmarkTag>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("landmarks")
                .whereEqualTo("visibility", "campus")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LandmarkTag::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "landmarks")
                    }
                    throw error
                }
        )
    }

    suspend fun addLandmark(landmark: LandmarkTag): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("landmarks").document()
        return try {
            val payload = mutableMapOf<String, Any>(
                "ownerId" to uid,
                "ownerName" to landmark.ownerName.ifBlank { "Campus Member" }.take(60),
                "name" to landmark.name.trim().take(80),
                "category" to landmark.category.take(40),
                "building" to landmark.building.take(80),
                "floor" to landmark.floor.take(40),
                "notes" to landmark.notes.take(400),
                "mapX" to landmark.mapX,
                "mapY" to landmark.mapY,
                "visibility" to "campus",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            landmark.latitude?.let { payload["latitude"] = it }
            landmark.longitude?.let { payload["longitude"] = it }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeSharedRoutes(): Flow<List<SharedRoute>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("shared_routes")
                .whereEqualTo("visibility", "shared")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SharedRoute::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "shared_routes")
                    }
                    throw error
                }
        )
    }

    suspend fun saveSharedRoute(route: SharedRoute): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val routeId = route.id.ifBlank { "rt_${UUID.randomUUID().toString().take(12)}" }
        val docRef = db.collection("shared_routes").document(routeId)
        return try {
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "ownerId" to uid,
                    "ownerName" to route.ownerName.ifBlank { "Campus Member" }.take(60),
                    "routeName" to route.routeName.ifBlank { "Campus Walk" }.take(80),
                    "shareCode" to route.shareCode.take(24),
                    "visibility" to "shared",
                    "pointsJson" to route.pointsJson.take(12000),
                    "totalDistanceMeters" to route.totalDistanceMeters,
                    "activeTracking" to route.activeTracking,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                route.lastLat?.let { payload["lastLat"] = it }
                route.lastLng?.let { payload["lastLng"] = it }
                docRef.set(payload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "routeName" to route.routeName.ifBlank { "Campus Walk" }.take(80),
                    "visibility" to "shared",
                    "pointsJson" to route.pointsJson.take(12000),
                    "totalDistanceMeters" to route.totalDistanceMeters,
                    "activeTracking" to route.activeTracking,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                route.lastLat?.let { updatePayload["lastLat"] = it }
                route.lastLng?.let { updatePayload["lastLng"] = it }
                docRef.update(updatePayload).await()
            }
            Result.success(routeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS (REAL-TIME SYNC) ---

    fun observeCampusNotifications(): Flow<List<CampusNotification>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("notifications")
                .whereEqualTo("visibility", "campus")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CampusNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "notifications")
                    }
                    throw error
                }
        )
    }

    suspend fun createNotification(
        incidentId: String,
        incidentCode: String,
        title: String,
        body: String,
        category: String,
        severity: String,
        targetRole: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("notifications").document()
        return try {
            docRef.set(
                mapOf(
                    "incidentId" to incidentId,
                    "incidentCode" to incidentCode.take(30),
                    "senderId" to uid,
                    "title" to title.take(160),
                    "body" to body.take(1000),
                    "category" to category.take(60),
                    "severity" to severity,
                    "targetRole" to targetRole.take(60),
                    "visibility" to "campus",
                    "acknowledgedByIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeNotification(notification: CampusNotification): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = db.collection("notifications").document(notification.id)
        return try {
            val updatedList = (notification.acknowledgedByIds + uid).distinct().take(50)
            docRef.update(
                mapOf(
                    "acknowledgedByIds" to updatedList,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- DEMO DATASET SEEDER (CLEARLY LABELED DEMO) ---

    suspend fun seedDemoIncidents(userProfile: UserProfile): Result<Int> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val demos = listOf(
                Incident(
                    incidentCode = "DEMO-101",
                    reporterId = uid,
                    reporterName = userProfile.displayName.ifBlank { "Demo Reporter" },
                    reporterRole = userProfile.role,
                    title = "DEMO: Sudden dizziness near Academic Block Atrium",
                    description = "Sample demonstration record: A student felt lightheaded near the Ground Floor corridor and requested medical assistance.",
                    category = "Medical emergency",
                    severity = "Critical",
                    status = IncidentStatus.SUBMITTED.code,
                    building = "Academic Block",
                    floor = "Ground Floor",
                    room = "Main Corridor",
                    zone = "Central Academic Core",
                    landmark = "East Atrium AED",
                    indoor = true,
                    latitude = 37.4228,
                    longitude = -122.0852,
                    accuracyMeters = 9.0,
                    locationSource = "Demo Campus Coordinates",
                    nearestMedical = "Medical Centre (280m)",
                    nearestExit = "East Atrium Exit",
                    nearestSecurity = "Security Office (150m)",
                    nearestAssembly = "Central Quad Assembly Zone",
                    evidenceCount = 0L,
                    isDemo = true
                ),
                Incident(
                    incidentCode = "DEMO-102",
                    reporterId = uid,
                    reporterName = userProfile.displayName.ifBlank { "Demo Reporter" },
                    reporterRole = userProfile.role,
                    title = "DEMO: Overheated transformer smell in Engineering Labs",
                    description = "Sample demonstration record: Mild smoke odor reported near High-Voltage Lab 204 electrical panel.",
                    category = "Electrical hazard",
                    severity = "High",
                    status = IncidentStatus.SUBMITTED.code,
                    building = "Engineering Laboratories",
                    floor = "2nd Floor",
                    room = "High-Voltage Lab 204",
                    zone = "Innovation North",
                    landmark = "North Stairwell Exit B",
                    indoor = true,
                    latitude = 37.4219,
                    longitude = -122.0823,
                    accuracyMeters = 11.5,
                    locationSource = "Demo Campus Coordinates",
                    nearestMedical = "Medical Centre (390m)",
                    nearestExit = "North Stairwell Exit B",
                    nearestSecurity = "Security Office (410m)",
                    nearestAssembly = "North Lawn Assembly Point",
                    evidenceCount = 0L,
                    isDemo = true
                ),
                Incident(
                    incidentCode = "DEMO-103",
                    reporterId = uid,
                    reporterName = userProfile.displayName.ifBlank { "Demo Reporter" },
                    reporterRole = userProfile.role,
                    title = "DEMO: Suspicious phishing portal on Computer Science Wi-Fi",
                    description = "Sample demonstration record: Credential capture prompt detected on student workstation in AI Systems Studio.",
                    category = "Cybersecurity incident",
                    severity = "Moderate",
                    status = IncidentStatus.SUBMITTED.code,
                    building = "Computer Science Block",
                    floor = "1st Floor",
                    room = "AI Systems Studio",
                    zone = "Innovation North",
                    landmark = "SOC Security Lab",
                    indoor = true,
                    latitude = 37.4230,
                    longitude = -122.0828,
                    accuracyMeters = 6.0,
                    locationSource = "Demo Campus Coordinates",
                    nearestMedical = "Medical Centre (420m)",
                    nearestExit = "Innovation Plaza Exit",
                    nearestSecurity = "Security Office (330m)",
                    nearestAssembly = "North Lawn Assembly Point",
                    evidenceCount = 0L,
                    isDemo = true
                )
            )
            demos.forEach { createIncident(it).getOrThrow() }
            Result.success(demos.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
