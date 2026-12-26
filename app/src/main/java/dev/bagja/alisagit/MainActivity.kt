package dev.bagja.alisagit

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import dev.bagja.alisagit.data.model.NavBarPosition
import dev.bagja.alisagit.ui.components.AlisaGitBottomNavBar
import dev.bagja.alisagit.ui.components.AlisaGitNavigationRail
import dev.bagja.alisagit.ui.components.AlisaGitTopAppBar
import dev.bagja.alisagit.ui.components.FloatingFullScreenMenuButton
import dev.bagja.alisagit.ui.components.FloatingRamDebugOverlay
import dev.bagja.alisagit.ui.components.LandscapeSplitWorkspaceHost
import dev.bagja.alisagit.ui.components.LocalToastActionHandler
import dev.bagja.alisagit.ui.components.LocalToastConfig
import dev.bagja.alisagit.ui.components.LocalToastController
import dev.bagja.alisagit.data.database.WarehouseCategory
import dev.bagja.alisagit.data.database.WarehouseItem
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import dev.bagja.alisagit.ui.components.AlisaDynamicSplashScreen
import dev.bagja.alisagit.ui.components.LocalAppPerformance
import dev.bagja.alisagit.ui.components.LocalOverlayOpenReporter
import dev.bagja.alisagit.ui.components.PerformanceCustomizationSheet
import dev.bagja.alisagit.ui.components.rememberAutoHideBarState
import dev.bagja.alisagit.util.PerformancePolicyEngine
import dev.bagja.alisagit.util.readBatteryStatus
import dev.bagja.alisagit.ui.components.SmartCacheWarningDialog
import dev.bagja.alisagit.ui.components.ToastActionButton
import dev.bagja.alisagit.ui.components.ToastActionType
import dev.bagja.alisagit.ui.components.ToastController
import dev.bagja.alisagit.ui.components.ToastHost
import dev.bagja.alisagit.ui.components.ToastMessage
import dev.bagja.alisagit.ui.components.ToastType
import dev.bagja.alisagit.ui.components.UniversalFileEditorDialog
import dev.bagja.alisagit.ui.components.VerticalActionMenuSheet
import dev.bagja.alisagit.ui.components.WarehouseSheetModal
import dev.bagja.alisagit.ui.components.executeDefaultToastAction
import dev.bagja.alisagit.ui.components.formatCacheBytesReadable
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.screens.*
import dev.bagja.alisagit.ui.screens.settings.*
import dev.bagja.alisagit.ui.theme.KruzenGlassBackdrop
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.ui.theme.LocalKruzenUiTokens
import dev.bagja.alisagit.ui.theme.SqliteNexoraThemeController
import dev.bagja.alisagit.ui.theme.XIYUUploaderTheme
import dev.bagja.alisagit.ui.theme.toNexoraSettings
import dev.bagja.alisagit.ui.theme.withNexoraSettings
import dev.bagja.alisagit.util.IncomingShareHelper
import dev.bagja.alisagit.util.NotificationHelper
import dev.bagja.alisagit.util.OAuthHelper
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val appViewModel: AppStateViewModel by viewModels()
    private val pendingDeepLink = MutableStateFlow<Uri?>(null)
    private val pendingNavigateRoute = MutableStateFlow<String?>(null)
    private val pendingSharedUris = MutableStateFlow<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        setContent {
            val appConfig by appViewModel.repository.dbHelper.configState.collectAsState()
            val configuration = LocalConfiguration.current
            val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val activeProfile = if (isLandscape) appConfig.landscapeProfile else appConfig.portraitProfile
            XIYUUploaderTheme(
                themeSettings = appConfig.themeSettings,
                activeLayoutProfile = activeProfile
            ) {
                val palette = LocalKruzenPalette.current
                val tokens = LocalKruzenUiTokens.current
                val repository = appViewModel.repository
                val currentUser by repository.currentUser.collectAsState()
                val isDemoMode by repository.isDemoMode.collectAsState()
                val rateLimit by repository.rateLimit.collectAsState()
                val downloads by appViewModel.downloads.collectAsState()
                val warehouseItems by appViewModel.warehouseItems.collectAsState()
                val previewCacheBytes by appViewModel.previewCacheBytes.collectAsState()
                val showCacheWarningDialog by appViewModel.showCacheWarningDialog.collectAsState()
                val uploaderState by appViewModel.uploaderState.collectAsState()
                val quickUploadState by appViewModel.quickUploadState.collectAsState()
                val incomingUri by pendingDeepLink.collectAsState()
                val incomingRoute by pendingNavigateRoute.collectAsState()
                val sharedUris by pendingSharedUris.collectAsState()

                val snackbarHostState = remember { SnackbarHostState() }
                val toastController = remember { ToastController() }
                val saveableStateHolder = rememberSaveableStateHolder()

                var currentScreen by remember { mutableStateOf<Screen>(Screen.Dashboard) }
                var aboutReturnScreen by remember { mutableStateOf<Screen>(Screen.Dashboard) }
                var showMenuSheet by remember { mutableStateOf(false) }
                var showWarehouseSheet by remember { mutableStateOf(false) }
                var resumedWarehouseItem by remember { mutableStateOf<WarehouseItem?>(null) }
                var showExitConfirmDialog by remember { mutableStateOf(false) }
                var isFullScreen by rememberSaveable { mutableStateOf(false) }
                var unsavedWorkspaceTabs by remember { mutableStateOf<List<String>>(emptyList()) }

                val notifyTokenExpired: () -> Unit = {
                    toastController.notify(
                        title = "Autentikasi GitHub",
                        message = "Sesi GitHub kedaluwarsa",
                        detailText = "Ketuk Login untuk memperbarui token atau masuk ulang.",
                        type = ToastType.WARNING,
                        httpStatusCode = 401,
                        endpoint = "/rate_limit",
                        actionType = ToastActionType.OPEN_TOKEN_SETTINGS,
                        targetRoute = "login",
                        durationMs = 6500L
                    )
                }

                LaunchedEffect(currentUser?.login) {
                    appViewModel.refreshPreviewCacheBytes(checkWarning = true)
                    if (currentUser != null && !isDemoMode) {
                        appViewModel.pingGitHubTokenIfDue(onExpired = notifyTokenExpired)
                    }
                }

                LaunchedEffect(currentScreen) {
                    if (currentScreen == Screen.Upload && currentUser != null && !isDemoMode) {
                        appViewModel.pingGitHubTokenIfDue(onExpired = notifyTokenExpired)
                    }
                }

                val view = LocalView.current
                DisposableEffect(isFullScreen, appConfig.hideSystemBarsInFullscreen, view) {
                    val controller = WindowCompat.getInsetsController(window, view)
                    if (isFullScreen && appConfig.hideSystemBarsInFullscreen) {
                        controller.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                    onDispose {
                        if (isFullScreen) {
                            controller.show(WindowInsetsCompat.Type.systemBars())
                        }
                    }
                }

                fun setFullScreenMode(enable: Boolean) {
                    if (isFullScreen == enable) return
                    isFullScreen = enable
                    if (appConfig.enableFullscreenDynamicNotification) {
                        val hasUnsaved = unsavedWorkspaceTabs.isNotEmpty()
                        val unsavedSummary = if (hasUnsaved) {
                            " • ● Belum disimpan: ${unsavedWorkspaceTabs.joinToString(", ")}"
                        } else ""
                        if (enable) {
                            toastController.notify(
                                title = if (hasUnsaved) "Full-Screen (Ada Editan)" else null,
                                message = "⛶ Full-Screen Aktif • Tekan lama ☰ atau tekan Kembali untuk keluar",
                                detailText = if (hasUnsaved) {
                                    "Perubahan belum disimpan di ${unsavedWorkspaceTabs.joinToString(", ")} — ketuk untuk keluar & simpan"
                                } else null,
                                type = if (hasUnsaved) ToastType.WARNING else ToastType.INFO,
                                durationMs = if (hasUnsaved) 5000L else 3600L,
                                onRetry = if (hasUnsaved) { { setFullScreenMode(false) } } else null
                            )
                        } else {
                            toastController.notify(
                                title = if (hasUnsaved) "Keluar Full-Screen" else null,
                                message = "⧉ Keluar dari Full-Screen Mode$unsavedSummary",
                                type = if (hasUnsaved) ToastType.WARNING else ToastType.INFO,
                                durationMs = 3200L
                            )
                        }
                    }
                }

                val latestHttpError by repository.dbHelper.latestHttpError.collectAsState()
                var lastNotifiedError by remember { mutableStateOf(latestHttpError) }
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current

                val isFullScreenSettingsSubPage = currentScreen in setOf(
                    Screen.SettingsCredentials,
                    Screen.SettingsNotifications,
                    Screen.SettingsAppearance,
                    Screen.SettingsNetworkLogs,
                    Screen.SettingsDatabase,
                    Screen.SettingsSystemInfo,
                    Screen.About
                )

                val stagedCount = remember(uploaderState.entries, quickUploadState.entries) {
                    uploaderState.entries.count { it.isSelected } + quickUploadState.entries.count { it.isSelected }
                }

                var batteryStatus by remember { mutableStateOf(readBatteryStatus(context)) }
                var showCustomizationSheet by remember { mutableStateOf(false) }
                var isAdaptiveOverlayOpen by remember { mutableStateOf(false) }
                var showSplashOverlay by rememberSaveable { mutableStateOf(appConfig.enableSplashScreen) }

                val effectivePerf = remember(appConfig, batteryStatus) {
                    PerformancePolicyEngine.computeEffectivePerformance(
                        animationsEnabled = appConfig.enableGlobalAnimations,
                        savedAnimationSpeed = appConfig.animationSpeedScale,
                        targetFps = appConfig.targetRefreshFps,
                        autoPowerSaveEnabled = appConfig.autoPowerSaveEnabled,
                        powerSaveThresholdPercent = appConfig.powerSaveBatteryThreshold,
                        reduceBlurSaved = appConfig.reduceBlurEffects,
                        autoHideBarsEnabled = appConfig.autoHideBarsOnScroll,
                        layoutDensityMode = appConfig.layoutDensityMode,
                        customAppName = appConfig.customAppName,
                        appIconVariant = appConfig.appIconVariant,
                        enableSplashScreen = appConfig.enableSplashScreen,
                        batteryPercent = batteryStatus.first,
                        systemPowerSaveActive = batteryStatus.second
                    )
                }

                val autoHideState = rememberAutoHideBarState(
                    enabled = effectivePerf.autoHideBarsEnabled && !isFullScreenSettingsSubPage && !isFullScreen,
                    paused = showMenuSheet || showWarehouseSheet || showCustomizationSheet || isAdaptiveOverlayOpen || showExitConfirmDialog || showCacheWarningDialog,
                    resetKey = currentScreen.route
                )

                LaunchedEffect(
                    appConfig.enableDownloadSpeedLimit,
                    appConfig.downloadSpeedLimitKbps,
                    appConfig.enableUploadSpeedLimit,
                    appConfig.uploadSpeedLimitKbps
                ) {
                    dev.bagja.alisagit.util.BandwidthLimiter.updateDownloadLimit(
                        enabled = appConfig.enableDownloadSpeedLimit,
                        kbps = appConfig.downloadSpeedLimitKbps
                    )
                    dev.bagja.alisagit.util.BandwidthLimiter.updateUploadLimit(
                        enabled = appConfig.enableUploadSpeedLimit,
                        kbps = appConfig.uploadSpeedLimitKbps
                    )
                }

                // Clean CI/CD artifact cache when leaving CI/CD Monitor & run cooldown-guarded tab auto-refresh
                LaunchedEffect(currentScreen) {
                    if (currentScreen != Screen.CiCdMonitor) {
                        appViewModel.clearCiCdCache()
                    }
                    appViewModel.onWorkspaceScreenEntered(currentScreen.route)
                }

                LaunchedEffect(incomingRoute) {
                    incomingRoute?.let { route ->
                        currentScreen = routeToScreen(route) ?: Screen.Dashboard
                        pendingNavigateRoute.value = null
                    }
                }

                LaunchedEffect(incomingUri) {
                    incomingUri?.let { uri ->
                        processOAuthRedirect(uri, toastController) {
                            appViewModel.refreshDashboard()
                            appViewModel.refreshExplorerRepos(resetPath = false)
                            currentScreen = Screen.Dashboard
                        }
                        pendingDeepLink.value = null
                    }
                }

                LaunchedEffect(sharedUris) {
                    if (sharedUris.isNotEmpty()) {
                        val urisToProcess = sharedUris
                        pendingSharedUris.value = emptyList()
                        currentScreen = Screen.Upload
                        showMenuSheet = false
                        if (currentUser != null && !isDemoMode) {
                            appViewModel.pingGitHubTokenIfDue(onExpired = notifyTokenExpired)
                        }
                        appViewModel.enqueueIncomingSharedUris(
                            uris = urisToProcess,
                            sourceLabel = "Quick Upload (Share)",
                            onProgress = { stage, percent, detail ->
                                toastController.showProgress(stage, percent, detail)
                            },
                            onComplete = { result ->
                                val count = result.entries.size
                                val firstName = result.entries.firstOrNull()?.path ?: "berkas"
                                val skippedNote = if (result.skippedNames.isNotEmpty()) {
                                    " (${result.skippedNames.size} dilewati)"
                                } else ""
                                val legacyNote = if (uploaderState.entries.isNotEmpty()) {
                                    " Staging lama (${uploaderState.entries.size}) tetap aman & terpisah."
                                } else ""
                                toastController.showSuccess(
                                    if (count == 1) {
                                        "$firstName masuk ke antrean Quick Upload terpisah!$legacyNote$skippedNote"
                                    } else {
                                        "$count berkas masuk ke antrean Quick Upload terpisah!$legacyNote$skippedNote"
                                    }
                                )
                            },
                            onZipAwaitingChoice = { zipCount ->
                                toastController.showInfo(
                                    if (zipCount == 1) "File .zip diterima. Pilih Upload ZIP Utuh atau Ekstrak Dulu."
                                    else "$zipCount file .zip menunggu konfirmasi: Upload Utuh atau Ekstrak."
                                )
                            },
                            onError = { err ->
                                toastController.showError(err)
                            }
                        )
                    }
                }

                DisposableEffect(lifecycleOwner, toastController) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> {
                                toastController.isAppInBackground = false
                                batteryStatus = readBatteryStatus(context)
                            }
                            Lifecycle.Event.ON_STOP -> toastController.isAppInBackground = true
                            else -> {}
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                LaunchedEffect(latestHttpError) {
                    val err = latestHttpError
                    if (err != null && err !== lastNotifiedError) {
                        lastNotifiedError = err
                        if (appConfig.enableLogErrorAdvisor &&
                            appConfig.enableFloatingToastEngine &&
                            appConfig.enableHttpErrorFloatingToast
                        ) {
                            toastController.notifyFromHttpError(err)
                        }
                    }
                }

                val toastActionHandler: (ToastMessage, ToastActionButton) -> Unit = remember(context, toastController) {
                    { toast, action ->
                        executeDefaultToastAction(context, toast, action, toastController) { route ->
                            showMenuSheet = false
                            currentScreen = routeToScreen(route) ?: Screen.Dashboard
                        }
                    }
                }

                if (currentScreen != Screen.Dashboard && !isFullScreenSettingsSubPage) {
                    BackHandler {
                        currentScreen = Screen.Dashboard
                    }
                } else if (currentScreen == Screen.Dashboard && !isFullScreen && !isFullScreenSettingsSubPage) {
                    BackHandler {
                        showExitConfirmDialog = true
                    }
                }

                CompositionLocalProvider(
                    LocalToastController provides toastController,
                    LocalToastConfig provides appConfig,
                    LocalToastActionHandler provides toastActionHandler,
                    LocalAppPerformance provides effectivePerf,
                    LocalOverlayOpenReporter provides { open -> isAdaptiveOverlayOpen = open }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        KruzenGlassBackdrop()

                        val useLeftRail = !isFullScreenSettingsSubPage && (
                            (isLandscape && activeProfile.enableNavigationRail) ||
                                (!isLandscape && activeProfile.navPosition == NavBarPosition.LEFT_RAIL)
                            )
                        val splitEligibleScreens = setOf(Screen.Dashboard, Screen.RepoExplorer, Screen.Upload)
                        val useLandscapeSplit = isLandscape &&
                            activeProfile.enableSplitView &&
                            !isFullScreenSettingsSubPage &&
                            currentScreen in splitEligibleScreens

                        Row(modifier = Modifier.fillMaxSize()) {
                            AnimatedVisibility(
                                visible = useLeftRail && !isFullScreen,
                                enter = expandHorizontally() + fadeIn(),
                                exit = shrinkHorizontally() + fadeOut()
                            ) {
                                AlisaGitNavigationRail(
                                    currentScreen = currentScreen.route,
                                    isMenuOpen = showMenuSheet,
                                    stagedCount = stagedCount,
                                    onNavigate = { screen ->
                                        showMenuSheet = false
                                        currentScreen = screen
                                    },
                                    onOpenMenu = { showMenuSheet = true }
                                )
                            }

                            val showChromeTop = !isFullScreenSettingsSubPage && !isFullScreen
                            val showChromeBottom = !isFullScreenSettingsSubPage && !useLeftRail && !isFullScreen
                            val density = LocalDensity.current
                            val barAnimMs = effectivePerf.scaledDurationMs(220)
                            val barHideFraction by animateFloatAsState(
                                targetValue = if (autoHideState.barsVisible) 0f else 1f,
                                animationSpec = tween(durationMillis = barAnimMs),
                                label = "autoHideBarsFraction"
                            )
                            var topBarHeightPx by remember { mutableIntStateOf(0) }
                            var bottomBarHeightPx by remember { mutableIntStateOf(0) }

                            val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                            val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                            val fallbackTopBarDp = (if (isLandscape) 48.dp else 56.dp) + statusBarTopDp
                            val fallbackBottomBarDp = 80.dp + navBarBottomDp

                            val measuredTopBarDp = with(density) {
                                if (topBarHeightPx > 0) topBarHeightPx.toDp() else fallbackTopBarDp
                            }
                            val measuredBottomBarDp = with(density) {
                                if (bottomBarHeightPx > 0) bottomBarHeightPx.toDp() else fallbackBottomBarDp
                            }

                            // Expand viewport to fill the entire screen smoothly when bars hide (no blank Scaffold gaps!)
                            val contentTopPadding = if (showChromeTop) {
                                lerp(measuredTopBarDp, statusBarTopDp, barHideFraction)
                            } else 0.dp
                            val contentBottomPadding = if (showChromeBottom) {
                                lerp(measuredBottomBarDp, navBarBottomDp, barHideFraction)
                            } else 0.dp
                            val innerPadding = PaddingValues(
                                top = contentTopPadding,
                                bottom = contentBottomPadding
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clipToBounds()
                                    .nestedScroll(autoHideState.nestedScrollConnection)
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    if (useLandscapeSplit) {
                                        LandscapeSplitWorkspaceHost(
                                            appViewModel = appViewModel,
                                            currentUser = currentUser,
                                            activeProfile = activeProfile,
                                            persistedTabsCache = appConfig.recentTabsCache,
                                            isFullScreen = isFullScreen,
                                            onUnsavedTabsChanged = { unsavedWorkspaceTabs = it },
                                            onPersistTabsCache = { tabs ->
                                                lifecycleScope.launch {
                                                    val latest = repository.dbHelper.configState.value
                                                    if (latest.recentTabsCache != tabs) {
                                                        repository.dbHelper.saveConfig(latest.copy(recentTabsCache = tabs))
                                                    }
                                                }
                                            },
                                            onSplitRatioCommit = { ratio ->
                                                lifecycleScope.launch {
                                                    val latest = repository.dbHelper.configState.value
                                                    repository.dbHelper.saveConfig(
                                                        latest.copy(
                                                            landscapeProfile = latest.landscapeProfile.copy(splitRatio = ratio).sanitized()
                                                        )
                                                    )
                                                }
                                            },
                                            onNavigateExternal = { target -> currentScreen = target },
                                            modifier = Modifier.padding(innerPadding)
                                        )
                                    } else {
                                // Zero-reset navigation: saveable state + persistent AppStateViewModel
                                saveableStateHolder.SaveableStateProvider(key = currentScreen.route) {
                                    when (currentScreen) {
                                        Screen.Home -> HomeScreen(
                                            currentUser = currentUser,
                                            onNavigate = { currentScreen = it },
                                            modifier = Modifier.padding(innerPadding)
                                        )
                                    Screen.Dashboard -> DashboardScreen(
                                        appViewModel = appViewModel,
                                        currentUser = currentUser,
                                        onNavigate = { currentScreen = it },
                                        modifier = Modifier.padding(innerPadding)
                                    )
                                    Screen.RepoExplorer -> RepoExplorerScreen(
                                        appViewModel = appViewModel,
                                        currentUser = currentUser,
                                        onNavigate = { currentScreen = it },
                                        modifier = Modifier.padding(innerPadding)
                                    )
                                    Screen.WorkflowRelease -> WorkflowReleaseScreen(
                                        appViewModel = appViewModel,
                                        currentUser = currentUser,
                                        onNavigate = { currentScreen = it },
                                        modifier = Modifier.padding(innerPadding)
                                    )
                                    Screen.CiCdMonitor -> CiCdMonitorScreen(
                                        appViewModel = appViewModel,
                                        onNavigateToSecrets = { repo ->
                                            appViewModel.syncSelectedRepoToWorkflows(repo, tabIndex = 3)
                                            currentScreen = Screen.WorkflowRelease
                                        },
                                        onNavigate = { currentScreen = it },
                                        modifier = Modifier.padding(innerPadding)
                                    )
                                    Screen.Upload -> UploadScreen(
                                        appViewModel = appViewModel,
                                        currentUser = currentUser,
                                        onNavigate = { currentScreen = it },
                                        modifier = Modifier.padding(innerPadding)
                                    )
                                    Screen.Downloads -> DownloadsScreen(
                                        appViewModel = appViewModel,
                                        onNavigate = { currentScreen = it },
                                        modifier = Modifier.padding(innerPadding)
                                    )
                                    Screen.Login -> LoginScreen(
                                        repository = repository,
                                        currentUser = currentUser,
                                        onNavigate = { target ->
                                            if (target == Screen.Dashboard) {
                                                appViewModel.refreshDashboard()
                                                appViewModel.refreshExplorerRepos(resetPath = false)
                                            }
                                            currentScreen = target
                                        },
                                        modifier = Modifier.padding(innerPadding)
                                    )
                                    Screen.SettingsHub -> SettingsHubScreen(
                                        repository = repository,
                                        currentUser = currentUser,
                                        onNavigate = { target ->
                                            if (target == Screen.About) {
                                                aboutReturnScreen = Screen.SettingsHub
                                            }
                                            currentScreen = target
                                        },
                                        onLogoutConfirmed = {
                                            repository.logout()
                                            toastController.showInfo("Sesi GitHub diputuskan.")
                                            currentScreen = Screen.Login
                                        },
                                        appViewModel = appViewModel,
                                        modifier = Modifier.padding(innerPadding)
                                    )
                                    Screen.SettingsCredentials -> SettingsCredentialsScreen(
                                        repository = repository,
                                        onBack = { currentScreen = Screen.SettingsHub },
                                        appViewModel = appViewModel,
                                        modifier = Modifier
                                            .padding(innerPadding)
                                            .navigationBarsPadding()
                                    )
                                    Screen.SettingsNotifications -> SettingsNotificationsScreen(
                                        repository = repository,
                                        onBack = { currentScreen = Screen.SettingsHub },
                                        modifier = Modifier
                                            .padding(innerPadding)
                                            .navigationBarsPadding()
                                    )
                                    Screen.SettingsAppearance -> SettingsAppearanceScreen(
                                        repository = repository,
                                        onNavigate = { currentScreen = it },
                                        onBack = { currentScreen = Screen.SettingsHub },
                                        modifier = Modifier
                                            .padding(innerPadding)
                                            .navigationBarsPadding()
                                    )
                                    Screen.SettingsNetworkLogs -> SettingsNetworkLogsScreen(
                                        repository = repository,
                                        onNavigate = { currentScreen = it },
                                        onBack = { currentScreen = Screen.SettingsHub },
                                        modifier = Modifier
                                            .padding(innerPadding)
                                            .navigationBarsPadding()
                                    )
                                    Screen.SettingsDatabase -> SettingsDatabaseScreen(
                                        repository = repository,
                                        onBack = { currentScreen = Screen.SettingsHub },
                                        modifier = Modifier
                                            .padding(innerPadding)
                                            .navigationBarsPadding()
                                    )
                                    Screen.SettingsSystemInfo -> SettingsSystemInfoScreen(
                                        repository = repository,
                                        currentUser = currentUser,
                                        onLogoutConfirmed = {
                                            repository.logout()
                                            toastController.showInfo("Sesi GitHub diputuskan.")
                                            currentScreen = Screen.Login
                                        },
                                        onBack = { currentScreen = Screen.SettingsHub },
                                        modifier = Modifier
                                            .padding(innerPadding)
                                            .navigationBarsPadding()
                                    )
                                    Screen.About -> AboutScreen(
                                        appConfig = appConfig,
                                        onBack = { currentScreen = aboutReturnScreen },
                                        modifier = Modifier
                                            .padding(innerPadding)
                                            .navigationBarsPadding()
                                    )
                                    Screen.Appearance -> {
                                        val nxController = remember(appConfig.themeSettings) {
                                            SqliteNexoraThemeController(
                                                settings = appConfig.themeSettings.toNexoraSettings(),
                                                onPersist = { updatedNx ->
                                                    lifecycleScope.launch {
                                                        val latest = repository.dbHelper.configState.value
                                                        repository.dbHelper.saveConfig(
                                                            latest.copy(
                                                                themeSettings = latest.themeSettings.withNexoraSettings(
                                                                    nx = updatedNx,
                                                                    nexoraEnabled = true
                                                                )
                                                            )
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                        NexoraAppearanceScreen(
                                            controller = nxController,
                                            nexoraBridgeEnabled = appConfig.themeSettings.nexoraEnabled,
                                            onToggleNexoraBridge = { enabled ->
                                                lifecycleScope.launch {
                                                    val latest = repository.dbHelper.configState.value
                                                    repository.dbHelper.saveConfig(
                                                        latest.copy(
                                                            themeSettings = latest.themeSettings.copy(nexoraEnabled = enabled)
                                                        )
                                                    )
                                                }
                                            },
                                            onBack = { currentScreen = Screen.SettingsAppearance },
                                            modifier = Modifier.padding(innerPadding)
                                        )
                                        }
                                    }
                                }
                                }
                                }

                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = contentBottomPadding + 8.dp)
                                )

                                if (showChromeTop) {
                                    AlisaGitTopAppBar(
                                        currentUser = currentUser,
                                        isDemoMode = isDemoMode,
                                        rateLimit = rateLimit,
                                        onOpenMenu = { showMenuSheet = true },
                                        onNavigate = { screen ->
                                            currentScreen = screen
                                        },
                                        isCompactLandscape = isLandscape,
                                        enableLongPressFullscreen = appConfig.enableHamburgerLongPressFullscreen,
                                        onToggleFullScreen = { setFullScreenMode(!isFullScreen) },
                                        warehouseCount = warehouseItems.size,
                                        onOpenWarehouse = { showWarehouseSheet = true },
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .onSizeChanged { topBarHeightPx = it.height }
                                            .graphicsLayer {
                                                translationY = -barHideFraction * topBarHeightPx.toFloat()
                                            }
                                    )
                                }

                                if (showChromeBottom) {
                                    AlisaGitBottomNavBar(
                                        currentScreen = currentScreen.route,
                                        isMenuOpen = showMenuSheet,
                                        stagedCount = stagedCount,
                                        onNavigate = { screen ->
                                            showMenuSheet = false
                                            currentScreen = screen
                                        },
                                        onOpenMenu = { showMenuSheet = true },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .onSizeChanged { bottomBarHeightPx = it.height }
                                            .graphicsLayer {
                                                translationY = barHideFraction * bottomBarHeightPx.toFloat()
                                            }
                                    )
                                }
                            }
                        }

                        if (showMenuSheet) {
                            VerticalActionMenuSheet(
                                currentScreen = currentScreen.route,
                                currentUser = currentUser,
                                isDemoMode = isDemoMode,
                                rateLimit = rateLimit,
                                downloadsCount = downloads.size,
                                themeSettings = appConfig.themeSettings,
                                onUpdateThemeSettings = { updatedTheme ->
                                    lifecycleScope.launch {
                                        repository.dbHelper.saveConfig(
                                            appConfig.copy(themeSettings = updatedTheme)
                                        )
                                    }
                                },
                                onNavigate = { screen ->
                                    showMenuSheet = false
                                    if (screen == Screen.About) {
                                        aboutReturnScreen = currentScreen
                                    }
                                    currentScreen = screen
                                },
                                onLogoutConfirmed = {
                                    repository.logout()
                                    toastController.showInfo("Sesi GitHub diputuskan.")
                                    currentScreen = Screen.Login
                                },
                                onDismiss = { showMenuSheet = false },
                                enableAboutMenuShortcut = appConfig.enableAboutMenuShortcut,
                                isFullScreen = isFullScreen,
                                isLandscape = isLandscape,
                                fsShowAllTabsPortrait = appConfig.fsShowAllTabsPortrait,
                                fsShowAllTabsLandscape = appConfig.fsShowAllTabsLandscape,
                                fsVisibleTabKeys = appConfig.fsVisibleTabKeys,
                                onUpdateFullScreenTabPrefs = { allPortrait, allLandscape, keys ->
                                    lifecycleScope.launch {
                                        val latest = repository.dbHelper.configState.value
                                        repository.dbHelper.saveConfig(
                                            latest.copy(
                                                fsShowAllTabsPortrait = allPortrait,
                                                fsShowAllTabsLandscape = allLandscape,
                                                fsVisibleTabsCsv = keys.joinToString(",")
                                            )
                                        )
                                    }
                                },
                                mainMenuMode = dev.bagja.alisagit.util.MainMenuDisplayMode.fromId(appConfig.mainMenuMode),
                                enableMenuDragDrop = appConfig.enableMenuDragDrop,
                                mainMenuOrderCsv = appConfig.mainMenuOrderCsv,
                                onReorderMenuItems = { newKeys ->
                                    lifecycleScope.launch {
                                        val latest = repository.dbHelper.configState.value
                                        repository.dbHelper.saveConfig(
                                            latest.copy(
                                                mainMenuOrderCsv = dev.bagja.alisagit.util.MainMenuOrderHelper.serializeOrder(newKeys)
                                            )
                                        )
                                    }
                                },
                                warehouseCount = warehouseItems.size,
                                onOpenWarehouse = {
                                    showMenuSheet = false
                                    showWarehouseSheet = true
                                },
                                onOpenCustomization = {
                                    showMenuSheet = false
                                    showCustomizationSheet = true
                                }
                            )
                        }

                        if (showCustomizationSheet) {
                            PerformanceCustomizationSheet(
                                configState = appConfig,
                                onUpdateConfig = { transform ->
                                    lifecycleScope.launch {
                                        val latest = repository.dbHelper.configState.value
                                        repository.dbHelper.saveConfig(transform(latest))
                                    }
                                },
                                onDismiss = { showCustomizationSheet = false }
                            )
                        }

                        if (showSplashOverlay && appConfig.enableSplashScreen) {
                            AlisaDynamicSplashScreen(
                                appName = effectivePerf.appName,
                                variant = effectivePerf.iconVariant,
                                effectiveAnimScale = effectivePerf.effectiveAnimationScale,
                                onFinished = { showSplashOverlay = false }
                            )
                        }

                        if (showWarehouseSheet) {
                            WarehouseSheetModal(
                                items = warehouseItems,
                                onResumeItem = { item ->
                                    showWarehouseSheet = false
                                    when (item.category) {
                                        WarehouseCategory.EDIT_CODE,
                                        WarehouseCategory.ZIP_REVIEW -> {
                                            if (item.payloadContent.isNotEmpty()) {
                                                resumedWarehouseItem = item
                                            } else {
                                                currentScreen = Screen.RepoExplorer
                                            }
                                        }
                                        WarehouseCategory.PENDING_UPLOAD,
                                        WarehouseCategory.STAGING,
                                        WarehouseCategory.COMMIT_DRAFT -> {
                                            currentScreen = Screen.Upload
                                            toastController.showInfo("Melanjutkan draf ${item.title}")
                                        }
                                    }
                                },
                                onDeleteItem = { id -> appViewModel.deleteWarehouseItem(id) },
                                onClearAll = { appViewModel.clearWarehouse() },
                                onDismiss = { showWarehouseSheet = false }
                            )
                        }

                        val activeDraft = resumedWarehouseItem
                        if (activeDraft != null) {
                            UniversalFileEditorDialog(
                                fileName = activeDraft.title,
                                filePath = activeDraft.targetPath.ifBlank { activeDraft.title },
                                initialBytes = activeDraft.payloadContent.toByteArray(Charsets.UTF_8),
                                allowRemoteCommit = false,
                                repoFullNameHint = activeDraft.repoFullName,
                                branchHint = activeDraft.branch,
                                onDismiss = { resumedWarehouseItem = null },
                                onSaveBytes = { newBytes, msg ->
                                    val updatedText = newBytes.toString(Charsets.UTF_8)
                                    appViewModel.saveToWarehouse(
                                        title = activeDraft.title,
                                        category = activeDraft.category,
                                        repoFullName = activeDraft.repoFullName,
                                        branch = activeDraft.branch,
                                        targetPath = activeDraft.targetPath,
                                        payloadContent = updatedText,
                                        commitMessage = msg,
                                        existingId = activeDraft.id
                                    )
                                    toastController.showSuccess("Draf ${activeDraft.title} diperbarui di Gudang Proyek")
                                    resumedWarehouseItem = null
                                }
                            )
                        }

                        if (showCacheWarningDialog) {
                            SmartCacheWarningDialog(
                                currentBytes = previewCacheBytes,
                                limitMb = appConfig.previewCacheLimitMb,
                                onClearNow = {
                                    appViewModel.clearPreviewCache { freed ->
                                        toastController.showSuccess("Temporary cache dibersihkan (${formatCacheBytesReadable(freed)})")
                                    }
                                },
                                onLater = { appViewModel.dismissCacheWarningDialog() }
                            )
                        }

                        if (showExitConfirmDialog) {
                            androidx.compose.material3.AlertDialog(
                                onDismissRequest = { showExitConfirmDialog = false },
                                title = { androidx.compose.material3.Text("Keluar dari AlisaGit?") },
                                text = {
                                    val cacheNote = if (previewCacheBytes > 0L) {
                                        "Temporary cache pratinjau (${formatCacheBytesReadable(previewCacheBytes)}) akan dibersihkan otomatis saat keluar."
                                    } else {
                                        "Apakah kamu yakin ingin menutup aplikasi AlisaGit?"
                                    }
                                    androidx.compose.material3.Text(cacheNote)
                                },
                                confirmButton = {
                                    androidx.compose.material3.TextButton(
                                        onClick = {
                                            showExitConfirmDialog = false
                                            appViewModel.clearPreviewCacheSynchronously()
                                            finish()
                                        }
                                    ) {
                                        androidx.compose.material3.Text("Keluar")
                                    }
                                },
                                dismissButton = {
                                    androidx.compose.material3.TextButton(
                                        onClick = { showExitConfirmDialog = false }
                                    ) {
                                        androidx.compose.material3.Text("Batal")
                                    }
                                }
                            )
                        }

                        AnimatedVisibility(
                            visible = isFullScreen && !isFullScreenSettingsSubPage,
                            enter = fadeIn() + scaleIn(initialScale = 0.85f),
                            exit = fadeOut() + scaleOut(targetScale = 0.85f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .then(
                                    if (appConfig.hideSystemBarsInFullscreen) Modifier else Modifier.statusBarsPadding()
                                )
                                .padding(8.dp)
                        ) {
                            FloatingFullScreenMenuButton(
                                hasUnsavedChanges = unsavedWorkspaceTabs.isNotEmpty(),
                                enableLongPressFullscreen = appConfig.enableHamburgerLongPressFullscreen,
                                onOpenMenu = { showMenuSheet = true },
                                onExitFullScreen = { setFullScreenMode(false) }
                            )
                        }

                        // Priority BackHandler: exits Full-Screen Mode only, without leaving screen/app
                        BackHandler(enabled = isFullScreen) {
                            setFullScreenMode(false)
                        }

                        val dynamicToastTop = if (isFullScreen || isFullScreenSettingsSubPage) {
                            10.dp
                        } else if (autoHideState.barsVisible) {
                            64.dp
                        } else {
                            14.dp
                        }
                        val dynamicToastBottom = if (isFullScreen || isFullScreenSettingsSubPage || useLeftRail) {
                            16.dp
                        } else if (autoHideState.barsVisible) {
                            82.dp
                        } else {
                            20.dp
                        }
                        FloatingRamDebugOverlay(
                            visible = appConfig.enableFloatingRamDebug,
                            savedXFraction = appConfig.floatingRamOverlayXFraction,
                            savedYFraction = appConfig.floatingRamOverlayYFraction,
                            onPositionChanged = { x, y ->
                                lifecycleScope.launch {
                                    val latest = repository.dbHelper.configState.value
                                    repository.dbHelper.saveConfig(
                                        latest.copy(
                                            floatingRamOverlayXFraction = x,
                                            floatingRamOverlayYFraction = y
                                        )
                                    )
                                }
                            },
                            onDismissSwitch = {
                                lifecycleScope.launch {
                                    val latest = repository.dbHelper.configState.value
                                    repository.dbHelper.saveConfig(latest.copy(enableFloatingRamDebug = false))
                                }
                            }
                        )

                        ToastHost(
                            controller = toastController,
                            configState = appConfig,
                            topPadding = dynamicToastTop,
                            bottomBarClearance = dynamicToastBottom,
                            onActionTriggered = toastActionHandler
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        if (IncomingShareHelper.isShareOrViewIntent(intent)) {
            val uris = IncomingShareHelper.extractUrisFromIntent(intent)
            if (uris.isNotEmpty()) {
                pendingSharedUris.value = uris
                intent.action = null
                intent.data = null
                intent.clipData = null
                intent.removeExtra(Intent.EXTRA_STREAM)
                return
            }
        }

        intent.data?.let { uri ->
            handleDeepLink(uri)
        }
        val targetRoute = intent.getStringExtra(NotificationHelper.EXTRA_NAVIGATE_TO)
        if (!targetRoute.isNullOrBlank()) {
            pendingNavigateRoute.value = targetRoute
            intent.removeExtra(NotificationHelper.EXTRA_NAVIGATE_TO)
        }
    }

    private fun handleDeepLink(uri: Uri) {
        if ((uri.scheme == "kruzenlab" || uri.scheme == "xiyu") && uri.host == "oauth-callback") {
            pendingDeepLink.value = uri
        }
    }

    private fun processOAuthRedirect(
        uri: Uri,
        toastController: ToastController,
        onSuccess: () -> Unit
    ) {
        val code = uri.getQueryParameter("code")
        val accessToken = uri.getQueryParameter("access_token")
        val error = uri.getQueryParameter("error_description") ?: uri.getQueryParameter("error")

        if (!error.isNullOrBlank()) {
            toastController.showError("Gagal otorisasi GitHub: $error")
            return
        }

        if (!accessToken.isNullOrBlank()) {
            lifecycleScope.launch {
                appViewModel.repository.loginWithToken(accessToken, isOAuth = true).fold(
                    onSuccess = { profile ->
                        toastController.showSuccess("Berhasil masuk sebagai @${profile.login} via Chrome!")
                        onSuccess()
                    },
                    onFailure = { err ->
                        toastController.showError("Gagal memuat profil: ${err.localizedMessage}")
                    }
                )
            }
            return
        }

        if (!code.isNullOrBlank()) {
            val clientId = OAuthHelper.getClientId(this)
            val clientSecret = OAuthHelper.getClientSecret(this)

            lifecycleScope.launch {
                toastController.showProgress("Menukarkan kode otorisasi GitHub...", 35)
                OAuthHelper.exchangeCodeForToken(clientId, clientSecret, code).fold(
                    onSuccess = { token ->
                        toastController.showProgress("Memuat profil GitHub...", 75)
                        appViewModel.repository.loginWithToken(token, isOAuth = true).fold(
                            onSuccess = { profile ->
                                toastController.showSuccess("Berhasil masuk sebagai @${profile.login} via Chrome!")
                                onSuccess()
                            },
                            onFailure = { err ->
                                toastController.showError("Gagal memuat profil: ${err.localizedMessage}")
                            }
                        )
                    },
                    onFailure = { err ->
                        toastController.showError("Gagal tukar kode OAuth: ${err.localizedMessage}")
                    }
                )
            }
        }
    }
}
