package dev.bagja.alisagit.ui.components

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.ui.viewinterop.AndroidView
import dev.bagja.alisagit.util.LazyZipEntryInfo
import dev.bagja.alisagit.util.LazyZipPreviewHelper
import dev.bagja.alisagit.util.SmartCacheManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private fun formatDurationMs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}

/**
 * Lightweight built-in Android VideoView/MediaPlayer previewer with:
 * - Play / Pause
 * - Seekbar
 * - Playback speed (0.5x, 1.0x, 1.25x, 1.5x, 2.0x)
 * - Fullscreen / rotation toggle
 */
@Composable
fun AlisaVideoPlayerPane(
    videoUri: Uri,
    title: String = "Video",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableStateOf(0) }
    var positionMs by remember { mutableStateOf(0) }
    var speed by remember { mutableStateOf(1.0f) }
    var isRotatedFullscreen by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val speeds = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)

    LaunchedEffect(isPlaying, videoViewRef) {
        while (isPlaying) {
            videoViewRef?.let { vv ->
                runCatching {
                    positionMs = vv.currentPosition
                    if (durationMs <= 0 && vv.duration > 0) durationMs = vv.duration
                }
            }
            delay(250L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            if (isRotatedFullscreen) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    fun applySpeed(targetSpeed: Float) {
        speed = targetSpeed
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            mediaPlayerRef?.let { mp ->
                runCatching {
                    val params: PlaybackParams = mp.playbackParams
                    params.speed = targetSpeed
                    mp.playbackParams = params
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0E1110))
            .testTag("alisa_video_player_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 210.dp, max = 380.dp)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(videoUri)
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            durationMs = mp.duration.coerceAtLeast(0)
                            applySpeed(speed)
                            start()
                            isPlaying = true
                        }
                        setOnCompletionListener {
                            isPlaying = false
                            positionMs = durationMs
                        }
                        setOnErrorListener { _, _, _ ->
                            errorMsg = "Gagal memutar video ini."
                            isPlaying = false
                            true
                        }
                        videoViewRef = this
                    }
                },
                update = { vv ->
                    videoViewRef = vv
                },
                modifier = Modifier.fillMaxSize()
            )
            errorMsg?.let {
                Surface(shape = RoundedCornerShape(10.dp), color = Color.Black.copy(alpha = 0.72f)) {
                    Text(it, color = Color(0xFFFFB4AB), modifier = Modifier.padding(12.dp))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Slider(
                value = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                onValueChange = { frac ->
                    val target = (frac * durationMs).toInt()
                    positionMs = target
                    videoViewRef?.seekTo(target)
                },
                modifier = Modifier.testTag("video_player_seekbar")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${formatDurationMs(positionMs)} / ${formatDurationMs(durationMs)}",
                    color = Color(0xFFCDE0D3),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val vv = videoViewRef ?: return@IconButton
                            if (isPlaying) {
                                vv.pause()
                                isPlaying = false
                            } else {
                                vv.start()
                                isPlaying = true
                            }
                        },
                        modifier = Modifier.testTag("video_player_play_pause")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Jeda" else "Putar",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = {
                            isRotatedFullscreen = !isRotatedFullscreen
                            activity?.requestedOrientation = if (isRotatedFullscreen) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        },
                        modifier = Modifier.testTag("video_player_rotate_fullscreen")
                    ) {
                        Icon(
                            imageVector = if (isRotatedFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = "Layar Penuh / Rotasi",
                            tint = Color.White
                        )
                    }
                }
            }
            // Speed chips 0.5x – 2.0x
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                speeds.forEach { sp ->
                    FilterChip(
                        selected = speed == sp,
                        onClick = { applySpeed(sp) },
                        label = { Text("${sp}x", fontSize = 11.sp) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("video_speed_${sp}")
                    )
                }
            }
            Text(
                text = title,
                color = Color(0xFF9EB5A5),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
    }
}

/**
 * Pinch-to-zoom + pan Photo Viewer showing image resolution and file size info.
 */
