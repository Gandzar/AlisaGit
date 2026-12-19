package dev.bagja.alisagit.ui.components

import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.bagja.alisagit.data.model.FileEntry
import dev.bagja.alisagit.data.model.GitTreeNode
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.ConflictResolutionMode
import dev.bagja.alisagit.util.DetectedUrlKind
import dev.bagja.alisagit.util.ExplorerFileActionUtils
import dev.bagja.alisagit.util.FolderImporter
import dev.bagja.alisagit.util.ManualTemplateKind
import dev.bagja.alisagit.util.UnifiedImportUtils
import dev.bagja.alisagit.util.ZipExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private data class UrlErrorBanner(
    val url: String,
    val message: String,
    val suggestedRawUrl: String? = null
)

@Composable
fun UnifiedCreateUploadDialog(
    repository: GitHubRepository,
    projectName: String,
    initialBranch: String,
    initialTargetPrefix: String = "",
    existingRepoPathsLower: Set<String> = emptySet(),
    removeGitFolders: Boolean,
    onToggleRemoveGit: (Boolean) -> Unit,
    onBranchChanged: (String) -> Unit = {},
    directPushLabel: String? = null,
    onDirectPush: ((entries: List<FileEntry>, branch: String, commitMsg: String, skippedCount: Int) -> Unit)? = null,
    onSendAllToUploader: (entries: List<FileEntry>, branch: String, commitMsg: String, skippedCount: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) } // 0=Manual, 1=Perangkat, 2=URL
    var targetBranch by remember(initialBranch) { mutableStateOf(initialBranch.ifBlank { "main" }) }
    var targetFolderPrefix by remember(initialTargetPrefix) { mutableStateOf(initialTargetPrefix) }
    var commitMessage by remember { mutableStateOf("") }

    // Manual inputs
    var manualPath by remember { mutableStateOf("") }
    var manualContent by remember { mutableStateOf("") }
    val selectedTemplates = remember { mutableStateMapOf<ManualTemplateKind, Boolean>() }

    // URL inputs
    var urlInputText by remember { mutableStateOf("") }
    var urlError by remember { mutableStateOf<UrlErrorBanner?>(null) }

    // Shared unified queue combining Manual + Templates + Device + URL/ZIP/Repo
    val queue = remember { mutableStateListOf<UnifiedQueueItem>() }
    var isQueueExpanded by remember { mutableStateOf(true) }

    // Busy / progress state
    var isBusy by remember { mutableStateOf(false) }
    var busyLabel by remember { mutableStateOf("") }
    var busyPercent by remember { mutableIntStateOf(0) }

    // Sub-dialog states
    var pendingArchiveChoice by remember { mutableStateOf<PendingArchiveChoice?>(null) }
    var pendingZipTreeTitle by remember { mutableStateOf("") }
    var pendingZipTreeEntries by remember { mutableStateOf<List<TreePickerEntry>?>(null) }
    var repoBrowserRequest by remember { mutableStateOf<RepoBrowserRequest?>(null) }
    var repoBrowserBranches by remember { mutableStateOf<List<String>>(emptyList()) }
    var repoBrowserSelectedBranch by remember { mutableStateOf("main") }
    var repoBrowserEntries by remember { mutableStateOf<List<TreePickerEntry>>(emptyList()) }
    var repoBrowserLoading by remember { mutableStateOf(false) }
    var previewItem by remember { mutableStateOf<UnifiedQueueItem?>(null) }

    val stagingDir = remember { File(repository.getIntakeStagingDir(), "unified_dialog_cache").apply { mkdirs() } }

    fun resolvedPathOf(item: UnifiedQueueItem): String {
        return UnifiedImportUtils.applyFolderPrefix(targetFolderPrefix, item.targetPath)
    }

    // Detect conflicts against existing repo paths AND duplicate paths inside the queue itself
    val queuePathCounts = remember(queue.toList(), targetFolderPrefix) {
        val counts = HashMap<String, Int>()
        queue.filter { it.isSelected }.forEach { item ->
            val key = resolvedPathOf(item).lowercase()
            if (key.isNotEmpty()) counts[key] = (counts[key] ?: 0) + 1
        }
        counts
    }
    val conflictingIds = remember(queue.toList(), targetFolderPrefix, existingRepoPathsLower, queuePathCounts) {
        queue.filter { item ->
            if (!item.isSelected) return@filter false
            val key = resolvedPathOf(item).lowercase()
            key.isNotEmpty() && (key in existingRepoPathsLower || (queuePathCounts[key] ?: 0) > 1)
        }.map { it.id }.toSet()
    }

    val selectedCount = remember(queue.toList()) { queue.count { it.isSelected } }
    val allSelected = queue.isNotEmpty() && selectedCount == queue.size
    val selectedTotalBytes = remember(queue.toList()) { queue.filter { it.isSelected }.sumOf { it.sizeBytes } }
    val parsedUrlsPreview = remember(urlInputText) { UnifiedImportUtils.parseMultipleUrls(urlInputText) }

    fun addOrReplaceTemplate(kind: ManualTemplateKind, checked: Boolean) {
        selectedTemplates[kind] = checked
        val existingIdx = queue.indexOfFirst { it.source == UnifiedQueueSource.TEMPLATE && it.targetPath.equals(kind.defaultPath, ignoreCase = true) }
        if (checked) {
            val (path, content) = UnifiedImportUtils.buildTemplateContent(kind, projectName, targetBranch)
            val newItem = UnifiedQueueItem(
                targetPath = path,
                displayName = path.substringAfterLast('/'),
                sizeBytes = content.toByteArray(Charsets.UTF_8).size.toLong(),
                source = UnifiedQueueSource.TEMPLATE,
                isSelected = true,
                isEditableText = true,
                textContent = content,
                detectedKind = DetectedUrlKind.RAW_CODE_OR_TEXT
            )
            if (existingIdx >= 0) queue[existingIdx] = newItem else queue.add(0, newItem)
        } else if (existingIdx >= 0) {
            queue.removeAt(existingIdx)
        }
    }

    fun enqueueZipFileForChoice(file: File, displayName: String, source: UnifiedQueueSource, sourceUrl: String? = null) {
        pendingArchiveChoice = PendingArchiveChoice(
            fileName = displayName,
            sizeBytes = file.length(),
            localZipFile = file,
            source = source,
            sourceUrl = sourceUrl
        )
    }

    fun loadGitHubRepoTree(req: RepoBrowserRequest, branchToLoad: String) {
        scope.launch {
            repoBrowserLoading = true
            busyLabel = "Memuat pohon ${req.owner}/${req.repo}@$branchToLoad..."
            busyPercent = 30
            val treeRes = repository.getBranchGitTreeRecursive(req.owner, req.repo, branchToLoad)
            repoBrowserLoading = false
            treeRes.fold(
                onSuccess = { nodes ->
                    val prefix = ExplorerFileActionUtils.sanitizeRelativePath(req.initialSubPath)
                    val filteredBlobs = nodes.filter { node ->
                        node.type.equals("blob", ignoreCase = true) &&
                            (prefix.isEmpty() || node.path.startsWith("$prefix/"))
                    }
                    repoBrowserEntries = filteredBlobs.map { node ->
                        TreePickerEntry(
                            path = node.path,
                            sizeBytes = (node.size ?: 0L).coerceAtLeast(0L),
                            gitNode = node
                        )
                    }.sortedBy { it.path.lowercase() }
                    busyPercent = 100
                },
                onFailure = { err ->
                    urlError = UrlErrorBanner(
                        url = req.originalUrl,
                        message = "Gagal memuat repository GitHub: ${err.localizedMessage}"
                    )
                    repoBrowserRequest = null
                }
            )
        }
    }

    fun openGitHubRepoBrowser(req: RepoBrowserRequest) {
        repoBrowserRequest = req
        repoBrowserEntries = emptyList()
        repoBrowserBranches = emptyList()
        repoBrowserLoading = true
        scope.launch {
            val branchesRes = repository.getBranches(req.owner, req.repo)
            val branchNames = branchesRes.getOrNull()?.map { it.name }.orEmpty()
            val resolvedBranch = req.initialBranch?.takeIf { it.isNotBlank() }
                ?: branchNames.firstOrNull { it == "main" }
                ?: branchNames.firstOrNull { it == "master" }
                ?: branchNames.firstOrNull()
                ?: "main"
            repoBrowserBranches = if (branchNames.isEmpty()) listOf(resolvedBranch) else branchNames
            repoBrowserSelectedBranch = resolvedBranch
            loadGitHubRepoTree(req, resolvedBranch)
        }
    }

    fun fetchAndProcessUrls(urls: List<String>) {
        if (urls.isEmpty()) return
        urlError = null
        scope.launch {
            isBusy = true
            urls.forEachIndexed { idx, rawUrl ->
                val ghParsed = UnifiedImportUtils.parseGitHubRepoUrl(rawUrl)
                if (ghParsed != null && !ghParsed.isBlob) {
                    isBusy = false
                    openGitHubRepoBrowser(
                        RepoBrowserRequest(
                            owner = ghParsed.owner,
                            repo = ghParsed.repo,
                            initialBranch = ghParsed.branch,
                            initialSubPath = ghParsed.subPath,
                            originalUrl = rawUrl
                        )
                    )
                    return@launch
                }

                busyLabel = "Mengambil URL ${idx + 1}/${urls.size}..."
                busyPercent = 10
                val fetchRes = repository.fetchUrlToStagingFile(
                    url = rawUrl,
                    stagingDir = stagingDir,
                    onProgress = { msg, pct, _ ->
                        busyLabel = msg
                        busyPercent = pct
                    }
                )

                fetchRes.fold(
                    onSuccess = { artifact ->
                        if (artifact.detectedKind == DetectedUrlKind.ARCHIVE) {
                            isBusy = false
                            enqueueZipFileForChoice(
                                file = artifact.stagingFile,
                                displayName = artifact.fileName,
                                source = UnifiedQueueSource.URL_ZIP,
                                sourceUrl = artifact.url
                            )
                            return@launch
                        }

                        val isText = UnifiedImportUtils.isEditableTextExtension(artifact.fileName) &&
                            artifact.sizeBytes <= 2L * 1024L * 1024L
                        val loadedText = if (isText) {
                            withContext(Dispatchers.IO) {
                                runCatching { artifact.stagingFile.readText(Charsets.UTF_8) }.getOrNull()
                            }
                        } else null

                        queue.add(
                            UnifiedQueueItem(
                                targetPath = artifact.fileName,
                                displayName = artifact.fileName,
                                sizeBytes = artifact.sizeBytes,
                                source = UnifiedQueueSource.URL_DIRECT,
                                isSelected = true,
                                isEditableText = isText && loadedText != null,
                                textContent = loadedText,
                                localStagingPath = artifact.stagingFile.absolutePath,
                                detectedKind = artifact.detectedKind,
                                mimeType = artifact.contentType,
                                sourceUrl = artifact.url
                            )
                        )
                    },
                    onFailure = { err ->
                        val rawSuggestion = (err as? GitHubRepository.UrlFetchException)?.suggestedRawUrl
                            ?: UnifiedImportUtils.suggestRawUrl(rawUrl)
                        urlError = UrlErrorBanner(
                            url = rawUrl,
                            message = err.localizedMessage ?: "Gagal mengakses URL.",
                            suggestedRawUrl = rawSuggestion
                        )
                    }
                )
            }
            isBusy = false
        }
    }

    val multiFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            var firstZip: Pair<File, String>? = null
            uris.forEachIndexed { idx, uri ->
                val meta = readPickedFileMetadata(context, uri) ?: return@forEachIndexed
                busyLabel = "Memindai ${meta.displayName} (${idx + 1}/${uris.size})..."
                busyPercent = ((idx + 1) * 100) / uris.size

                if (UnifiedImportUtils.isExtractableZip(meta.displayName, meta.mimeType)) {
                    val tempZip = File(stagingDir, "pick_${System.nanoTime()}_${meta.displayName}")
                    val copied = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.use { inp ->
                                FileOutputStream(tempZip).use { out -> inp.copyTo(out) }
                            }
                            tempZip
                        }.getOrNull()
                    }
                    if (copied != null && copied.exists()) {
                        if (firstZip == null) {
                            firstZip = copied to meta.displayName
                        } else {
                            queue.add(
                                UnifiedQueueItem(
                                    targetPath = meta.displayName,
                                    displayName = meta.displayName,
                                    sizeBytes = copied.length(),
                                    source = UnifiedQueueSource.DEVICE,
                                    isSelected = true,
                                    localStagingPath = copied.absolutePath,
                                    detectedKind = DetectedUrlKind.ARCHIVE,
                                    mimeType = meta.mimeType
                                )
                            )
                        }
                        return@forEachIndexed
                    }
                }

                val kind = UnifiedImportUtils.detectUrlKind(meta.displayName, meta.mimeType, meta.displayName)
                val isText = UnifiedImportUtils.isEditableTextExtension(meta.displayName) &&
                    meta.sizeBytes <= 1024L * 1024L
                val textContent = if (isText) {
                    withContext(Dispatchers.IO) {
                        runCatching { String(readUriBytes(context, uri), Charsets.UTF_8) }.getOrNull()
                    }
                } else null

                queue.add(
                    UnifiedQueueItem(
                        targetPath = meta.displayName,
                        displayName = meta.displayName,
                        sizeBytes = meta.sizeBytes,
                        source = UnifiedQueueSource.DEVICE,
                        isSelected = true,
                        isEditableText = isText && textContent != null,
                        textContent = textContent,
                        contentUri = uri,
                        detectedKind = kind,
                        mimeType = meta.mimeType
                    )
                )
            }
            isBusy = false
            firstZip?.let { (file, name) ->
                enqueueZipFileForChoice(file, name, UnifiedQueueSource.DEVICE)
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            busyLabel = "Memindai folder perangkat..."
            busyPercent = 10
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    FolderImporter.importFolderToStaging(
                        context = context,
                        treeUri = treeUri,
                        stagingDir = stagingDir,
                        removeGit = removeGitFolders,
                        includeParentFolder = true,
                        smartGitignore = false,
                        onProgressPercent = { pct, count, path, _ ->
                            busyPercent = pct
                            busyLabel = "Mengimpor ($count): ${path.substringAfterLast('/')}"
                        }
                    )
                }
            }
            isBusy = false
            res.onSuccess { imported ->
                imported.entries.forEach { entry ->
                    val name = entry.path.substringAfterLast('/')
                    queue.add(
                        UnifiedQueueItem(
                            targetPath = entry.path,
                            displayName = name,
                            sizeBytes = entry.size,
                            source = UnifiedQueueSource.DEVICE,
                            isSelected = true,
                            localStagingPath = entry.localStagingPath,
                            detectedKind = UnifiedImportUtils.detectUrlKind(entry.path, null, name)
                        )
                    )
                }
            }.onFailure { err ->
                urlError = UrlErrorBanner(url = "", message = "Gagal membaca folder: ${err.localizedMessage}")
            }
        }
    }

    fun finalizeQueue(invokeDirectPush: Boolean) {
        val chosen = queue.filter { it.isSelected }
        if (chosen.isEmpty()) return
        scope.launch {
            isBusy = true
            busyLabel = "Menyiapkan ${chosen.size} file..."
            busyPercent = 10
            val seenPaths = existingRepoPathsLower.toMutableSet()
            var skippedCount = 0
            val materialized = ArrayList<FileEntry>(chosen.size)

            val buildRes = withContext(Dispatchers.IO) {
                runCatching {
                    chosen.forEachIndexed { idx, item ->
                        val desiredPath = resolvedPathOf(item)
                        val resolved = UnifiedImportUtils.resolveConflictPath(
                            targetPath = desiredPath,
                            existingPathsLower = seenPaths,
                            mode = item.conflictMode
                        )
                        if (resolved == null) {
                            skippedCount++
                        } else {
                            seenPaths.add(resolved.lowercase())
                            materialized.add(item.materializeToFileEntry(context, stagingDir, resolved))
                        }
                        busyPercent = ((idx + 1) * 95) / chosen.size
                    }
                }
            }
            isBusy = false
            buildRes.onSuccess {
                val finalBranch = targetBranch.trim().ifBlank { "main" }
                onBranchChanged(finalBranch)
                if (invokeDirectPush && onDirectPush != null) {
                    onDirectPush(materialized, finalBranch, commitMessage.trim(), skippedCount)
                } else {
                    onSendAllToUploader(materialized, finalBranch, commitMessage.trim(), skippedCount)
                }
            }.onFailure { err ->
                urlError = UrlErrorBanner(url = "", message = "Gagal memproses antrean: ${err.localizedMessage}")
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.opaqueModalBg(0.98f),
            border = BorderStroke(1.dp, palette.modalBorderColor()),
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .testTag("unified_create_upload_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Buat File Manual & Upload File",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.dark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        ThinHighlightText("Gabungkan Manual + Perangkat + URL dalam satu antrean")
                    }
                    IconButton(onClick = { if (!isBusy) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup dialog", tint = palette.dark)
                    }
                }

                // Source tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tabs = listOf(
                        Triple(0, "Manual", Icons.Default.Edit),
                        Triple(1, "Perangkat", Icons.Default.UploadFile),
                        Triple(2, "Import URL", Icons.Default.Link)
                    )
                    tabs.forEach { (idx, label, icon) ->
                        Button(
                            onClick = { activeTab = idx },
                            colors = palette.chipButtonColors(selected = activeTab == idx),
                            border = if (activeTab == idx) null else palette.outlinedActionBorder(),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("unified_tab_$idx")
                        ) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                if (isBusy) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                        InlineLinearProgressBar(stageLabel = busyLabel, percent = busyPercent)
                    }
                }

                // Scrollable body combining active source input + shared unified queue
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Error / CORS Banner
                    if (urlError != null) {
                        item(key = "url_error_banner") {
                            val err = urlError!!
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.error.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, palette.error.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(err.message, fontSize = 11.5.sp, color = palette.readableInk(palette.error))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!err.suggestedRawUrl.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = {
                                                    urlInputText = err.suggestedRawUrl
                                                    urlError = null
                                                    fetchAndProcessUrls(listOf(err.suggestedRawUrl))
                                                },
                                                colors = palette.outlinedActionColors(),
                                                border = palette.outlinedActionBorder(),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Coba Link Raw", fontSize = 11.sp)
                                            }
                                        }
                                        TextButton(
                                            onClick = { urlError = null },
                                            colors = palette.textActionColors(),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Tutup", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Active Source Panel
                    item(key = "active_source_panel") {
                        when (activeTab) {
                            0 -> {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.cardBg,
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = manualPath,
                                            onValueChange = { manualPath = it },
                                            label = { Text("Nama / Path File (mis. folder/x/app.kt)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth().testTag("unified_manual_path_input")
                                        )
                                        OutlinedTextField(
                                            value = manualContent,
                                            onValueChange = { manualContent = it },
                                            label = { Text("Isi Kode / Teks") },
                                            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(110.dp)
                                                .testTag("unified_manual_content_input")
                                        )
                                        Button(
                                            onClick = {
                                                val clean = ExplorerFileActionUtils.sanitizeRelativePath(manualPath)
                                                if (clean.isNotEmpty()) {
                                                    val bytes = manualContent.toByteArray(Charsets.UTF_8)
                                                    queue.add(
                                                        0,
                                                        UnifiedQueueItem(
                                                            targetPath = clean,
                                                            displayName = clean.substringAfterLast('/'),
                                                            sizeBytes = bytes.size.toLong(),
                                                            source = UnifiedQueueSource.MANUAL,
                                                            isSelected = true,
                                                            isEditableText = true,
                                                            textContent = manualContent,
                                                            detectedKind = UnifiedImportUtils.detectUrlKind(clean, null, clean)
                                                        )
                                                    )
                                                    manualPath = ""
                                                    manualContent = ""
                                                }
                                            },
                                            enabled = manualPath.isNotBlank(),
                                            colors = palette.primaryButtonColors(),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("unified_add_manual_btn")
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Tambahkan ke Antrean")
                                        }

                                        HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                                        Text("Template Cepat (Checkbox):", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                                        Column {
                                            ManualTemplateKind.entries.chunked(2).forEach { pair ->
                                                Row(modifier = Modifier.fillMaxWidth()) {
                                                    pair.forEach { tpl ->
                                                        val checked = selectedTemplates[tpl] == true
                                                        Row(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .heightIn(min = 48.dp)
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .clickable { addOrReplaceTemplate(tpl, !checked) },
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Checkbox(
                                                                checked = checked,
                                                                onCheckedChange = { addOrReplaceTemplate(tpl, it) },
                                                                modifier = Modifier.testTag("unified_tpl_${tpl.name}")
                                                            )
                                                            Text(tpl.label, fontSize = 11.5.sp, color = palette.dark, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            1 -> {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.cardBg,
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ThinHighlightText("Pilih multi-file (termasuk .zip, media, kode) atau seluruh folder dari perangkat. Semua ekstensi lolos 100%.")
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { multiFilePicker.launch(arrayOf("*/*")) },
                                                enabled = !isBusy,
                                                colors = palette.primaryButtonColors(),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("unified_pick_files_btn")
                                            ) {
                                                Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Pilih File", fontSize = 12.sp)
                                            }
                                            OutlinedButton(
                                                onClick = { folderPicker.launch(null) },
                                                enabled = !isBusy,
                                                colors = palette.outlinedActionColors(),
                                                border = palette.outlinedActionBorder(),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("unified_pick_folder_btn")
                                            ) {
                                                Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Pilih Folder", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }

                            else -> {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.cardBg,
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = urlInputText,
                                            onValueChange = { urlInputText = it; urlError = null },
                                            label = { Text("Masukkan 1 atau beberapa URL (pisah baris baru)") },
                                            placeholder = { Text("https://github.com/user/repo\nhttps://example.com/file.zip\nhttps://example.com/image.png") },
                                            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 11.5.sp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 96.dp, max = 140.dp)
                                                .testTag("unified_url_input")
                                        )
                                        if (parsedUrlsPreview.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                parsedUrlsPreview.take(6).forEach { u ->
                                                    val kind = UnifiedImportUtils.detectUrlKind(u)
                                                    ThinHighlightBadge("${kind.label}: ${UnifiedImportUtils.extractFileNameFromUrl(u).take(18)}")
                                                }
                                            }
                                        }
                                        Button(
                                            onClick = { fetchAndProcessUrls(parsedUrlsPreview) },
                                            enabled = !isBusy && parsedUrlsPreview.isNotEmpty(),
                                            colors = palette.primaryButtonColors(),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("unified_fetch_url_btn")
                                        ) {
                                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Ambil & Deteksi (${parsedUrlsPreview.size} URL)", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Prefix, Branch & Commit Message
                    item(key = "target_prefix_branch") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.palePink.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = targetFolderPrefix,
                                        onValueChange = { targetFolderPrefix = it },
                                        label = { Text("Folder Prefix (opsional)") },
                                        placeholder = { Text("src/assets") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.2f).testTag("unified_prefix_input")
                                    )
                                    OutlinedTextField(
                                        value = targetBranch,
                                        onValueChange = {
                                            targetBranch = it
                                            onBranchChanged(it)
                                        },
                                        label = { Text("Branch") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.8f).testTag("unified_branch_input")
                                    )
                                }
                                OutlinedTextField(
                                    value = commitMessage,
                                    onValueChange = { commitMessage = it },
                                    placeholder = { Text("Pesan commit (opsional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("unified_commit_input")
                                )
                            }
                        }
                    }

                    // Shared Queue Header + Bulk Select All + Bulk Conflict Controls
                    item(key = "queue_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { isQueueExpanded = !isQueueExpanded }
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = allSelected,
                                        enabled = queue.isNotEmpty(),
                                        onCheckedChange = { checked ->
                                            for (i in queue.indices) queue[i] = queue[i].copy(isSelected = checked)
                                        },
                                        modifier = Modifier.testTag("unified_select_all_cb")
                                    )
                                    Text(
                                        text = "Antrean Gabungan ($selectedCount/${queue.size})",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.dark
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = ZipExtractor.formatSize(selectedTotalBytes),
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = palette.readableInk(palette.rose)
                                    )
                                    Icon(
                                        imageVector = if (isQueueExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = "Toggle antrean",
                                        tint = palette.dark
                                    )
                                }
                            }

                            if (conflictingIds.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${conflictingIds.size} bentrok:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.readableInk(palette.error)
                                    )
                                    ConflictResolutionMode.entries.forEach { mode ->
                                        OutlinedButton(
                                            onClick = {
                                                for (i in queue.indices) {
                                                    if (queue[i].id in conflictingIds) {
                                                        queue[i] = queue[i].copy(conflictMode = mode)
                                                    }
                                                }
                                            },
                                            colors = palette.outlinedActionColors(),
                                            border = palette.outlinedActionBorder(),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Semua: ${mode.label}", fontSize = 10.5.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isQueueExpanded) {
                        if (queue.isEmpty()) {
                            item(key = "queue_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(palette.cardBg, RoundedCornerShape(12.dp))
                                        .padding(18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Belum ada item. Tambahkan file manual, template, perangkat, atau URL di atas.",
                                        fontSize = 12.sp,
                                        color = palette.textMuted
                                    )
                                }
                            }
                        } else {
                            items(queue, key = { it.id }) { item ->
                                val hasConflict = item.id in conflictingIds
                                val resolved = resolvedPathOf(item)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.cardBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (hasConflict) palette.error.copy(alpha = 0.65f) else palette.border
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { previewItem = item }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = item.isSelected,
                                            onCheckedChange = { checked ->
                                                val idx = queue.indexOfFirst { it.id == item.id }
                                                if (idx >= 0) queue[idx] = queue[idx].copy(isSelected = checked)
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = resolved.ifBlank { item.displayName },
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.dark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.horizontalScroll(rememberScrollState())
                                            ) {
                                                ThinHighlightBadge(item.source.badge)
                                                ThinHighlightText(ZipExtractor.formatSize(item.sizeBytes))
                                                if (item.isLargeFileWarning) {
                                                    ThinHighlightBadge("⚠️ >25 MB", badgeColor = palette.error)
                                                }
                                                if (hasConflict) {
                                                    TextButton(
                                                        onClick = {
                                                            val next = when (item.conflictMode) {
                                                                ConflictResolutionMode.OVERWRITE -> ConflictResolutionMode.AUTO_RENAME
                                                                ConflictResolutionMode.AUTO_RENAME -> ConflictResolutionMode.SKIP
                                                                ConflictResolutionMode.SKIP -> ConflictResolutionMode.OVERWRITE
                                                            }
                                                            val idx = queue.indexOfFirst { it.id == item.id }
                                                            if (idx >= 0) queue[idx] = queue[idx].copy(conflictMode = next)
                                                        },
                                                        colors = palette.textActionColors(palette.error),
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    ) {
                                                        Text("Konflik: ${item.conflictMode.label}", fontSize = 10.sp)
                                                    }
                                                }
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                queue.removeAll { it.id == item.id }
                                                if (item.source == UnifiedQueueSource.TEMPLATE) {
                                                    ManualTemplateKind.entries.firstOrNull { it.defaultPath == item.targetPath }
                                                        ?.let { selectedTemplates[it] = false }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Hapus ${item.displayName}",
                                                tint = palette.readableInk(palette.error),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer: Synced .git checkbox + Action Buttons
                HorizontalDivider(color = palette.border)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleRemoveGit(!removeGitFolders) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = removeGitFolders,
                            onCheckedChange = onToggleRemoveGit,
                            modifier = Modifier.testTag("unified_remove_git_cb")
                        )
                        Text(
                            text = "Buang folder .git internal saat ekstrak (ekstensi lain tetap 100% lolos)",
                            fontSize = 10.5.sp,
                            color = palette.dark
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onDirectPush != null && directPushLabel != null) {
                            OutlinedButton(
                                onClick = { finalizeQueue(invokeDirectPush = true) },
                                enabled = !isBusy && selectedCount > 0,
                                colors = palette.outlinedActionColors(),
                                border = palette.outlinedActionBorder(),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("unified_direct_push_btn")
                            ) {
                                Text(directPushLabel, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Button(
                            onClick = { finalizeQueue(invokeDirectPush = false) },
                            enabled = !isBusy && selectedCount > 0,
                            colors = palette.primaryButtonColors(),
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                                .testTag("unified_add_all_btn")
                        ) {
                            Icon(Icons.Default.PlaylistAddCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambahkan Sekalian ($selectedCount)", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    // Sub-dialog 1: Archive Choice (Upload Intact vs Extract & Tree Picker)
    pendingArchiveChoice?.let { archive ->
        ArchiveImportChoiceDialog(
            pending = archive,
            removeGitFolders = removeGitFolders,
            onToggleRemoveGit = onToggleRemoveGit,
            onUploadIntact = {
                pendingArchiveChoice = null
                queue.add(
                    UnifiedQueueItem(
                        targetPath = archive.fileName,
                        displayName = archive.fileName,
                        sizeBytes = archive.sizeBytes,
                        source = archive.source,
                        isSelected = true,
                        localStagingPath = archive.localZipFile.absolutePath,
                        detectedKind = DetectedUrlKind.ARCHIVE,
                        sourceUrl = archive.sourceUrl
                    )
                )
            },
            onExtractAndPick = {
                pendingArchiveChoice = null
                scope.launch {
                    isBusy = true
                    busyLabel = "Mengekstrak ${archive.fileName}..."
                    busyPercent = 10
                    val res = withContext(Dispatchers.IO) {
                        runCatching {
                            extractZipToTreePickerEntries(
                                zipFile = archive.localZipFile,
                                stagingDir = stagingDir,
                                removeGit = removeGitFolders,
                                onProgress = { lbl, pct ->
                                    busyLabel = lbl
                                    busyPercent = pct
                                }
                            )
                        }
                    }
                    isBusy = false
                    res.onSuccess { entries ->
                        pendingZipTreeTitle = "Isi Arsip: ${archive.fileName}"
                        pendingZipTreeEntries = entries
                    }.onFailure { err ->
                        urlError = UrlErrorBanner(url = archive.sourceUrl.orEmpty(), message = "Gagal ekstrak ZIP: ${err.localizedMessage}")
                    }
                }
            },
            onDismiss = { pendingArchiveChoice = null }
        )
    }

    // Sub-dialog 2: ZIP Tree Picker
    pendingZipTreeEntries?.let { entries ->
        TreePickerDialog(
            title = pendingZipTreeTitle,
            subtitle = "${entries.size} file terdeteksi · Centang file/folder yang ingin diimpor",
            entries = entries,
            removeGitFolders = removeGitFolders,
            onToggleRemoveGit = onToggleRemoveGit,
            onConfirmSelection = { chosen, preserveStructure ->
                chosen.forEach { entry ->
                    val name = entry.path.substringAfterLast('/')
                    val rel = if (preserveStructure) entry.path else name
                    queue.add(
                        UnifiedQueueItem(
                            targetPath = rel,
                            displayName = name,
                            sizeBytes = entry.sizeBytes,
                            source = UnifiedQueueSource.URL_ZIP,
                            isSelected = true,
                            localStagingPath = entry.stagingPath,
                            detectedKind = UnifiedImportUtils.detectUrlKind(rel, null, name)
                        )
                    )
                }
                pendingZipTreeEntries = null
            },
            onDismiss = { pendingZipTreeEntries = null }
        )
    }

    // Sub-dialog 3: GitHub Repository Browser Tree Picker
    repoBrowserRequest?.let { req ->
        TreePickerDialog(
            title = "${req.owner}/${req.repo}",
            subtitle = if (req.initialSubPath.isBlank()) "Branch $repoBrowserSelectedBranch" else "Subfolder: ${req.initialSubPath}",
            entries = repoBrowserEntries,
            removeGitFolders = removeGitFolders,
            onToggleRemoveGit = onToggleRemoveGit,
            branches = repoBrowserBranches,
            selectedBranch = repoBrowserSelectedBranch,
            onBranchChange = { newBranch ->
                repoBrowserSelectedBranch = newBranch
                loadGitHubRepoTree(req, newBranch)
            },
            onDownloadRepoAsZip = {
                scope.launch {
                    repoBrowserLoading = true
                    busyLabel = "Mengunduh ZIP ${req.owner}/${req.repo}..."
                    busyPercent = 15
                    val zipRes = repository.downloadRepoZipArchive(
                        owner = req.owner,
                        repo = req.repo,
                        branch = repoBrowserSelectedBranch,
                        stagingDir = stagingDir,
                        onProgress = { msg, pct, _ ->
                            busyLabel = msg
                            busyPercent = pct
                        }
                    )
                    repoBrowserLoading = false
                    zipRes.onSuccess { artifact ->
                        repoBrowserRequest = null
                        queue.add(
                            UnifiedQueueItem(
                                targetPath = artifact.fileName,
                                displayName = artifact.fileName,
                                sizeBytes = artifact.sizeBytes,
                                source = UnifiedQueueSource.GITHUB_REPO,
                                isSelected = true,
                                localStagingPath = artifact.stagingFile.absolutePath,
                                detectedKind = DetectedUrlKind.ARCHIVE,
                                sourceUrl = artifact.url
                            )
                        )
                    }.onFailure { err ->
                        urlError = UrlErrorBanner(req.originalUrl, "Gagal unduh ZIP repo: ${err.localizedMessage}")
                        repoBrowserRequest = null
                    }
                }
            },
            isBusy = repoBrowserLoading,
            busyLabel = busyLabel,
            busyPercent = busyPercent,
            onConfirmSelection = { chosen, preserveStructure ->
                val nodes: List<GitTreeNode> = chosen.mapNotNull { it.gitNode }
                scope.launch {
                    repoBrowserLoading = true
                    val res = repository.downloadRepoTreeBlobs(
                        owner = req.owner,
                        repo = req.repo,
                        branch = repoBrowserSelectedBranch,
                        nodes = nodes,
                        stagingDir = stagingDir,
                        preserveStructure = preserveStructure,
                        stripPrefix = req.initialSubPath,
                        targetPrefix = "",
                        onProgress = { msg, pct, _ ->
                            busyLabel = msg
                            busyPercent = pct
                        }
                    )
                    repoBrowserLoading = false
                    res.onSuccess { entries ->
                        entries.forEach { entry ->
                            val name = entry.path.substringAfterLast('/')
                            queue.add(
                                UnifiedQueueItem(
                                    targetPath = entry.path,
                                    displayName = name,
                                    sizeBytes = entry.size,
                                    source = UnifiedQueueSource.GITHUB_REPO,
                                    isSelected = true,
                                    localStagingPath = entry.localStagingPath,
                                    detectedKind = UnifiedImportUtils.detectUrlKind(entry.path, null, name)
                                )
                            )
                        }
                        repoBrowserRequest = null
                    }.onFailure { err ->
                        urlError = UrlErrorBanner(req.originalUrl, "Gagal impor file repo: ${err.localizedMessage}")
                        repoBrowserRequest = null
                    }
                }
            },
            onDismiss = { repoBrowserRequest = null }
        )
    }

    // Sub-dialog 4: Media Preview & Quick Code/Path Editor
    previewItem?.let { item ->
        QueueItemPreviewDialog(
            item = item,
            onSaveChanges = { newPath, newText ->
                val idx = queue.indexOfFirst { it.id == item.id }
                if (idx >= 0) {
                    val updatedBytes = newText?.toByteArray(Charsets.UTF_8)?.size?.toLong() ?: item.sizeBytes
                    queue[idx] = item.copy(
                        targetPath = newPath,
                        displayName = newPath.substringAfterLast('/'),
                        textContent = newText ?: item.textContent,
                        sizeBytes = updatedBytes
                    )
                }
                previewItem = null
            },
            onDismiss = { previewItem = null }
        )
    }
}
