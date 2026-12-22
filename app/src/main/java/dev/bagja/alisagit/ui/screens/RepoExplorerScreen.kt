package dev.bagja.alisagit.ui.screens

import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.model.BranchCompareResponse
import dev.bagja.alisagit.data.model.GitHubRepo
import dev.bagja.alisagit.data.model.GlobalCodeSearchResult
import dev.bagja.alisagit.data.model.RepoContentItem
import dev.bagja.alisagit.data.model.UserProfile
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.AdaptiveTabKeys
import dev.bagja.alisagit.util.ExplorerCategoryFilter
import dev.bagja.alisagit.util.ExplorerFileActionUtils
import dev.bagja.alisagit.util.ExplorerSortMode
import dev.bagja.alisagit.util.RepoTreeUtils
import dev.bagja.alisagit.util.SmartCacheManager
import dev.bagja.alisagit.util.UploadBatchItem
import dev.bagja.alisagit.util.UploadConflictDecision
import dev.bagja.alisagit.util.ZipExtractor
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoExplorerScreen(
    appViewModel: AppStateViewModel,
    currentUser: UserProfile?,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    isCompactLandscape: Boolean = false,
    alwaysShowItemCheckboxes: Boolean = false,
    onOpenFileInSplitEditor: ((String, String, String, RepoContentItem, ByteArray) -> Unit)? = null
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val toastController = LocalToastController.current
    val repository = appViewModel.repository

    val configState by repository.dbHelper.configState.collectAsState()
    val saveWithStorage = rememberUniversalStorageSaver(configState)
    val repoWebhooks by repository.dbHelper.repoWebhooks.collectAsState()
    val explorerState by appViewModel.explorerState.collectAsState()
    val uploaderState by appViewModel.uploaderState.collectAsState()
    val isRefreshingRepos by appViewModel.isRefreshingRepos.collectAsState()
    val repos = explorerState.repos
    val selectedRepo = explorerState.selectedRepo
    val selectedBranch = explorerState.selectedBranch
    val branches = explorerState.branches
    val currentPath = explorerState.currentPath
    val contents = explorerState.currentContents
    val isLoading = explorerState.isLoading

    // Search, fast filter & sort state
    var fileSearchQuery by remember { mutableStateOf("") }
    var fileTypeFilter by remember { mutableStateOf(ExplorerCategoryFilter.ALL.key) }
    var sortMode by remember { mutableStateOf(ExplorerSortMode.FOLDER_FIRST) }
    var recursiveSearchEnabled by remember { mutableStateOf(true) }

    BackHandler {
        if (currentPath.isNotBlank()) {
            fileSearchQuery = ""
            appViewModel.openExplorerPath(currentPath.substringBeforeLast('/', ""))
        } else {
            onNavigate(Screen.Dashboard)
        }
    }

    // Dialog States
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf<Pair<RepoContentItem, ByteArray>?>(null) }
    var editingQuickPreviewNotice by remember { mutableStateOf<String?>(null) }
    var editingLocalPreviewFile by remember { mutableStateOf<File?>(null) }
    var largeFileCandidate by remember { mutableStateOf<Pair<GitHubRepo, RepoContentItem>?>(null) }
    var isDownloadingLargeRaw by remember { mutableStateOf(false) }
    var largeRawPercent by remember { mutableStateOf(0) }
    var largeRawDownloadedBytes by remember { mutableStateOf(0L) }
    var isSavingEditor by remember { mutableStateOf(false) }

    var itemToDelete by remember { mutableStateOf<RepoContentItem?>(null) }
    var dirToDelete by remember { mutableStateOf<RepoContentItem?>(null) }
    var itemToRename by remember { mutableStateOf<RepoContentItem?>(null) }
    var renameNewName by remember { mutableStateOf("") }
    var itemToDuplicate by remember { mutableStateOf<RepoContentItem?>(null) }
    var itemToOverwrite by remember { mutableStateOf<RepoContentItem?>(null) }

    // Multi-file upload confirmation & conflict decision state
    var pendingUploadConfirmFiles by remember { mutableStateOf<List<PickedUploadFile>?>(null) }
    var pendingUploadCommitMsg by remember { mutableStateOf("") }
    var pendingUploadConflicts by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingConflictFiles by remember { mutableStateOf<List<PickedUploadFile>?>(null) }
    var pendingConflictCommitMsg by remember { mutableStateOf("") }

    // New feature dialogs & ZIP download state
    var isDownloadingZip by remember { mutableStateOf(false) }
    var pendingSafZipFile by remember { mutableStateOf<File?>(null) }
    var showBranchCompareDialog by remember { mutableStateOf(false) }
    var showGlobalSearchDialog by remember { mutableStateOf(false) }
    var showVercelDeployDialog by remember { mutableStateOf(false) }
    var showRunWorkflowDialog by remember { mutableStateOf(false) }
    var runWorkflowTargetPath by remember { mutableStateOf<String?>(null) }

    // Multi-select for batch delete
    var isMultiSelectMode by remember { mutableStateOf(false) }
    val selectedItemPaths = remember { mutableStateListOf<String>() }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var isScanningRepos by remember { mutableStateOf(false) }

    val safExportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val src = pendingSafZipFile
        pendingSafZipFile = null
        if (uri != null && src != null && src.exists()) {
            coroutineScope.launch {
                toastController.showProgress("Menyalin ZIP ke penyimpanan...", 20, src.name)
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            src.inputStream().use { inp -> inp.copyTo(out) }
                        }
                        true
                    }.getOrDefault(false)
                }
                if (ok) toastController.showSuccess("ZIP berhasil diekspor ke folder pilihan!")
                else toastController.showError("Gagal mengekspor ZIP ke folder pilihan.")
            }
        }
    }

    LaunchedEffect(Unit) {
        appViewModel.ensureExplorerInitialized()
    }

    fun triggerFolderZipDownload(folderPath: String) {
        if (isDownloadingZip || selectedRepo == null) return
        isDownloadingZip = true
        toastController.showProgress("Mengemas folder $folderPath...", 4)
        appViewModel.downloadExplorerFolderAsZip(
            folderPath = folderPath,
            onProgress = { stage, pct, detail ->
                toastController.showProgress(stage, pct, detail)
            },
            onError = { msg ->
                isDownloadingZip = false
                toastController.showError(msg)
            },
            onSuccess = { rec, savedPublic ->
                isDownloadingZip = false
                if (savedPublic) {
                    toastController.showSuccess("Folder ZIP tersimpan di Download & Downloads: ${rec.fileName}")
                } else {
                    toastController.showSuccess("Folder ZIP siap (${rec.fileName}) — pilih lokasi simpan")
                    pendingSafZipFile = File(rec.localPath)
                    safExportZipLauncher.launch(rec.fileName)
                }
            }
        )
    }

    fun openItemInUniversalEditor(repo: GitHubRepo, item: RepoContentItem) {
        if (item.size > SmartCacheManager.LARGE_FILE_THRESHOLD_BYTES) {
            largeFileCandidate = repo to item
            return
        }
        editingQuickPreviewNotice = null
        editingLocalPreviewFile = null
        coroutineScope.launch {
            toastController.showProgress("Mengunduh ${item.name}...", 25, ZipExtractor.formatSize(item.size))
            appViewModel.updateExplorerOperationProgress(
                OperationProgressState(true, "Mengunduh ${item.name}...", 35, item.path)
            )
            repository.getSingleFileContent(
                owner = repo.fullName.substringBefore('/'),
                repo = repo.name,
                path = item.path,
                branch = selectedBranch
            ).fold(
                onSuccess = { fullItem ->
                    toastController.showProgress("Mendekode ${item.name}...", 85)
                    val rawBytes = if (!fullItem.content.isNullOrBlank()) {
                        try {
                            Base64.decode(fullItem.content.replace("\n", ""), Base64.DEFAULT)
                        } catch (_: Exception) {
                            fullItem.content.toByteArray(Charsets.UTF_8)
                        }
                    } else ByteArray(0)
                    appViewModel.updateExplorerOperationProgress(OperationProgressState())
                    if (onOpenFileInSplitEditor != null) {
                        val owner = repo.fullName.substringBefore('/')
                        onOpenFileInSplitEditor(owner, repo.name, selectedBranch, fullItem, rawBytes)
                        toastController.showSuccess("${item.name} dibuka di panel Editor")
                    } else {
                        editingTarget = fullItem to rawBytes
                        toastController.showSuccess("${item.name} siap diinspeksi")
                    }
                },
                onFailure = { err ->
                    appViewModel.updateExplorerOperationProgress(OperationProgressState())
                    toastController.showError("Gagal mengambil isi file: ${err.localizedMessage}")
                }
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = if (tokens.isGlass) Color.Transparent else palette.cream,
        floatingActionButton = {
            if (selectedRepo != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FloatingActionButton(
                        onClick = { showCreateFolderDialog = true },
                        containerColor = palette.dark,
                        contentColor = palette.contrastOn(palette.dark),
                        modifier = Modifier.testTag("fab_create_folder")
                    ) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = "New Folder")
                    }
                    ExtendedFloatingActionButton(
                        onClick = { showCreateFileDialog = true },
                        icon = { Icon(Icons.Default.NoteAdd, contentDescription = null) },
                        text = { Text("New File", maxLines = 1, softWrap = false) },
                        containerColor = palette.dark,
                        contentColor = palette.contrastOn(palette.dark),
                        modifier = Modifier.testTag("fab_create_file")
                    )
                }
            }
        }
    ) { innerPadding ->
        val folderSizes = explorerState.currentFolderSizes
        val treeNodes = explorerState.currentTreeNodes
        val useRecursiveTree = recursiveSearchEnabled &&
            treeNodes.isNotEmpty() &&
            (fileSearchQuery.isNotBlank() ||
                fileTypeFilter != ExplorerCategoryFilter.ALL.key ||
                sortMode != ExplorerSortMode.FOLDER_FIRST)

        val filteredContents = remember(
            contents,
            treeNodes,
            currentPath,
            fileSearchQuery,
            fileTypeFilter,
            sortMode,
            folderSizes,
            useRecursiveTree
        ) {
            val baseItems = if (useRecursiveTree) {
                RepoTreeUtils.collectRecursiveItemsUnderPrefix(treeNodes, currentPath)
            } else {
                contents
            }
            RepoTreeUtils.filterAndSortItems(
                items = baseItems,
                query = fileSearchQuery,
                categoryKey = fileTypeFilter,
                sortMode = sortMode,
                folderSizes = folderSizes
            )
        }

        val explorerControlBlock: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(tokens.itemSpacing)
            ) {
                // Header with Download ZIP, Refresh, Mulai Ulang Files, Global Search & Multi-Select
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cloud File Manager",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.dark
                        )
                        ThinHighlightText("100% tanpa filter · Ukuran Asli & Folder ZIP", color = palette.textMuted)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Download Source ZIP left of Refresh
                        if (selectedRepo != null) {
                            IconButton(
                                onClick = {
                                    if (!isDownloadingZip) {
                                        isDownloadingZip = true
                                        toastController.showProgress("Menyiapkan Source ZIP ($selectedBranch)...", 5)
                                        appViewModel.downloadExplorerSourceZip(
                                            onProgress = { stage, pct, detail ->
                                                toastController.showProgress(stage, pct, detail)
                                            },
                                            onError = { msg ->
                                                isDownloadingZip = false
                                                toastController.showError(msg)
                                            },
                                            onSuccess = { rec, savedPublic ->
                                                isDownloadingZip = false
                                                if (savedPublic) {
                                                    toastController.showSuccess("Source ZIP tersimpan: ${rec.fileName}")
                                                } else {
                                                    toastController.showSuccess("Source ZIP siap — pilih lokasi simpan")
                                                    pendingSafZipFile = File(rec.localPath)
                                                    safExportZipLauncher.launch(rec.fileName)
                                                }
                                            }
                                        )
                                    }
                                },
                                enabled = !isDownloadingZip,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("download_source_zip_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DownloadForOffline,
                                    contentDescription = "Unduh Source ZIP",
                                    tint = if (isDownloadingZip) palette.textMuted else palette.rose,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        RefreshIconButton(
                            isRefreshing = isLoading,
                            contentDescription = "Refresh Repositori & Folder",
                            onClick = {
                                toastController.showProgress("Memperbarui daftar repositori...", 30)
                                appViewModel.refreshExplorerRepos(resetPath = false) { err ->
                                    if (err != null) toastController.showError(err)
                                    else toastController.showSuccess("Daftar repositori & folder diperbarui")
                                }
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("refresh_explorer_header_btn")
                        )

                        // Mulai Ulang Files (reset cache & reload active user workspace)
                        IconButton(
                            onClick = {
                                toastController.showProgress("Memuat ulang workspace Files...", 20)
                                appViewModel.resetExplorerWorkspace { err ->
                                    if (err != null) toastController.showError(err)
                                    else toastController.showSuccess("Files di-reset ke akun aktif!")
                                }
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("reset_explorer_workspace_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = "Mulai Ulang Files",
                                tint = palette.dark,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Global Repo Code Search
                        if (configState.enableGlobalRepoSearch && selectedRepo != null) {
                            IconButton(
                                onClick = { showGlobalSearchDialog = true },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("global_repo_search_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Cari Kode di Repo",
                                    tint = palette.rose,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                isMultiSelectMode = !isMultiSelectMode
                                selectedItemPaths.clear()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (isMultiSelectMode) Icons.Default.CheckCircle else Icons.Default.Checklist,
                                contentDescription = "Multi Select",
                                tint = if (isMultiSelectMode) palette.dark else palette.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

            // Searchable Repo Selector Dropdown + Scan Ulang Repo button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SearchableDropdownField(
                        title = "Pilih Repositori",
                        items = repos,
                        selectedItem = selectedRepo,
                        selectedDisplayText = selectedRepo?.fullName ?: "Pilih Repositori...",
                        itemLabel = { it.fullName },
                        itemSubtitle = { it.description ?: "Default branch: ${it.defaultBranch}" },
                        itemBadge = { if (it.isPrivate) "Private" else "Public" },
                        leadingIcon = Icons.Default.Folder,
                        searchPlaceholder = "🔍 Cari repositori...",
                        onSelect = { repo ->
                            fileSearchQuery = ""
                            appViewModel.selectExplorerRepo(repo)
                        },
                        onRefresh = {
                            appViewModel.rescanAllRepositoriesWithSummary { summary, err ->
                                if (err == null) {
                                    toastController.showSuccess(
                                        summary?.buildToastMessage("Daftar repositori diperbarui")
                                            ?: "Daftar repositori diperbarui"
                                    )
                                } else {
                                    toastController.showError(err)
                                }
                            }
                        },
                        isRefreshing = isRefreshingRepos || isScanningRepos,
                        enableRepoSyncQuickCustomize = true,
                        configState = configState,
                        onUpdateConfig = appViewModel::updateRepoSyncPreferences,
                        onOpenAutoRefresh = { appViewModel.refreshRepoPickerIfAllowed(force = false) },
                        modifier = Modifier.weight(1f),
                        testTagName = "explorer_repo_searchable_dropdown"
                    )

                    OutlinedIconButton(
                        onClick = {
                            isScanningRepos = true
                            toastController.showProgress("Memindai ulang repositori...", 15)
                            appViewModel.rescanAllRepositoriesWithSummary(
                                onProgress = { s, p -> toastController.showProgress(s, p) }
                            ) { summary, err ->
                                isScanningRepos = false
                                if (err == null) {
                                    toastController.showSuccess(
                                        summary?.buildToastMessage("Daftar repo berhasil dipindai ulang")
                                            ?: "Daftar repo berhasil dipindai ulang!"
                                    )
                                } else {
                                    toastController.showError(err)
                                }
                            }
                        },
                        enabled = !isScanningRepos && !isRefreshingRepos,
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("explorer_rescan_repos_btn")
                    ) {
                        Icon(
                            Icons.Default.ManageSearch,
                            contentDescription = "Scan Ulang Repo",
                            tint = if (isScanningRepos || isRefreshingRepos) palette.textMuted else palette.rose
                        )
                    }
                }

            // Branch Switcher + Quick Workflow / Compare / Vercel Row
            if (selectedRepo != null) {
                    val branchNames = remember(branches, selectedBranch) {
                        if (branches.isNotEmpty()) branches.map { it.name } else listOf(selectedBranch)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SearchableDropdownField(
                            title = "Pilih Branch (${selectedRepo.name})",
                            items = branchNames,
                            selectedItem = selectedBranch,
                            selectedDisplayText = "Branch: $selectedBranch",
                            itemLabel = { it },
                            itemBadge = { if (it == selectedRepo.defaultBranch) "default" else null },
                            leadingIcon = Icons.Default.AltRoute,
                            containerColor = palette.palePink.copy(alpha = 0.7f),
                            searchPlaceholder = "🔍 Cari branch...",
                            onSelect = { bName ->
                                appViewModel.selectExplorerBranch(bName) { err ->
                                    if (err != null) toastController.showError(err)
                                    else toastController.showSuccess("Beralih ke branch $bName")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTagName = "explorer_branch_switcher"
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    runWorkflowTargetPath = null
                                    showRunWorkflowDialog = true
                                },
                                colors = palette.primaryButtonColors(),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("explorer_run_workflow_btn")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.readableInk(palette.accent, containerColor = palette.dark), modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Run Workflow", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }

                            if (configState.enableBranchCompare) {
                                OutlinedButton(
                                    onClick = { showBranchCompareDialog = true },
                                    colors = palette.outlinedActionColors(),
                                    shape = RoundedCornerShape(10.dp),
                                    border = palette.outlinedActionBorder(palette.border),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("branch_compare_btn")
                                ) {
                                    Icon(Icons.Default.CompareArrows, contentDescription = null, tint = palette.readableInk(palette.rose), modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Compare", fontSize = 11.sp, maxLines = 1, softWrap = false)
                                }
                            }

                            if (configState.enableVercelWebhook) {
                                val hasHook = repoWebhooks.any { it.repoFullName == selectedRepo.fullName }
                                OutlinedButton(
                                    onClick = { showVercelDeployDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    border = palette.outlinedActionBorder(if (hasHook) palette.accent else palette.border),
                                    colors = if (hasHook) {
                                        palette.filledButtonColors(containerColor = palette.dark)
                                    } else {
                                        palette.outlinedActionColors(containerColor = palette.cardBg)
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("vercel_deploy_explorer_btn")
                                ) {
                                    Icon(
                                        Icons.Default.RocketLaunch,
                                        contentDescription = null,
                                        tint = if (hasHook) palette.readableInk(palette.accent, containerColor = palette.dark) else palette.readableInk(palette.rose, containerColor = palette.cardBg),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Vercel", fontSize = 11.sp, maxLines = 1, softWrap = false)
                                }
                            }

                            val activeDirUrl = GitHubLinkBuilder.treeUrl(selectedRepo.fullName, selectedBranch, currentPath)
                            CopyAndOpenUrlButtons(
                                url = activeDirUrl,
                                label = if (currentPath.isBlank()) "URL Repo/Branch" else "URL Folder $currentPath",
                                copyText = if (currentPath.isBlank()) "Salin URL Repo" else "Salin URL Folder",
                                openText = "Buka Browser",
                                copyTestTag = "explorer_copy_dir_url_btn",
                                openTestTag = "explorer_open_dir_url_btn"
                            )
                        }
                    }
            }

            // Breadcrumbs Bar with Active Folder Original Size, Folder ZIP Download & Manual Refresh
                val activeDirStats = folderSizes[currentPath]
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.cardBg,
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = "Root",
                                tint = palette.dark,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { appViewModel.openExplorerPath("") }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "/", color = palette.rose, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(6.dp))

                            val pathSegments = currentPath.split("/").filter { it.isNotBlank() }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (pathSegments.isEmpty()) {
                                    ThinHighlightText("(root folder)", color = palette.textMuted)
                                } else {
                                    pathSegments.forEachIndexed { index, seg ->
                                        val segPath = pathSegments.take(index + 1).joinToString("/")
                                        Text(
                                            text = seg,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.dark,
                                            modifier = Modifier.clickable { appViewModel.openExplorerPath(segPath) }
                                        )
                                        if (index < pathSegments.size - 1) {
                                            Text(text = " / ", fontSize = 12.sp, color = palette.rose)
                                        }
                                    }
                                }
                            }

                            if (currentPath.isNotBlank()) {
                                IconButton(
                                    onClick = { triggerFolderZipDownload(currentPath) },
                                    enabled = !isDownloadingZip,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .testTag("explorer_download_active_folder_zip_btn")
                                ) {
                                    Icon(
                                        Icons.Default.FolderZip,
                                        contentDescription = "Unduh Folder Ini sebagai ZIP",
                                        tint = palette.rose,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        val parent = currentPath.substringBeforeLast('/', "")
                                        appViewModel.openExplorerPath(parent)
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Naik Folder", tint = palette.dark, modifier = Modifier.size(16.dp))
                                }
                            }

                            RefreshIconButton(
                                isRefreshing = isLoading,
                                contentDescription = "Refresh Folder Aktif",
                                iconSize = 16.dp,
                                onClick = {
                                    appViewModel.refreshCurrentExplorerFolder { err ->
                                        if (err != null) toastController.showError(err)
                                        else toastController.showSuccess("Isi folder & ukuran asli diperbarui")
                                    }
                                },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("refresh_active_folder_btn")
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("explorer_active_folder_size_badge"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val summaryText = when {
                                activeDirStats != null -> "Ukuran asli direktori: ${activeDirStats.fileCount} berkas · ${ZipExtractor.formatSize(activeDirStats.totalBytes)}"
                                explorerState.isLoadingTreeIndex -> "Menghitung ukuran asli seluruh subfolder..."
                                else -> "${contents.size} item di direktori aktif"
                            }
                            ThinHighlightText(summaryText, fontSize = 10.sp, color = palette.textMuted)
                            if (useRecursiveTree) {
                                ThinHighlightBadge("Rekursif: ${filteredContents.size} hasil", badgeColor = palette.rose)
                            }
                        }
                    }
                }

                // Search, Category Filter Chips, Recursive Subfolder Toggle & Sort Chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ListSearchAndFilterBar(
                        searchQuery = fileSearchQuery,
                        onSearchQueryChange = { fileSearchQuery = it },
                        searchPlaceholder = if (recursiveSearchEnabled) {
                            "🔍 Cari cepat di folder & seluruh subfolder..."
                        } else {
                            "🔍 Cari file atau folder di direktori ini..."
                        },
                        filterOptions = ExplorerCategoryFilter.entries.map { cat ->
                            val lbl = if (cat == ExplorerCategoryFilter.ALL) "Semua (${contents.size})" else cat.label
                            cat.key to lbl
                        },
                        selectedFilterKey = fileTypeFilter,
                        onSelectFilterKey = { fileTypeFilter = it },
                        searchTestTag = "explorer_file_search_input"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = recursiveSearchEnabled,
                            onClick = { recursiveSearchEnabled = !recursiveSearchEnabled },
                            label = {
                                Text(
                                    text = "Subfolder Rekursif",
                                    fontSize = 11.sp,
                                    fontWeight = if (recursiveSearchEnabled) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AccountTree,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.rose,
                                selectedLabelColor = palette.contrastOn(palette.rose),
                                selectedLeadingIconColor = palette.contrastOn(palette.rose)
                            ),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            modifier = Modifier.testTag("explorer_recursive_toggle_chip")
                        )

                        ExplorerSortMode.entries.forEach { mode ->
                            val selected = sortMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { sortMode = mode },
                                label = {
                                    Text(
                                        text = mode.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.dark,
                                    selectedLabelColor = palette.contrastOn(palette.dark)
                                ),
                                shape = RoundedCornerShape(tokens.smallCornerRadius),
                                modifier = Modifier.testTag("explorer_sort_${mode.key}")
                            )
                        }
                    }
                }
            }
        }

        AdaptiveControlPanelHost(
            tabKey = AdaptiveTabKeys.REPO_EXPLORER,
            tabTitle = "Cloud File Manager",
            configState = configState,
            onPersistPillPosition = { x, y ->
                coroutineScope.launch {
                    val latest = repository.dbHelper.configState.value
                    repository.dbHelper.saveConfig(
                        latest.copy(floatingPillXFraction = x, floatingPillYFraction = y)
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            controlContent = explorerControlBlock
        ) { isOverlayMode ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .testTag("repo_explorer_main_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (isOverlayMode) 8.dp else 8.dp, bottom = 150.dp),
            verticalArrangement = Arrangement.spacedBy(tokens.itemSpacing)
        ) {
            if (!isOverlayMode) {
                item(key = "explorer_inline_controls") {
                    explorerControlBlock()
                }
            }

            // Deterministic 0–100% Inline Operation Progress Card
            item(key = "explorer_operation_progress_item") {
                OperationProgressCard(
                    progress = explorerState.operationProgress,
                    testTagName = "explorer_operation_progress"
                )
            }

            // Multi-select batch actions bar
            if (isMultiSelectMode && selectedItemPaths.isNotEmpty()) {
                item(key = "explorer_multi_select") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${selectedItemPaths.size} item terpilih",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Button(
                                onClick = { showBatchDeleteConfirm = true },
                                colors = palette.errorButtonColors(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Hapus Semua", fontSize = 11.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            // Search/filter controls moved into explorerControlBlock above

            // File & Folder List (flowing natively inside unified LazyColumn)
            if (isLoading && contents.isEmpty()) {
                item(key = "explorer_loading") {
                    InlineLinearProgressBar(
                        stageLabel = explorerState.operationProgress.stageLabel.ifBlank { "Memuat isi direktori..." },
                        percent = explorerState.operationProgress.percent.takeIf { explorerState.operationProgress.isActive } ?: 35,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else if (filteredContents.isEmpty()) {
                item(key = "explorer_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = palette.rose,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (contents.isEmpty()) "Folder ini kosong." else "Tidak ada item yang cocok dengan pencarian.",
                                fontWeight = FontWeight.Medium,
                                color = palette.dark
                            )
                            ThinHighlightText(
                                text = if (contents.isEmpty()) "Gunakan tombol New File / Folder di bawah." else "Coba ubah kata kunci atau filter kategori.",
                                color = palette.textMuted
                            )
                        }
                    }
                }
            } else {
                items(filteredContents, key = { it.path }) { item ->
                    val isDir = item.type == "dir"
                    val isSelected = selectedItemPaths.contains(item.path)
                    val dirStats = if (isDir) folderSizes[item.path] else null
                    val relDisplayPath = if (currentPath.isBlank()) item.path else item.path.removePrefix("$currentPath/")

                    Surface(
                        onClick = {
                            if (isMultiSelectMode) {
                                if (!isDir) {
                                    if (isSelected) selectedItemPaths.remove(item.path)
                                    else selectedItemPaths.add(item.path)
                                }
                            } else if (isDir) {
                                fileSearchQuery = ""
                                appViewModel.openExplorerPath(item.path)
                            } else {
                                selectedRepo?.let { openItemInUniversalEditor(it, item) }
                            }
                        },
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        color = if (isSelected) palette.palePink else palette.cardBg,
                        border = androidx.compose.foundation.BorderStroke(0.75.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = if (isCompactLandscape) 8.dp else 12.dp,
                                    vertical = if (isCompactLandscape) 6.dp else 10.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if ((isMultiSelectMode || alwaysShowItemCheckboxes) && !isDir) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            if (!isMultiSelectMode) isMultiSelectMode = true
                                            if (!selectedItemPaths.contains(item.path)) selectedItemPaths.add(item.path)
                                        } else {
                                            selectedItemPaths.remove(item.path)
                                        }
                                    },
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }

                            Icon(
                                imageVector = if (isDir) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                                contentDescription = null,
                                tint = if (isDir) palette.rose else palette.dark,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    fontSize = 13.sp,
                                    fontWeight = if (isDir) FontWeight.Bold else FontWeight.Medium,
                                    color = palette.dark
                                )
                                val subLine = if (isDir) {
                                    val sizeLabel = when {
                                        dirStats != null -> "${dirStats.fileCount} berkas · ${ZipExtractor.formatSize(dirStats.totalBytes)}"
                                        explorerState.isLoadingTreeIndex -> "Menghitung ukuran asli..."
                                        else -> "Direktori kosong"
                                    }
                                    if (useRecursiveTree && relDisplayPath != item.name) "$relDisplayPath · $sizeLabel" else sizeLabel
                                } else {
                                    val sizeStr = "${ZipExtractor.formatSize(item.size)} · SHA: ${item.sha.take(7)}"
                                    if (useRecursiveTree && relDisplayPath != item.name) "$relDisplayPath · $sizeStr" else sizeStr
                                }
                                ThinHighlightText(
                                    text = subLine,
                                    color = palette.textMuted
                                )
                            }

                            val isWorkflowYaml = !isDir &&
                                (item.name.endsWith(".yml", ignoreCase = true) || item.name.endsWith(".yaml", ignoreCase = true)) &&
                                (currentPath.equals(".github/workflows", ignoreCase = true) || item.path.startsWith(".github/workflows/", ignoreCase = true))

                            if (isWorkflowYaml && !isMultiSelectMode) {
                                Button(
                                    onClick = {
                                        runWorkflowTargetPath = item.path
                                        showRunWorkflowDialog = true
                                    },
                                    colors = palette.primaryButtonColors(),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .height(28.dp)
                                        .padding(end = 4.dp)
                                        .testTag("explorer_inline_run_wf_${item.name}")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.readableInk(palette.accent, containerColor = palette.dark), modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Run", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            // Quick actions menu
                            var itemMenuExpanded by remember { mutableStateOf(false) }
                            Box {
                                IconButton(
                                    onClick = { itemMenuExpanded = true },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Actions", tint = palette.dark, modifier = Modifier.size(18.dp))
                                }

                                DropdownMenu(
                                    expanded = itemMenuExpanded,
                                    onDismissRequest = { itemMenuExpanded = false }
                                ) {
                                    if (isDir) {
                                        DropdownMenuItem(
                                            text = { Text("Unduh Folder sebagai ZIP", fontWeight = FontWeight.SemiBold) },
                                            leadingIcon = { Icon(Icons.Default.FolderZip, contentDescription = null, tint = palette.rose) },
                                            onClick = {
                                                itemMenuExpanded = false
                                                triggerFolderZipDownload(item.path)
                                            },
                                            modifier = Modifier.testTag("explorer_folder_zip_${item.name}")
                                        )
                                    }
                                    if (isWorkflowYaml) {
                                        DropdownMenuItem(
                                            text = { Text("Run Workflow Ini", fontWeight = FontWeight.Bold) },
                                            leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.rose) },
                                            onClick = {
                                                itemMenuExpanded = false
                                                runWorkflowTargetPath = item.path
                                                showRunWorkflowDialog = true
                                            }
                                        )
                                    }
                                    if (!isDir) {
                                        DropdownMenuItem(
                                            text = { Text("Buka di Editor Universal") },
                                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                            onClick = {
                                                itemMenuExpanded = false
                                                selectedRepo?.let { openItemInUniversalEditor(it, item) }
                                            }
                                        )

                                        DropdownMenuItem(
                                            text = { Text("Simpan ke Downloads") },
                                            leadingIcon = { Icon(Icons.Default.SaveAlt, contentDescription = null) },
                                            onClick = {
                                                itemMenuExpanded = false
                                                selectedRepo?.let { repo ->
                                                    coroutineScope.launch {
                                                        toastController.showProgress("Mengunduh ${item.name}...", 25)
                                                        repository.getSingleFileContent(
                                                            owner = repo.fullName.substringBefore('/'),
                                                            repo = repo.name,
                                                            path = item.path,
                                                            branch = selectedBranch
                                                        ).fold(
                                                            onSuccess = { fullItem ->
                                                                toastController.showProgress("Menyimpan ${item.name} ke Downloads...", 75)
                                                                val rawBytes = if (!fullItem.content.isNullOrBlank()) {
                                                                    try {
                                                                        Base64.decode(fullItem.content.replace("\n", ""), Base64.DEFAULT)
                                                                    } catch (_: Exception) {
                                                                        fullItem.content.toByteArray(Charsets.UTF_8)
                                                                    }
                                                                } else ByteArray(0)
                                                                appViewModel.saveExplorerFileToDownloads(
                                                                    fileName = item.name,
                                                                    bytes = rawBytes,
                                                                    onError = { err -> toastController.showError(err) },
                                                                    onSuccess = { rec -> toastController.showSuccess("${rec.fileName} disimpan ke Downloads!") }
                                                                )
                                                            },
                                                            onFailure = { err ->
                                                                toastController.showError("Gagal unduh file: ${err.localizedMessage}")
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        )

                                        DropdownMenuItem(
                                            text = { Text("Rename") },
                                            leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null) },
                                            onClick = {
                                                itemMenuExpanded = false
                                                itemToRename = item
                                                renameNewName = item.name
                                            }
                                        )

                                        DropdownMenuItem(
                                            text = { Text("Duplikat File") },
                                            leadingIcon = { Icon(Icons.Default.FileCopy, contentDescription = null) },
                                            onClick = {
                                                itemMenuExpanded = false
                                                itemToDuplicate = item
                                            },
                                            modifier = Modifier.testTag("explorer_file_duplicate_${item.name}")
                                        )

                                        DropdownMenuItem(
                                            text = { Text("Timpa Isi File") },
                                            leadingIcon = { Icon(Icons.Default.FindReplace, contentDescription = null) },
                                            onClick = {
                                                itemMenuExpanded = false
                                                itemToOverwrite = item
                                            },
                                            modifier = Modifier.testTag("explorer_file_overwrite_${item.name}")
                                        )
                                    }

                                    DropdownMenuItem(
                                        text = { Text(if (isDir) "Salin Link Folder (GitHub)" else "Salin Link File (GitHub)") },
                                        leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                        onClick = {
                                            itemMenuExpanded = false
                                            selectedRepo?.let { r ->
                                                val webUrl = if (isDir) {
                                                    GitHubLinkBuilder.treeUrl(r.fullName, selectedBranch, item.path)
                                                } else {
                                                    GitHubLinkBuilder.blobUrl(r.fullName, selectedBranch, item.path, item.htmlUrl)
                                                }
                                                copyUrlToClipboard(context, if (isDir) "URL Folder" else "URL File", webUrl, toastController)
                                            }
                                        }
                                    )

                                    DropdownMenuItem(
                                        text = { Text("Buka di Browser") },
                                        leadingIcon = { Icon(Icons.Default.OpenInNew, contentDescription = null) },
                                        onClick = {
                                            itemMenuExpanded = false
                                            selectedRepo?.let { r ->
                                                val webUrl = if (isDir) {
                                                    GitHubLinkBuilder.treeUrl(r.fullName, selectedBranch, item.path)
                                                } else {
                                                    GitHubLinkBuilder.blobUrl(r.fullName, selectedBranch, item.path, item.htmlUrl)
                                                }
                                                openUrlInBrowser(context, webUrl, toastController)
                                            }
                                        }
                                    )

                                    if (!isDir) {
                                        DropdownMenuItem(
                                            text = { Text("Salin Raw URL") },
                                            leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                                            onClick = {
                                                itemMenuExpanded = false
                                                selectedRepo?.let { r ->
                                                    val rawUrl = GitHubLinkBuilder.rawUrl(r.fullName, selectedBranch, item.path, item.downloadUrl)
                                                    copyUrlToClipboard(context, "Raw URL", rawUrl, toastController)
                                                }
                                            }
                                        )

                                        DropdownMenuItem(
                                            text = { Text("Buka Raw / Unduh di Browser") },
                                            leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                            onClick = {
                                                itemMenuExpanded = false
                                                selectedRepo?.let { r ->
                                                    val rawUrl = GitHubLinkBuilder.rawUrl(r.fullName, selectedBranch, item.path, item.downloadUrl)
                                                    openUrlInBrowser(context, rawUrl, toastController)
                                                }
                                            }
                                        )

                                        DropdownMenuItem(
                                            text = { Text("Salin jsDelivr CDN") },
                                            leadingIcon = { Icon(Icons.Default.Bolt, contentDescription = null) },
                                            onClick = {
                                                itemMenuExpanded = false
                                                selectedRepo?.let { r ->
                                                    val cdnUrl = GitHubLinkBuilder.cdnUrl(r.fullName, selectedBranch, item.path)
                                                    copyUrlToClipboard(context, "jsDelivr CDN URL", cdnUrl, toastController)
                                                }
                                            }
                                        )
                                    }

                                    HorizontalDivider()

                                    if (isDir) {
                                        DropdownMenuItem(
                                            text = { Text("Hapus Folder (Atomic)", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                            onClick = {
                                                itemMenuExpanded = false
                                                dirToDelete = item
                                            }
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = { Text("Hapus File", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                            onClick = {
                                                itemMenuExpanded = false
                                                itemToDelete = item
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "explorer_footer") {
                AttributionFooter()
            }
        }
        }
    }

    // Dialog: Branch Compare & Merge
    if (showBranchCompareDialog && selectedRepo != null) {
        val branchNames = remember(branches, selectedBranch) {
            val list = branches.map { it.name }.toMutableList()
            if (!list.contains(selectedBranch)) list.add(0, selectedBranch)
            list.distinct()
        }
        var baseBranch by remember { mutableStateOf(selectedRepo.defaultBranch) }
        var headBranch by remember {
            mutableStateOf(branchNames.firstOrNull { it != baseBranch } ?: selectedBranch)
        }
        var compareResult by remember { mutableStateOf<BranchCompareResponse?>(null) }
        var isComparing by remember { mutableStateOf(false) }
        var isMerging by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isMerging) showBranchCompareDialog = false },
            title = { Text("Bandingkan & Merge Branch", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = palette.dark) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThinHighlightText("Pilih Base (target) dan Head (sumber perubahan) untuk melihat diff file.", color = palette.textMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        SearchableDropdownField(
                            title = "Pilih Base Branch",
                            items = branchNames,
                            selectedItem = baseBranch,
                            selectedDisplayText = "Base: $baseBranch",
                            itemLabel = { it },
                            searchPlaceholder = "🔍 Cari base branch...",
                            onSelect = { baseBranch = it },
                            modifier = Modifier.weight(1f)
                        )
                        SearchableDropdownField(
                            title = "Pilih Head Branch",
                            items = branchNames,
                            selectedItem = headBranch,
                            selectedDisplayText = "Head: $headBranch",
                            itemLabel = { it },
                            searchPlaceholder = "🔍 Cari head branch...",
                            onSelect = { headBranch = it },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            isComparing = true
                            toastController.showProgress("Membandingkan $baseBranch...$headBranch...", 35)
                            val owner = selectedRepo.fullName.substringBefore('/')
                            coroutineScope.launch {
                                repository.compareBranches(owner, selectedRepo.name, baseBranch, headBranch).fold(
                                    onSuccess = { res ->
                                        compareResult = res
                                        toastController.showProgress("Diff selesai!", 100)
                                    },
                                    onFailure = { err -> toastController.showError("Compare gagal: ${err.localizedMessage}") }
                                )
                                isComparing = false
                            }
                        },
                        enabled = !isComparing && baseBranch != headBranch,
                        colors = palette.primaryButtonColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (isComparing) "Membandingkan $baseBranch...$headBranch..." else "Bandingkan $baseBranch...$headBranch",
                            fontSize = 12.sp
                        )
                    }

                    if (isComparing) {
                        InlineLinearProgressBar("Membandingkan commit & diff...", 55)
                    }

                    if (baseBranch == headBranch) {
                        ThinHighlightText("Pilih dua branch yang berbeda untuk membandingkan diff.", color = palette.rose)
                    }

                    compareResult?.let { cmp ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.cream,
                            border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Status: ${cmp.status ?: "compared"} · +${cmp.aheadBy} ahead / -${cmp.behindBy} behind (${cmp.totalCommits} commit)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.dark
                                )
                                if (cmp.files.isEmpty()) {
                                    ThinHighlightText("Tidak ada perbedaan file antar branch ini.", color = palette.textMuted)
                                } else {
                                    cmp.files.take(25).forEach { f ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                text = f.filename,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.sp,
                                                color = palette.dark,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "${f.status} (+${f.additions}/-${f.deletions})",
                                                fontSize = 10.sp,
                                                color = palette.rose
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (cmp.aheadBy > 0) {
                            Button(
                                onClick = {
                                    isMerging = true
                                    val owner = selectedRepo.fullName.substringBefore('/')
                                    coroutineScope.launch {
                                        repository.mergeBranch(
                                            owner = owner,
                                            repo = selectedRepo.name,
                                            baseBranch = baseBranch,
                                            headBranch = headBranch,
                                            commitMessage = "Merge $headBranch into $baseBranch via AlisaGit"
                                        ).fold(
                                            onSuccess = {
                                                isMerging = false
                                                showBranchCompareDialog = false
                                                toastController.showSuccess("Branch $headBranch berhasil di-merge ke $baseBranch!")
                                                appViewModel.refreshCurrentExplorerFolder()
                                            },
                                            onFailure = { err ->
                                                isMerging = false
                                                toastController.showError("Merge gagal: ${err.localizedMessage}")
                                            }
                                        )
                                    }
                                },
                                enabled = !isMerging,
                                colors = palette.filledButtonColors(containerColor = Color(0xFF15803D)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isMerging) "Menggabungkan..." else "Merge $headBranch → $baseBranch", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { if (!isMerging) showBranchCompareDialog = false },
                    colors = palette.textActionColors(palette.rose)
                ) {
                    Text("Tutup")
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = palette.opaqueModalBg(0.97f)
        )
    }

    // Dialog: Global Repo Code Search
    if (showGlobalSearchDialog && selectedRepo != null) {
        var searchQuery by remember { mutableStateOf("") }
        var searchResults by remember { mutableStateOf<List<GlobalCodeSearchResult>>(emptyList()) }
        var isSearching by remember { mutableStateOf(false) }
        var hasSearched by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showGlobalSearchDialog = false },
            title = { Text("Cari Kode di ${selectedRepo.name}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = palette.dark) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Kata kunci kode / nama simbol...", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (searchQuery.isBlank()) return@Button
                                isSearching = true
                                hasSearched = true
                                val owner = selectedRepo.fullName.substringBefore('/')
                                coroutineScope.launch {
                                    repository.searchRepoCode(owner, selectedRepo.name, searchQuery.trim()).fold(
                                        onSuccess = { list -> searchResults = list },
                                        onFailure = { err -> toastController.showError("Pencarian gagal: ${err.localizedMessage}") }
                                    )
                                    isSearching = false
                                }
                            },
                            enabled = !isSearching && searchQuery.isNotBlank(),
                            colors = palette.primaryButtonColors(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (isSearching) "..." else "Cari", fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                    }

                    if (isSearching) {
                        InlineLinearProgressBar(
                            stageLabel = "Mencari kode \"$searchQuery\"...",
                            percent = 60,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else if (hasSearched && searchResults.isEmpty()) {
                        ThinHighlightText("Tidak ada berkas yang cocok dengan \"$searchQuery\".", color = palette.textMuted)
                    } else if (searchResults.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            searchResults.forEach { res ->
                                Surface(
                                    onClick = {
                                        showGlobalSearchDialog = false
                                        openItemInUniversalEditor(
                                            selectedRepo,
                                            RepoContentItem(
                                                name = res.name,
                                                path = res.path,
                                                sha = res.sha,
                                                size = 0L,
                                                type = "file"
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.cream,
                                    border = androidx.compose.foundation.BorderStroke(0.5.dp, palette.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(res.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                                        ThinHighlightText(res.path, fontSize = 10.sp, color = palette.rose, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showGlobalSearchDialog = false },
                    colors = palette.textActionColors(palette.rose)
                ) {
                    Text("Tutup")
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = palette.opaqueModalBg(0.97f)
        )
    }

    // Dialog: Vercel 1-Click Deploy Hook for Active Repo
    if (showVercelDeployDialog && selectedRepo != null) {
        val existingHook = repoWebhooks.find { it.repoFullName == selectedRepo.fullName }
        var hookInput by remember(existingHook) { mutableStateOf(existingHook?.vercelHookUrl ?: "") }
        var isDeploying by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isDeploying) showVercelDeployDialog = false },
            title = { Text("Vercel 1-Click Deploy", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = palette.dark) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(selectedRepo.fullName, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = palette.rose)
                    OutlinedTextField(
                        value = hookInput,
                        onValueChange = { hookInput = it },
                        label = { Text("Vercel Deploy Hook URL") },
                        placeholder = { Text("https://api.vercel.com/v1/integrations/deploy/...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (existingHook != null && existingHook.lastDeployedAt > 0L) {
                        val sdf = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
                        ThinHighlightText("Deploy terakhir: ${sdf.format(Date(existingHook.lastDeployedAt))}", color = palette.textMuted)
                    }
                    ThinHighlightText("URL Hook disimpan lokal per repositori di SQLite.", color = palette.textMuted)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanUrl = hookInput.trim()
                        if (!cleanUrl.startsWith("http")) {
                            toastController.showError("Masukkan URL Webhook Vercel yang valid!")
                            return@Button
                        }
                        isDeploying = true
                        coroutineScope.launch {
                            repository.dbHelper.saveRepoWebhook(selectedRepo.fullName, cleanUrl)
                            repository.triggerVercelWebhook(selectedRepo.fullName, cleanUrl).fold(
                                onSuccess = { msg ->
                                    isDeploying = false
                                    showVercelDeployDialog = false
                                    toastController.showSuccess(msg)
                                },
                                onFailure = { err ->
                                    isDeploying = false
                                    toastController.showError("Deploy gagal: ${err.localizedMessage}")
                                }
                            )
                        }
                    },
                    enabled = !isDeploying && hookInput.isNotBlank(),
                    colors = palette.primaryButtonColors()
                ) {
                    Text(if (isDeploying) "Memicu..." else "Simpan & Deploy ⚡")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!isDeploying) showVercelDeployDialog = false },
                    colors = palette.textActionColors(palette.rose)
                ) {
                    Text("Batal")
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = palette.opaqueModalBg(0.97f)
        )
    }

    fun executeMultiFileUpload(
        files: List<PickedUploadFile>,
        commitMessage: String,
        conflictDecision: UploadConflictDecision? = null
    ) {
        val repo = selectedRepo ?: return
        val existingFolderFiles = buildList {
            addAll(contents.filter { !it.type.equals("dir", ignoreCase = true) })
            if (explorerState.currentTreeNodes.isNotEmpty()) {
                val existingPaths = map { it.path.lowercase() }.toSet()
                val directPrefix = if (currentPath.isBlank()) "" else "${currentPath.trim('/')}/"
                explorerState.currentTreeNodes.forEach { node ->
                    if (node.type == "blob" && node.path.startsWith(directPrefix)) {
                        val rel = node.path.removePrefix(directPrefix)
                        if (!rel.contains('/') && node.path.lowercase() !in existingPaths) {
                            add(
                                RepoContentItem(
                                    name = rel,
                                    path = node.path,
                                    sha = node.sha,
                                    size = node.size ?: 0L,
                                    type = "file"
                                )
                            )
                        }
                    }
                }
            }
        }

        val conflictNames = ExplorerFileActionUtils.detectUploadNameConflicts(
            incomingNames = files.map { it.displayName },
            existingFiles = existingFolderFiles
        )
        val conflictSetLower = conflictNames.map { it.lowercase() }.toSet()

        if (conflictNames.isNotEmpty() && conflictDecision == null) {
            pendingConflictFiles = files
            pendingConflictCommitMsg = commitMessage
            pendingUploadConflicts = conflictNames
            return
        }

        val selectedToUpload = when (conflictDecision) {
            UploadConflictDecision.SKIP_CONFLICTS -> files.filter { it.displayName.lowercase() !in conflictSetLower }
            else -> files
        }
        val skippedCount = files.size - selectedToUpload.size

        if (selectedToUpload.isEmpty()) {
            toastController.showSuccess("Semua file bentrok dilewati ($skippedCount file). Tidak ada upload dilakukan.")
            return
        }

        coroutineScope.launch {
            toastController.showProgress("Membaca ${selectedToUpload.size} file...", 10)
            appViewModel.updateExplorerOperationProgress(
                OperationProgressState(true, "Membaca ${selectedToUpload.size} file...", 10)
            )
            val batchItemsResult = withContext(Dispatchers.IO) {
                runCatching {
                    selectedToUpload.map { picked ->
                        val bytes = readUriBytes(context, picked.uri)
                        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        val targetPath = ExplorerFileActionUtils.joinRepoPath(currentPath, picked.displayName)
                        val existingSha = ExplorerFileActionUtils.findExistingFileSha(picked.displayName, existingFolderFiles)
                        UploadBatchItem(
                            path = targetPath,
                            displayName = picked.displayName,
                            contentBase64 = b64,
                            sizeBytes = bytes.size.toLong(),
                            existingSha = existingSha
                        )
                    }
                }
            }

            val batchItems = batchItemsResult.getOrElse { err ->
                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                toastController.showError("Gagal membaca file: ${err.localizedMessage}")
                return@launch
            }

            val overwrittenCount = batchItems.count { it.existingSha != null }
            val createdCount = batchItems.size - overwrittenCount

            repository.uploadFilesToFolderAtomic(
                owner = repo.fullName.substringBefore('/'),
                repo = repo.name,
                branch = selectedBranch,
                commitMessage = commitMessage,
                items = batchItems,
                onProgress = { msg, pct ->
                    toastController.showProgress(msg, pct)
                    appViewModel.updateExplorerOperationProgress(OperationProgressState(true, msg, pct))
                }
            ).fold(
                onSuccess = {
                    appViewModel.updateExplorerOperationProgress(OperationProgressState())
                    val summaryParts = buildList {
                        if (createdCount > 0) add("$createdCount baru")
                        if (overwrittenCount > 0) add("$overwrittenCount ditimpa")
                        if (skippedCount > 0) add("$skippedCount dilewati")
                    }
                    val summaryText = summaryParts.joinToString(", ").ifEmpty { "${batchItems.size} file" }
                    toastController.showSuccess("Upload selesai: $summaryText!")
                    appViewModel.refreshCurrentExplorerFolder()
                },
                onFailure = { err ->
                    appViewModel.updateExplorerOperationProgress(OperationProgressState())
                    toastController.showError("Gagal upload multi-file: ${err.localizedMessage}")
                }
            )
        }
    }

    // Dialog: Create New File (Unified Manual + Templates + Device + URL/ZIP/Repo)
    if (showCreateFileDialog) {
        val existingPathsLower = remember(contents, explorerState.currentTreeNodes) {
            buildSet {
                contents.filter { !it.type.equals("dir", ignoreCase = true) }.forEach { add(it.path.lowercase()) }
                explorerState.currentTreeNodes.filter { it.type == "blob" }.forEach { add(it.path.lowercase()) }
            }
        }
        UnifiedCreateUploadDialog(
            repository = repository,
            projectName = selectedRepo?.name ?: "alisagit-project",
            initialBranch = selectedBranch,
            initialTargetPrefix = currentPath,
            existingRepoPathsLower = existingPathsLower,
            removeGitFolders = uploaderState.removeGitFolders,
            onToggleRemoveGit = { checked ->
                appViewModel.updateUploader { it.copy(removeGitFolders = checked) }
            },
            directPushLabel = if (selectedRepo != null) "Push ke Repo" else null,
            onDirectPush = if (selectedRepo != null) {
                { entries, branch, commitMsg, skippedCount ->
                    showCreateFileDialog = false
                    if (entries.isEmpty()) {
                        toastController.showInfo("Semua file dilewati ($skippedCount bentrok).")
                        return@UnifiedCreateUploadDialog
                    }
                    coroutineScope.launch {
                        toastController.showProgress("Menyiapkan ${entries.size} file...", 15)
                        appViewModel.updateExplorerOperationProgress(
                            OperationProgressState(true, "Menyiapkan ${entries.size} file...", 15)
                        )
                        val batchRes = withContext(Dispatchers.IO) {
                            runCatching {
                                entries.map { entry ->
                                    val b64 = if (entry.contentBase64.isNotBlank()) {
                                        entry.contentBase64
                                    } else {
                                        val f = entry.localStagingPath?.let { File(it) }
                                            ?: throw IllegalStateException("File staging tidak ditemukan: ${entry.path}")
                                        Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
                                    }
                                    val existingSha = explorerState.currentTreeNodes
                                        .firstOrNull { it.type == "blob" && it.path.equals(entry.path, ignoreCase = true) }?.sha
                                        ?: contents.firstOrNull { !it.type.equals("dir", ignoreCase = true) && it.path.equals(entry.path, ignoreCase = true) }?.sha
                                    UploadBatchItem(
                                        path = entry.path,
                                        displayName = entry.path.substringAfterLast('/'),
                                        contentBase64 = b64,
                                        sizeBytes = entry.size,
                                        existingSha = existingSha
                                    )
                                }
                            }
                        }
                        val items = batchRes.getOrElse { err ->
                            appViewModel.updateExplorerOperationProgress(OperationProgressState())
                            toastController.showError("Gagal membaca file: ${err.localizedMessage}")
                            return@launch
                        }
                        repository.uploadFilesToFolderAtomic(
                            owner = selectedRepo.fullName.substringBefore('/'),
                            repo = selectedRepo.name,
                            branch = branch,
                            commitMessage = commitMsg,
                            items = items,
                            onProgress = { msg, pct ->
                                toastController.showProgress(msg, pct)
                                appViewModel.updateExplorerOperationProgress(OperationProgressState(true, msg, pct))
                            }
                        ).fold(
                            onSuccess = {
                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                val extra = if (skippedCount > 0) " ($skippedCount dilewati)" else ""
                                toastController.showSuccess("${items.size} file berhasil di-push$extra!")
                                appViewModel.refreshCurrentExplorerFolder()
                            },
                            onFailure = { err ->
                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                toastController.showError("Gagal push ke repo: ${err.localizedMessage}")
                            }
                        )
                    }
                }
            } else null,
            onSendAllToUploader = { entries, branch, commitMsg, skippedCount ->
                showCreateFileDialog = false
                if (entries.isEmpty()) {
                    toastController.showInfo("Semua file dilewati ($skippedCount bentrok).")
                    return@UnifiedCreateUploadDialog
                }
                val (added, replaced) = appViewModel.applyStagedEntriesMerge(
                    incoming = entries,
                    replaceConflicts = true
                )
                appViewModel.updateUploader { cur ->
                    cur.copy(
                        repoMode = if (selectedRepo != null) "existing" else cur.repoMode,
                        selectedExistingRepo = selectedRepo ?: cur.selectedExistingRepo,
                        branchName = branch,
                        commitMessage = if (commitMsg.isNotBlank()) commitMsg else cur.commitMessage
                    )
                }
                toastController.showSuccess("$added ditambah, $replaced diperbarui di antrean Uploader!")
                onNavigate(Screen.Upload)
            },
            onDismiss = { showCreateFileDialog = false }
        )
    }

    // Dialog: Multi-File Upload Confirmation
    if (pendingUploadConfirmFiles != null && selectedRepo != null) {
        val confirmFiles = pendingUploadConfirmFiles!!
        UploadMultiFileConfirmDialog(
            repoFullName = selectedRepo.fullName,
            branch = selectedBranch,
            targetFolder = currentPath,
            files = confirmFiles,
            initialCommitMessage = pendingUploadCommitMsg,
            onConfirmUpload = { finalCommitMsg ->
                pendingUploadConfirmFiles = null
                pendingUploadCommitMsg = ""
                executeMultiFileUpload(confirmFiles, finalCommitMsg, conflictDecision = null)
            },
            onDismiss = {
                pendingUploadConfirmFiles = null
                pendingUploadCommitMsg = ""
            }
        )
    }

    // Dialog: Multi-File Upload Conflict Decision (Overwrite vs Skip)
    if (pendingConflictFiles != null && pendingUploadConflicts.isNotEmpty()) {
        val files = pendingConflictFiles!!
        val commitMsg = pendingConflictCommitMsg
        UploadConflictDecisionDialog(
            conflictFileNames = pendingUploadConflicts,
            totalFileCount = files.size,
            folderPath = currentPath,
            onDecision = { decision ->
                pendingConflictFiles = null
                pendingConflictCommitMsg = ""
                pendingUploadConflicts = emptyList()
                executeMultiFileUpload(files, commitMsg, conflictDecision = decision)
            },
            onDismiss = {
                pendingConflictFiles = null
                pendingConflictCommitMsg = ""
                pendingUploadConflicts = emptyList()
            }
        )
    }

    // Dialog: Create New Folder (Multi-Folder & Nested Atomic Commit)
    if (showCreateFolderDialog) {
        MultiFolderCreateDialog(
            currentPath = currentPath,
            branch = selectedBranch,
            onConfirm = { normalizedFolders ->
                showCreateFolderDialog = false
                coroutineScope.launch {
                    val count = normalizedFolders.size
                    val startMsg = if (count == 1) "Membuat folder ${normalizedFolders.first()}..." else "Membuat $count folder..."
                    toastController.showProgress(startMsg, 20)
                    appViewModel.updateExplorerOperationProgress(OperationProgressState(true, startMsg, 20))
                    selectedRepo?.let { r ->
                        repository.createFoldersAtomic(
                            owner = r.fullName.substringBefore('/'),
                            repo = r.name,
                            branch = selectedBranch,
                            folderPaths = normalizedFolders,
                            onProgress = { msg, pct ->
                                toastController.showProgress(msg, pct)
                                appViewModel.updateExplorerOperationProgress(OperationProgressState(true, msg, pct))
                            }
                        ).fold(
                            onSuccess = {
                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                val doneMsg = if (count == 1) {
                                    "Folder ${normalizedFolders.first()} berhasil dibuat!"
                                } else {
                                    "$count folder berhasil dibuat dalam 1 commit atomic!"
                                }
                                toastController.showSuccess(doneMsg)
                                appViewModel.refreshCurrentExplorerFolder()
                            },
                            onFailure = { err ->
                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                toastController.showError("Gagal membuat folder: ${err.localizedMessage}")
                            }
                        )
                    }
                }
            },
            onDismiss = { showCreateFolderDialog = false }
        )
    }

    // Dialog: Duplicate File
    if (itemToDuplicate != null) {
        val target = itemToDuplicate!!
        val existingPathsLower = remember(contents, explorerState.currentTreeNodes) {
            buildSet {
                contents.filter { !it.type.equals("dir", ignoreCase = true) }.forEach { add(it.path.lowercase()) }
                explorerState.currentTreeNodes.filter { it.type == "blob" }.forEach { add(it.path.lowercase()) }
            }
        }
        DuplicateFileDialog(
            sourceItem = target,
            currentPath = currentPath,
            branch = selectedBranch,
            existingPathsLower = existingPathsLower,
            onConfirm = { destinationPath, commitMessage ->
                itemToDuplicate = null
                coroutineScope.launch {
                    toastController.showProgress("Membaca ${target.name}...", 25)
                    appViewModel.updateExplorerOperationProgress(OperationProgressState(true, "Duplikat ${target.name}...", 25))
                    selectedRepo?.let { r ->
                        repository.getSingleFileContent(
                            owner = r.fullName.substringBefore('/'),
                            repo = r.name,
                            path = target.path,
                            branch = selectedBranch
                        ).fold(
                            onSuccess = { fullItem ->
                                val cleanBase64 = (fullItem.content ?: "").replace("\n", "")
                                toastController.showProgress("Menulis salinan ke $destinationPath...", 65)
                                appViewModel.updateExplorerOperationProgress(OperationProgressState(true, "Menulis $destinationPath...", 65))
                                repository.createOrUpdateFile(
                                    owner = r.fullName.substringBefore('/'),
                                    repo = r.name,
                                    path = destinationPath,
                                    contentBase64 = cleanBase64,
                                    commitMessage = commitMessage,
                                    sha = null,
                                    branch = selectedBranch
                                ).fold(
                                    onSuccess = {
                                        appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                        toastController.showSuccess("File berhasil diduplikat ke $destinationPath!")
                                        appViewModel.refreshCurrentExplorerFolder()
                                    },
                                    onFailure = { err ->
                                        appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                        toastController.showError("Gagal menduplikat file: ${err.localizedMessage}")
                                    }
                                )
                            },
                            onFailure = { err ->
                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                toastController.showError("Gagal membaca file sumber: ${err.localizedMessage}")
                            }
                        )
                    }
                }
            },
            onDismiss = { itemToDuplicate = null }
        )
    }

    // Dialog: Overwrite File Content (Upload / Manual Text + SHA confirmation)
    if (itemToOverwrite != null) {
        val target = itemToOverwrite!!
        OverwriteFileDialog(
            targetItem = target,
            branch = selectedBranch,
            onLoadExistingText = {
                val repo = selectedRepo ?: return@OverwriteFileDialog Result.failure(IllegalStateException("Repository belum dipilih."))
                repository.getSingleFileContent(
                    owner = repo.fullName.substringBefore('/'),
                    repo = repo.name,
                    path = target.path,
                    branch = selectedBranch
                ).map { fullItem ->
                    val rawBytes = if (!fullItem.content.isNullOrBlank()) {
                        try {
                            Base64.decode(fullItem.content.replace("\n", ""), Base64.DEFAULT)
                        } catch (_: Exception) {
                            fullItem.content.toByteArray(Charsets.UTF_8)
                        }
                    } else ByteArray(0)
                    String(rawBytes, Charsets.UTF_8)
                }
            },
            onConfirmOverwrite = { newBytes, commitMessage ->
                itemToOverwrite = null
                val encoded = Base64.encodeToString(newBytes, Base64.NO_WRAP)
                coroutineScope.launch {
                    toastController.showProgress("Menimpa isi ${target.name}...", 45)
                    appViewModel.updateExplorerOperationProgress(OperationProgressState(true, "Menimpa ${target.name}...", 45))
                    selectedRepo?.let { r ->
                        repository.createOrUpdateFile(
                            owner = r.fullName.substringBefore('/'),
                            repo = r.name,
                            path = target.path,
                            contentBase64 = encoded,
                            commitMessage = commitMessage,
                            sha = target.sha,
                            branch = selectedBranch
                        ).fold(
                            onSuccess = {
                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                toastController.showSuccess("Isi file ${target.name} berhasil ditimpa!")
                                appViewModel.refreshCurrentExplorerFolder()
                            },
                            onFailure = { err ->
                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                toastController.showError("Gagal menimpa file: ${err.localizedMessage}")
                            }
                        )
                    }
                }
            },
            onDismiss = { itemToOverwrite = null }
        )
    }

    // Universal Multi-Mode File Editor & Inspector
    if (editingTarget != null) {
        val (targetItem, rawBytes) = editingTarget!!
        val isEditorWorkflow = targetItem.path.startsWith(".github/workflows/", ignoreCase = true) &&
            (targetItem.name.endsWith(".yml", ignoreCase = true) || targetItem.name.endsWith(".yaml", ignoreCase = true))
        UniversalFileEditorDialog(
            fileName = targetItem.name,
            filePath = targetItem.path,
            initialBytes = rawBytes,
            allowRemoteCommit = true,
            isSaving = isSavingEditor,
            remoteHtmlUrl = selectedRepo?.let { r ->
                GitHubLinkBuilder.blobUrl(r.fullName, selectedBranch, targetItem.path, targetItem.htmlUrl)
            },
            remoteRawUrl = selectedRepo?.let { r ->
                GitHubLinkBuilder.rawUrl(r.fullName, selectedBranch, targetItem.path, targetItem.downloadUrl)
            },
            onRunWorkflow = if (isEditorWorkflow && selectedRepo != null) {
                {
                    editingTarget = null
                    runWorkflowTargetPath = targetItem.path
                    showRunWorkflowDialog = true
                }
            } else null,
            onDismiss = {
                if (!isSavingEditor) {
                    editingTarget = null
                    editingQuickPreviewNotice = null
                    editingLocalPreviewFile = null
                }
            },
            quickPreviewNotice = editingQuickPreviewNotice,
            repoFullNameHint = selectedRepo?.fullName.orEmpty(),
            branchHint = selectedBranch,
            localPreviewFile = editingLocalPreviewFile,
            onCacheUpdated = { appViewModel.refreshPreviewCacheBytes(checkWarning = true) },
            onSaveBytes = { updatedBytes, msg ->
                isSavingEditor = true
                val encoded = Base64.encodeToString(updatedBytes, Base64.NO_WRAP)
                coroutineScope.launch {
                    toastController.showProgress("Menyimpan ${targetItem.name} ke GitHub...", 45)
                    selectedRepo?.let { r ->
                        repository.createOrUpdateFile(
                            owner = r.fullName.substringBefore('/'),
                            repo = r.name,
                            path = targetItem.path,
                            contentBase64 = encoded,
                            commitMessage = msg,
                            sha = targetItem.sha,
                            branch = selectedBranch
                        ).fold(
                            onSuccess = {
                                isSavingEditor = false
                                editingTarget = null
                                editingQuickPreviewNotice = null
                                editingLocalPreviewFile = null
                                toastController.showSuccess("File ${targetItem.name} berhasil disimpan!")
                                appViewModel.refreshCurrentExplorerFolder()
                            },
                            onFailure = { err ->
                                isSavingEditor = false
                                toastController.showError("Gagal menyimpan: ${err.localizedMessage}")
                            }
                        )
                    }
                }
            }
        )
    }

    // Large File (> 1 MB) 3-option handler
    val activeLargePair = largeFileCandidate
    if (activeLargePair != null) {
        val (lRepo, lItem) = activeLargePair
        val rawUrl = GitHubLinkBuilder.rawUrl(lRepo.fullName, selectedBranch, lItem.path, lItem.downloadUrl)
        val authHeader = repository.token.value?.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
        LargeFileChoiceDialog(
            fileName = lItem.name,
            fileSizeBytes = lItem.size,
            isDownloading = isDownloadingLargeRaw,
            progressPercent = largeRawPercent,
            downloadedBytes = largeRawDownloadedBytes,
            onQuickPreview500Kb = {
                isDownloadingLargeRaw = true
                largeRawPercent = 30
                coroutineScope.launch {
                    SmartCacheManager.fetchQuickPreviewBytes(rawUrl, authHeader).fold(
                        onSuccess = { previewBytes ->
                            isDownloadingLargeRaw = false
                            largeFileCandidate = null
                            editingLocalPreviewFile = null
                            editingQuickPreviewNotice = "Pratinjau Cepat 500 KB pertama (tanpa syntax highlight) — total file ${formatCacheBytesReadable(lItem.size)}"
                            editingTarget = lItem to previewBytes
                        },
                        onFailure = { err ->
                            isDownloadingLargeRaw = false
                            toastController.showError(err.localizedMessage ?: "Gagal memuat pratinjau cepat")
                        }
                    )
                }
            },
            onDownloadAndOpenRaw = {
                isDownloadingLargeRaw = true
                largeRawPercent = 0
                largeRawDownloadedBytes = 0L
                coroutineScope.launch {
                    val dir = SmartCacheManager.getSubDir(context, "raw_preview")
                    val safeName = lItem.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val cacheFile = File(dir, "${lRepo.name}_${safeName}")
                    SmartCacheManager.streamUrlToCacheFile(
                        url = rawUrl,
                        authHeader = authHeader,
                        targetFile = cacheFile,
                        expectedBytes = lItem.size,
                        onProgress = { dl, _, pct ->
                            largeRawDownloadedBytes = dl
                            largeRawPercent = pct
                        }
                    ).fold(
                        onSuccess = { file ->
                            isDownloadingLargeRaw = false
                            largeFileCandidate = null
                            appViewModel.refreshPreviewCacheBytes(checkWarning = true)
                            val ext = lItem.name.substringAfterLast('.', "").lowercase()
                            val isMediaOrZip = ext in setOf("zip", "apk", "jar", "png", "jpg", "jpeg", "webp", "gif", "bmp", "mp4", "mkv", "webm", "3gp", "mov", "avi")
                            val openBytes = if (isMediaOrZip) {
                                ByteArray(0)
                            } else {
                                runCatching {
                                    file.inputStream().use { inp ->
                                        val cap = minOf(file.length(), 1024L * 1024L).toInt()
                                        val buf = ByteArray(cap)
                                        val n = inp.read(buf)
                                        if (n > 0) buf.copyOf(n) else ByteArray(0)
                                    }
                                }.getOrDefault(ByteArray(0))
                            }
                            editingLocalPreviewFile = file
                            editingQuickPreviewNotice = if (!isMediaOrZip && file.length() > 1024L * 1024L) {
                                "Diunduh via Raw ke cache (${formatCacheBytesReadable(file.length())}) • menampilkan 1 MB pertama agar anti-lag."
                            } else null
                            editingTarget = lItem to openBytes
                        },
                        onFailure = { err ->
                            isDownloadingLargeRaw = false
                            toastController.showError(err.localizedMessage ?: "Gagal mengunduh via Raw")
                        }
                    )
                }
            },
            onDownloadToDeviceOrCancel = {
                isDownloadingLargeRaw = true
                largeRawPercent = 0
                largeRawDownloadedBytes = 0L
                coroutineScope.launch {
                    val dir = SmartCacheManager.getSubDir(context, "export_tmp")
                    val safeName = lItem.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val tempFile = File(dir, "${lRepo.name}_${safeName}")
                    SmartCacheManager.streamUrlToCacheFile(
                        url = rawUrl,
                        authHeader = authHeader,
                        targetFile = tempFile,
                        expectedBytes = lItem.size,
                        onProgress = { dl, _, pct ->
                            largeRawDownloadedBytes = dl
                            largeRawPercent = pct
                        }
                    ).fold(
                        onSuccess = { downloadedFile ->
                            isDownloadingLargeRaw = false
                            largeFileCandidate = null
                            saveWithStorage(
                                PendingStorageSaveRequest(
                                    sourceFile = downloadedFile,
                                    fileName = lItem.name,
                                    mimeType = dev.bagja.alisagit.util.PublicDownloadsHelper.guessMimeType(lItem.name),
                                    onSuccess = { dest ->
                                        toastController.showSuccess("Disimpan ke $dest!")
                                    },
                                    onError = { msg ->
                                        toastController.showInfo(msg)
                                    }
                                )
                            )
                        },
                        onFailure = { err ->
                            isDownloadingLargeRaw = false
                            toastController.showError(err.localizedMessage ?: "Gagal mengunduh file")
                        }
                    )
                }
            },
            onDismiss = {
                if (!isDownloadingLargeRaw) largeFileCandidate = null
            },
            configState = configState
        )
    }

    // Modal: Rename Item
    if (itemToRename != null) {
        val target = itemToRename!!
        AlertDialog(
            onDismissRequest = { itemToRename = null },
            title = { Text("Ubah Nama (Rename)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ubah nama ${target.name}:")
                    OutlinedTextField(
                        value = renameNewName,
                        onValueChange = { renameNewName = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ThinHighlightText("Sistem akan memindahkan blob dan menghapus path lama.")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newPath = if (currentPath.isEmpty()) renameNewName.trim() else "$currentPath/${renameNewName.trim()}"
                        itemToRename = null
                        coroutineScope.launch {
                            toastController.showProgress("Membaca ${target.name}...", 20)
                            appViewModel.updateExplorerOperationProgress(OperationProgressState(true, "Rename ${target.name}...", 20))
                            selectedRepo?.let { r ->
                                repository.getSingleFileContent(
                                    owner = r.fullName.substringBefore('/'),
                                    repo = r.name,
                                    path = target.path,
                                    branch = selectedBranch
                                ).fold(
                                    onSuccess = { fullItem ->
                                        toastController.showProgress("Menulis path baru $newPath...", 55)
                                        appViewModel.updateExplorerOperationProgress(OperationProgressState(true, "Menulis $newPath...", 55))
                                        repository.createOrUpdateFile(
                                            owner = r.fullName.substringBefore('/'),
                                            repo = r.name,
                                            path = newPath,
                                            contentBase64 = fullItem.content ?: "",
                                            commitMessage = "Rename ${target.path} to $newPath",
                                            branch = selectedBranch
                                        ).fold(
                                            onSuccess = {
                                                toastController.showProgress("Menghapus path lama...", 85)
                                                appViewModel.updateExplorerOperationProgress(OperationProgressState(true, "Menghapus path lama...", 85))
                                                repository.deleteFile(
                                                    owner = r.fullName.substringBefore('/'),
                                                    repo = r.name,
                                                    path = target.path,
                                                    sha = target.sha,
                                                    commitMessage = "Remove old path ${target.path}",
                                                    branch = selectedBranch
                                                )
                                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                                toastController.showSuccess("Item berhasil di-rename!")
                                                appViewModel.refreshCurrentExplorerFolder()
                                            },
                                            onFailure = { err ->
                                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                                toastController.showError("Gagal rename: ${err.localizedMessage}")
                                            }
                                        )
                                    },
                                    onFailure = { err ->
                                        appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                        toastController.showError("Gagal membaca file: ${err.localizedMessage}")
                                    }
                                )
                            }
                        }
                    },
                    enabled = renameNewName.isNotBlank() && renameNewName.trim() != target.name,
                    colors = palette.primaryButtonColors()
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { itemToRename = null },
                    colors = palette.outlinedActionColors(),
                    border = palette.outlinedActionBorder()
                ) {
                    Text("Batal")
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = palette.opaqueModalBg(0.97f)
        )
    }

    // Modal: Confirmation for Single File Delete
    if (itemToDelete != null) {
        val target = itemToDelete!!
        UniversalConfirmDialog(
            title = "Hapus File GitHub",
            message = "Apakah Anda yakin ingin menghapus \"${target.name}\" dari repositori?",
            confirmText = "Hapus",
            isDestructive = true,
            onConfirm = {
                coroutineScope.launch {
                    toastController.showProgress("Menghapus ${target.name}...", 45)
                    appViewModel.updateExplorerOperationProgress(OperationProgressState(true, "Menghapus ${target.name}...", 45))
                    selectedRepo?.let { r ->
                        repository.deleteFile(
                            owner = r.fullName.substringBefore('/'),
                            repo = r.name,
                            path = target.path,
                            sha = target.sha,
                            commitMessage = "Delete ${target.path} via AlisaGit",
                            branch = selectedBranch
                        ).fold(
                            onSuccess = {
                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                toastController.showSuccess("File ${target.name} berhasil dihapus!")
                                appViewModel.refreshCurrentExplorerFolder()
                            },
                            onFailure = { err ->
                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                toastController.showError("Gagal menghapus file: ${err.localizedMessage}")
                            }
                        )
                    }
                }
            },
            onDismiss = { itemToDelete = null }
        )
    }

    // Modal: Confirmation for Atomic Directory Delete
    if (dirToDelete != null) {
        val targetDir = dirToDelete!!
        UniversalConfirmDialog(
            title = "Hapus Folder Permanen (Atomic)?",
            message = "Seluruh isi folder \"${targetDir.path}\" dan semua sub-foldernya akan dihapus dalam 1 commit tunggal Git Data API.",
            confirmText = "Hapus Folder",
            isDestructive = true,
            onConfirm = {
                coroutineScope.launch {
                    toastController.showProgress("Menghapus folder ${targetDir.name}...", 10)
                    selectedRepo?.let { r ->
                        repository.deleteDirectory(
                            owner = r.fullName.substringBefore('/'),
                            repo = r.name,
                            branch = selectedBranch,
                            folderPath = targetDir.path,
                            onProgress = { s, p ->
                                toastController.showProgress(s, p, targetDir.path)
                                appViewModel.updateExplorerOperationProgress(
                                    OperationProgressState(p < 100, s, p, targetDir.path)
                                )
                            }
                        ).fold(
                            onSuccess = {
                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                toastController.showSuccess("Folder ${targetDir.name} dihapus dalam 1 commit!")
                                appViewModel.refreshCurrentExplorerFolder()
                            },
                            onFailure = { err ->
                                appViewModel.updateExplorerOperationProgress(OperationProgressState())
                                toastController.showError("Gagal menghapus folder: ${err.localizedMessage}")
                            }
                        )
                    }
                }
            },
            onDismiss = { dirToDelete = null }
        )
    }

    // Modal: Confirmation for Batch Delete
    if (showBatchDeleteConfirm) {
        UniversalConfirmDialog(
            title = "Hapus ${selectedItemPaths.size} Item Terpilih?",
            message = "Semua file yang dipilih akan dihapus secara berurutan langsung dari remote GitHub.",
            confirmText = "Hapus Semua",
            isDestructive = true,
            onConfirm = {
                val toDelete = selectedItemPaths.toList()
                selectedItemPaths.clear()
                isMultiSelectMode = false
                coroutineScope.launch {
                    selectedRepo?.let { r ->
                        var successCount = 0
                        val total = toDelete.size.coerceAtLeast(1)
                        val sourcePool = if (explorerState.currentTreeNodes.isNotEmpty()) {
                            RepoTreeUtils.collectRecursiveItemsUnderPrefix(explorerState.currentTreeNodes, currentPath)
                        } else {
                            contents
                        }
                        toDelete.forEachIndexed { idx, path ->
                            val item = sourcePool.find { it.path == path } ?: contents.find { it.path == path }
                            val pct = ProgressMath.fractionPercent(idx, total, 5, 95)
                            toastController.showProgress("Menghapus ${idx + 1}/$total...", pct, path)
                            appViewModel.updateExplorerOperationProgress(
                                OperationProgressState(true, "Menghapus ${idx + 1}/$total...", pct, path)
                            )
                            if (item != null) {
                                repository.deleteFile(
                                    owner = r.fullName.substringBefore('/'),
                                    repo = r.name,
                                    path = item.path,
                                    sha = item.sha,
                                    commitMessage = "Batch delete ${item.name}",
                                    branch = selectedBranch
                                )
                                successCount++
                            }
                        }
                        appViewModel.updateExplorerOperationProgress(OperationProgressState())
                        toastController.showSuccess("$successCount file berhasil dihapus!")
                        appViewModel.refreshCurrentExplorerFolder()
                    }
                }
            },
            onDismiss = { showBatchDeleteConfirm = false }
        )
    }

    // Dialog: Run Workflow (from Files tab shortcut, inline workflow row, or universal editor)
    if (showRunWorkflowDialog && selectedRepo != null) {
        RunWorkflowDialog(
            appViewModel = appViewModel,
            repo = selectedRepo,
            initialBranch = selectedBranch,
            preselectedWorkflowPath = runWorkflowTargetPath,
            onDismiss = {
                showRunWorkflowDialog = false
                runWorkflowTargetPath = null
            }
        )
    }
}
