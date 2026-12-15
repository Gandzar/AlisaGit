package dev.bagja.alisagit.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.model.GitHubRepo
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.OAuthHelper
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsCredentialsScreen(
    repository: GitHubRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    appViewModel: AppStateViewModel? = null
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current

    val configState by repository.dbHelper.configState.collectAsState()
    val repoWebhooks by repository.dbHelper.repoWebhooks.collectAsState()
    val activeGlobalRepo by (appViewModel?.activeGlobalRepo?.collectAsState() ?: remember { mutableStateOf(null) })
    val isGlobalRefreshingRepos by (appViewModel?.isRefreshingRepos?.collectAsState() ?: remember { mutableStateOf(false) })
    val dashState by (appViewModel?.dashboardState?.collectAsState() ?: remember { mutableStateOf(null) })

    var clientId by remember(configState.clientId) { mutableStateOf(configState.clientId) }
    var clientSecret by remember(configState.clientSecret) { mutableStateOf(configState.clientSecret) }
    var sessionPassword by remember(configState.sessionPassword) { mutableStateOf(configState.sessionPassword) }
    var apiUrl by remember(configState.githubApiUrl) { mutableStateOf(configState.githubApiUrl) }
    var defaultBranch by remember(configState.defaultBranch) { mutableStateOf(configState.defaultBranch) }
    var autoReadme by remember(configState.autoReadme) { mutableStateOf(configState.autoReadme) }
    var autoLicense by remember(configState.autoLicense) { mutableStateOf(configState.autoLicense) }
    var autoGitignore by remember(configState.autoGitignore) { mutableStateOf(configState.autoGitignore) }

    var showSessionPassword by remember { mutableStateOf(false) }
    var showClientSecret by remember { mutableStateOf(false) }
    var showSaveConfigConfirmDialog by remember { mutableStateOf(false) }

    // Vercel webhook manager states
    var availableRepos by remember { mutableStateOf<List<GitHubRepo>>(emptyList()) }
    var isRefreshingWebhookRepos by remember { mutableStateOf(false) }
    var webhookRepoInput by remember { mutableStateOf("") }
    var webhookUrlInput by remember { mutableStateOf("") }
    var deployingWebhookRepo by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(dashState?.repos) {
        val shared = dashState?.repos.orEmpty()
        if (shared.isNotEmpty()) {
            availableRepos = shared
        }
    }

    LaunchedEffect(activeGlobalRepo?.fullName, configState.enableGlobalRepoSync) {
        val globalFull = activeGlobalRepo?.fullName
        if (configState.enableGlobalRepoSync && !globalFull.isNullOrBlank()) {
            webhookRepoInput = globalFull
            val existing = repoWebhooks.find { it.repoFullName == globalFull }
            if (existing != null) {
                webhookUrlInput = existing.vercelHookUrl
            }
        }
    }

    LaunchedEffect(Unit) {
        repository.getRepositories().onSuccess { list ->
            availableRepos = list
            if (webhookRepoInput.isBlank() && list.isNotEmpty()) {
                webhookRepoInput = activeGlobalRepo?.fullName ?: list.first().fullName
            }
        }
    }

    fun updateConfigImmediate(transform: (AppConfigEntity) -> AppConfigEntity) {
        scope.launch {
            val updated = transform(repository.dbHelper.configState.value)
            repository.dbHelper.saveConfig(updated)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .testTag("settings_credentials_screen")
    ) {
        SettingsSubPageHeader(
            title = "Kustomisasi Kredensial & Sesi",
            subtitle = "OAuth Client ID/Secret, Session Password, Default Branch & Safety Toggles",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (tokens.isCompact) 14.dp else 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Credentials & Session Card
            SettingsSectionCard {
                Text(
                    text = "Kredensial OAuth & Sesi Backend",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = palette.dark
                )
                ThinHighlightText(
                    text = "Tersedia nilai fallback otomatis jika kolom dikosongkan. Gunakan ikon mata untuk menampilkan/menyembunyikan secret.",
                    color = palette.textMuted
                )

                OutlinedTextField(
                    value = sessionPassword,
                    onValueChange = { sessionPassword = it },
                    label = { Text("SESSION_PASSWORD (Backend Secret)") },
                    singleLine = true,
                    visualTransformation = if (showSessionPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(12.dp),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showSessionPassword = !showSessionPassword },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("toggle_session_password_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showSessionPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showSessionPassword) "Sembunyikan Session Password" else "Tampilkan Session Password",
                                    tint = palette.rose
                                )
                            }
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Session Password", sessionPassword))
                                    toastController.showSuccess("Password sesi disalin!")
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Salin", tint = palette.rose, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("config_session_password_input")
                )

                val len = sessionPassword.length
                val isValidLen = len >= 32
                ThinHighlightText(
                    text = if (isValidLen) "✓ Panjang: $len karakter (Memenuhi syarat >= 32 char)"
                    else "⚠️ Panjang: $len karakter (Disarankan minimal 32 karakter)",
                    color = if (isValidLen) palette.success else MaterialTheme.colorScheme.error
                )

                OutlinedTextField(
                    value = clientId,
                    onValueChange = { clientId = it },
                    label = { Text("GitHub OAuth Client ID") },
                    placeholder = { Text(OAuthHelper.FALLBACK_CLIENT_ID) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("config_client_id_input")
                )
                ThinHighlightText(
                    text = "Fallback: ${if (clientId.isBlank()) "Aktif (${OAuthHelper.FALLBACK_CLIENT_ID})" else "Nilai kustom aktif"}",
                    color = palette.textMuted
                )

                OutlinedTextField(
                    value = clientSecret,
                    onValueChange = { clientSecret = it },
                    label = { Text("GitHub OAuth Client Secret") },
                    placeholder = { Text("Masukkan Client Secret atau kosongkan untuk fallback") },
                    singleLine = true,
                    visualTransformation = if (showClientSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showClientSecret = !showClientSecret },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_client_secret_visibility")
                        ) {
                            Icon(
                                imageVector = if (showClientSecret) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showClientSecret) "Sembunyikan Client Secret" else "Tampilkan Client Secret",
                                tint = palette.rose
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("config_client_secret_input")
                )
                ThinHighlightText(
                    text = "Fallback: ${if (clientSecret.isBlank()) "Default aktif" else "Nilai kustom aktif (${clientSecret.length} karakter)"}",
                    color = palette.textMuted
                )

                OutlinedTextField(
                    value = apiUrl,
                    onValueChange = { apiUrl = it },
                    label = { Text("GitHub API Base URL") },
                    placeholder = { Text("https://api.github.com/") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("config_api_url_input")
                )

                OutlinedTextField(
                    value = defaultBranch,
                    onValueChange = { defaultBranch = it },
                    label = { Text("Default Git Branch") },
                    placeholder = { Text("main") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Template Standar Upload", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = autoReadme,
                        onClick = { autoReadme = !autoReadme },
                        label = { Text("Auto README", fontSize = 11.sp) },
                        colors = palette.filterChipColors(selectedContainer = palette.rose),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    FilterChip(
                        selected = autoLicense.isNotEmpty(),
                        onClick = {
                            autoLicense = when (autoLicense) {
                                "MIT" -> "Apache 2.0"
                                "Apache 2.0" -> ""
                                else -> "MIT"
                            }
                        },
                        label = { Text("Licence: ${autoLicense.ifBlank { "Off" }}", fontSize = 11.sp) },
                        colors = palette.filterChipColors(selectedContainer = palette.rose),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    FilterChip(
                        selected = autoGitignore.isNotEmpty(),
                        onClick = {
                            autoGitignore = when (autoGitignore) {
                                "Node" -> "Android"
                                "Android" -> "Python"
                                "Python" -> ""
                                else -> "Node"
                            }
                        },
                        label = { Text(".gitignore: ${autoGitignore.ifBlank { "Off" }}", fontSize = 11.sp) },
                        colors = palette.filterChipColors(selectedContainer = palette.rose),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }

                Button(
                    onClick = { showSaveConfigConfirmDialog = true },
                    colors = palette.roseButtonColors(),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("save_config_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Simpan ke Database Backend", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            // 1B. Global Repository Sync & Auto-Refresh Customization (Checkboxes)
            SettingsSectionCard {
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
                    text = "Kustomisasi perilaku semua pemilih repositori menggunakan checkbox di bawah ini. Tersimpan otomatis ke SQLite.",
                    color = palette.textMuted
                )

                RepoSyncQuickPanel(
                    configState = configState,
                    onUpdateConfig = { transform ->
                        if (appViewModel != null) {
                            appViewModel.updateRepoSyncPreferences(transform)
                        } else {
                            updateConfigImmediate(transform)
                        }
                    },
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

            // 1C. Incremental Data Refresh (1-100%), Fast Logs & Auto .txt Export Customization
            AccelerationAndLogSettingsCards(
                configState = configState,
                sampleRepoFullName = activeGlobalRepo?.fullName ?: configState.lastSelectedRepoFullName.ifBlank { null },
                onUpdateConfig = { transform ->
                    if (appViewModel != null) {
                        appViewModel.updateRepoSyncPreferences(transform)
                    } else {
                        updateConfigImmediate(transform)
                    }
                }
            )

            // 1D. Quick Upload, ZIP Confirmation, Wrap to Folder, Inline File Manager & About Screen Checkboxes
            UploadAndAboutSettingsCard(
                configState = configState,
                onUpdateConfig = { transform ->
                    if (appViewModel != null) {
                        appViewModel.updateRepoSyncPreferences(transform)
                    } else {
                        updateConfigImmediate(transform)
                    }
                }
            )

            // 2. Master Feature Control Toggles (10 Safety Switches)
            SettingsSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ToggleOn, contentDescription = null, tint = palette.rose, modifier = Modifier.size(22.dp))
                    Text(
                        text = "Panel Kontrol Fitur (Safety Toggles)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = palette.dark
                    )
                }
                ThinHighlightText(
                    text = "Matikan fitur kapan saja untuk kembali ke perilaku standar bawaan. Tersimpan otomatis ke SQLite.",
                    color = palette.textMuted
                )

                FeatureToggleRow(
                    title = "High-Speed Editor (>100 KB)",
                    subtitle = "Virtualisasi LazyColumn per baris anti-lag & quick-symbol bar. OFF = editor bawaan.",
                    checked = configState.useFastHighSpeedEditor,
                    palette = palette,
                    onCheckedChange = { v -> updateConfigImmediate { it.copy(useFastHighSpeedEditor = v) } }
                )
                FeatureToggleRow(
                    title = "ZIP Deep Editor (Bongkar & Repack)",
                    subtitle = "Bongkar arsip .zip, edit/tambah/hapus isi, lalu zip ulang & commit.",
                    checked = configState.enableZipDeepEditor,
                    palette = palette,
                    onCheckedChange = { v -> updateConfigImmediate { it.copy(enableZipDeepEditor = v) } }
                )
                FeatureToggleRow(
                    title = "Notifikasi Sistem Aktivitas",
                    subtitle = "Kirim notifikasi status upload, unduhan ZIP/APK, & alert error HTTP.",
                    checked = configState.enableSystemNotifications,
                    palette = palette,
                    onCheckedChange = { v -> updateConfigImmediate { it.copy(enableSystemNotifications = v) } }
                )
                FeatureToggleRow(
                    title = "Log Error Advisor & Tombol (i)",
                    subtitle = "Penjelasan arti, penyebab, & solusi error HTTP 401/403/404/409 di log jaringan.",
                    checked = configState.enableLogErrorAdvisor,
                    palette = palette,
                    onCheckedChange = { v -> updateConfigImmediate { it.copy(enableLogErrorAdvisor = v) } }
                )
                FeatureToggleRow(
                    title = "Branch Compare & Merge (Files)",
                    subtitle = "Bandingkan diff file antar-branch dan gabungkan langsung di File Manager.",
                    checked = configState.enableBranchCompare,
                    palette = palette,
                    onCheckedChange = { v -> updateConfigImmediate { it.copy(enableBranchCompare = v) } }
                )
                FeatureToggleRow(
                    title = "Tombol Instal APK Langsung",
                    subtitle = "Tampilkan tombol 'Instal APK' di tab Downloads via FileProvider aman.",
                    checked = configState.enableAutoInstallApk,
                    palette = palette,
                    onCheckedChange = { v -> updateConfigImmediate { it.copy(enableAutoInstallApk = v) } }
                )
                FeatureToggleRow(
                    title = "Smart .gitignore Filter (Uploader)",
                    subtitle = "Saring node_modules, build/, .gradle, dan file .gitignore saat import ZIP/Folder.",
                    checked = configState.enableSmartGitignore,
                    palette = palette,
                    onCheckedChange = { v -> updateConfigImmediate { it.copy(enableSmartGitignore = v) } }
                )
                FeatureToggleRow(
                    title = "Rate Limit Pacer (Anti-401/403)",
                    subtitle = "Jeda mikro & batching otomatis saat mengunggah ratusan hingga ribuan file.",
                    checked = configState.enableRateLimitPacer,
                    palette = palette,
                    onCheckedChange = { v -> updateConfigImmediate { it.copy(enableRateLimitPacer = v) } }
                )
                FeatureToggleRow(
                    title = "Vercel Webhook 1-Click Deploy",
                    subtitle = "Aktifkan trigger Deploy Hook Vercel per repositori di Files & Settings.",
                    checked = configState.enableVercelWebhook,
                    palette = palette,
                    onCheckedChange = { v -> updateConfigImmediate { it.copy(enableVercelWebhook = v) } }
                )
                FeatureToggleRow(
                    title = "Global Repo Code Search",
                    subtitle = "Pencarian teks/kode lintas seluruh berkas repositori di tab Files.",
                    checked = configState.enableGlobalRepoSearch,
                    palette = palette,
                    onCheckedChange = { v -> updateConfigImmediate { it.copy(enableGlobalRepoSearch = v) } }
                )
            }

            // 3. Vercel Deploy Hooks Manager (only if toggle is ON)
            if (configState.enableVercelWebhook) {
                SettingsSectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = palette.rose, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Vercel Deploy Hooks per Repositori",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = palette.dark
                        )
                    }
                    ThinHighlightText(
                        text = "Simpan Deploy Hook URL Vercel untuk memicu build & deploy 1-klik dari sini atau dari tab Files.",
                        color = palette.textMuted
                    )

                    if (availableRepos.isNotEmpty()) {
                        val selectedWebhookRepo = availableRepos.find { it.fullName == webhookRepoInput }
                        SearchableDropdownField(
                            title = "Pilih Repositori Vercel Hook",
                            items = availableRepos,
                            selectedItem = selectedWebhookRepo,
                            selectedDisplayText = webhookRepoInput.ifBlank { "Pilih Repositori..." },
                            itemLabel = { it.fullName },
                            itemSubtitle = { it.description ?: "Branch: ${it.defaultBranch}" },
                            itemBadge = { if (it.isPrivate) "Private" else "Public" },
                            leadingIcon = Icons.Default.FolderSpecial,
                            searchPlaceholder = "🔍 Cari repositori...",
                            onSelect = { repo ->
                                webhookRepoInput = repo.fullName
                                val existing = repoWebhooks.find { it.repoFullName == repo.fullName }
                                if (existing != null) webhookUrlInput = existing.vercelHookUrl
                                appViewModel?.selectRepositoryGlobally(repo, source = "settings")
                            },
                            onRefresh = {
                                if (appViewModel != null) {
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
                                } else {
                                    scope.launch {
                                        isRefreshingWebhookRepos = true
                                        val oldSet = availableRepos.map { it.fullName }.toSet()
                                        repository.getRepositories().fold(
                                            onSuccess = { list ->
                                                availableRepos = list
                                                val newOnes = if (oldSet.isNotEmpty()) {
                                                    list.filter { it.fullName !in oldSet }.map { it.fullName }
                                                } else emptyList()
                                                val msg = if (newOnes.isNotEmpty()) {
                                                    val preview = newOnes.take(3).joinToString(", ")
                                                    val extra = if (newOnes.size > 3) " +${newOnes.size - 3} lainnya" else ""
                                                    "✨ ${newOnes.size} repo baru terdeteksi: $preview$extra"
                                                } else {
                                                    "Daftar repositori diperbarui (${list.size} repo)"
                                                }
                                                toastController.showSuccess(msg)
                                            },
                                            onFailure = { err ->
                                                toastController.showError(err.localizedMessage ?: "Gagal memuat repositori")
                                            }
                                        )
                                        isRefreshingWebhookRepos = false
                                    }
                                }
                            },
                            isRefreshing = isGlobalRefreshingRepos || isRefreshingWebhookRepos,
                            enableRepoSyncQuickCustomize = true,
                            configState = configState,
                            onUpdateConfig = { transform ->
                                if (appViewModel != null) {
                                    appViewModel.updateRepoSyncPreferences(transform)
                                } else {
                                    updateConfigImmediate(transform)
                                }
                            },
                            onOpenAutoRefresh = if (appViewModel != null) {
                                { appViewModel.refreshRepoPickerIfAllowed(force = false) }
                            } else null,
                            modifier = Modifier.fillMaxWidth(),
                            testTagName = "vercel_repo_searchable_dropdown"
                        )
                    }

                    OutlinedTextField(
                        value = webhookRepoInput,
                        onValueChange = { webhookRepoInput = it },
                        label = { Text("Repositori (owner/repo)") },
                        placeholder = { Text("username/my-web-app") },
                        singleLine = true,
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = webhookUrlInput,
                        onValueChange = { webhookUrlInput = it },
                        label = { Text("Vercel Deploy Hook URL") },
                        placeholder = { Text("https://api.vercel.com/v1/integrations/deploy/...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val repoKey = webhookRepoInput.trim()
                            val hookUrl = webhookUrlInput.trim()
                            if (repoKey.isEmpty() || !hookUrl.startsWith("http")) {
                                toastController.showError("Isi owner/repo dan URL Webhook Vercel yang valid!")
                                return@Button
                            }
                            scope.launch {
                                repository.dbHelper.saveRepoWebhook(repoKey, hookUrl)
                                toastController.showSuccess("Webhook Vercel untuk $repoKey tersimpan!")
                                webhookUrlInput = ""
                            }
                        },
                        colors = palette.roseButtonColors(),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan Deploy Hook", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    if (repoWebhooks.isNotEmpty()) {
                        HorizontalDivider(color = palette.border)
                        val sdf = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
                        repoWebhooks.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.palePink,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.repoFullName, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.dark)
                                        ThinHighlightText(item.vercelHookUrl, maxLines = 1, color = palette.textMuted)
                                        if (item.lastDeployedAt > 0L) {
                                            ThinHighlightText("Terakhir deploy: ${sdf.format(Date(item.lastDeployedAt))}", fontSize = 10.sp, color = palette.rose)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Button(
                                        onClick = {
                                            deployingWebhookRepo = item.repoFullName
                                            scope.launch {
                                                repository.triggerVercelWebhook(item.repoFullName, item.vercelHookUrl).fold(
                                                    onSuccess = { msg -> toastController.showSuccess(msg) },
                                                    onFailure = { err -> toastController.showError("Deploy gagal: ${err.localizedMessage}") }
                                                )
                                                deployingWebhookRepo = null
                                            }
                                        },
                                        enabled = deployingWebhookRepo != item.repoFullName,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        colors = palette.roseButtonColors(),
                                        modifier = Modifier.heightIn(min = 38.dp)
                                    ) {
                                        Text(
                                            if (deployingWebhookRepo == item.repoFullName) "..." else "Deploy",
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                repository.dbHelper.deleteRepoWebhook(item.repoFullName)
                                                toastController.showSuccess("Hook ${item.repoFullName} dihapus")
                                            }
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Hook", tint = palette.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveConfigConfirmDialog) {
        UniversalConfirmDialog(
            title = "Simpan Konfigurasi & Kredensial?",
            message = "Perubahan pada Client ID, Secret, API Base URL, dan Session Password akan disimpan secara persisten di database SQLite.",
            confirmText = "Simpan",
            onConfirm = {
                scope.launch {
                    val newConfig = configState.copy(
                        clientId = clientId.trim(),
                        clientSecret = clientSecret.trim(),
                        sessionPassword = sessionPassword.trim().ifEmpty { OAuthHelper.FALLBACK_SESSION_PASSWORD },
                        githubApiUrl = apiUrl.trim().ifEmpty { "https://api.github.com/" },
                        defaultBranch = defaultBranch.trim().ifEmpty { "main" },
                        autoReadme = autoReadme,
                        autoLicense = autoLicense,
                        autoGitignore = autoGitignore
                    )
                    repository.dbHelper.saveConfig(newConfig)
                    OAuthHelper.saveOAuthCredentials(
                        context,
                        clientId.trim(),
                        clientSecret.trim(),
                        sessionPassword.trim().ifEmpty { OAuthHelper.FALLBACK_SESSION_PASSWORD }
                    )
                    repository.updateApiBaseUrl(newConfig.githubApiUrl)
                    toastController.showSuccess("Konfigurasi & Session Password tersimpan ke Database!")
                }
            },
            onDismiss = { showSaveConfigConfirmDialog = false }
        )
    }
}
