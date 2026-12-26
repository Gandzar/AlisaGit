package dev.bagja.alisagit.ui.components

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.ui.theme.LocalKruzenUiTokens
import dev.bagja.alisagit.util.BandwidthLimiter
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

data class LiveMemorySnapshot(
    val heapUsedMb: Float,
    val heapMaxMb: Float,
    val nativeHeapUsedMb: Float,
    val sysUsedGb: Float,
    val sysTotalGb: Float,
    val sysAvailMb: Long,
    val sysUsedPercent: Int,
    val heapUsedPercent: Int,
    val lowMemory: Boolean,
    val liveDownloadKbps: Int = 0,
    val liveUploadKbps: Int = 0
)

fun readLiveMemorySnapshot(context: Context): LiveMemorySnapshot {
    val runtime = Runtime.getRuntime()
    val heapUsedBytes = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
    val heapMaxBytes = runtime.maxMemory().coerceAtLeast(1L)
    val nativeUsedBytes = runCatching { Debug.getNativeHeapAllocatedSize() }.getOrDefault(0L)

    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)

    val totalMem = memInfo.totalMem.coerceAtLeast(1L)
    val availMem = memInfo.availMem.coerceIn(0L, totalMem)
    val usedMem = (totalMem - availMem).coerceAtLeast(0L)

    val (dlRate, ulRate) = BandwidthLimiter.readAndResetRatesKbps()

    val gbDivisor = 1024f * 1024f * 1024f
    val mbDivisor = 1024f * 1024f
    return LiveMemorySnapshot(
        heapUsedMb = heapUsedBytes / mbDivisor,
        heapMaxMb = heapMaxBytes / mbDivisor,
        nativeHeapUsedMb = nativeUsedBytes / mbDivisor,
        sysUsedGb = usedMem / gbDivisor,
        sysTotalGb = totalMem / gbDivisor,
        sysAvailMb = (availMem / (1024L * 1024L)),
        sysUsedPercent = ((usedMem * 100L) / totalMem).toInt().coerceIn(0, 100),
        heapUsedPercent = ((heapUsedBytes * 100L) / heapMaxBytes).toInt().coerceIn(0, 100),
        lowMemory = memInfo.lowMemory,
        liveDownloadKbps = dlRate,
        liveUploadKbps = ulRate
    )
}

/**
 * Draggable floating real-time RAM & Network Debug Overlay visible across all screens
 * when enabled via the Settings switch.
 */
