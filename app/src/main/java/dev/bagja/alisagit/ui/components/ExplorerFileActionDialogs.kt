package dev.bagja.alisagit.ui.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.model.RepoContentItem
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.ExplorerFileActionUtils
import dev.bagja.alisagit.util.UploadConflictDecision
import dev.bagja.alisagit.util.ZipExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PickedUploadFile(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String? = null
)

fun readPickedFileMetadata(context: Context, uri: Uri): PickedUploadFile? {
    return runCatching {
        var displayName = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "file"
        var sizeBytes = -1L
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                    val queried = cursor.getString(nameIdx)
                    if (!queried.isNullOrBlank()) displayName = queried
                }
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }
        val cleanName = displayName.trim().substringAfterLast('/').substringAfterLast('\\').ifBlank { "file" }
        val mime = context.contentResolver.getType(uri)
        PickedUploadFile(
            uri = uri,
            displayName = cleanName,
            sizeBytes = sizeBytes.coerceAtLeast(0L),
            mimeType = mime
        )
    }.getOrNull()
}

fun readUriBytes(context: Context, uri: Uri): ByteArray {
    return context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: throw IllegalStateException("Tidak dapat membaca isi file dari perangkat.")
}

@Composable
fun DuplicateFileDialog(
    sourceItem: RepoContentItem,
    currentPath: String,
    branch: String,
    existingPathsLower: Set<String>,
    onConfirm: (destinationPath: String, commitMessage: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    var newFileName by remember(sourceItem.path) {
        mutableStateOf(ExplorerFileActionUtils.buildDuplicateSuggestedName(sourceItem.name))
    }
    var targetFolder by remember(sourceItem.path, currentPath) {
        val sourceParent = sourceItem.path.substringBeforeLast('/', "")
        mutableStateOf(sourceParent.ifBlank { currentPath })
    }
    var commitMessage by remember(sourceItem.path) { mutableStateOf("") }

    val cleanFolder = remember(targetFolder) { ExplorerFileActionUtils.sanitizeRelativePath(targetFolder) }
    val isNameValid = remember(newFileName) { ExplorerFileActionUtils.isValidSingleFileName(newFileName) }
    val resolvedDestination = remember(cleanFolder, newFileName) {
        if (isNameValid) ExplorerFileActionUtils.joinRepoPath(cleanFolder, newFileName.trim()) else ""
    }
    val isSameAsSource = resolvedDestination.equals(sourceItem.path, ignoreCase = true)
    val isConflict = resolvedDestination.isNotEmpty() && !isSameAsSource &&
        resolvedDestination.lowercase() in existingPathsLower

    val validationError = when {
        newFileName.isBlank() -> "Nama file baru wajib diisi."
        !isNameValid -> "Nama file tidak boleh mengandung '/' atau '\\'."
        isSameAsSource -> "Path tujuan sama dengan file sumber."
        isConflict -> "File dengan path ini sudah ada di repository."
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.FileCopy, contentDescription = null, tint = palette.readableInk(palette.rose))
                Text("Duplikat File", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThinHighlightText("Sumber: ${sourceItem.path} · branch $branch")

                OutlinedTextField(
                    value = newFileName,
                    onValueChange = { newFileName = it },
                    label = { Text("Nama File Baru") },
                    singleLine = true,
                    isError = newFileName.isNotEmpty() && (!isNameValid || isSameAsSource || isConflict),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("duplicate_filename_input")
                )

                OutlinedTextField(
                    value = targetFolder,
                    onValueChange = { targetFolder = it },
                    label = { Text("Folder Tujuan (kosong = root)") },
                    placeholder = { Text("contoh: src/backup") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("duplicate_folder_input")
                )

                OutlinedTextField(
                    value = commitMessage,
                    onValueChange = { commitMessage = it },
                    placeholder = { Text("Pesan commit (opsional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("duplicate_commit_input")
                )

                if (resolvedDestination.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isConflict || isSameAsSource) palette.error.copy(alpha = 0.12f) else palette.palePink,
                        border = BorderStroke(
                            1.dp,
                            if (isConflict || isSameAsSource) palette.error.copy(alpha = 0.45f) else palette.border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Preview Path Tujuan",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textMuted
                            )
                            Text(
                                text = resolvedDestination,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                                color = if (isConflict || isSameAsSource) palette.readableInk(palette.error) else palette.dark
                            )
                        }
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError,
                        fontSize = 12.sp,
                        color = palette.readableInk(palette.error),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val msg = commitMessage.trim().ifBlank { "Duplicate ${sourceItem.path} to $resolvedDestination" }
                    onConfirm(resolvedDestination, msg)
                },
                enabled = validationError == null && resolvedDestination.isNotEmpty(),
                colors = palette.primaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("duplicate_confirm_btn")
            ) {
                Text("Duplikat")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                colors = palette.outlinedActionColors(),
                border = palette.outlinedActionBorder(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("duplicate_cancel_btn")
            ) {
                Text("Batal")
            }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}

@Composable
fun OverwriteFileDialog(
    targetItem: RepoContentItem,
    branch: String,
    onLoadExistingText: suspend () -> Result<String>,
    onConfirmOverwrite: (newBytes: ByteArray, commitMessage: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Upload File, 1 = Input Teks
    var pickedFile by remember { mutableStateOf<PickedUploadFile?>(null) }
    var textContent by remember { mutableStateOf("") }
    var hasEditedOrLoadedText by remember { mutableStateOf(false) }
    var isLoadingOldText by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var commitMessage by remember { mutableStateOf("") }
    var pendingConfirmBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingSourceLabel by remember { mutableStateOf("") }
    var isReadingFile by remember { mutableStateOf(false) }

    val singleFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedFile = readPickedFileMetadata(context, uri)
            loadError = null
        }
    }

    val confirmBytes = pendingConfirmBytes
    if (confirmBytes != null) {
        AlertDialog(
            onDismissRequest = { pendingConfirmBytes = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = palette.readableInk(palette.rose))
                    Text("Konfirmasi Timpa Isi File", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Seluruh isi file lama akan diganti dengan konten baru pada satu commit.",
                        fontSize = 13.sp,
                        color = palette.dark
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.palePink,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Target: ${targetItem.path}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                            Text("Branch: $branch", fontSize = 12.sp, color = palette.textMuted)
                            Text("Sumber: $pendingSourceLabel", fontSize = 12.sp, color = palette.textMuted)
                            Text(
                                text = "Ukuran: ${ZipExtractor.formatSize(targetItem.size)} → ${ZipExtractor.formatSize(confirmBytes.size.toLong())}",
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = palette.dark
                            )
                            Text(
                                text = "SHA lama dipakai: ${targetItem.sha.take(7)} (anti HTTP 409)",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = palette.readableInk(palette.rose)
                            )
                        }
                    }
                    val finalMsg = commitMessage.trim().ifBlank { "Overwrite ${targetItem.path} via AlisaGit" }
                    ThinHighlightText("Commit: \"$finalMsg\"")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalMsg = commitMessage.trim().ifBlank { "Overwrite ${targetItem.path} via AlisaGit" }
                        pendingConfirmBytes = null
                        onConfirmOverwrite(confirmBytes, finalMsg)
                    },
                    colors = palette.roseButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("overwrite_final_confirm_btn")
                ) {
                    Text("Timpa Sekarang")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { pendingConfirmBytes = null },
                    colors = palette.outlinedActionColors(),
                    border = palette.outlinedActionBorder(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("overwrite_final_cancel_btn")
                ) {
                    Text("Kembali")
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = palette.opaqueModalBg(0.97f)
        )
        return
    }

    val canProceed = when (activeTab) {
        0 -> pickedFile != null && !isReadingFile
        else -> hasEditedOrLoadedText && !isLoadingOldText
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.FindReplace, contentDescription = null, tint = palette.readableInk(palette.rose))
                Text("Timpa Isi File", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThinHighlightText("${targetItem.path} · ${ZipExtractor.formatSize(targetItem.size)} · SHA ${targetItem.sha.take(7)}")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { activeTab = 0; loadError = null },
                        colors = palette.chipButtonColors(selected = activeTab == 0),
                        border = if (activeTab == 0) null else palette.outlinedActionBorder(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("overwrite_tab_upload")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Upload File", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = { activeTab = 1; loadError = null },
                        colors = palette.chipButtonColors(selected = activeTab == 1),
                        border = if (activeTab == 1) null else palette.outlinedActionBorder(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("overwrite_tab_text")
                    ) {
                        Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Input Teks", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (activeTab == 0) {
                    OutlinedButton(
                        onClick = { singleFilePicker.launch(arrayOf("*/*")) },
                        colors = palette.outlinedActionColors(),
                        border = palette.outlinedActionBorder(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("overwrite_pick_file_btn")
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (pickedFile == null) "Pilih File Pengganti" else "Ganti File Pengganti")
                    }

                    pickedFile?.let { file ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.palePink,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = file.displayName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.dark,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Ukuran: ${ZipExtractor.formatSize(targetItem.size)} → ${ZipExtractor.formatSize(file.sizeBytes)}",
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                coroutineScope.launch {
                                    isLoadingOldText = true
                                    loadError = null
                                    onLoadExistingText().fold(
                                        onSuccess = { loaded ->
                                            textContent = loaded
                                            hasEditedOrLoadedText = true
                                        },
                                        onFailure = { err ->
                                            loadError = "Gagal memuat isi lama: ${err.localizedMessage}"
                                        }
                                    )
                                    isLoadingOldText = false
                                }
                            },
                            enabled = !isLoadingOldText,
                            colors = palette.textActionColors(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("overwrite_load_old_btn")
                        ) {
                            if (isLoadingOldText) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                            } else {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text("Muat Isi Lama", fontSize = 12.sp)
                        }
                    }
                    OutlinedTextField(
                        value = textContent,
                        onValueChange = {
                            textContent = it
                            hasEditedOrLoadedText = true
                        },
                        label = { Text("Konten Baru") },
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .testTag("overwrite_text_input")
                    )
                }

                OutlinedTextField(
                    value = commitMessage,
                    onValueChange = { commitMessage = it },
                    placeholder = { Text("Pesan commit (opsional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overwrite_commit_input")
                )

                if (loadError != null) {
                    Text(
                        text = loadError!!,
                        fontSize = 12.sp,
                        color = palette.readableInk(palette.error)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (activeTab == 0) {
                        val file = pickedFile ?: return@Button
                        coroutineScope.launch {
                            isReadingFile = true
                            loadError = null
                            val bytesResult = withContext(Dispatchers.IO) {
                                runCatching { readUriBytes(context, file.uri) }
                            }
                            isReadingFile = false
                            bytesResult.fold(
                                onSuccess = { bytes ->
                                    pendingSourceLabel = "Upload (${file.displayName})"
                                    pendingConfirmBytes = bytes
                                },
                                onFailure = { err ->
                                    loadError = "Gagal membaca file: ${err.localizedMessage}"
                                }
                            )
                        }
                    } else {
                        pendingSourceLabel = "Input teks manual"
                        pendingConfirmBytes = textContent.toByteArray(Charsets.UTF_8)
                    }
                },
                enabled = canProceed,
                colors = palette.primaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("overwrite_review_btn")
            ) {
                Text(if (isReadingFile) "Membaca..." else "Lanjutkan")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                colors = palette.outlinedActionColors(),
                border = palette.outlinedActionBorder(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("overwrite_cancel_btn")
            ) {
                Text("Batal")
            }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}

@Composable
fun MultiFolderCreateDialog(
    currentPath: String,
    branch: String,
    onConfirm: (normalizedFolderPaths: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val folderInputs = remember { mutableStateListOf("") }

    val normalizedFolders by remember {
        derivedStateOf {
            ExplorerFileActionUtils.normalizeAndDeduplicateFolderPaths(currentPath, folderInputs.toList())
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = palette.readableInk(palette.rose))
                    Text("Buat Folder Baru", fontWeight = FontWeight.Bold)
                }
                IconButton(
                    onClick = { folderInputs.add("") },
                    modifier = Modifier.testTag("add_folder_row_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddCircle,
                        contentDescription = "Tambah baris folder",
                        tint = palette.readableInk(palette.rose)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThinHighlightText("Mendukung folder tunggal maupun bersarang (contoh: src/ui/components).")

                folderInputs.forEachIndexed { index, value ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { folderInputs[index] = it },
                            label = { Text("Folder ${index + 1}") },
                            placeholder = { Text("mis. folder/x/x/x") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("folder_input_$index")
                        )
                        if (folderInputs.size > 1) {
                            IconButton(
                                onClick = { folderInputs.removeAt(index) },
                                modifier = Modifier.testTag("remove_folder_row_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RemoveCircleOutline,
                                    contentDescription = "Hapus Folder ${index + 1}",
                                    tint = palette.readableInk(palette.error)
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { folderInputs.add("") },
                    colors = palette.outlinedActionColors(),
                    border = palette.outlinedActionBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("add_folder_row_footer_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Folder (${folderInputs.size + 1})")
                }

                if (normalizedFolders.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.palePink,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Preview (${normalizedFolders.size} folder · 1 commit atomic di $branch)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.dark
                            )
                            normalizedFolders.take(8).forEach { path ->
                                Text(
                                    text = "• $path/.gitkeep",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (normalizedFolders.size > 8) {
                                Text(
                                    text = "... dan ${normalizedFolders.size - 8} folder lainnya",
                                    fontSize = 11.sp,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }

                ThinHighlightText("GitHub tidak menyimpan folder kosong, sistem otomatis membuat file .gitkeep di setiap folder.")
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(normalizedFolders) },
                enabled = normalizedFolders.isNotEmpty(),
                colors = palette.primaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("create_folders_confirm_btn")
            ) {
                Text(if (normalizedFolders.size > 1) "Buat ${normalizedFolders.size} Folder" else "Buat Folder")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                colors = palette.outlinedActionColors(),
                border = palette.outlinedActionBorder(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("create_folders_cancel_btn")
            ) {
                Text("Batal")
            }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}

@Composable
fun CreateOrUploadFileDialog(
    currentPath: String,
    branch: String,
    onCreateManualFile: (fileName: String, content: String, commitMessage: String) -> Unit,
    onProceedUploadConfirm: (files: List<PickedUploadFile>, commitMessage: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val context = LocalContext.current

    var activeMode by remember { mutableIntStateOf(0) } // 0 = Manual, 1 = Upload Multi-File
    var newFileName by remember { mutableStateOf("") }
    var newFileContent by remember { mutableStateOf("") }
    var newFileCommitMsg by remember { mutableStateOf("") }
    val selectedUploadFiles = remember { mutableStateListOf<PickedUploadFile>() }

    val multiFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val existingKeys = selectedUploadFiles.map { it.displayName.lowercase() }.toMutableSet()
            uris.forEach { uri ->
                val meta = readPickedFileMetadata(context, uri)
                if (meta != null) {
                    val key = meta.displayName.lowercase()
                    if (existingKeys.add(key)) {
                        selectedUploadFiles.add(meta)
                    } else {
                        val idx = selectedUploadFiles.indexOfFirst { it.displayName.equals(meta.displayName, ignoreCase = true) }
                        if (idx >= 0) selectedUploadFiles[idx] = meta
                    }
                }
            }
        }
    }

    val totalUploadBytes = remember(selectedUploadFiles.size, selectedUploadFiles.toList()) {
        selectedUploadFiles.sumOf { it.sizeBytes }
    }
    val folderLabel = currentPath.ifBlank { "/ (root)" }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat File Baru di GitHub", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { activeMode = 0 },
                        colors = palette.chipButtonColors(selected = activeMode == 0),
                        border = if (activeMode == 0) null else palette.outlinedActionBorder(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("create_file_mode_manual")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Manual", fontSize = 12.sp)
                    }
                    Button(
                        onClick = { activeMode = 1 },
                        colors = palette.chipButtonColors(selected = activeMode == 1),
                        border = if (activeMode == 1) null else palette.outlinedActionBorder(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("create_file_mode_upload")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Upload File", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (activeMode == 0) {
                    OutlinedTextField(
                        value = newFileName,
                        onValueChange = { newFileName = it },
                        label = { Text("Nama File (e.g., .gitignore, config.json)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_file_name_input")
                    )
                    OutlinedTextField(
                        value = newFileContent,
                        onValueChange = { newFileContent = it },
                        label = { Text("Isi Konten File") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .testTag("create_file_content_input")
                    )
                    OutlinedTextField(
                        value = newFileCommitMsg,
                        onValueChange = { newFileCommitMsg = it },
                        placeholder = { Text("Pesan commit (opsional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_file_commit_input")
                    )
                    ThinHighlightText("File akan langsung di-commit ke branch $branch")
                } else {
                    ThinHighlightText("Tujuan: $folderLabel · branch $branch")

                    Button(
                        onClick = { multiFilePicker.launch(arrayOf("*/*")) },
                        colors = palette.outlinedActionColors(),
                        border = palette.outlinedActionBorder(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("create_file_pick_multi_btn")
                    ) {
                        Icon(Icons.Default.LibraryAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (selectedUploadFiles.isEmpty()) "Pilih File dari Perangkat" else "Tambah File Lain")
                    }

                    if (selectedUploadFiles.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.palePink,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                selectedUploadFiles.forEachIndexed { idx, file ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = file.displayName,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.dark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = ZipExtractor.formatSize(file.sizeBytes),
                                                fontSize = 11.sp,
                                                color = palette.textMuted
                                            )
                                        }
                                        IconButton(
                                            onClick = { selectedUploadFiles.removeAt(idx) },
                                            modifier = Modifier.testTag("remove_upload_queue_$idx")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Hapus ${file.displayName}",
                                                tint = palette.readableInk(palette.error),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (idx < selectedUploadFiles.lastIndex) {
                                        HorizontalDivider(color = palette.border.copy(alpha = 0.5f))
                                    }
                                }
                                HorizontalDivider(color = palette.border)
                                Text(
                                    text = "Total: ${selectedUploadFiles.size} file · ${ZipExtractor.formatSize(totalUploadBytes)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.dark,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = newFileCommitMsg,
                        onValueChange = { newFileCommitMsg = it },
                        placeholder = { Text("Pesan commit (opsional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_file_upload_commit_input")
                    )
                }
            }
        },
        confirmButton = {
            if (activeMode == 0) {
                Button(
                    onClick = { onCreateManualFile(newFileName.trim(), newFileContent, newFileCommitMsg) },
                    enabled = newFileName.isNotBlank(),
                    colors = palette.primaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("create_file_confirm_btn")
                ) {
                    Text("Buat File")
                }
            } else {
                Button(
                    onClick = { onProceedUploadConfirm(selectedUploadFiles.toList(), newFileCommitMsg) },
                    enabled = selectedUploadFiles.isNotEmpty(),
                    colors = palette.primaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("create_file_upload_next_btn")
                ) {
                    Text("Upload ${selectedUploadFiles.size} File")
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                colors = palette.outlinedActionColors(),
                border = palette.outlinedActionBorder(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("create_file_cancel_btn")
            ) {
                Text("Batal")
            }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}

@Composable
fun UploadMultiFileConfirmDialog(
    repoFullName: String,
    branch: String,
    targetFolder: String,
    files: List<PickedUploadFile>,
    initialCommitMessage: String,
    onConfirmUpload: (commitMessage: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    var commitMessage by remember(initialCommitMessage) { mutableStateOf(initialCommitMessage) }
    val totalBytes = remember(files) { files.sumOf { it.sizeBytes } }
    val folderLabel = targetFolder.ifBlank { "/ (root)" }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CloudUpload, contentDescription = null, tint = palette.readableInk(palette.rose))
                Text("Konfirmasi Upload File", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.palePink,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Repo: $repoFullName", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                        Text("Branch: $branch", fontSize = 12.sp, color = palette.textMuted)
                        Text("Folder: $folderLabel", fontSize = 12.sp, color = palette.textMuted)
                        Text(
                            text = "${files.size} file · Total ${ZipExtractor.formatSize(totalBytes)}",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            color = palette.dark
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 170.dp)
                        .background(palette.cardBg, RoundedCornerShape(12.dp)),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(files, key = { it.uri.toString() + it.displayName }) { file ->
                        val fullTarget = ExplorerFileActionUtils.joinRepoPath(targetFolder, file.displayName)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.displayName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.dark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = fullTarget,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = ZipExtractor.formatSize(file.sizeBytes),
                                fontSize = 11.sp,
                                color = palette.textMuted
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = commitMessage,
                    onValueChange = { commitMessage = it },
                    label = { Text("Pesan commit (opsional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_confirm_commit_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmUpload(commitMessage.trim()) },
                colors = palette.primaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("upload_confirm_submit_btn")
            ) {
                Text("Upload Sekarang")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                colors = palette.outlinedActionColors(),
                border = palette.outlinedActionBorder(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("upload_confirm_cancel_btn")
            ) {
                Text("Batal")
            }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}

@Composable
fun UploadConflictDecisionDialog(
    conflictFileNames: List<String>,
    totalFileCount: Int,
    folderPath: String,
    onDecision: (UploadConflictDecision) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val folderLabel = folderPath.ifBlank { "/ (root)" }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = palette.readableInk(palette.rose))
                Text("File Sudah Ada (${conflictFileNames.size})", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${conflictFileNames.size} dari $totalFileCount file yang dipilih sudah ada di folder $folderLabel. Pilih tindakan untuk file yang bentrok:",
                    fontSize = 13.sp,
                    color = palette.dark
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.palePink,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .padding(10.dp)
                            .heightIn(max = 150.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        conflictFileNames.forEach { name ->
                            Text(
                                text = "• $name",
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = palette.dark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onDecision(UploadConflictDecision.OVERWRITE_EXISTING) },
                        colors = palette.roseButtonColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("upload_conflict_overwrite_btn")
                    ) {
                        Icon(Icons.Default.FindReplace, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Timpa File yang Ada (Pakai SHA Lama)", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { onDecision(UploadConflictDecision.SKIP_CONFLICTS) },
                        colors = palette.outlinedActionColors(),
                        border = palette.outlinedActionBorder(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("upload_conflict_skip_btn")
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Lewati File Bentrok", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = palette.textActionColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("upload_conflict_cancel_btn")
            ) {
                Text("Batal")
            }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}
