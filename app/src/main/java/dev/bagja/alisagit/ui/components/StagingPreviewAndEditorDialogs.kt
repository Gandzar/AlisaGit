package dev.bagja.alisagit.ui.components

import android.content.ClipData
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import dev.bagja.alisagit.data.model.FileEntry
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.ZipExtractor
import kotlinx.coroutines.delay
import java.io.File

fun readStagedEntryBytes(entry: FileEntry): ByteArray {
    val local = entry.localStagingPath
    if (!local.isNullOrBlank()) {
        val file = File(local)
        if (file.exists()) {
            return runCatching { file.readBytes() }.getOrDefault(ByteArray(0))
        }
    }
    if (entry.contentBase64.isEmpty()) return ByteArray(0)
    return runCatching { Base64.decode(entry.contentBase64, Base64.DEFAULT) }
        .getOrDefault(entry.contentBase64.toByteArray(Charsets.UTF_8))
}

@Composable
fun SharedStagingFileItemCard(
    entry: FileEntry,
    titleOverride: String,
    indentDp: Int = 0,
    isModified: Boolean = false,
    palette: KruzenPalette = LocalKruzenPalette.current,
    onToggleSelect: (Boolean) -> Unit,
    onOpenDefault: () -> Unit,
    onOpenCodeEditor: () -> Unit,
    onOpenImagePreview: () -> Unit,
    onOpenMediaPreview: () -> Unit,
    onInspect: () -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onCopyTo: () -> Unit,
    onMoveTo: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = entry.path.substringAfterLast('.', "").lowercase()
    val isImage = ext in setOf("png", "jpg", "jpeg", "webp", "gif", "svg", "bmp")
    val isMedia = ext in setOf("mp4", "mkv", "webm", "mp3", "wav", "ogg", "m4a", "aac")
    val isArchive = ext in setOf("zip", "apk", "jar", "aab", "dex", "so", "bin")

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.cardBg,
        border = BorderStroke(0.75.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentDp.dp)
            .clickable { onOpenDefault() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = entry.isSelected,
                onCheckedChange = onToggleSelect,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("staged_file_checkbox_${entry.path}")
            )

            Icon(
                imageVector = when {
                    isImage -> Icons.Default.Image
                    isMedia -> Icons.Default.PlayCircle
                    isArchive -> Icons.Default.Archive
                    else -> Icons.Default.Code
                },
                contentDescription = null,
                tint = palette.rose,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TrailingNumberFileBadge(fileNameOrPath = entry.path)
                    Text(
                        text = titleOverride,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isModified) {
                        Surface(
                            color = palette.accent.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "Modified",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.dark,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                ThinHighlightText(
                    text = "${entry.path} · ${ZipExtractor.formatSize(entry.size)}",
                    color = palette.textMuted
                )
            }

            var menuExpanded by remember { mutableStateOf(false) }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("staged_file_menu_${entry.path}")
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Menu Aksi File", tint = palette.dark, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Buka di Universal Editor/Viewer") },
                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                        onClick = {
                            menuExpanded = false
                            onOpenCodeEditor()
                        }
                    )
                    if (isImage) {
                        DropdownMenuItem(
                            text = { Text("Pratinjau Gambar (Zoom)") },
                            leadingIcon = { Icon(Icons.Default.Image, null) },
                            onClick = {
                                menuExpanded = false
                                onOpenImagePreview()
                            }
                        )
                    }
                    if (isMedia) {
                        DropdownMenuItem(
                            text = { Text("Putar Media Audio/Video") },
                            leadingIcon = { Icon(Icons.Default.PlayArrow, null) },
                            onClick = {
                                menuExpanded = false
                                onOpenMediaPreview()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Info & Inspektur Arsip/Biner") },
                        leadingIcon = { Icon(Icons.Default.Info, null) },
                        onClick = {
                            menuExpanded = false
                            onInspect()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Export ke Perangkat") },
                        leadingIcon = { Icon(Icons.Default.SaveAlt, null) },
                        onClick = {
                            menuExpanded = false
                            onExport()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Ubah Nama (Rename)") },
                        leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Salin ke Folder") },
                        leadingIcon = { Icon(Icons.Default.FileCopy, null) },
                        onClick = {
                            menuExpanded = false
                            onCopyTo()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Pindahkan ke Folder") },
                        leadingIcon = { Icon(Icons.Default.DriveFileMove, null) },
                        onClick = {
                            menuExpanded = false
                            onMoveTo()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplikat") },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                        onClick = {
                            menuExpanded = false
                            onDuplicate()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Hapus Berkas", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun StagedFileInspectDialog(
    entry: FileEntry,
    onExportClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val context = LocalContext.current
    val toastController = LocalToastController.current
    val bytes = remember(entry) { readStagedEntryBytes(entry) }
    val isZipArchive = entry.path.endsWith(".zip", true) || entry.path.endsWith(".apk", true) || entry.path.endsWith(".jar", true)
    val inspectEntries = remember(bytes) {
        if (isZipArchive) ZipExtractor.inspectZipBytes(bytes) else emptyList()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Info & Inspektur Berkas", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(entry.path, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                ThinHighlightText("Ukuran: ${ZipExtractor.formatSize(entry.size)} (${entry.size} bytes)")
                ThinHighlightText("Status Push: ${if (entry.isSelected) "Akan Di-push" else "Dilewati"}")
                ThinHighlightText("Sumber Staging: ${entry.localStagingPath ?: "Inline Base64 / SQLite"}")

                if (isZipArchive) {
                    Text("Isi Arsip (${inspectEntries.size} berkas):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.dark)
                    Surface(
                        color = palette.dark.copy(alpha = 0.05f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().height(140.dp)
                    ) {
                        LazyColumn(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                            items(inspectEntries) { ie ->
                                Text("${if (ie.isDirectory) "📁" else "📄"} ${ie.path} (${ZipExtractor.formatSize(ie.size)})", fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                } else {
                    Text("Pratinjau Hex / ASCII (1KB pertama):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.dark)
                    val asciiPreview = remember(bytes) {
                        String(bytes.take(1024).toByteArray(), Charsets.UTF_8).replace(Regex("[\\p{Cntrl}&&[^\r\n\t]]"), ".")
                    }
                    Surface(
                        color = palette.dark.copy(alpha = 0.05f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().height(120.dp)
                    ) {
                        Text(asciiPreview, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(8.dp))
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        try {
                            val f = if (!entry.localStagingPath.isNullOrBlank() && File(entry.localStagingPath).exists()) {
                                File(entry.localStagingPath)
                            } else {
                                File(context.cacheDir, entry.path.substringAfterLast('/')).apply { writeBytes(bytes) }
                            }
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                            val isApk = f.name.endsWith(".apk", ignoreCase = true)
                            if (isApk && !context.packageManager.canRequestPackageInstalls()) {
                                toastController.showInfo("Aktifkan izin 'Instal aplikasi tidak dikenal' terlebih dahulu.")
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            } else {
                                val resolvedMime = if (isApk) {
                                    "application/vnd.android.package-archive"
                                } else {
                                    context.contentResolver.getType(uri) ?: "*/*"
                                }
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, resolvedMime)
                                    clipData = ClipData.newRawUri(f.name, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(intent)
                            }
                        } catch (e: Exception) {
                            toastController.showError("Gagal membuka dengan aplikasi luar: ${e.localizedMessage}")
                        }
                    },
                    colors = palette.accentButtonColors()
                ) {
                    Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Buka Luar")
                }
                Button(
                    onClick = onExportClick,
                    colors = palette.primaryButtonColors()
                ) {
                    Icon(Icons.Default.SaveAlt, null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = palette.textActionColors(palette.dark)) { Text("Tutup") }
        },
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
fun StagedImagePreviewDialog(
    entry: FileEntry,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val bytes = remember(entry) { readStagedEntryBytes(entry) }
    val bitmap = remember(bytes) {
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
    }
    var zoomScale by remember(entry) { mutableFloatStateOf(1f) }
    var panOffset by remember(entry) { mutableStateOf(Offset.Zero) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pratinjau Gambar (Pinch-to-Zoom)", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(entry.path, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                ThinHighlightText("Resolusi: ${bitmap?.width ?: 0} x ${bitmap?.height ?: 0} px · ${ZipExtractor.formatSize(entry.size)} · Zoom: ${"%.1f".format(zoomScale)}x")

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFE5E7EB))
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    zoomScale = (zoomScale * zoom).coerceIn(1f, 5f)
                                    if (zoomScale > 1f) {
                                        panOffset = Offset(
                                            x = (panOffset.x + pan.x).coerceIn(-400f, 400f),
                                            y = (panOffset.y + pan.y).coerceIn(-400f, 400f)
                                        )
                                    } else {
                                        panOffset = Offset.Zero
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cell = 16.dp.toPx()
                            val cols = (size.width / cell).toInt() + 1
                            val rows = (size.height / cell).toInt() + 1
                            for (r in 0 until rows) {
                                for (c in 0 until cols) {
                                    if ((r + c) % 2 == 0) {
                                        drawRect(
                                            color = Color.White,
                                            topLeft = Offset(c * cell, r * cell),
                                            size = androidx.compose.ui.geometry.Size(cell, cell)
                                        )
                                    }
                                }
                            }
                        }
                        if (bitmap != null) {
                            AsyncImage(
                                model = bytes,
                                contentDescription = entry.path,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = zoomScale,
                                        scaleY = zoomScale,
                                        translationX = panOffset.x,
                                        translationY = panOffset.y
                                    ),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Icon(Icons.Default.Image, null, tint = palette.rose, modifier = Modifier.size(64.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (zoomScale > 1f) {
                    TextButton(
                        onClick = { zoomScale = 1f; panOffset = Offset.Zero },
                        colors = palette.textActionColors(palette.rose)
                    ) {
                        Text("Reset Zoom")
                    }
                }
                Button(onClick = onDismiss, colors = palette.primaryButtonColors()) { Text("Tutup") }
            }
        },
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
fun StagedMediaPlayerDialog(
    entry: FileEntry,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val context = LocalContext.current
    val toastController = LocalToastController.current
    val playableFile = remember(entry) {
        val existing = entry.localStagingPath?.let { File(it) }
        if (existing != null && existing.exists()) {
            existing
        } else {
            val temp = File(context.cacheDir, "media_${System.currentTimeMillis()}_${entry.path.substringAfterLast('/')}")
            runCatching { temp.writeBytes(readStagedEntryBytes(entry)) }
            temp
        }
    }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }
    val mediaPlayer = remember { MediaPlayer() }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            runCatching {
                if (mediaPlayer.isPlaying) {
                    positionMs = mediaPlayer.currentPosition
                    durationMs = mediaPlayer.duration.coerceAtLeast(1)
                } else {
                    isPlaying = false
                }
            }
            delay(300)
        }
    }

    DisposableEffect(entry) {
        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            }
        }
    }

    fun formatMs(ms: Int): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        return "%02d:%02d".format(totalSec / 60, totalSec % 60)
    }

    AlertDialog(
        onDismissRequest = {
            runCatching { if (mediaPlayer.isPlaying) mediaPlayer.stop(); mediaPlayer.release() }
            onDismiss()
        },
        title = { Text("Pemutar Media", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(entry.path, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                ThinHighlightText("Ukuran: ${ZipExtractor.formatSize(entry.size)}")

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.dark,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        IconButton(
                            onClick = {
                                if (isPlaying) {
                                    runCatching { mediaPlayer.pause() }
                                    isPlaying = false
                                } else {
                                    runCatching {
                                        if (durationMs == 0) {
                                            mediaPlayer.reset()
                                            mediaPlayer.setDataSource(playableFile.absolutePath)
                                            mediaPlayer.prepare()
                                            durationMs = mediaPlayer.duration.coerceAtLeast(1)
                                        }
                                        mediaPlayer.start()
                                        isPlaying = true
                                    }.onFailure {
                                        toastController.showError("Format media tidak didukung pemutar bawaan")
                                    }
                                }
                            },
                            modifier = Modifier.size(64.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(56.dp)
                            )
                        }
                        Slider(
                            value = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f,
                            onValueChange = { ratio ->
                                if (durationMs > 0) {
                                    val seekPos = (ratio * durationMs).toInt()
                                    positionMs = seekPos
                                    runCatching { mediaPlayer.seekTo(seekPos) }
                                }
                            }
                        )
                        Text(
                            text = "${formatMs(positionMs)} / ${formatMs(durationMs)}",
                            fontSize = 11.sp,
                            color = palette.cream
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    runCatching { if (mediaPlayer.isPlaying) mediaPlayer.stop(); mediaPlayer.release() }
                    onDismiss()
                },
                colors = palette.primaryButtonColors()
            ) { Text("Tutup") }
        },
        shape = RoundedCornerShape(20.dp)
    )
}
