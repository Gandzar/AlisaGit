package dev.bagja.alisagit.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.DetectedUrlKind
import dev.bagja.alisagit.util.ExplorerFileActionUtils
import dev.bagja.alisagit.util.UnifiedImportUtils
import dev.bagja.alisagit.util.ZipExtractor
import java.io.File

@Composable
fun ArchiveImportChoiceDialog(
    pending: PendingArchiveChoice,
    removeGitFolders: Boolean,
    onToggleRemoveGit: (Boolean) -> Unit,
    onUploadIntact: () -> Unit,
    onExtractAndPick: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val isZip = UnifiedImportUtils.isExtractableZip(pending.fileName)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            color = palette.opaqueModalBg(0.98f),
            border = BorderStroke(1.dp, palette.modalBorderColor()),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("archive_import_choice_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.palePink,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.FolderZip,
                                contentDescription = "Konfirmasi Arsip",
                                tint = palette.readableInk(palette.rose),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Konfirmasi Arsip",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.dark
                        )
                        ThinHighlightText(
                            text = "${pending.fileName} · ${ZipExtractor.formatSize(pending.sizeBytes)}",
                            color = palette.textMuted
                        )
                    }
                }

                // Option 1: Upload intact
                Surface(
                    onClick = onUploadIntact,
                    shape = RoundedCornerShape(16.dp),
                    color = palette.palePink,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("archive_choice_upload_intact_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.UploadFile,
                            contentDescription = null,
                            tint = palette.readableInk(palette.dark, palette.palePink)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Upload Utuh sebagai .zip",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.contrastOn(palette.palePink)
                            )
                            Text(
                                text = "Masukkan berkas arsip langsung ke antrean tanpa dibongkar.",
                                fontSize = 11.sp,
                                color = palette.contrastOn(palette.palePink).copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                // Option 2: Extract & pick contents
                val extractFg = palette.contrastOn(palette.rose)
                Surface(
                    onClick = { if (isZip) onExtractAndPick() },
                    enabled = isZip,
                    shape = RoundedCornerShape(16.dp),
                    color = if (isZip) palette.rose else palette.border.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("archive_choice_extract_pick_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Unarchive, contentDescription = null, tint = if (isZip) extractFg else palette.textMuted)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ekstrak & Pilih Isi",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isZip) extractFg else palette.textMuted
                            )
                            Text(
                                text = if (isZip) {
                                    "Buka Tree Picker untuk centang file/folder tertentu."
                                } else {
                                    "Format non-.zip saat ini hanya bisa diupload utuh."
                                },
                                fontSize = 11.sp,
                                color = if (isZip) extractFg.copy(alpha = 0.85f) else palette.textMuted
                            )
                        }
                    }
                }

                // Synced .git removal checkbox
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleRemoveGit(!removeGitFolders) }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = removeGitFolders,
                        onCheckedChange = onToggleRemoveGit,
                        modifier = Modifier.testTag("archive_choice_remove_git_cb")
                    )
                    Text(
                        text = "Buang folder .git internal saat ekstrak (ekstensi lain tetap 100% lolos)",
                        fontSize = 11.5.sp,
                        color = palette.dark
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        colors = palette.outlinedActionColors(),
                        border = palette.outlinedActionBorder(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Batal")
                    }
                }
            }
        }
    }
}

private sealed class TreePickerRow {
    data class FolderRow(val path: String, val depth: Int, val fileCount: Int) : TreePickerRow()
    data class FileRow(val entry: TreePickerEntry, val depth: Int) : TreePickerRow()
}

