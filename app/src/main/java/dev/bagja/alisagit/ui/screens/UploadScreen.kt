package dev.bagja.alisagit.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.bagja.alisagit.StagingFilesActivity
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.model.FileEntry
import dev.bagja.alisagit.data.model.GitHubRepo
import dev.bagja.alisagit.data.model.SplitBatchPart
import dev.bagja.alisagit.data.model.UploadArchiveMode
import dev.bagja.alisagit.data.model.UserProfile
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.FolderImporter
import dev.bagja.alisagit.util.QuickUploadQueueHelper
import dev.bagja.alisagit.util.StagingOperationsHelper
import dev.bagja.alisagit.util.WorkflowTemplateGenerator
import dev.bagja.alisagit.util.ZipExtractor
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class SourceMode {
    ARCHIVE, SAMPLE, LINK, PASTE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadScreen(
    appViewModel: AppStateViewModel,
    currentUser: UserProfile?,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigate(Screen.Dashboard) }

    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current

    val appConfig by appViewModel.repository.dbHelper.configState.collectAsState()
    val state by appViewModel.uploaderState.collectAsState()
    val quickUploadState by appViewModel.quickUploadState.collectAsState()
    val pendingZipQueue by appViewModel.pendingZipQueue.collectAsState()
    val pendingConflictBatch by appViewModel.pendingConflictBatch.collectAsState()
    val vmIntakeProgress by appViewModel.intakeProgress.collectAsState()

    val sourceMode = remember(state.sourceModeName) {
        runCatching { SourceMode.valueOf(state.sourceModeName) }.getOrDefault(SourceMode.ARCHIVE)
    }

    val isRefreshingReposGlobal by appViewModel.isRefreshingRepos.collectAsState()
    var isScanningRepos by remember { mutableStateOf(false) }
    var isExtracting by remember { mutableStateOf(false) }
    var intakeProgressText by remember { mutableStateOf("") }
    var intakeProgress by remember { mutableStateOf(OperationProgressState()) }

    val activeIntakeProgress = remember(vmIntakeProgress, intakeProgress) {
        if (vmIntakeProgress.isActive) vmIntakeProgress else intakeProgress
    }
    val isIntakeBusy = isExtracting || vmIntakeProgress.isActive

    // Link / Paste transient fields
    var linkUrl by remember { mutableStateOf("") }
    var pastePath by remember { mutableStateOf("README.md") }
    var pasteContent by remember { mutableStateOf("# AlisaGit Project\n\nUploaded via AlisaGit · BY KRUZENLAB - GANDZAR DEVELOPER ⚡\n") }

    var showWrapFolderFallbackDialog by remember { mutableStateOf(false) }
    var showCommitConfirmDialog by remember { mutableStateOf(false) }
    var showSplitCommitConfirmDialog by remember { mutableStateOf(false) }
    var showUnifiedCreateDialog by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Worker starts regardless; notification shows if granted */ }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                appViewModel.reloadStagedFilesFromDb()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        appViewModel.reloadStagedFilesFromDb()
        if (state.existingRepos.isEmpty()) {
            appViewModel.refreshUploaderRepos()
        }
    }

    val normalizedRepoName = remember(state.repoName) {
        state.repoName.trim().replace("\\s+".toRegex(), "-")
    }
    val isRepoNameValid = remember(normalizedRepoName) {
        normalizedRepoName.isNotEmpty() && normalizedRepoName.matches(Regex("^[A-Za-z0-9._-]{1,100}$"))
    }

    val isQuickUploadActive = quickUploadState.isActive
    val isSplitMode = state.splitParts.isNotEmpty()
    val effectiveSplitMode = isSplitMode && !isQuickUploadActive
    val checkedLegacyPaths = remember(quickUploadState.selectedLegacyStagingPaths, state.entries) {
        val valid = state.entries.map { it.path }.toSet()
        quickUploadState.selectedLegacyStagingPaths.filter { it in valid }.toSet()
    }
    val quickSelectedCount = remember(quickUploadState.entries) {
        quickUploadState.entries.count { it.isSelected }
    }
    val chosenEntries = remember(
        state.entries,
        state.assignedPartByPath,
        isSplitMode,
        isQuickUploadActive,
        quickUploadState.entries,
        checkedLegacyPaths
    ) {
        when {
            isQuickUploadActive -> QuickUploadQueueHelper.mergeForPush(
                quickEntries = quickUploadState.entries,
                legacyEntries = state.entries,
                checkedLegacyPaths = checkedLegacyPaths
            )
            isSplitMode -> state.entries.filter { state.assignedPartByPath.containsKey(it.path) }
            else -> state.entries.filter { it.isSelected }
        }
    }
    val chosenTotalBytes = remember(chosenEntries) { chosenEntries.sumOf { it.size } }
    val chosenPathsSignature = remember(chosenEntries) { chosenEntries.map { it.path } }

    LaunchedEffect(appConfig.alwaysUseFileNameInCommit, chosenPathsSignature) {
        if (appConfig.alwaysUseFileNameInCommit && chosenEntries.isNotEmpty()) {
            appViewModel.rotateCommitMessage(filesOverride = chosenEntries)
        }
    }

    val garbageScan = remember(state.entries) {
        appViewModel.scanStagedGarbage()
    }
    val selectedGarbageCount = remember(state.entries, garbageScan) {
        state.entries.count { it.isSelected && it.path in garbageScan.garbagePaths }
    }

    // Folder Summaries for Uploader Tab main card
    val folderSummaries = remember(state.entries) {
        state.entries.groupBy { if (it.path.contains('/')) it.path.substringBeforeLast('/') else "" }
            .entries.map { (folderKey, entries) ->
                FolderSummaryItem(
                    folderKey = folderKey,
                    entries = entries,
                    fileCount = entries.size,
                    totalBytes = entries.sumOf { it.size },
                    allSelected = entries.all { it.isSelected }
                )
            }.sortedBy { it.folderKey }
    }

    fun handleIncomingBatch(
        incoming: List<FileEntry>,
        archiveLabel: String?,
        folderLabel: String?,
        sourceModeName: String?
    ) {
        appViewModel.stageIncomingEntriesWithConflictCheck(
            incoming = incoming,
            archiveLabel = archiveLabel,
            folderLabel = folderLabel,
            sourceModeName = sourceModeName,
            onMerged = { added, _, totalAfter ->
                toastController.showSuccess("$added berkas ditambahkan ke staging (total $totalAfter berkas)")
            },
            onConflictQueued = { batch ->
                toastController.showInfo("${batch.conflictingPaths.size} berkas bentrok nama, pilih Timpa atau Lewati.")
            }
        )
    }

    fun resolveDisplayName(uri: Uri): String {
        var name: String? = null
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = cursor.getString(idx)
                }
            }
        } catch (_: Exception) {}
        return name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "project.zip"
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val displayName = resolveDisplayName(uri)
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            appViewModel.preparePickedFileWithZipChoice(
                uri = uri,
                displayName = displayName,
                mimeType = mimeType,
                sourceLabel = "Upload Biasa",
                onProgress = { label, pct, detail ->
                    toastController.showProgress(label, pct, detail)
                },
                onCompleteNonZipOrAuto = { added, replaced, label, hasConflict ->
                    if (!hasConflict) {
                        toastController.showSuccess(
                            if (replaced > 0) "$added berkas ditambah, $replaced diperbarui ($label)"
                            else "$added berkas ($label) siap di antrean upload!"
                        )
                    }
                },
                onZipAwaitingChoice = {
                    toastController.showInfo("Pilih mode upload untuk $displayName (ZIP Utuh atau Ekstrak).")
                },
                onError = { err ->
                    toastController.showError("Gagal memuat berkas: $err")
                }
            )
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            isExtracting = true
            intakeProgressText = "Memindai struktur folder..."
            intakeProgress = OperationProgressState(isActive = true, stageLabel = "Memindai folder perangkat...", percent = 2)
            toastController.showProgress("Memindai folder perangkat...", 2)

            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val stagingDir = File(
                            appViewModel.repository.getIntakeStagingDir(),
                            "dir_${System.currentTimeMillis()}"
                        ).apply { mkdirs() }
                        FolderImporter.importFolderToStaging(
                            context = context,
                            treeUri = treeUri,
                            stagingDir = stagingDir,
                            removeGit = state.removeGitFolders,
                            includeParentFolder = state.includeParentFolderInPath,
                            smartGitignore = appConfig.enableSmartGitignore,
                            onProgressPercent = { pct, count, relPath, cumulativeBytes ->
                                val label = "Impor $count berkas (${ZipExtractor.formatSize(cumulativeBytes)})"
                                scope.launch {
                                    intakeProgressText = "$label: $relPath"
                                    intakeProgress = OperationProgressState(true, label, pct, relPath)
                                    toastController.showProgress(label, pct, relPath)
                                }
                            }
                        )
                    }
                    handleIncomingBatch(
                        incoming = result.entries,
                        archiveLabel = "Folder: ${result.folderName}",
                        folderLabel = result.folderName,
                        sourceModeName = SourceMode.ARCHIVE.name
                    )
                } catch (e: Exception) {
                    toastController.showError("Gagal memuat folder: ${e.localizedMessage}")
                } finally {
                    isExtracting = false
                    intakeProgressText = ""
                    intakeProgress = OperationProgressState()
                }
            }
        }
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun executeBackgroundPush() {
        requestNotificationPermissionIfNeeded()

        val owner = if (state.repoMode == "new") {
            currentUser?.login ?: "bagja_dev"
        } else {
            state.selectedExistingRepo?.fullName?.substringBefore("/") ?: (currentUser?.login ?: "bagja_dev")
        }

        val targetRepoName = if (state.repoMode == "new") {
            normalizedRepoName
        } else {
            state.selectedExistingRepo?.name ?: ""
        }

        if (targetRepoName.isBlank()) {
            toastController.showError("Pilih atau masukkan nama repositori target!")
            return
        }

        val finalFiles = addGeneratedFiles(
            chosenEntries,
            targetRepoName,
            state.repoDescription,
            state.readmeChoice,
            state.licenseChoice,
            state.gitignoreChoice
        )

        appViewModel.enqueueBackgroundPush(
            owner = owner,
            repoName = targetRepoName,
            isNewRepo = state.repoMode == "new",
            repoDescription = state.repoDescription,
            isPrivate = state.isPrivate,
            branch = state.branchName,
            commitMessage = state.commitMessage,
            filesToPush = finalFiles,
            isQuickUploadBatch = isQuickUploadActive,
            includedLegacyPaths = if (isQuickUploadActive) checkedLegacyPaths else emptySet(),
            onError = { err ->
                toastController.showError("Push gagal: $err")
            },
            onQueued = {
                val msg = if (isQuickUploadActive) {
                    val summary = QuickUploadQueueHelper.summarizePushSelection(
                        quickSelectedCount = quickSelectedCount,
                        legacyCheckedCount = checkedLegacyPaths.size
                    )
                    "Quick Upload berjalan ($summary) · staging tidak dicentang tetap aman"
                } else {
                    "Upload berjalan di background (WakeLock aktif)"
                }
                toastController.showInfo(msg, isLoading = false)
            }
        )
    }

    fun executeSplitBackgroundPush() {
        requestNotificationPermissionIfNeeded()
        appViewModel.enqueueSequentialSplitUpload(
            defaultOwner = currentUser?.login ?: "bagja_dev",
            onError = { err ->
                toastController.showError("Split Batch Push gagal: $err")
            },
            onQueued = { partTotal ->
                toastController.showInfo("$partTotal bagian diantrekan berurutan via WorkManager!", isLoading = false)
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .imePadding()
            .testTag("upload_screen"),
        contentPadding = PaddingValues(
            start = if (tokens.isCompact) 14.dp else 20.dp,
            end = if (tokens.isCompact) 14.dp else 20.dp,
            top = if (tokens.isCompact) 12.dp else 16.dp,
            bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item(key = "upload_header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onNavigate(Screen.Dashboard) }
                        .padding(end = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.rose,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Kembali ke Dashboard", fontSize = 12.sp, color = palette.textMuted)
                }

                Text(
                    text = "ALISAGIT BATCH UPLOADER ⚡",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.rose,
                    letterSpacing = 1.6.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Atomic Single-Tree Push",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = palette.dark
                )
                ThinHighlightText(
                    "Folder-only summary view · Staging Workspace Activity · Auto-Split Batch & WorkManager WakeLock.",
                    color = palette.textMuted
                )
            }
        }

        // Intake Source Card
        item(key = "upload_intake_source") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, palette.border),
                color = palette.cardBg,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Button(
                        onClick = { showUnifiedCreateDialog = true },
                        colors = palette.roseButtonColors(),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_unified_create_upload_btn")
                    ) {
                        Icon(Icons.Default.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Buat File Manual & Upload File (Semua Sumber)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SourceTabButton(
                            label = "Archive",
                            icon = Icons.Default.CloudUpload,
                            isSelected = sourceMode == SourceMode.ARCHIVE,
                            onClick = { appViewModel.updateUploader { it.copy(sourceModeName = SourceMode.ARCHIVE.name) } },
                            testTag = "tab_source_archive"
                        )
                        SourceTabButton(
                            label = "Sample",
                            icon = Icons.Default.Folder,
                            isSelected = sourceMode == SourceMode.SAMPLE,
                            onClick = { appViewModel.updateUploader { it.copy(sourceModeName = SourceMode.SAMPLE.name) } },
                            testTag = "tab_source_sample"
                        )
                        SourceTabButton(
                            label = "Paste",
                            icon = Icons.Default.EditNote,
                            isSelected = sourceMode == SourceMode.PASTE,
                            onClick = { appViewModel.updateUploader { it.copy(sourceModeName = SourceMode.PASTE.name) } },
                            testTag = "tab_source_paste"
                        )
                        SourceTabButton(
                            label = "Link",
                            icon = Icons.Default.Link,
                            isSelected = sourceMode == SourceMode.LINK,
                            onClick = { appViewModel.updateUploader { it.copy(sourceModeName = SourceMode.LINK.name) } },
                            testTag = "tab_source_link"
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text("Mode Pemrosesan Arsip", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = state.archiveMode == UploadArchiveMode.ATOMIC_EXTRACT,
                            onClick = {
                                appViewModel.updateUploader { it.copy(archiveMode = UploadArchiveMode.ATOMIC_EXTRACT) }
                            },
                            label = { Text("Ekstrak & Atomic Push", fontSize = 11.sp) },
                            shape = RoundedCornerShape(14.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.dark,
                                selectedLabelColor = palette.contrastOn(palette.dark)
                            )
                        )
                        FilterChip(
                            selected = state.archiveMode == UploadArchiveMode.RAW_ZIP,
                            onClick = {
                                appViewModel.updateUploader { it.copy(archiveMode = UploadArchiveMode.RAW_ZIP) }
                            },
                            label = { Text("Upload ZIP Utuh", fontSize = 11.sp) },
                            shape = RoundedCornerShape(14.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.dark,
                                selectedLabelColor = palette.contrastOn(palette.dark)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    when (sourceMode) {
                        SourceMode.ARCHIVE -> {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = palette.cream.copy(alpha = 0.5f),
                                border = BorderStroke(1.5.dp, palette.rose.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .testTag("pick_archive_box")
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(palette.palePink),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isIntakeBusy) {
                                            Text(
                                                text = "${activeIntakeProgress.percent}%",
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = palette.rose
                                            )
                                        } else {
                                            Icon(Icons.Default.CloudUpload, null, tint = palette.rose, modifier = Modifier.size(24.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = state.archiveName ?: "Pilih Arsip .ZIP, Berkas, atau Folder Proyek",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = palette.dark
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    if (isIntakeBusy) {
                                        InlineLinearProgressBar(
                                            stageLabel = activeIntakeProgress.stageLabel.ifBlank { intakeProgressText },
                                            percent = activeIntakeProgress.percent,
                                            detailText = activeIntakeProgress.detailText
                                        )
                                    } else {
                                        Text(
                                            text = if (state.archiveName != null) "${state.entries.size} files siap (${ZipExtractor.formatSize(chosenTotalBytes)})"
                                            else "Streaming disk hingga 100 MB/file · 500 MB/batch · 100% tanpa filter ekstensi",
                                            fontSize = 11.sp,
                                            color = palette.textMuted
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                                            enabled = !isIntakeBusy,
                                            colors = palette.primaryButtonColors(),
                                            shape = RoundedCornerShape(14.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("pick_file_zip_btn")
                                        ) {
                                            Icon(Icons.Default.FolderZip, null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Pilih File / ZIP", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        }

                                        OutlinedButton(
                                            onClick = { folderPickerLauncher.launch(null) },
                                            enabled = !isIntakeBusy,
                                            colors = palette.outlinedActionColors(),
                                            shape = RoundedCornerShape(14.dp),
                                            border = palette.outlinedActionBorder(palette.rose, enabled = !isIntakeBusy, width = 1.2.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("pick_folder_btn")
                                        ) {
                                            Icon(
                                                Icons.Default.CreateNewFolder,
                                                null,
                                                tint = if (!isIntakeBusy) palette.readableInk(palette.rose) else LocalContentColor.current,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Pilih Folder", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        }
                                    }

                                    if (!state.selectedFolderName.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = palette.cardBg,
                                            border = BorderStroke(0.5.dp, palette.border),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Sertakan nama folder induk",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = palette.dark
                                                    )
                                                    ThinHighlightText(
                                                        if (state.includeParentFolderInPath) "Path: ${state.selectedFolderName}/..."
                                                        else "Path: langsung ke root repositori"
                                                    )
                                                }
                                                Switch(
                                                    checked = state.includeParentFolderInPath,
                                                    onCheckedChange = { appViewModel.toggleIncludeParentFolder(it) },
                                                    modifier = Modifier.testTag("toggle_include_parent_folder")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        SourceMode.SAMPLE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.cream.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                    .padding(16.dp)
                            ) {
                                Text("Muat Proyek Contoh (AlisaGit Starter + CI/CD)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.dark)
                                Spacer(modifier = Modifier.height(4.dp))
                                ThinHighlightText("Membuat berkas demo Kotlin, JSON, Markdown & .github/workflows/build.yml (if: always() + gradle-build.log).")
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        val workflowYml = WorkflowTemplateGenerator.generateAndroidBuildWorkflow(state.branchName)
                                        val sampleList = listOf(
                                            createEntry(".github/workflows/build.yml", workflowYml),
                                            createEntry("src/main/kotlin/App.kt", "package dev.bagja.alisagit\n\nfun main() {\n    println(\"AlisaGit ready ⚡\")\n}\n"),
                                            createEntry("src/main/resources/config.json", "{\n  \"appName\": \"AlisaGit\",\n  \"author\": \"BY KRUZENLAB - GANDZAR DEVELOPER\",\n  \"version\": \"2.1.0\"\n}\n"),
                                            createEntry("docs/architecture.md", "# AlisaGit Cloud Architecture\n\nAtomic Git tree commit engine — BY KRUZENLAB - GANDZAR DEVELOPER.\n"),
                                            createEntry("README.md", "# AlisaGit\n\nCloud Repository Manager & Batch Uploader.\n")
                                        )
                                        handleIncomingBatch(
                                            incoming = sampleList,
                                            archiveLabel = "alisagit-starter.zip",
                                            folderLabel = null,
                                            sourceModeName = SourceMode.SAMPLE.name
                                        )
                                    },
                                    colors = palette.primaryButtonColors(),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.testTag("load_sample_project_btn")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Muat File Contoh", fontSize = 12.sp)
                                }
                            }
                        }

                        SourceMode.PASTE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.cream.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                    .padding(16.dp)
                            ) {
                                OutlinedTextField(
                                    value = pastePath,
                                    onValueChange = { pastePath = it },
                                    label = { Text("Path File (e.g., .github/workflows/ci.yml)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("paste_path_input")
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = pasteContent,
                                    onValueChange = { pasteContent = it },
                                    label = { Text("Isi Kode / Teks") },
                                    minLines = 4,
                                    maxLines = 8,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("paste_content_input")
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        if (pastePath.isNotBlank()) {
                                            val clean = ZipExtractor.cleanPath(pastePath)
                                            val newEntry = createEntry(clean, pasteContent)
                                            handleIncomingBatch(
                                                incoming = listOf(newEntry),
                                                archiveLabel = null,
                                                folderLabel = null,
                                                sourceModeName = SourceMode.PASTE.name
                                            )
                                            pastePath = ""
                                            pasteContent = ""
                                        }
                                    },
                                    colors = palette.primaryButtonColors(),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.testTag("add_pasted_file_btn")
                                ) {
                                    Text("Tambahkan File", fontSize = 12.sp)
                                }
                            }
                        }

                        SourceMode.LINK -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.cream.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                    .padding(16.dp)
                            ) {
                                OutlinedTextField(
                                    value = linkUrl,
                                    onValueChange = { linkUrl = it },
                                    label = { Text("URL Arsip Langsung (.zip)") },
                                    placeholder = { Text("https://example.com/project.zip") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("link_url_input")
                                )
                                if (isIntakeBusy && sourceMode == SourceMode.LINK) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    InlineLinearProgressBar(
                                        stageLabel = activeIntakeProgress.stageLabel.ifBlank { "Mengunduh arsip dari URL..." },
                                        percent = activeIntakeProgress.percent,
                                        detailText = activeIntakeProgress.detailText
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        if (linkUrl.isNotBlank()) {
                                            appViewModel.prepareUrlLinkWithZipChoice(
                                                url = linkUrl,
                                                onProgress = { lbl, pct, detail ->
                                                    toastController.showProgress(lbl, pct, detail)
                                                },
                                                onCompleteNonZipOrAuto = { added, label, hasConflict ->
                                                    if (!hasConflict) {
                                                        toastController.showSuccess("$added berkas ($label) siap di antrean upload!")
                                                    }
                                                },
                                                onZipAwaitingChoice = {
                                                    toastController.showInfo("Arsip ZIP diunduh. Pilih Upload ZIP Utuh atau Ekstrak.")
                                                },
                                                onError = { err ->
                                                    toastController.showError("Gagal download: $err")
                                                }
                                            )
                                        }
                                    },
                                    enabled = !isIntakeBusy && linkUrl.isNotBlank(),
                                    colors = palette.primaryButtonColors(),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.testTag("fetch_link_btn")
                                ) {
                                    Text(if (isIntakeBusy) "Memproses (${activeIntakeProgress.percent}%)" else "Unduh & Proses", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Smart File Filter (Pre-Scan Sampah Build & Peringatan HTTP 422)
        if (state.entries.isNotEmpty() && (garbageScan.garbagePaths.isNotEmpty() || garbageScan.overLimitPaths.isNotEmpty() || garbageScan.oversizedWarningPaths.isNotEmpty())) {
            item(key = "upload_smart_filter_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.palePink.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, palette.rose.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_file_filter_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CleaningServices, contentDescription = null, tint = palette.rose, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Smart File Filter (Pre-Scan Sampah Build)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.dark
                                )
                                ThinHighlightText(
                                    text = "Deteksi otomatis node_modules/, .gradle/, build/, .git/ & file raksasa anti HTTP 422.",
                                    color = palette.textMuted
                                )
                            }
                        }

                        if (garbageScan.garbagePaths.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Terdeteksi ${garbageScan.garbagePaths.size} berkas sampah (${ZipExtractor.formatSize(garbageScan.garbageBytes)})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.dark,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val unchecked = appViewModel.uncheckGarbagePaths(garbageScan.garbagePaths)
                                        toastController.showSuccess("$unchecked berkas sampah dilepas dari ceklis upload!")
                                    },
                                    enabled = selectedGarbageCount > 0,
                                    colors = palette.primaryButtonColors(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("uncheck_garbage_btn")
                                ) {
                                    Text(
                                        text = if (selectedGarbageCount > 0) "Lepas Ceklis ($selectedGarbageCount)" else "Sudah Bersih",
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        if (garbageScan.overLimitPaths.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Risiko HTTP 422 (>=50 MB): ${garbageScan.overLimitPaths.take(3).joinToString(", ")}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        } else if (garbageScan.oversizedWarningPaths.isNotEmpty()) {
                            ThinHighlightText(
                                text = "⚠️ ${garbageScan.oversizedWarningPaths.size} berkas berukuran >= 25 MB. Pertimbangkan Split Batch atau lepas ceklis jika tidak diperlukan.",
                                color = palette.rose
                            )
                        }
                    }
                }
            }
        }

        // Isolated Quick Upload (Share) Section + Separate Unchecked Legacy Staging Card
        if (isQuickUploadActive) {
            item(key = "quick_upload_isolated_section") {
                QuickUploadIsolatedSection(
                    quickUploadState = quickUploadState,
                    legacyStagingEntries = state.entries,
                    onToggleQuickEntry = appViewModel::toggleQuickUploadEntry,
                    onToggleAllQuickEntries = appViewModel::setAllQuickUploadSelected,
                    onRemoveQuickEntry = { path ->
                        appViewModel.removeQuickUploadEntry(path)
                    },
                    onClearQuickUpload = {
                        appViewModel.clearQuickUploadQueue()
                        toastController.showInfo(
                            if (state.entries.isNotEmpty()) {
                                "Antrean Quick Upload dibersihkan (staging proyek lama tetap aman)"
                            } else {
                                "Antrean Quick Upload dibersihkan"
                            }
                        )
                    },
                    onToggleLegacyEntry = appViewModel::toggleLegacyStagingForQuickUpload,
                    onToggleAllLegacyEntries = appViewModel::setAllLegacyStagingForQuickUpload
                )
            }
        } else if (state.entries.isNotEmpty()) {
            // "Files to push" Card — Consistent Full Inline File Manager or Compact Folder Summary
            item(key = "files_preview_folder_summaries") {
                if (appConfig.enableInlineUploadFileManager) {
                    InlineStagingBrowserSection(
                        appViewModel = appViewModel,
                        entries = state.entries,
                        appConfig = appConfig
                    )
                } else {
                    val rootLooseCount = remember(state.entries) { StagingOperationsHelper.countRootLooseFiles(state.entries) }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, palette.border),
                        color = palette.cardBg,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("files_preview_section")
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Files to push — ${chosenEntries.size} dari ${state.entries.size} (${ZipExtractor.formatSize(chosenTotalBytes)})",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = palette.dark
                                    )
                                    ThinHighlightText("Ringkasan folder staging · Ketuk untuk membuka file manager lengkap.", color = palette.textMuted)
                                }
                                TextButton(
                                    onClick = {
                                        appViewModel.clearAllStagedEntries()
                                        toastController.showSuccess("Staging dibersihkan")
                                    },
                                    colors = palette.textActionColors(MaterialTheme.colorScheme.error),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Reset", fontSize = 10.sp)
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (appConfig.enableWrapToFolderAction && rootLooseCount > 0) {
                                Button(
                                    onClick = { showWrapFolderFallbackDialog = true },
                                    colors = palette.roseButtonColors(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("compact_wrap_root_folder_btn")
                                ) {
                                    Icon(Icons.Default.DriveFolderUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Bungkus Root ke Folder Baru ($rootLooseCount File)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            // Primary Button to Open StagingFilesActivity
                            Button(
                                onClick = {
                                    val intent = Intent(context, StagingFilesActivity::class.java).apply {
                                        putExtra(StagingFilesActivity.EXTRA_INITIAL_PATH, "")
                                        putExtra(StagingFilesActivity.EXTRA_INITIAL_VIEW_MODE, StagingFilesActivity.VIEW_MODE_DIR)
                                    }
                                    context.startActivity(intent)
                                },
                                colors = palette.primaryButtonColors(),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("open_staging_file_manager_btn")
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Buka File Manager & Staging Lengkap ⚡", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Quick Mode Shortcuts: Kerangka Direktori & Semua Berkas
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(context, StagingFilesActivity::class.java).apply {
                                            putExtra(StagingFilesActivity.EXTRA_INITIAL_PATH, "")
                                            putExtra(StagingFilesActivity.EXTRA_INITIAL_VIEW_MODE, StagingFilesActivity.VIEW_MODE_TREE)
                                        }
                                        context.startActivity(intent)
                                    },
                                    colors = palette.outlinedActionColors(),
                                    border = palette.outlinedActionBorder(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("open_staging_tree_btn")
                                ) {
                                    Icon(Icons.Default.AccountTree, contentDescription = null, tint = palette.readableInk(palette.rose), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Kerangka Direktori", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(context, StagingFilesActivity::class.java).apply {
                                            putExtra(StagingFilesActivity.EXTRA_INITIAL_PATH, "")
                                            putExtra(StagingFilesActivity.EXTRA_INITIAL_VIEW_MODE, StagingFilesActivity.VIEW_MODE_ALL)
                                        }
                                        context.startActivity(intent)
                                    },
                                    colors = palette.outlinedActionColors(),
                                    border = palette.outlinedActionBorder(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("open_staging_all_btn")
                                ) {
                                    Icon(Icons.Default.ViewList, contentDescription = null, tint = palette.readableInk(palette.rose), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Semua Folder & Berkas", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Folder-only summary list (compact)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                folderSummaries.forEach { summary ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.cream.copy(alpha = 0.6f),
                                        border = BorderStroke(0.5.dp, palette.border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val intent = Intent(context, StagingFilesActivity::class.java).apply {
                                                    putExtra(StagingFilesActivity.EXTRA_INITIAL_PATH, summary.folderKey)
                                                    putExtra(StagingFilesActivity.EXTRA_INITIAL_VIEW_MODE, StagingFilesActivity.VIEW_MODE_DIR)
                                                }
                                                context.startActivity(intent)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = summary.allSelected,
                                                onCheckedChange = { checked ->
                                                    appViewModel.toggleStagedFolderSelection(summary.folderKey, checked)
                                                },
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(Icons.Default.Folder, contentDescription = null, tint = palette.rose, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (summary.folderKey.isEmpty()) "(root)" else "${summary.folderKey}/",
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.dark,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                ThinHighlightText("${summary.fileCount} file · ${ZipExtractor.formatSize(summary.totalBytes)}")
                                            }
                                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Repository Target Configuration + Auto-Split Batch Toggle & Split Uploader
        item(key = "upload_repo_config") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, palette.border),
                color = palette.cardBg,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Konfigurasi Repositori Target", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = palette.dark)
                            ThinHighlightText("Auto-init repo baru, Auto-Split Batch & checkpoint SQLite.")
                        }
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
                            enabled = !isScanningRepos && !isRefreshingReposGlobal,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("uploader_rescan_repos_btn")
                        ) {
                            Icon(
                                imageVector = if (isScanningRepos || isRefreshingReposGlobal) Icons.Default.HourglassBottom else Icons.Default.Sync,
                                contentDescription = "Scan Ulang Repo",
                                tint = palette.rose
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Auto-Split Batch Toggle & Manual Split Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                appViewModel.addSplitPart()
                                toastController.showSuccess(
                                    if (!isSplitMode) "Mode Split Batch aktif (Bagian 1 & 2 siap!)"
                                    else "Bagian baru ditambahkan!"
                                )
                            },
                            colors = palette.outlinedActionColors(),
                            shape = RoundedCornerShape(14.dp),
                            border = palette.outlinedActionBorder(palette.rose),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = palette.readableInk(palette.rose), modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isSplitMode) "+ Tambah Bagian (${state.splitParts.size})" else "+ Tambah Bagian (Split Batch)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // Auto-Split Toggle / Button
                        Button(
                            onClick = {
                                appViewModel.autoSplitStagedFiles()
                                toastController.showSuccess("Auto-Split Batch aktif (25 file / 5MB per batch)!")
                            },
                            colors = palette.primaryButtonColors(),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp).testTag("auto_split_batch_btn")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Auto-Split Batch (25 file / 5MB)", fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (!isSplitMode) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.repoMode == "new",
                                onClick = { appViewModel.updateUploader { it.copy(repoMode = "new") } },
                                label = { Text("Repositori Baru", fontSize = 12.sp) },
                                shape = RoundedCornerShape(20.dp),
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.dark, selectedLabelColor = palette.contrastOn(palette.dark)),
                                modifier = Modifier.testTag("mode_new_repo")
                            )
                            FilterChip(
                                selected = state.repoMode == "existing",
                                onClick = { appViewModel.updateUploader { it.copy(repoMode = "existing") } },
                                label = { Text("Repositori Yang Ada", fontSize = 12.sp) },
                                shape = RoundedCornerShape(20.dp),
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.dark, selectedLabelColor = palette.contrastOn(palette.dark)),
                                modifier = Modifier.testTag("mode_existing_repo")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (state.repoMode == "new") {
                            OutlinedTextField(
                                value = state.repoName,
                                onValueChange = { v -> appViewModel.updateUploader { it.copy(repoName = v) } },
                                label = { Text("Nama Repositori") },
                                placeholder = { Text("e.g. alisagit-cloud-app") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("repo_name_input")
                            )

                            if (state.repoName.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                ThinHighlightText("Target: $normalizedRepoName")
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = state.repoDescription,
                                onValueChange = { v -> appViewModel.updateUploader { it.copy(repoDescription = v) } },
                                label = { Text("Deskripsi Repositori (opsional)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("repo_desc_input")
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Privasi:", fontSize = 12.sp, color = palette.textMuted)
                                FilterChip(
                                    selected = state.isPrivate,
                                    onClick = { appViewModel.updateUploader { it.copy(isPrivate = true) } },
                                    label = { Text("Private", fontSize = 11.sp) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.dark, selectedLabelColor = palette.contrastOn(palette.dark))
                                )
                                FilterChip(
                                    selected = !state.isPrivate,
                                    onClick = { appViewModel.updateUploader { it.copy(isPrivate = false) } },
                                    label = { Text("Public", fontSize = 11.sp) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.dark, selectedLabelColor = palette.contrastOn(palette.dark))
                                )
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SearchableDropdownField(
                                    title = "Pilih Repositori Target",
                                    items = state.existingRepos,
                                    selectedItem = state.selectedExistingRepo,
                                    selectedDisplayText = state.selectedExistingRepo?.fullName ?: "Pilih repositori…",
                                    itemLabel = { it.fullName },
                                    itemSubtitle = { it.description ?: "Default branch: ${it.defaultBranch}" },
                                    itemBadge = { if (it.isPrivate) "Private" else "Public" },
                                    leadingIcon = Icons.Default.Folder,
                                    searchPlaceholder = "🔍 Cari repositori tujuan...",
                                    onSelect = { repo ->
                                        appViewModel.selectRepositoryGlobally(repo, source = "uploader")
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
                                    isRefreshing = isRefreshingReposGlobal,
                                    enableRepoSyncQuickCustomize = true,
                                    configState = appConfig,
                                    onUpdateConfig = appViewModel::updateRepoSyncPreferences,
                                    onOpenAutoRefresh = { appViewModel.refreshRepoPickerIfAllowed(force = false) },
                                    modifier = Modifier.weight(1f),
                                    testTagName = "select_existing_repo_dropdown"
                                )
                                RefreshIconButton(
                                    isRefreshing = isRefreshingReposGlobal,
                                    contentDescription = "Refresh Daftar Repositori",
                                    onClick = {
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
                                    }
                                )
                            }
                            state.selectedExistingRepo?.let { targetRepo ->
                                Spacer(modifier = Modifier.height(6.dp))
                                CopyAndOpenUrlButtons(
                                    url = GitHubLinkBuilder.repoUrl(targetRepo.fullName, targetRepo.htmlUrl),
                                    label = "URL Repo ${targetRepo.name}",
                                    copyText = "Salin Link Repo",
                                    openText = "Buka di Browser",
                                    copyTestTag = "uploader_copy_repo_url_btn",
                                    openTestTag = "uploader_open_repo_url_btn"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = state.branchName,
                            onValueChange = { v -> appViewModel.updateUploader { it.copy(branchName = v) } },
                            label = { Text("Target Branch") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("target_branch_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = state.commitMessage,
                            onValueChange = { v -> appViewModel.updateUploader { it.copy(commitMessage = v) } },
                            label = { Text("Pesan Commit") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        appViewModel.rotateCommitMessage(filesOverride = chosenEntries)
                                        toastController.showSuccess("Pesan commit diganti!")
                                    },
                                    modifier = Modifier.testTag("rotate_commit_message_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shuffle,
                                        contentDescription = "Ganti pesan commit",
                                        tint = palette.readableInk(palette.rose),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("commit_message_input")
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val nextChecked = !appConfig.alwaysUseFileNameInCommit
                                    appViewModel.setAlwaysUseFileNameInCommit(nextChecked, chosenEntries)
                                }
                                .padding(end = 8.dp)
                                .testTag("always_use_filename_commit_row")
                        ) {
                            Checkbox(
                                checked = appConfig.alwaysUseFileNameInCommit,
                                onCheckedChange = { checked ->
                                    appViewModel.setAlwaysUseFileNameInCommit(checked, chosenEntries)
                                },
                                modifier = Modifier.testTag("always_use_filename_commit_checkbox")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Selalu pakai nama file untuk pesan commit",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.dark
                                )
                                Text(
                                    text = "Otomatis gunakan nama file terpilih dengan variasi kata yang berganti-ganti",
                                    fontSize = 10.sp,
                                    color = palette.textMuted,
                                    lineHeight = 13.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    appViewModel.rotateCommitMessage(filesOverride = chosenEntries)
                                    toastController.showSuccess("Pesan commit baru diterapkan!")
                                },
                                colors = palette.outlinedActionColors(),
                                border = palette.outlinedActionBorder(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("smart_commit_btn")
                            ) {
                                Icon(Icons.Default.AutoAwesome, null, tint = palette.readableInk(palette.rose), modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ganti / Smart", fontSize = 10.sp, maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = {
                                    val title = if (state.repoMode == "new") normalizedRepoName.ifEmpty { "alisagit-project" }
                                    else state.selectedExistingRepo?.name ?: "alisagit-project"
                                    val genReadme = """
                                        # $title
                                        > Managed with AlisaGit ⚡
                                        
                                        ## Overview
                                        Automated Cloud Git batch sync containing ${chosenEntries.size} files.
                                        BY KRUZENLAB - GANDZAR DEVELOPER.
                                    """.trimIndent()
                                    appViewModel.updateUploader { cur ->
                                        cur.copy(
                                            readmeChoice = "starter",
                                            entries = cur.entries.filter { it.path != "README.md" } + createEntry("README.md", genReadme)
                                        )
                                    }
                                    toastController.showSuccess("README.md dibuat!")
                                },
                                colors = palette.outlinedActionColors(),
                                border = palette.outlinedActionBorder(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.MenuBook, null, tint = palette.readableInk(palette.rose), modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Gen README", fontSize = 10.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text("Ekstra & Template Berkas", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = palette.dark)
                        Spacer(modifier = Modifier.height(6.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("README", fontSize = 10.sp, color = palette.textMuted)
                                OptionChip(
                                    label = if (state.readmeChoice == "starter") "Starter" else "None",
                                    onClick = {
                                        appViewModel.updateUploader {
                                            it.copy(readmeChoice = if (it.readmeChoice == "starter") "none" else "starter")
                                        }
                                    }
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("License", fontSize = 10.sp, color = palette.textMuted)
                                OptionChip(
                                    label = state.licenseChoice,
                                    onClick = {
                                        val next = when (state.licenseChoice) {
                                            "MIT" -> "Apache 2.0"
                                            "Apache 2.0" -> "GPL 3.0"
                                            "GPL 3.0" -> "None"
                                            else -> "MIT"
                                        }
                                        appViewModel.updateUploader { it.copy(licenseChoice = next) }
                                    }
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(".gitignore", fontSize = 10.sp, color = palette.textMuted)
                                OptionChip(
                                    label = state.gitignoreChoice,
                                    onClick = {
                                        val next = when (state.gitignoreChoice) {
                                            "Node" -> "Java / Gradle"
                                            "Java / Gradle" -> "Python"
                                            "Python" -> "None"
                                            else -> "Node"
                                        }
                                        appViewModel.updateUploader { it.copy(gitignoreChoice = next) }
                                    }
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.splitParts.forEach { part ->
                                val entryByPath = state.entries.associateBy { it.path }
                                val filesInPart = state.assignedPartByPath.entries.filter { it.value == part.partIndex }.mapNotNull { entryByPath[it.key] }
                                SplitBatchPartCard(
                                    part = part,
                                    fileCount = filesInPart.size,
                                    totalBytes = filesInPart.sumOf { it.size },
                                    existingRepos = state.existingRepos,
                                    canRemove = part.partIndex >= 2,
                                    isRefreshingRepos = isRefreshingReposGlobal,
                                    configState = appConfig,
                                    onUpdateConfig = appViewModel::updateRepoSyncPreferences,
                                    onOpenAutoRefresh = { appViewModel.refreshRepoPickerIfAllowed(force = false) },
                                    onGlobalRepoSelected = { repo ->
                                        if (part.partIndex == 1 && appConfig.enableGlobalRepoSync) {
                                            appViewModel.selectRepositoryGlobally(repo, source = "uploader")
                                        }
                                    },
                                    onRefreshRepos = {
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
                                    onUpdate = { transform -> appViewModel.updateSplitPart(part.partIndex, transform) },
                                    onRemove = { appViewModel.removeSplitPart(part.partIndex) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            appViewModel.updateUploader { it.copy(removeGitFolders = !it.removeGitFolders) }
                        }
                    ) {
                        Checkbox(
                            checked = state.removeGitFolders,
                            onCheckedChange = { checked -> appViewModel.updateUploader { it.copy(removeGitFolders = checked) } },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Buang folder .git internal saat ekstrak (ekstensi lain tetap 100% lolos)",
                            fontSize = 11.sp,
                            color = palette.dark
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    val canStartSingle = !state.isUploading && chosenEntries.isNotEmpty() && (state.repoMode != "new" || isRepoNameValid)
                    val canStartSplit = !state.isUploading && state.assignedPartByPath.isNotEmpty()

                    Button(
                        onClick = {
                            if (effectiveSplitMode) showSplitCommitConfirmDialog = true
                            else showCommitConfirmDialog = true
                        },
                        enabled = if (effectiveSplitMode) canStartSplit else canStartSingle,
                        colors = palette.primaryButtonColors(),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("push_to_github_btn")
                    ) {
                        if (state.isUploading) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${state.progressPercent.coerceIn(0, 100)}% · ${state.stageText.ifEmpty { "Upload Berjalan…" }}",
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            val btnLabel = when {
                                isQuickUploadActive -> {
                                    val summary = if (checkedLegacyPaths.isNotEmpty()) {
                                        "$quickSelectedCount + ${checkedLegacyPaths.size} staging"
                                    } else {
                                        "$quickSelectedCount file"
                                    }
                                    "Push Quick Upload ($summary) ⚡"
                                }
                                effectiveSplitMode -> "Push Berurutan (${state.splitParts.size} Bagian) ⚡"
                                else -> "Push Background ke GitHub ⚡"
                            }
                            Text(
                                text = btnLabel,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (state.isUploading || state.progressPercent > 0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { (state.progressPercent.coerceIn(0, 100)) / 100f },
                            color = palette.accent,
                            trackColor = palette.palePink,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(state.stageText, fontSize = 11.sp, color = palette.rose, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("${state.progressPercent}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                        }
                    }
                }
            }
        }

        item(key = "upload_footer") {
            Spacer(modifier = Modifier.height(4.dp))
            AttributionFooter()
        }
    }

    // Modal: Pending ZIP Choice Confirmation (Shared across Share/Quick Upload, File Picker & URL Link)
    if (pendingZipQueue.isNotEmpty()) {
        val headZip = pendingZipQueue.first()
        ZipChoiceConfirmationDialog(
            pendingItem = headZip,
            totalInQueue = pendingZipQueue.size,
            initialSmartGitignore = appConfig.enableSmartGitignore,
            onChooseExtract = { applyAll, smartIgnore ->
                appViewModel.resolvePendingZipChoice(
                    extractZip = true,
                    applyToAll = applyAll,
                    smartGitignoreOverride = smartIgnore,
                    onProgress = { stage, pct, detail ->
                        toastController.showProgress(stage, pct, detail)
                    },
                    onDone = { processed, modeLabel, hasConflict ->
                        if (!hasConflict) {
                            toastController.showSuccess("$modeLabel siap di antrean (${processed.size} file)!")
                        }
                    },
                    onError = { err ->
                        toastController.showError(err)
                    }
                )
            },
            onChooseRawZip = { applyAll ->
                appViewModel.resolvePendingZipChoice(
                    extractZip = false,
                    applyToAll = applyAll,
                    onProgress = { stage, pct, detail ->
                        toastController.showProgress(stage, pct, detail)
                    },
                    onDone = { _, modeLabel, hasConflict ->
                        if (!hasConflict) {
                            toastController.showSuccess("$modeLabel siap di antrean upload!")
                        }
                    },
                    onError = { err ->
                        toastController.showError(err)
                    }
                )
            },
            onCancel = { cancelAll ->
                appViewModel.cancelPendingZipChoice(cancelAll = cancelAll)
                toastController.showInfo(if (cancelAll) "Semua antrean ZIP dibatalkan" else "Arsip ZIP dilewati")
            }
        )
    }

    // Modal: Fallback Wrap Root Loose Files Dialog (when compact summary mode is active)
    if (showWrapFolderFallbackDialog) {
        val rootLooseCount = remember(state.entries) { StagingOperationsHelper.countRootLooseFiles(state.entries) }
        val sampleFile = remember(state.entries) {
            state.entries.firstOrNull { StagingOperationsHelper.isLooseRootFile(it.path) }?.path
        }
        WrapToFolderDialog(
            rootLooseCount = rootLooseCount,
            sampleFileName = sampleFile,
            onConfirmWrap = { targetFolder ->
                showWrapFolderFallbackDialog = false
                appViewModel.wrapRootLooseFilesIntoFolder(targetFolder).fold(
                    onSuccess = { res ->
                        toastController.showSuccess("${res.movedCount} file root dibungkus ke folder '${res.destinationFolder}/'")
                    },
                    onFailure = { err ->
                        toastController.showError(err.localizedMessage ?: "Gagal membungkus file root")
                    }
                )
            },
            onDismiss = { showWrapFolderFallbackDialog = false }
        )
    }

    // Modal: Pending conflict resolution when adding archive/share/picker files
    if (pendingConflictBatch != null) {
        val batch = pendingConflictBatch!!
        UniversalConfirmDialog(
            title = "${batch.conflictingPaths.size} Berkas Sudah Ada di Staging",
            message = "Apakah Anda ingin menimpa berkas dengan nama yang sama (${batch.conflictingPaths.take(3).joinToString(", ")}) atau melewatinya?",
            confirmText = "Timpa yang Ada",
            cancelText = "Lewati Konflik",
            onConfirm = {
                val (added, replaced) = appViewModel.applyStagedEntriesMerge(
                    incoming = batch.entries,
                    replaceConflicts = true,
                    archiveName = batch.archiveName,
                    folderName = batch.folderName,
                    sourceModeName = batch.sourceModeName
                )
                appViewModel.clearPendingConflictBatch()
                toastController.showSuccess("$added ditambah, $replaced diperbarui di staging")
            },
            onDismiss = {
                val (added, _) = appViewModel.applyStagedEntriesMerge(
                    incoming = batch.entries,
                    replaceConflicts = false,
                    archiveName = batch.archiveName,
                    folderName = batch.folderName,
                    sourceModeName = batch.sourceModeName
                )
                appViewModel.clearPendingConflictBatch()
                toastController.showInfo("$added berkas baru ditambahkan (konflik dilewati)")
            }
        )
    }

    // Modal: Confirmation for Single Background Push
    if (showCommitConfirmDialog) {
        val targetName = if (state.repoMode == "new") normalizedRepoName else state.selectedExistingRepo?.fullName ?: "repo"
        val confirmMessage = if (isQuickUploadActive) {
            val summary = QuickUploadQueueHelper.summarizePushSelection(
                quickSelectedCount = quickSelectedCount,
                legacyCheckedCount = checkedLegacyPaths.size
            )
            val keptLegacyCount = (state.entries.size - checkedLegacyPaths.size).coerceAtLeast(0)
            val keptNote = if (keptLegacyCount > 0) {
                " $keptLegacyCount item staging lama yang tidak dicentang akan tetap tersimpan aman."
            } else ""
            "Push $summary ke $targetName (branch: ${state.branchName})?$keptNote"
        } else {
            "Push ${chosenEntries.size} berkas ke $targetName (branch: ${state.branchName}) via WorkManager & WakeLock anti-putus?"
        }
        UniversalConfirmDialog(
            title = if (isQuickUploadActive) "Konfirmasi Quick Upload" else "Konfirmasi Background Batch Push",
            message = confirmMessage,
            confirmText = "Push Sekarang",
            onConfirm = { executeBackgroundPush() },
            onDismiss = { showCommitConfirmDialog = false }
        )
    }

    // Modal: Confirmation for Sequential Split Batch Push
    if (showSplitCommitConfirmDialog) {
        val activeParts = state.splitParts.filter { part ->
            val entryByPath = state.entries.associateBy { it.path }
            state.assignedPartByPath.entries.any { it.value == part.partIndex && entryByPath.containsKey(it.key) }
        }
        UniversalConfirmDialog(
            title = "Konfirmasi Split Batch Berurutan",
            message = "WorkManager akan mem-push ${activeParts.size} bagian secara berurutan di latar belakang.",
            confirmText = "Jalankan Berurutan",
            onConfirm = { executeSplitBackgroundPush() },
            onDismiss = { showSplitCommitConfirmDialog = false }
        )
    }

    // Modal: Unified Create Manual + Templates + Device + URL/ZIP/Repo Dialog
    if (showUnifiedCreateDialog) {
        val existingPathsLower = remember(state.entries) {
            state.entries.map { it.path.lowercase() }.toSet()
        }
        val projectTitle = remember(state.repoMode, normalizedRepoName, state.selectedExistingRepo) {
            if (state.repoMode == "new") normalizedRepoName.ifEmpty { "alisagit-project" }
            else state.selectedExistingRepo?.name ?: "alisagit-project"
        }
        UnifiedCreateUploadDialog(
            repository = appViewModel.repository,
            projectName = projectTitle,
            initialBranch = state.branchName,
            existingRepoPathsLower = existingPathsLower,
            removeGitFolders = state.removeGitFolders,
            onToggleRemoveGit = { checked ->
                appViewModel.updateUploader { it.copy(removeGitFolders = checked) }
            },
            onBranchChanged = { nextBranch ->
                appViewModel.updateUploader { it.copy(branchName = nextBranch) }
            },
            onSendAllToUploader = { entries, branch, commitMsg, skippedCount ->
                showUnifiedCreateDialog = false
                if (entries.isEmpty()) {
                    toastController.showInfo("Semua file dilewati ($skippedCount bentrok).")
                    return@UnifiedCreateUploadDialog
                }
                val (added, replaced) = appViewModel.applyStagedEntriesMerge(
                    incoming = entries,
                    replaceConflicts = true,
                    sourceModeName = state.sourceModeName
                )
                appViewModel.updateUploader { cur ->
                    cur.copy(
                        branchName = branch,
                        commitMessage = if (commitMsg.isNotBlank()) commitMsg else cur.commitMessage
                    )
                }
                val summary = buildList {
                    if (added > 0) add("$added baru")
                    if (replaced > 0) add("$replaced diperbarui")
                    if (skippedCount > 0) add("$skippedCount dilewati")
                }.joinToString(", ")
                toastController.showSuccess("Antrean Uploader siap: $summary!")
            },
            onDismiss = { showUnifiedCreateDialog = false }
        )
    }

    // Success dialog
    if (state.lastSuccessResult != null) {
        val res = state.lastSuccessResult!!
        AlertDialog(
            onDismissRequest = { appViewModel.updateUploader { it.copy(lastSuccessResult = null) } },
            title = {
                Text(
                    text = "Commit Sukses! ⚡",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = palette.dark
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Berhasil mengirim ${res.fileCount} file ke ${res.fullName}.", fontSize = 13.sp, color = palette.dark)
                    ThinHighlightText("Commit SHA: ${res.commitSha?.take(8) ?: "unknown"}")
                    ThinHighlightText("Transaksi background atomic tree selesai & dicatat ke SQLite.")

                    val fullRepo = res.fullName ?: ""
                    val resolvedCommitUrl = GitHubLinkBuilder.commitUrl(fullRepo, res.commitSha, res.htmlUrl)
                    val resolvedRepoUrl = GitHubLinkBuilder.repoUrl(fullRepo, res.repoUrl)
                    if (fullRepo.isNotBlank()) {
                        HorizontalDivider(color = palette.border)
                        Text("Tautan Commit:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                        CopyAndOpenUrlButtons(
                            url = resolvedCommitUrl,
                            label = "URL Commit",
                            copyText = "Salin URL Commit",
                            openText = "Buka Commit",
                            copyTestTag = "commit_success_copy_url_btn",
                            openTestTag = "commit_success_open_url_btn"
                        )
                        Text("Tautan Repositori:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                        CopyAndOpenUrlButtons(
                            url = resolvedRepoUrl,
                            label = "URL Repo",
                            copyText = "Salin URL Repo",
                            openText = "Buka Repo",
                            copyTestTag = "commit_success_copy_repo_btn",
                            openTestTag = "commit_success_open_repo_btn"
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { appViewModel.updateUploader { it.copy(lastSuccessResult = null) } },
                    colors = palette.primaryButtonColors(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Selesai")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        appViewModel.updateUploader { it.copy(lastSuccessResult = null) }
                        onNavigate(Screen.RepoExplorer)
                    },
                    colors = palette.textActionColors(palette.rose)
                ) {
                    Text("Lihat di File Manager")
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = palette.opaqueModalBg(0.97f)
        )
    }
}

private data class FolderSummaryItem(
    val folderKey: String,
    val entries: List<FileEntry>,
    val fileCount: Int,
    val totalBytes: Long,
    val allSelected: Boolean
)

@Composable
private fun SplitBatchPartCard(
    part: SplitBatchPart,
    fileCount: Int,
    totalBytes: Long,
    existingRepos: List<GitHubRepo>,
    canRemove: Boolean,
    isRefreshingRepos: Boolean = false,
    configState: AppConfigEntity? = null,
    onUpdateConfig: (((AppConfigEntity) -> AppConfigEntity) -> Unit)? = null,
    onOpenAutoRefresh: (() -> Unit)? = null,
    onGlobalRepoSelected: ((GitHubRepo) -> Unit)? = null,
    onRefreshRepos: (() -> Unit)? = null,
    onUpdate: ((SplitBatchPart) -> SplitBatchPart) -> Unit,
    onRemove: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.cream.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("split_part_card_${part.partIndex}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThinHighlightBadge("Bagian ${part.partIndex}", badgeColor = palette.dark)
                    ThinHighlightText("$fileCount file (${ZipExtractor.formatSize(totalBytes)})", color = palette.rose)
                }
                if (canRemove) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("remove_split_part_${part.partIndex}")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Hapus Bagian ${part.partIndex}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = part.repoMode == "new",
                    onClick = { onUpdate { it.copy(repoMode = "new") } },
                    label = { Text("Repo Baru", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.dark, selectedLabelColor = palette.contrastOn(palette.dark))
                )
                FilterChip(
                    selected = part.repoMode == "existing",
                    onClick = { onUpdate { it.copy(repoMode = "existing") } },
                    label = { Text("Repo Yang Ada", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.dark, selectedLabelColor = palette.contrastOn(palette.dark))
                )
            }

            if (part.repoMode == "new") {
                OutlinedTextField(
                    value = part.repoName,
                    onValueChange = { v -> onUpdate { it.copy(repoName = v) } },
                    label = { Text("Nama Repo Baru Bagian ${part.partIndex}") },
                    singleLine = true,
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Privasi:", fontSize = 11.sp, color = palette.textMuted)
                    FilterChip(
                        selected = part.isPrivate,
                        onClick = { onUpdate { it.copy(isPrivate = true) } },
                        label = { Text("Private", fontSize = 10.sp) }
                    )
                    FilterChip(
                        selected = !part.isPrivate,
                        onClick = { onUpdate { it.copy(isPrivate = false) } },
                        label = { Text("Public", fontSize = 10.sp) }
                    )
                }
            } else {
                SearchableDropdownField(
                    title = "Pilih Repo Bagian ${part.partIndex}",
                    items = existingRepos,
                    selectedItem = part.selectedExistingRepo,
                    selectedDisplayText = part.selectedExistingRepo?.fullName ?: "Pilih repositori…",
                    itemLabel = { it.fullName },
                    itemSubtitle = { "Default: ${it.defaultBranch}" },
                    itemBadge = { if (it.isPrivate) "Private" else "Public" },
                    leadingIcon = Icons.Default.Folder,
                    searchPlaceholder = "🔍 Cari repositori...",
                    onSelect = { repo ->
                        onUpdate { it.copy(selectedExistingRepo = repo, branchName = repo.defaultBranch) }
                        onGlobalRepoSelected?.invoke(repo)
                    },
                    onRefresh = onRefreshRepos,
                    isRefreshing = isRefreshingRepos,
                    enableRepoSyncQuickCustomize = true,
                    configState = configState,
                    onUpdateConfig = onUpdateConfig,
                    onOpenAutoRefresh = onOpenAutoRefresh,
                    modifier = Modifier.fillMaxWidth(),
                    testTagName = "split_part_repo_dropdown_${part.partIndex}"
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = part.branchName,
                    onValueChange = { v -> onUpdate { it.copy(branchName = v) } },
                    label = { Text("Branch") },
                    singleLine = true,
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier.weight(0.42f)
                )
                OutlinedTextField(
                    value = part.commitMessage,
                    onValueChange = { v -> onUpdate { it.copy(commitMessage = v) } },
                    label = { Text("Commit Message") },
                    singleLine = true,
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier.weight(0.58f)
                )
            }
        }
    }
}

@Composable
private fun SourceTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalKruzenPalette.current
    val containerColor = if (isSelected) palette.dark else palette.cream
    val contentColor = if (isSelected) {
        palette.contrastOn(palette.dark)
    } else {
        palette.readableInk(palette.dark, containerColor = palette.cream)
    }
    val iconColor = if (isSelected) {
        palette.readableInk(palette.accent, containerColor = palette.dark)
    } else {
        palette.readableInk(palette.rose, containerColor = palette.cream)
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = if (isSelected) null else BorderStroke(1.dp, palette.border),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun OptionChip(label: String, onClick: () -> Unit) {
    val palette = LocalKruzenPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = palette.palePink,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = palette.contrastOn(palette.palePink),
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 8.dp)
        )
    }
}

private fun createEntry(path: String, text: String): FileEntry {
    val bytes = text.toByteArray(Charsets.UTF_8)
    val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
    return FileEntry(
        path = path,
        contentBase64 = base64,
        size = bytes.size.toLong(),
        isSelected = true
    )
}

private fun addGeneratedFiles(
    files: List<FileEntry>,
    repoName: String,
    description: String,
    readme: String,
    license: String,
    gitignore: String
): List<FileEntry> {
    val result = files.toMutableList()
    if (readme != "none" && files.none { it.path.equals("README.md", ignoreCase = true) }) {
        val content = "# $repoName\n\n${description.ifEmpty { "Managed with AlisaGit · BY KRUZENLAB - GANDZAR DEVELOPER ⚡" }}\n"
        result.add(createEntry("README.md", content))
    }
    if (license != "None" && files.none { it.path.equals("LICENSE", ignoreCase = true) }) {
        val text = "MIT License\n\nCopyright (c) 2026 KruzenLab - Gandzar Developer\n\nPermission is hereby granted, free of charge..."
        result.add(createEntry("LICENSE", text))
    }
    if (gitignore != "None" && files.none { it.path == ".gitignore" }) {
        val template = when (gitignore) {
            "Java / Gradle" -> ".gradle/\nbuild/\n*.class\n.idea/\n"
            "Python" -> "__pycache__/\n*.py[cod]\n.venv/\nvenv/\n"
            else -> "node_modules/\n.env\ndist/\nbuild/\n"
        }
        result.add(createEntry(".gitignore", template))
    }
    return result
}
