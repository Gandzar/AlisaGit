package dev.bagja.alisagit.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.BandwidthLimiter
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Settings section controlling the floating draggable RAM Debug overlay.
 */
@Composable
fun FloatingRamDebugSettingsSection(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val context = LocalContext.current
    var liveSnapshot by remember { mutableStateOf(readLiveMemorySnapshot(context)) }

    LaunchedEffect(Unit) {
        while (true) {
            liveSnapshot = readLiveMemorySnapshot(context)
            delay(1500L)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_floating_ram_debug_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Memory, contentDescription = null, tint = palette.rose, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Debug RAM Melayang",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.dark
                )
                ThinHighlightText(
                    text = "Pantau JVM Heap, Native Heap, RAM sistem & trafik DL/UL secara real-time di semua tab.",
                    color = palette.textMuted
                )
            }
            ThinHighlightBadge(
                text = if (configState.enableFloatingRamDebug) "ON" else "OFF",
                badgeColor = if (configState.enableFloatingRamDebug) palette.success else palette.textMuted
            )
        }

        SettingsSwitchRow(
            title = "Tampilkan Overlay Debug RAM Melayang",
            subtitle = "Pil melayang bebas geser dengan tombol GC ringan & tutup cepat.",
            checked = configState.enableFloatingRamDebug,
            onCheckedChange = { enabled ->
                onUpdateConfig { it.copy(enableFloatingRamDebug = enabled) }
            },
            testTagName = "settings_switch_floating_ram_debug"
        )

        // Compact live readout inside settings even when overlay is OFF
        Surface(
            shape = RoundedCornerShape(tokens.smallCornerRadius),
            color = palette.palePink.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Heap ${liveSnapshot.heapUsedMb.roundToInt()}/${liveSnapshot.heapMaxMb.roundToInt()} MB · Native ${liveSnapshot.nativeHeapUsedMb.roundToInt()} MB",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.dark
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "RAM Sistem: %.1f / %.1f GB (%d%%) · Sisa %d MB",
                            liveSnapshot.sysUsedGb,
                            liveSnapshot.sysTotalGb,
                            liveSnapshot.sysUsedPercent,
                            liveSnapshot.sysAvailMb
                        ),
                        fontSize = 10.5.sp,
                        color = palette.textMuted
                    )
                }
                TextButton(
                    onClick = {
                        onUpdateConfig {
                            it.copy(
                                floatingRamOverlayXFraction = 0.04f,
                                floatingRamOverlayYFraction = 0.16f
                            )
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_ram_reset_pos_btn")
                ) {
                    Text("Reset Posisi", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.rose)
                }
            }
        }
    }
}

/**
 * Settings section providing completely independent Download and Upload bandwidth limiters
 * using custom logarithmic seekbars from 10 kbps up to Unlimited.
 */
@Composable
fun BandwidthLimiterSettingsSection(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_bandwidth_limiter_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Speed, contentDescription = null, tint = palette.rose, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pembatas Koneksi (Upload & Download Terpisah)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.dark
                )
                ThinHighlightText(
                    text = "Atur batas kecepatan custom dari 10 kbps hingga Unlimited secara independen.",
                    color = palette.textMuted
                )
            }
        }

        // DOWNLOAD LIMITER (INDEPENDENT)
        SingleDirectionLimiterControl(
            title = "Batas Kecepatan Download",
            subtitle = "Berlaku untuk unduhan Turbo, artifact, rilis & preview file.",
            icon = Icons.Rounded.Download,
            enabled = configState.enableDownloadSpeedLimit,
            limitKbps = configState.downloadSpeedLimitKbps,
            testTagPrefix = "dl_limit",
            onToggleEnabled = { on ->
                onUpdateConfig {
                    val nextKbps = if (on && it.downloadSpeedLimitKbps == 0) 512 else it.downloadSpeedLimitKbps
                    it.copy(enableDownloadSpeedLimit = on, downloadSpeedLimitKbps = nextKbps)
                }
            },
            onChangeLimit = { kbps ->
                onUpdateConfig { it.copy(downloadSpeedLimitKbps = kbps) }
            }
        )

        HorizontalDivider(color = palette.border)

        // UPLOAD LIMITER (INDEPENDENT)
        SingleDirectionLimiterControl(
            title = "Batas Kecepatan Upload",
            subtitle = "Berlaku terpisah saat unggah file, folder & commit ke GitHub.",
            icon = Icons.Rounded.Upload,
            enabled = configState.enableUploadSpeedLimit,
            limitKbps = configState.uploadSpeedLimitKbps,
            testTagPrefix = "ul_limit",
            onToggleEnabled = { on ->
                onUpdateConfig {
                    val nextKbps = if (on && it.uploadSpeedLimitKbps == 0) 512 else it.uploadSpeedLimitKbps
                    it.copy(enableUploadSpeedLimit = on, uploadSpeedLimitKbps = nextKbps)
                }
            },
            onChangeLimit = { kbps ->
                onUpdateConfig { it.copy(uploadSpeedLimitKbps = kbps) }
            }
        )
    }
}