@Composable
fun TreePickerDialog(
    title: String,
    subtitle: String,
    entries: List<TreePickerEntry>,
    removeGitFolders: Boolean,
    onToggleRemoveGit: (Boolean) -> Unit,
    branches: List<String> = emptyList(),
    selectedBranch: String = "",
    onBranchChange: ((String) -> Unit)? = null,
    onDownloadRepoAsZip: (() -> Unit)? = null,
    isBusy: Boolean = false,
    busyLabel: String = "",
    busyPercent: Int = 0,
    onConfirmSelection: (selected: List<TreePickerEntry>, preserveStructure: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedExtFilter by remember { mutableStateOf("SEMUA") }
    var preserveStructure by remember { mutableStateOf(true) }
    var skipNodeModules by remember { mutableStateOf(true) }
    var skipMacOsx by remember { mutableStateOf(true) }
    var skipDsStore by remember { mutableStateOf(true) }
    var branchMenuExpanded by remember { mutableStateOf(false) }

    val selectedPaths = remember(entries) {
        mutableStateMapOf<String, Boolean>().apply {
            entries.forEach { entry ->
                val junk = UnifiedImportUtils.shouldSkipByCheckboxes(
                    path = entry.path,
                    removeGit = removeGitFolders,
                    skipNodeModules = skipNodeModules,
                    skipMacOsx = skipMacOsx,
                    skipDsStore = skipDsStore
                )
                put(entry.path, !junk)
            }
        }
    }

    // Re-sync selection whenever filter checkboxes change
    val applyFilterCheckboxes = { rGit: Boolean, rNode: Boolean, rMac: Boolean, rDs: Boolean ->
        entries.forEach { entry ->
            val shouldSkip = UnifiedImportUtils.shouldSkipByCheckboxes(
                path = entry.path,
                removeGit = rGit,
                skipNodeModules = rNode,
                skipMacOsx = rMac,
                skipDsStore = rDs
            )
            if (shouldSkip) selectedPaths[entry.path] = false
        }
    }

    val availableExtensions = remember(entries) {
        entries.mapNotNull { entry ->
            val ext = UnifiedImportUtils.extensionOf(entry.path)
            if (ext.isNotBlank()) ".$ext" else null
        }.distinct().sorted().take(18)
    }

    val visibleEntries = remember(entries, searchQuery, selectedExtFilter, removeGitFolders, skipNodeModules, skipMacOsx, skipDsStore) {
        val q = searchQuery.trim().lowercase()
        entries.filter { entry ->
            val skip = UnifiedImportUtils.shouldSkipByCheckboxes(
                path = entry.path,
                removeGit = removeGitFolders,
                skipNodeModules = skipNodeModules,
                skipMacOsx = skipMacOsx,
                skipDsStore = skipDsStore
            )
            if (skip) return@filter false
            if (q.isNotEmpty() && !entry.path.lowercase().contains(q)) return@filter false
            if (selectedExtFilter != "SEMUA") {
                val ext = ".${UnifiedImportUtils.extensionOf(entry.path)}"
                if (!ext.equals(selectedExtFilter, ignoreCase = true)) return@filter false
            }
            true
        }
    }

    val treeRows = remember(visibleEntries) {
        val rows = ArrayList<TreePickerRow>()
        val emittedFolders = HashSet<String>()
        val folderCounts = HashMap<String, Int>()
        visibleEntries.forEach { entry ->
            val parts = entry.path.split('/')
            for (i in 1 until parts.size) {
                val fp = parts.take(i).joinToString("/")
                folderCounts[fp] = (folderCounts[fp] ?: 0) + 1
            }
        }
        visibleEntries.sortedBy { it.path.lowercase() }.forEach { entry ->
            val parts = entry.path.split('/')
            for (i in 1 until parts.size) {
                val fp = parts.take(i).joinToString("/")
                if (emittedFolders.add(fp)) {
                    rows.add(TreePickerRow.FolderRow(fp, depth = i - 1, fileCount = folderCounts[fp] ?: 0))
                }
            }
            rows.add(TreePickerRow.FileRow(entry, depth = (parts.size - 1).coerceAtLeast(0)))
        }
        rows
    }

    val selectedCount = remember(visibleEntries, selectedPaths.values.toList()) {
        visibleEntries.count { selectedPaths[it.path] == true }
    }
    val allVisibleSelected = visibleEntries.isNotEmpty() && selectedCount == visibleEntries.size
    val selectedTotalBytes = remember(visibleEntries, selectedPaths.values.toList()) {
        visibleEntries.filter { selectedPaths[it.path] == true }.sumOf { it.sizeBytes }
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
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .testTag("tree_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = palette.dark, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        ThinHighlightText(subtitle, color = palette.textMuted)
                    }
                    IconButton(onClick = { if (!isBusy) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup Tree Picker", tint = palette.dark)
                    }
                }

                // Branch switcher (GitHub Repo mode)
                if (branches.isNotEmpty() && onBranchChange != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { branchMenuExpanded = true },
                                enabled = !isBusy,
                                colors = palette.outlinedActionColors(),
                                border = palette.outlinedActionBorder(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("tree_picker_branch_btn")
                            ) {
                                Icon(Icons.Default.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Branch: $selectedBranch", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                            }
                            DropdownMenu(
                                expanded = branchMenuExpanded,
                                onDismissRequest = { branchMenuExpanded = false }
                            ) {
                                branches.forEach { b ->
                                    DropdownMenuItem(
                                        text = { Text(b) },
                                        onClick = {
                                            branchMenuExpanded = false
                                            onBranchChange(b)
                                        }
                                    )
                                }
                            }
                        }

                        if (onDownloadRepoAsZip != null) {
                            Button(
                                onClick = onDownloadRepoAsZip,
                                enabled = !isBusy,
                                colors = palette.roseButtonColors(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("tree_picker_download_zip_btn")
                            ) {
                                Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("ZIP Utuh", fontSize = 11.sp)
                            }
                        }
                    }
                }

                // Search input
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari file atau folder...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tree_picker_search_input")
                )

                // Extension filter row ("SEMUA" default ensures 100% pass-through)
                if (availableExtensions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val allExts = listOf("SEMUA") + availableExtensions
                        allExts.forEach { ext ->
                            FilterChip(
                                selected = selectedExtFilter == ext,
                                onClick = { selectedExtFilter = ext },
                                label = { Text(ext, fontSize = 11.sp) },
                                colors = palette.filterChipColors(),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                // Checkboxes for junk & folder structure options
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.palePink.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        TreeCompactCheckbox(
                            checked = removeGitFolders,
                            label = "Buang folder .git internal saat ekstrak (ekstensi lain tetap 100% lolos)",
                            tag = "tree_cb_remove_git",
                            onCheckedChange = {
                                onToggleRemoveGit(it)
                                applyFilterCheckboxes(it, skipNodeModules, skipMacOsx, skipDsStore)
                            }
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.weight(1f)) {
                                TreeCompactCheckbox(
                                    checked = skipNodeModules,
                                    label = "Lewati node_modules/",
                                    tag = "tree_cb_node_modules",
                                    onCheckedChange = {
                                        skipNodeModules = it
                                        applyFilterCheckboxes(removeGitFolders, it, skipMacOsx, skipDsStore)
                                    }
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                TreeCompactCheckbox(
                                    checked = skipMacOsx,
                                    label = "Lewati __MACOSX/",
                                    tag = "tree_cb_macosx",
                                    onCheckedChange = {
                                        skipMacOsx = it
                                        applyFilterCheckboxes(removeGitFolders, skipNodeModules, it, skipDsStore)
                                    }
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.weight(1f)) {
                                TreeCompactCheckbox(
                                    checked = skipDsStore,
                                    label = "Lewati .DS_Store",
                                    tag = "tree_cb_ds_store",
                                    onCheckedChange = {
                                        skipDsStore = it
                                        applyFilterCheckboxes(removeGitFolders, skipNodeModules, skipMacOsx, it)
                                    }
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                TreeCompactCheckbox(
                                    checked = preserveStructure,
                                    label = "Pertahankan struktur folder",
                                    tag = "tree_cb_preserve_structure",
                                    onCheckedChange = { preserveStructure = it }
                                )
                            }
                        }
                    }
                }

                // Select All checkbox row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            val next = !allVisibleSelected
                            visibleEntries.forEach { selectedPaths[it.path] = next }
                        }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = allVisibleSelected,
                            onCheckedChange = { checked ->
                                visibleEntries.forEach { selectedPaths[it.path] = checked }
                            },
                            modifier = Modifier.testTag("tree_picker_select_all_cb")
                        )
                        Text("Pilih Semua (${visibleEntries.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                    }
                    Text(
                        text = "$selectedCount dipilih · ${ZipExtractor.formatSize(selectedTotalBytes)}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = palette.readableInk(palette.rose)
                    )
                }

                if (isBusy) {
                    InlineLinearProgressBar(
                        stageLabel = busyLabel.ifBlank { "Memuat isi..." },
                        percent = busyPercent
                    )
                }

                // Tree List with checkboxes on every folder and file
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(palette.cardBg, RoundedCornerShape(12.dp))
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (treeRows.isEmpty() && !isBusy) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Tidak ada item yang cocok dengan filter.", fontSize = 12.sp, color = palette.textMuted)
                            }
                        }
                    }

                    items(treeRows, key = { row ->
                        when (row) {
                            is TreePickerRow.FolderRow -> "dir:${row.path}"
                            is TreePickerRow.FileRow -> "file:${row.entry.path}"
                        }
                    }) { row ->
                        when (row) {
                            is TreePickerRow.FolderRow -> {
                                val prefix = "${row.path}/"
                                val descendants = visibleEntries.filter { it.path.startsWith(prefix) }
                                val allDescChecked = descendants.isNotEmpty() && descendants.all { selectedPaths[it.path] == true }
                                val indent = (row.depth * 14).coerceAtMost(56).dp
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            val next = !allDescChecked
                                            descendants.forEach { selectedPaths[it.path] = next }
                                        }
                                        .padding(start = indent, end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = allDescChecked,
                                        onCheckedChange = { checked ->
                                            descendants.forEach { selectedPaths[it.path] = checked }
                                        }
                                    )
                                    Icon(
                                        Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = palette.readableInk(palette.rose),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = row.path.substringAfterLast('/'),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.dark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${row.fileCount}",
                                        fontSize = 11.sp,
                                        color = palette.textMuted
                                    )
                                }
                            }
                            is TreePickerRow.FileRow -> {
                                val e = row.entry
                                val checked = selectedPaths[e.path] == true
                                val indent = (row.depth * 14).coerceAtMost(56).dp
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { selectedPaths[e.path] = !checked }
                                        .padding(start = indent, end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { selectedPaths[e.path] = it }
                                    )
                                    Icon(
                                        Icons.Default.InsertDriveFile,
                                        contentDescription = null,
                                        tint = palette.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = e.path.substringAfterLast('/'),
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = palette.dark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (e.sizeBytes >= UnifiedImportUtils.LARGE_FILE_WARNING_BYTES) {
                                        Icon(
                                            Icons.Default.WarningAmber,
                                            contentDescription = "File besar",
                                            tint = palette.readableInk(palette.error),
                                            modifier = Modifier
                                                .size(14.dp)
                                                .padding(end = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = ZipExtractor.formatSize(e.sizeBytes),
                                        fontSize = 10.sp,
                                        color = palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // Footer actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        colors = palette.outlinedActionColors(),
                        border = palette.outlinedActionBorder(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Batal")
                    }
                    Button(
                        onClick = {
                            val chosen = visibleEntries.filter { selectedPaths[it.path] == true }
                            onConfirmSelection(chosen, preserveStructure)
                        },
                        enabled = !isBusy && selectedCount > 0,
                        colors = palette.primaryButtonColors(),
                        modifier = Modifier
                            .weight(1.6f)
                            .heightIn(min = 48.dp)
                            .testTag("tree_picker_confirm_btn")
                    ) {
                        Text("Impor $selectedCount File Terpilih", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun TreeCompactCheckbox(
    checked: Boolean,
    label: String,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalKruzenPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            color = palette.dark,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun QueueItemPreviewDialog(
    item: UnifiedQueueItem,
    onSaveChanges: (newTargetPath: String, newTextContent: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    var editedPath by remember(item.id) { mutableStateOf(item.targetPath) }
    var editedText by remember(item.id) { mutableStateOf(item.textContent ?: "") }
    val imageModel: Any? = remember(item.id, item.localStagingPath, item.contentUri, item.sourceUrl) {
        item.localStagingPath?.let { File(it) }?.takeIf { it.exists() }
            ?: item.contentUri
            ?: item.sourceUrl
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = when (item.detectedKind) {
                        DetectedUrlKind.MEDIA_IMAGE -> Icons.Default.Image
                        DetectedUrlKind.MEDIA_VIDEO -> Icons.Default.VideoFile
                        DetectedUrlKind.MEDIA_AUDIO -> Icons.Default.AudioFile
                        DetectedUrlKind.ARCHIVE -> Icons.Default.FolderZip
                        else -> Icons.Default.Description
                    },
                    contentDescription = null,
                    tint = palette.readableInk(palette.rose)
                )
                Text("Pratinjau & Edit Cepat", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ThinHighlightBadge(item.source.badge)
                    ThinHighlightBadge(ZipExtractor.formatSize(item.sizeBytes))
                    if (item.isLargeFileWarning) {
                        ThinHighlightBadge("Besar (>25 MB)", badgeColor = palette.error)
                    }
                }

                OutlinedTextField(
                    value = editedPath,
                    onValueChange = { editedPath = it },
                    label = { Text("Path / Nama File Tujuan") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("queue_preview_path_input")
                )

                if (item.detectedKind == DetectedUrlKind.MEDIA_IMAGE && imageModel != null) {
                    AsyncImage(
                        model = imageModel,
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 220.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.palePink)
                    )
                } else if (item.isEditableText) {
                    OutlinedTextField(
                        value = editedText,
                        onValueChange = { editedText = it },
                        label = { Text("Isi Kode / Teks") },
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .testTag("queue_preview_text_input")
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.palePink,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Tipe: ${item.detectedKind.label}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                            item.mimeType?.let {
                                Text("MIME: $it", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = palette.textMuted)
                            }
                            Text(
                                "File binary siap diupload utuh. Anda dapat mengubah nama atau path tujuan di atas.",
                                fontSize = 11.sp,
                                color = palette.textMuted
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = ExplorerFileActionUtils.sanitizeRelativePath(editedPath)
                    if (clean.isNotEmpty()) {
                        onSaveChanges(clean, if (item.isEditableText) editedText else null)
                    }
                },
                enabled = editedPath.isNotBlank(),
                colors = palette.primaryButtonColors(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                colors = palette.outlinedActionColors(),
                border = palette.outlinedActionBorder(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Tutup")
            }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.98f)
    )
}
