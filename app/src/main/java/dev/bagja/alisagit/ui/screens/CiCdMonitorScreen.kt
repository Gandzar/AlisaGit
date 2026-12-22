package dev.bagja.alisagit.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.model.*
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.AdaptiveTabKeys
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.launch

@Composable
fun CiCdMonitorScreen(
    appViewModel: AppStateViewModel,
    onNavigateToSecrets: (GitHubRepo) -> Unit = {},
    onNavigate: (Screen) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigate(Screen.Dashboard) }

    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val toastController = LocalToastController.current
    val scopePersist = rememberCoroutineScope()
    val state by appViewModel.cicdState.collectAsState()
    val configState by appViewModel.repository.dbHelper.configState.collectAsState()
    val isRefreshingRepos by appViewModel.isRefreshingRepos.collectAsState()

    var selectedWorkflowFilter by remember { mutableStateOf("ALL") }
    var runSearchQuery by remember { mutableStateOf("") }
    var runStatusFilter by remember { mutableStateOf("ALL") }

    var showGenerateWorkflowDialog by remember { mutableStateOf(false) }
    var showRunWorkflowDialog by remember { mutableStateOf(false) }
    var releaseSourceRun by remember { mutableStateOf<WorkflowRun?>(null) }
    var isScanningRepos by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        appViewModel.ensureCiCdInitialized()
    }

    // Automatic cacheDir cleanup whenever user exits CI/CD Monitor
    DisposableEffect(Unit) {
        onDispose {
            appViewModel.clearCiCdCache()
        }
    }

    val selectedRepo = state.selectedRepo
    val workflowNames = remember(state.runs) {
        listOf("ALL") + state.runs.mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } }.distinct().sorted()
    }
    val successCount = state.runs.count { it.conclusion == "success" }
    val failCount = state.runs.count { it.conclusion == "failure" }
    val activeCount = state.runs.count {
        it.status == "queued" || it.status == "in_progress" || it.status == "waiting" || it.status == "pending"
    }

    val filteredRuns = remember(state.runs, selectedWorkflowFilter, runSearchQuery, runStatusFilter) {
        val q = runSearchQuery.trim()
        state.runs.filter { run ->
            val matchesWorkflow = selectedWorkflowFilter == "ALL" || run.name == selectedWorkflowFilter
            val isSuccess = run.conclusion == "success"
            val isFailure = run.conclusion == "failure"
            val isActive = run.status == "queued" || run.status == "in_progress" || run.status == "waiting" || run.status == "pending"
            val matchesStatus = when (runStatusFilter) {
                "SUCCESS" -> isSuccess
                "FAILURE" -> isFailure
                "ACTIVE" -> isActive
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                (run.name?.contains(q, ignoreCase = true) == true) ||
                (run.headBranch?.contains(q, ignoreCase = true) == true) ||
                run.id.toString().contains(q)
            matchesWorkflow && matchesStatus && matchesQuery
        }
    }

    val cicdControlBlock: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ALISAGIT CI/CD MONITOR ⚡",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.rose,
                        letterSpacing = 1.4.sp
                    )
                    Text(
                        text = "Actions & Artifact Monitor",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = palette.dark
                    )
                    ThinHighlightText("Error highlight Gradle · Ekstrak APK & Release")
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            isScanningRepos = true
                            toastController.showProgress("Memindai ulang repositori...", 15)
                            appViewModel.rescanAllRepositoriesWithSummary(
                                onProgress = { s, p -> toastController.showProgress(s, p) }
                            ) { summary, err ->
                                isScanningRepos = false
                                if (err == null) {
                                    toastController.showSuccess(
                                        summary?.buildToastMessage("Daftar repositori dipindai ulang")
                                            ?: "Daftar repositori dipindai ulang!"
                                    )
                                } else {
                                    toastController.showError(err)
                                }
                            }
                        },
                        enabled = !isScanningRepos && !isRefreshingRepos,
                        modifier = Modifier.testTag("cicd_rescan_repos_btn")
                    ) {
                        Icon(
                            imageVector = if (isScanningRepos || isRefreshingRepos) Icons.Default.HourglassBottom else Icons.Default.ManageSearch,
                            contentDescription = "Scan Ulang Repo",
                            tint = palette.rose
                        )
                    }

                    RefreshIconButton(
                        isRefreshing = state.isLoadingRuns || isRefreshingRepos,
                        contentDescription = "Refresh Repo & Runs CI/CD",
                        onClick = {
                            toastController.showProgress("Menyegarkan repositori & runs CI/CD...", 15)
                            appViewModel.refreshCiCdAll(
                                onProgress = { s, p -> toastController.showProgress(s, p) }
                            ) { summary, err ->
                                if (err == null) {
                                    val msg = if (summary != null && summary.newRepoNames.isNotEmpty()) {
                                        "${summary.buildToastMessage()} · Riwayat CI/CD diperbarui"
                                    } else {
                                        "Daftar repo (${summary?.totalCount ?: state.repos.size}) & riwayat CI/CD diperbarui"
                                    }
                                    toastController.showSuccess(msg)
                                } else {
                                    toastController.showError(err)
                                }
                            }
                        },
                        modifier = Modifier.testTag("refresh_cicd_runs_btn")
                    )
                }
            }

            // Repo Selector + Actions
            SearchableDropdownField(
                title = "Pilih Repositori CI/CD",
                items = state.repos,
                selectedItem = selectedRepo,
                selectedDisplayText = selectedRepo?.fullName ?: "Pilih Repositori...",
                itemLabel = { it.fullName },
                itemSubtitle = { it.description ?: "Branch: ${it.defaultBranch}" },
                itemBadge = { if (it.isPrivate) "Private" else "Public" },
                leadingIcon = Icons.Default.Folder,
                searchPlaceholder = "🔍 Cari repositori CI/CD...",
                onSelect = { repo ->
                    selectedWorkflowFilter = "ALL"
                    runSearchQuery = ""
                    appViewModel.selectCiCdRepo(repo)
                },
                onRefresh = {
                    appViewModel.refreshCiCdAll { summary, err ->
                        if (err == null) {
                            toastController.showSuccess(
                                summary?.buildToastMessage("Daftar repositori CI/CD diperbarui")
                                    ?: "Daftar repositori diperbarui"
                            )
                        } else {
                            toastController.showError(err)
                        }
                    }
                },
                isRefreshing = isRefreshingRepos,
                enableRepoSyncQuickCustomize = true,
                configState = configState,
                onUpdateConfig = appViewModel::updateRepoSyncPreferences,
                onOpenAutoRefresh = { appViewModel.refreshRepoPickerIfAllowed(force = false) },
                modifier = Modifier.fillMaxWidth(),
                testTagName = "cicd_repo_searchable_dropdown"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { showRunWorkflowDialog = true },
                    enabled = selectedRepo != null,
                    colors = palette.primaryButtonColors(),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("cicd_run_workflow_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Run Workflow", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                if (state.isAutoPolling) {
                    ThinHighlightBadge(
                        text = "Polling 5s",
                        badgeColor = Color(0xFFF59E0B),
                        modifier = Modifier.testTag("cicd_polling_badge")
                    )
                }

                OutlinedButton(
                    onClick = { showGenerateWorkflowDialog = true },
                    enabled = selectedRepo != null,
                    border = palette.outlinedActionBorder(palette.border, enabled = selectedRepo != null),
                    colors = palette.outlinedActionColors(desiredContentColor = palette.dark),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("generate_workflow_btn")
                ) {
                    Icon(
                        Icons.Default.AutoFixHigh,
                        contentDescription = null,
                        tint = if (selectedRepo != null) palette.readableInk(palette.rose) else LocalContentColor.current,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Gen YAML", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }

                OutlinedButton(
                    onClick = {
                        if (selectedRepo != null) {
                            onNavigateToSecrets(selectedRepo)
                        }
                    },
                    enabled = selectedRepo != null,
                    border = palette.outlinedActionBorder(palette.border, enabled = selectedRepo != null),
                    colors = palette.outlinedActionColors(desiredContentColor = palette.dark),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("cicd_secrets_shortcut_btn")
                ) {
                    Icon(
                        Icons.Default.Key,
                        contentDescription = null,
                        tint = if (selectedRepo != null) palette.readableInk(palette.rose) else LocalContentColor.current,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Secrets", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }

            if (selectedRepo != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CopyAndOpenUrlButtons(
                        url = GitHubLinkBuilder.actionsHubUrl(selectedRepo.fullName),
                        label = "URL GitHub Actions",
                        copyText = "Salin Link Actions",
                        openText = "Buka Actions",
                        copyTestTag = "cicd_copy_actions_url_btn",
                        openTestTag = "cicd_open_actions_url_btn"
                    )
                    CopyAndOpenUrlButtons(
                        url = GitHubLinkBuilder.repoUrl(selectedRepo.fullName, selectedRepo.htmlUrl),
                        label = "URL Repo",
                        copyText = "Salin Link Repo",
                        openText = "Buka Repo",
                        copyTestTag = "cicd_copy_repo_url_btn",
                        openTestTag = "cicd_open_repo_url_btn"
                    )
                }
            }

            // Workflow Filter & Search Bar
            SearchableDropdownField(
                title = "Filter Workflow",
                items = workflowNames,
                selectedItem = selectedWorkflowFilter,
                selectedDisplayText = if (selectedWorkflowFilter == "ALL") "Semua Workflow (${state.runs.size} runs)" else "Workflow: $selectedWorkflowFilter",
                itemLabel = { wf -> if (wf == "ALL") "Semua Workflow (${state.runs.size})" else wf },
                leadingIcon = Icons.Default.AccountTree,
                searchPlaceholder = "🔍 Cari nama workflow...",
                onSelect = { selectedWorkflowFilter = it },
                modifier = Modifier.fillMaxWidth(),
                testTagName = "cicd_workflow_searchable_dropdown"
            )

            ListSearchAndFilterBar(
                searchQuery = runSearchQuery,
                onSearchQueryChange = { runSearchQuery = it },
                searchPlaceholder = "🔍 Cari workflow, branch, atau #run ID...",
                filterOptions = listOf(
                    "ALL" to "Semua (${state.runs.size})",
                    "SUCCESS" to "Sukses ($successCount)",
                    "FAILURE" to "Gagal ($failCount)",
                    "ACTIVE" to "Berjalan ($activeCount)"
                ),
                selectedFilterKey = runStatusFilter,
                onSelectFilterKey = { runStatusFilter = it },
                searchTestTag = "cicd_runs_search_input"
            )
        }
    }

    AdaptiveControlPanelHost(
        tabKey = AdaptiveTabKeys.CICD_MONITOR,
        tabTitle = "Actions & Artifact Monitor",
        configState = configState,
        onPersistPillPosition = { x, y ->
            scopePersist.launch {
                val latest = appViewModel.repository.dbHelper.configState.value
                appViewModel.repository.dbHelper.saveConfig(
                    latest.copy(floatingPillXFraction = x, floatingPillYFraction = y)
                )
            }
        },
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .testTag("cicd_monitor_screen"),
        controlContent = cicdControlBlock
    ) { isOverlayMode ->
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(
            start = if (tokens.isCompact) 12.dp else 16.dp,
            end = if (tokens.isCompact) 12.dp else 16.dp,
            top = if (isOverlayMode) 8.dp else if (tokens.isCompact) 8.dp else 10.dp,
            bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(tokens.itemSpacing)
    ) {
        if (!isOverlayMode) {
            item(key = "cicd_inline_controls") {
                cicdControlBlock()
            }
        }

        if (state.operationProgress.isActive) {
            item(key = "cicd_operation_progress") {
                OperationProgressCard(
                    progress = state.operationProgress,
                    testTagName = "cicd_operation_progress_card"
                )
            }
        }

        // Repo actions and workflow filter controls moved into cicdControlBlock above

        if (state.isLoadingRuns && state.runs.isEmpty()) {
            item(key = "cicd_loading") {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    InlineLinearProgressBar(
                        stageLabel = state.operationProgress.stageLabel.ifBlank { "Memuat riwayat GitHub Actions..." },
                        percent = state.operationProgress.percent.takeIf { it > 0 } ?: 35,
                        detailText = state.operationProgress.detailText
                    )
                }
            }
        } else if (filteredRuns.isEmpty()) {
            item(key = "cicd_empty") {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.MonitorHeart, contentDescription = null, tint = palette.rose, modifier = Modifier.size(46.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (state.runs.isEmpty()) "Belum ada riwayat workflow run." else "Tidak ada workflow run yang cocok.",
                            fontWeight = FontWeight.SemiBold,
                            color = palette.dark
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ThinHighlightText(
                            text = if (state.runs.isEmpty()) "Gunakan tombol \"Gen Workflow\" di atas untuk membuat .github/workflows/build.yml otomatis."
                            else "Coba ubah filter workflow, status, atau kata kunci.",
                            color = palette.textMuted
                        )
                    }
                }
            }
        } else {
            items(filteredRuns, key = { it.id }) { run ->
                val isActiveRun = run.status == "queued" || run.status == "in_progress" || run.status == "waiting" || run.status == "pending"
                CiCdRunCard(
                    run = run,
                    repoFullName = selectedRepo?.fullName ?: "",
                    isCancelling = state.cancellingRunId == run.id,
                    isRerunning = state.rerunningRunId == run.id,
                    onClick = { appViewModel.openCiCdRunDetail(run) },
                    onCancel = if (isActiveRun) {
                        {
                            appViewModel.cancelCiCdRun(
                                runId = run.id,
                                onError = { toastController.showError(it) },
                                onSuccess = { toastController.showSuccess("Workflow run #${run.id} dibatalkan!") }
                            )
                        }
                    } else null,
                    onRerun = if (!isActiveRun) {
                        {
                            appViewModel.rerunCiCdRun(
                                runId = run.id,
                                onError = { toastController.showError(it) },
                                onSuccess = { toastController.showSuccess("Re-run workflow #${run.id} dimulai!") }
                            )
                        }
                    } else null,
                    onMakeRelease = if (run.conclusion == "success") {
                        { releaseSourceRun = run }
                    } else null
                )
            }
        }

        item(key = "cicd_footer") {
            AttributionFooter()
        }
    }
    }

    // Run Detail Modal (Jobs + Steps + Gradle Error Logs + Dual-Mode Artifacts)
    if (state.selectedRun != null && selectedRepo != null) {
        CiCdRunDetailDialog(
            appViewModel = appViewModel,
            owner = selectedRepo.fullName.substringBefore('/'),
            repoName = selectedRepo.name,
            run = state.selectedRun!!,
            onOpenRunLatest = {
                appViewModel.closeCiCdRunDetail()
                showRunWorkflowDialog = true
            },
            onDismiss = { appViewModel.closeCiCdRunDetail() }
        )
    }

    // Quick "Jadikan Release" Dialog from successful build run
    if (releaseSourceRun != null && selectedRepo != null) {
        QuickReleaseFromRunDialog(
            appViewModel = appViewModel,
            repo = selectedRepo,
            run = releaseSourceRun!!,
            onDismiss = { releaseSourceRun = null }
        )
    }

    // Interactive Editable Workflow Generator & Direct Dispatch Modal
    if (showGenerateWorkflowDialog && selectedRepo != null) {
        InteractiveWorkflowGeneratorDialog(
            appViewModel = appViewModel,
            repo = selectedRepo,
            onDismiss = { showGenerateWorkflowDialog = false }
        )
    }

    // Run Existing / Custom Workflow Dialog (workflow_dispatch on latest branch commit)
    if (showRunWorkflowDialog && selectedRepo != null) {
        RunWorkflowDialog(
            appViewModel = appViewModel,
            repo = selectedRepo,
            initialBranch = selectedRepo.defaultBranch.ifBlank { "main" },
            onDismiss = { showRunWorkflowDialog = false }
        )
    }
}
