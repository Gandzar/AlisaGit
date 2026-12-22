package dev.bagja.alisagit.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.*
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.database.WarehouseCategory
import dev.bagja.alisagit.data.database.WarehouseItem
import dev.bagja.alisagit.data.model.*
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.components.OperationProgressState
import dev.bagja.alisagit.ui.components.ProgressMath
import dev.bagja.alisagit.util.FastLogProcessor
import dev.bagja.alisagit.util.FolderSizeSummary
import dev.bagja.alisagit.util.IncomingShareBatchResult
import dev.bagja.alisagit.util.IncomingShareHelper
import dev.bagja.alisagit.util.IncrementalSyncOutcome
import dev.bagja.alisagit.util.IndexedLogDocument
import dev.bagja.alisagit.util.LogTxtDownloadScope
import dev.bagja.alisagit.util.CommitMessageAndBadgeHelper
import dev.bagja.alisagit.util.PublicDownloadsHelper
import dev.bagja.alisagit.util.QuickUploadQueueHelper
import dev.bagja.alisagit.util.RepoTreeUtils
import dev.bagja.alisagit.util.SmartCacheManager
import dev.bagja.alisagit.util.StagingOperationsHelper
import dev.bagja.alisagit.util.StagingTransformResult
import dev.bagja.alisagit.util.TokenAutoPingGuard
import dev.bagja.alisagit.util.UploadGarbageFilter
import dev.bagja.alisagit.util.ZipExtractor
import dev.bagja.alisagit.worker.UploadWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class ExplorerUiState(
    val repos: List<GitHubRepo> = emptyList(),
    val selectedRepo: GitHubRepo? = null,
    val selectedBranch: String = "main",
    val branches: List<GitHubBranch> = emptyList(),
    val currentPath: String = "",
    val folderCache: Map<String, List<RepoContentItem>> = emptyMap(),
    val branchTreeCache: Map<String, List<GitTreeNode>> = emptyMap(),
    val folderSizesCache: Map<String, Map<String, FolderSizeSummary>> = emptyMap(),
    val isLoading: Boolean = false,
    val isLoadingTreeIndex: Boolean = false,
    val operationProgress: OperationProgressState = OperationProgressState(),
    val hasLoadedRepos: Boolean = false
) {
    val activeCacheKey: String
        get() {
            val repoName = selectedRepo?.fullName ?: return ""
            return "$repoName@$selectedBranch:$currentPath"
        }

    val activeBranchKey: String
        get() {
            val repoName = selectedRepo?.fullName ?: return ""
            return "$repoName@$selectedBranch"
        }

    val currentContents: List<RepoContentItem>
        get() = folderCache[activeCacheKey] ?: emptyList()

    val currentTreeNodes: List<GitTreeNode>
        get() = branchTreeCache[activeBranchKey] ?: emptyList()

    val currentFolderSizes: Map<String, FolderSizeSummary>
        get() = folderSizesCache[activeBranchKey] ?: emptyMap()
}

data class UploaderUiState(
    val sourceModeName: String = "ARCHIVE",
    val archiveMode: UploadArchiveMode = UploadArchiveMode.ATOMIC_EXTRACT,
    val entries: List<FileEntry> = emptyList(),
    val archiveName: String? = null,
    val selectedFolderName: String? = null,
    val includeParentFolderInPath: Boolean = false,
    val totalStagedBytes: Long = 0L,
    val searchFilter: String = "",
    val isFilesExpanded: Boolean = true,
    val repoMode: String = "new",
    val repoName: String = "",
    val repoDescription: String = "",
    val isPrivate: Boolean = true,
    val branchName: String = "main",
    val commitMessage: String = "Initial commit via AlisaGit ⚡",
    val selectedExistingRepo: GitHubRepo? = null,
    val existingRepos: List<GitHubRepo> = emptyList(),
    val readmeChoice: String = "starter",
    val licenseChoice: String = "MIT",
    val gitignoreChoice: String = "Node",
    val removeGitFolders: Boolean = false,
    val splitParts: List<SplitBatchPart> = emptyList(),
    val assignedPartByPath: Map<String, Int> = emptyMap(),
    val isUploading: Boolean = false,
    val stageText: String = "",
    val progressPercent: Int = 0,
    val activeBatchWorkId: String? = null,
    val lastSuccessResult: CommitResult? = null
)

data class WorkflowsUiState(
    val repos: List<GitHubRepo> = emptyList(),
    val selectedRepo: GitHubRepo? = null,
    val selectedBranch: String = "main",
    val selectedTab: Int = 0, // 0: Releases, 1: Actions CI/CD, 2: Branches, 3: Secrets
    val releases: List<GitHubRelease> = emptyList(),
    val workflowRuns: List<WorkflowRun> = emptyList(),
    val branches: List<GitHubBranch> = emptyList(),
    val secrets: List<RepoSecretItem> = emptyList(),
    val isLoading: Boolean = false,
    val isAutoPolling: Boolean = false,
    val operationProgress: OperationProgressState = OperationProgressState(),
    val hasInitialized: Boolean = false,
    val syncStatusNote: String? = null
)

data class CiCdMonitorUiState(
    val repos: List<GitHubRepo> = emptyList(),
    val selectedRepo: GitHubRepo? = null,
    val runs: List<WorkflowRun> = emptyList(),
    val isLoadingRuns: Boolean = false,
    val isAutoPolling: Boolean = false,
    val hasInitialized: Boolean = false,
    val syncStatusNote: String? = null,
    val selectedRun: WorkflowRun? = null,
    val jobs: List<WorkflowJob> = emptyList(),
    val selectedJobId: Long? = null,
    val rawJobLog: String = "",
    val indexedJobLog: IndexedLogDocument = IndexedLogDocument(),
    val isIndexingJobLog: Boolean = false,
    val isLoadingJobs: Boolean = false,
    val isLoadingJobLog: Boolean = false,
    val artifacts: List<WorkflowArtifact> = emptyList(),
    val activeArtifactId: Long? = null,
    val activeRawZipArtifactId: Long? = null,
    val extractedArtifactFiles: List<ExtractedArtifactFile> = emptyList(),
    val extractedFromArtifactName: String? = null,
    val cancellingRunId: Long? = null,
    val rerunningRunId: Long? = null,
    val operationProgress: OperationProgressState = OperationProgressState()
)

data class DashboardUiState(
    val repos: List<GitHubRepo> = emptyList(),
    val isLoading: Boolean = false,
    val operationProgress: OperationProgressState = OperationProgressState(),
    val hasInitialized: Boolean = false,
    val syncStatusNote: String? = null
)

data class RepoSyncSummary(
    val totalCount: Int = 0,
    val newRepoNames: List<String> = emptyList(),
    val previousCount: Int = 0,
    val syncOutcome: IncrementalSyncOutcome = IncrementalSyncOutcome.FULL_LOADED,
    val fetchedCount: Int = 0,
    val updatedCount: Int = 0
) {
    fun buildToastMessage(defaultPrefix: String = "Daftar repositori diperbarui"): String {
        return when {
            newRepoNames.isNotEmpty() -> {
                val preview = newRepoNames.take(3).joinToString(", ")
                val extra = if (newRepoNames.size > 3) " +${newRepoNames.size - 3} lainnya" else ""
                "✨ ${newRepoNames.size} repo baru terdeteksi: $preview$extra"
            }
            syncOutcome == IncrementalSyncOutcome.NOT_MODIFIED_304 ->
                "✓ Tersinkron ($totalCount repo · 304 Tidak ada perubahan)"
            syncOutcome == IncrementalSyncOutcome.DELTA_MERGED ->
                "⚡ Delta refresh: $fetchedCount dicek ($updatedCount diperbarui) · total $totalCount repo"
            else ->
                "$defaultPrefix ($totalCount repo, belum ada repo baru)"
        }
    }
}

data class PendingZipIntakeItem(
    val id: String = UUID.randomUUID().toString(),
    val tempCachePath: String,
    val displayName: String,
    val sizeBytes: Long,
    val sourceLabel: String,
    val sourceModeName: String = "ARCHIVE",
    val isQuickUpload: Boolean = false
)

data class QuickUploadUiState(
    val entries: List<FileEntry> = emptyList(),
    val selectedLegacyStagingPaths: Set<String> = emptySet(),
    val label: String? = null
) {
    val isActive: Boolean get() = entries.isNotEmpty()
    val totalBytes: Long get() = entries.sumOf { it.size }
    val selectedQuickEntries: List<FileEntry> get() = entries.filter { it.isSelected }
}

data class PendingImportConflictBatch(
    val entries: List<FileEntry>,
    val archiveName: String?,
    val folderName: String?,
    val sourceModeName: String?,
    val conflictingPaths: List<String>
)

class AppStateViewModel(application: Application) : AndroidViewModel(application) {

    val repository = GitHubRepository(application.applicationContext)
    private val workManager = WorkManager.getInstance(application.applicationContext)

    private val _dashboardState = MutableStateFlow(DashboardUiState())
    val dashboardState: StateFlow<DashboardUiState> = _dashboardState.asStateFlow()

    private val _explorerState = MutableStateFlow(ExplorerUiState())
    val explorerState: StateFlow<ExplorerUiState> = _explorerState.asStateFlow()

    private val _uploaderState = MutableStateFlow(UploaderUiState())
    val uploaderState: StateFlow<UploaderUiState> = _uploaderState.asStateFlow()

    private val _workflowsState = MutableStateFlow(WorkflowsUiState())
    val workflowsState: StateFlow<WorkflowsUiState> = _workflowsState.asStateFlow()

    private val _cicdState = MutableStateFlow(CiCdMonitorUiState())
    val cicdState: StateFlow<CiCdMonitorUiState> = _cicdState.asStateFlow()

    private val _isRefreshingRepos = MutableStateFlow(false)
    val isRefreshingRepos: StateFlow<Boolean> = _isRefreshingRepos.asStateFlow()

    private val _activeGlobalRepo = MutableStateFlow<GitHubRepo?>(null)
    val activeGlobalRepo: StateFlow<GitHubRepo?> = _activeGlobalRepo.asStateFlow()

    private val _pendingZipQueue = MutableStateFlow<List<PendingZipIntakeItem>>(emptyList())
    val pendingZipQueue: StateFlow<List<PendingZipIntakeItem>> = _pendingZipQueue.asStateFlow()

    private val _pendingConflictBatch = MutableStateFlow<PendingImportConflictBatch?>(null)
    val pendingConflictBatch: StateFlow<PendingImportConflictBatch?> = _pendingConflictBatch.asStateFlow()

    private val _intakeProgress = MutableStateFlow(OperationProgressState())
    val intakeProgress: StateFlow<OperationProgressState> = _intakeProgress.asStateFlow()

    private val _quickUploadState = MutableStateFlow(QuickUploadUiState())
    val quickUploadState: StateFlow<QuickUploadUiState> = _quickUploadState.asStateFlow()

    private var lastRepoListAutoRefreshAt = 0L
    private val lastScreenAutoRefreshAt = ConcurrentHashMap<String, Long>()
    private var commitMessageRotationIndex = 0

    val downloads: StateFlow<List<DownloadRecord>> = repository.dbHelper.downloads
    val repoUpstreams: StateFlow<List<RepoUpstreamEntity>> = repository.dbHelper.repoUpstreams
    val warehouseItems: StateFlow<List<WarehouseItem>> = repository.dbHelper.warehouseItems

    private val _previewCacheBytes = MutableStateFlow(0L)
    val previewCacheBytes: StateFlow<Long> = _previewCacheBytes.asStateFlow()

    private val _tokenExpiredNotice = MutableStateFlow(false)
    val tokenExpiredNotice: StateFlow<Boolean> = _tokenExpiredNotice.asStateFlow()

    private val _showCacheWarningDialog = MutableStateFlow(false)
    val showCacheWarningDialog: StateFlow<Boolean> = _showCacheWarningDialog.asStateFlow()

    private var pollingJob: Job? = null
    private var cicdPollingJob: Job? = null

    init {
        // Sync staged files from shared SQLite Single Source of Truth
        viewModelScope.launch {
            repository.dbHelper.stagedFiles.collect { dbEntries ->
                _uploaderState.update { st ->
                    if (st.entries == dbEntries) {
                        st
                    } else {
                        val validPaths = dbEntries.associateBy { it.path }
                        val nextMap = st.assignedPartByPath.filterKeys { validPaths[it]?.isSelected == true }
                        st.copy(
                            entries = dbEntries,
                            totalStagedBytes = dbEntries.sumOf { it.size },
                            assignedPartByPath = nextMap
                        )
                    }
                }
                val validLegacyPaths = dbEntries.map { it.path }.toSet()
                _quickUploadState.update { qs ->
                    val trimmed = qs.selectedLegacyStagingPaths.filter { it in validLegacyPaths }.toSet()
                    if (trimmed == qs.selectedLegacyStagingPaths) qs else qs.copy(selectedLegacyStagingPaths = trimmed)
                }
            }
        }

        // Automatically clear explorer cache & reload workspace whenever account/login/logout/demo switches
        viewModelScope.launch {
            repository.authRevision.drop(1).collect {
                _activeGlobalRepo.value = null
                lastRepoListAutoRefreshAt = 0L
                lastScreenAutoRefreshAt.clear()
                _explorerState.value = ExplorerUiState()
                _dashboardState.value = DashboardUiState()
                _workflowsState.value = WorkflowsUiState()
                _cicdState.value = CiCdMonitorUiState()
                _uploaderState.update { it.copy(existingRepos = emptyList(), selectedExistingRepo = null) }
                refreshExplorerRepos(resetPath = true)
            }
        }
    }

    private fun resolvePreferredRepo(
        list: List<GitHubRepo>,
        currentFallback: GitHubRepo? = null
    ): GitHubRepo? {
        if (list.isEmpty()) return null
        val cfg = repository.dbHelper.configState.value
        val candidateName = when {
            cfg.enableGlobalRepoSync && _activeGlobalRepo.value != null ->
                _activeGlobalRepo.value?.fullName
            currentFallback != null ->
                currentFallback.fullName
            cfg.enableRememberLastRepo && cfg.lastSelectedRepoFullName.isNotBlank() ->
                cfg.lastSelectedRepoFullName
            else -> null
        }
        val matched = candidateName?.let { name -> list.find { it.fullName == name } }
            ?: currentFallback?.let { sel -> list.find { it.fullName == sel.fullName } }
            ?: if (cfg.enableRememberLastRepo && cfg.lastSelectedRepoFullName.isNotBlank()) {
                list.find { it.fullName == cfg.lastSelectedRepoFullName }
            } else {
                null
            }
        val resolved = matched ?: list.firstOrNull()
        if (resolved != null && (_activeGlobalRepo.value == null || _activeGlobalRepo.value?.fullName == resolved.fullName)) {
            _activeGlobalRepo.value = resolved
        }
        return resolved
    }

    fun selectRepositoryGlobally(repo: GitHubRepo, source: String) {
        val cfg = repository.dbHelper.configState.value
        _activeGlobalRepo.value = repo
        val sharedRepos = _dashboardState.value.repos

        if (cfg.enableRememberLastRepo && cfg.lastSelectedRepoFullName != repo.fullName) {
            viewModelScope.launch {
                val latest = repository.dbHelper.configState.value
                if (latest.enableRememberLastRepo && latest.lastSelectedRepoFullName != repo.fullName) {
                    repository.dbHelper.saveConfig(latest.copy(lastSelectedRepoFullName = repo.fullName))
                }
            }
        }

        val syncAll = cfg.enableGlobalRepoSync
        val shouldRefresh = cfg.enableAutoRefreshOnRepoSelect

        if (syncAll || source == "explorer") {
            val prevExplorerRepo = _explorerState.value.selectedRepo
            val changed = prevExplorerRepo?.fullName != repo.fullName
            _explorerState.update { st ->
                val ensuredRepos = if (st.repos.isEmpty()) sharedRepos else st.repos
                st.copy(
                    repos = ensuredRepos,
                    selectedRepo = repo,
                    selectedBranch = if (changed) repo.defaultBranch else st.selectedBranch.ifBlank { repo.defaultBranch },
                    branches = if (changed) emptyList() else st.branches,
                    currentPath = if (changed) "" else st.currentPath
                )
            }
            if (shouldRefresh || source == "explorer") {
                val branchToLoad = if (changed) repo.defaultBranch else _explorerState.value.selectedBranch.ifBlank { repo.defaultBranch }
                val pathToLoad = if (changed) "" else _explorerState.value.currentPath
                loadExplorerBranches(repo)
                fetchExplorerDirectory(
                    repo = repo,
                    branch = branchToLoad,
                    path = pathToLoad,
                    forceNetwork = shouldRefresh || changed,
                    forceTreeRefresh = shouldRefresh || changed,
                    onDone = {}
                )
            }
        }

        if (syncAll || source == "uploader") {
            _uploaderState.update { st ->
                val prevSelected = st.selectedExistingRepo
                val ensuredRepos = if (st.existingRepos.isEmpty()) sharedRepos else st.existingRepos
                val updatedParts = st.splitParts.map { part ->
                    if (part.selectedExistingRepo == null || part.selectedExistingRepo.fullName == prevSelected?.fullName) {
                        part.copy(selectedExistingRepo = repo, branchName = repo.defaultBranch)
                    } else {
                        part
                    }
                }
                val nextRepoMode = if (syncAll && cfg.syncUploaderToExistingMode) "existing" else st.repoMode
                st.copy(
                    existingRepos = ensuredRepos,
                    selectedExistingRepo = repo,
                    branchName = repo.defaultBranch,
                    repoMode = nextRepoMode,
                    splitParts = updatedParts
                )
            }
        }

        if (syncAll || source == "workflows") {
            val changed = _workflowsState.value.selectedRepo?.fullName != repo.fullName
            _workflowsState.update { st ->
                val ensuredRepos = if (st.repos.isEmpty()) sharedRepos else st.repos
                st.copy(
                    repos = ensuredRepos,
                    selectedRepo = repo,
                    selectedBranch = if (changed) repo.defaultBranch else st.selectedBranch.ifBlank { repo.defaultBranch },
                    releases = if (changed) emptyList() else st.releases,
                    workflowRuns = if (changed) emptyList() else st.workflowRuns,
                    branches = if (changed) emptyList() else st.branches,
                    secrets = if (changed) emptyList() else st.secrets
                )
            }
            if (shouldRefresh || source == "workflows") {
                refreshActiveWorkflowTab()
            }
        }

        if (syncAll || source == "cicd") {
            val changed = _cicdState.value.selectedRepo?.fullName != repo.fullName
            _cicdState.update { st ->
                val ensuredRepos = if (st.repos.isEmpty()) sharedRepos else st.repos
                st.copy(
                    repos = ensuredRepos,
                    selectedRepo = repo,
                    runs = if (changed) emptyList() else st.runs,
                    selectedRun = if (changed) null else st.selectedRun,
                    jobs = if (changed) emptyList() else st.jobs,
                    rawJobLog = if (changed) "" else st.rawJobLog,
                    artifacts = if (changed) emptyList() else st.artifacts,
                    extractedArtifactFiles = if (changed) emptyList() else st.extractedArtifactFiles
                )
            }
            if (shouldRefresh || source == "cicd") {
                refreshCiCdRuns()
            }
        }
    }

