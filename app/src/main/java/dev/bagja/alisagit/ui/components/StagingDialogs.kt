package dev.bagja.alisagit.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.StagingOperationsHelper
import dev.bagja.alisagit.util.ZipExtractor
import dev.bagja.alisagit.viewmodel.PendingZipIntakeItem

@Composable
fun ZipChoiceConfirmationDialog(
    pendingItem: PendingZipIntakeItem,
    totalInQueue: Int,
    initialSmartGitignore: Boolean,
    onChooseExtract: (applyToAll: Boolean, smartGitignore: Boolean) -> Unit,
    onChooseRawZip: (applyToAll: Boolean) -> Unit,
    onCancel: (cancelAll: Boolean) -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    var smartGitignore by remember(pendingItem.id) { mutableStateOf(initialSmartGitignore) }
    var applyToAll by remember(pendingItem.id) { mutableStateOf(totalInQueue > 1) }

    Dialog(onDismissRequest = { onCancel(false) }) {
        ModalToastOverlay()
        Surface(
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            color = palette.opaqueModalBg(0.97f),
            border = BorderStroke(1.dp, palette.modalBorderColor()),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("zip_choice_confirmation_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                contentDescription = "Arsip ZIP",
                                tint = palette.rose,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Konfirmasi File ZIP",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.dark
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ThinHighlightBadge(text = pendingItem.sourceLabel, badgeColor = palette.rose)
                            if (totalInQueue > 1) {
                                ThinHighlightBadge(text = "Antrean $totalInQueue ZIP", badgeColor = palette.accent)
                            }
                        }
                    }
                }

                // File summary card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cream.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = pendingItem.displayName,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.dark,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        ThinHighlightText(
                            text = "Ukuran arsip: ${ZipExtractor.formatSize(pendingItem.sizeBytes)} · Pilih cara memproses sebelum masuk ke antrean upload.",
                            color = palette.textMuted
                        )
                    }
                }

                // 2 Choice Cards
                val extractFg = palette.contrastOn(palette.rose)
                Surface(
                    onClick = { onChooseExtract(applyToAll, smartGitignore) },
                    shape = RoundedCornerShape(16.dp),
                    color = palette.rose,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("zip_choice_extract_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Unarchive, contentDescription = null, tint = extractFg, modifier = Modifier.size(24.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ekstrak Dulu Baru Upload",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = extractFg
                            )
                            Text(
                                text = "Bongkar isi .zip menjadi struktur folder/file di antrean.",
                                fontSize = 11.sp,
                                color = extractFg.copy(alpha = 0.85f)
                            )
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = extractFg)
                    }
                }

                val rawFg = palette.readableInk(palette.dark, containerColor = palette.palePink)
                Surface(
                    onClick = { onChooseRawZip(applyToAll) },
                    shape = RoundedCornerShape(16.dp),
                    color = palette.palePink,
                    border = BorderStroke(1.dp, palette.rose.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("zip_choice_raw_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Inventory2, contentDescription = null, tint = rawFg, modifier = Modifier.size(24.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Upload ZIP Utuh",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = rawFg
                            )
                            Text(
                                text = "Masukkan sebagai 1 file .zip utuh tanpa diekstrak.",
                                fontSize = 11.sp,
                                color = palette.readableInk(palette.textMuted, containerColor = palette.palePink)
                            )
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = rawFg)
                    }
                }

                // Customizing checkboxes inside the ZIP dialog
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { smartGitignore = !smartGitignore }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = smartGitignore,
                            onCheckedChange = { smartGitignore = it },
                            modifier = Modifier.testTag("zip_choice_smart_gitignore_checkbox")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Saring file sampah (.git / node_modules / build) saat ekstrak",
                            fontSize = 11.5.sp,
                            color = palette.dark
                        )
                    }

                    if (totalInQueue > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { applyToAll = !applyToAll }
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = applyToAll,
                                onCheckedChange = { applyToAll = it },
                                modifier = Modifier.testTag("zip_choice_apply_all_checkbox")
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Terapkan pilihan ini ke semua ($totalInQueue) file ZIP di antrean",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.rose
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (totalInQueue > 1) {
                        TextButton(
                            onClick = { onCancel(true) },
                            colors = palette.textActionColors(MaterialTheme.colorScheme.error)
                        ) {
                            Text("Batalkan Semua", fontSize = 12.sp)
                        }
                    }
                    TextButton(
                        onClick = { onCancel(false) },
                        colors = palette.textActionColors(palette.dark)
                    ) {
                        Text("Batal", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun WrapToFolderDialog(
    rootLooseCount: Int,
    sampleFileName: String?,
    onConfirmWrap: (folderName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    var folderName by remember { mutableStateOf("source-files") }
    val sanitized = remember(folderName) { StagingOperationsHelper.sanitizeFolderName(folderName) }
    val isValid = sanitized.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.DriveFolderUpload, contentDescription = null, tint = palette.rose)
                Text("Bungkus File Root ke Folder Baru", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ThinHighlightText(
                    text = "$rootLooseCount file lepas di direktori root akan dipindahkan masuk ke folder baru. Folder lain yang sudah ada di root tetap utuh.",
                    color = palette.textMuted
                )
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Nama Folder Baru di Root") },
                    placeholder = { Text("misal: src atau assets") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wrap_folder_name_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("src", "app", "assets", "files", "release").forEach { suggestion ->
                        FilterChip(
                            selected = sanitized == suggestion,
                            onClick = { folderName = suggestion },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.rose,
                                selectedLabelColor = palette.contrastOn(palette.rose),
                                labelColor = palette.readableInk(palette.dark)
                            ),
                            label = { Text(suggestion, fontSize = 11.sp) }
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.palePink.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val sample = sampleFileName?.substringAfterLast('/') ?: "file.txt"
                    Text(
                        text = if (isValid) "Contoh hasil: $sanitized/$sample" else "Masukkan nama folder yang valid",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = if (isValid) palette.dark else MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmWrap(sanitized) },
                enabled = isValid,
                colors = palette.roseButtonColors(),
                modifier = Modifier.testTag("confirm_wrap_folder_btn")
            ) {
                Text("Bungkus ($rootLooseCount File)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = palette.textActionColors(palette.dark)) { Text("Batal") }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}

@Composable
fun RenameStagedItemDialog(
    title: String,
    initialName: String,
    label: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    var newName by remember(initialName) { mutableStateOf(initialName) }
    val valid = newName.trim().trim('/').isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text(label) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_staged_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(newName.trim()) },
                enabled = valid,
                colors = palette.primaryButtonColors(),
                modifier = Modifier.testTag("confirm_rename_staged_btn")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = palette.textActionColors(palette.dark)) { Text("Batal") }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}

@Composable
fun CopyMoveStagedItemDialog(
    isCopy: Boolean,
    isFolder: Boolean,
    itemLabel: String,
    initialDestFolder: String,
    existingFolders: List<String>,
    onConfirm: (destFolder: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    var destFolder by remember(initialDestFolder) { mutableStateOf(initialDestFolder) }
    val actionWord = if (isCopy) "Salin" else "Pindahkan"
    val targetWord = if (isFolder) "Folder" else "Berkas"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$actionWord $targetWord ke Folder", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThinHighlightText("Item: $itemLabel")
                OutlinedTextField(
                    value = destFolder,
                    onValueChange = { destFolder = it },
                    label = { Text("Folder Tujuan (kosong = root, misal: src/utils)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("copy_move_dest_input")
                )
                if (existingFolders.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val folderChipColors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.rose,
                            selectedLabelColor = palette.contrastOn(palette.rose),
                            labelColor = palette.readableInk(palette.dark)
                        )
                        FilterChip(
                            selected = destFolder.trim().isEmpty(),
                            onClick = { destFolder = "" },
                            colors = folderChipColors,
                            label = { Text("(root)", fontSize = 10.5.sp) }
                        )
                        existingFolders.take(8).forEach { folder ->
                            FilterChip(
                                selected = destFolder.trim().trim('/') == folder,
                                onClick = { destFolder = folder },
                                colors = folderChipColors,
                                label = { Text(folder, fontSize = 10.5.sp) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(destFolder.trim().trim('/')) },
                colors = palette.primaryButtonColors(),
                modifier = Modifier.testTag("confirm_copy_move_btn")
            ) {
                Text(actionWord)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = palette.textActionColors(palette.dark)) { Text("Batal") }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}

@Composable
fun NewStagedFolderDialog(
    initialPath: String,
    onConfirm: (cleanFolderPath: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    var folderName by remember(initialPath) {
        mutableStateOf(if (initialPath.isNotBlank()) "$initialPath/" else "")
    }
    val clean = StagingOperationsHelper.sanitizeFolderName(folderName)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Folder Baru di Staging", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = folderName,
                onValueChange = { folderName = it },
                label = { Text("Nama Folder (e.g. .github/workflows)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_staged_folder_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (clean.isNotBlank()) onConfirm(clean) },
                enabled = clean.isNotBlank(),
                colors = palette.primaryButtonColors(),
                modifier = Modifier.testTag("confirm_new_staged_folder_btn")
            ) {
                Text("Buat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = palette.textActionColors(palette.dark)) { Text("Batal") }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}

@Composable
fun NewStagedFileDialog(
    initialPath: String,
    onConfirmCreateAndEdit: (cleanPath: String, content: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    var filePath by remember(initialPath) {
        mutableStateOf(if (initialPath.isNotBlank()) "$initialPath/new_file.txt" else "new_file.txt")
    }
    var fileContent by remember { mutableStateOf("// AlisaGit Staging File\n") }
    val clean = StagingOperationsHelper.cleanRelativePath(filePath)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Berkas Baru", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filePath,
                    onValueChange = { filePath = it },
                    label = { Text("Path Berkas (termasuk .env, .yml, .gitignore)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_staged_file_path_input")
                )
                OutlinedTextField(
                    value = fileContent,
                    onValueChange = { fileContent = it },
                    label = { Text("Isi Berkas Awal") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (clean.isNotBlank()) onConfirmCreateAndEdit(clean, fileContent) },
                enabled = clean.isNotBlank(),
                colors = palette.primaryButtonColors(),
                modifier = Modifier.testTag("confirm_new_staged_file_btn")
            ) {
                Text("Buat & Buka Editor")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = palette.textActionColors(palette.dark)) { Text("Batal") }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}

@Composable
fun DeleteStagedFolderConfirmDialog(
    folderPath: String,
    fileCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hapus Folder dari Staging?", fontWeight = FontWeight.Bold) },
        text = {
            Text("Seluruh $fileCount berkas di dalam '$folderPath/' akan dihapus dari staging.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = palette.errorButtonColors()
            ) {
                Text("Hapus")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = palette.textActionColors(palette.dark)) { Text("Batal") }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}
