package dev.bagja.alisagit.ui.components

import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.StagingFilesActivity
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.model.FileEntry
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.RepoTreeUtils
import dev.bagja.alisagit.util.StagingOperationsHelper
import dev.bagja.alisagit.util.ZipExtractor
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class InlineDirFolderItem(
    val fullPath: String,
    val name: String,
    val fileCount: Int,
    val selectedCount: Int,
    val totalBytes: Long,
    val allSelected: Boolean,
    val hasModified: Boolean
)

@Composable
fun InlineStagingBrowserSection(
    appViewModel: AppStateViewModel,
    entries: List<FileEntry>,
    appConfig: AppConfigEntity,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current
    val modifiedPaths by appViewModel.repository.dbHelper.modifiedStagedPaths.collectAsState()

    var currentPath by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var inlineViewMode by remember { mutableStateOf("DIR") } // "DIR" or "ALL"

    // Shared CRUD & Viewer states
    var showWrapDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var inspectTargetEntry by remember { mutableStateOf<FileEntry?>(null) }
    var editTargetEntry by remember { mutableStateOf<Pair<FileEntry, ByteArray>?>(null) }
    var imagePreviewEntry by remember { mutableStateOf<FileEntry?>(null) }
    var mediaPreviewEntry by remember { mutableStateOf<FileEntry?>(null) }
    var itemToRename by remember { mutableStateOf<FileEntry?>(null) }
    var itemToCopy by remember { mutableStateOf<FileEntry?>(null) }
    var itemToMove by remember { mutableStateOf<FileEntry?>(null) }
    var folderToRename by remember { mutableStateOf<InlineDirFolderItem?>(null) }
    var folderToCopy by remember { mutableStateOf<InlineDirFolderItem?>(null) }
    var folderToMove by remember { mutableStateOf<InlineDirFolderItem?>(null) }
    var folderToDelete by remember { mutableStateOf<InlineDirFolderItem?>(null) }
    var pendingExportFolderPath by remember { mutableStateOf<String?>(null) }

    val exportSingleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val entry = inspectTargetEntry
        if (uri != null && entry != null) {
            scope.launch {
                val fileName = entry.path.substringAfterLast('/')
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = readStagedEntryBytes(entry)
                        context.contentResolver.openOutputStream(uri)?.use { os -> os.write(bytes) } != null
                    }.getOrDefault(false)
                }
                if (ok) toastController.showSuccess("$fileName berhasil diexport!")
                else toastController.showError("Gagal export $fileName")
            }
        }
    }

    val exportFolderZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        val targetFolder = pendingExportFolderPath
        pendingExportFolderPath = null
        if (uri != null && !targetFolder.isNullOrBlank()) {
            scope.launch {
                val folderLabel = targetFolder.substringAfterLast('/')
                val exportedCount = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { os ->
                            RepoTreeUtils.writeStagingFolderZip(
                                entries = entries,
                                folderPrefix = targetFolder,
                                outputStream = os,
                                readBytes = { readStagedEntryBytes(it) }
                            )
                        } ?: -1
                    }.getOrDefault(-1)
                }
                if (exportedCount >= 0) {
                    toastController.showSuccess("Folder $folderLabel ($exportedCount file) diexport ke ZIP!")
                } else {
                    toastController.showError("Gagal export ZIP folder $folderLabel")
                }
            }
        }
    }

    fun openEntryViewer(entry: FileEntry) {
        val ext = entry.path.substringAfterLast('.', "").lowercase()
        when {
            ext in setOf("png", "jpg", "jpeg", "webp", "gif", "svg", "bmp") -> imagePreviewEntry = entry
            ext in setOf("mp4", "mkv", "webm", "mp3", "wav", "ogg", "m4a", "aac") -> mediaPreviewEntry = entry
            else -> scope.launch {
                val bytes = withContext(Dispatchers.IO) { readStagedEntryBytes(entry) }
                editTargetEntry = entry to bytes
            }
        }
    }

    val chosenEntries = remember(entries) { entries.filter { it.isSelected } }
    val chosenTotalBytes = remember(chosenEntries) { chosenEntries.sumOf { it.size } }
    val rootLooseCount = remember(entries) { StagingOperationsHelper.countRootLooseFiles(entries) }
    val firstRootLooseSample = remember(entries) {
        entries.firstOrNull { StagingOperationsHelper.isLooseRootFile(it.path) }?.path
    }
    val existingTopFolders = remember(entries) {
        entries.mapNotNull { entry ->
            val clean = StagingOperationsHelper.cleanRelativePath(entry.path)
            if (clean.contains('/')) clean.substringBefore('/') else null
        }.distinct().sorted()
    }

    val childFolders = remember(entries, currentPath, searchQuery, inlineViewMode, modifiedPaths) {
        if (inlineViewMode == "ALL" || searchQuery.isNotBlank()) {
            emptyList()
        } else {
            val prefix = if (currentPath.isBlank()) "" else "${currentPath.trim('/')}/"
            val grouped = linkedMapOf<String, MutableList<FileEntry>>()
            entries.forEach { entry ->
                val clean = StagingOperationsHelper.cleanRelativePath(entry.path)
                if (prefix.isEmpty() || clean.startsWith(prefix)) {
                    val remainder = if (prefix.isEmpty()) clean else clean.removePrefix(prefix)
                    if (remainder.contains('/')) {
                        val childName = remainder.substringBefore('/')
                        if (childName.isNotBlank()) grouped.getOrPut(childName) { mutableListOf() }.add(entry)
                    }
                }
            }
            grouped.entries.map { (folderName, items) ->
                val fullFolder = if (currentPath.isBlank()) folderName else "$currentPath/$folderName"
                val sel = items.count { it.isSelected }
                InlineDirFolderItem(
                    fullPath = fullFolder,
                    name = folderName,
                    fileCount = items.size,
                    selectedCount = sel,
                    totalBytes = items.sumOf { it.size },
                    allSelected = items.isNotEmpty() && sel == items.size,
                    hasModified = items.any { it.path in modifiedPaths }
                )
            }.sortedBy { it.name.lowercase() }
        }
    }

    val visibleFiles = remember(entries, currentPath, searchQuery, inlineViewMode) {
        val q = searchQuery.trim()
        val filtered = if (q.isNotEmpty()) {
            entries.filter { it.path.contains(q, ignoreCase = true) }
        } else if (inlineViewMode == "ALL") {
            entries
        } else {
            val normCurrent = currentPath.trim('/')
            entries.filter { entry ->
                val clean = StagingOperationsHelper.cleanRelativePath(entry.path)
                val parent = if (clean.contains('/')) clean.substringBeforeLast('/') else ""
                parent == normCurrent
            }
        }
        filtered.sortedBy { it.path.lowercase() }
    }

    // Reset currentPath if it no longer exists after delete/wrap
    LaunchedEffect(entries) {
        if (currentPath.isNotBlank()) {
            val prefix = "${currentPath.trim('/')}/"
            val stillHasFiles = entries.any { StagingOperationsHelper.cleanRelativePath(it.path).startsWith(prefix) }
            if (!stillHasFiles) currentPath = ""
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, palette.border),
        color = palette.cardBg,
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("files_preview_section")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Files to push — ${chosenEntries.size} dari ${entries.size} (${ZipExtractor.formatSize(chosenTotalBytes)})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = palette.dark
                    )
                    ThinHighlightText(
                        text = "Manajemen file lengkap (Pindah, Salin, Rename, Hapus, Bungkus) konsisten di Quick Upload & Upload Biasa.",
                        color = palette.textMuted
                    )
                }
                TextButton(
                    onClick = {
                        appViewModel.clearAllStagedEntries()
                        toastController.showSuccess("Staging dibersihkan")
                    },
                    colors = palette.textActionColors(MaterialTheme.colorScheme.error),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("Reset", fontSize = 11.sp)
                }
            }

            // Primary Toolbar Actions: File Manager Penuh + Wrap to Folder + New File/Folder
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (appConfig.enableWrapToFolderAction && rootLooseCount > 0) {
                    Button(
                        onClick = { showWrapDialog = true },
                        colors = palette.roseButtonColors(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("inline_wrap_root_folder_btn")
                    ) {
                        Icon(Icons.Default.DriveFolderUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Bungkus Root ($rootLooseCount)", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = { showNewFileDialog = true },
                    colors = palette.outlinedActionColors(),
                    border = palette.outlinedActionBorder(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("inline_new_file_btn")
                ) {
                    Icon(Icons.Default.NoteAdd, contentDescription = null, tint = palette.readableInk(palette.rose), modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+ Berkas", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = { showNewFolderDialog = true },
                    colors = palette.outlinedActionColors(),
                    border = palette.outlinedActionBorder(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("inline_new_folder_btn")
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = palette.readableInk(palette.rose), modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+ Folder", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        val intent = Intent(context, StagingFilesActivity::class.java).apply {
                            putExtra(StagingFilesActivity.EXTRA_INITIAL_PATH, currentPath)
                            putExtra(StagingFilesActivity.EXTRA_INITIAL_VIEW_MODE, StagingFilesActivity.VIEW_MODE_DIR)
                        }
                        context.startActivity(intent)
                    },
                    colors = palette.outlinedActionColors(),
                    border = palette.outlinedActionBorder(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("open_staging_file_manager_btn")
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, tint = LocalContentColor.current, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Layar Penuh ⚡", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            // View mode + Select All / None + Search
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val viewModeChipColors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.dark,
                    selectedLabelColor = palette.contrastOn(palette.dark),
                    labelColor = palette.readableInk(palette.dark)
                )
                FilterChip(
                    selected = inlineViewMode == "DIR",
                    onClick = { inlineViewMode = "DIR" },
                    colors = viewModeChipColors,
                    label = { Text("Per Folder", fontSize = 10.5.sp) }
                )
                FilterChip(
                    selected = inlineViewMode == "ALL",
                    onClick = { inlineViewMode = "ALL" },
                    colors = viewModeChipColors,
                    label = { Text("Semua (${entries.size})", fontSize = 10.5.sp) }
                )
                Spacer(modifier = Modifier.weight(1f))
                TextButton(
                    onClick = { appViewModel.setAllStagedSelected(true) },
                    colors = palette.textActionColors(palette.rose),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("Pilih Semua", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = { appViewModel.setAllStagedSelected(false) },
                    colors = palette.textActionColors(palette.textMuted),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("Lepas", fontSize = 10.5.sp)
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("🔍 Cari berkas di antrean upload...", fontSize = 11.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Bersihkan cari", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inline_staging_search_input")
            )

            // Breadcrumb bar
            if (inlineViewMode == "DIR" && searchQuery.isBlank()) {
                val pathSegments = if (currentPath.isBlank()) emptyList() else currentPath.split('/').filter { it.isNotBlank() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.cream.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TextButton(
                        onClick = { currentPath = "" },
                        colors = palette.textActionColors(if (currentPath.isBlank()) palette.rose else palette.dark),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(
                            text = "root",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    var accum = ""
                    pathSegments.forEach { seg ->
                        accum = if (accum.isBlank()) seg else "$accum/$seg"
                        val target = accum
                        Text("/", fontSize = 11.sp, color = palette.textMuted)
                        TextButton(
                            onClick = { currentPath = target },
                            colors = palette.textActionColors(if (currentPath == target) palette.rose else palette.dark),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(
                                text = seg,
                                fontSize = 11.sp,
                                fontWeight = if (currentPath == target) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // Folder rows
            if (childFolders.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    childFolders.forEach { folder ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.palePink.copy(alpha = 0.35f),
                            border = BorderStroke(0.75.dp, palette.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { currentPath = folder.fullPath }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = folder.allSelected,
                                    onCheckedChange = { checked ->
                                        appViewModel.toggleStagedFolderSelection(folder.fullPath, checked)
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                                Icon(Icons.Default.Folder, contentDescription = null, tint = palette.rose, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "${folder.name}/",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.dark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (folder.hasModified) ThinHighlightBadge("Modified")
                                    }
                                    ThinHighlightText(
                                        text = "${folder.selectedCount}/${folder.fileCount} file · ${ZipExtractor.formatSize(folder.totalBytes)}",
                                        color = palette.textMuted
                                    )
                                }
                                var fMenu by remember { mutableStateOf(false) }
                                Box {
                                    IconButton(
                                        onClick = { fMenu = true },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("inline_folder_menu_${folder.name}")
                                    ) {
                                        Icon(Icons.Default.MoreVert, contentDescription = "Menu Folder", tint = palette.dark, modifier = Modifier.size(18.dp))
                                    }
                                    DropdownMenu(expanded = fMenu, onDismissRequest = { fMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text("Buka Folder") },
                                            leadingIcon = { Icon(Icons.Default.FolderOpen, null) },
                                            onClick = {
                                                fMenu = false
                                                currentPath = folder.fullPath
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Ubah Nama Folder") },
                                            leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null) },
                                            onClick = {
                                                fMenu = false
                                                folderToRename = folder
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Salin Folder ke...") },
                                            leadingIcon = { Icon(Icons.Default.FileCopy, null) },
                                            onClick = {
                                                fMenu = false
                                                folderToCopy = folder
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Pindahkan Folder ke...") },
                                            leadingIcon = { Icon(Icons.Default.DriveFileMove, null) },
                                            onClick = {
                                                fMenu = false
                                                folderToMove = folder
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Ekspor Folder sebagai ZIP") },
                                            leadingIcon = { Icon(Icons.Default.FolderZip, null, tint = palette.rose) },
                                            onClick = {
                                                fMenu = false
                                                pendingExportFolderPath = folder.fullPath
                                                exportFolderZipLauncher.launch("${folder.name}.zip")
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Pilih Semua di Folder") },
                                            leadingIcon = { Icon(Icons.Default.CheckBox, null) },
                                            onClick = {
                                                fMenu = false
                                                appViewModel.toggleStagedFolderSelection(folder.fullPath, true)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Batalkan Pilihan Folder") },
                                            leadingIcon = { Icon(Icons.Default.CheckBoxOutlineBlank, null) },
                                            onClick = {
                                                fMenu = false
                                                appViewModel.toggleStagedFolderSelection(folder.fullPath, false)
                                            }
                                        )
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text("Hapus Folder", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = { Icon(Icons.Default.DeleteSweep, null, tint = MaterialTheme.colorScheme.error) },
                                            onClick = {
                                                fMenu = false
                                                folderToDelete = folder
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Direct files in active folder (capped smoothly with optional show-more so large 2000-file archives stay snappy in nested card)
            var showAllInlineFiles by remember(currentPath, inlineViewMode, searchQuery) { mutableStateOf(false) }
            val limit = if (showAllInlineFiles) visibleFiles.size else 40
            val displayedFiles = visibleFiles.take(limit)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                displayedFiles.forEach { entry ->
                    SharedStagingFileItemCard(
                        entry = entry,
                        titleOverride = if (inlineViewMode == "ALL" || searchQuery.isNotBlank()) entry.path else entry.path.substringAfterLast('/'),
                        isModified = entry.path in modifiedPaths,
                        palette = palette,
                        onToggleSelect = { checked -> appViewModel.toggleStagedEntrySelection(entry.path, checked) },
                        onOpenDefault = { openEntryViewer(entry) },
                        onOpenCodeEditor = {
                            scope.launch {
                                val bytes = withContext(Dispatchers.IO) { readStagedEntryBytes(entry) }
                                editTargetEntry = entry to bytes
                            }
                        },
                        onOpenImagePreview = { imagePreviewEntry = entry },
                        onOpenMediaPreview = { mediaPreviewEntry = entry },
                        onInspect = { inspectTargetEntry = entry },
                        onExport = {
                            inspectTargetEntry = entry
                            exportSingleFileLauncher.launch(entry.path.substringAfterLast('/'))
                        },
                        onRename = { itemToRename = entry },
                        onCopyTo = { itemToCopy = entry },
                        onMoveTo = { itemToMove = entry },
                        onDuplicate = {
                            val newPath = "${entry.path}_copy"
                            val cloned = entry.copy(path = newPath, rawRelativePath = newPath)
                            appViewModel.applyStagedEntriesMerge(listOf(cloned), replaceConflicts = true, markAsModified = true)
                            toastController.showSuccess("Berkas diduplikasi menjadi $newPath")
                        },
                        onDelete = {
                            appViewModel.deleteStagedPath(entry.path)
                            toastController.showSuccess("${entry.path} dihapus dari antrean")
                        }
                    )
                }

                if (visibleFiles.size > displayedFiles.size) {
                    TextButton(
                        onClick = { showAllInlineFiles = true },
                        colors = palette.textActionColors(palette.rose),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tampilkan semua (${visibleFiles.size - displayedFiles.size} file lainnya)...",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    // Shared CRUD & Viewer Dialogs
    if (showWrapDialog) {
        WrapToFolderDialog(
            rootLooseCount = rootLooseCount,
            sampleFileName = firstRootLooseSample,
            onConfirmWrap = { targetFolder ->
                showWrapDialog = false
                appViewModel.wrapRootLooseFilesIntoFolder(targetFolder).fold(
                    onSuccess = { res ->
                        currentPath = res.destinationFolder
                        toastController.showSuccess("${res.movedCount} file root dibungkus ke folder '${res.destinationFolder}/'")
                    },
                    onFailure = { err ->
                        toastController.showError(err.localizedMessage ?: "Gagal membungkus file root")
                    }
                )
            },
            onDismiss = { showWrapDialog = false }
        )
    }

    if (showNewFolderDialog) {
        NewStagedFolderDialog(
            initialPath = currentPath,
            onConfirm = { clean ->
                val dummyPath = "$clean/.gitkeep"
                val entry = FileEntry(
                    path = dummyPath,
                    contentBase64 = Base64.encodeToString(ByteArray(0), Base64.NO_WRAP),
                    size = 0L,
                    isSelected = true
                )
                appViewModel.applyStagedEntriesMerge(listOf(entry), replaceConflicts = true, markAsModified = true)
                showNewFolderDialog = false
                toastController.showSuccess("Folder $clean dibuat!")
            },
            onDismiss = { showNewFolderDialog = false }
        )
    }

    if (showNewFileDialog) {
        NewStagedFileDialog(
            initialPath = currentPath,
            onConfirmCreateAndEdit = { cleanPath, content ->
                val bytes = content.toByteArray(Charsets.UTF_8)
                val entry = FileEntry(
                    path = cleanPath,
                    contentBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
                    size = bytes.size.toLong(),
                    isSelected = true
                )
                appViewModel.applyStagedEntriesMerge(listOf(entry), replaceConflicts = true, markAsModified = true)
                showNewFileDialog = false
                toastController.showSuccess("Berkas $cleanPath dibuat & siap diedit!")
                editTargetEntry = entry to bytes
            },
            onDismiss = { showNewFileDialog = false }
        )
    }

    if (itemToRename != null) {
        val target = itemToRename!!
        RenameStagedItemDialog(
            title = "Ubah Nama Berkas",
            initialName = target.path.substringAfterLast('/'),
            label = "Nama Berkas Baru",
            onConfirm = { trimmed ->
                val parent = if (target.path.contains('/')) target.path.substringBeforeLast('/') + "/" else ""
                val nextPath = "$parent$trimmed"
                itemToRename = null
                appViewModel.renameStagedPath(target.path, nextPath)
                toastController.showSuccess("Berhasil diubah menjadi $nextPath")
            },
            onDismiss = { itemToRename = null }
        )
    }

    if (folderToRename != null) {
        val target = folderToRename!!
        RenameStagedItemDialog(
            title = "Ubah Nama Folder",
            initialName = target.name,
            label = "Nama Folder Baru",
            onConfirm = { newName ->
                folderToRename = null
                appViewModel.renameStagedFolder(target.fullPath, newName).fold(
                    onSuccess = { res ->
                        toastController.showSuccess("Folder diubah menjadi '${res.destinationFolder}/' (${res.movedCount} file)")
                    },
                    onFailure = { err ->
                        toastController.showError(err.localizedMessage ?: "Gagal mengubah nama folder")
                    }
                )
            },
            onDismiss = { folderToRename = null }
        )
    }

    if (itemToCopy != null || itemToMove != null) {
        val target = itemToCopy ?: itemToMove!!
        val isCopy = itemToCopy != null
        CopyMoveStagedItemDialog(
            isCopy = isCopy,
            isFolder = false,
            itemLabel = target.path,
            initialDestFolder = currentPath,
            existingFolders = existingTopFolders,
            onConfirm = { dest ->
                val nextPath = appViewModel.copyOrMoveStagedPath(target, dest, isCopy)
                itemToCopy = null
                itemToMove = null
                toastController.showSuccess("Berhasil ${if (isCopy) "disalin" else "dipindahkan"} ke $nextPath")
            },
            onDismiss = { itemToCopy = null; itemToMove = null }
        )
    }

    if (folderToCopy != null || folderToMove != null) {
        val target = folderToCopy ?: folderToMove!!
        val isCopy = folderToCopy != null
        CopyMoveStagedItemDialog(
            isCopy = isCopy,
            isFolder = true,
            itemLabel = "${target.fullPath}/ (${target.fileCount} file)",
            initialDestFolder = "",
            existingFolders = existingTopFolders.filterNot { it == target.name },
            onConfirm = { dest ->
                folderToCopy = null
                folderToMove = null
                appViewModel.copyOrMoveStagedFolder(target.fullPath, dest, isCopy).fold(
                    onSuccess = { res ->
                        toastController.showSuccess("Folder ${if (isCopy) "disalin" else "dipindahkan"} ke '${res.destinationFolder}/'")
                    },
                    onFailure = { err ->
                        toastController.showError(err.localizedMessage ?: "Gagal memproses folder")
                    }
                )
            },
            onDismiss = { folderToCopy = null; folderToMove = null }
        )
    }

    if (folderToDelete != null) {
        val target = folderToDelete!!
        DeleteStagedFolderConfirmDialog(
            folderPath = target.fullPath,
            fileCount = target.fileCount,
            onConfirm = {
                val removedCount = appViewModel.deleteStagedFolder(target.fullPath)
                folderToDelete = null
                toastController.showSuccess("Folder ${target.fullPath}/ ($removedCount file) dihapus")
            },
            onDismiss = { folderToDelete = null }
        )
    }

    if (editTargetEntry != null) {
        val (target, initialBytes) = editTargetEntry!!
        UniversalFileEditorDialog(
            fileName = target.path.substringAfterLast('/'),
            filePath = "Staging/${target.path}",
            initialBytes = initialBytes,
            allowRemoteCommit = false,
            onDismiss = { editTargetEntry = null },
            onSaveBytes = { updatedBytes, _ ->
                scope.launch {
                    withContext(Dispatchers.IO) {
                        appViewModel.updateStagedFileBytes(target.path, updatedBytes)
                    }
                    editTargetEntry = null
                    toastController.showSuccess("Berkas ${target.path} disimpan & disinkronkan ke SQLite")
                }
            }
        )
    }

    if (inspectTargetEntry != null) {
        val target = inspectTargetEntry!!
        StagedFileInspectDialog(
            entry = target,
            onExportClick = { exportSingleFileLauncher.launch(target.path.substringAfterLast('/')) },
            onDismiss = { inspectTargetEntry = null }
        )
    }

    if (imagePreviewEntry != null) {
        StagedImagePreviewDialog(
            entry = imagePreviewEntry!!,
            onDismiss = { imagePreviewEntry = null }
        )
    }

    if (mediaPreviewEntry != null) {
        StagedMediaPlayerDialog(
            entry = mediaPreviewEntry!!,
            onDismiss = { mediaPreviewEntry = null }
        )
    }
}
