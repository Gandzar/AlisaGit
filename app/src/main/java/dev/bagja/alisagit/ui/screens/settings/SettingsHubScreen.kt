package dev.bagja.alisagit.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import dev.bagja.alisagit.data.model.UserProfile
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.SmartCacheManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class SettingsMenuEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val targetScreen: Screen,
    val testTag: String,
    val badgeText: String? = null,
    val isAlertBadge: Boolean = false
)

@Composable
fun SettingsHubScreen(
    repository: GitHubRepository,
    currentUser: UserProfile?,
    onNavigate: (Screen) -> Unit,
    onLogoutConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val toastController = LocalToastController.current

    val networkLogs by repository.dbHelper.recentLogs.collectAsState()
    val latestHttpError by repository.dbHelper.latestHttpError.collectAsState()
    val commitHistory by repository.dbHelper.commitHistory.collectAsState()
    val configState by repository.dbHelper.configState.collectAsState()
    val scope = rememberCoroutineScope()

    var showLogoutConfirm by remember { mutableStateOf(false) }

    BackHandler { onNavigate(Screen.Dashboard) }

    val settingsEntries = remember(
        networkLogs.size,
        latestHttpError,
        commitHistory.size,
        configState.themeSettings,
        configState.notificationStyleMode,
        configState.enableFloatingToastEngine
    ) {
        val activeThemeLabel = if (configState.themeSettings.nexoraEnabled) {
            "Nexora: ${configState.themeSettings.nexoraThemeId}"
        } else {
            configState.themeSettings.themeMode.name
        }
        listOf(
            SettingsMenuEntry(
                title = "Kustomisasi Kredensial & Sesi",
                subtitle = "SESSION_PASSWORD, GitHub OAuth Client ID/Secret, API Base URL, Default Branch, Auto README & Licence",
                icon = Icons.Default.Key,
                targetScreen = Screen.SettingsCredentials,
                testTag = "settings_item_credentials"
            ),
            SettingsMenuEntry(
                title = "Notifikasi & Toast Engine",
                subtitle = "4 gaya toast (${configState.notificationStyleMode.label}), posisi, durasi, haptic & native fallback",
                icon = Icons.Default.NotificationsActive,
                targetScreen = Screen.SettingsNotifications,
                testTag = "settings_item_notifications",
                badgeText = if (configState.enableFloatingToastEngine) configState.notificationStyleMode.label else "OFF"
            ),
            SettingsMenuEntry(
                title = "Tema & Tampilan UI",
                subtitle = "Pilihan palet warna, mode gelap tonal, dan ukuran teks ($activeThemeLabel)",
                icon = Icons.Default.Palette,
                targetScreen = Screen.SettingsAppearance,
                testTag = "settings_item_appearance"
            ),
            SettingsMenuEntry(
                title = "Log Jaringan & API",
                subtitle = "Inspeksi request/response GitHub API secara real-time",
                icon = Icons.Default.NetworkCheck,
                targetScreen = Screen.SettingsNetworkLogs,
                testTag = "settings_item_network",
                badgeText = when {
                    latestHttpError != null -> "Error ${latestHttpError?.statusCode}"
                    networkLogs.isNotEmpty() -> "${networkLogs.size}"
                    else -> null
                },
                isAlertBadge = latestHttpError != null
            ),
            SettingsMenuEntry(
                title = "Database SQLite Backend",
                subtitle = "Status penyimpanan lokal, backup/restore, dan bersihkan cache",
                icon = Icons.Default.Storage,
                targetScreen = Screen.SettingsDatabase,
                testTag = "settings_item_database",
                badgeText = if (commitHistory.isNotEmpty()) "${commitHistory.size} commit" else null
            ),
            SettingsMenuEntry(
                title = "Tentang Aplikasi",
                subtitle = "Profil pengembang Gandzar, AlisaGit & Base XIYU-GITHUB-UPLOADER",
                icon = Icons.Default.AutoAwesome,
                targetScreen = Screen.About,
                testTag = "settings_item_tentang_aplikasi"
            ),
            SettingsMenuEntry(
                title = "Info Sistem & Versi",
                subtitle = "Detail perangkat, versi build, dan laporan diagnostik",
                icon = Icons.Default.Info,
                targetScreen = Screen.SettingsSystemInfo,
                testTag = "settings_item_about"
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (tokens.isCompact) 14.dp else 18.dp, vertical = 14.dp)
            .testTag("settings_hub_screen"),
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
                    text = "Pengaturan AlisaGit",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.dark
                )
                ThinHighlightText(
                    text = "BY KRUZENLAB - GANDZAR DEVELOPER · Pilih sub-menu di bawah untuk layar penuh.",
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

        // Nested Settings List (Android Settings Style)
        settingsEntries.forEach { entry ->
            Surface(
                onClick = { onNavigate(entry.targetScreen) },
                shape = RoundedCornerShape(tokens.cardCornerRadius),
                color = palette.cardBg,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .testTag(entry.testTag)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(tokens.smallCornerRadius))
                            .background(palette.palePink),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = entry.icon,
                            contentDescription = null,
                            tint = palette.rose,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = entry.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.dark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = entry.subtitle,
                            fontSize = 12.sp,
                            color = palette.textMuted,
                            lineHeight = 16.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!entry.badgeText.isNullOrBlank()) {
                        val badgeBg = if (entry.isAlertBadge) palette.error.copy(alpha = 0.16f) else palette.softRose
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = badgeBg
                        ) {
                            Text(
                                text = entry.badgeText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.readableInk(
                                    desiredColor = if (entry.isAlertBadge) palette.error else palette.rose,
                                    containerColor = badgeBg
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                maxLines = 1
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Main Menu Bottom Sheet Display Mode & Drag-Drop Reorder Settings
        MainMenuSettingsCard(
            configState = configState,
            onSelectMode = { mode ->
                scope.launch {
                    val latest = repository.dbHelper.configState.value
                    repository.dbHelper.saveConfig(latest.copy(mainMenuMode = mode.id))
                    toastController.showSuccess("Gaya Menu Utama diubah ke ${mode.label}")
                }
            },
            onToggleDragDrop = { enabled ->
                scope.launch {
                    val latest = repository.dbHelper.configState.value
                    repository.dbHelper.saveConfig(latest.copy(enableMenuDragDrop = enabled))
                    toastController.showInfo(
                        if (enabled) "Geser menu (long-press) diaktifkan!" else "Geser menu dinonaktifkan"
                    )
                }
            },
            onResetOrder = {
                scope.launch {
                    val latest = repository.dbHelper.configState.value
                    repository.dbHelper.saveConfig(latest.copy(mainMenuOrderCsv = ""))
                    toastController.showSuccess("Urutan menu dikembalikan ke bawaan")
                }
            }
        )

        val settingsContext = LocalContext.current
        val warehouseItems by repository.dbHelper.warehouseItems.collectAsState()
        var previewCacheBytes by remember { mutableStateOf(0L) }
        var showSettingsWarehouseSheet by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            previewCacheBytes = withContext(Dispatchers.IO) {
                SmartCacheManager.getTotalCacheBytes(settingsContext)
            }
        }

        SmartCacheSettingsCard(
            currentBytes = previewCacheBytes,
            limitMb = configState.previewCacheLimitMb,
            warehouseCount = warehouseItems.size,
            onSelectLimitMb = { mb ->
                scope.launch {
                    val latest = repository.dbHelper.configState.value
                    repository.dbHelper.saveConfig(latest.copy(previewCacheLimitMb = mb))
                    toastController.showSuccess("Batas cache preview diatur ke $mb MB")
                }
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

        // Active Account & Explicit Logout Card
        SettingsSectionCard(modifier = Modifier.padding(top = 4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (currentUser != null) "Akun Aktif: @${currentUser.login}" else "Belum Terhubung ke GitHub",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark
                    )
                    ThinHighlightText(
                        text = if (currentUser != null) {
                            "Kelola multi-akun atau keluar dari sesi aktif dengan aman."
                        } else {
                            "Masuk via GitHub OAuth / PAT untuk mulai mengunggah ke repositori."
                        },
                        color = palette.textMuted
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onNavigate(Screen.Login) },
                    colors = palette.outlinedActionColors(palette.dark),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    border = palette.outlinedActionBorder(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_manage_account_btn")
                ) {
                    Icon(Icons.Default.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (currentUser != null) "Kelola Akun" else "Login GitHub",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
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

        AttributionFooter()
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
