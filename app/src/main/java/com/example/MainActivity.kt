package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.ActiveAuthSession
import com.example.data.local.ActivePortalSession
import com.example.data.local.AppThemeMode
import com.example.data.local.PreferencesStore
import com.example.data.remote.CenterRepository
import com.example.domain.model.AssessmentTest
import com.example.domain.model.ParentPortalSnapshot
import com.example.domain.model.StudentAnalytics
import com.example.domain.model.StudentRecord
import com.example.domain.model.TestMode
import com.example.domain.update.AppUpdateChecker
import com.example.notifications.AppNotificationHelper
import com.example.notifications.NotificationSettings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TalimTopBar
import com.example.ui.components.WinterFrostBackdrop
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GroupsScreen
import com.example.ui.screens.HomeworkScreen
import com.example.ui.screens.MenuDestination
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OmrScannerScreen
import com.example.ui.screens.OnlineTestRunnerScreen
import com.example.ui.screens.ParentPortalContent
import com.example.ui.screens.ParentPortalHostScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.RankingScreen
import com.example.ui.screens.RaschAnalysisScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudentDetailScreen
import com.example.ui.screens.StudentsScreen
import com.example.ui.screens.TestsScreen
import com.example.ui.theme.TalimNazoratiTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SessionData
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

enum class BottomTab(
    val route: String,
    val labelUz: String,
    val icon: ImageVector
) {
    HOME("tab_home", "Bosh sahifa", Icons.Default.Home),
    PROFILE("tab_profile", "Profil", Icons.Default.Person),
    RANKING("tab_ranking", "Reyting", Icons.Default.EmojiEvents),
    MESSAGES("tab_messages", "Xabarlar", Icons.Default.Notifications),
    REPORT("tab_report", "Hisobot", Icons.Default.Assessment)
}

class MainActivity : ComponentActivity() {
    private val pendingOpenTab = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppNotificationHelper.ensureChannels(this)
        pendingOpenTab.value = intent?.getStringExtra(AppNotificationHelper.EXTRA_OPEN_TAB)
        setContent {
            val context = LocalContext.current
            val prefs = remember(context) { PreferencesStore(context.applicationContext) }
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = AppThemeMode.SYSTEM)
            val openTab by pendingOpenTab.collectAsStateWithLifecycle()
            TalimNazoratiTheme(themeMode = themeMode) {
                AppContent(
                    pendingOpenTab = openTab,
                    onConsumeOpenTab = { pendingOpenTab.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingOpenTab.value = intent.getStringExtra(AppNotificationHelper.EXTRA_OPEN_TAB)
    }
}

@Composable
fun AppContent(
    pendingOpenTab: String? = null,
    onConsumeOpenTab: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { PreferencesStore(context.applicationContext) }
    val repository = remember(context) { CenterRepository(context.applicationContext) }

    var hasNotifPermission by remember {
        mutableStateOf(AppNotificationHelper.hasNotificationPermission(context))
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = AppNotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || AppNotificationHelper.hasNotificationPermission(context)
    }
    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotifPermission = true
        }
    }

    val portalSession by prefs.activePortalSession.collectAsStateWithLifecycle(initialValue = ActivePortalSession())
    val authSession by prefs.activeAuthSession.collectAsStateWithLifecycle(initialValue = ActiveAuthSession())
    val notificationSettings by prefs.notificationSettings.collectAsStateWithLifecycle(initialValue = NotificationSettings())
    var parentAuthFlowInFlight by remember { mutableStateOf(false) }

    val hasPortalSession = portalSession.portalKey.isNotBlank()
    val hasRoleSession = (authSession.role == "ADMIN" || authSession.role == "TEACHER") &&
        authSession.centerId.isNotBlank()

