package dev.bagja.alisagit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import dev.bagja.alisagit.data.model.RateLimitInfo
import dev.bagja.alisagit.data.model.ThemeMode
import dev.bagja.alisagit.data.model.ThemeSettingsEntity
import dev.bagja.alisagit.util.MainMenuDisplayMode
import dev.bagja.alisagit.util.MainMenuOrderHelper
import dev.bagja.alisagit.data.model.UiDensity
import dev.bagja.alisagit.data.model.UserProfile
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.ui.theme.nexora.DarkMode
import dev.bagja.alisagit.ui.theme.nexora.ThemePacks

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlisaGitTopAppBar(
    currentUser: UserProfile?,
    isDemoMode: Boolean,
    rateLimit: RateLimitInfo?,
    onOpenMenu: () -> Unit,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    isCompactLandscape: Boolean = false,
    enableLongPressFullscreen: Boolean = true,
    onToggleFullScreen: (() -> Unit)? = null,
    warehouseCount: Int = 0,
    onOpenWarehouse: (() -> Unit)? = null
) {
    val palette = LocalKruzenPalette.current
    val perf = LocalAppPerformance.current
    val haptic = LocalHapticFeedback.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_topbar"),
        color = palette.cream,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompactLandscape) 48.dp else 56.dp)
                    .padding(horizontal = if (isCompactLandscape) 6.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .combinedClickable(
                                role = Role.Button,
                                onClickLabel = "Buka Menu Utama",
                                onLongClickLabel = if (enableLongPressFullscreen && onToggleFullScreen != null) {
                                    "Aktifkan Full-Screen Mode"
                                } else null,
                                onClick = onOpenMenu,
                                onLongClick = if (enableLongPressFullscreen && onToggleFullScreen != null) {
                                    {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onToggleFullScreen()
                                    }
                                } else null
                            )
                            .testTag("top_menu_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Menu Utama (tekan lama untuk Full-Screen)",
                            tint = palette.dark,
                            modifier = Modifier.size(if (isCompactLandscape) 20.dp else 24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(if (isCompactLandscape) 2.dp else 4.dp))

                    if (isCompactLandscape) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onNavigate(Screen.Home) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("brand_logo")
                        ) {
                            AlisaDynamicAppLogo(variant = perf.iconVariant, size = 24.dp)
                            Text(
                                text = perf.appName,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = palette.dark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "BY KRUZENLAB - GANDZAR DEVELOPER",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.rose,
                                letterSpacing = 0.35.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onNavigate(Screen.Home) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("brand_logo")
                        ) {
                            AlisaDynamicAppLogo(variant = perf.iconVariant, size = 28.dp)
                            Column {
                                Text(
                                    text = perf.appName,
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = palette.dark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "BY KRUZENLAB - GANDZAR DEVELOPER",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.rose,
                                    letterSpacing = 0.35.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                if (onOpenWarehouse != null) {
                    Box(contentAlignment = Alignment.Center) {
                        IconButton(
                            onClick = onOpenWarehouse,
                            modifier = Modifier.testTag("topbar_warehouse_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = "Gudang Proyek ($warehouseCount)",
                                tint = palette.dark,
                                modifier = Modifier.size(if (isCompactLandscape) 20.dp else 22.dp)
                            )
                        }
                        if (warehouseCount > 0) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFD32F2F),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                    Text(
                                        text = if (warehouseCount > 99) "99+" else "$warehouseCount",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Active account badge + status indicator
                if (currentUser != null) {
                    Surface(
                        onClick = { onNavigate(Screen.Login) },
                        shape = RoundedCornerShape(18.dp),
                        color = palette.cardBg,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .testTag("user_profile_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isDemoMode) Color(0xFFF59E0B) else palette.success)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            if (!currentUser.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = currentUser.avatarUrl,
                                    contentDescription = "Avatar @${currentUser.login}",
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = "@${currentUser.login}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.dark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (rateLimit != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${rateLimit.remaining}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (rateLimit.remaining < 500) palette.error else palette.textMuted
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        onClick = { onNavigate(Screen.Login) },
                        shape = RoundedCornerShape(18.dp),
                        color = palette.cardBg,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sign_in_nav_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(palette.textMuted)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Login",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.dark
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = palette.border)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingFullScreenMenuButton(
    hasUnsavedChanges: Boolean,
    enableLongPressFullscreen: Boolean,
    onOpenMenu: () -> Unit,
    onExitFullScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val haptic = LocalHapticFeedback.current

    Surface(
        shape = CircleShape,
        color = palette.cardBg.copy(alpha = 0.72f),
        border = BorderStroke(
            width = 1.dp,
            color = if (hasUnsavedChanges) Color(0xFFF59E0B) else palette.border.copy(alpha = 0.85f)
        ),
        shadowElevation = 4.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Buka Menu Utama",
                onLongClickLabel = "Keluar dari Full-Screen Mode",
                onClick = onOpenMenu,
                onLongClick = {
                    if (enableLongPressFullscreen) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onExitFullScreen()
                    }
                }
            )
            .testTag("fullscreen_floating_menu_btn")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "Menu Full-Screen (tekan lama untuk keluar)",
                tint = palette.dark,
                modifier = Modifier.size(20.dp)
            )
            if (hasUnsavedChanges) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF59E0B))
                )
            }
        }
    }
}

@Composable
fun AlisaGitBottomNavBar(
    currentScreen: String,
    isMenuOpen: Boolean,
    stagedCount: Int = 0,
    onNavigate: (Screen) -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = palette.border)
        NavigationBar(
            containerColor = palette.cardBg,
            contentColor = palette.dark,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars
        ) {
            val isDash = currentScreen == Screen.Dashboard.route && !isMenuOpen
            NavigationBarItem(
                selected = isDash,
                onClick = { onNavigate(Screen.Dashboard) },
                icon = {
                    Icon(
                        imageVector = if (isDash) Icons.Filled.SpaceDashboard else Icons.Outlined.SpaceDashboard,
                        contentDescription = "Dashboard"
                    )
                },
                label = { Text("Dashboard", fontSize = 11.sp, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = palette.rose,
                    selectedTextColor = palette.dark,
                    indicatorColor = palette.softRose,
                    unselectedIconColor = palette.textMuted,
                    unselectedTextColor = palette.textMuted
                ),
                modifier = Modifier.testTag("bottom_nav_dashboard")
            )

            val isUpload = currentScreen == Screen.Upload.route && !isMenuOpen
            NavigationBarItem(
                selected = isUpload,
                onClick = { onNavigate(Screen.Upload) },
                icon = {
                    BadgedBox(
                        badge = {
                            if (stagedCount > 0) {
                                Badge(containerColor = palette.rose, contentColor = palette.contrastOn(palette.rose)) {
                                    Text(if (stagedCount > 99) "99+" else "$stagedCount", fontSize = 9.sp)
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isUpload) Icons.Filled.CloudUpload else Icons.Outlined.CloudUpload,
                            contentDescription = "Uploader"
                        )
                    }
                },
                label = { Text("Uploader", fontSize = 11.sp, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = palette.rose,
                    selectedTextColor = palette.dark,
                    indicatorColor = palette.softRose,
                    unselectedIconColor = palette.textMuted,
                    unselectedTextColor = palette.textMuted
                ),
                modifier = Modifier.testTag("bottom_nav_uploader")
            )

            val isFiles = currentScreen == Screen.RepoExplorer.route && !isMenuOpen
            NavigationBarItem(
                selected = isFiles,
                onClick = { onNavigate(Screen.RepoExplorer) },
                icon = {
                    Icon(
                        imageVector = if (isFiles) Icons.Filled.Folder else Icons.Outlined.Folder,
                        contentDescription = "Files"
                    )
                },
                label = { Text("Files", fontSize = 11.sp, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = palette.rose,
                    selectedTextColor = palette.dark,
                    indicatorColor = palette.softRose,
                    unselectedIconColor = palette.textMuted,
                    unselectedTextColor = palette.textMuted
                ),
                modifier = Modifier.testTag("bottom_nav_files")
            )

            val isMenuHighlighted = isMenuOpen || (currentScreen !in setOf(
                Screen.Dashboard.route,
                Screen.Upload.route,
                Screen.RepoExplorer.route
            ))
            NavigationBarItem(
                selected = isMenuHighlighted,
                onClick = onOpenMenu,
                icon = {
                    Icon(
                        imageVector = if (isMenuHighlighted) Icons.Filled.MenuOpen else Icons.Default.Menu,
                        contentDescription = "Menu"
                    )
                },
                label = { Text("Menu", fontSize = 11.sp, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = palette.rose,
                    selectedTextColor = palette.dark,
                    indicatorColor = palette.softRose,
                    unselectedIconColor = palette.textMuted,
                    unselectedTextColor = palette.textMuted
                ),
                modifier = Modifier.testTag("bottom_nav_menu")
            )
        }
    }
}

data class MenuActionItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val screen: Screen,
    val testTag: String,
    val badgeText: String? = null,
    val shortTitle: String = title,
    val isGridOnly: Boolean = false,
    val onCustomClick: (() -> Unit)? = null
)

val FULLSCREEN_MENU_TAB_OPTIONS: List<Pair<String, String>> = listOf(
    "home" to "Home / Beranda",
    "dashboard" to "Dashboard & Repo Manager",
    "upload" to "Atomic Batch Uploader",
    "files" to "Files CRUD Editor",
    "workflows" to "Workflows & Releases",
    "cicd" to "CI/CD Workflows Monitor",
    "downloads" to "Downloads Manager",
    "settings" to "Pengaturan & Control Center",
    "about" to "Tentang Aplikasi"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerticalActionMenuSheet(
    currentScreen: String,
    currentUser: UserProfile?,
    isDemoMode: Boolean,
    rateLimit: RateLimitInfo?,
    downloadsCount: Int,
    themeSettings: ThemeSettingsEntity,
    onUpdateThemeSettings: (ThemeSettingsEntity) -> Unit,
    onNavigate: (Screen) -> Unit,
    onLogoutConfirmed: () -> Unit,
    onDismiss: () -> Unit,
    enableAboutMenuShortcut: Boolean = true,
    isFullScreen: Boolean = false,
    isLandscape: Boolean = false,
    fsShowAllTabsPortrait: Boolean = true,
    fsShowAllTabsLandscape: Boolean = true,
    fsVisibleTabKeys: Set<String> = FULLSCREEN_MENU_TAB_OPTIONS.map { it.first }.toSet(),
    onUpdateFullScreenTabPrefs: ((Boolean, Boolean, Set<String>) -> Unit)? = null,
    mainMenuMode: MainMenuDisplayMode = MainMenuDisplayMode.LIST,
    enableMenuDragDrop: Boolean = false,
    mainMenuOrderCsv: String = "",
    onReorderMenuItems: ((List<String>) -> Unit)? = null,
    warehouseCount: Int = 0,
    onOpenWarehouse: (() -> Unit)? = null,
    onOpenCustomization: (() -> Unit)? = null
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    var showThemePopup by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showFsTabsEditor by remember { mutableStateOf(false) }

    val showAllForOrientation = if (isLandscape) fsShowAllTabsLandscape else fsShowAllTabsPortrait
    val allMenuItems = remember(downloadsCount, warehouseCount, enableAboutMenuShortcut, currentUser) {
        buildList {
            add(
                MenuActionItem(
                    key = "dashboard",
                    title = "Dashboard & Repo Manager",
                    shortTitle = "Dashboard & Repo",
                    subtitle = "Kelola repositori & ringkasan akun",
                    icon = Icons.Default.SpaceDashboard,
                    screen = Screen.Dashboard,
                    testTag = "menu_item_dashboard"
                )
            )
            add(
                MenuActionItem(
                    key = "upload",
                    title = "Atomic Batch Uploader",
                    shortTitle = "Batch Uploader",
                    subtitle = "Unggah ZIP/folder dengan single-tree commit",
                    icon = Icons.Default.CloudUpload,
                    screen = Screen.Upload,
                    testTag = "menu_item_upload"
                )
            )
            add(
                MenuActionItem(
                    key = "files",
                    title = "Files CRUD Editor",
                    shortTitle = "Files Editor",
                    subtitle = "Tambah, edit, hapus file langsung di GitHub",
                    icon = Icons.Default.Folder,
                    screen = Screen.RepoExplorer,
                    testTag = "menu_item_files"
                )
            )
            add(
                MenuActionItem(
                    key = "workflows",
                    title = "Workflows & Releases",
                    shortTitle = "Workflows & Release",
                    subtitle = "Actions YAML, build APK & binary releases",
                    icon = Icons.Default.PlayCircle,
                    screen = Screen.WorkflowRelease,
                    testTag = "menu_item_workflows"
                )
            )
            add(
                MenuActionItem(
                    key = "cicd",
                    title = "CI/CD Workflows Monitor",
                    shortTitle = "CI/CD Monitor",
                    subtitle = "Pantau status & log GitHub Actions",
                    icon = Icons.Default.MonitorHeart,
                    screen = Screen.CiCdMonitor,
                    testTag = "menu_item_cicd"
                )
            )
            add(
                MenuActionItem(
                    key = "downloads",
                    title = "Downloads Manager",
                    shortTitle = "Downloads",
                    subtitle = "Riwayat & antrean unduhan",
                    icon = Icons.Default.Download,
                    screen = Screen.Downloads,
                    testTag = "menu_item_downloads",
                    badgeText = if (downloadsCount > 0) "$downloadsCount" else null
                )
            )
            add(
                MenuActionItem(
                    key = "warehouse",
                    title = "Gudang Proyek",
                    shortTitle = "Gudang",
                    subtitle = "Draf edit kode, upload tertunda, staging & ZIP review",
                    icon = Icons.Default.Inventory2,
                    screen = Screen.Dashboard,
                    testTag = "menu_item_warehouse",
                    badgeText = if (warehouseCount > 0) "$warehouseCount" else null
                )
            )
            add(
                MenuActionItem(
                    key = "settings",
                    title = "Pengaturan & Control Center",
                    shortTitle = "Pengaturan",
                    subtitle = "Kredensial, tema, log API, SQLite & info sistem",
                    icon = Icons.Default.Tune,
                    screen = Screen.SettingsHub,
                    testTag = "menu_item_settings"
                )
            )
            if (enableAboutMenuShortcut) {
                add(
                    MenuActionItem(
                        key = "about",
                        title = "Tentang Aplikasi",
                        shortTitle = "Tentang",
                        subtitle = "Kreator Gandzar, identitas AlisaGit & Base XIYU",
                        icon = Icons.Default.AutoAwesome,
                        screen = Screen.About,
                        testTag = "menu_item_about"
                    )
                )
            }
            // Extra real shortcut screens shown in Grid modes (sharing the exact same source list)
            add(
                MenuActionItem(
                    key = "theme",
                    title = "Tema & Style",
                    shortTitle = "Tema & Style",
                    subtitle = "Palet warna, dark mode & ukuran teks",
                    icon = Icons.Default.Palette,
                    screen = Screen.SettingsAppearance,
                    testTag = "menu_item_theme",
                    isGridOnly = true
                )
            )
            add(
                MenuActionItem(
                    key = "api_logs",
                    title = "Git & API Logs",
                    shortTitle = "API Logs",
                    subtitle = "Inspeksi request/response real-time",
                    icon = Icons.Default.NetworkCheck,
                    screen = Screen.SettingsNetworkLogs,
                    testTag = "menu_item_api_logs",
                    isGridOnly = true
                )
            )
            add(
                MenuActionItem(
                    key = "database",
                    title = "Database SQLite",
                    shortTitle = "SQLite DB",
                    subtitle = "Backup, restore & bersihkan cache",
                    icon = Icons.Default.Storage,
                    screen = Screen.SettingsDatabase,
                    testTag = "menu_item_database",
                    isGridOnly = true
                )
            )
            add(
                MenuActionItem(
                    key = "credentials",
                    title = "Kredensial & Sesi",
                    shortTitle = "Kredensial",
                    subtitle = "OAuth Client ID, Secret & branch default",
                    icon = Icons.Default.Key,
                    screen = Screen.SettingsCredentials,
                    testTag = "menu_item_credentials",
                    isGridOnly = true
                )
            )
            add(
                MenuActionItem(
                    key = "notifications",
                    title = "Notifikasi & Toast",
                    shortTitle = "Notifikasi",
                    subtitle = "Dynamic Island, Liquid Bar & haptic",
                    icon = Icons.Default.NotificationsActive,
                    screen = Screen.SettingsNotifications,
                    testTag = "menu_item_notifications",
                    isGridOnly = true
                )
            )
            add(
                MenuActionItem(
                    key = "system_info",
                    title = "API Status & Info Sistem",
                    shortTitle = "API Status",
                    subtitle = "Detail perangkat & laporan diagnostik",
                    icon = Icons.Default.Info,
                    screen = Screen.SettingsSystemInfo,
                    testTag = "menu_item_system_info",
                    isGridOnly = true
                )
            )
            add(
                MenuActionItem(
                    key = "account",
                    title = if (currentUser != null) "Kelola Akun" else "Login GitHub",
                    shortTitle = if (currentUser != null) "Kelola Akun" else "Login",
                    subtitle = "Ganti atau tambah akun GitHub",
                    icon = Icons.Default.ManageAccounts,
                    screen = Screen.Login,
                    testTag = "menu_item_account",
                    isGridOnly = true
                )
            )
            if (onOpenCustomization != null) {
                add(
                    MenuActionItem(
                        key = "perf_custom",
                        title = "Tampilan & Performa",
                        shortTitle = "Tampilan",
                        subtitle = "Animasi, FPS 10–120, Poni Samping & Branding",
                        icon = Icons.Default.Speed,
                        screen = Screen.SettingsHub,
                        testTag = "menu_item_perf_custom",
                        onCustomClick = {
                            onDismiss()
                            onOpenCustomization()
                        }
                    )
                )
            }
        }
    }
    val orderedAllItems = remember(allMenuItems, mainMenuOrderCsv) {
        MainMenuOrderHelper.applyOrder(allMenuItems, mainMenuOrderCsv) { it.key }
    }
    val menuItems = remember(orderedAllItems, mainMenuMode, isFullScreen, showAllForOrientation, fsVisibleTabKeys) {
        val modeFiltered = if (mainMenuMode == MainMenuDisplayMode.LIST) {
            orderedAllItems.filterNot { it.isGridOnly }
        } else {
            orderedAllItems
        }
        if (!isFullScreen || showAllForOrientation) {
            modeFiltered
        } else {
            modeFiltered.filter { it.isGridOnly || it.key in fsVisibleTabKeys }
        }
    }
    val showHomeShortcut = !isFullScreen || showAllForOrientation || ("home" in fsVisibleTabKeys)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.opaqueModalBg(0.97f),
        contentColor = palette.dark,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        dragHandle = { BottomSheetDefaults.DragHandle(color = palette.textMuted.copy(alpha = 0.45f)) }
    ) {
        ModalToastOverlay()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Identity + Quick Actions Header
            Surface(
                shape = RoundedCornerShape(tokens.cardCornerRadius),
                color = palette.palePink,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AlisaGit",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.dark
                        )
                        Text(
                            text = "BY KRUZENLAB - GANDZAR DEVELOPER",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.rose
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val statusText = when {
                            currentUser != null && isDemoMode -> "Demo Workspace (@${currentUser.login})"
                            currentUser != null -> "Terhubung: @${currentUser.login} · API ${rateLimit?.remaining ?: "-"}/${rateLimit?.limit ?: "-"}"
                            else -> "Belum terhubung ke GitHub"
                        }
                        Text(
                            text = statusText,
                            fontSize = 11.sp,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (showHomeShortcut) {
                            IconButton(
                                onClick = {
                                    onDismiss()
                                    onNavigate(Screen.Home)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("menu_home_shortcut_btn")
                            ) {
                                Icon(Icons.Default.Home, contentDescription = "Beranda", tint = palette.dark)
                            }
                        }
                        IconButton(
                            onClick = { showThemePopup = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("topbar_theme_shortcut_btn")
                        ) {
                            Icon(Icons.Default.Palette, contentDescription = "Pintasan Tema", tint = palette.rose)
                        }
                    }
                }
            }

            if (isFullScreen && onUpdateFullScreenTabPrefs != null) {
                Surface(
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    color = palette.cardBg,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { showFsTabsEditor = !showFsTabsEditor },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Checklist,
                                    contentDescription = null,
                                    tint = palette.rose,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Tab Menu Full-Screen (Portrait & Landscape)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.dark
                                )
                            }
                            Icon(
                                imageVector = if (showFsTabsEditor) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = palette.textMuted
                            )
                        }

                        if (showFsTabsEditor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        onUpdateFullScreenTabPrefs(
                                            !fsShowAllTabsPortrait,
                                            fsShowAllTabsLandscape,
                                            fsVisibleTabKeys
                                        )
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = fsShowAllTabsPortrait,
                                    onCheckedChange = {
                                        onUpdateFullScreenTabPrefs(it, fsShowAllTabsLandscape, fsVisibleTabKeys)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = palette.rose, checkmarkColor = palette.cream)
                                )
                                Text("Tampilkan semua tab (Portrait)", fontSize = 11.5.sp, color = palette.dark)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        onUpdateFullScreenTabPrefs(
                                            fsShowAllTabsPortrait,
                                            !fsShowAllTabsLandscape,
                                            fsVisibleTabKeys
                                        )
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = fsShowAllTabsLandscape,
                                    onCheckedChange = {
                                        onUpdateFullScreenTabPrefs(fsShowAllTabsPortrait, it, fsVisibleTabKeys)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = palette.rose, checkmarkColor = palette.cream)
                                )
                                Text("Tampilkan semua tab (Landscape)", fontSize = 11.5.sp, color = palette.dark)
                            }
                            HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 2.dp))
                            FULLSCREEN_MENU_TAB_OPTIONS.forEach { (key, label) ->
                                val isChecked = key in fsVisibleTabKeys
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            val next = fsVisibleTabKeys.toMutableSet()
                                            if (isChecked) {
                                                if (next.size > 1) next.remove(key)
                                            } else next.add(key)
                                            onUpdateFullScreenTabPrefs(fsShowAllTabsPortrait, fsShowAllTabsLandscape, next)
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            val next = fsVisibleTabKeys.toMutableSet()
                                            if (checked) next.add(key) else if (next.size > 1) next.remove(key)
                                            onUpdateFullScreenTabPrefs(fsShowAllTabsPortrait, fsShowAllTabsLandscape, next)
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = palette.rose, checkmarkColor = palette.cream)
                                    )
                                    Text(label, fontSize = 11.5.sp, color = palette.dark)
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "MENU UTAMA",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                color = palette.textMuted,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )

            // Render unified menu source as List (default unchanged) or responsive Grid
            if (mainMenuMode == MainMenuDisplayMode.LIST) {
                // Vertical Action List (untouched default behavior)
                menuItems.forEach { item ->
                    val isSelected = currentScreen == item.screen.route ||
                        (item.screen == Screen.SettingsHub && currentScreen.startsWith("settings_"))
                Surface(
                    onClick = {
                        onDismiss()
                        when {
                            item.onCustomClick != null -> item.onCustomClick.invoke()
                            item.key == "warehouse" && onOpenWarehouse != null -> onOpenWarehouse()
                            else -> onNavigate(item.screen)
                        }
                    },
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    color = if (isSelected) palette.softRose else palette.cream,
                    border = BorderStroke(1.dp, if (isSelected) palette.rose else palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .testTag(item.testTag)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(tokens.smallCornerRadius))
                                .background(if (isSelected) palette.rose else palette.palePink),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (isSelected) palette.contrastOn(palette.rose) else palette.readableInk(palette.rose, containerColor = palette.palePink),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = palette.dark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.subtitle,
                                fontSize = 11.sp,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!item.badgeText.isNullOrBlank()) {
                            Badge(containerColor = palette.rose, contentColor = palette.contrastOn(palette.rose)) {
                                Text(item.badgeText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = if (isSelected) palette.rose else palette.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                }
            } else {
                MainMenuGridView(
                    items = menuItems,
                    mode = mainMenuMode,
                    currentScreen = currentScreen,
                    isLandscape = isLandscape,
                    enableDragDrop = enableMenuDragDrop,
                    onItemClick = { item ->
                        onDismiss()
                        when {
                            item.onCustomClick != null -> item.onCustomClick.invoke()
                            item.key == "warehouse" && onOpenWarehouse != null -> onOpenWarehouse()
                            else -> onNavigate(item.screen)
                        }
                    },
                    onReorder = { newKeys ->
                        onReorderMenuItems?.invoke(newKeys)
                    }
                )
            }

            HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 4.dp))

            // Account controls + explicit Logout confirmation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onNavigate(Screen.Login)
                    },
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    colors = palette.outlinedActionColors(),
                    border = palette.outlinedActionBorder(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("menu_switch_account_btn")
                ) {
                    Icon(Icons.Default.ManageAccounts, contentDescription = null, tint = LocalContentColor.current, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (currentUser != null) "Kelola Akun" else "Login GitHub",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (currentUser != null) {
                    OutlinedButton(
                        onClick = { showLogoutConfirm = true },
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        colors = palette.outlinedActionColors(desiredContentColor = palette.error),
                        border = BorderStroke(1.dp, palette.error.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("menu_logout_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Logout",
                            tint = LocalContentColor.current,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Logout", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showThemePopup) {
        ThemeQuickSwitcherDialog(
            themeSettings = themeSettings,
            onUpdate = onUpdateThemeSettings,
            onOpenStudioPreview = {
                showThemePopup = false
                onDismiss()
                onNavigate(Screen.Appearance)
            },
            onOpenFullSettings = {
                showThemePopup = false
                onDismiss()
                onNavigate(Screen.SettingsAppearance)
            },
            onDismiss = { showThemePopup = false }
        )
    }

    if (showLogoutConfirm) {
        UniversalConfirmDialog(
            title = "Keluar dari Sesi GitHub?",
            message = "Token sesi aktif untuk @${currentUser?.login ?: "user"} akan dihapus dari memori aplikasi. Anda dapat login kembali kapan saja.",
            confirmText = "Ya, Logout",
            cancelText = "Batal",
            isDestructive = true,
            onConfirm = {
                onLogoutConfirmed()
                onDismiss()
            },
            onDismiss = { showLogoutConfirm = false }
        )
    }
}

@Composable
fun ThemeQuickSwitcherDialog(
    themeSettings: ThemeSettingsEntity,
    onUpdate: (ThemeSettingsEntity) -> Unit,
    onOpenStudioPreview: () -> Unit,
    onOpenFullSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    Dialog(onDismissRequest = onDismiss) {
        ModalToastOverlay()
        Surface(
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            color = palette.opaqueModalBg(0.97f),
            border = BorderStroke(1.dp, palette.modalBorderColor()),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pintasan Tema & Tampilan",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.dark
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                    }
                }

                Text("Mode Tonal & Preset Kruzen", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                val themeModes = listOf(
                    ThemeMode.TONAL_DARK to "M3 Tonal Dark",
                    ThemeMode.DEFAULT_BRAND to "Bawaan",
                    ThemeMode.LIGHT to "Light",
                    ThemeMode.DARK to "Dark",
                    ThemeMode.AMOLED_BLACK to "AMOLED",
                    ThemeMode.GLASS_LIGHT to "Glass Light",
                    ThemeMode.GLASS_DARK to "Glass Dark",
                    ThemeMode.GLASS_AURORA to "Glass Aurora",
                    ThemeMode.SYSTEM to "Sistem"
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    themeModes.chunked(2).forEach { rowModes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowModes.forEach { (mode, label) ->
                                val selected = !themeSettings.nexoraEnabled && themeSettings.themeMode == mode
                                Surface(
                                    onClick = { onUpdate(themeSettings.copy(nexoraEnabled = false, themeMode = mode)) },
                                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                                    color = if (selected) palette.rose else palette.palePink,
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_theme_${mode.name.lowercase()}")
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) palette.contrastOn(palette.rose) else palette.readableInk(palette.dark, containerColor = palette.palePink),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                            if (rowModes.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.border)

                Text("Paket Tema Nexora (8 Tema)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ThemePacks.chunked(2).forEach { rowPacks ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowPacks.forEach { pack ->
                                val selected = themeSettings.nexoraEnabled && themeSettings.nexoraThemeId == pack.id.name
                                Surface(
                                    onClick = {
                                        onUpdate(
                                            themeSettings.copy(
                                                nexoraEnabled = true,
                                                nexoraThemeId = pack.id.name
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                                    color = if (selected) palette.rose else palette.palePink,
                                    border = BorderStroke(1.dp, if (selected) pack.accent else palette.border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_nexora_${pack.id.name.lowercase()}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(pack.accent)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = pack.name,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) palette.contrastOn(palette.rose) else palette.readableInk(palette.dark, containerColor = palette.palePink),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        DarkMode.SYSTEM to "Sistem",
                        DarkMode.LIGHT to "Terang",
                        DarkMode.DARK to "Gelap"
                    ).forEach { (dm, label) ->
                        val selected = themeSettings.nexoraEnabled && themeSettings.nexoraDarkMode == dm.name
                        Surface(
                            onClick = {
                                onUpdate(
                                    themeSettings.copy(
                                        nexoraEnabled = true,
                                        nexoraDarkMode = dm.name
                                    )
                                )
                            },
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            color = if (selected) palette.accent else palette.palePink,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) palette.contrastOn(palette.accent) else palette.readableInk(palette.dark, containerColor = palette.palePink)
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onOpenStudioPreview,
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    colors = palette.accentButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_nexora_studio_btn")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Studio & Demo Preview 8 Tema", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Text("Warna Aksen Cepat", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                val accentSwatches = listOf(
                    "" to "Default",
                    "#7C9BFF" to "Periwinkle",
                    "#3B82F6" to "Blue",
                    "#10B981" to "Emerald",
                    "#EC4899" to "Pink",
                    "#8B5CF6" to "Violet"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    accentSwatches.forEach { (hex, label) ->
                        val selected = themeSettings.customAccentHex.equals(hex, ignoreCase = true)
                        val swatchColor = parseHexColorOrNull(hex) ?: palette.accent
                        Surface(
                            onClick = { onUpdate(themeSettings.copy(customAccentHex = hex)) },
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            color = if (selected) palette.rose else palette.palePink,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                if (hex.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                }
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) palette.contrastOn(palette.rose) else palette.readableInk(palette.dark, containerColor = palette.palePink)
                                )
                            }
                        }
                    }
                }

                Text("Kepadatan Tampilan", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        UiDensity.COMPACT to "Padat",
                        UiDensity.NORMAL to "Normal",
                        UiDensity.NYAMAN to "Nyaman"
                    ).forEach { (density, label) ->
                        val selected = themeSettings.uiDensity == density
                        Surface(
                            onClick = { onUpdate(themeSettings.copy(uiDensity = density)) },
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            color = if (selected) palette.rose else palette.palePink,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) palette.contrastOn(palette.rose) else palette.readableInk(palette.dark, containerColor = palette.palePink)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { onUpdate(ThemeSettingsEntity()) },
                        colors = palette.textActionColors(palette.error)
                    ) {
                        Text("Reset Default", fontSize = 11.sp)
                    }
                    Button(
                        onClick = onOpenFullSettings,
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        colors = palette.roseButtonColors()
                    ) {
                        Text("Pengaturan Tema", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
