package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.firebase.AgentPipelineRepository
import com.example.data.firebase.CampusRepository
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.configureAppCheck
import com.example.data.local.AppPreferencesStore
import com.example.data.local.CampusDatabase
import com.example.notifications.CampusNotificationHelper
import com.example.ui.screens.AiProcessingScreen
import com.example.ui.screens.AlarmsScreen
import com.example.ui.screens.AnalyticsDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.IncidentDetailScreen
import com.example.ui.screens.LiveMapScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.ReportIncidentScreen
import com.example.ui.theme.CampusShieldTheme
import com.example.ui.theme.DigitalShieldMark
import com.example.ui.viewmodel.CampusViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private object Routes {
    const val HOME = "home"
    const val MAP = "map"
    const val ALARMS = "alarms"
    const val ANALYTICS = "analytics"
    const val PROFILE = "profile"
    const val REPORT = "report_incident"
    const val AI_PROCESSING = "ai_processing"
    const val NOTIFICATIONS = "notifications"
    const val INCIDENT_DETAIL = "incident_detail/{incidentId}"

    fun incidentDetail(incidentId: String) = "incident_detail/$incidentId"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    private var pendingVerificationCode by mutableStateOf<String?>(null)
    private var pendingIncidentDeepLink by mutableStateOf<String?>(null)
    private var pendingTabDeepLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run before any Firebase AI Logic / App Check calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        CampusNotificationHelper.ensureChannels(this)
        parseIntent(intent)

        setContent {
            val context = LocalContext.current
            val prefs = remember { AppPreferencesStore(context.applicationContext) }
            val savedTheme by prefs.themeMode.collectAsStateWithLifecycle(initialValue = "system")

            val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(
                initialValue = Firebase.auth.currentUser
            )
            val credentialManager = remember { CredentialManager.create(context) }
            val scope = rememberCoroutineScope()
            var autoSignInChecked by remember { mutableStateOf(Firebase.auth.currentUser != null) }

            LaunchedEffect(Unit) {
                if (Firebase.auth.currentUser == null) {
                    attemptAutoSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = { autoSignInChecked = true },
                        onUnauthenticated = { autoSignInChecked = true },
                        scope = scope
                    )
                }
            }

            CampusShieldTheme(themeMode = savedTheme) {
                val user = currentUser
                if (user == null) {
                    if (!autoSignInChecked) {
                        SplashLoadingScreen("Checking secure campus session...")
                    } else {
                        AuthScreen(onAuthSuccess = { autoSignInChecked = true })
                    }
                } else {
                    key(user.uid) {
                        AuthenticatedCampusShell(
                            userId = user.uid,
                            userEmail = user.email ?: "",
                            userDisplayName = user.displayName ?: "",
                            verificationCode = pendingVerificationCode,
                            onClearVerificationCode = { pendingVerificationCode = null },
                            deepLinkIncidentId = pendingIncidentDeepLink,
                            onClearDeepLinkIncident = { pendingIncidentDeepLink = null },
                            deepLinkTab = pendingTabDeepLink,
                            onClearDeepLinkTab = { pendingTabDeepLink = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        parseIntent(intent)
    }

    private fun parseIntent(intent: Intent?) {
        val data = intent?.data
        if (data != null && data.scheme == "campusshield" && data.host == "verify") {
            pendingVerificationCode = data.getQueryParameter("code") ?: "VERIFIED"
        }
        val incId = intent?.getStringExtra("deep_link_incident_id")
        if (!incId.isNullOrBlank()) {
            pendingIncidentDeepLink = incId
        }
        val tab = intent?.getStringExtra("deep_link_tab")
        if (!tab.isNullOrBlank()) {
            pendingTabDeepLink = tab
        }
    }
}

@Composable
private fun SplashLoadingScreen(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DigitalShieldMark(size = 82.dp, animate = true)
            CircularProgressIndicator()
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AuthenticatedCampusShell(
    userId: String,
    userEmail: String,
    userDisplayName: String,
    verificationCode: String?,
    onClearVerificationCode: () -> Unit,
    deepLinkIncidentId: String?,
    onClearDeepLinkIncident: () -> Unit,
    deepLinkTab: String?,
    onClearDeepLinkTab: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: CampusViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                CampusViewModel(
                    repository = CampusRepository(context.applicationContext),
                    agentPipeline = AgentPipelineRepository(),
                    localDb = CampusDatabase.getInstance(context.applicationContext),
                    prefs = AppPreferencesStore(context.applicationContext),
                    currentUserId = userId,
                    initialEmail = userEmail,
                    initialDisplayName = userDisplayName
                )
            }
        }
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val privateInfoState by viewModel.privateInfoState.collectAsStateWithLifecycle()
    val incidentsState by viewModel.incidentsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val alarmsState by viewModel.alarmsState.collectAsStateWithLifecycle()
    val pendingDrafts by viewModel.pendingDrafts.collectAsStateWithLifecycle()
    val landmarksState by viewModel.landmarksState.collectAsStateWithLifecycle()
    val sharedRoutesState by viewModel.sharedRoutesState.collectAsStateWithLifecycle()
    val agentState by viewModel.agentState.collectAsStateWithLifecycle()
    val routeState by viewModel.routeState.collectAsStateWithLifecycle()
    val selectedTimeline by viewModel.selectedIncidentTimeline.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(userId) {
        viewModel.monitorNewNotificationsForDevice(context.applicationContext)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(verificationCode) {
        if (!verificationCode.isNullOrBlank()) {
            viewModel.markAccountVerifiedViaDeepLink(verificationCode)
            onClearVerificationCode()
        }
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            SplashLoadingScreen("Synchronizing campus workspace...")
            return
        }
        is UiState.Success -> {
            if (pState.data == null) {
                ProfileSetupScreen(
                    initialName = userDisplayName,
                    initialEmail = userEmail,
                    onSaveProfile = { name, uname, role, dept, cId, bio ->
                        viewModel.saveUserProfile(
                            displayName = name,
                            username = uname,
                            role = role,
                            department = dept,
                            campusId = cId,
                            bio = bio,
                            avatarColorHex = "#00D4FF",
                            avatarIcon = "shield",
                            recoveryEmail = userEmail,
                            phone = "",
                            notifyIncidents = true,
                            notifyAlarms = true,
                            sharePreciseGps = true
                        )
                    }
                )
                return
            }
        }
        is UiState.Error -> {
            // Continue into workspace if offline/transient error so cached Room data remains accessible
        }
    }

    val userProfile = (profileState as? UiState.Success)?.data
    val privateInfo = (privateInfoState as? UiState.Success)?.data
    val incidents = (incidentsState as? UiState.Success)?.data ?: emptyList()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(deepLinkIncidentId) {
        if (!deepLinkIncidentId.isNullOrBlank()) {
            viewModel.selectIncident(deepLinkIncidentId)
            navController.navigate(Routes.incidentDetail(deepLinkIncidentId))
            onClearDeepLinkIncident()
        }
    }

    LaunchedEffect(deepLinkTab) {
        if (deepLinkTab == "alarms") {
            navController.navigate(Routes.ALARMS) {
                launchSingleTop = true
            }
            onClearDeepLinkTab()
        }
    }

    val bottomTabs = listOf(
        BottomTab(Routes.HOME, "Home", Icons.Default.Home, "nav_home"),
        BottomTab(Routes.MAP, "Map", Icons.Default.Map, "nav_map"),
        BottomTab(Routes.ALARMS, "Alarms", Icons.Default.Alarm, "nav_alarms"),
        BottomTab(Routes.ANALYTICS, "Reports", Icons.Default.Analytics, "nav_analytics"),
        BottomTab(Routes.PROFILE, "Profile", Icons.Default.Person, "nav_profile")
    )
    val showBottomBar = currentRoute in bottomTabs.map { it.route }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(Routes.HOME) {
                HomeDashboardScreen(
                    userProfile = userProfile,
                    incidentsState = incidentsState,
                    notificationsState = notificationsState,
                    alarmsState = alarmsState,
                    pendingDrafts = pendingDrafts,
                    currentUserId = userId,
                    onReportIncidentClick = { navController.navigate(Routes.REPORT) },
                    onOpenIncident = { id ->
                        viewModel.selectIncident(id)
                        navController.navigate(Routes.incidentDetail(id))
                    },
                    onOpenMap = { navController.navigate(Routes.MAP) { launchSingleTop = true } },
                    onOpenAlarms = { navController.navigate(Routes.ALARMS) { launchSingleTop = true } },
                    onOpenAnalytics = { navController.navigate(Routes.ANALYTICS) { launchSingleTop = true } },
                    onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                    onSyncPending = { viewModel.syncPendingQueue(context.applicationContext) },
                    onSeedDemo = { viewModel.seedDemoRecords() }
                )
            }

            composable(Routes.MAP) {
                LiveMapScreen(
                    incidentsState = incidentsState,
                    landmarksState = landmarksState,
                    sharedRoutesState = sharedRoutesState,
                    routeState = routeState,
                    ownerName = userProfile?.displayName ?: userDisplayName.ifBlank { "Friend" },
                    onAddLandmark = { name, cat, bld, flr, notes, mx, my, lat, lng ->
                        viewModel.addLandmarkTag(name, cat, bld, flr, notes, mx, my, lat, lng)
                    },
                    onToggleRouteTracking = { rName -> viewModel.startOrToggleRouteTracking(rName) },
                    onAppendRouteCheckpoint = { mx, my, lat, lng, lbl ->
                        viewModel.appendRouteCheckpoint(mx, my, lat, lng, lbl)
                    },
                    onClearRoute = { viewModel.clearTrackedRoute() },
                    onSyncRouteToCloud = { viewModel.syncTrackedRouteToCloud() },
                    onImportFriendJson = { json -> viewModel.importFriendRouteJson(json) },
                    onLoadCloudRoute = { rt -> viewModel.loadCloudSharedRoute(rt) },
                    onOpenIncident = { id ->
                        viewModel.selectIncident(id)
                        navController.navigate(Routes.incidentDetail(id))
                    }
                )
            }

            composable(Routes.ALARMS) {
                AlarmsScreen(
                    alarmsState = alarmsState,
                    onSaveAlarm = { existingId, title, h, m, enabled, days, soundId, soundLabel, soundUri, vibrate, type, note ->
                        viewModel.saveAlarm(
                            context = context.applicationContext,
                            existingId = existingId,
                            title = title,
                            hour = h,
                            minute = m,
                            enabled = enabled,
                            repeatDays = days,
                            soundId = soundId,
                            soundLabel = soundLabel,
                            soundUri = soundUri,
                            vibrate = vibrate,
                            alarmType = type,
                            note = note
                        )
                    },
                    onToggleAlarm = { alarm, enabled ->
                        viewModel.toggleAlarm(context.applicationContext, alarm, enabled)
                    },
                    onDeleteAlarm = { alarmId ->
                        viewModel.deleteAlarm(context.applicationContext, alarmId)
                    }
                )
            }

            composable(Routes.ANALYTICS) {
                AnalyticsDashboardScreen(
                    incidentsState = incidentsState,
                    onMessage = { /* Feedback is handled via share chooser or toast */ }
                )
            }

            composable(Routes.PROFILE) {
                ProfileSettingsScreen(
                    userProfile = userProfile,
                    privateInfo = privateInfo,
                    themeMode = themeMode,
                    onThemeModeChange = { viewModel.setThemeMode(it) },
                    onSaveProfile = { dName, uname, role, dept, cId, bio, colorHex, iconName, recEmail, phone, nInc, nAlm, sGps ->
                        viewModel.saveUserProfile(
                            displayName = dName,
                            username = uname,
                            role = role,
                            department = dept,
                            campusId = cId,
                            bio = bio,
                            avatarColorHex = colorHex,
                            avatarIcon = iconName,
                            recoveryEmail = recEmail,
                            phone = phone,
                            notifyIncidents = nInc,
                            notifyAlarms = nAlm,
                            sharePreciseGps = sGps
                        )
                    },
                    onSeedDemoData = { viewModel.seedDemoRecords() }
                )
            }

            composable(Routes.REPORT) {
                ReportIncidentScreen(
                    onBack = { navController.popBackStack() },
                    onSubmittedOnline = { createdId ->
                        viewModel.selectIncident(createdId)
                        navController.navigate(Routes.AI_PROCESSING) {
                            popUpTo(Routes.HOME)
                        }
                    },
                    onQueuedOffline = { navController.popBackStack() },
                    onSaveDraft = { title, desc, cat, sev, bld, flr, rm, zn, lm, ind, lat, lng, acc, src ->
                        viewModel.saveIncidentDraft(title, desc, cat, sev, bld, flr, rm, zn, lm, ind, lat, lng, acc, src)
                    },
                    onSubmitReport = { title, desc, cat, sev, bld, flr, rm, zn, lm, ind, lat, lng, acc, src, atts ->
                        viewModel.submitIncident(
                            context = context.applicationContext,
                            title = title,
                            description = desc,
                            category = cat,
                            severity = sev,
                            building = bld,
                            floor = flr,
                            room = rm,
                            zone = zn,
                            landmark = lm,
                            indoor = ind,
                            latitude = lat,
                            longitude = lng,
                            accuracyMeters = acc,
                            locationSource = src,
                            attachments = atts,
                            onQueuedOffline = { navController.popBackStack() },
                            onSubmittedOnline = { createdId ->
                                viewModel.selectIncident(createdId)
                                navController.navigate(Routes.AI_PROCESSING) {
                                    popUpTo(Routes.HOME)
                                }
                            }
                        )
                    }
                )
            }

            composable(Routes.AI_PROCESSING) {
                val activeInc = incidents.firstOrNull { it.id == agentState.incidentId }
                AiProcessingScreen(
                    incident = activeInc,
                    agentState = agentState,
                    onRetry = { inc -> viewModel.runThreeAgentPipeline(inc, null) },
                    onViewIncidentDetail = { incId ->
                        viewModel.selectIncident(incId)
                        navController.navigate(Routes.incidentDetail(incId)) {
                            popUpTo(Routes.HOME)
                        }
                    },
                    onBackHome = {
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    }
                )
            }

            composable(Routes.NOTIFICATIONS) {
                NotificationsScreen(
                    notificationsState = notificationsState,
                    currentUserId = userId,
                    onBack = { navController.popBackStack() },
                    onOpenIncident = { incId ->
                        viewModel.selectIncident(incId)
                        navController.navigate(Routes.incidentDetail(incId))
                    },
                    onAcknowledge = { viewModel.acknowledgeNotification(it) }
                )
            }

            composable(
                route = Routes.INCIDENT_DETAIL,
                arguments = listOf(navArgument("incidentId") { type = NavType.StringType })
            ) { entry ->
                val incId = entry.arguments?.getString("incidentId").orEmpty()
                LaunchedEffect(incId) {
                    if (incId.isNotBlank()) viewModel.selectIncident(incId)
                }
                val inc = incidents.firstOrNull { it.id == incId }
                IncidentDetailScreen(
                    incident = inc,
                    timeline = selectedTimeline,
                    userProfile = userProfile,
                    onBack = { navController.popBackStack() },
                    onOfficialAction = { targetInc, newStatus, dept, rem, notes ->
                        viewModel.performOfficialAction(targetInc, newStatus, dept, rem, notes)
                    },
                    onMessage = { }
                )
            }
        }
    }
}