    if (parentAuthFlowInFlight || (!hasPortalSession && !hasRoleSession)) {
        AuthScreen(
            onBeforeTeacherSignIn = { prefs.clearParentPortalSession() },
            onAuthSuccess = {},
            onParentAuthFlowStateChanged = { inFlight -> parentAuthFlowInFlight = inFlight },
            onVerifyAdminCode = { code, newCenterName ->
                val result = repository.verifyOrCreateAdminAccess(code, newCenterName)
                if (result.isSuccess) {
                    val (centerId, adminKey) = result.getOrThrow()
                    prefs.saveAdminSession(centerId, adminKey)
                    Result.success(Unit)
                } else {
                    Result.failure(result.exceptionOrNull() ?: IllegalStateException("Kirish amalga oshmadi"))
                }
            },
            onVerifyParentPortal = { login, code ->
                val result = repository.verifyParentPortal(login, code)
                if (result.isSuccess) {
                    val (portalKey, snapshot) = result.getOrThrow()
                    prefs.saveParentPortalSession(portalKey, snapshot.portalLogin)
                    Result.success(Unit)
                } else {
                    Result.failure(result.exceptionOrNull() ?: IllegalStateException("Kirish amalga oshmadi"))
                }
            },
            onVerifyTeacherInvite = { login, code ->
                val result = repository.verifyAndClaimTeacherInvite(login, code)
                if (result.isSuccess) {
                    val invite = result.getOrThrow()
                    prefs.saveTeacherSession(invite.centerId, invite.claimedUid)
                    Result.success(Unit)
                } else {
                    Result.failure(result.exceptionOrNull() ?: IllegalStateException("Kirish amalga oshmadi"))
                }
            }
        )
    } else if (hasPortalSession) {
        key(portalSession.portalKey) {
            var isOnline by remember { mutableStateOf(MainViewModel.isDeviceOnline(context)) }
            DisposableEffect(context) {
                val unregister = MainViewModel.registerNetworkMonitor(context) { online -> isOnline = online }
                onDispose { unregister() }
            }
            var didPromptPortalPerm by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                if (!didPromptPortalPerm && !hasNotifPermission && notificationSettings.enabled) {
                    didPromptPortalPerm = true
                    requestNotificationPermission()
                }
            }
            var retryTrigger by remember { mutableStateOf(0) }
            var portalError by remember { mutableStateOf<String?>(null) }
            val portalFlow = remember(portalSession.portalKey, retryTrigger) {
                repository.observeParentPortal(portalSession.portalKey)
                    .catch { err ->
                        portalError = err.localizedMessage ?: "Kabinet ma'lumotlarini o'qishda xatolik"
                        emit(null)
                    }
            }
            val snapshot by portalFlow.collectAsStateWithLifecycle(initialValue = null)

            LaunchedEffect(snapshot, notificationSettings.enabled, notificationSettings.portalLiveAlertsEnabled) {
                val snap = snapshot ?: return@LaunchedEffect
                val digest = AppNotificationHelper.computePortalDigest(snap)
                val previous = notificationSettings.lastPortalDigest
                if (previous.isBlank()) {
                    prefs.updateLastPortalDigest(digest)
                } else if (digest != previous) {
                    if (notificationSettings.enabled && notificationSettings.portalLiveAlertsEnabled) {
                        val change = AppNotificationHelper.extractPortalChangeNotification(previous, snap)
                        if (change != null) {
                            val (title, body, type) = change
                            AppNotificationHelper.showCustomNotification(
                                context = context,
                                notificationId = (snap.id + digest).hashCode().let { kotlin.math.abs(it) % 800000 + 2000 },
                                channelId = AppNotificationHelper.channelIdForType(type),
                                title = title,
                                body = body,
                                categoryLabel = type.labelUz,
                                openTabRoute = AppNotificationHelper.TAB_PORTAL_ALERTS,
                                postSummary = false
                            )
                        }
                    }
                    prefs.updateLastPortalDigest(digest)
                }
            }

            var portalInitialTab by remember { mutableStateOf(0) }
            LaunchedEffect(pendingOpenTab) {
                if (pendingOpenTab == AppNotificationHelper.TAB_PORTAL_ALERTS) {
                    portalInitialTab = 3
                    onConsumeOpenTab()
                }
            }

            ParentPortalHostScreen(
                snapshot = snapshot,
                isLoading = snapshot == null && portalError == null,
                errorMessage = portalError,
                isOnline = isOnline,
                hasNotificationPermission = hasNotifPermission,
                portalLiveAlertsEnabled = notificationSettings.portalLiveAlertsEnabled,
                initialTab = portalInitialTab,
                onRequestNotificationPermission = requestNotificationPermission,
                onTogglePortalLiveAlerts = { enabled ->
                    scope.launch {
                        prefs.saveNotificationSettings(notificationSettings.copy(portalLiveAlertsEnabled = enabled))
                    }
                },
                onSendTestPortalNotification = {
                    if (!hasNotifPermission) {
                        requestNotificationPermission()
                    } else {
                        AppNotificationHelper.showTestNotification(context)
                    }
                },
                onExitPortal = {
                    scope.launch { prefs.clearAllRoleSessions() }
                },
                onRetry = {
                    portalError = null
                    retryTrigger++
                }
            )
        }
    } else {
        val sessionUserId = if (authSession.role == "TEACHER") {
            authSession.accessKey.ifBlank { "claimed_teacher" }
        } else {
            "admin_${authSession.centerId}"
        }
        key(authSession.centerId, authSession.role, sessionUserId) {
            AuthenticatedAppShell(
                currentUserId = sessionUserId,
                hasNotificationPermission = hasNotifPermission,
                onRequestNotificationPermission = requestNotificationPermission,
                pendingOpenTab = pendingOpenTab,
                onConsumeOpenTab = onConsumeOpenTab
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    pendingOpenTab: String? = null,
    onConsumeOpenTab: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { PreferencesStore(context.applicationContext) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                MainViewModel(
                    repository = CenterRepository(app),
                    preferencesStore = PreferencesStore(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    DisposableEffect(context) {
        viewModel.updateNetworkStatus(MainViewModel.isDeviceOnline(context))
        val unregister = MainViewModel.registerNetworkMonitor(context) { online ->
            viewModel.updateNetworkStatus(online)
        }
        onDispose { unregister() }
    }

    val uiState by viewModel.sessionState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val omrScanResult by viewModel.omrScanResult.collectAsStateWithLifecycle()
    val lastAttempt by viewModel.lastAttemptResult.collectAsStateWithLifecycle()
    val telegramConfig by viewModel.telegramConfig.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val notificationSettings by viewModel.notificationSettings.collectAsStateWithLifecycle()
    val conflicts by viewModel.conflicts.collectAsStateWithLifecycle()
    val latestBackup by viewModel.latestBackup.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()

    var didPromptPermission by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!didPromptPermission && !hasNotificationPermission && notificationSettings.enabled) {
            didPromptPermission = true
            onRequestNotificationPermission()
        }
    }

    val dispatchedNotificationIds = remember { mutableSetOf<String>() }
    var baselineInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(uiState, notificationSettings) {
        val success = uiState as? UiState.Success ?: return@LaunchedEffect
        val list = success.data.notifications
        if (!baselineInitialized) {
            baselineInitialized = true
            if (notificationSettings.lastSeenNotificationEpoch == 0L) {
                val baseline = list.maxOfOrNull { it.createdAtEpoch } ?: 1L
                viewModel.recordLastSeenNotificationEpoch(baseline)
                return@LaunchedEffect
            }
        }
        val fresh = AppNotificationHelper.filterNewUnreadNotifications(
            notifications = list,
            lastSeenEpoch = notificationSettings.lastSeenNotificationEpoch,
            alreadyDispatchedIds = dispatchedNotificationIds,
            settings = notificationSettings
        )
        if (fresh.isNotEmpty()) {
            fresh.takeLast(4).forEach { record ->
                AppNotificationHelper.showRecordNotification(context, record, notificationSettings)
            }
            fresh.forEach { dispatchedNotificationIds.add(it.id) }
            viewModel.recordLastSeenNotificationEpoch(fresh.maxOf { it.createdAtEpoch })
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: BottomTab.HOME.route

    var activeOnlineTest by remember { mutableStateOf<Pair<AssessmentTest, StudentRecord>?>(null) }
    var activeStudentDetailId by remember { mutableStateOf<String?>(null) }
    var activePortalPreview by remember { mutableStateOf<StudentAnalytics?>(null) }
    var activeOmrTestId by remember { mutableStateOf<String?>(null) }

    fun navigateToMenu(dest: MenuDestination) {
        val target = when (dest) {
            MenuDestination.STUDENTS -> BottomTab.PROFILE.route
            MenuDestination.REPORTS -> BottomTab.REPORT.route
            else -> dest.route
        }
        navController.navigate(target) {
            launchSingleTop = true
        }
    }

    fun navigateBottomTab(tab: BottomTab) {
        activeOnlineTest = null
        activePortalPreview = null
        activeStudentDetailId = null
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(pendingOpenTab) {
        if (pendingOpenTab == AppNotificationHelper.TAB_MESSAGES) {
            navigateBottomTab(BottomTab.MESSAGES)
            onConsumeOpenTab()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val isTopLevelTab = BottomTab.entries.any { it.route == currentRoute } &&
            activeOnlineTest == null &&
            activePortalPreview == null &&
            (useRail || activeStudentDetailId == null)

        val screenTitle = when {
            activeOnlineTest != null -> "Onlayn test: ${activeOnlineTest!!.first.title}"
            activePortalPreview != null -> "Ota-ona kabineti (ko'rib chiqish)"
            !useRail && activeStudentDetailId != null -> "O'quvchi shaxsiy profili"
            currentRoute == BottomTab.HOME.route -> "TA'LIM NAZORATI"
            currentRoute == BottomTab.PROFILE.route -> "O'quvchilar va Profillar"
            currentRoute == BottomTab.RANKING.route -> "Umumiy Reyting"
            currentRoute == BottomTab.MESSAGES.route -> "Xabarlar"
            currentRoute == BottomTab.REPORT.route -> "Hisobotlar"
            else -> MenuDestination.entries.firstOrNull { it.route == currentRoute }?.titleUz ?: "TA'LIM NAZORATI"
        }

        val unreadCount = (uiState as? UiState.Success)?.data?.dashboard?.unreadNotifications ?: 0

        WinterFrostBackdrop(showSnow = true) {
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TalimTopBar(
                        title = screenTitle,
                        isOnline = isOnline,
                        onBack = if (!isTopLevelTab) {
                            {
                                when {
                                    activeOnlineTest != null -> activeOnlineTest = null
                                    activePortalPreview != null -> activePortalPreview = null
                                    !useRail && activeStudentDetailId != null -> activeStudentDetailId = null
                                    else -> navController.popBackStack()
                                }
                            }
                        } else null
                    )
                },
                bottomBar = {
                    if (!useRail && activeOnlineTest == null) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            BottomTab.entries.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateBottomTab(tab) },
                                    icon = {
                                        if (tab == BottomTab.MESSAGES && unreadCount > 0) {
                                            BadgedBox(badge = { Badge { Text(unreadCount.toString()) } }) {
                                                Icon(tab.icon, contentDescription = tab.labelUz)
                                            }
                                        } else {
                                            Icon(tab.icon, contentDescription = tab.labelUz)
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = tab.labelUz,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("bottom_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && activeOnlineTest == null) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            BottomTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = currentRoute == tab.route,
                                    onClick = { navigateBottomTab(tab) },
                                    icon = {
                                        if (tab == BottomTab.MESSAGES && unreadCount > 0) {
                                            BadgedBox(badge = { Badge { Text(unreadCount.toString()) } }) {
                                                Icon(tab.icon, contentDescription = tab.labelUz)
                                            }
                                        } else {
                                            Icon(tab.icon, contentDescription = tab.labelUz)
                                        }
                                    },
                                    label = { Text(tab.labelUz) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (val state = uiState) {
                            is UiState.Loading -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator()
                                        Spacer(Modifier.height(10.dp))
                                        Text("Ma'lumotlar yuklanmoqda...", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }

                            is UiState.Error -> {
                                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(state.message, color = MaterialTheme.colorScheme.error)
                                        Button(
                                            onClick = { viewModel.initializeSession() },
                                            modifier = Modifier.testTag("session_retry_button")
                                        ) {
                                            Text("Qayta urinish")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch { prefs.clearAllRoleSessions() }
                                            },
                                            modifier = Modifier.testTag("session_error_signout_button")
                                        ) {
                                            Text("Kirish sahifasiga qaytish")
                                        }
                                    }
                                }
                            }

                            is UiState.Success -> {
                                val data = state.data
                                val activeOverlayMode = when {
                                    activeOnlineTest != null -> 1
                                    activePortalPreview != null -> 3
                                    !useRail && activeStudentDetailId != null -> 2
                                    else -> 0
                                }

                                AnimatedContent(
                                    targetState = activeOverlayMode,
                                    transitionSpec = {
                                        (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 12 }) togetherWith
                                            (fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { -it / 16 })
                                    },
                                    label = "overlay_transition"
                                ) { mode ->
                                    when (mode) {
                                        1 -> {
                                            val pair = activeOnlineTest
                                            if (pair != null) {
                                                val (test, student) = pair
                                                BackHandler { activeOnlineTest = null }
                                                OnlineTestRunnerScreen(
                                                    test = test,
                                                    student = student,
                                                    onSubmit = { attemptKey, answers ->
                                                        viewModel.submitTestAttempt(
                                                            attemptKey = attemptKey,
                                                            test = test,
                                                            student = student,
                                                            mode = TestMode.ONLAYN,
                                                            answers = answers
                                                        )
                                                        activeOnlineTest = null
                                                    }
                                                )
                                            }
                                        }

                                        3 -> {
                                            val previewTarget = activePortalPreview
                                            BackHandler { activePortalPreview = null }
                                            if (previewTarget != null) {
                                                val previewSnapshot = remember(data, previewTarget.student.id) {
                                                    buildPreviewPortalSnapshot(data, previewTarget)
                                                }
                                                ParentPortalContent(
                                                    snapshot = previewSnapshot,
                                                    isPreviewMode = true
                                                )
                                            }
                                        }

                                        2 -> {
                                            val analytics = data.studentAnalytics.firstOrNull { it.student.id == activeStudentDetailId }
                                            BackHandler { activeStudentDetailId = null }
                                            if (analytics != null) {
                                                StudentDetailScreen(
                                                    analytics = analytics,
                                                    data = data,
                                                    onDelete = { id ->
                                                        viewModel.deleteStudent(id)
                                                        activeStudentDetailId = null
                                                    },
                                                    onRegeneratePortalCode = viewModel::regenerateStudentPortalCredentials,
                                                    onPreviewParentPortal = { targetAnalytics ->
                                                        activePortalPreview = targetAnalytics
                                                    },
                                                    onBuildInviteText = { st ->
                                                        viewModel.buildParentInviteText(st, data.center.name)
                                                    },
                                                    onShowMessage = viewModel::showMessage
                                                )
                                            } else {
                                                activeStudentDetailId = null
                                            }
                                        }

                                        else -> {
                                            NavHost(
                                                navController = navController,
                                                startDestination = BottomTab.HOME.route,
                                                enterTransition = {
                                                    fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 14 }
                                                },
                                                exitTransition = {
                                                    fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { -it / 18 }
                                                },
                                                popEnterTransition = {
                                                    fadeIn(tween(220)) + slideInHorizontally(tween(240)) { -it / 14 }
                                                },
                                                popExitTransition = {
                                                    fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { it / 14 }
                                                }
                                            ) {
                                                composable(BottomTab.HOME.route) {
                                                    DashboardScreen(
                                                        data = data,
                                                        onNavigateMenu = ::navigateToMenu
                                                    )
                                                }
                                                composable(BottomTab.PROFILE.route) {
                                                    if (useRail) {
                                                        // Canonical List-Detail on Tablet / Expanded widths (600dp+)
                                                        val selectedAnalytics = data.studentAnalytics.firstOrNull {
                                                            it.student.id == activeStudentDetailId
                                                        } ?: data.studentAnalytics.firstOrNull()
                                                        Row(modifier = Modifier.fillMaxSize()) {
                                                            Box(modifier = Modifier.weight(0.45f).fillMaxHeight()) {
                                                                StudentsScreen(
                                                                    data = data,
                                                                    onOpenStudentDetail = { id -> activeStudentDetailId = id },
                                                                    onSaveStudent = { ex, name, phone, pPhone, grp, subj, date, fee, disc, login, code ->
                                                                        viewModel.saveStudent(ex, name, phone, pPhone, grp, subj, date, fee, disc, login, code)
                                                                    }
                                                                )
                                                            }
                                                            Box(modifier = Modifier.weight(0.55f).fillMaxHeight()) {
                                                                if (selectedAnalytics != null) {
                                                                    StudentDetailScreen(
                                                                        analytics = selectedAnalytics,
                                                                        data = data,
                                                                        onDelete = { id ->
                                                                            viewModel.deleteStudent(id)
                                                                            if (activeStudentDetailId == id) activeStudentDetailId = null
                                                                        },
                                                                        onRegeneratePortalCode = viewModel::regenerateStudentPortalCredentials,
                                                                        onPreviewParentPortal = { targetAnalytics ->
                                                                            activePortalPreview = targetAnalytics
                                                                        },
                                                                        onBuildInviteText = { st ->
                                                                            viewModel.buildParentInviteText(st, data.center.name)
                                                                        },
                                                                        onShowMessage = viewModel::showMessage
                                                                    )
                                                                } else {
                                                                    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                                                        EmptyStateCard(
                                                                            title = "O'quvchini tanlang",
                                                                            subtitle = "Profil tafsilotlarini ko'rish uchun chap ro'yxatdan o'quvchi tanlang."
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    } else {
                                                        StudentsScreen(
                                                            data = data,
                                                            onOpenStudentDetail = { id -> activeStudentDetailId = id },
                                                            onSaveStudent = { ex, name, phone, pPhone, grp, subj, date, fee, disc, login, code ->
                                                                viewModel.saveStudent(ex, name, phone, pPhone, grp, subj, date, fee, disc, login, code)
                                                            }
                                                        )
                                                    }
                                                }
                                                composable(BottomTab.RANKING.route) {
                                                    RankingScreen(
                                                        data = data,
                                                        onOpenStudent = { id -> activeStudentDetailId = id }
                                                    )
                                                }
                                                composable(BottomTab.MESSAGES.route) {
                                                    NotificationsScreen(
                                                        data = data,
                                                        notificationSettings = notificationSettings,
                                                        hasSystemPermission = hasNotificationPermission,
                                                        onRequestPermission = onRequestNotificationPermission,
                                                        onMarkRead = viewModel::markNotificationRead,
                                                        onMarkAllRead = {
                                                            viewModel.markAllNotificationsRead()
                                                            AppNotificationHelper.cancelAll(context)
                                                        },
                                                        onSendTelegram = viewModel::sendManualTelegramAlert,
                                                        onGenerateDebtAlerts = viewModel::triggerDebtReminders,
                                                        onSendDailySummary = viewModel::triggerSmartDailySummary,
                                                        onSendTestNotification = {
                                                            if (!hasNotificationPermission) {
                                                                onRequestNotificationPermission()
                                                                viewModel.showMessage("Avval bildirishnomalarga ruxsat bering.")
                                                            } else {
                                                                AppNotificationHelper.showTestNotification(context)
                                                                viewModel.showMessage("Sinov bildirishnomasi yuborildi!")
                                                            }
                                                        }
                                                    )
                                                }
                                                composable(BottomTab.REPORT.route) {
                                                    ReportsScreen(
                                                        data = data,
                                                        onExportFile = { kind, asExcel ->
                                                            viewModel.exportReportFile(context, kind, asExcel)
                                                        }
                                                    )
                                                }
                                                composable(MenuDestination.ADMIN_PANEL.route) {
                                                    AdminPanelScreen(
                                                        data = data,
                                                        onSaveTeacher = viewModel::saveManagedTeacher,
                                                        onRegenerateTeacherCode = viewModel::regenerateTeacherCode,
                                                        onToggleTeacherActive = viewModel::toggleTeacherActive,
                                                        onDeleteTeacher = viewModel::deleteManagedTeacher,
                                                        onSendBroadcast = viewModel::sendAdminBroadcast,
                                                        onBuildInviteText = { teacher ->
                                                            viewModel.buildTeacherInviteText(teacher, data.center.name)
                                                        },
                                                        onUpdateAdminCode = viewModel::updateAdminCode,
                                                        onShowMessage = viewModel::showMessage
                                                    )
                                                }
                                                composable(MenuDestination.GROUPS.route) {
                                                    GroupsScreen(
                                                        data = data,
                                                        onSaveGroup = { grp, name, subj, tName, days, time, assignedT ->
                                                            viewModel.saveGroup(grp, name, subj, tName, days, time, assignedT)
                                                        }
                                                    )
                                                }
                                                composable(MenuDestination.ATTENDANCE.route) {
                                                    AttendanceScreen(
                                                        data = data,
                                                        onMarkAttendance = viewModel::markAttendance
                                                    )
                                                }
                                                composable(MenuDestination.HOMEWORK.route) {
                                                    HomeworkScreen(
                                                        data = data,
                                                        onSaveHomework = viewModel::saveHomework
                                                    )
                                                }
                                                composable(MenuDestination.TESTS.route) {
                                                    TestsScreen(
                                                        data = data,
                                                        lastAttempt = lastAttempt,
                                                        onClearLastAttempt = viewModel::clearLastAttempt,
                                                        onCreateTest = viewModel::createTest,
                                                        onImportFromFile = { uri, mime, cb ->
                                                            viewModel.importQuestionsFromFile(context, uri, mime, cb)
                                                        },
                                                        onStartOnlineTest = { test, student ->
                                                            activeOnlineTest = test to student
                                                        },
                                                        onOpenOmrScanner = { test ->
                                                            activeOmrTestId = test.id
                                                            viewModel.clearOmrScan()
                                                            navigateToMenu(MenuDestination.OMR)
                                                        },
                                                        onPrintOmrPdf = { test ->
                                                            viewModel.generateOmrSheetPdf(context, test)
                                                        }
                                                    )
                                                }
                                                composable(MenuDestination.OMR.route) {
                                                    OmrScannerScreen(
                                                        data = data,
                                                        initialTestId = activeOmrTestId,
                                                        scanResult = omrScanResult,
                                                        onScanBitmap = viewModel::scanOmrBitmap,
                                                        onClearScan = viewModel::clearOmrScan,
                                                        onConfirmSubmit = { attemptKey, test, student, answers, uncertain ->
                                                            viewModel.submitTestAttempt(
                                                                attemptKey = attemptKey,
                                                                test = test,
                                                                student = student,
                                                                mode = TestMode.QOGOZ_OMR,
                                                                answers = answers,
                                                                uncertainQuestions = uncertain
                                                            )
                                                        }
                                                    )
                                                }
                                                composable(MenuDestination.RASCH.route) {
                                                    RaschAnalysisScreen(
                                                        data = data,
                                                        onSelectTest = viewModel::selectRaschTest
                                                    )
                                                }
                                                composable(MenuDestination.PAYMENTS.route) {
                                                    PaymentsScreen(
                                                        data = data,
                                                        onRecordPayment = viewModel::recordPayment,
                                                        onTriggerDebtReminders = viewModel::triggerDebtReminders
                                                    )
                                                }
                                                composable(MenuDestination.SETTINGS.route) {
                                                    SettingsScreen(
                                                        data = data,
                                                        themeMode = themeMode,
                                                        telegramConfig = telegramConfig,
                                                        notificationSettings = notificationSettings,
                                                        hasSystemPermission = hasNotificationPermission,
                                                        conflicts = conflicts,
                                                        latestBackup = latestBackup,
                                                        onSelectThemeMode = viewModel::saveThemeMode,
                                                        onUpdateNotificationSettings = viewModel::updateNotificationSettings,
                                                        onRequestNotificationPermission = onRequestNotificationPermission,
                                                        onSendTestNotification = {
                                                            if (!hasNotificationPermission) {
                                                                onRequestNotificationPermission()
                                                                viewModel.showMessage("Avval bildirishnomalarga ruxsat bering.")
                                                            } else {
                                                                AppNotificationHelper.showTestNotification(context)
                                                                viewModel.showMessage("Sinov bildirishnomasi yuborildi!")
                                                            }
                                                        },
                                                        onSaveWeights = viewModel::updateSettingsWeights,
                                                        onAddTeacher = viewModel::addTeacher,
                                                        onSwitchCenter = viewModel::switchCenter,
                                                        onSaveTelegram = viewModel::saveTelegramSettings,
                                                        onCreateBackup = viewModel::createBackupNow,
                                                        onResolveConflict = viewModel::resolveConflict,
                                                        onSyncAllPortals = viewModel::syncAllStudentPortals,
                                                        availableUpdate = availableUpdate,
                                                        isCheckingUpdate = isCheckingUpdate,
                                                        onCheckForUpdates = { repo ->
                                                            viewModel.checkForUpdates(manual = true, overrideGithubRepo = repo)
                                                        },
                                                        onSaveUpdateConfig = viewModel::saveUpdateConfig,
                                                        onSignOut = {
                                                            scope.launch { prefs.clearAllRoleSessions() }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingUpdate = availableUpdate
    if (pendingUpdate != null && pendingUpdate.hasUpdate) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { viewModel.dismissUpdatePrompt() },
            title = { Text("Yangi versiya tayyor: ${pendingUpdate.latestVersionName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Joriy versiya: v${pendingUpdate.currentVersionName}. Yangi APK versiyasi chiqdi.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (pendingUpdate.releaseNotes.isNotBlank()) {
                        Text(
                            text = pendingUpdate.releaseNotes,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppUpdateChecker.openUpdateInBrowser(context, pendingUpdate.downloadUrl)
                        viewModel.dismissUpdatePrompt()
                    },
                    modifier = Modifier.testTag("update_dialog_confirm_button")
                ) {
                    Text("Yangilash")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { viewModel.dismissUpdatePrompt() },
                    modifier = Modifier.testTag("update_dialog_later_button")
                ) {
                    Text("Keyinroq")
                }
            }
        )
    }
}

private fun buildPreviewPortalSnapshot(
    data: SessionData,
    analytics: StudentAnalytics
): ParentPortalSnapshot {
    val st = analytics.student
    val stuAttempts = data.attempts.filter { it.studentId == st.id }.sortedByDescending { it.submittedAtEpoch }
    val stuAtt = data.attendance.filter { it.studentId == st.id }.sortedByDescending { it.date }
    val stuHw = data.homework.filter { it.studentId == st.id }.sortedByDescending { it.assignedDate }
    val stuPay = data.payments.filter { it.studentId == st.id }.sortedByDescending { it.paymentDate }
    val stuAlerts = data.notifications.filter { it.studentId == st.id || it.studentId.isBlank() }
        .sortedByDescending { it.createdAtEpoch }
    val teacherName = data.groups.firstOrNull { it.id == st.groupId }?.teacherName.orEmpty()
        .ifBlank { data.profile.displayName }

    return ParentPortalSnapshot(
        id = st.portalKey,
        centerId = data.center.id,
        centerName = data.center.name,
        studentId = st.id,
        studentName = st.fullName,
        groupName = st.groupName,
        subject = st.subject,
        teacherName = teacherName,
        enrolledDate = st.enrolledDate,
        portalLogin = st.portalLogin.ifBlank { "oldindan.korish" },
        parentPortalEnabled = data.center.parentPortalEnabled,
        overallRatingScore = analytics.overallRatingScore,
        averageTestPercent = analytics.averageTestPercent,
        attendancePercent = analytics.attendancePercent,
        homeworkCompletionPercent = analytics.homeworkCompletionPercent,
        averageReadinessScore = analytics.averageReadinessScore,
        raschTheta = analytics.raschTheta ?: 0.0,
        hasRaschTheta = analytics.raschTheta != null,
        raschLevelUz = analytics.raschLevelUz,
        presentCount = analytics.presentCount.toLong(),
        absentCount = analytics.absentCount.toLong(),
        lateCount = analytics.lateCount.toLong(),
        excusedCount = analytics.excusedCount.toLong(),
        currentMonthDue = analytics.currentMonthDue,
        currentMonthPaid = analytics.currentMonthPaid,
        currentMonthDebt = analytics.currentMonthDebt,
        testScoresHistory = stuAttempts.sortedBy { it.submittedAtEpoch }.takeLast(30).map { it.percentage },
        recentTestsJson = JSONArray(
            stuAttempts.take(12).map { a ->
                JSONObject().apply {
                    put("title", a.testTitle)
                    put("mode", a.modeEnum().labelUz)
                    put("correct", a.correctCount)
                    put("total", a.correctCount + a.wrongCount)
                    put("pct", a.percentage)
                    put("theta", a.raschTheta)
                    put("wrong", a.wrongQuestions.joinToString(", "))
                }
            }
        ).toString(),
        recentAttendanceJson = JSONArray(
            stuAtt.take(15).map { att ->
                JSONObject().apply {
                    put("date", att.date)
                    put("status", att.statusEnum().labelUz)
                    put("statusKey", att.status)
                    put("note", att.note)
                }
            }
        ).toString(),
        recentHomeworkJson = JSONArray(
            stuHw.take(12).map { hw ->
                JSONObject().apply {
                    put("date", hw.assignedDate)
                    put("title", hw.title)
                    put("status", hw.statusEnum().labelUz)
                    put("statusKey", hw.completionStatus)
                    put("score", hw.readinessScore)
                    put("comment", hw.teacherComment)
                }
            }
        ).toString(),
        recentPaymentsJson = JSONArray(
            stuPay.take(12).map { p ->
                JSONObject().apply {
                    put("date", p.paymentDate)
                    put("month", p.monthKey)
                    put("amount", p.paidAmount)
                    put("debt", p.debtAmount)
                    put("type", p.typeEnum().labelUz)
                    put("note", p.note)
                }
            }
        ).toString(),
        recentAlertsJson = JSONArray(
            stuAlerts.take(10).map { n ->
                JSONObject().apply {
                    put("type", n.typeEnum().labelUz)
                    put("title", n.title)
                    put("message", n.message)
                }
            }
        ).toString()
    )
}