    fun syncCurrentGlobalRepoAcrossAllTabs() {
        val candidate = _activeGlobalRepo.value
            ?: _explorerState.value.selectedRepo
            ?: _uploaderState.value.selectedExistingRepo
            ?: _workflowsState.value.selectedRepo
            ?: _cicdState.value.selectedRepo
            ?: _dashboardState.value.repos.firstOrNull()
        if (candidate != null) {
            selectRepositoryGlobally(candidate, source = "sync_all")
        }
    }

    fun updateRepoSyncPreferences(transform: (AppConfigEntity) -> AppConfigEntity) {
        viewModelScope.launch {
            val prev = repository.dbHelper.configState.value
            val next = transform(prev)
            repository.dbHelper.saveConfig(next)
            if (!prev.enableGlobalRepoSync && next.enableGlobalRepoSync) {
                syncCurrentGlobalRepoAcrossAllTabs()
            }
        }
    }

    fun refreshRepoPickerIfAllowed(
        force: Boolean = false,
        onDone: (RepoSyncSummary?, String?) -> Unit = { _, _ -> }
    ) {
        val cfg = repository.dbHelper.configState.value
        if (!force && !cfg.enableAutoRefreshOnPickerOpen) return
        if (_isRefreshingRepos.value) return
        val now = System.currentTimeMillis()
        val cooldownMs = cfg.repoAutoRefreshCooldownSec.coerceIn(0, 120) * 1000L
        if (!force && (now - lastRepoListAutoRefreshAt) < cooldownMs) return
        lastRepoListAutoRefreshAt = now
        rescanAllRepositoriesWithSummary(onDone = onDone)
    }

    fun onWorkspaceScreenEntered(route: String) {
        val cfg = repository.dbHelper.configState.value
        val now = System.currentTimeMillis()
        val cooldownMs = cfg.repoAutoRefreshCooldownSec.coerceIn(0, 120) * 1000L
        val lastHit = lastScreenAutoRefreshAt[route] ?: 0L
        val allowTabAutoRefresh = cfg.enableAutoRefreshOnTabSwitch && (now - lastHit) >= cooldownMs

        when (route) {
            "dashboard" -> {
                if (!_dashboardState.value.hasInitialized) {
                    lastScreenAutoRefreshAt[route] = now
                    refreshDashboard()
                } else if (allowTabAutoRefresh && !_dashboardState.value.isLoading) {
                    lastScreenAutoRefreshAt[route] = now
                    refreshDashboard()
                }
            }
            "repo_explorer" -> {
                if (!_explorerState.value.hasLoadedRepos) {
                    lastScreenAutoRefreshAt[route] = now
                    refreshExplorerRepos(resetPath = false)
                } else if (allowTabAutoRefresh && !_explorerState.value.isLoading) {
                    lastScreenAutoRefreshAt[route] = now
                    refreshCurrentExplorerFolder(forceTreeRefresh = false)
                }
            }
            "upload" -> {
                if (_uploaderState.value.existingRepos.isEmpty()) {
                    lastScreenAutoRefreshAt[route] = now
                    refreshUploaderRepos()
                } else if (allowTabAutoRefresh && !_isRefreshingRepos.value) {
                    lastScreenAutoRefreshAt[route] = now
                    refreshUploaderRepos()
                }
            }
            "workflow_release" -> {
                if (!_workflowsState.value.hasInitialized) {
                    lastScreenAutoRefreshAt[route] = now
                    refreshWorkflowRepos()
                } else if (allowTabAutoRefresh && !_workflowsState.value.isLoading) {
                    lastScreenAutoRefreshAt[route] = now
                    refreshActiveWorkflowTab()
                }
            }
            "cicd_monitor" -> {
                if (!_cicdState.value.hasInitialized) {
                    lastScreenAutoRefreshAt[route] = now
                    refreshCiCdRepos()
                } else if (allowTabAutoRefresh && !_cicdState.value.isLoadingRuns) {
                    lastScreenAutoRefreshAt[route] = now
                    refreshCiCdRuns()
                }
            }
            "downloads" -> {
                lastScreenAutoRefreshAt[route] = now
                refreshDownloads()
            }
        }
    }

    fun reloadStagedFilesFromDb() {
        repository.dbHelper.refreshStagedFilesSynchronously()
    }

    fun clearPendingConflictBatch() {
        _pendingConflictBatch.value = null
    }

    fun stageIncomingEntriesWithConflictCheck(
        incoming: List<FileEntry>,
        archiveLabel: String?,
        folderLabel: String?,
        sourceModeName: String?,
        onMerged: (addedCount: Int, replacedCount: Int, totalCount: Int) -> Unit = { _, _, _ -> },
        onConflictQueued: (PendingImportConflictBatch) -> Unit = {}
    ) {
        if (incoming.isEmpty()) return
        val existingPaths = _uploaderState.value.entries.map { it.path }.toSet()
        val conflicts = incoming.map { it.path }.filter { existingPaths.contains(it) }
        if (conflicts.isNotEmpty()) {
            val batch = PendingImportConflictBatch(
                entries = incoming,
                archiveName = archiveLabel,
                folderName = folderLabel,
                sourceModeName = sourceModeName,
                conflictingPaths = conflicts
            )
            _pendingConflictBatch.value = batch
            onConflictQueued(batch)
        } else {
            val (added, replaced) = applyStagedEntriesMerge(
                incoming = incoming,
                replaceConflicts = false,
                archiveName = archiveLabel,
                folderName = folderLabel,
                sourceModeName = sourceModeName
            )
            onMerged(added, replaced, _uploaderState.value.entries.size)
        }
    }

    fun enqueueIncomingSharedUris(
        uris: List<Uri>,
        sourceLabel: String = "Quick Upload Share",
        onProgress: (String, Int, String?) -> Unit = { _, _, _ -> },
        onComplete: (IncomingShareBatchResult) -> Unit = {},
        onZipAwaitingChoice: (Int) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (uris.isEmpty()) {
            onError("Tidak ada berkas yang dipilih untuk dibagikan.")
            return
        }
        viewModelScope.launch {
            try {
                val initMsg = "Menyiapkan antrean Quick Upload AlisaGit..."
                _intakeProgress.value = OperationProgressState(true, initMsg, 4, "${uris.size} berkas")
                onProgress(initMsg, 4, "${uris.size} berkas")

                val ctx = getApplication<Application>().applicationContext
                val stagingDir = File(repository.getIntakeStagingDir(), "share_${System.currentTimeMillis()}")
                val zipCacheDir = File(repository.getIntakeStagingDir(), "zip_pending_cache")

                val splitResult = withContext(Dispatchers.IO) {
                    IncomingShareHelper.splitAndCacheIncomingUris(
                        context = ctx,
                        uris = uris,
                        stagingDir = stagingDir,
                        zipCacheDir = zipCacheDir,
                        onProgress = { pct, currentName, processed, total ->
                            val lbl = "Menyalin ($processed/$total): $currentName"
                            _intakeProgress.value = OperationProgressState(true, lbl, pct, currentName)
                            onProgress(lbl, pct, currentName)
                        }
                    )
                }

                if (splitResult.nonZipEntries.isEmpty() && splitResult.pendingZipFiles.isEmpty()) {
                    _intakeProgress.value = OperationProgressState()
                    onError("Tidak ada berkas yang dapat dibaca dari aplikasi pengirim.")
                    return@launch
                }

                // 1. Simpan berkas non-ZIP ke antrean Quick Upload terpisah (jangan campur dengan staging lama!)
                if (splitResult.nonZipEntries.isNotEmpty()) {
                    val label = if (splitResult.nonZipEntries.size == 1) {
                        splitResult.nonZipEntries.first().path
                    } else {
                        "Quick Upload (${splitResult.nonZipEntries.size} file)"
                    }
                    appendQuickUploadEntries(
                        incoming = splitResult.nonZipEntries,
                        label = label
                    )
                    if (splitResult.pendingZipFiles.isEmpty()) {
                        onComplete(
                            IncomingShareBatchResult(
                                entries = splitResult.nonZipEntries,
                                totalBytes = splitResult.nonZipEntries.sumOf { it.size },
                                skippedNames = splitResult.skippedNames
                            )
                        )
                    }
                }

                // 2. Tangani file .zip dengan perilaku konfirmasi yang sama, tetapi ditandai isQuickUpload = true
                if (splitResult.pendingZipFiles.isNotEmpty()) {
                    val cfg = repository.dbHelper.configState.value
                    val queuedZips = splitResult.pendingZipFiles.map { pending ->
                        PendingZipIntakeItem(
                            tempCachePath = pending.tempCacheFile.absolutePath,
                            displayName = pending.displayName,
                            sizeBytes = pending.sizeBytes,
                            sourceLabel = sourceLabel,
                            sourceModeName = "ARCHIVE",
                            isQuickUpload = true
                        )
                    }

                    if (cfg.confirmZipArchiveChoice) {
                        _intakeProgress.value = OperationProgressState()
                        _pendingZipQueue.update { it + queuedZips }
                        onZipAwaitingChoice(queuedZips.size)
                    } else {
                        val processedEntries = processCachedZipItems(
                            items = queuedZips,
                            extractZip = cfg.defaultExtractZipWhenPromptOff,
                            removeGit = _uploaderState.value.removeGitFolders,
                            smartGitignore = cfg.enableSmartGitignore,
                            onProgress = onProgress
                        )
                        val zipLabel = if (queuedZips.size == 1) queuedZips.first().displayName else "${queuedZips.size} arsip ZIP"
                        appendQuickUploadEntries(
                            incoming = processedEntries,
                            label = zipLabel
                        )
                        _intakeProgress.value = OperationProgressState()
                        onComplete(
                            IncomingShareBatchResult(
                                entries = splitResult.nonZipEntries + processedEntries,
                                totalBytes = splitResult.totalBytes,
                                skippedNames = splitResult.skippedNames
                            )
                        )
                    }
                } else {
                    _intakeProgress.value = OperationProgressState()
                }
            } catch (e: Exception) {
                _intakeProgress.value = OperationProgressState()
                onError(e.localizedMessage ?: "Gagal memproses berkas kiriman.")
            }
        }
    }

