package dev.bagja.alisagit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.bagja.alisagit.data.model.GitHubRepo
import dev.bagja.alisagit.data.model.UserProfile
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.AdaptiveTabKeys
import dev.bagja.alisagit.util.ZipExtractor
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    appViewModel: AppStateViewModel,
    currentUser: UserProfile?,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val repository = appViewModel.repository
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val toastController = LocalToastController.current

    val dashState by appViewModel.dashboardState.collectAsState()
    val activeGlobalRepo by appViewModel.activeGlobalRepo.collectAsState()
    val configState by repository.dbHelper.configState.collectAsState()
    val repoUpstreams by appViewModel.repoUpstreams.collectAsState()
    val stagedFiles by repository.dbHelper.stagedFiles.collectAsState()
    val repos = dashState.repos
    val isLoadingRepos = dashState.isLoading
    val rateLimit by repository.rateLimit.collectAsState()
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    var repoToDelete by remember { mutableStateOf<GitHubRepo?>(null) }
    var showDuplicateDialog by remember { mutableStateOf(false) }
    var duplicateInitialSource by remember { mutableStateOf<GitHubRepo?>(null) }
    var upstreamSyncTarget by remember { mutableStateOf<GitHubRepo?>(null) }
    var repoSearchQuery by remember { mutableStateOf("") }
    var repoPrivacyFilter by remember { mutableStateOf("ALL") }
    var showRepoSyncCustomize by remember { mutableStateOf(false) }

    fun manualRefreshRepos() {
        appViewModel.rescanAllRepositoriesWithSummary(forceFull = false) { summary, err ->
            if (err == null) {
                toastController.showSuccess(
                    summary?.buildToastMessage("Dashboard diperbarui")
                        ?: "Dashboard diperbarui!"
                )
            } else {
                toastController.showError("Gagal memuat repositori: $err")
            }
        }
    }

    LaunchedEffect(Unit) {
        appViewModel.ensureDashboardInitialized()
    }

    val publicCount = remember(repos) { repos.count { !it.isPrivate } }
    val privateCount = remember(repos) { repos.count { it.isPrivate } }
    val filteredRepos = remember(repos, repoSearchQuery, repoPrivacyFilter) {
        val q = repoSearchQuery.trim()
        repos.filter { repo ->
            val matchesPrivacy = when (repoPrivacyFilter) {
                "PUBLIC" -> !repo.isPrivate
                "PRIVATE" -> repo.isPrivate
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                repo.name.contains(q, ignoreCase = true) ||
                repo.fullName.contains(q, ignoreCase = true) ||
                (repo.description?.contains(q, ignoreCase = true) == true)
            matchesPrivacy && matchesQuery
        }
    }

    val dashControlsBlock: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Workspace greeting with Manual Refresh Control
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ALISAGIT WORKSPACE ⚡",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.rose,
                        letterSpacing = 1.6.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Welcome back, ${currentUser?.name ?: currentUser?.login ?: "Developer"}.",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        color = palette.dark
                    )
                }
                RefreshIconButton(
                    isRefreshing = isLoadingRepos,
                    contentDescription = "Refresh Dashboard",
                    onClick = { manualRefreshRepos() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("refresh_dashboard_header_btn")
                )
            }
            ThinHighlightText("BY KRUZENLAB - GANDZAR DEVELOPER · Cloud Git Engine siap digunakan.")
            if (!dashState.syncStatusNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                ThinHighlightBadge(
                    text = dashState.syncStatusNote!!,
                    badgeColor = palette.rose
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            // Repositories header + quick sync + search/filter controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Repositori Anda (${repos.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = palette.dark,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            duplicateInitialSource = activeGlobalRepo ?: repos.firstOrNull()
                            showDuplicateDialog = true
                        },
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        border = palette.outlinedActionBorder(palette.border),
                        colors = palette.outlinedActionColors(desiredContentColor = palette.dark),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("dashboard_duplicate_repo_btn")
                    ) {
                        Icon(Icons.Default.FileCopy, contentDescription = null, tint = palette.readableInk(palette.rose), modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Gandakan Repo", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }

                    IconButton(
                        onClick = {
                            toastController.showProgress("Memindai ulang seluruh repositori...", 15)
                            appViewModel.rescanAllRepositoriesWithSummary(
                                forceFull = true,
                                onProgress = { s, p -> toastController.showProgress(s, p) }
                            ) { summary, err ->
                                if (err == null) {
                                    toastController.showSuccess(
                                        summary?.buildToastMessage("Scan ulang semua tab selesai")
                                            ?: "Scan ulang semua tab selesai!"
                                    )
                                } else {
                                    toastController.showError(err)
                                }
                            }
                        },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("dashboard_rescan_all_btn")
                    ) {
                        Icon(Icons.Default.ManageSearch, contentDescription = "Scan Ulang Repo", tint = palette.rose, modifier = Modifier.size(19.dp))
                    }

                    RefreshIconButton(
                        isRefreshing = isLoadingRepos,
                        iconSize = 18.dp,
                        contentDescription = "Refresh Daftar Repositori",
                        onClick = { manualRefreshRepos() },
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Global Sync & Auto-Refresh Customization Bar
            Surface(
                onClick = { showRepoSyncCustomize = !showRepoSyncCustomize },
                shape = RoundedCornerShape(tokens.smallCornerRadius),
                color = if (configState.enableGlobalRepoSync) palette.palePink else palette.cardBg,
                border = BorderStroke(1.dp, if (showRepoSyncCustomize || configState.enableGlobalRepoSync) palette.rose.copy(alpha = 0.55f) else palette.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_repo_sync_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        tint = if (configState.enableGlobalRepoSync) palette.rose else palette.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeGlobalRepo != null) {
                                "Aktif Global: ${activeGlobalRepo?.name}"
                            } else {
                                "Ketuk repo di bawah untuk pilih & samakan semua tab"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.dark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Sync Tab: ${if (configState.enableGlobalRepoSync) "ON" else "OFF"} · Auto-Refresh: ${if (configState.enableAutoRefreshOnRepoSelect) "ON" else "OFF"}",
                            fontSize = 10.sp,
                            color = palette.textMuted,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = if (showRepoSyncCustomize) "Tutup ▲" else "Opsi ▼",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.rose
                    )
                }
            }

            if (showRepoSyncCustomize) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    color = palette.cardBg,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        RepoSyncQuickPanel(
                            configState = configState,
                            onUpdateConfig = appViewModel::updateRepoSyncPreferences,
                            compact = true
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            ListSearchAndFilterBar(
                searchQuery = repoSearchQuery,
                onSearchQueryChange = { repoSearchQuery = it },
                searchPlaceholder = "🔍 Cari nama atau deskripsi repositori...",
                filterOptions = listOf(
                    "ALL" to "Semua (${repos.size})",
                    "PUBLIC" to "Publik ($publicCount)",
                    "PRIVATE" to "Privat ($privateCount)"
                ),
                selectedFilterKey = repoPrivacyFilter,
                onSelectFilterKey = { repoPrivacyFilter = it },
                searchTestTag = "dashboard_repo_search_input"
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    AdaptiveControlPanelHost(
        tabKey = AdaptiveTabKeys.DASHBOARD,
        tabTitle = "Dashboard & Repositori",
        configState = configState,
        onPersistPillPosition = { x, y ->
            coroutineScope.launch {
                val latest = repository.dbHelper.configState.value
                repository.dbHelper.saveConfig(
                    latest.copy(floatingPillXFraction = x, floatingPillYFraction = y)
                )
            }
        },
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .testTag("dashboard_screen"),
        controlContent = dashControlsBlock
    ) { isOverlayMode ->
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(
            start = if (tokens.isCompact) 14.dp else 20.dp,
            end = if (tokens.isCompact) 14.dp else 20.dp,
            top = if (isOverlayMode) 8.dp else if (tokens.isCompact) 12.dp else 16.dp,
            bottom = 96.dp
        )
    ) {
        if (!isOverlayMode) {
            item(key = "dash_inline_controls") {
                dashControlsBlock()
            }
        }

        item(key = "dash_progress_card") {
            OperationProgressCard(
                progress = dashState.operationProgress,
                modifier = Modifier.padding(bottom = 10.dp),
                testTagName = "dashboard_operation_progress_card"
            )
        }

        // Quick Upload Queue Card when staged files exist (from Share/Open With or manual staging)
        if (stagedFiles.isNotEmpty()) {
            item(key = "dash_quick_upload") {
            val totalStagedBytes = remember(stagedFiles) { stagedFiles.sumOf { it.size } }
            val previewNames = remember(stagedFiles) {
                stagedFiles.take(3).joinToString(", ") { it.path.substringAfterLast('/') } +
                    if (stagedFiles.size > 3) " +${stagedFiles.size - 3} lainnya" else ""
            }
            Surface(
                shape = RoundedCornerShape(tokens.cardCornerRadius),
                color = palette.softRose,
                border = BorderStroke(1.dp, palette.rose),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .testTag("dashboard_quick_upload_queue_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.rose),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudUpload,
                                    contentDescription = null,
                                    tint = palette.cream,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Quick Upload Queue (${stagedFiles.size} berkas)",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.dark
                                )
                                Text(
                                    text = "${ZipExtractor.formatSize(totalStagedBytes)} · $previewNames",
                                    fontSize = 11.sp,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onNavigate(Screen.Upload) },
                        colors = palette.roseButtonColors(),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_quick_upload_cta")
                    ) {
                        Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Buka Uploader (${stagedFiles.size} berkas)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            }
        }

        // Account status card with live rate limit
        item(key = "dash_account_and_metrics") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, palette.border),
            color = palette.cardBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!currentUser?.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = currentUser?.avatarUrl,
                        contentDescription = "Avatar",
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(palette.dark),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⚡",
                            fontSize = 20.sp,
                            color = palette.cream
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "@${currentUser?.login ?: "guest"}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = palette.dark
                    )
                    ThinHighlightText(
                        text = if (rateLimit != null) "Quota: ${rateLimit?.remaining}/${rateLimit?.limit} reqs"
                        else "Connected via GitHub API"
                    )
                }
                OutlinedButton(
                    onClick = { onNavigate(Screen.Login) },
                    shape = RoundedCornerShape(16.dp),
                    border = palette.outlinedActionBorder(palette.border),
                    colors = palette.outlinedActionColors(desiredContentColor = palette.rose),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_switch_account_btn")
                ) {
                    Text(
                        text = "Switch",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 3 Metric Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricCard(
                icon = Icons.Default.Folder,
                label = "Repositories",
                value = "${repos.size}",
                sub = "Siap dikelola",
                palette = palette,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.CloudUpload,
                label = "Batch Uploader",
                value = if (stagedFiles.isNotEmpty()) "${stagedFiles.size} file" else "Ready",
                sub = "ZIP · Atomic Tree",
                palette = palette,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.Bolt,
                label = "Rate Limit",
                value = "${rateLimit?.remaining ?: 5000}",
                sub = "Permintaan tersisa",
                palette = palette,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Quick Hub Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = { onNavigate(Screen.RepoExplorer) },
                shape = RoundedCornerShape(18.dp),
                color = palette.cardBg,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .weight(1f)
                    .testTag("dashboard_quick_files_btn")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = palette.rose, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("File Manager", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.dark)
                    ThinHighlightText("CRUD file & folder cloud")
                }
            }

            Surface(
                onClick = { onNavigate(Screen.WorkflowRelease) },
                shape = RoundedCornerShape(18.dp),
                color = palette.cardBg,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .weight(1f)
                    .testTag("dashboard_quick_workflows_btn")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Icon(Icons.Default.PlayCircle, contentDescription = null, tint = palette.dark, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Workflows & CI", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.dark)
                    ThinHighlightText("Actions run & Releases")
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Main CTA Card: Start Atomic Upload
        Surface(
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, palette.border),
            color = palette.cardBg,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ATOMIC BATCH UPLOADER",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.rose,
                            letterSpacing = 1.6.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Unggah Proyek ke GitHub.",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = palette.dark
                        )
                    }
                    Text(
                        text = "⚡",
                        fontSize = 26.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Ekstrak file .zip otomatis, terima kiriman file via Quick Upload AlisaGit, periksa struktur direktori, dan commit sekaligus dalam satu transaksi atomic tree Git v3.",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = palette.textMuted
                )

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = { onNavigate(Screen.Upload) },
                    colors = palette.primaryButtonColors(),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_uploader_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Buka Batch Uploader",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

                Spacer(modifier = Modifier.height(18.dp))
            }
        }

        // Repository controls moved into dashControlsBlock above for adaptive Edge Notch / Floating Pill support

        if (isLoadingRepos && filteredRepos.isNotEmpty()) {
            item(key = "dash_stale_refresh_bar") {
                Box(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    InlineLinearProgressBar(
                        stageLabel = dashState.operationProgress.stageLabel.ifBlank { "Menyinkronkan delta terbaru..." },
                        percent = dashState.operationProgress.percent.takeIf { it > 0 } ?: 35,
                        detailText = dashState.operationProgress.detailText
                    )
                }
            }
        }

        if (isLoadingRepos && filteredRepos.isEmpty()) {
            item(key = "dash_loading") {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    InlineLinearProgressBar(
                        stageLabel = dashState.operationProgress.stageLabel.ifBlank { "Memuat daftar repositori GitHub..." },
                        percent = dashState.operationProgress.percent.takeIf { it > 0 } ?: 35,
                        detailText = dashState.operationProgress.detailText
                    )
                }
            }
        } else if (filteredRepos.isEmpty()) {
            item(key = "dash_empty") {
                Surface(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    border = BorderStroke(1.dp, palette.border),
                    color = palette.cardBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (repos.isEmpty()) "Belum ada repositori." else "Tidak ada repositori yang cocok.",
                            fontWeight = FontWeight.SemiBold,
                            color = palette.dark,
                            fontSize = 13.sp
                        )
                        ThinHighlightText(
                            text = if (repos.isEmpty()) "Buat atau unggah proyek pertama Anda melalui Batch Uploader." else "Ubah kata kunci pencarian atau chip filter di atas.",
                            color = palette.textMuted
                        )
                    }
                }
            }
        } else {
            items(filteredRepos, key = { "repo_${it.id}_${it.fullName}" }) { repo ->
                val upstreamInfo = repoUpstreams.firstOrNull { it.repoFullName.equals(repo.fullName, ignoreCase = true) }
                val isGlobalActive = activeGlobalRepo?.fullName == repo.fullName
                Surface(
                    onClick = {
                        appViewModel.selectRepositoryGlobally(repo, source = "dashboard")
                        val msg = if (configState.enableGlobalRepoSync) {
                            "Repo aktif disamakan ke semua tab: ${repo.fullName}"
                        } else {
                            "Repo dipilih: ${repo.fullName}"
                        }
                        toastController.showSuccess(msg)
                    },
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    border = BorderStroke(
                        width = if (isGlobalActive) 1.5.dp else 1.dp,
                        color = if (isGlobalActive) palette.rose else palette.border
                    ),
                    color = if (isGlobalActive) palette.palePink.copy(alpha = 0.65f) else palette.cardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = tokens.itemSpacing)
                        .testTag("dashboard_repo_card_${repo.id}")
                ) {
                    Column(modifier = Modifier.padding(tokens.cardPadding)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = palette.rose,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = repo.name,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = palette.dark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    ThinHighlightBadge(if (repo.isPrivate) "Private" else "Public")
                                    if (isGlobalActive) {
                                        ThinHighlightBadge("Aktif", badgeColor = palette.rose)
                                    }
                                }
                                ThinHighlightText(
                                    text = repo.description ?: "Default branch: ${repo.defaultBranch}",
                                    maxLines = 1
                                )
                                if (upstreamInfo != null) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    ThinHighlightText(
                                        text = "Upstream: ${upstreamInfo.upstreamFullName}",
                                        color = palette.rose
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    duplicateInitialSource = repo
                                    showDuplicateDialog = true
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FileCopy,
                                    contentDescription = "Gandakan ${repo.name}",
                                    tint = palette.dark,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            IconButton(
                                onClick = { upstreamSyncTarget = repo },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Upstream Sync ${repo.name}",
                                    tint = palette.rose,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = { repoToDelete = repo },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete Repo",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        val repoHtml = GitHubLinkBuilder.repoUrl(repo.fullName, repo.htmlUrl)
                        val cloneHttps = GitHubLinkBuilder.cloneHttpsUrl(repo.fullName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CopyAndOpenUrlButtons(
                                url = repoHtml,
                                label = "URL Repo ${repo.name}",
                                copyText = "Salin Link Repo",
                                openText = "Buka Browser",
                                copyTestTag = "dashboard_copy_repo_url_${repo.id}",
                                openTestTag = "dashboard_open_repo_url_${repo.id}"
                            )
                            OutlinedButton(
                                onClick = { copyUrlToClipboard(context, "URL Clone HTTPS", cloneHttps, toastController) },
                                shape = RoundedCornerShape(tokens.smallCornerRadius),
                                border = palette.outlinedActionBorder(palette.border),
                                colors = palette.outlinedActionColors(desiredContentColor = palette.dark),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(30.dp)
                                    .testTag("dashboard_copy_clone_url_${repo.id}")
                            ) {
                                Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Salin Clone .git", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        item(key = "dash_footer") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(16.dp))
                AttributionFooter()
            }
        }
    }
    }

    if (repoToDelete != null) {
        val target = repoToDelete!!
        DeleteRepoConfirmDialog(
            repoName = target.name,
            onConfirmDelete = {
                val owner = target.fullName.substringBefore('/')
                coroutineScope.launch {
                    toastController.showProgress("Menghapus repositori ${target.name}...", 40)
                    repository.deleteRepository(owner, target.name).fold(
                        onSuccess = {
                            toastController.showProgress("Menyegarkan daftar repositori...", 85)
                            appViewModel.rescanAllRepositories()
                            toastController.showSuccess("Repositori ${target.name} berhasil dihapus!")
                        },
                        onFailure = { err ->
                            toastController.showError("Gagal menghapus repositori: ${err.localizedMessage}")
                        }
                    )
                }
            },
            onDismiss = { repoToDelete = null }
        )
    }

    if (showDuplicateDialog) {
        DuplicateRepoDialog(
            appViewModel = appViewModel,
            ownRepos = repos,
            initialSourceRepo = duplicateInitialSource,
            ownerLogin = currentUser?.login ?: "user",
            onDismiss = { showDuplicateDialog = false },
            onDuplicated = { created ->
                showDuplicateDialog = false
                toastController.showSuccess("Repo ${created.fullName} berhasil digandakan!")
                appViewModel.rescanAllRepositories()
            }
        )
    }

    if (upstreamSyncTarget != null) {
        val target = upstreamSyncTarget!!
        val saved = repoUpstreams.firstOrNull { it.repoFullName.equals(target.fullName, ignoreCase = true) }
        UpstreamSyncDialog(
            appViewModel = appViewModel,
            targetRepo = target,
            savedUpstream = saved,
            onDismiss = { upstreamSyncTarget = null },
            onSynced = { msg ->
                upstreamSyncTarget = null
                toastController.showSuccess(msg)
                appViewModel.rescanAllRepositories()
            }
        )
    }
}

@Composable
private fun MetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
    palette: KruzenPalette = LocalKruzenPalette.current
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.border),
        color = palette.cardBg,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.rose,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                color = palette.textMuted
            )
            Text(
                text = value,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = palette.dark,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            ThinHighlightText(
                text = sub,
                fontSize = 10.sp
            )
        }
    }
}