@Composable
fun AlisaPhotoViewerPane(
    imageFile: File,
    modifier: Modifier = Modifier
) {
    var scale by remember(imageFile.absolutePath) { mutableStateOf(1f) }
    var offsetX by remember(imageFile.absolutePath) { mutableStateOf(0f) }
    var offsetY by remember(imageFile.absolutePath) { mutableStateOf(0f) }

    val decoded = remember(imageFile.absolutePath) {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imageFile.absolutePath, opts)
        val width = opts.outWidth
        val height = opts.outHeight
        val bitmap = runCatching {
            val sampleOpts = BitmapFactory.Options().apply {
                inSampleSize = if (maxOf(width, height) > 2048) 2 else 1
            }
            BitmapFactory.decodeFile(imageFile.absolutePath, sampleOpts)
        }.getOrNull()
        Triple(bitmap, width, height)
    }

    val (bitmap, resW, resH) = decoded
    val sizeLabel = remember(imageFile.absolutePath) { formatCacheBytesReadable(imageFile.length()) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF101412))
            .testTag("alisa_photo_viewer_pane")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(imageFile.absolutePath) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offsetX = 0f
                                offsetY = 0f
                            } else {
                                scale = 2.5f
                            }
                        }
                    )
                }
                .pointerInput(imageFile.absolutePath) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 6f)
                        scale = nextScale
                        if (nextScale > 1f) {
                            offsetX += pan.x
                            offsetY += pan.y
                        } else {
                            offsetX = 0f
                            offsetY = 0f
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = imageFile.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        }
                )
            } else {
                Text("Tidak dapat memuat gambar", color = Color(0xFFFFB4AB))
            }
        }
        Surface(
            color = Color(0xFF1A221E),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (resW > 0 && resH > 0) "${resW}×${resH} px • $sizeLabel" else sizeLabel,
                    color = Color(0xFFD0DDD3),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = String.format(Locale.US, "Zoom %.1fx", scale),
                    color = Color(0xFF81C784),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Lazy ZIP reviewer that lists central-directory metadata without extracting the full archive.
 * Clicking an entry extracts ONLY that single file to temporary preview cache and opens it inline.
 */
@Composable
fun AlisaLazyZipReviewerPane(
    zipFile: File,
    onCacheChanged: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isLoading by remember(zipFile.absolutePath) { mutableStateOf(true) }
    var entries by remember(zipFile.absolutePath) { mutableStateOf<List<LazyZipEntryInfo>>(emptyList()) }
    var errorMsg by remember(zipFile.absolutePath) { mutableStateOf<String?>(null) }
    var extractingEntryName by remember(zipFile.absolutePath) { mutableStateOf<String?>(null) }
    var openedEntry by remember(zipFile.absolutePath) { mutableStateOf<Pair<LazyZipEntryInfo, File>?>(null) }

    LaunchedEffect(zipFile.absolutePath) {
        isLoading = true
        LazyZipPreviewHelper.listEntries(zipFile).fold(
            onSuccess = {
                entries = it
                errorMsg = null
            },
            onFailure = { err ->
                errorMsg = err.localizedMessage ?: "Gagal membaca struktur ZIP"
            }
        )
        isLoading = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("alisa_lazy_zip_reviewer_pane")
    ) {
        val currentOpen = openedEntry
        if (currentOpen != null) {
            val (entryInfo, extractedFile) = currentOpen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { openedEntry = null },
                    modifier = Modifier.testTag("zip_preview_back_to_list")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali ke daftar ZIP")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entryInfo.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Diekstrak 1 file ke temporary cache • ${formatCacheBytesReadable(extractedFile.length())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HorizontalDivider()
            when {
                entryInfo.isImage -> {
                    AlisaPhotoViewerPane(
                        imageFile = extractedFile,
                        modifier = Modifier.weight(1f)
                    )
                }
                entryInfo.isVideo -> {
                    AlisaVideoPlayerPane(
                        videoUri = Uri.fromFile(extractedFile),
                        title = entryInfo.displayName,
                        modifier = Modifier.weight(1f)
                    )
                }
                else -> {
                    val textPreview = remember(extractedFile.absolutePath) {
                        runCatching {
                            val bytes = extractedFile.inputStream().use { input ->
                                val maxRead = 500 * 1024
                                val buf = ByteArray(minOf(extractedFile.length().toInt().coerceAtLeast(1), maxRead))
                                val n = input.read(buf)
                                if (n > 0) buf.copyOf(n) else ByteArray(0)
                            }
                            String(bytes, Charsets.UTF_8)
                        }.getOrDefault("(Tidak dapat membaca konten sebagai teks)")
                    }
                    Surface(
                        color = Color(0xFF141916),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = textPreview,
                            color = Color(0xFFE5EFE8),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .padding(12.dp)
                                .horizontalScroll(rememberScrollState())
                        )
                    }
                }
            }
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${zipFile.name} (${entries.count { !it.isDirectory }} file)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Mode Lazy: hanya file yang kamu klik yang diekstrak ke cache.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(entries, key = { it.name }) { entry ->
                        val isBusy = extractingEntryName == entry.name
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !entry.isDirectory && extractingEntryName == null) {
                                    extractingEntryName = entry.name
                                    scope.launch {
                                        val dir = SmartCacheManager.getSubDir(context, "zip_entries")
                                        LazyZipPreviewHelper.extractSingleEntry(zipFile, entry.name, dir).fold(
                                            onSuccess = { outFile ->
                                                openedEntry = entry to outFile
                                                onCacheChanged()
                                            },
                                            onFailure = { err ->
                                                onNotify(err.localizedMessage ?: "Gagal mengekstrak entry ZIP")
                                            }
                                        )
                                        extractingEntryName = null
                                    }
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        entry.isDirectory -> Icons.Rounded.Folder
                                        entry.isImage -> Icons.Rounded.Image
                                        entry.isVideo -> Icons.Rounded.Movie
                                        else -> Icons.Rounded.Description
                                    },
                                    contentDescription = null,
                                    tint = if (entry.isDirectory) Color(0xFFFFB74D) else MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!entry.isDirectory) {
                                        Text(
                                            text = "${formatCacheBytesReadable(entry.sizeBytes)} (terkompresi ${formatCacheBytesReadable(entry.compressedSizeBytes)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
