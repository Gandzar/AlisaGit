package dev.bagja.alisagit.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.model.UserProfile
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.ControlPanelMode
import dev.bagja.alisagit.util.MasterSettingsCategoryDef
import dev.bagja.alisagit.util.SettingsLayoutMode
import dev.bagja.alisagit.util.SettingsMasterCatalog
import dev.bagja.alisagit.util.SettingsTabLabelStyle
import dev.bagja.alisagit.util.SettingsTabPosition
import dev.bagja.alisagit.util.SmartCacheManager
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsHubScreen(
    repository: GitHubRepository,
    currentUser: UserProfile?,
    onNavigate: (Screen) -> Unit,
    onLogoutConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    appViewModel: AppStateViewModel? = null
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val perf = LocalAppPerformance.current
    val toastController = LocalToastController.current
    val settingsContext = LocalContext.current

    val networkLogs by repository.dbHelper.recentLogs.collectAsState()
    val latestHttpError by repository.dbHelper.latestHttpError.collectAsState()
    val commitHistory by repository.dbHelper.commitHistory.collectAsState()
    val configState by repository.dbHelper.configState.collectAsState()
    val warehouseItems by repository.dbHelper.warehouseItems.collectAsState()
    val repoWebhooks by repository.dbHelper.repoWebhooks.collectAsState()
    val activeGlobalRepo by (appViewModel?.activeGlobalRepo?.collectAsState() ?: remember { mutableStateOf(null) })
    val isGlobalRefreshingRepos by (appViewModel?.isRefreshingRepos?.collectAsState() ?: remember { mutableStateOf(false) })
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var expandedCategoryIds by remember { mutableStateOf(setOf<String>()) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var previewCacheBytes by remember { mutableStateOf(0L) }
    var showSettingsWarehouseSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        previewCacheBytes = withContext(Dispatchers.IO) {
            SmartCacheManager.getTotalCacheBytes(settingsContext)
        }
    }

    BackHandler { onNavigate(Screen.Dashboard) }

    fun updateConfigImmediate(transform: (AppConfigEntity) -> AppConfigEntity) {
        scope.launch {
            val latest = repository.dbHelper.configState.value
            repository.dbHelper.saveConfig(transform(latest))
        }
    }

    val allCategories = SettingsMasterCatalog.categories
    val filteredCategories = remember(searchQuery) {
        SettingsMasterCatalog.filterCategories(searchQuery)
    }

    val layoutMode = SettingsLayoutMode.fromId(configState.settingsLayoutMode)
    val tabPosition = SettingsTabPosition.fromId(configState.settingsTabPosition)
    val tabLabelStyle = SettingsTabLabelStyle.fromId(configState.settingsTabLabelStyle)
    val isSearching = searchQuery.isNotBlank()

    var activeTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val clampedTabIndex = activeTabIndex.coerceIn(0, (allCategories.size - 1).coerceAtLeast(0))
    val tabScrollState = rememberScrollState()
    val accordionScrollState = rememberScrollState()
    val searchScrollState = rememberScrollState()

    fun iconForCategory(id: String): ImageVector = when (id) {
        "account_session" -> Icons.Rounded.Key
        "appearance_layout" -> Icons.Rounded.Palette
        "notif_anim_perf" -> Icons.Rounded.Speed
        "storage_cache_db" -> Icons.Rounded.Storage
        "network_logs_diag" -> Icons.Rounded.NetworkCheck
        "about_app" -> Icons.Rounded.AutoAwesome
        else -> Icons.Rounded.Tune
    }

    fun badgeForCategory(id: String): Pair<String?, Boolean> = when (id) {
        "account_session" -> {
            val txt = if (configState.enableAutoPingSession) "Auto-Ping ON" else "Auto-Ping OFF"
            txt to false
        }
        "appearance_layout" -> {
            val panelMode = ControlPanelMode.fromId(configState.controlPanelGlobalMode)
            val txt = if (panelMode == ControlPanelMode.NORMAL) perf.density.label else panelMode.label
            txt to false
        }
        "notif_anim_perf" -> {
            val txt = if (configState.enableFloatingToastEngine) {
                "${configState.notificationStyleMode.label} • ${configState.targetRefreshFps} FPS"
            } else {
                "Toast OFF • ${configState.targetRefreshFps} FPS"
            }
            txt to false
        }
        "storage_cache_db" -> {
            val txt = if (commitHistory.isNotEmpty()) "${commitHistory.size} commit" else "${configState.previewCacheLimitMb} MB"
            txt to false
        }
        "network_logs_diag" -> {
            when {
                latestHttpError != null -> "Error ${latestHttpError?.statusCode}" to true
                networkLogs.isNotEmpty() -> "${networkLogs.size} log" to false
                else -> null to false
            }
        }
        else -> null to false
    }

    val horizontalPadding = if (tokens.isCompact) 14.dp else 18.dp
    val showTabLayout = !isSearching && layoutMode == SettingsLayoutMode.TAB

    @Composable
    fun HeaderAndSearchBlock(includeOuterHorizontalPadding: Boolean) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (includeOuterHorizontalPadding) {
                        Modifier.padding(horizontal = horizontalPadding, vertical = 12.dp)
                    } else {
                        Modifier
                    }
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PENGATURAN & CONTROL CENTER",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.rose,
                        letterSpacing = 1.4.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Setelan ${perf.appName}",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark,
                        maxLines = 2
                    )
                    ThinHighlightText(
                        text = if (layoutMode == SettingsLayoutMode.TAB) {
                            "BY KRUZENLAB - GANDZAR DEVELOPER · Mode Tab (${tabPosition.label}) aktif."
                        } else {
                            "BY KRUZENLAB - GANDZAR DEVELOPER · Mode Daftar/Accordion awal aktif."
                        },
                        color = palette.textMuted
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    RefreshIconButton(
                        isRefreshing = false,
                        contentDescription = "Sinkronkan SQLite Backend",
                        onClick = {
                            repository.dbHelper.refreshAllSynchronously()
                            toastController.showSuccess("Status sesi & SQLite backend disinkronkan")
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_settings_header_btn")
                    )
                    IconButton(
                        onClick = { onNavigate(Screen.Dashboard) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_hub_to_dashboard_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke Dashboard",
                            tint = palette.dark
                        )
                    }
                }
            }

            // Quick Header Switch: Mode Tab (Default) <-> Daftar Awal (Accordion)
            SettingsHeaderLayoutToggleBar(
                currentMode = layoutMode,
                tabPosition = tabPosition,
                onSelectMode = { nextMode ->
                    if (nextMode != layoutMode) {
                        updateConfigImmediate { it.copy(settingsLayoutMode = nextMode.id) }
                        toastController.showSuccess("Tata letak Pengaturan: ${nextMode.label}")
                    }
                }
            )

            // Top Search Bar Pencarian Setelan
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari setelan (mis. FPS, poni, 401, tab, SD card...)", fontSize = 12.5.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Cari Setelan", tint = palette.rose) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus Pencarian", tint = palette.textMuted)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(tokens.cardCornerRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search_input")
            )
        }
    }

    @Composable
    fun RenderMasterCategoryContent(categoryId: String) {
        when (categoryId) {
                    "account_session" -> {
                        SettingsSubRouteRow(
                            title = "Kustomisasi Kredensial & Sesi",
                            subtitle = "SESSION_PASSWORD, OAuth Client ID/Secret, API Base URL, Default Repo/Branch",
                            icon = Icons.Default.Key,
                            testTag = "settings_item_credentials",
                            onClick = { onNavigate(Screen.SettingsCredentials) }
                        )
                        SettingsSwitchRow(
                            title = "Auto-Ping Sesi GitHub",
                            subtitle = "Cek token diam-diam ke /rate_limit (HTTP 200 silent / alert HTTP 401 non-blocking).",
                            checked = configState.enableAutoPingSession,
                            onCheckedChange = { on -> updateConfigImmediate { it.copy(enableAutoPingSession = on) } },
                            testTagName = "settings_hub_switch_auto_ping"
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onNavigate(Screen.Login) },
                                colors = palette.outlinedActionColors(palette.dark),
                                border = palette.outlinedActionBorder(),
                                shape = RoundedCornerShape(tokens.smallCornerRadius),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_manage_account_btn")
                            ) {
                                Icon(Icons.Default.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (currentUser != null) "Kelola Akun" else "Login GitHub", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (currentUser != null) {
                                Button(
                                    onClick = { showLogoutConfirm = true },
                                    colors = palette.outlinedActionColors(
                                        desiredContentColor = palette.error,
                                        containerColor = palette.error.copy(alpha = 0.16f)
                                    ),
                                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_hub_logout_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Logout", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    "appearance_layout" -> {
                        SettingsHubLayoutCustomizationCard(
                            configState = configState,
                            onUpdateConfig = ::updateConfigImmediate
                        )
                        HorizontalDivider(color = palette.border)
                        SettingsSubRouteRow(
                            title = "Tema & Tampilan UI (GLASS_DARK / Nexora)",
                            subtitle = "Palet tonal dark, skala teks, warna hex, profil Portrait/Landscape & Full-Screen",
                            icon = Icons.Default.Palette,
                            testTag = "settings_item_appearance",
                            onClick = { onNavigate(Screen.SettingsAppearance) }
                        )
                        HorizontalDivider(color = palette.border)
                        AdaptiveControlPanelSettingsSection(
                            configState = configState,
                            onUpdateConfig = ::updateConfigImmediate
                        )
                        HorizontalDivider(color = palette.border)
                        DensityAndBrandingSection(
                            configState = configState,
                            onUpdateConfig = ::updateConfigImmediate
                        )
                        HorizontalDivider(color = palette.border)
                        MainMenuSettingsCard(
                            configState = configState,
                            onSelectMode = { mode ->
                                updateConfigImmediate { it.copy(mainMenuMode = mode.id) }
                                toastController.showSuccess("Gaya Menu Utama diubah ke ${mode.label}")
                            },
                            onToggleDragDrop = { enabled ->
                                updateConfigImmediate { it.copy(enableMenuDragDrop = enabled) }
                                toastController.showInfo(
                                    if (enabled) "Geser menu (long-press) diaktifkan!" else "Geser menu dinonaktifkan"
                                )
                            },
                            onResetOrder = {
                                updateConfigImmediate { it.copy(mainMenuOrderCsv = "") }
                                toastController.showSuccess("Urutan menu dikembalikan ke bawaan")
                            }
                        )
                    }

                    "notif_anim_perf" -> {
                        SettingsSubRouteRow(
                            title = "Notifikasi & Toast Engine (4 Gaya)",
                            subtitle = "Dynamic Island, Liquid, Classic, Native, posisi, durasi & haptic 10ms",
                            icon = Icons.Default.NotificationsActive,
                            badgeText = if (configState.enableFloatingToastEngine) configState.notificationStyleMode.label else "OFF",
                            testTag = "settings_item_notifications",
                            onClick = { onNavigate(Screen.SettingsNotifications) }
                        )
                        HorizontalDivider(color = palette.border)
                        PerformanceControlsSection(
                            configState = configState,
                            onUpdateConfig = ::updateConfigImmediate
                        )
                        HorizontalDivider(color = palette.border)
                        TurboDownloadSettingsSection(
                            configState = configState,
                            onUpdateConfig = ::updateConfigImmediate
                        )
                        HorizontalDivider(color = palette.border)
                        BandwidthLimiterSettingsSection(
                            configState = configState,
                            onUpdateConfig = ::updateConfigImmediate
                        )
                        HorizontalDivider(color = palette.border)
                        FloatingRamDebugSettingsSection(
                            configState = configState,
                            onUpdateConfig = ::updateConfigImmediate
                        )
                        DataAccelerationSettingsCard(
                            configState = configState,
                            onUpdateConfig = ::updateConfigImmediate
                        )
                    }

                    "storage_cache_db" -> {
                        SettingsSubRouteRow(
                            title = "Database SQLite Backend",
                            subtitle = "Status penyimpanan lokal, backup/restore .json & riwayat commit",
                            icon = Icons.Default.Storage,
                            badgeText = if (commitHistory.isNotEmpty()) "${commitHistory.size} commit" else null,
                            testTag = "settings_item_database",
                            onClick = { onNavigate(Screen.SettingsDatabase) }
                        )
                        DownloadStorageSelectorCard(
                            configState = configState,
                            compact = false
                        )
                        SmartCacheSettingsCard(
                            currentBytes = previewCacheBytes,
                            limitMb = configState.previewCacheLimitMb,
                            warehouseCount = warehouseItems.size,
                            onSelectLimitMb = { mb ->
                                updateConfigImmediate { it.copy(previewCacheLimitMb = mb) }
                                toastController.showSuccess("Batas cache preview diatur ke $mb MB")
                            },
                            onClearCacheNow = {
                                scope.launch(Dispatchers.IO) {
                                    val freed = SmartCacheManager.clearAllPreviewCache(settingsContext)
                                    withContext(Dispatchers.Main) {
                                        previewCacheBytes = 0L
                                        toastController.showSuccess("Cache dibersihkan (${formatCacheBytesReadable(freed)})")
                                    }
                                }
                            },
                            onOpenWarehouse = { showSettingsWarehouseSheet = true }
                        )
                    }

                    "network_logs_diag" -> {
                        SettingsSubRouteRow(
                            title = "Log Jaringan & API",
                            subtitle = "Inspeksi request/response GitHub API real-time & advisor error HTTP",
                            icon = Icons.Default.NetworkCheck,
                            badgeText = when {
                                latestHttpError != null -> "Error ${latestHttpError?.statusCode}"
                                networkLogs.isNotEmpty() -> "${networkLogs.size} log"
                                else -> null
                            },
                            isAlertBadge = latestHttpError != null,
                            testTag = "settings_item_network",
                            onClick = { onNavigate(Screen.SettingsNetworkLogs) }
                        )
                        SettingsSwitchRow(
                            title = "Log Error Advisor & Tombol (i)",
                            subtitle = "Tampilkan penjelasan penyebab & solusi error HTTP 401/403/404/409.",
                            checked = configState.enableLogErrorAdvisor,
                            onCheckedChange = { on -> updateConfigImmediate { it.copy(enableLogErrorAdvisor = on) } },
                            testTagName = "settings_hub_switch_log_advisor"
                        )
                        SettingsSubRouteRow(
                            title = "Info Sistem & Versi",
                            subtitle = "Detail perangkat, versi build, callback OAuth & laporan diagnostik",
                            icon = Icons.Default.Info,
                            testTag = "settings_item_about",
                            onClick = { onNavigate(Screen.SettingsSystemInfo) }
                        )
                    }

                    "about_app" -> {
                        SettingsSubRouteRow(
                            title = "Tentang Aplikasi",
                            subtitle = "Profil pengembang Gandzar (${perf.appName}), kredit Base XIYU-GITHUB-UPLOADER & tautan repo",
                            icon = Icons.Default.AutoAwesome,
                            testTag = "settings_item_tentang_aplikasi",
                            onClick = { onNavigate(Screen.About) }
                        )
                        SettingsSwitchRow(
                            title = "Pintasan Tentang Aplikasi di Menu Utama",
                            subtitle = "Tampilkan entri 'Tentang Aplikasi' di List & Grid Menu Utama.",
                            checked = configState.enableAboutMenuShortcut,
                            onCheckedChange = { on -> updateConfigImmediate { it.copy(enableAboutMenuShortcut = on) } },
                            testTagName = "settings_hub_switch_about_shortcut"
                        )
                        SettingsSwitchRow(
                            title = "Tampilkan Kartu Base & Inspirasi (AiraeXiyu)",
                            subtitle = "Sertakan atribusi repositori XIYU-GITHUB-UPLOADER di halaman Tentang Aplikasi.",
                            checked = configState.showAboutBaseInspirationCard,
                            onCheckedChange = { on -> updateConfigImmediate { it.copy(showAboutBaseInspirationCard = on) } },
                            testTagName = "settings_hub_switch_about_base"
                        )
                    }

                    "extra_experimental" -> {
                        val updateSyncPref: ((AppConfigEntity) -> AppConfigEntity) -> Unit = { transform ->
                            if (appViewModel != null) {
                                appViewModel.updateRepoSyncPreferences(transform)
                            } else {
                                updateConfigImmediate(transform)
                            }
                        }

                        // 1. Sinkronisasi & Auto-Refresh Repositori (Full 6 Checkbox + Cooldown + Sync Actions)
                        SettingsSectionCard(modifier = Modifier.testTag("settings_hub_repo_sync_card")) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Sync, contentDescription = null, tint = palette.rose, modifier = Modifier.size(22.dp))
                                Text(
                                    text = "Sinkronisasi & Auto-Refresh Repositori",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = palette.dark
                                )
                            }
                            ThinHighlightText(
                                text = "Atur sinkronisasi repositori lintas tab, ingat repo terakhir, dan jeda cooldown rate-limit API.",
                                color = palette.textMuted
                            )
                            RepoSyncQuickPanel(
                                configState = configState,
                                onUpdateConfig = updateSyncPref,
                                compact = false,
                                activeRepoName = activeGlobalRepo?.fullName ?: configState.lastSelectedRepoFullName.ifBlank { null },
                                onSyncNow = if (appViewModel != null) {
                                    {
                                        appViewModel.syncCurrentGlobalRepoAcrossAllTabs()
                                        toastController.showSuccess("Repositori aktif disinkronkan ke semua tab!")
                                    }
                                } else null,
                                onForceRefreshAll = if (appViewModel != null) {
                                    {
                                        appViewModel.refreshRepoPickerIfAllowed(force = true) { summary, err ->
                                            if (err == null) {
                                                toastController.showSuccess(
                                                    summary?.buildToastMessage("Daftar repositori diperbarui")
                                                        ?: "Daftar repositori diperbarui"
                                                )
                                            } else {
                                                toastController.showError(err)
                                            }
                                        }
                                    }
                                } else null,
                                isRefreshing = isGlobalRefreshingRepos
                            )
                        }

                        // 2. Upload, Dialog Konfirmasi ZIP, Bungkus Root, Inline File Manager & Commit Filename
                        UploadZipAndFileManagerSettingsCard(
                            configState = configState,
                            onUpdateConfig = updateSyncPref,
                            includeAboutToggles = false
                        )

                        // 3. Unduh Log Error (.txt) 2 Bagian & Penamaan File Otomatis
                        LogTxtDownloadSettingsCard(
                            configState = configState,
                            sampleRepoFullName = activeGlobalRepo?.fullName ?: configState.lastSelectedRepoFullName.ifBlank { null },
                            onUpdateConfig = updateSyncPref
                        )

                        // 4. Panel Kontrol Fitur (10 Safety Toggles + Editor Word Wrap)
                        SafetyTogglesSettingsCard(
                            configState = configState,
                            onUpdateConfig = ::updateConfigImmediate,
                            includeWordWrapToggle = true
                        )

                        // 5. Vercel Deploy Hooks Manager (only if toggle is ON)
                        if (configState.enableVercelWebhook) {
                            VercelWebhookManagerCard(
                                repository = repository,
                                configState = configState,
                                repoWebhooks = repoWebhooks,
                                onUpdateConfig = updateSyncPref,
                                appViewModel = appViewModel
                            )
                        }

                        SettingsSubRouteRow(
                            title = "Buka Kredensial OAuth, Session Password & Branch",
                            subtitle = "Atur SESSION_PASSWORD, Client ID/Secret, API Base URL & Default Git Branch",
                            icon = Icons.Default.Tune,
                            testTag = "settings_open_advanced_credentials",
                            onClick = { onNavigate(Screen.SettingsCredentials) }
                        )
                    }
        }
    }

    @Composable
    fun TabBarSlot(position: SettingsTabPosition) {
        SettingsMasterTabBar(
            categories = allCategories,
            selectedIndex = clampedTabIndex,
            position = position,
            showIcons = configState.settingsTabShowIcons,
            showBadges = configState.settingsTabShowBadges,
            labelStyle = tabLabelStyle,
            iconForCategory = ::iconForCategory,
            badgeForCategory = ::badgeForCategory,
            onSelectTab = { index ->
                if (index != clampedTabIndex) {
                    activeTabIndex = index
                    if (position == SettingsTabPosition.BOTTOM && tabScrollState.value > 0) {
                        scope.launch { tabScrollState.animateScrollTo(0) }
                    }
                }
            }
        )
    }

    @Composable
    fun ActiveTabPageCard() {
        val swipeModifier = if (configState.settingsTabSwipeEnabled) {
            Modifier.pointerInput(clampedTabIndex, allCategories.size) {
                val triggerPx = 88.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDx = 0f
                    var totalDy = 0f
                    var triggered = false
                    var pointer = down
                    while (pointer.pressed) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val dx = change.position.x - change.previousPosition.x
                        val dy = change.position.y - change.previousPosition.y
                        totalDx += dx
                        totalDy += dy
                        if (!triggered && abs(totalDx) > triggerPx && abs(totalDx) > abs(totalDy) * 1.55f) {
                            triggered = true
                            change.consume()
                            if (totalDx < 0f && clampedTabIndex < allCategories.lastIndex) {
                                activeTabIndex = clampedTabIndex + 1
                            } else if (totalDx > 0f && clampedTabIndex > 0) {
                                activeTabIndex = clampedTabIndex - 1
                            }
                        }
                        pointer = change
                    }
                }
            }
        } else {
            Modifier
        }

        AnimatedContent(
            targetState = clampedTabIndex,
            transitionSpec = {
                val animMs = perf.scaledDurationMs(220)
                if (animMs <= 0) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(animMs)) { w -> if (forward) w / 4 else -w / 4 } +
                        fadeIn(tween(animMs))) togetherWith
                        (slideOutHorizontally(tween(animMs)) { w -> if (forward) -w / 4 else w / 4 } +
                            fadeOut(tween(animMs / 2)))
                }
            },
            label = "settings_tab_content_transition",
            modifier = Modifier
                .fillMaxWidth()
                .then(swipeModifier)
                .testTag("settings_master_pager")
        ) { pageIndex ->
            val category = allCategories[pageIndex]
            val (badgeText, isAlertBadge) = badgeForCategory(category.id)

            Surface(
                shape = RoundedCornerShape(tokens.cardCornerRadius),
                color = palette.cardBg,
                border = BorderStroke(1.25.dp, palette.rose.copy(alpha = 0.40f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_tab_page_${category.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(tokens.smallCornerRadius))
                                .background(palette.rose),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForCategory(category.id),
                                contentDescription = null,
                                tint = palette.cream,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = category.title,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.dark,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 19.sp
                            )
                            Text(
                                text = category.subtitle,
                                fontSize = 11.5.sp,
                                color = palette.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 15.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                ThinHighlightBadge(
                                    text = "${category.optionCount} opsi",
                                    badgeColor = palette.textMuted
                                )
                                if (!badgeText.isNullOrBlank()) {
                                    ThinHighlightBadge(
                                        text = badgeText,
                                        badgeColor = if (isAlertBadge) palette.error else palette.rose
                                    )
                                }
                                ThinHighlightBadge(
                                    text = "Tab ${pageIndex + 1}/${allCategories.size}",
                                    badgeColor = palette.rose
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.border)
                    RenderMasterCategoryContent(category.id)
                }
            }
        }
    }

    if (showTabLayout) {
        if (tabPosition == SettingsTabPosition.TOP) {
            // Single seamless vertical scroll covering Header + Search + Top TabBar + Tab Content + Footer
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(if (tokens.isGlass) Color.Transparent else palette.cream)
                    .verticalScroll(tabScrollState)
                    .imePadding()
                    .padding(bottom = 96.dp)
                    .testTag("settings_hub_screen"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeaderAndSearchBlock(includeOuterHorizontalPadding = true)
                TabBarSlot(position = SettingsTabPosition.TOP)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ActiveTabPageCard()
                    AttributionFooter()
                }
            }
        } else {
            // Bottom Tab Bar anchored cleanly above app NavigationBar; entire upper flow scrolls smoothly
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(if (tokens.isGlass) Color.Transparent else palette.cream)
                    .imePadding()
                    .testTag("settings_hub_screen")
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(tabScrollState)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeaderAndSearchBlock(includeOuterHorizontalPadding = true)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ActiveTabPageCard()
                        AttributionFooter()
                    }
                }

                TabBarSlot(position = SettingsTabPosition.BOTTOM)
            }
        }
    } else {
        // Original Accordion Mode (preserved 100%) AND Unified Search Results Mode
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(if (tokens.isGlass) Color.Transparent else palette.cream)
                .verticalScroll(if (isSearching) searchScrollState else accordionScrollState)
                .imePadding()
                .padding(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 12.dp,
                    bottom = 96.dp
                )
                .testTag("settings_hub_screen"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HeaderAndSearchBlock(includeOuterHorizontalPadding = false)

            if (isSearching) {
                Surface(
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    color = palette.palePink.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, palette.rose.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_search_summary_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${filteredCategories.size} kategori cocok untuk \"$searchQuery\"",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.dark,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Reset", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.rose)
                        }
                    }
                }
            }

            if (filteredCategories.isEmpty()) {
                SettingsSectionCard {
                    Text(
                        text = "Tidak ada setelan yang cocok dengan \"$searchQuery\".",
                        fontSize = 13.sp,
                        color = palette.textMuted
                    )
                }
            }

            filteredCategories.forEach { category ->
                val isExpanded = isSearching || category.id in expandedCategoryIds
                val (badgeText, isAlertBadge) = badgeForCategory(category.id)

                MasterCategoryCard(
                    category = category,
                    icon = iconForCategory(category.id),
                    badgeText = badgeText,
                    isAlertBadge = isAlertBadge,
                    isExpanded = isExpanded,
                    onToggleExpand = {
                        expandedCategoryIds = if (category.id in expandedCategoryIds) {
                            expandedCategoryIds - category.id
                        } else {
                            expandedCategoryIds + category.id
                        }
                    }
                ) {
                    RenderMasterCategoryContent(category.id)
                }
            }

            AttributionFooter()
        }
    }

    if (showSettingsWarehouseSheet) {
        WarehouseSheetModal(
            items = warehouseItems,
            onResumeItem = {
                showSettingsWarehouseSheet = false
                onNavigate(Screen.RepoExplorer)
            },
            onDeleteItem = { id ->
                scope.launch { repository.dbHelper.deleteWarehouseItem(id) }
            },
            onClearAll = {
                scope.launch { repository.dbHelper.clearWarehouseItems() }
            },
            onDismiss = { showSettingsWarehouseSheet = false }
        )
    }

    if (showLogoutConfirm) {
        UniversalConfirmDialog(
            title = "Keluar dari Sesi GitHub?",
            message = "Anda akan logout dari akun @${currentUser?.login ?: "user"}. Token lokal akan dihapus dari sesi aktif.",
            confirmText = "Ya, Logout",
            cancelText = "Batal",
            isDestructive = true,
            onConfirm = onLogoutConfirmed,
            onDismiss = { showLogoutConfirm = false }
        )
    }
}