@Composable
fun FloatingRamDebugOverlay(
    visible: Boolean,
    savedXFraction: Float,
    savedYFraction: Float,
    onPositionChanged: (xFraction: Float, yFraction: Float) -> Unit,
    onDismissSwitch: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return

    val context = LocalContext.current
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val perf = LocalAppPerformance.current
    val density = LocalDensity.current

    var snapshot by remember { mutableStateOf(readLiveMemorySnapshot(context)) }
    var expanded by remember { mutableStateOf(false) }

    var xFraction by remember(savedXFraction) { mutableFloatStateOf(savedXFraction.coerceIn(0.02f, 0.90f)) }
    var yFraction by remember(savedYFraction) { mutableFloatStateOf(savedYFraction.coerceIn(0.06f, 0.88f)) }
    var overlaySize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(visible, perf.powerSaveActive) {
        val intervalMs = if (perf.powerSaveActive) 1500L else 1000L
        while (visible) {
            snapshot = readLiveMemorySnapshot(context)
            delay(intervalMs)
        }
    }

    val statusColor = when {
        snapshot.lowMemory || snapshot.heapUsedPercent >= 85 || snapshot.sysUsedPercent >= 90 -> palette.error
        snapshot.heapUsedPercent >= 65 || snapshot.sysUsedPercent >= 75 -> palette.accent
        else -> palette.success
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val maxOffsetX = (containerWidthPx - overlaySize.width).coerceAtLeast(1f)
        val maxOffsetY = (containerHeightPx - overlaySize.height).coerceAtLeast(1f)

        val currentOffsetX = (xFraction * containerWidthPx).coerceIn(0f, maxOffsetX)
        val currentOffsetY = (yFraction * containerHeightPx).coerceIn(0f, maxOffsetY)

        Surface(
            shape = RoundedCornerShape(if (expanded) tokens.cardCornerRadius else 20.dp),
            color = palette.cardBg.copy(alpha = if (perf.effectiveReduceBlur) 0.97f else 0.90f),
            border = BorderStroke(1.25.dp, statusColor.copy(alpha = 0.68f)),
            shadowElevation = if (perf.effectiveReduceBlur) 2.dp else 8.dp,
            modifier = Modifier
                .offset { IntOffset(currentOffsetX.roundToInt(), currentOffsetY.roundToInt()) }
                .onSizeChanged { overlaySize = it }
                .pointerInput(containerWidthPx, containerHeightPx, overlaySize) {
                    detectDragGestures(
                        onDragEnd = {
                            onPositionChanged(
                                xFraction.coerceIn(0.02f, 0.90f),
                                yFraction.coerceIn(0.06f, 0.88f)
                            )
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        val nextX = (xFraction * containerWidthPx + dragAmount.x).coerceIn(0f, maxOffsetX)
                        val nextY = (yFraction * containerHeightPx + dragAmount.y).coerceIn(0f, maxOffsetY)
                        xFraction = if (containerWidthPx > 0f) nextX / containerWidthPx else xFraction
                        yFraction = if (containerHeightPx > 0f) nextY / containerHeightPx else yFraction
                    }
                }
                .widthIn(min = 128.dp, max = 238.dp)
                .testTag("floating_ram_debug_overlay")
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { expanded = !expanded }
                        .testTag("floating_ram_debug_toggle_expand")
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = "RAM ${snapshot.sysUsedPercent}%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = palette.dark
                    )
                    Text(
                        text = "· ${snapshot.heapUsedMb.roundToInt()}MB",
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textMuted
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Ringkas Debug RAM" else "Perluas Debug RAM",
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))
                LinearProgressIndicator(
                    progress = { (snapshot.sysUsedPercent / 100f).coerceIn(0f, 1f) },
                    color = statusColor,
                    trackColor = palette.border.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )

                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(tween(perf.scaledDurationMs(160))) + fadeIn(tween(perf.scaledDurationMs(140))),
                    exit = shrinkVertically(tween(perf.scaledDurationMs(140))) + fadeOut(tween(perf.scaledDurationMs(100)))
                ) {
                    Column(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        RamDebugStatLine(
                            label = "Heap JVM",
                            value = "${snapshot.heapUsedMb.roundToInt()} / ${snapshot.heapMaxMb.roundToInt()} MB (${snapshot.heapUsedPercent}%)"
                        )
                        RamDebugStatLine(
                            label = "Native",
                            value = "${snapshot.nativeHeapUsedMb.roundToInt()} MB"
                        )
                        RamDebugStatLine(
                            label = "Sistem",
                            value = String.format(Locale.US, "%.1f/%.1f GB", snapshot.sysUsedGb, snapshot.sysTotalGb)
                        )
                        RamDebugStatLine(
                            label = "Tersedia",
                            value = "${snapshot.sysAvailMb} MB" + if (snapshot.lowMemory) " (LOW)" else ""
                        )
                        RamDebugStatLine(
                            label = "DL / UL",
                            value = "${snapshot.liveDownloadKbps} / ${snapshot.liveUploadKbps} kbps"
                        )

                        val dlLimit = BandwidthLimiter.activeDownloadLimitKbps()
                        val ulLimit = BandwidthLimiter.activeUploadLimitKbps()
                        if (dlLimit > 0 || ulLimit > 0) {
                            RamDebugStatLine(
                                label = "Limit",
                                value = "↓${BandwidthLimiter.formatBandwidthLabel(dlLimit, false)} ↑${BandwidthLimiter.formatBandwidthLabel(ulLimit, false)}"
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    System.gc()
                                    snapshot = readLiveMemorySnapshot(context)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .testTag("floating_ram_gc_btn")
                            ) {
                                Text("GC", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                            }
                            Button(
                                onClick = onDismissSwitch,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.error.copy(alpha = 0.16f),
                                    contentColor = palette.error
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .testTag("floating_ram_close_btn")
                            ) {
                                Text("Tutup", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RamDebugStatLine(label: String, value: String) {
    val palette = LocalKruzenPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = palette.textMuted,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            color = palette.dark,
            fontWeight = FontWeight.SemiBold
        )
    }
}