@Composable
private fun SingleDirectionLimiterControl(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    limitKbps: Int,
    testTagPrefix: String,
    onToggleEnabled: (Boolean) -> Unit,
    onChangeLimit: (Int) -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val perf = LocalAppPerformance.current

    var sliderPos by remember(limitKbps) {
        mutableFloatStateOf(BandwidthLimiter.kbpsToSlider(limitKbps))
    }
    val previewKbps = remember(sliderPos) {
        BandwidthLimiter.sliderToKbps(sliderPos)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSwitchRow(
            title = title,
            subtitle = subtitle,
            checked = enabled,
            onCheckedChange = onToggleEnabled,
            testTagName = "settings_switch_$testTagPrefix"
        )

        AnimatedVisibility(
            visible = enabled,
            enter = expandVertically(tween(perf.scaledDurationMs(180))) + fadeIn(tween(perf.scaledDurationMs(150))),
            exit = shrinkVertically(tween(perf.scaledDurationMs(150))) + fadeOut(tween(perf.scaledDurationMs(120)))
        ) {
            Surface(
                shape = RoundedCornerShape(tokens.smallCornerRadius),
                color = palette.palePink.copy(alpha = 0.30f),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = palette.rose, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Batas Aktif",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.dark
                            )
                        }
                        ThinHighlightBadge(
                            text = BandwidthLimiter.formatBandwidthLabel(previewKbps, includeByteEquivalent = true),
                            badgeColor = if (previewKbps == BandwidthLimiter.UNLIMITED_KBPS) palette.success else palette.rose
                        )
                    }

                    Slider(
                        value = sliderPos,
                        onValueChange = { sliderPos = it },
                        onValueChangeFinished = {
                            onChangeLimit(BandwidthLimiter.sliderToKbps(sliderPos))
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.rose,
                            activeTrackColor = palette.rose,
                            inactiveTrackColor = palette.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_slider_$testTagPrefix")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("10 kbps", fontSize = 10.sp, color = palette.textMuted)
                        Text("1 Mbps", fontSize = 10.sp, color = palette.textMuted)
                        Text("10 Mbps", fontSize = 10.sp, color = palette.textMuted)
                        Text("Unlimited", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                    }

                    // Quick preset chips for instant selection
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BandwidthLimiter.PRESET_KBPS_STEPS.forEach { preset ->
                            val selected = limitKbps == preset
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    sliderPos = BandwidthLimiter.kbpsToSlider(preset)
                                    onChangeLimit(preset)
                                },
                                label = {
                                    Text(
                                        text = BandwidthLimiter.formatBandwidthLabel(preset, includeByteEquivalent = false),
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.rose.copy(alpha = 0.20f),
                                    selectedLabelColor = palette.rose
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_preset_${testTagPrefix}_$preset")
                            )
                        }
                    }
                }
            }
        }
    }
}