@Composable
private fun MasterCategoryCard(
    category: MasterSettingsCategoryDef,
    icon: ImageVector,
    badgeText: String?,
    isAlertBadge: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    expandedContent: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val perf = LocalAppPerformance.current

    Surface(
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = palette.cardBg,
        border = BorderStroke(if (isExpanded) 1.5.dp else 1.dp, if (isExpanded) palette.rose.copy(alpha = 0.55f) else palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_master_${category.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(tokens.smallCornerRadius))
                        .background(if (isExpanded) palette.rose else palette.palePink),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isExpanded) palette.cream else palette.rose,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    // Anti-truncation: maxLines = 2, NO competing badge on the same line
                    Text(
                        text = category.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 19.sp
                    )
                    Text(
                        text = category.subtitle,
                        fontSize = 11.5.sp,
                        color = palette.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 15.sp
                    )
                    // Sub-option count + status badge neatly on a second metadata row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        ThinHighlightBadge(
                            text = "${category.optionCount} opsi",
                            badgeColor = palette.textMuted
                        )
                        if (!badgeText.isNullOrBlank()) {
                            ThinHighlightBadge(
                                text = badgeText,
                                badgeColor = if (isAlertBadge) palette.error else palette.rose
                            )
                        }
                    }
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) "Tutup ${category.title}" else "Buka ${category.title}",
                    tint = palette.textMuted,
                    modifier = Modifier.size(24.dp)
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(tween(perf.scaledDurationMs(220))) + fadeIn(tween(perf.scaledDurationMs(180))),
                exit = shrinkVertically(tween(perf.scaledDurationMs(180))) + fadeOut(tween(perf.scaledDurationMs(140)))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = palette.border)
                    expandedContent()
                }
            }
        }
    }
}

@Composable
private fun SettingsSubRouteRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
    badgeText: String? = null,
    isAlertBadge: Boolean = false
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(tokens.smallCornerRadius),
        color = palette.palePink.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = palette.rose, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.dark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = palette.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 14.sp
                )
                if (!badgeText.isNullOrBlank()) {
                    ThinHighlightBadge(
                        text = badgeText,
                        badgeColor = if (isAlertBadge) palette.error else palette.rose
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