    fun preparePickedFileWithZipChoice(
        uri: Uri,
        displayName: String,
        mimeType: String? = null,
        sourceLabel: String = "File Picker",
        onProgress: (String, Int, String?) -> Unit = { _, _, _ -> },
        onCompleteNonZipOrAuto: (addedCount: Int, replacedCount: Int, archiveLabel: String, hasConflict: Boolean) -> Unit = { _, _, _, _ -> },
        onZipAwaitingChoice: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                val cfg = repository.dbHelper.configState.value
                val isZip = StagingOperationsHelper.isZipArchive(displayName, mimeType)
                val msg = if (isZip) "Menyiapkan arsip $displayName..." else "Streaming berkas $displayName..."
                _intakeProgress.value = OperationProgressState(true, msg, 3, displayName)
                onProgress(msg, 3, displayName)

                val ctx = getApplication<Application>().applicationContext
                val stagingDir = File(repository.getIntakeStagingDir(), "imp_${System.currentTimeMillis()}")
                val zipCacheDir = File(repository.getIntakeStagingDir(), "zip_pending_cache")

                val splitResult = withContext(Dispatchers.IO) {
                    IncomingShareHelper.splitAndCacheIncomingUris(
                        context = ctx,
                        uris = listOf(uri),
                        stagingDir = stagingDir,
                        zipCacheDir = zipCacheDir,
                        onProgress = { pct, currentName, _, _ ->
                            val lbl = if (isZip) "Menyiapkan $currentName..." else "Streaming $currentName..."
                            _intakeProgress.value = OperationProgressState(true, lbl, pct, currentName)
                            onProgress(lbl, pct, currentName)
                        }
                    )
                }

                if (splitResult.pendingZipFiles.isNotEmpty()) {
                    val zipItem = splitResult.pendingZipFiles.first().let { pending ->
                        PendingZipIntakeItem(
                            tempCachePath = pending.tempCacheFile.absolutePath,
                            displayName = pending.displayName,
                            sizeBytes = pending.sizeBytes,
                            sourceLabel = sourceLabel,
                            sourceModeName = "ARCHIVE"
                        )
                    }
                    if (cfg.confirmZipArchiveChoice) {
                        _intakeProgress.value = OperationProgressState()
                        _pendingZipQueue.update { it + zipItem }
                        onZipAwaitingChoice()
                    } else {
                        val loaded = processCachedZipItems(
                            items = listOf(zipItem),
                            extractZip = cfg.defaultExtractZipWhenPromptOff,
                            removeGit = _uploaderState.value.removeGitFolders,
                            smartGitignore = cfg.enableSmartGitignore,
                            onProgress = onProgress
                        )
                        _intakeProgress.value = OperationProgressState()
                        var conflicted = false
                        var addedOut = 0
                        var replacedOut = 0
                        stageIncomingEntriesWithConflictCheck(
                            incoming = loaded,
                            archiveLabel = displayName,
                            folderLabel = null,
                            sourceModeName = "ARCHIVE",
                            onMerged = { a, r, _ -> addedOut = a; replacedOut = r },
                            onConflictQueued = { conflicted = true }
                        )
                        onCompleteNonZipOrAuto(addedOut, replacedOut, displayName, conflicted)
                    }
                } else if (splitResult.nonZipEntries.isNotEmpty()) {
                    _intakeProgress.value = OperationProgressState()
                    var conflicted = false
                    var addedOut = 0
                    var replacedOut = 0
                    stageIncomingEntriesWithConflictCheck(
                        incoming = splitResult.nonZipEntries,
                        archiveLabel = displayName,
                        folderLabel = null,
                        sourceModeName = "ARCHIVE",
                        onMerged = { a, r, _ -> addedOut = a; replacedOut = r },
                        onConflictQueued = { conflicted = true }
                    )
                    onCompleteNonZipOrAuto(addedOut, replacedOut, displayName, conflicted)
                } else {
                    _intakeProgress.value = OperationProgressState()
                    onError("Tidak dapat membaca berkas '$displayName'.")
                }
            } catch (e: Exception) {
                _intakeProgress.value = OperationProgressState()
                onError(e.localizedMessage ?: "Gagal memuat berkas")
            }
        }
    }

    fun prepareUrlLinkWithZipChoice(
        url: String,
        onProgress: (String, Int, String?) -> Unit = { _, _, _ -> },
        onCompleteNonZipOrAuto: (addedCount: Int, archiveLabel: String, hasConflict: Boolean) -> Unit = { _, _, _ -> },
        onZipAwaitingChoice: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) {
            onError("URL arsip tidak boleh kosong.")
            return
        }
        viewModelScope.launch {
            try {
                val cfg = repository.dbHelper.configState.value
                val fileName = cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "archive.zip" }
                _intakeProgress.value = OperationProgressState(true, "Menghubungi URL...", 4, fileName)
                onProgress("Menghubungi URL...", 4, fileName)

                val zipCacheDir = File(repository.getIntakeStagingDir(), "zip_pending_cache").apply { mkdirs() }
                val cacheFile = File(zipCacheDir, "url_${System.currentTimeMillis()}_$fileName")

                val copiedBytes = withContext(Dispatchers.IO) {
                    val conn = java.net.URL(cleanUrl).openConnection()
                    conn.connectTimeout = 15000
                    conn.readTimeout = 30000
                    val contentLen = conn.contentLengthLong
                    var totalRead = 0L
                    conn.getInputStream().use { input ->
                        FileOutputStream(cacheFile).use { fos ->
                            val buf = ByteArray(16 * 1024)
                            var n: Int
                            while (input.read(buf).also { n = it } != -1) {
                                totalRead += n
                                if (totalRead > ZipExtractor.MAX_FILE_BYTES) {
                                    cacheFile.delete()
                                    throw IllegalStateException("File dari URL melebihi batas 100 MB.")
                                }
                                fos.write(buf, 0, n)
                                val pct = ProgressMath.streamDownloadPercent(totalRead, contentLen, 6, 96)
                                val lbl = "Mengunduh $fileName (${ZipExtractor.formatSize(totalRead)})"
                                _intakeProgress.value = OperationProgressState(true, lbl, pct, fileName)
                                onProgress(lbl, pct, fileName)
                            }
                        }
                    }
                    totalRead
                }

                val isZip = StagingOperationsHelper.isZipArchive(fileName, null) || fileName.endsWith(".zip", ignoreCase = true)
                if (isZip && cfg.confirmZipArchiveChoice) {
                    _intakeProgress.value = OperationProgressState()
                    _pendingZipQueue.update {
                        it + PendingZipIntakeItem(
                            tempCachePath = cacheFile.absolutePath,
                            displayName = fileName,
                            sizeBytes = copiedBytes,
                            sourceLabel = "Link URL",
                            sourceModeName = "LINK"
                        )
                    }
                    onZipAwaitingChoice()
                } else {
                    val extractZip = if (isZip) cfg.defaultExtractZipWhenPromptOff else false
                    val zipItem = PendingZipIntakeItem(
                        tempCachePath = cacheFile.absolutePath,
                        displayName = fileName,
                        sizeBytes = copiedBytes,
                        sourceLabel = "Link URL",
                        sourceModeName = "LINK"
                    )
                    val loaded = processCachedZipItems(
                        items = listOf(zipItem),
                        extractZip = extractZip,
                        removeGit = _uploaderState.value.removeGitFolders,
                        smartGitignore = cfg.enableSmartGitignore,
                        onProgress = onProgress
                    )
                    _intakeProgress.value = OperationProgressState()
                    var conflicted = false
                    var addedOut = 0
                    stageIncomingEntriesWithConflictCheck(
                        incoming = loaded,
                        archiveLabel = fileName,
                        folderLabel = null,
                        sourceModeName = "LINK",
                        onMerged = { a, _, _ -> addedOut = a },
                        onConflictQueued = { conflicted = true }
                    )
                    onCompleteNonZipOrAuto(addedOut, fileName, conflicted)
                }
            } catch (e: Exception) {
                _intakeProgress.value = OperationProgressState()
                onError(e.localizedMessage ?: "Gagal mengunduh dari URL")
            }
        }
    }

    fun resolvePendingZipChoice(
        extractZip: Boolean,
        applyToAll: Boolean = false,
        smartGitignoreOverride: Boolean? = null,
        onProgress: (String, Int, String?) -> Unit = { _, _, _ -> },
        onDone: (processedEntries: List<FileEntry>, modeLabel: String, hasConflict: Boolean) -> Unit = { _, _, _ -> },
        onError: (String) -> Unit = {}
    ) {
        val currentQueue = _pendingZipQueue.value
        if (currentQueue.isEmpty()) return

        val toProcess = if (applyToAll) currentQueue else listOf(currentQueue.first())
        val remaining = if (applyToAll) emptyList() else currentQueue.drop(1)
        _pendingZipQueue.value = remaining

        viewModelScope.launch {
            try {
                val cfg = repository.dbHelper.configState.value
                val smartIgnore = smartGitignoreOverride ?: cfg.enableSmartGitignore
                val (quickItems, regularItems) = toProcess.partition { it.isQuickUpload }
                val archiveMode = if (extractZip) UploadArchiveMode.ATOMIC_EXTRACT else UploadArchiveMode.RAW_ZIP
                _uploaderState.update { it.copy(archiveMode = archiveMode) }

                val allLoaded = mutableListOf<FileEntry>()
                var conflicted = false

                if (quickItems.isNotEmpty()) {
                    val quickLoaded = processCachedZipItems(
                        items = quickItems,
                        extractZip = extractZip,
                        removeGit = _uploaderState.value.removeGitFolders,
                        smartGitignore = smartIgnore,
                        onProgress = onProgress
                    )
                    val quickLabel = if (quickItems.size == 1) quickItems.first().displayName else "${quickItems.size} arsip ZIP"
                    appendQuickUploadEntries(incoming = quickLoaded, label = quickLabel)
                    allLoaded += quickLoaded
                }

                if (regularItems.isNotEmpty()) {
                    val regularLoaded = processCachedZipItems(
                        items = regularItems,
                        extractZip = extractZip,
                        removeGit = _uploaderState.value.removeGitFolders,
                        smartGitignore = smartIgnore,
                        onProgress = onProgress
                    )
                    val label = if (regularItems.size == 1) regularItems.first().displayName else "${regularItems.size} arsip ZIP"
                    val srcMode = regularItems.first().sourceModeName
                    stageIncomingEntriesWithConflictCheck(
                        incoming = regularLoaded,
                        archiveLabel = label,
                        folderLabel = null,
                        sourceModeName = srcMode,
                        onConflictQueued = { conflicted = true }
                    )
                    allLoaded += regularLoaded
                }

                _intakeProgress.value = OperationProgressState()
                val modeLabel = if (extractZip) "Diekstrak (${allLoaded.size} berkas)" else "ZIP Utuh (${toProcess.size} berkas)"
                onDone(allLoaded, modeLabel, conflicted)
            } catch (e: Exception) {
                _intakeProgress.value = OperationProgressState()
                onError(e.localizedMessage ?: "Gagal memproses arsip ZIP")
            }
        }
    }

    fun cancelPendingZipChoice(cancelAll: Boolean = false) {
        val currentQueue = _pendingZipQueue.value
        if (currentQueue.isEmpty()) return
        val cancelled = if (cancelAll) currentQueue else listOf(currentQueue.first())
        _pendingZipQueue.value = if (cancelAll) emptyList() else currentQueue.drop(1)
        viewModelScope.launch(Dispatchers.IO) {
            cancelled.forEach { item ->
                runCatching { File(item.tempCachePath).delete() }
            }
        }
    }

    private suspend fun processCachedZipItems(
        items: List<PendingZipIntakeItem>,
        extractZip: Boolean,
        removeGit: Boolean,
        smartGitignore: Boolean,
        onProgress: (String, Int, String?) -> Unit
    ): List<FileEntry> = withContext(Dispatchers.IO) {
        val stagingDir = File(repository.getIntakeStagingDir(), "zip_res_${System.currentTimeMillis()}").apply { mkdirs() }
        val result = mutableListOf<FileEntry>()
        items.forEachIndexed { idx, item ->
            val cacheFile = File(item.tempCachePath)
            if (!cacheFile.exists()) {
                throw IllegalStateException("Cache sementara untuk ${item.displayName} tidak ditemukan.")
            }
            try {
                FileInputStream(cacheFile).use { stream ->
                    if (extractZip) {
                        val startLbl = "Mengekstrak ${item.displayName}..."
                        _intakeProgress.value = OperationProgressState(true, startLbl, 5, item.displayName)
                        onProgress(startLbl, 5, item.displayName)
                        val extracted = ZipExtractor.extractZipToStaging(
                            inputStream = stream,
                            stagingDir = stagingDir,
                            removeGit = removeGit,
                            smartGitignore = smartGitignore,
                            expectedInputBytes = item.sizeBytes,
                            onProgressPercent = { pct, count, path, totalBytes ->
                                val lbl = "Ekstrak $count berkas (${ZipExtractor.formatSize(totalBytes)})"
                                val overallPct = (((idx.toFloat() + pct / 100f) / items.size.coerceAtLeast(1)) * 100f).toInt().coerceIn(4, 99)
                                _intakeProgress.value = OperationProgressState(true, lbl, overallPct, path)
                                onProgress(lbl, overallPct, path)
                            }
                        )
                        result.addAll(extracted)
                    } else {
                        val startLbl = "Menyiapkan ZIP utuh ${item.displayName}..."
                        _intakeProgress.value = OperationProgressState(true, startLbl, 10, item.displayName)
                        onProgress(startLbl, 10, item.displayName)
                        val rawEntry = ZipExtractor.readRawToStaging(
                            inputStream = stream,
                            targetPath = item.displayName,
                            stagingDir = stagingDir,
                            expectedInputBytes = item.sizeBytes,
                            onProgressPercent = { pct, bytesRead ->
                                val lbl = "Menyiapkan ${item.displayName} (${ZipExtractor.formatSize(bytesRead)})"
                                _intakeProgress.value = OperationProgressState(true, lbl, pct, item.displayName)
                                onProgress(lbl, pct, item.displayName)
                            }
                        )
                        result.add(rawEntry)
                    }
                }
            } finally {
                runCatching { cacheFile.delete() }
            }
        }
        result
    }

    // Dashboard Manual Refresh (Zero auto-reset on tab revisit)
    fun ensureDashboardInitialized() {
        if (!_dashboardState.value.hasInitialized) {
            refreshDashboard()
        }
    }

    fun refreshDashboard(onError: (String) -> Unit = {}, onSuccess: () -> Unit = {}) {
        lastScreenAutoRefreshAt["dashboard"] = System.currentTimeMillis()
        viewModelScope.launch {
            val cached = repository.getCachedRepositoriesSnapshot()
            val cfg = repository.dbHelper.configState.value
            val pctLabel = if (cfg.enableSmartIncrementalRefresh && cfg.enableRefreshPercentLimit && cached.isNotEmpty()) {
                "Memeriksa delta ${cfg.refreshLoadPercent}% repositori..."
            } else {
                "Memuat repositori GitHub..."
            }
            _dashboardState.update {
                it.copy(
                    repos = if (it.repos.isEmpty() && cached.isNotEmpty()) cached else it.repos,
                    isLoading = true,
                    operationProgress = OperationProgressState(true, pctLabel, 25)
                )
            }
            val rateDeferred = async { repository.fetchRateLimit() }
            val reposResult = repository.getRepositoriesIncremental(forceFull = false)
            rateDeferred.await()

            reposResult.fold(
                onSuccess = { syncRes ->
                    val list = syncRes.items
                    resolvePreferredRepo(list, _activeGlobalRepo.value)
                    val note = when (syncRes.outcome) {
                        IncrementalSyncOutcome.NOT_MODIFIED_304 -> "Tersinkron · 304 Tidak ada perubahan"
                        IncrementalSyncOutcome.DELTA_MERGED -> "Delta ${syncRes.fetchedCount} teratas dicek (${syncRes.updatedOrNewCount} berubah)"
                        IncrementalSyncOutcome.FULL_LOADED -> "Dimuat (${list.size} repo)"
                    }
                    _dashboardState.update {
                        it.copy(
                            repos = list,
                            isLoading = false,
                            operationProgress = OperationProgressState(),
                            hasInitialized = true,
                            syncStatusNote = note
                        )
                    }
                    onSuccess()
                },
                onFailure = { err ->
                    _dashboardState.update {
                        it.copy(isLoading = false, operationProgress = OperationProgressState())
                    }
                    onError(err.localizedMessage ?: "Gagal memuat repositori")
                }
            )
        }
    }

    private fun collectKnownRepoFullNames(): Set<String> {
        val known = LinkedHashSet<String>()
        _dashboardState.value.repos.forEach { known.add(it.fullName) }
        _explorerState.value.repos.forEach { known.add(it.fullName) }
        _uploaderState.value.existingRepos.forEach { known.add(it.fullName) }
        _workflowsState.value.repos.forEach { known.add(it.fullName) }
        _cicdState.value.repos.forEach { known.add(it.fullName) }
        return known
    }

    fun rescanAllRepositories(
        onProgress: (String, Int) -> Unit = { _, _ -> },
        onDone: (String?) -> Unit = {}
    ) {
        rescanAllRepositoriesWithSummary(onProgress = onProgress) { _, err ->
            onDone(err)
        }
    }

    fun rescanAllRepositoriesWithSummary(
        forceFull: Boolean = false,
        onProgress: (String, Int) -> Unit = { _, _ -> },
        onDone: (RepoSyncSummary?, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val previousFullNames = collectKnownRepoFullNames()
            val cfgBefore = repository.dbHelper.configState.value
            val initMsg = if (!forceFull && cfgBefore.enableSmartIncrementalRefresh && cfgBefore.enableRefreshPercentLimit && previousFullNames.isNotEmpty()) {
                "Menyinkronkan delta (${cfgBefore.refreshLoadPercent}%)..."
            } else {
                "Memindai ulang repositori GitHub..."
            }
            _isRefreshingRepos.value = true
            _dashboardState.update {
                it.copy(isLoading = true, operationProgress = OperationProgressState(true, initMsg, 22))
            }
            onProgress(initMsg, 20)

            val rateDeferred = async { repository.fetchRateLimit() }
            val reposResult = repository.getRepositoriesIncremental(forceFull = forceFull)
            rateDeferred.await()

            reposResult.fold(
                onSuccess = { syncRes ->
                    val list = syncRes.items
                    lastRepoListAutoRefreshAt = System.currentTimeMillis()
                    val cfg = repository.dbHelper.configState.value
                    val globalResolved = resolvePreferredRepo(list, _activeGlobalRepo.value)
                    val newRepos = if (previousFullNames.isNotEmpty()) {
                        list.filter { it.fullName !in previousFullNames }.map { it.fullName }
                    } else {
                        emptyList()
                    }
                    val summary = RepoSyncSummary(
                        totalCount = list.size,
                        newRepoNames = newRepos,
                        previousCount = previousFullNames.size,
                        syncOutcome = syncRes.outcome,
                        fetchedCount = syncRes.fetchedCount,
                        updatedCount = syncRes.updatedOrNewCount
                    )
                    val syncMsg = "Menyinkronkan ${list.size} repositori ke seluruh tab..."
                    val note = when (syncRes.outcome) {
                        IncrementalSyncOutcome.NOT_MODIFIED_304 -> "Tersinkron · 304 Tidak ada perubahan"
                        IncrementalSyncOutcome.DELTA_MERGED -> "Delta ${syncRes.fetchedCount} dicek · ${syncRes.updatedOrNewCount} berubah"
                        IncrementalSyncOutcome.FULL_LOADED -> "Dimuat (${list.size} repo)"
                    }
                    _dashboardState.update {
                        it.copy(
                            repos = list,
                            operationProgress = OperationProgressState(true, syncMsg, 72, note),
                            hasInitialized = true,
                            syncStatusNote = note
                        )
                    }
                    onProgress(syncMsg, 72)
                    _explorerState.update { st ->
                        val kept = if (cfg.enableGlobalRepoSync) globalResolved else resolvePreferredRepo(list, st.selectedRepo)
                        st.copy(
                            repos = list,
                            selectedRepo = kept,
                            selectedBranch = kept?.defaultBranch ?: st.selectedBranch,
                            hasLoadedRepos = true
                        )
                    }
                    _uploaderState.update { st ->
                        val kept = if (cfg.enableGlobalRepoSync) globalResolved else resolvePreferredRepo(list, st.selectedExistingRepo)
                        val updatedParts = st.splitParts.map { part ->
                            val keptPartRepo = if (cfg.enableGlobalRepoSync && (part.selectedExistingRepo == null || part.selectedExistingRepo.fullName == st.selectedExistingRepo?.fullName)) {
                                kept
                            } else {
                                part.selectedExistingRepo?.let { s -> list.find { it.fullName == s.fullName } } ?: kept
                            }
                            part.copy(selectedExistingRepo = keptPartRepo)
                        }
                        st.copy(existingRepos = list, selectedExistingRepo = kept, splitParts = updatedParts)
                    }
                    _workflowsState.update { st ->
                        val kept = if (cfg.enableGlobalRepoSync) globalResolved else resolvePreferredRepo(list, st.selectedRepo)
                        st.copy(
                            repos = list,
                            selectedRepo = kept,
                            selectedBranch = kept?.defaultBranch ?: st.selectedBranch,
                            hasInitialized = true
                        )
                    }
                    _cicdState.update { st ->
                        val kept = if (cfg.enableGlobalRepoSync) globalResolved else resolvePreferredRepo(list, st.selectedRepo)
                        st.copy(repos = list, selectedRepo = kept, hasInitialized = true)
                    }
                    onProgress("Sinkronisasi selesai!", 100)
                    _dashboardState.update {
                        it.copy(isLoading = false, operationProgress = OperationProgressState())
                    }
                    _isRefreshingRepos.value = false
                    onDone(summary, null)
                },
                onFailure = { err ->
                    _dashboardState.update {
                        it.copy(isLoading = false, operationProgress = OperationProgressState())
                    }
                    _isRefreshingRepos.value = false
                    onDone(null, err.localizedMessage ?: "Gagal memindai ulang repositori")
                }
            )
        }
    }

    // Explorer State & Cache (Zero-Reset Directory Path)
    fun ensureExplorerInitialized() {
        if (!_explorerState.value.hasLoadedRepos) {
            refreshExplorerRepos(resetPath = false)
        }
    }

    fun updateExplorerOperationProgress(state: OperationProgressState) {
        _explorerState.update { it.copy(operationProgress = state) }
    }

    fun refreshExplorerRepos(resetPath: Boolean = false, onDone: (String?) -> Unit = {}) {
        lastScreenAutoRefreshAt["repo_explorer"] = System.currentTimeMillis()
        viewModelScope.launch {
            _explorerState.update {
                it.copy(
                    isLoading = true,
                    operationProgress = OperationProgressState(true, "Memuat repositori Explorer...", 22)
                )
            }
            repository.getRepositories().fold(
                onSuccess = { list ->
                    val currentSelected = _explorerState.value.selectedRepo
                    val targetRepo = resolvePreferredRepo(list, currentSelected)
                    val targetBranch = if (currentSelected?.fullName == targetRepo?.fullName && !resetPath) {
                        _explorerState.value.selectedBranch
                    } else {
                        targetRepo?.defaultBranch ?: "main"
                    }
                    val targetPath = if (resetPath || currentSelected?.fullName != targetRepo?.fullName) "" else _explorerState.value.currentPath

                    _explorerState.update {
                        it.copy(
                            repos = list,
                            selectedRepo = targetRepo,
                            selectedBranch = targetBranch,
                            currentPath = targetPath,
                            hasLoadedRepos = true,
                            isLoading = false,
                            operationProgress = if (targetRepo != null) {
                                OperationProgressState(true, "Membuka ${targetRepo.name}...", 55)
                            } else {
                                OperationProgressState()
                            }
                        )
                    }
                    if (targetRepo != null) {
                        loadExplorerBranches(targetRepo)
                        fetchExplorerDirectory(targetRepo, targetBranch, targetPath, forceNetwork = true, onDone = onDone)
                    } else {
                        onDone(null)
                    }
                },
                onFailure = { err ->
                    _explorerState.update {
                        it.copy(isLoading = false, operationProgress = OperationProgressState())
                    }
                    onDone(err.localizedMessage)
                }
            )
        }
    }

    fun resetExplorerWorkspace(onDone: (String?) -> Unit = {}) {
        _explorerState.value = ExplorerUiState(isLoading = true)
        refreshExplorerRepos(resetPath = true, onDone = onDone)
    }

    fun selectExplorerRepo(repo: GitHubRepo) {
        selectRepositoryGlobally(repo, source = "explorer")
    }

    fun selectExplorerBranch(branch: String, onDone: (String?) -> Unit = {}) {
        val repo = _explorerState.value.selectedRepo ?: return
        _explorerState.update {
            it.copy(selectedBranch = branch, currentPath = "")
        }
        if (_workflowsState.value.selectedRepo?.fullName == repo.fullName) {
            _workflowsState.update { it.copy(selectedBranch = branch) }
        }
        fetchExplorerDirectory(repo, branch, "", forceNetwork = true, onDone = onDone)
    }

    private fun loadExplorerBranches(repo: GitHubRepo) {
        val owner = repo.fullName.substringBefore('/')
        viewModelScope.launch {
            repository.getBranches(owner, repo.name).onSuccess { list ->
                _explorerState.update { st ->
                    if (st.selectedRepo?.fullName == repo.fullName) {
                        st.copy(branches = list)
                    } else {
                        st
                    }
                }
            }
        }
    }

    fun loadExplorerTreeIndex(repo: GitHubRepo, branch: String, forceRefresh: Boolean = false) {
        val branchKey = "${repo.fullName}@$branch"
        if (!forceRefresh && _explorerState.value.branchTreeCache.containsKey(branchKey)) return
        val owner = repo.fullName.substringBefore('/')
        viewModelScope.launch {
            _explorerState.update { it.copy(isLoadingTreeIndex = true) }
            repository.getBranchGitTreeRecursive(owner, repo.name, branch).fold(
                onSuccess = { nodes ->
                    val folderSizes = withContext(Dispatchers.Default) {
                        RepoTreeUtils.computeFolderSizes(nodes)
                    }
                    _explorerState.update { st ->
                        val nextTrees = st.branchTreeCache.toMutableMap()
                        val nextSizes = st.folderSizesCache.toMutableMap()
                        nextTrees[branchKey] = nodes
                        nextSizes[branchKey] = folderSizes
                        st.copy(
                            branchTreeCache = nextTrees,
                            folderSizesCache = nextSizes,
                            isLoadingTreeIndex = false
                        )
                    }
                },
                onFailure = {
                    _explorerState.update { it.copy(isLoadingTreeIndex = false) }
                }
            )
        }
    }

    fun downloadExplorerSourceZip(
        onProgress: (String, Int, String?) -> Unit = { _, _, _ -> },
        onError: (String) -> Unit,
        onSuccess: (DownloadRecord, Boolean) -> Unit
    ) {
        val st = _explorerState.value
        val repo = st.selectedRepo ?: return
        val owner = repo.fullName.substringBefore('/')
        val branch = st.selectedBranch.ifBlank { repo.defaultBranch }
        val ctx = getApplication<Application>().applicationContext
        viewModelScope.launch {
            _explorerState.update {
                it.copy(operationProgress = OperationProgressState(true, "Menyiapkan Source ZIP...", 5))
            }
            repository.downloadSourceZipToDownloads(
                owner = owner,
                repo = repo.name,
                branch = branch,
                onProgress = { stage, pct, detail ->
                    _explorerState.update {
                        it.copy(operationProgress = OperationProgressState(true, stage, pct, detail))
                    }
                    onProgress(stage, pct, detail)
                }
            ).fold(
                onSuccess = { rec ->
                    var savedPublic = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        savedPublic = PublicDownloadsHelper.saveFileToPublicDownloads(
                            context = ctx,
                            sourceFile = File(rec.localPath),
                            fileName = rec.fileName,
                            mimeType = "application/zip"
                        ).isSuccess
                    }
                    _explorerState.update { it.copy(operationProgress = OperationProgressState()) }
                    onSuccess(rec, savedPublic)
                },
                onFailure = { err ->
                    _explorerState.update { it.copy(operationProgress = OperationProgressState()) }
                    onError(err.localizedMessage ?: "Gagal mengunduh Source ZIP")
                }
            )
        }
    }

    fun downloadExplorerFolderAsZip(
        folderPath: String,
        onProgress: (String, Int, String?) -> Unit = { _, _, _ -> },
        onError: (String) -> Unit,
        onSuccess: (DownloadRecord, Boolean) -> Unit
    ) {
        val st = _explorerState.value
        val repo = st.selectedRepo ?: return
        val owner = repo.fullName.substringBefore('/')
        val branch = st.selectedBranch.ifBlank { repo.defaultBranch }
        val cachedTree = st.currentTreeNodes.takeIf { it.isNotEmpty() }
        val ctx = getApplication<Application>().applicationContext

        viewModelScope.launch {
            _explorerState.update {
                it.copy(
                    operationProgress = OperationProgressState(
                        isActive = true,
                        stageLabel = "Mengemas folder $folderPath...",
                        percent = 4
                    )
                )
            }
            repository.downloadFolderAsZipToDownloads(
                owner = owner,
                repo = repo.name,
                branch = branch,
                folderPath = folderPath,
                cachedTreeNodes = cachedTree,
                onProgress = { stage, pct, detail ->
                    _explorerState.update {
                        it.copy(operationProgress = OperationProgressState(true, stage, pct, detail))
                    }
                    onProgress(stage, pct, detail)
                }
            ).fold(
                onSuccess = { rec ->
                    var savedPublic = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        savedPublic = PublicDownloadsHelper.saveFileToPublicDownloads(
                            context = ctx,
                            sourceFile = File(rec.localPath),
                            fileName = rec.fileName,
                            mimeType = "application/zip"
                        ).isSuccess
                    }
                    _explorerState.update { it.copy(operationProgress = OperationProgressState()) }
                    onSuccess(rec, savedPublic)
                },
                onFailure = { err ->
                    _explorerState.update { it.copy(operationProgress = OperationProgressState()) }
                    onError(err.localizedMessage ?: "Gagal mengunduh folder sebagai ZIP")
                }
            )
        }
    }

    fun saveExplorerFileToDownloads(
        fileName: String,
        bytes: ByteArray,
        onError: (String) -> Unit,
        onSuccess: (DownloadRecord) -> Unit
    ) {
        val repoFullName = _explorerState.value.selectedRepo?.fullName ?: "local/repo"
        viewModelScope.launch {
            _explorerState.update {
                it.copy(operationProgress = OperationProgressState(true, "Menyimpan $fileName...", 55))
            }
            repository.saveFileBytesToInternalDownloads(repoFullName, fileName, bytes).fold(
                onSuccess = {
                    _explorerState.update { st -> st.copy(operationProgress = OperationProgressState()) }
                    onSuccess(it)
                },
                onFailure = {
                    _explorerState.update { st -> st.copy(operationProgress = OperationProgressState()) }
                    onError(it.localizedMessage ?: "Gagal menyimpan berkas")
                }
            )
        }
    }

    fun openExplorerPath(path: String, forceNetwork: Boolean = false, onDone: (String?) -> Unit = {}) {
        val st = _explorerState.value
        val repo = st.selectedRepo ?: return
        val cacheKey = "${repo.fullName}@${st.selectedBranch}:$path"
        _explorerState.update { it.copy(currentPath = path) }

        if (!forceNetwork && st.folderCache.containsKey(cacheKey)) {
            loadExplorerTreeIndex(repo, st.selectedBranch, forceRefresh = false)
            onDone(null)
            return
        }
        fetchExplorerDirectory(repo, st.selectedBranch, path, forceNetwork = true, onDone = onDone)
    }

    fun refreshCurrentExplorerFolder(forceTreeRefresh: Boolean = true, onDone: (String?) -> Unit = {}) {
        val st = _explorerState.value
        val repo = st.selectedRepo ?: return
        lastScreenAutoRefreshAt["repo_explorer"] = System.currentTimeMillis()
        loadExplorerBranches(repo)
        fetchExplorerDirectory(repo, st.selectedBranch, st.currentPath, forceNetwork = true, forceTreeRefresh = forceTreeRefresh, onDone = onDone)
    }

    private fun fetchExplorerDirectory(
        repo: GitHubRepo,
        branch: String,
        path: String,
        forceNetwork: Boolean,
        forceTreeRefresh: Boolean = forceNetwork,
        onDone: (String?) -> Unit
    ) {
        val cacheKey = "${repo.fullName}@$branch:$path"
        if (!forceNetwork && _explorerState.value.folderCache.containsKey(cacheKey)) {
            loadExplorerTreeIndex(repo, branch, forceRefresh = false)
            onDone(null)
            return
        }
        viewModelScope.launch {
            _explorerState.update {
                it.copy(
                    isLoading = true,
                    operationProgress = OperationProgressState(true, "Memuat isi ${path.ifBlank { "root" }}...", 35)
                )
            }
            val owner = repo.fullName.substringBefore('/')
            loadExplorerTreeIndex(repo, branch, forceRefresh = forceTreeRefresh)
            repository.getContents(owner, repo.name, path, branch).fold(
                onSuccess = { items ->
                    val sorted = items.sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
                    _explorerState.update { state ->
                        val updatedCache = state.folderCache.toMutableMap()
                        updatedCache[cacheKey] = sorted
                        state.copy(
                            folderCache = updatedCache,
                            isLoading = false,
                            operationProgress = OperationProgressState()
                        )
                    }
                    onDone(null)
                },
                onFailure = { err ->
                    _explorerState.update {
                        it.copy(isLoading = false, operationProgress = OperationProgressState())
                    }
                    onDone(err.localizedMessage ?: "Gagal memuat folder")
                }
            )
        }
    }

    // Uploader Persistent Staging & WorkManager Execution
    fun updateUploader(transform: (UploaderUiState) -> UploaderUiState) {
        var entriesChanged = false
        var latestEntries: List<FileEntry> = emptyList()
        _uploaderState.update { prev ->
            val next = transform(prev)
            if (next.entries != prev.entries) {
                entriesChanged = true
                latestEntries = next.entries
                next.copy(totalStagedBytes = next.entries.sumOf { it.size })
            } else {
                next
            }
        }
        if (entriesChanged) {
            repository.dbHelper.replaceAllStagedFiles(latestEntries)
        }
    }

    fun updateStagedFileBytes(path: String, updatedBytes: ByteArray) {
        repository.dbHelper.updateStagedFileContent(path, updatedBytes)
    }

    fun setAllStagedSelected(selected: Boolean) {
        val updated = _uploaderState.value.entries.map { it.copy(isSelected = selected) }
        repository.dbHelper.replaceAllStagedFiles(updated)
    }

    fun deleteStagedPath(path: String) {
        val current = _uploaderState.value.entries
        val target = current.firstOrNull { it.path == path }
        if (target?.localStagingPath != null && current.count { it.localStagingPath == target.localStagingPath } == 1) {
            runCatching { File(target.localStagingPath).delete() }
        }
        val nextList = current.filterNot { it.path == path }
        val nextModified = repository.dbHelper.modifiedStagedPaths.value - path
        _uploaderState.update { st ->
            st.copy(
                entries = nextList,
                totalStagedBytes = nextList.sumOf { it.size },
                assignedPartByPath = st.assignedPartByPath - path
            )
        }
        repository.dbHelper.replaceAllStagedFiles(nextList, nextModified)
    }

    // Isolated Quick Upload (Share) queue operations — never mutate legacy staging directly
    fun appendQuickUploadEntries(incoming: List<FileEntry>, label: String? = null) {
        if (incoming.isEmpty()) return
        var mergedQuick: List<FileEntry> = emptyList()
        _quickUploadState.update { qs ->
            val merged = QuickUploadQueueHelper.mergeIncomingQuickUpload(qs.entries, incoming)
            mergedQuick = merged
            qs.copy(
                entries = merged,
                // Keep legacy staging items UNCHECKED by default whenever new Share files arrive
                selectedLegacyStagingPaths = qs.selectedLegacyStagingPaths,
                label = label ?: qs.label
            )
        }
        // Always refresh commit message when new Share files arrive
        val pushPreview = QuickUploadQueueHelper.mergeForPush(
            quickEntries = mergedQuick,
            legacyEntries = _uploaderState.value.entries,
            checkedLegacyPaths = _quickUploadState.value.selectedLegacyStagingPaths
        )
        rotateCommitMessage(filesOverride = pushPreview)
    }

    fun setAlwaysUseFileNameInCommit(enabled: Boolean, activeFiles: List<FileEntry> = emptyList()) {
        val updated = repository.dbHelper.configState.value.copy(alwaysUseFileNameInCommit = enabled)
        viewModelScope.launch {
            repository.dbHelper.saveConfig(updated)
        }
        if (enabled && activeFiles.isNotEmpty()) {
            val (nextMsg, nextIdx) = CommitMessageAndBadgeHelper.generateCommitMessage(
                files = activeFiles,
                alwaysUseFileName = true,
                stepIndex = commitMessageRotationIndex,
                previousMessage = _uploaderState.value.commitMessage
            )
            commitMessageRotationIndex = nextIdx
            _uploaderState.update { it.copy(commitMessage = nextMsg) }
        }
    }

    fun rotateCommitMessage(filesOverride: List<FileEntry>? = null): String {
        val files = filesOverride ?: run {
            val qs = _quickUploadState.value
            if (qs.isActive) {
                QuickUploadQueueHelper.mergeForPush(
                    quickEntries = qs.entries,
                    legacyEntries = _uploaderState.value.entries,
                    checkedLegacyPaths = qs.selectedLegacyStagingPaths
                )
            } else {
                _uploaderState.value.entries.filter { it.isSelected }
            }
        }
        val alwaysUseFileName = repository.dbHelper.configState.value.alwaysUseFileNameInCommit
        val previous = _uploaderState.value.commitMessage
        val (nextMsg, nextIdx) = CommitMessageAndBadgeHelper.generateCommitMessage(
            files = files,
            alwaysUseFileName = alwaysUseFileName,
            stepIndex = commitMessageRotationIndex,
            previousMessage = previous
        )
        commitMessageRotationIndex = nextIdx
        _uploaderState.update { it.copy(commitMessage = nextMsg) }
        return nextMsg
    }

    fun toggleQuickUploadEntry(path: String, selected: Boolean) {
        _quickUploadState.update { qs ->
            qs.copy(
                entries = qs.entries.map { entry ->
                    if (entry.path == path) entry.copy(isSelected = selected) else entry
                }
            )
        }
    }

    fun setAllQuickUploadSelected(selected: Boolean) {
        _quickUploadState.update { qs ->
            qs.copy(entries = qs.entries.map { it.copy(isSelected = selected) })
        }
    }

    fun removeQuickUploadEntry(path: String) {
        val current = _quickUploadState.value.entries
        val target = current.firstOrNull { it.path == path }
        val legacyPaths = _uploaderState.value.entries.mapNotNull { it.localStagingPath }.toSet()
        if (
            target?.localStagingPath != null &&
            target.localStagingPath !in legacyPaths &&
            current.count { it.localStagingPath == target.localStagingPath } == 1
        ) {
            runCatching { File(target.localStagingPath).delete() }
        }
        _quickUploadState.update { qs ->
            val remaining = qs.entries.filterNot { it.path == path }
            qs.copy(
                entries = remaining,
                selectedLegacyStagingPaths = if (remaining.isEmpty()) emptySet() else qs.selectedLegacyStagingPaths,
                label = if (remaining.isEmpty()) null else qs.label
            )
        }
    }

    fun clearQuickUploadQueue() {
        val current = _quickUploadState.value.entries
        val legacyTempPaths = _uploaderState.value.entries.mapNotNull { it.localStagingPath }.toSet()
        current.forEach { entry ->
            val p = entry.localStagingPath
            if (!p.isNullOrBlank() && p !in legacyTempPaths) {
                runCatching { File(p).delete() }
            }
        }
        _quickUploadState.value = QuickUploadUiState()
    }

    fun toggleLegacyStagingForQuickUpload(path: String, checked: Boolean) {
        _quickUploadState.update { qs ->
            val next = if (checked) {
                qs.selectedLegacyStagingPaths + path
            } else {
                qs.selectedLegacyStagingPaths - path
            }
            qs.copy(selectedLegacyStagingPaths = next)
        }
    }

    fun setAllLegacyStagingForQuickUpload(checked: Boolean) {
        val allPaths = if (checked) _uploaderState.value.entries.map { it.path }.toSet() else emptySet()
        _quickUploadState.update { qs -> qs.copy(selectedLegacyStagingPaths = allPaths) }
    }

    fun removeStagedEntriesByPaths(paths: Set<String>) {
        if (paths.isEmpty()) return
        val current = _uploaderState.value.entries
        val remaining = QuickUploadQueueHelper.filterRemainingLegacy(current, paths)
        val remainingTempPaths = remaining.mapNotNull { it.localStagingPath }.toSet()
        current.filter { it.path in paths }.forEach { removed ->
            val temp = removed.localStagingPath
            if (!temp.isNullOrBlank() && temp !in remainingTempPaths) {
                runCatching { File(temp).delete() }
            }
        }
        val nextModified = repository.dbHelper.modifiedStagedPaths.value - paths
        _uploaderState.update { st ->
            st.copy(
                entries = remaining,
                totalStagedBytes = remaining.sumOf { it.size },
                assignedPartByPath = st.assignedPartByPath - paths
            )
        }
        repository.dbHelper.replaceAllStagedFiles(remaining, nextModified)
    }

    fun renameStagedPath(oldPath: String, nextPath: String) {
        val cleanNext = StagingOperationsHelper.cleanRelativePath(nextPath)
        if (cleanNext.isBlank()) return
        val current = _uploaderState.value.entries
        val nextList = current.map {
            if (it.path == oldPath) it.copy(path = cleanNext, rawRelativePath = cleanNext) else it
        }
        val nextModified = (repository.dbHelper.modifiedStagedPaths.value - oldPath) + cleanNext
        _uploaderState.update { st ->
            val nextMap = st.assignedPartByPath.toMutableMap()
            val prevPart = nextMap.remove(oldPath)
            if (prevPart != null) nextMap[cleanNext] = prevPart
            st.copy(
                entries = nextList,
                totalStagedBytes = nextList.sumOf { it.size },
                assignedPartByPath = nextMap
            )
        }
        repository.dbHelper.replaceAllStagedFiles(nextList, nextModified)
    }

    fun copyOrMoveStagedPath(source: FileEntry, destFolder: String, isCopy: Boolean): String {
        val folder = StagingOperationsHelper.sanitizeFolderName(destFolder)
        val fileName = source.path.substringAfterLast('/')
        val nextPath = if (folder.isBlank()) fileName else "$folder/$fileName"
        val current = _uploaderState.value.entries
        val newItem = if (isCopy && !source.localStagingPath.isNullOrBlank() && File(source.localStagingPath).exists()) {
            // Give copied file an independent local file so edits don't mutate the original
            val copyDir = File(getApplication<Application>().filesDir, "kruzen_staging_workspace").apply { if (!exists()) mkdirs() }
            val copyFile = File(copyDir, "${UUID.randomUUID()}_$fileName")
            runCatching { File(source.localStagingPath).copyTo(copyFile, overwrite = true) }
            source.copy(path = nextPath, rawRelativePath = nextPath, localStagingPath = copyFile.absolutePath)
        } else {
            source.copy(path = nextPath, rawRelativePath = nextPath)
        }
        val nextList = if (isCopy) {
            current.filterNot { it.path == nextPath } + newItem
        } else {
            current.filterNot { it.path == source.path || it.path == nextPath } + newItem
        }
        val nextModified = (repository.dbHelper.modifiedStagedPaths.value - (if (isCopy) emptySet() else setOf(source.path))) + nextPath
        _uploaderState.update { st ->
            val nextMap = st.assignedPartByPath.toMutableMap()
            val part = if (isCopy) nextMap[source.path] else nextMap.remove(source.path)
            if (part != null) nextMap[nextPath] = part
            st.copy(
                entries = nextList,
                totalStagedBytes = nextList.sumOf { it.size },
                assignedPartByPath = nextMap
            )
        }
        repository.dbHelper.replaceAllStagedFiles(nextList, nextModified)
        return nextPath
    }

    fun wrapRootLooseFilesIntoFolder(rawFolderName: String): Result<StagingTransformResult> {
        return runCatching {
            val st = _uploaderState.value
            val mod = repository.dbHelper.modifiedStagedPaths.value
            val result = StagingOperationsHelper.wrapRootLooseFilesIntoFolder(
                entries = st.entries,
                modifiedPaths = mod,
                assignedPartByPath = st.assignedPartByPath,
                rawFolderName = rawFolderName
            )
            _uploaderState.update {
                it.copy(
                    entries = result.entries,
                    totalStagedBytes = result.entries.sumOf { e -> e.size },
                    assignedPartByPath = result.assignedPartByPath
                )
            }
            repository.dbHelper.replaceAllStagedFiles(result.entries, result.modifiedPaths)
            result
        }
    }

    fun renameStagedFolder(oldFolderPath: String, rawNewFolderName: String): Result<StagingTransformResult> {
        return runCatching {
            val st = _uploaderState.value
            val mod = repository.dbHelper.modifiedStagedPaths.value
            val result = StagingOperationsHelper.renameStagedFolder(
                entries = st.entries,
                modifiedPaths = mod,
                assignedPartByPath = st.assignedPartByPath,
                oldFolderPath = oldFolderPath,
                rawNewFolderName = rawNewFolderName
            )
            _uploaderState.update {
                it.copy(
                    entries = result.entries,
                    totalStagedBytes = result.entries.sumOf { e -> e.size },
                    assignedPartByPath = result.assignedPartByPath
                )
            }
            repository.dbHelper.replaceAllStagedFiles(result.entries, result.modifiedPaths)
            result
        }
    }

    fun copyOrMoveStagedFolder(sourceFolderPath: String, destParentFolder: String, isCopy: Boolean): Result<StagingTransformResult> {
        return runCatching {
            val st = _uploaderState.value
            val mod = repository.dbHelper.modifiedStagedPaths.value
            val copyDir = File(getApplication<Application>().filesDir, "kruzen_staging_workspace")
            val result = StagingOperationsHelper.copyOrMoveStagedFolder(
                entries = st.entries,
                modifiedPaths = mod,
                assignedPartByPath = st.assignedPartByPath,
                sourceFolderPath = sourceFolderPath,
                destParentFolder = destParentFolder,
                isCopy = isCopy,
                workspaceDir = copyDir
            )
            _uploaderState.update {
                it.copy(
                    entries = result.entries,
                    totalStagedBytes = result.entries.sumOf { e -> e.size },
                    assignedPartByPath = result.assignedPartByPath
                )
            }
            repository.dbHelper.replaceAllStagedFiles(result.entries, result.modifiedPaths)
            result
        }
    }

    fun deleteStagedFolder(folderPath: String): Int {
        val cleanFolder = StagingOperationsHelper.sanitizeFolderName(folderPath)
        if (cleanFolder.isBlank()) return 0
        val prefix = "$cleanFolder/"
        val current = _uploaderState.value.entries
        val toRemove = current.filter {
            val clean = StagingOperationsHelper.cleanRelativePath(it.path)
            clean.startsWith(prefix) || clean == cleanFolder
        }
        if (toRemove.isEmpty()) return 0
        val remaining = current.filterNot {
            val clean = StagingOperationsHelper.cleanRelativePath(it.path)
            clean.startsWith(prefix) || clean == cleanFolder
        }
        val remainingLocalPaths = remaining.mapNotNull { it.localStagingPath }.toSet()
        toRemove.forEach { removed ->
            val lp = removed.localStagingPath
            if (!lp.isNullOrBlank() && lp !in remainingLocalPaths) {
                runCatching { File(lp).delete() }
            }
        }
        val removedPaths = toRemove.map { it.path }.toSet()
        val nextMod = repository.dbHelper.modifiedStagedPaths.value - removedPaths
        _uploaderState.update { st ->
            st.copy(
                entries = remaining,
                totalStagedBytes = remaining.sumOf { it.size },
                assignedPartByPath = st.assignedPartByPath - removedPaths
            )
        }
        repository.dbHelper.replaceAllStagedFiles(remaining, nextMod)
        return toRemove.size
    }

    fun toggleIncludeParentFolder(includeParent: Boolean) {
        var nextEntriesToSave: List<FileEntry>? = null
        _uploaderState.update { st ->
            val folderName = st.selectedFolderName
            if (folderName.isNullOrBlank()) {
                st.copy(includeParentFolderInPath = includeParent)
            } else {
                val updated = st.entries.map { entry ->
                    if (entry.localStagingPath != null) {
                        val nextPath = if (includeParent) {
                            "$folderName/${entry.rawRelativePath}"
                        } else {
                            entry.rawRelativePath
                        }
                        entry.copy(path = nextPath)
                    } else {
                        entry
                    }
                }
                nextEntriesToSave = updated
                st.copy(includeParentFolderInPath = includeParent, entries = updated)
            }
        }
        nextEntriesToSave?.let { repository.dbHelper.replaceAllStagedFiles(it) }
    }

    fun applyStagedEntriesMerge(
        incoming: List<FileEntry>,
        replaceConflicts: Boolean,
        archiveName: String? = null,
        folderName: String? = null,
        sourceModeName: String? = null,
        markAsModified: Boolean = false
    ): Pair<Int, Int> {
        var addedCount = 0
        var replacedCount = 0
        var mergedResult: List<FileEntry> = emptyList()
        _uploaderState.update { st ->
            val map = linkedMapOf<String, FileEntry>()
            st.entries.forEach { map[it.path] = it }

            incoming.forEach { newItem ->
                val existing = map[newItem.path]
                if (existing == null) {
                    map[newItem.path] = newItem
                    addedCount++
                } else if (replaceConflicts) {
                    map[newItem.path] = newItem
                    replacedCount++
                }
            }
            val mergedList = map.values.toList()
            mergedResult = mergedList
            st.copy(
                entries = mergedList,
                totalStagedBytes = mergedList.sumOf { it.size },
                archiveName = archiveName ?: st.archiveName,
                selectedFolderName = folderName ?: st.selectedFolderName,
                sourceModeName = sourceModeName ?: st.sourceModeName,
                lastSuccessResult = null
            )
        }
        val nextMod = if (markAsModified) {
            repository.dbHelper.modifiedStagedPaths.value + incoming.map { it.path }
        } else {
            repository.dbHelper.modifiedStagedPaths.value
        }
        repository.dbHelper.replaceAllStagedFiles(mergedResult, nextMod)
        return addedCount to replacedCount
    }

    fun toggleStagedEntrySelection(path: String, selected: Boolean) {
        var latestEntries: List<FileEntry> = emptyList()
        _uploaderState.update { st ->
            val updated = st.entries.map {
                if (it.path == path) it.copy(isSelected = selected) else it
            }
            latestEntries = updated
            val nextMap = st.assignedPartByPath.toMutableMap()
            if (st.splitParts.isNotEmpty()) {
                if (selected && !nextMap.containsKey(path)) {
                    nextMap[path] = st.splitParts.first().partIndex
                } else if (!selected) {
                    nextMap.remove(path)
                }
            }
            st.copy(entries = updated, assignedPartByPath = nextMap)
        }
        repository.dbHelper.replaceAllStagedFiles(latestEntries)
    }

    fun toggleStagedFolderSelection(folderPrefix: String, selected: Boolean) {
        val normalizedPrefix = if (folderPrefix.isEmpty()) "" else folderPrefix.trim().trimEnd('/') + "/"
        var latestEntries: List<FileEntry> = emptyList()
        _uploaderState.update { st ->
            val nextMap = st.assignedPartByPath.toMutableMap()
            val updated = st.entries.map { entry ->
                val clean = entry.path.replace("\\", "/").trimStart('/')
                val matches = if (normalizedPrefix.isEmpty()) {
                    !clean.contains('/')
                } else {
                    clean.startsWith(normalizedPrefix, ignoreCase = false)
                }
                if (matches) {
                    if (st.splitParts.isNotEmpty()) {
                        if (selected && !nextMap.containsKey(entry.path)) {
                            nextMap[entry.path] = st.splitParts.first().partIndex
                        } else if (!selected) {
                            nextMap.remove(entry.path)
                        }
                    }
                    entry.copy(isSelected = selected)
                } else entry
            }
            latestEntries = updated
            st.copy(entries = updated, assignedPartByPath = nextMap)
        }
        repository.dbHelper.replaceAllStagedFiles(latestEntries)
    }

    fun removeSelectedStagedEntries(): Int {
        var removed = 0
        var latestEntries: List<FileEntry> = emptyList()
        _uploaderState.update { st ->
            val toKeep = mutableListOf<FileEntry>()
            val nextMap = st.assignedPartByPath.toMutableMap()
            st.entries.forEach { entry ->
                if (entry.isSelected) {
                    removed++
                    nextMap.remove(entry.path)
                    entry.localStagingPath?.let { path ->
                        runCatching { File(path).delete() }
                    }
                } else {
                    toKeep.add(entry)
                }
            }
            latestEntries = toKeep
            st.copy(
                entries = toKeep,
                assignedPartByPath = nextMap,
                totalStagedBytes = toKeep.sumOf { it.size }
            )
        }
        repository.dbHelper.replaceAllStagedFiles(latestEntries)
        return removed
    }

    fun clearAllStagedEntries() {
        _uploaderState.update { st ->
            st.entries.forEach { entry ->
                entry.localStagingPath?.let { path -> runCatching { File(path).delete() } }
            }
            repository.resetIntakeStagingDir()
            st.copy(
                entries = emptyList(),
                assignedPartByPath = emptyMap(),
                archiveName = null,
                selectedFolderName = null,
                totalStagedBytes = 0L,
                lastSuccessResult = null
            )
        }
        repository.dbHelper.clearStagedWorkspaceFiles()
    }

    fun scanStagedGarbage(): BuildGarbageScanResult = UploadGarbageFilter.scanEntries(_uploaderState.value.entries)

    fun uncheckGarbagePaths(garbagePaths: Set<String>): Int {
        if (garbagePaths.isEmpty()) return 0
        var count = 0
        var latestEntries: List<FileEntry> = emptyList()
        _uploaderState.update { st ->
            val nextMap = st.assignedPartByPath.toMutableMap()
            val updated = st.entries.map { entry ->
                if (entry.path in garbagePaths && entry.isSelected) {
                    count++
                    nextMap.remove(entry.path)
                    entry.copy(isSelected = false)
                } else {
                    entry
                }
            }
            latestEntries = updated
            st.copy(entries = updated, assignedPartByPath = nextMap)
        }
        repository.dbHelper.replaceAllStagedFiles(latestEntries)
        return count
    }

    fun addSplitPart() {
        _uploaderState.update { st ->
            if (st.splitParts.isEmpty()) {
                val baseName = st.repoName.ifBlank {
                    st.selectedExistingRepo?.name ?: "project-batch"
                }
                val part1 = SplitBatchPart(
                    partIndex = 1,
                    repoMode = st.repoMode,
                    repoName = st.repoName.ifBlank { "$baseName-part1" },
                    repoDescription = st.repoDescription,
                    isPrivate = st.isPrivate,
                    selectedExistingRepo = st.selectedExistingRepo,
                    branchName = st.branchName.ifBlank { "main" },
                    commitMessage = st.commitMessage.ifBlank { "Bagian 1 via AlisaGit ⚡" }
                )
                val part2 = SplitBatchPart(
                    partIndex = 2,
                    repoMode = st.repoMode,
                    repoName = if (st.repoMode == "new") "${baseName}-part2" else "",
                    repoDescription = st.repoDescription,
                    isPrivate = st.isPrivate,
                    selectedExistingRepo = st.selectedExistingRepo,
                    branchName = st.branchName.ifBlank { "main" },
                    commitMessage = "Bagian 2 via AlisaGit ⚡"
                )
                val nextMap = mutableMapOf<String, Int>()
                st.entries.filter { it.isSelected }.forEach { nextMap[it.path] = 1 }
                st.copy(splitParts = listOf(part1, part2), assignedPartByPath = nextMap)
            } else {
                val nextIndex = (st.splitParts.maxOfOrNull { it.partIndex } ?: 1) + 1
                val first = st.splitParts.first()
                val nextPart = SplitBatchPart(
                    partIndex = nextIndex,
                    repoMode = first.repoMode,
                    repoName = if (first.repoMode == "new") "${first.repoName.removeSuffix("-part1")}-part$nextIndex" else "",
                    repoDescription = first.repoDescription,
                    isPrivate = first.isPrivate,
                    selectedExistingRepo = first.selectedExistingRepo,
                    branchName = first.branchName,
                    commitMessage = "Bagian $nextIndex via AlisaGit ⚡"
                )
                st.copy(splitParts = st.splitParts + nextPart)
            }
        }
    }

    fun removeSplitPart(partIndex: Int) {
        if (partIndex <= 1) return
        var latestEntries: List<FileEntry> = emptyList()
        _uploaderState.update { st ->
            val remaining = st.splitParts.filterNot { it.partIndex == partIndex }
            if (remaining.size <= 1) {
                val updatedEntries = st.entries.map { entry ->
                    if (st.assignedPartByPath[entry.path] == partIndex) entry.copy(isSelected = false) else entry
                }
                latestEntries = updatedEntries
                st.copy(splitParts = emptyList(), assignedPartByPath = emptyMap(), entries = updatedEntries)
            } else {
                val updatedEntries = st.entries.map { entry ->
                    if (st.assignedPartByPath[entry.path] == partIndex) entry.copy(isSelected = false) else entry
                }
                latestEntries = updatedEntries
                val nextMap = st.assignedPartByPath.filterValues { it != partIndex }
                st.copy(splitParts = remaining, assignedPartByPath = nextMap, entries = updatedEntries)
            }
        }
        repository.dbHelper.replaceAllStagedFiles(latestEntries)
    }

    fun updateSplitPart(partIndex: Int, transform: (SplitBatchPart) -> SplitBatchPart) {
        _uploaderState.update { st ->
            st.copy(
                splitParts = st.splitParts.map {
                    if (it.partIndex == partIndex) transform(it) else it
                }
            )
        }
    }

    fun assignEntryToPart(path: String, partIndex: Int, assign: Boolean) {
        var latestEntries: List<FileEntry> = emptyList()
        _uploaderState.update { st ->
            val nextMap = st.assignedPartByPath.toMutableMap()
            if (assign) {
                nextMap[path] = partIndex
            } else if (nextMap[path] == partIndex) {
                nextMap.remove(path)
            }
            val updatedEntries = st.entries.map { entry ->
                if (entry.path == path) {
                    entry.copy(isSelected = nextMap.containsKey(path))
                } else {
                    entry
                }
            }
            latestEntries = updatedEntries
            st.copy(entries = updatedEntries, assignedPartByPath = nextMap)
        }
        repository.dbHelper.replaceAllStagedFiles(latestEntries)
    }

    fun assignFolderToPart(folderPrefix: String, partIndex: Int, assign: Boolean) {
        val normalizedPrefix = if (folderPrefix.isEmpty()) "" else folderPrefix.trimEnd('/') + "/"
        var latestEntries: List<FileEntry> = emptyList()
        _uploaderState.update { st ->
            val nextMap = st.assignedPartByPath.toMutableMap()
            val updatedEntries = st.entries.map { entry ->
                val matches = if (normalizedPrefix.isEmpty()) {
                    !entry.path.contains('/')
                } else {
                    entry.path.startsWith(normalizedPrefix)
                }
                if (matches) {
                    if (assign) {
                        nextMap[entry.path] = partIndex
                    } else if (nextMap[entry.path] == partIndex) {
                        nextMap.remove(entry.path)
                    }
                    entry.copy(isSelected = nextMap.containsKey(entry.path))
                } else {
                    entry
                }
            }
            latestEntries = updatedEntries
            st.copy(entries = updatedEntries, assignedPartByPath = nextMap)
        }
        repository.dbHelper.replaceAllStagedFiles(latestEntries)
    }

    fun autoSplitStagedFiles(): Map<Int, Int> {
        val st = _uploaderState.value
        val parts = st.splitParts
        if (parts.isEmpty()) return emptyMap()
        val eligible = st.entries.filter { it.isSelected || st.assignedPartByPath.containsKey(it.path) }
            .ifEmpty { st.entries }
        if (eligible.isEmpty()) return emptyMap()

        val sortedBySizeDesc = eligible.sortedByDescending { it.size }
        val partByteTotals = LongArray(parts.size)
        val partCounts = IntArray(parts.size)
        val nextMap = mutableMapOf<String, Int>()
        val partIndices = parts.map { it.partIndex }

        sortedBySizeDesc.forEach { entry ->
            var bestBucket = 0
            for (i in 1 until parts.size) {
                if (partByteTotals[i] < partByteTotals[bestBucket] ||
                    (partByteTotals[i] == partByteTotals[bestBucket] && partCounts[i] < partCounts[bestBucket])
                ) {
                    bestBucket = i
                }
            }
            partByteTotals[bestBucket] += entry.size
            partCounts[bestBucket] += 1
            nextMap[entry.path] = partIndices[bestBucket]
        }

        var latestEntries: List<FileEntry> = emptyList()
        _uploaderState.update { cur ->
            val updatedEntries = cur.entries.map { entry ->
                entry.copy(isSelected = nextMap.containsKey(entry.path))
            }
            latestEntries = updatedEntries
            cur.copy(entries = updatedEntries, assignedPartByPath = nextMap)
        }
        repository.dbHelper.replaceAllStagedFiles(latestEntries)
        return parts.mapIndexed { idx, part -> part.partIndex to partCounts[idx] }.toMap()
    }

    fun refreshUploaderRepos() {
        lastScreenAutoRefreshAt["upload"] = System.currentTimeMillis()
        viewModelScope.launch {
            repository.getRepositories().onSuccess { list ->
                _uploaderState.update { st ->
                    val chosen = resolvePreferredRepo(list, st.selectedExistingRepo)
                    val updatedParts = st.splitParts.map { part ->
                        if (part.selectedExistingRepo == null) {
                            part.copy(selectedExistingRepo = chosen)
                        } else {
                            part
                        }
                    }
                    st.copy(existingRepos = list, selectedExistingRepo = chosen, splitParts = updatedParts)
                }
            }
        }
    }

    fun enqueueBackgroundPush(
        owner: String,
        repoName: String,
        isNewRepo: Boolean,
        repoDescription: String,
        isPrivate: Boolean,
        branch: String,
        commitMessage: String,
        filesToPush: List<FileEntry>,
        isQuickUploadBatch: Boolean = false,
        includedLegacyPaths: Set<String> = emptySet(),
        onError: (String) -> Unit,
        onQueued: () -> Unit
    ) {
        viewModelScope.launch {
            _uploaderState.update {
                it.copy(isUploading = true, progressPercent = 5, stageText = "Menyiapkan antrean background...", lastSuccessResult = null)
            }
            try {
                if (isNewRepo) {
                    _uploaderState.update { it.copy(stageText = "Membuat repositori $repoName...") }
                    val createRes = repository.createRepository(repoName, repoDescription, isPrivate)
                    if (createRes.isFailure) {
                        val msg = createRes.exceptionOrNull()?.localizedMessage ?: "Gagal membuat repositori"
                        _uploaderState.update { it.copy(isUploading = false, stageText = "") }
                        onError(msg)
                        return@launch
                    }
                }

                val batchId = UUID.randomUUID().toString()
                val stagingDir = File(repository.getStagingDir(), batchId).apply { mkdirs() }
                val modeName = _uploaderState.value.archiveMode.name

                // Stage all binaries cleanly to disk off the Main thread (zero large Heap Strings)
                val queueItems = withContext(Dispatchers.IO) {
                    filesToPush.mapIndexed { idx, entry ->
                        val stageFile = File(stagingDir, "item_${idx}.bin")
                        val existingPath = entry.localStagingPath
                        if (!existingPath.isNullOrBlank() && File(existingPath).exists()) {
                            FileInputStream(File(existingPath)).use { fis ->
                                FileOutputStream(stageFile).use { fos ->
                                    fis.copyTo(fos, bufferSize = 16 * 1024)
                                }
                            }
                        } else {
                            val decodedBytes = try {
                                Base64.decode(entry.contentBase64, Base64.DEFAULT)
                            } catch (_: Exception) {
                                entry.contentBase64.toByteArray(Charsets.UTF_8)
                            }
                            stageFile.writeBytes(decodedBytes)
                        }

                        UploadQueueItem(
                            batchId = batchId,
                            owner = owner,
                            repo = repoName,
                            branch = branch.ifBlank { "main" },
                            commitMessage = commitMessage,
                            uploadMode = modeName,
                            filePath = entry.path,
                            localStagingPath = stageFile.absolutePath,
                            sizeBytes = stageFile.length(),
                            status = "PENDING"
                        )
                    }
                }

                repository.dbHelper.enqueueUploadBatch(queueItems)

                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val request = OneTimeWorkRequestBuilder<UploadWorker>()
                    .setInputData(workDataOf(UploadWorker.KEY_BATCH_ID to batchId))
                    .setConstraints(constraints)
                    .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    .build()

                _uploaderState.update { it.copy(activeBatchWorkId = request.id.toString()) }
                workManager.enqueue(request)
                onQueued()

                // Observe WorkInfo status
                workManager.getWorkInfoByIdFlow(request.id).collect { info ->
                    if (info != null) {
                        val stage = info.progress.getString(UploadWorker.KEY_STAGE)
                        val pct = info.progress.getInt(UploadWorker.KEY_PROGRESS, -1)
                        if (!stage.isNullOrBlank() || pct >= 0) {
                            _uploaderState.update {
                                it.copy(
                                    stageText = stage ?: it.stageText,
                                    progressPercent = if (pct >= 0) pct else it.progressPercent
                                )
                            }
                        }

                        when (info.state) {
                            WorkInfo.State.SUCCEEDED -> {
                                val sha = info.outputData.getString(UploadWorker.KEY_COMMIT_SHA)
                                val fullName = info.outputData.getString(UploadWorker.KEY_FULL_NAME)
                                val count = info.outputData.getInt(UploadWorker.KEY_FILE_COUNT, filesToPush.size)
                                if (isQuickUploadBatch) {
                                    // Bersihkan antrean Quick Upload & hapus HANYA item staging lama yang ikut dicentang
                                    if (includedLegacyPaths.isNotEmpty()) {
                                        removeStagedEntriesByPaths(includedLegacyPaths)
                                    }
                                    clearQuickUploadQueue()
                                }
                                // Putar saran pesan commit baru untuk push berikutnya
                                val (nextCommitMsg, nextCommitIdx) = CommitMessageAndBadgeHelper.generateCommitMessage(
                                    files = emptyList(),
                                    alwaysUseFileName = false,
                                    stepIndex = commitMessageRotationIndex,
                                    previousMessage = _uploaderState.value.commitMessage
                                )
                                commitMessageRotationIndex = nextCommitIdx
                                _uploaderState.update {
                                    it.copy(
                                        isUploading = false,
                                        progressPercent = 100,
                                        stageText = "Push selesai!",
                                        commitMessage = nextCommitMsg,
                                        lastSuccessResult = CommitResult(
                                            success = true,
                                            commitSha = sha,
                                            fullName = fullName,
                                            fileCount = count
                                        )
                                    )
                                }
                                return@collect
                            }
                            WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> {
                                val errMsg = info.outputData.getString(UploadWorker.KEY_ERROR) ?: "Upload terhenti"
                                _uploaderState.update { it.copy(isUploading = false, stageText = errMsg) }
                                onError(errMsg)
                                return@collect
                            }
                            else -> {}
                        }
                    }
                }
            } catch (e: Exception) {
                _uploaderState.update { it.copy(isUploading = false) }
                onError(e.localizedMessage ?: "Gagal memulai upload")
            }
        }
    }

    fun enqueueSequentialSplitUpload(
        defaultOwner: String,
        onError: (String) -> Unit,
        onQueued: (Int) -> Unit
    ) {
        val snapshot = _uploaderState.value
        val parts = snapshot.splitParts
        if (parts.isEmpty()) {
            onError("Tambahkan minimal 2 bagian atau gunakan mode upload tunggal.")
            return
        }

        val entryByPath = snapshot.entries.associateBy { it.path }
        val nonEmptyParts = parts.mapNotNull { part ->
            val files = snapshot.assignedPartByPath.entries
                .filter { it.value == part.partIndex }
                .mapNotNull { entryByPath[it.key] }
            if (files.isEmpty()) null else part to files
        }
        if (nonEmptyParts.isEmpty()) {
            onError("Belum ada berkas yang ditetapkan ke Bagian 1, 2, dst.")
            return
        }

        viewModelScope.launch {
            _uploaderState.update {
                it.copy(
                    isUploading = true,
                    progressPercent = 3,
                    stageText = "Menyiapkan ${nonEmptyParts.size} antrean bagian berurutan...",
                    lastSuccessResult = null
                )
            }

            try {
                val partTotal = nonEmptyParts.size
                val createdNewRepos = mutableSetOf<String>()
                val workRequests = mutableListOf<OneTimeWorkRequest>()
                val modeName = snapshot.archiveMode.name
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                nonEmptyParts.forEachIndexed { idx, (part, files) ->
                    val targetOwner: String
                    val targetRepo: String
                    if (part.repoMode == "new") {
                        val cleanNew = part.repoName.trim().replace("\\s+".toRegex(), "-")
                        if (cleanNew.isBlank()) {
                            _uploaderState.update { it.copy(isUploading = false, stageText = "") }
                            onError("Nama repositori baru untuk Bagian ${part.partIndex} kosong.")
                            return@launch
                        }
                        targetOwner = defaultOwner
                        targetRepo = cleanNew
                        if (createdNewRepos.add("$targetOwner/$targetRepo")) {
                            _uploaderState.update { it.copy(stageText = "Membuat repo $targetRepo untuk Bagian ${part.partIndex}...") }
                            val createRes = repository.createRepository(targetRepo, part.repoDescription, part.isPrivate)
                            if (createRes.isFailure) {
                                val msg = createRes.exceptionOrNull()?.localizedMessage ?: "Gagal membuat repo $targetRepo"
                                _uploaderState.update { it.copy(isUploading = false, stageText = "") }
                                onError(msg)
                                return@launch
                            }
                        }
                    } else {
                        val sel = part.selectedExistingRepo ?: snapshot.selectedExistingRepo
                        if (sel == null) {
                            _uploaderState.update { it.copy(isUploading = false, stageText = "") }
                            onError("Pilih repositori tujuan untuk Bagian ${part.partIndex}.")
                            return@launch
                        }
                        targetOwner = sel.fullName.substringBefore('/')
                        targetRepo = sel.name
                    }

                    val batchId = UUID.randomUUID().toString()
                    val stagingDir = File(repository.getStagingDir(), batchId).apply { mkdirs() }
                    val branch = part.branchName.trim().ifBlank { "main" }
                    val commitMsg = part.commitMessage.trim().ifBlank { "Bagian ${idx + 1}/$partTotal via AlisaGit" }

                    val queueItems = withContext(Dispatchers.IO) {
                        files.mapIndexed { fIdx, entry ->
                            val stageFile = File(stagingDir, "item_${fIdx}.bin")
                            val existingPath = entry.localStagingPath
                            if (!existingPath.isNullOrBlank() && File(existingPath).exists()) {
                                FileInputStream(File(existingPath)).use { fis ->
                                    FileOutputStream(stageFile).use { fos ->
                                        fis.copyTo(fos, bufferSize = 16 * 1024)
                                    }
                                }
                            } else {
                                val decodedBytes = try {
                                    Base64.decode(entry.contentBase64, Base64.DEFAULT)
                                } catch (_: Exception) {
                                    entry.contentBase64.toByteArray(Charsets.UTF_8)
                                }
                                stageFile.writeBytes(decodedBytes)
                            }
                            UploadQueueItem(
                                batchId = batchId,
                                owner = targetOwner,
                                repo = targetRepo,
                                branch = branch,
                                commitMessage = commitMsg,
                                uploadMode = modeName,
                                filePath = entry.path,
                                localStagingPath = stageFile.absolutePath,
                                sizeBytes = stageFile.length(),
                                status = "PENDING"
                            )
                        }
                    }
                    repository.dbHelper.enqueueUploadBatch(queueItems)

                    val req = OneTimeWorkRequestBuilder<UploadWorker>()
                        .setInputData(
                            workDataOf(
                                UploadWorker.KEY_BATCH_ID to batchId,
                                UploadWorker.KEY_PART_INDEX to (idx + 1),
                                UploadWorker.KEY_PART_TOTAL to partTotal
                            )
                        )
                        .setConstraints(constraints)
                        .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                        .build()
                    workRequests.add(req)
                }

                var continuation = workManager.beginUniqueWork(
                    "kruzenlab_split_upload",
                    ExistingWorkPolicy.REPLACE,
                    workRequests.first()
                )
                for (i in 1 until workRequests.size) {
                    continuation = continuation.then(workRequests[i])
                }
                continuation.enqueue()

                _uploaderState.update { it.copy(activeBatchWorkId = workRequests.first().id.toString()) }
                onQueued(partTotal)

                var totalUploadedFiles = 0
                var finalSha: String? = null
                var finalFullName: String? = null

                for ((partIdx, req) in workRequests.withIndex()) {
                    var partDone = false
                    var partError: String? = null
                    workManager.getWorkInfoByIdFlow(req.id).takeWhile { !partDone }.collect { info ->
                        if (info != null) {
                            val stage = info.progress.getString(UploadWorker.KEY_STAGE)
                            val rawPct = info.progress.getInt(UploadWorker.KEY_PROGRESS, -1)
                            val overallPct = if (rawPct >= 0) {
                                (((partIdx * 100) + rawPct) / workRequests.size).coerceIn(1, 99)
                            } else -1
                            if (!stage.isNullOrBlank() || overallPct >= 0) {
                                _uploaderState.update {
                                    it.copy(
                                        stageText = stage ?: it.stageText,
                                        progressPercent = if (overallPct >= 0) overallPct else it.progressPercent
                                    )
                                }
                            }
                            when (info.state) {
                                WorkInfo.State.SUCCEEDED -> {
                                    finalSha = info.outputData.getString(UploadWorker.KEY_COMMIT_SHA)
                                    finalFullName = info.outputData.getString(UploadWorker.KEY_FULL_NAME)
                                    totalUploadedFiles += info.outputData.getInt(UploadWorker.KEY_FILE_COUNT, 0)
                                    partDone = true
                                }
                                WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> {
                                    partError = info.outputData.getString(UploadWorker.KEY_ERROR)
                                        ?: "Bagian ${partIdx + 1}/$partTotal terhenti"
                                    partDone = true
                                }
                                else -> {}
                            }
                        }
                    }
                    if (partError != null) {
                        _uploaderState.update { it.copy(isUploading = false, stageText = partError!!) }
                        onError(partError!!)
                        return@launch
                    }
                }

                _uploaderState.update {
                    it.copy(
                        isUploading = false,
                        progressPercent = 100,
                        stageText = "Semua $partTotal bagian selesai di-push berurutan!",
                        lastSuccessResult = CommitResult(
                            success = true,
                            commitSha = finalSha,
                            fullName = finalFullName,
                            fileCount = totalUploadedFiles
                        )
                    )
                }
                rescanAllRepositories()
            } catch (e: Exception) {
                _uploaderState.update { it.copy(isUploading = false) }
                onError(e.localizedMessage ?: "Gagal memulai Split Batch Upload")
            }
        }
    }

    // Workflows & Conditional Polling (only when queued or in_progress)
    fun ensureWorkflowsInitialized() {
        if (!_workflowsState.value.hasInitialized) {
            refreshWorkflowRepos()
        }
    }

    fun refreshWorkflowRepos(onError: (String) -> Unit = {}) {
        lastScreenAutoRefreshAt["workflow_release"] = System.currentTimeMillis()
        viewModelScope.launch {
            _workflowsState.update {
                it.copy(
                    isLoading = true,
                    operationProgress = OperationProgressState(true, "Memuat repositori Workflows...", 28)
                )
            }
            repository.getRepositories().fold(
                onSuccess = { list ->
                    val prev = _workflowsState.value.selectedRepo
                    val target = resolvePreferredRepo(list, prev)
                    _workflowsState.update {
                        it.copy(
                            repos = list,
                            selectedRepo = target,
                            selectedBranch = target?.defaultBranch ?: "main",
                            hasInitialized = true,
                            isLoading = false,
                            operationProgress = OperationProgressState()
                        )
                    }
                    if (target != null) {
                        refreshActiveWorkflowTab()
                    }
                },
                onFailure = { err ->
                    _workflowsState.update {
                        it.copy(isLoading = false, operationProgress = OperationProgressState())
                    }
                    onError(err.localizedMessage ?: "Gagal memuat repositori")
                }
            )
        }
    }

    fun selectWorkflowTab(tabIndex: Int) {
        _workflowsState.update { it.copy(selectedTab = tabIndex) }
        val st = _workflowsState.value
        val needsInitial = when (tabIndex) {
            0 -> st.releases.isEmpty()
            1 -> st.workflowRuns.isEmpty()
            2 -> st.branches.isEmpty()
            3 -> st.secrets.isEmpty()
            else -> false
        }
        if (needsInitial) {
            refreshActiveWorkflowTab()
        }
    }

    fun selectWorkflowRepo(repo: GitHubRepo) {
        selectRepositoryGlobally(repo, source = "workflows")
    }

    fun syncSelectedRepoToWorkflows(repo: GitHubRepo, tabIndex: Int = 3) {
        _workflowsState.update { it.copy(selectedTab = tabIndex, hasInitialized = true) }
        selectRepositoryGlobally(repo, source = "workflows")
    }

    fun syncWorkflowBranchSelection(branchName: String) {
        val wfRepo = _workflowsState.value.selectedRepo
        _workflowsState.update { it.copy(selectedBranch = branchName) }
        if (wfRepo != null && _explorerState.value.selectedRepo?.fullName == wfRepo.fullName) {
            _explorerState.update { it.copy(selectedBranch = branchName, currentPath = "") }
            fetchExplorerDirectory(wfRepo, branchName, "", forceNetwork = true) {}
        }
    }

    fun setWorkflowDefaultBranch(
        branchName: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        val repo = _workflowsState.value.selectedRepo ?: return
        val owner = repo.fullName.substringBefore('/')
        viewModelScope.launch {
            _workflowsState.update {
                it.copy(operationProgress = OperationProgressState(true, "Mengubah default branch ke $branchName...", 35))
            }
            repository.setDefaultBranch(owner, repo.name, branchName).fold(
                onSuccess = {
                    val updatedRepo = repo.copy(defaultBranch = branchName)
                    _workflowsState.update { st ->
                        st.copy(
                            selectedRepo = updatedRepo,
                            selectedBranch = branchName,
                            repos = st.repos.map { if (it.fullName == updatedRepo.fullName) updatedRepo else it },
                            operationProgress = OperationProgressState()
                        )
                    }
                    if (_explorerState.value.selectedRepo?.fullName == updatedRepo.fullName) {
                        _explorerState.update { st ->
                            st.copy(
                                selectedRepo = updatedRepo,
                                repos = st.repos.map { if (it.fullName == updatedRepo.fullName) updatedRepo else it }
                            )
                        }
                    }
                    onSuccess()
                },
                onFailure = {
                    _workflowsState.update { it.copy(operationProgress = OperationProgressState()) }
                    onError(it.localizedMessage ?: "Gagal mengatur default branch")
                }
            )
        }
    }

    fun deleteWorkflowBranch(
        branchName: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        val repo = _workflowsState.value.selectedRepo ?: return
        val owner = repo.fullName.substringBefore('/')
        viewModelScope.launch {
            _workflowsState.update {
                it.copy(operationProgress = OperationProgressState(true, "Menghapus branch $branchName...", 45))
            }
            repository.deleteBranch(owner, repo.name, branchName).fold(
                onSuccess = {
                    _workflowsState.update { st ->
                        val nextBranches = st.branches.filterNot { it.name == branchName }
                        val nextActive = if (st.selectedBranch == branchName) repo.defaultBranch else st.selectedBranch
                        st.copy(
                            branches = nextBranches,
                            selectedBranch = nextActive,
                            operationProgress = OperationProgressState()
                        )
                    }
                    onSuccess()
                },
                onFailure = {
                    _workflowsState.update { it.copy(operationProgress = OperationProgressState()) }
                    onError(it.localizedMessage ?: "Gagal menghapus branch")
                }
            )
        }
    }

    fun refreshActiveWorkflowTab(onError: (String) -> Unit = {}, onSuccess: () -> Unit = {}) {
        val repo = _workflowsState.value.selectedRepo ?: return
        lastScreenAutoRefreshAt["workflow_release"] = System.currentTimeMillis()
        val tab = _workflowsState.value.selectedTab
        val owner = repo.fullName.substringBefore('/')
        val tabLabel = when (tab) {
            0 -> "Memuat daftar Releases..."
            1 -> "Memuat Workflow Runs..."
            2 -> "Memuat daftar Branches..."
            else -> "Memuat Actions Secrets..."
        }

        viewModelScope.launch {
            _workflowsState.update {
                it.copy(
                    isLoading = true,
                    operationProgress = OperationProgressState(true, tabLabel, 35)
                )
            }
            when (tab) {
                0 -> {
                    repository.getReleases(owner, repo.name).fold(
                        onSuccess = { list ->
                            _workflowsState.update {
                                it.copy(releases = list, isLoading = false, operationProgress = OperationProgressState())
                            }
                            onSuccess()
                        },
                        onFailure = { err ->
                            _workflowsState.update {
                                it.copy(isLoading = false, operationProgress = OperationProgressState())
                            }
                            onError(err.localizedMessage ?: "Gagal memuat releases")
                        }
                    )
                }
                1 -> {
                    repository.getWorkflowRuns(owner, repo.name).fold(
                        onSuccess = { runs ->
                            _workflowsState.update {
                                it.copy(workflowRuns = runs, isLoading = false, operationProgress = OperationProgressState())
                            }
                            evaluateWorkflowPolling(runs)
                            onSuccess()
                        },
                        onFailure = { err ->
                            _workflowsState.update {
                                it.copy(isLoading = false, operationProgress = OperationProgressState())
                            }
                            onError(err.localizedMessage ?: "Gagal memuat workflow runs")
                        }
                    )
                }
                2 -> {
                    repository.getBranches(owner, repo.name).fold(
                        onSuccess = { branchList ->
                            _workflowsState.update {
                                it.copy(branches = branchList, isLoading = false, operationProgress = OperationProgressState())
                            }
                            onSuccess()
                        },
                        onFailure = { err ->
                            _workflowsState.update {
                                it.copy(isLoading = false, operationProgress = OperationProgressState())
                            }
                            onError(err.localizedMessage ?: "Gagal memuat branches")
                        }
                    )
                }
                3 -> {
                    repository.getRepoSecrets(owner, repo.name).fold(
                        onSuccess = { secretList ->
                            _workflowsState.update {
                                it.copy(secrets = secretList, isLoading = false, operationProgress = OperationProgressState())
                            }
                            onSuccess()
                        },
                        onFailure = { err ->
                            _workflowsState.update {
                                it.copy(isLoading = false, operationProgress = OperationProgressState())
                            }
                            onError(err.localizedMessage ?: "Gagal memuat Actions Secrets")
                        }
                    )
                }
            }
        }
    }

    fun upsertWorkflowSecret(
        secretName: String,
        secretValue: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        val repo = _workflowsState.value.selectedRepo ?: return
        val owner = repo.fullName.substringBefore('/')
        viewModelScope.launch {
            _workflowsState.update {
                it.copy(operationProgress = OperationProgressState(true, "Mengenkripsi & menyimpan $secretName...", 45))
            }
            repository.upsertRepoSecret(owner, repo.name, secretName, secretValue).fold(
                onSuccess = {
                    _workflowsState.update { it.copy(operationProgress = OperationProgressState()) }
                    refreshActiveWorkflowTab()
                    onSuccess()
                },
                onFailure = { err ->
                    _workflowsState.update { it.copy(operationProgress = OperationProgressState()) }
                    onError(err.localizedMessage ?: "Gagal menyimpan secret")
                }
            )
        }
    }

    fun deleteWorkflowSecret(
        secretName: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        val repo = _workflowsState.value.selectedRepo ?: return
        val owner = repo.fullName.substringBefore('/')
        viewModelScope.launch {
            _workflowsState.update {
                it.copy(operationProgress = OperationProgressState(true, "Menghapus secret $secretName...", 45))
            }
            repository.deleteRepoSecret(owner, repo.name, secretName).fold(
                onSuccess = {
                    _workflowsState.update { st ->
                        st.copy(
                            secrets = st.secrets.filterNot { it.name.equals(secretName, ignoreCase = true) },
                            operationProgress = OperationProgressState()
                        )
                    }
                    onSuccess()
                },
                onFailure = { err ->
                    _workflowsState.update { it.copy(operationProgress = OperationProgressState()) }
                    onError(err.localizedMessage ?: "Gagal menghapus secret")
                }
            )
        }
    }

    private fun evaluateWorkflowPolling(runs: List<WorkflowRun>) {
        val hasActiveRun = runs.any { it.status == "queued" || it.status == "in_progress" }
        if (hasActiveRun && pollingJob == null) {
            _workflowsState.update { it.copy(isAutoPolling = true) }
            pollingJob = viewModelScope.launch {
                while (true) {
                    delay(5000)
                    val repo = _workflowsState.value.selectedRepo ?: break
                    val owner = repo.fullName.substringBefore('/')
                    val res = repository.getWorkflowRuns(owner, repo.name)
                    if (res.isSuccess) {
                        val updated = res.getOrThrow()
                        _workflowsState.update { it.copy(workflowRuns = updated) }
                        val stillRunning = updated.any { it.status == "queued" || it.status == "in_progress" }
                        if (!stillRunning) break
                    } else {
                        break
                    }
                }
                _workflowsState.update { it.copy(isAutoPolling = false) }
                pollingJob = null
            }
        } else if (!hasActiveRun) {
            pollingJob?.cancel()
            pollingJob = null
            _workflowsState.update { it.copy(isAutoPolling = false) }
        }
    }

    // CI/CD Monitor State & Actions
    fun ensureCiCdInitialized() {
        if (!_cicdState.value.hasInitialized) {
            refreshCiCdRepos()
        }
    }

    fun refreshCiCdRepos(onError: (String) -> Unit = {}) {
        lastScreenAutoRefreshAt["cicd_monitor"] = System.currentTimeMillis()
        viewModelScope.launch {
            _cicdState.update {
                it.copy(
                    isLoadingRuns = true,
                    operationProgress = OperationProgressState(true, "Memuat repositori CI/CD...", 25)
                )
            }
            repository.getRepositories().fold(
                onSuccess = { list ->
                    val prev = _cicdState.value.selectedRepo
                    val target = resolvePreferredRepo(list, prev)
                    _cicdState.update {
                        it.copy(
                            repos = list,
                            selectedRepo = target,
                            hasInitialized = true,
                            isLoadingRuns = false,
                            operationProgress = OperationProgressState()
                        )
                    }
                    if (target != null) {
                        refreshCiCdRuns()
                    }
                },
                onFailure = { err ->
                    _cicdState.update {
                        it.copy(isLoadingRuns = false, operationProgress = OperationProgressState())
                    }
                    onError(err.localizedMessage ?: "Gagal memuat repositori")
                }
            )
        }
    }

    fun selectCiCdRepo(repo: GitHubRepo) {
        selectRepositoryGlobally(repo, source = "cicd")
    }

    fun refreshCiCdAll(
        onProgress: (String, Int) -> Unit = { _, _ -> },
        onDone: (RepoSyncSummary?, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val previousFullNames = collectKnownRepoFullNames()
            _isRefreshingRepos.value = true
            _cicdState.update {
                it.copy(
                    isLoadingRuns = true,
                    operationProgress = OperationProgressState(true, "Menyegarkan daftar repositori...", 18)
                )
            }
            onProgress("Menyegarkan daftar repositori...", 18)

            val rateDeferred = async { repository.fetchRateLimit() }
            val reposResult = repository.getRepositoriesIncremental(forceFull = false)
            rateDeferred.await()

            reposResult.fold(
                onSuccess = { syncRes ->
                    val list = syncRes.items
                    lastRepoListAutoRefreshAt = System.currentTimeMillis()
                    val cfg = repository.dbHelper.configState.value
                    val globalResolved = resolvePreferredRepo(list, _activeGlobalRepo.value)
                    val newRepos = if (previousFullNames.isNotEmpty()) {
                        list.filter { it.fullName !in previousFullNames }.map { it.fullName }
                    } else {
                        emptyList()
                    }
                    val summary = RepoSyncSummary(
                        totalCount = list.size,
                        newRepoNames = newRepos,
                        previousCount = previousFullNames.size,
                        syncOutcome = syncRes.outcome,
                        fetchedCount = syncRes.fetchedCount,
                        updatedCount = syncRes.updatedOrNewCount
                    )

                    val prevSelected = _cicdState.value.selectedRepo
                    val target = if (cfg.enableGlobalRepoSync) globalResolved else resolvePreferredRepo(list, prevSelected)

                    // Sync repositories across all tabs simultaneously
                    _dashboardState.update {
                        it.copy(repos = list, hasInitialized = true)
                    }
                    _explorerState.update { st ->
                        val kept = if (cfg.enableGlobalRepoSync) globalResolved else resolvePreferredRepo(list, st.selectedRepo)
                        st.copy(
                            repos = list,
                            selectedRepo = kept,
                            selectedBranch = kept?.defaultBranch ?: st.selectedBranch,
                            hasLoadedRepos = true
                        )
                    }
                    _uploaderState.update { st ->
                        val kept = if (cfg.enableGlobalRepoSync) globalResolved else resolvePreferredRepo(list, st.selectedExistingRepo)
                        val updatedParts = st.splitParts.map { part ->
                            val keptPartRepo = if (cfg.enableGlobalRepoSync && (part.selectedExistingRepo == null || part.selectedExistingRepo.fullName == st.selectedExistingRepo?.fullName)) {
                                kept
                            } else {
                                part.selectedExistingRepo?.let { s -> list.find { it.fullName == s.fullName } } ?: kept
                            }
                            part.copy(selectedExistingRepo = keptPartRepo)
                        }
                        st.copy(existingRepos = list, selectedExistingRepo = kept, splitParts = updatedParts)
                    }
                    _workflowsState.update { st ->
                        val kept = if (cfg.enableGlobalRepoSync) globalResolved else resolvePreferredRepo(list, st.selectedRepo)
                        st.copy(
                            repos = list,
                            selectedRepo = kept,
                            selectedBranch = kept?.defaultBranch ?: st.selectedBranch,
                            hasInitialized = true
                        )
                    }
                    _cicdState.update {
                        it.copy(
                            repos = list,
                            selectedRepo = target,
                            hasInitialized = true,
                            operationProgress = OperationProgressState(true, "Memuat riwayat GitHub Actions...", 62, target?.fullName ?: "")
                        )
                    }
                    onProgress("Memuat riwayat GitHub Actions...", 62)

                    if (target != null) {
                        val owner = target.fullName.substringBefore('/')
                        repository.getWorkflowRunsIncremental(owner, target.name, forceFull = false).fold(
                            onSuccess = { runsRes ->
                                val runs = runsRes.items
                                val note = when (runsRes.outcome) {
                                    IncrementalSyncOutcome.NOT_MODIFIED_304 -> "Runs tersinkron · 304 Tidak ada perubahan"
                                    IncrementalSyncOutcome.DELTA_MERGED -> "Delta ${runsRes.fetchedCount} run dicek (${runsRes.updatedOrNewCount} berubah)"
                                    IncrementalSyncOutcome.FULL_LOADED -> "Dimuat (${runs.size} runs)"
                                }
                                _cicdState.update {
                                    it.copy(
                                        runs = runs,
                                        isLoadingRuns = false,
                                        syncStatusNote = note,
                                        operationProgress = OperationProgressState()
                                    )
                                }
                                evaluateCiCdPolling(runs)
                                _isRefreshingRepos.value = false
                                onProgress("Selesai!", 100)
                                onDone(summary, null)
                            },
                            onFailure = { err ->
                                _cicdState.update {
                                    it.copy(isLoadingRuns = false, operationProgress = OperationProgressState())
                                }
                                _isRefreshingRepos.value = false
                                onDone(summary, err.localizedMessage ?: "Gagal memuat riwayat CI/CD")
                            }
                        )
                    } else {
                        _cicdState.update {
                            it.copy(runs = emptyList(), isLoadingRuns = false, operationProgress = OperationProgressState())
                        }
                        _isRefreshingRepos.value = false
                        onProgress("Selesai!", 100)
                        onDone(summary, null)
                    }
                },
                onFailure = { err ->
                    _cicdState.update {
                        it.copy(isLoadingRuns = false, operationProgress = OperationProgressState())
                    }
                    _isRefreshingRepos.value = false
                    onDone(null, err.localizedMessage ?: "Gagal menyegarkan repositori CI/CD")
                }
            )
        }
    }

    fun refreshCiCdRuns(onError: (String) -> Unit = {}, onSuccess: () -> Unit = {}) {
        val repo = _cicdState.value.selectedRepo ?: return
        lastScreenAutoRefreshAt["cicd_monitor"] = System.currentTimeMillis()
        val owner = repo.fullName.substringBefore('/')
        viewModelScope.launch {
            _cicdState.update {
                it.copy(
                    isLoadingRuns = true,
                    operationProgress = OperationProgressState(true, "Menyinkronkan riwayat GitHub Actions...", 38)
                )
            }
            repository.getWorkflowRunsIncremental(owner, repo.name, forceFull = false).fold(
                onSuccess = { runsRes ->
                    val runs = runsRes.items
                    val note = when (runsRes.outcome) {
                        IncrementalSyncOutcome.NOT_MODIFIED_304 -> "Runs tersinkron · 304 Tidak ada perubahan"
                        IncrementalSyncOutcome.DELTA_MERGED -> "Delta ${runsRes.fetchedCount} run dicek (${runsRes.updatedOrNewCount} berubah)"
                        IncrementalSyncOutcome.FULL_LOADED -> "Dimuat (${runs.size} runs)"
                    }
                    _cicdState.update {
                        it.copy(
                            runs = runs,
                            isLoadingRuns = false,
                            syncStatusNote = note,
                            operationProgress = OperationProgressState()
                        )
                    }
                    evaluateCiCdPolling(runs)
                    onSuccess()
                },
                onFailure = { err ->
                    _cicdState.update {
                        it.copy(isLoadingRuns = false, operationProgress = OperationProgressState())
                    }
                    onError(err.localizedMessage ?: "Gagal memuat riwayat CI/CD")
                }
            )
        }
    }

    private fun evaluateCiCdPolling(runs: List<WorkflowRun>) {
        val hasActive = runs.any {
            it.status == "queued" || it.status == "in_progress" || it.status == "waiting" || it.status == "pending"
        }
        if (hasActive && cicdPollingJob == null) {
            _cicdState.update { it.copy(isAutoPolling = true) }
            cicdPollingJob = viewModelScope.launch {
                while (true) {
                    delay(5000)
                    val repo = _cicdState.value.selectedRepo ?: break
                    val owner = repo.fullName.substringBefore('/')
                    val res = repository.getWorkflowRuns(owner, repo.name)
                    if (res.isSuccess) {
                        val updated = res.getOrThrow()
                        _cicdState.update { it.copy(runs = updated) }
                        if (!updated.any {
                                it.status == "queued" || it.status == "in_progress" || it.status == "waiting" || it.status == "pending"
                            }) break
                    } else {
                        break
                    }
                }
                _cicdState.update { it.copy(isAutoPolling = false) }
                cicdPollingJob = null
            }
        } else if (!hasActive) {
            cicdPollingJob?.cancel()
            cicdPollingJob = null
            _cicdState.update { it.copy(isAutoPolling = false) }
        }
    }

    fun cancelCiCdRun(
        runId: Long,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        val repo = _cicdState.value.selectedRepo ?: return
        val owner = repo.fullName.substringBefore('/')
        viewModelScope.launch {
            _cicdState.update { it.copy(cancellingRunId = runId) }
            repository.cancelWorkflowRun(owner, repo.name, runId).fold(
                onSuccess = {
                    _cicdState.update { st ->
                        val updatedRuns = st.runs.map { r ->
                            if (r.id == runId) r.copy(status = "completed", conclusion = "cancelled") else r
                        }
                        val updatedSelected = if (st.selectedRun?.id == runId) {
                            st.selectedRun.copy(status = "completed", conclusion = "cancelled")
                        } else st.selectedRun
                        st.copy(
                            runs = updatedRuns,
                            selectedRun = updatedSelected,
                            cancellingRunId = null
                        )
                    }
                    onSuccess()
                    delay(900)
                    refreshCiCdRuns()
                },
                onFailure = { err ->
                    _cicdState.update { it.copy(cancellingRunId = null) }
                    onError(err.localizedMessage ?: "Gagal membatalkan workflow run #$runId")
                }
            )
        }
    }

    fun rerunCiCdRun(
        runId: Long,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        val repo = _cicdState.value.selectedRepo ?: return
        val owner = repo.fullName.substringBefore('/')
        viewModelScope.launch {
            _cicdState.update { it.copy(rerunningRunId = runId) }
            repository.rerunWorkflow(owner, repo.name, runId).fold(
                onSuccess = {
                    _cicdState.update { st ->
                        val updatedRuns = st.runs.map { r ->
                            if (r.id == runId) r.copy(status = "queued", conclusion = null) else r
                        }
                        val updatedSelected = if (st.selectedRun?.id == runId) {
                            st.selectedRun.copy(status = "queued", conclusion = null)
                        } else st.selectedRun
                        st.copy(
                            runs = updatedRuns,
                            selectedRun = updatedSelected,
                            rerunningRunId = null
                        )
                    }
                    onSuccess()
                    delay(1200)
                    refreshCiCdRuns()
                },
                onFailure = { err ->
                    _cicdState.update { it.copy(rerunningRunId = null) }
                    onError(err.localizedMessage ?: "Gagal re-run workflow #$runId")
                }
            )
        }
    }

    fun triggerWorkflowDispatchAndRefresh(
        owner: String,
        repoName: String,
        workflowFileNameOrPath: String,
        branch: String,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.triggerWorkflowDispatch(
                owner = owner,
                repo = repoName,
                workflowIdOrFileName = workflowFileNameOrPath,
                ref = branch
            ).fold(
                onSuccess = {
                    onSuccess()
                    if (_cicdState.value.selectedRepo?.fullName == "$owner/$repoName") {
                        delay(1200)
                        refreshCiCdRuns()
                    }
                },
                onFailure = { err ->
                    onError(err.localizedMessage ?: "Gagal menjalankan workflow")
                }
            )
        }
    }

    fun openCiCdRunDetail(run: WorkflowRun) {
        val repo = _cicdState.value.selectedRepo ?: return
        val owner = repo.fullName.substringBefore('/')
        _cicdState.update {
            it.copy(
                selectedRun = run,
                jobs = emptyList(),
                selectedJobId = null,
                rawJobLog = "",
                indexedJobLog = IndexedLogDocument(),
                isIndexingJobLog = false,
                artifacts = emptyList(),
                extractedArtifactFiles = emptyList(),
                extractedFromArtifactName = null,
                isLoadingJobs = true,
                operationProgress = OperationProgressState(true, "Memuat job & artifak Run #${run.id}...", 25)
            )
        }
        viewModelScope.launch {
            val jobsDeferred = async { repository.getWorkflowJobs(owner, repo.name, run.id) }
            val artDeferred = async { repository.getWorkflowArtifacts(owner, repo.name, run.id) }
            val jobsList = jobsDeferred.await().getOrDefault(emptyList())
            val artList = artDeferred.await().getOrDefault(emptyList())

            _cicdState.update {
                it.copy(
                    jobs = jobsList,
                    artifacts = artList,
                    isLoadingJobs = false,
                    operationProgress = OperationProgressState(true, "Memuat log job...", 65)
                )
            }

            // Auto-load logs of first failed job or first job
            val targetJob = jobsList.firstOrNull { it.conclusion == "failure" } ?: jobsList.firstOrNull()
            if (targetJob != null) {
                loadCiCdJobLog(targetJob.id)
            } else {
                _cicdState.update { it.copy(operationProgress = OperationProgressState()) }
            }
        }
    }

    fun loadCiCdJobLog(jobId: Long, forceReload: Boolean = false, onError: (String) -> Unit = {}) {
        val repo = _cicdState.value.selectedRepo ?: return
        val owner = repo.fullName.substringBefore('/')
        viewModelScope.launch {
            _cicdState.update {
                it.copy(
                    selectedJobId = jobId,
                    isLoadingJobLog = true,
                    isIndexingJobLog = false,
                    operationProgress = OperationProgressState(true, "Mengambil log job #$jobId...", 55)
                )
            }
            repository.getJobLogs(owner, repo.name, jobId, forceReload = forceReload).fold(
                onSuccess = { text ->
                    _cicdState.update {
                        it.copy(
                            rawJobLog = text,
                            isLoadingJobLog = false,
                            isIndexingJobLog = true,
                            operationProgress = OperationProgressState(true, "Mengindeks baris error di latar belakang...", 85)
                        )
                    }
                    val indexed = FastLogProcessor.parseAndIndex(text)
                    _cicdState.update {
                        it.copy(
                            indexedJobLog = indexed,
                            isIndexingJobLog = false,
                            operationProgress = OperationProgressState()
                        )
                    }
                },
                onFailure = { err ->
                    val msg = "Gagal mengambil log job #$jobId: ${err.localizedMessage}"
                    val indexed = FastLogProcessor.parseAndIndex(msg)
                    _cicdState.update {
                        it.copy(
                            rawJobLog = msg,
                            indexedJobLog = indexed,
                            isLoadingJobLog = false,
                            isIndexingJobLog = false,
                            operationProgress = OperationProgressState()
                        )
                    }
                    onError(err.localizedMessage ?: "Gagal memuat log job")
                }
            )
        }
    }

    fun exportLogToTxt(
        repoFullName: String,
        buildName: String,
        runId: Long?,
        jobName: String?,
        rawLog: String,
        indexedDoc: IndexedLogDocument,
        scope: LogTxtDownloadScope,
        onError: (String) -> Unit,
        onSuccess: (record: DownloadRecord, publicPath: String?) -> Unit
    ) {
        viewModelScope.launch {
            repository.saveExportedLogTxt(
                repoFullName = repoFullName,
                buildName = buildName,
                runId = runId,
                jobName = jobName,
                rawLog = rawLog,
                indexedDoc = indexedDoc,
                scope = scope
            ).fold(
                onSuccess = { (rec, pubPath) -> onSuccess(rec, pubPath) },
                onFailure = { err -> onError(err.localizedMessage ?: "Gagal menyimpan file log .txt") }
            )
        }
    }

    fun extractCiCdArtifactToCache(
        artifact: WorkflowArtifact,
        saveExtractedToPublicDownloads: Boolean = true,
        onProgress: (String, Int, String?) -> Unit = { _, _, _ -> },
        onError: (String) -> Unit,
        onSuccess: (files: List<ExtractedArtifactFile>, savedPublicCount: Int) -> Unit
    ) {
        val repo = _cicdState.value.selectedRepo ?: return
        val runId = _cicdState.value.selectedRun?.id
        val owner = repo.fullName.substringBefore('/')
        viewModelScope.launch {
            _cicdState.update {
                it.copy(
                    activeArtifactId = artifact.id,
                    extractedArtifactFiles = emptyList(),
                    operationProgress = OperationProgressState(true, "Mengunduh ${artifact.name}...", 4)
                )
            }
            repository.downloadAndExtractArtifactToCache(
                owner = owner,
                repo = repo.name,
                artifact = artifact,
                onProgress = { stage, pct, detail ->
                    val scaledPct = ProgressMath.fractionPercent(pct, 100, 4, if (saveExtractedToPublicDownloads) 86 else 98)
                    _cicdState.update {
                        it.copy(operationProgress = OperationProgressState(true, stage, scaledPct, detail))
                    }
                    onProgress(stage, scaledPct, detail)
                }
            ).fold(
                onSuccess = { files ->
                    var savedPublicCount = 0
                    if (saveExtractedToPublicDownloads) {
                        val ctx = getApplication<Application>().applicationContext
                        withContext(Dispatchers.IO) {
                            files.forEachIndexed { idx, fileItem ->
                                val src = File(fileItem.localCachePath)
                                if (src.exists()) {
                                    val savePct = ProgressMath.fractionPercent(idx + 1, files.size.coerceAtLeast(1), 88, 99)
                                    val saveMsg = "Menyimpan ${fileItem.name}..."
                                    _cicdState.update {
                                        it.copy(operationProgress = OperationProgressState(true, saveMsg, savePct, fileItem.relativePath))
                                    }
                                    onProgress(saveMsg, savePct, fileItem.relativePath)
                                    repository.saveFileBytesToInternalDownloads(
                                        repoFullName = repo.fullName,
                                        fileName = fileItem.name,
                                        bytes = src.readBytes(),
                                        sourceRunId = runId
                                    )
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                        val pubRes = PublicDownloadsHelper.saveFileToPublicDownloads(
                                            context = ctx,
                                            sourceFile = src,
                                            fileName = fileItem.name
                                        )
                                        if (pubRes.isSuccess) savedPublicCount++
                                    }
                                }
                            }
                        }
                    }
                    _cicdState.update {
                        it.copy(
                            activeArtifactId = null,
                            extractedArtifactFiles = files,
                            extractedFromArtifactName = artifact.name,
                            operationProgress = OperationProgressState()
                        )
                    }
                    onProgress("Selesai!", 100, "${files.size} berkas")
                    onSuccess(files, savedPublicCount)
                },
                onFailure = { err ->
                    _cicdState.update {
                        it.copy(activeArtifactId = null, operationProgress = OperationProgressState())
                    }
                    onError(err.localizedMessage ?: "Gagal mengunduh/ekstrak artifact")
                }
            )
        }
    }

    fun downloadRawCiCdArtifactZip(
        artifact: WorkflowArtifact,
        onProgress: (String, Int, String?) -> Unit = { _, _, _ -> },
        onError: (String) -> Unit,
        onSuccess: (record: DownloadRecord, savedToPublicDownloads: Boolean) -> Unit
    ) {
        val repo = _cicdState.value.selectedRepo ?: return
        val runId = _cicdState.value.selectedRun?.id ?: 0L
        val owner = repo.fullName.substringBefore('/')
        val ctx = getApplication<Application>().applicationContext
        viewModelScope.launch {
            _cicdState.update {
                it.copy(
                    activeRawZipArtifactId = artifact.id,
                    operationProgress = OperationProgressState(true, "Menyiapkan unduhan ${artifact.name}.zip...", 5)
                )
            }
            repository.downloadArtifactToInternalStorage(
                owner = owner,
                repo = repo.name,
                artifact = artifact,
                runId = runId,
                onProgress = { stage, pct, detail ->
                    _cicdState.update {
                        it.copy(operationProgress = OperationProgressState(true, stage, pct, detail))
                    }
                    onProgress(stage, pct, detail)
                }
            ).fold(
                onSuccess = { rec ->
                    var savedPublic = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val pubRes = PublicDownloadsHelper.saveFileToPublicDownloads(
                            context = ctx,
                            sourceFile = File(rec.localPath),
                            fileName = rec.fileName,
                            mimeType = "application/zip"
                        )
                        savedPublic = pubRes.isSuccess
                    }
                    _cicdState.update {
                        it.copy(activeRawZipArtifactId = null, operationProgress = OperationProgressState())
                    }
                    onSuccess(rec, savedPublic)
                },
                onFailure = { err ->
                    _cicdState.update {
                        it.copy(activeRawZipArtifactId = null, operationProgress = OperationProgressState())
                    }
                    onError(err.localizedMessage ?: "Gagal mengunduh file ZIP artifak")
                }
            )
        }
    }

    fun closeCiCdRunDetail() {
        repository.clearCiCdArtifactCache()
        _cicdState.update {
            it.copy(
                selectedRun = null,
                jobs = emptyList(),
                selectedJobId = null,
                rawJobLog = "",
                artifacts = emptyList(),
                activeArtifactId = null,
                activeRawZipArtifactId = null,
                extractedArtifactFiles = emptyList(),
                extractedFromArtifactName = null
            )
        }
    }

    fun clearCiCdCache() {
        repository.clearCiCdArtifactCache()
        _cicdState.update {
            it.copy(
                extractedArtifactFiles = emptyList(),
                extractedFromArtifactName = null
            )
        }
    }

    fun refreshDownloads() {
        repository.dbHelper.refreshDownloads()
    }

    fun registerExtractedArtifactInDownloads(
        repoFullName: String,
        file: ExtractedArtifactFile,
        runId: Long?,
        onDone: (Result<DownloadRecord>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val src = File(file.localCachePath)
                if (!src.exists()) return@withContext Result.failure<DownloadRecord>(IllegalStateException("File cache tidak ditemukan"))
                repository.saveFileBytesToInternalDownloads(repoFullName, file.name, src.readBytes(), runId)
            }
            onDone(res)
        }
    }

    fun publishRunAsRelease(
        run: WorkflowRun,
        tagName: String,
        releaseTitle: String,
        releaseNotes: String,
        prerelease: Boolean,
        onProgress: (String) -> Unit,
        onProgressPercent: (String, Int) -> Unit = { _, _ -> },
        onError: (String) -> Unit,
        onSuccess: (GitHubRelease, Int) -> Unit
    ) {
        val repo = _cicdState.value.selectedRepo ?: run {
            onError("Repositori aktif tidak ditemukan")
            return
        }
        val owner = repo.fullName.substringBefore('/')
        viewModelScope.launch {
            try {
                val msg0 = "Memeriksa artifak build Run #${run.id}..."
                onProgress(msg0)
                onProgressPercent(msg0, 6)
                val artifacts = repository.getWorkflowArtifacts(owner, repo.name, run.id)
                    .getOrElse { err ->
                        onError(err.localizedMessage ?: "Gagal membaca artifak build")
                        return@launch
                    }
                    .filter { !it.expired }

                val attachments = mutableListOf<ReleaseAssetAttachment>()
                for ((aIdx, artifact) in artifacts.withIndex()) {
                    val basePct = ProgressMath.fractionPercent(aIdx, artifacts.size.coerceAtLeast(1), 10, 50)
                    onProgress("Mengekstrak ${artifact.name}.zip untuk mencari .apk...")
                    onProgressPercent("Mengekstrak ${artifact.name}.zip...", basePct)
                    val extracted = repository.downloadAndExtractArtifactToCache(
                        owner = owner,
                        repo = repo.name,
                        artifact = artifact,
                        onProgress = { s, p, _ ->
                            val mapped = ProgressMath.fractionPercent(p, 100, basePct, basePct + 35)
                            onProgressPercent(s, mapped)
                        }
                    ).getOrDefault(emptyList())
                    val apkFiles = extracted.filter { it.isApk }
                    if (apkFiles.isNotEmpty()) {
                        apkFiles.forEach { apk ->
                            attachments.add(
                                ReleaseAssetAttachment(
                                    displayName = apk.name,
                                    localFilePath = apk.localCachePath,
                                    sizeBytes = apk.sizeBytes
                                )
                            )
                        }
                        break
                    }
                }

                if (attachments.isEmpty()) {
                    onProgress("Tidak ada .apk di artifak — membuat Release metadata saja...")
                    onProgressPercent("Membuat Release metadata...", 55)
                }

                val relRes = repository.createReleaseWithAssets(
                    owner = owner,
                    repo = repo.name,
                    tagName = tagName.trim(),
                    name = releaseTitle.trim().ifBlank { tagName.trim() },
                    body = releaseNotes.trim(),
                    prerelease = prerelease,
                    assets = attachments,
                    onProgress = onProgress,
                    onProgressPercent = { s, p ->
                        val mapped = ProgressMath.fractionPercent(p, 100, 55, 100)
                        onProgressPercent(s, mapped)
                    }
                )
                repository.clearCiCdArtifactCache()
                relRes.fold(
                    onSuccess = { rel ->
                        onProgressPercent("Release ${rel.tagName} dipublikasikan!", 100)
                        onSuccess(rel, attachments.size)
                    },
                    onFailure = { err ->
                        onError(err.localizedMessage ?: "Gagal mempublikasikan Release")
                    }
                )
            } catch (e: Exception) {
                repository.clearCiCdArtifactCache()
                onError(e.localizedMessage ?: "Terjadi kesalahan saat Jadikan Release")
            }
        }
    }

    // ==================== GUDANG PROYEK, SMART CACHE & TOKEN AUTO-PING ====================

    fun saveToWarehouse(
        title: String,
        category: WarehouseCategory,
        repoFullName: String = "",
        branch: String = "main",
        targetPath: String = "",
        contentPreview: String = "",
        payloadContent: String = "",
        commitMessage: String = "",
        existingId: Long = 0L,
        onSaved: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val rowId = repository.dbHelper.insertWarehouseItem(
                WarehouseItem(
                    id = existingId,
                    title = title,
                    category = category,
                    repoFullName = repoFullName,
                    branch = branch,
                    targetPath = targetPath,
                    contentPreview = contentPreview.ifBlank { payloadContent.take(220) },
                    payloadContent = payloadContent,
                    commitMessage = commitMessage
                )
            )
            onSaved(rowId)
        }
    }

    fun deleteWarehouseItem(id: Long) {
        viewModelScope.launch {
            repository.dbHelper.deleteWarehouseItem(id)
        }
    }

    fun clearWarehouse() {
        viewModelScope.launch {
            repository.dbHelper.clearWarehouseItems()
        }
    }

    fun refreshPreviewCacheBytes(checkWarning: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = SmartCacheManager.getTotalCacheBytes(getApplication())
            _previewCacheBytes.value = bytes
            if (checkWarning) {
                val limitMb = repository.dbHelper.configState.value.previewCacheLimitMb
                if (SmartCacheManager.exceedsThreshold(bytes, limitMb)) {
                    _showCacheWarningDialog.value = true
                }
            }
        }
    }

    fun dismissCacheWarningDialog() {
        _showCacheWarningDialog.value = false
    }

    fun clearPreviewCache(onDone: (Long) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = SmartCacheManager.clearAllPreviewCache(getApplication())
            _previewCacheBytes.value = 0L
            _showCacheWarningDialog.value = false
            withContext(Dispatchers.Main) {
                onDone(freed)
            }
        }
    }

    fun clearPreviewCacheSynchronously(): Long {
        val freed = SmartCacheManager.clearAllPreviewCache(getApplication())
        _previewCacheBytes.value = 0L
        _showCacheWarningDialog.value = false
        return freed
    }

    fun updatePreviewCacheLimitMb(limitMb: Int) {
        viewModelScope.launch {
            val latest = repository.dbHelper.configState.value
            repository.dbHelper.saveConfig(latest.copy(previewCacheLimitMb = limitMb.coerceIn(25, 2048)))
            refreshPreviewCacheBytes(checkWarning = true)
        }
    }

    fun recordEditorSearchHistory(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val latest = repository.dbHelper.configState.value
            val existing = latest.editorSearchHistoryCsv
                .split('\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != clean }
            val next = (listOf(clean) + existing).take(12).joinToString("\n")
            repository.dbHelper.saveConfig(latest.copy(editorSearchHistoryCsv = next))
        }
    }

    fun updateEditorWordWrapDefault(enabled: Boolean) {
        viewModelScope.launch {
            val latest = repository.dbHelper.configState.value
            repository.dbHelper.saveConfig(latest.copy(editorWordWrapDefault = enabled))
        }
    }

    fun dismissTokenExpiredNotice() {
        _tokenExpiredNotice.value = false
    }

    fun pingGitHubTokenIfDue(
        force: Boolean = false,
        onExpired: () -> Unit = {}
    ) {
        if (!force && !repository.dbHelper.configState.value.enableAutoPingSession) return
        val now = System.currentTimeMillis()
        if (!force && !TokenAutoPingGuard.shouldPing(now)) return
        TokenAutoPingGuard.markPinged(now)
        viewModelScope.launch {
            when (repository.pingTokenRateLimit()) {
                GitHubRepository.TokenPingResult.Expired -> {
                    _tokenExpiredNotice.value = true
                    onExpired()
                }
                GitHubRepository.TokenPingResult.Valid -> {
                    _tokenExpiredNotice.value = false
                }
                else -> Unit
            }
        }
    }
}
