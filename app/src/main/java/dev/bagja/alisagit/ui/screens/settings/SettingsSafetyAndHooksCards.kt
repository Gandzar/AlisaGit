package dev.bagja.alisagit.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.model.GitHubRepo
import dev.bagja.alisagit.data.model.RepoWebhookEntity
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.components.LocalToastController
import dev.bagja.alisagit.ui.components.SearchableDropdownField
import dev.bagja.alisagit.ui.components.ThinHighlightText
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SafetyTogglesSettingsCard(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier,
    includeWordWrapToggle: Boolean = true
) {
    val palette = LocalKruzenPalette.current

    SettingsSectionCard(modifier = modifier.testTag("settings_safety_toggles_card")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.ToggleOn, contentDescription = null, tint = palette.rose, modifier = Modifier.size(22.dp))
            Text(
                text = "Panel Kontrol Fitur (10 Safety Toggles)",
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
            onCheckedChange = { v -> onUpdateConfig { it.copy(useFastHighSpeedEditor = v) } }
        )
        if (includeWordWrapToggle) {
            FeatureToggleRow(
                title = "Bungkus Kata (Word Wrap) Default Editor",
                subtitle = "Otomatis membungkus baris panjang saat membuka file di Editor.",
                checked = configState.editorWordWrapDefault,
                palette = palette,
                onCheckedChange = { v -> onUpdateConfig { it.copy(editorWordWrapDefault = v) } }
            )
        }
        FeatureToggleRow(
            title = "ZIP Deep Editor (Bongkar & Repack)",
            subtitle = "Bongkar arsip .zip, edit/tambah/hapus isi, lalu zip ulang & commit.",
            checked = configState.enableZipDeepEditor,
            palette = palette,
            onCheckedChange = { v -> onUpdateConfig { it.copy(enableZipDeepEditor = v) } }
        )
        FeatureToggleRow(
            title = "Notifikasi Sistem Aktivitas",
            subtitle = "Kirim notifikasi status upload, unduhan ZIP/APK, & alert error HTTP.",
            checked = configState.enableSystemNotifications,
            palette = palette,
            onCheckedChange = { v -> onUpdateConfig { it.copy(enableSystemNotifications = v) } }
        )
        FeatureToggleRow(
            title = "Log Error Advisor & Tombol (i)",
            subtitle = "Penjelasan arti, penyebab, & solusi error HTTP 401/403/404/409 di log jaringan.",
            checked = configState.enableLogErrorAdvisor,
            palette = palette,
            onCheckedChange = { v -> onUpdateConfig { it.copy(enableLogErrorAdvisor = v) } }
        )
        FeatureToggleRow(
            title = "Branch Compare & Merge (Files)",
            subtitle = "Bandingkan diff file antar-branch dan gabungkan langsung di File Manager.",
            checked = configState.enableBranchCompare,
            palette = palette,
            onCheckedChange = { v -> onUpdateConfig { it.copy(enableBranchCompare = v) } }
        )
        FeatureToggleRow(
            title = "Tombol Instal APK Langsung",
            subtitle = "Tampilkan tombol 'Instal APK' di tab Downloads via FileProvider aman.",
            checked = configState.enableAutoInstallApk,
            palette = palette,
            onCheckedChange = { v -> onUpdateConfig { it.copy(enableAutoInstallApk = v) } }
        )
        FeatureToggleRow(
            title = "Smart .gitignore Filter (Uploader)",
            subtitle = "Saring node_modules, build/, .gradle, dan file .gitignore saat import ZIP/Folder.",
            checked = configState.enableSmartGitignore,
            palette = palette,
            onCheckedChange = { v -> onUpdateConfig { it.copy(enableSmartGitignore = v) } }
        )
        FeatureToggleRow(
            title = "Rate Limit Pacer (Anti-401/403)",
            subtitle = "Jeda mikro & batching otomatis saat mengunggah ratusan hingga ribuan file.",
            checked = configState.enableRateLimitPacer,
            palette = palette,
            onCheckedChange = { v -> onUpdateConfig { it.copy(enableRateLimitPacer = v) } }
        )
        FeatureToggleRow(
            title = "Vercel Webhook 1-Click Deploy",
            subtitle = "Aktifkan trigger Deploy Hook Vercel per repositori di Files & Settings.",
            checked = configState.enableVercelWebhook,
            palette = palette,
            onCheckedChange = { v -> onUpdateConfig { it.copy(enableVercelWebhook = v) } }
        )
        FeatureToggleRow(
            title = "Global Repo Code Search",
            subtitle = "Pencarian teks/kode lintas seluruh berkas repositori di tab Files.",
            checked = configState.enableGlobalRepoSearch,
            palette = palette,
            onCheckedChange = { v -> onUpdateConfig { it.copy(enableGlobalRepoSearch = v) } }
        )
    }
}

@Composable
fun VercelWebhookManagerCard(
    repository: GitHubRepository,
    configState: AppConfigEntity,
    repoWebhooks: List<RepoWebhookEntity>,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier,
    appViewModel: AppStateViewModel? = null
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current

    val activeGlobalRepo by (appViewModel?.activeGlobalRepo?.collectAsState() ?: remember { mutableStateOf(null) })
    val isGlobalRefreshingRepos by (appViewModel?.isRefreshingRepos?.collectAsState() ?: remember { mutableStateOf(false) })
    val dashState by (appViewModel?.dashboardState?.collectAsState() ?: remember { mutableStateOf(null) })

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
        if (availableRepos.isEmpty()) {
            repository.getRepositories().onSuccess { list ->
                availableRepos = list
                if (webhookRepoInput.isBlank() && list.isNotEmpty()) {
                    webhookRepoInput = activeGlobalRepo?.fullName ?: list.first().fullName
                }
            }
        } else if (webhookRepoInput.isBlank()) {
            webhookRepoInput = activeGlobalRepo?.fullName ?: availableRepos.first().fullName
        }
    }

    SettingsSectionCard(modifier = modifier.testTag("settings_vercel_webhooks_card")) {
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
                onUpdateConfig = onUpdateConfig,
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
