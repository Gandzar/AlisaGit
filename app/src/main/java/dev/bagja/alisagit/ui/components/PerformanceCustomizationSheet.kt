package dev.bagja.alisagit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.*
import kotlin.math.roundToInt

/**
 * Reusable Switch row enforcing >= 48.dp touch targets and crisp anti-truncation layout.
 */
@Composable
fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTagName: String? = null
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    Surface(
        shape = RoundedCornerShape(tokens.smallCornerRadius),
        color = if (checked && enabled) palette.palePink.copy(alpha = 0.52f) else palette.cream.copy(alpha = 0.32f),
        border = BorderStroke(
            width = if (checked && enabled) 1.dp else 0.75.dp,
            color = if (checked && enabled) palette.rose.copy(alpha = 0.50f) else palette.border
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(tokens.smallCornerRadius))
            .clickable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) }
            .let { m -> if (testTagName != null) m.testTag(testTagName) else m }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) palette.dark else palette.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 10.5.sp,
                        color = palette.textMuted,
                        lineHeight = 14.sp
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.cream,
                    checkedTrackColor = palette.rose
                )
            )
        }
    }
}

/**
 * Full Adaptive Control Panel Settings section (Edge Notch, Floating Pill, Global/Per-Tab,
 * Left/Right edge, Y-offset slider, Auto-Hide on Scroll, Auto-Close Panel).
 */
@Composable
fun AdaptiveControlPanelSettingsSection(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val globalMode = ControlPanelMode.fromId(configState.controlPanelGlobalMode)
    val notchSide = EdgeNotchSide.fromId(configState.edgeNotchSide)
    val perTabMap = remember(configState.controlPanelPerTabJson) {
        PerformancePolicyEngine.parsePerTabOverrides(configState.controlPanelPerTabJson)
    }
    var yOffsetSlider by remember(configState.edgeNotchYFraction) {
        mutableFloatStateOf(configState.edgeNotchYFraction.coerceIn(0.14f, 0.84f))
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Mode Panel Kontrol Atas (5 Tab Utama)",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = palette.dark
        )
        ThinHighlightText(
            text = "Berlaku di Dashboard, Downloads, Actions/CI/CD, Workflows, dan Cloud File Manager. Poni Samping & Tombol Melayang saling eksklusif agar tidak bertumpuk.",
            color = palette.textMuted
        )

        SettingsSwitchRow(
            title = "Mode Poni Samping Vertikal (Edge Notch)",
            subtitle = "Lipat header & filter menjadi kapsul kaca tipis di tepi layar. Ketuk/geser masuk untuk membuka drawer.",
            checked = globalMode == ControlPanelMode.EDGE_NOTCH,
            onCheckedChange = { on ->
                onUpdateConfig {
                    val next = PerformancePolicyEngine.resolveExclusiveMode(
                        current = ControlPanelMode.fromId(it.controlPanelGlobalMode),
                        toggledMode = ControlPanelMode.EDGE_NOTCH,
                        turnOn = on
                    )
                    it.copy(controlPanelGlobalMode = next.id)
                }
            },
            testTagName = "switch_edge_notch_mode"
        )

        SettingsSwitchRow(
            title = "Mode Tombol Melayang (Floating Pill)",
            subtitle = "Ubah kontrol menjadi pil melayang bebas geser yang membuka Modal Glass Bottom Sheet.",
            checked = globalMode == ControlPanelMode.FLOATING_PILL,
            onCheckedChange = { on ->
                onUpdateConfig {
                    val next = PerformancePolicyEngine.resolveExclusiveMode(
                        current = ControlPanelMode.fromId(it.controlPanelGlobalMode),
                        toggledMode = ControlPanelMode.FLOATING_PILL,
                        turnOn = on
                    )
                    it.copy(controlPanelGlobalMode = next.id)
                }
            },
            testTagName = "switch_floating_pill_mode"
        )

        if (globalMode == ControlPanelMode.EDGE_NOTCH || configState.controlPanelPerTabEnabled) {
            Surface(
                shape = RoundedCornerShape(tokens.smallCornerRadius),
                color = palette.cream.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Posisi Poni Samping (Kiri / Kanan)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.dark
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EdgeNotchSide.entries.forEach { side ->
                            FilterChip(
                                selected = notchSide == side,
                                onClick = { onUpdateConfig { it.copy(edgeNotchSide = side.id) } },
                                label = { Text(side.label, fontSize = 11.5.sp, maxLines = 1) },
                                colors = palette.filterChipColors(selectedContainer = palette.rose),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("notch_side_${side.id.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Posisi Vertikal Poni (Y-Offset)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                        ThinHighlightBadge("${(yOffsetSlider * 100).roundToInt()}%", badgeColor = palette.rose)
                    }
                    Slider(
                        value = yOffsetSlider,
                        onValueChange = { yOffsetSlider = it.coerceIn(0.14f, 0.84f) },
                        onValueChangeFinished = {
                            onUpdateConfig { it.copy(edgeNotchYFraction = yOffsetSlider.coerceIn(0.14f, 0.84f)) }
                        },
                        valueRange = 0.14f..0.84f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.rose,
                            activeTrackColor = palette.rose,
                            inactiveTrackColor = palette.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("slider_edge_notch_y")
                    )
                }
            }
        }

        SettingsSwitchRow(
            title = "Auto-Hide Bar saat Scroll (Fullscreen Baca)",
            subtitle = "Sembunyikan Header & Bottom Nav saat scroll turun melewati 44dp tanpa lompatan layout.",
            checked = configState.autoHideBarsOnScroll,
            onCheckedChange = { on -> onUpdateConfig { it.copy(autoHideBarsOnScroll = on) } },
            testTagName = "switch_auto_hide_bars"
        )

        SettingsSwitchRow(
            title = "Auto-Close Panel Kontrol",
            subtitle = "Otomatis tutup side drawer / sheet melayang saat area luar diketuk atau filter dipilih.",
            checked = configState.autoCloseControlPanel,
            onCheckedChange = { on -> onUpdateConfig { it.copy(autoCloseControlPanel = on) } },
            testTagName = "switch_auto_close_panel"
        )

        SettingsSwitchRow(
            title = "Atur Tata Letak Panel Per-Tab",
            subtitle = "Aktifkan untuk memilih Normal / Poni Samping / Melayang berbeda di tiap tab utama.",
            checked = configState.controlPanelPerTabEnabled,
            onCheckedChange = { on -> onUpdateConfig { it.copy(controlPanelPerTabEnabled = on) } },
            testTagName = "switch_per_tab_control_panel"
        )

        if (configState.controlPanelPerTabEnabled) {
            Surface(
                shape = RoundedCornerShape(tokens.smallCornerRadius),
                color = palette.cream.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdaptiveTabKeys.all.forEach { (tabKey, tabLabel) ->
                        val curMode = perTabMap[tabKey] ?: globalMode
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tabLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ControlPanelMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = curMode == mode,
                                        onClick = {
                                            val updated = perTabMap.toMutableMap().apply { put(tabKey, mode) }
                                            onUpdateConfig {
                                                it.copy(
                                                    controlPanelPerTabJson = PerformancePolicyEngine.encodePerTabOverrides(updated)
                                                )
                                            }
                                        },
                                        label = { Text(mode.label, fontSize = 10.5.sp, maxLines = 1) },
                                        colors = palette.filterChipColors(selectedContainer = palette.rose),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("per_tab_${tabKey}_${mode.id.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full Performance, Animation (`0.1x–2.0x`), 10-step FPS (`10/24/30/60/70/80/90/100/110/120`),
 * Auto Power Save (BatteryManager + threshold `5%–50%`), and Quick Presets section.
 */
@Composable
fun PerformanceControlsSection(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val perf = LocalAppPerformance.current

    var animSlider by remember(configState.animationSpeedScale) {
        mutableFloatStateOf(PerformancePolicyEngine.clampAnimationSpeed(configState.animationSpeedScale))
    }
    var fpsIndex by remember(configState.targetRefreshFps) {
        mutableFloatStateOf(PerformancePolicyEngine.fpsIndexOf(configState.targetRefreshFps).toFloat())
    }
    var batteryThresholdSlider by remember(configState.powerSaveBatteryThreshold) {
        mutableFloatStateOf(configState.powerSaveBatteryThreshold.coerceIn(5, 50).toFloat())
    }

    val currentFps = PerformancePolicyEngine.fpsAtIndex(fpsIndex.roundToInt())

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Preset Cepat Performa",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = palette.dark
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PerformancePreset.entries.forEach { preset ->
                val isSelected = configState.enableGlobalAnimations == preset.animEnabled &&
                    configState.targetRefreshFps == preset.targetFps &&
                    configState.reduceBlurEffects == preset.reduceBlur
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        animSlider = preset.animSpeed
                        fpsIndex = PerformancePolicyEngine.fpsIndexOf(preset.targetFps).toFloat()
                        onUpdateConfig {
                            it.copy(
                                enableGlobalAnimations = preset.animEnabled,
                                animationSpeedScale = preset.animSpeed,
                                targetRefreshFps = preset.targetFps,
                                reduceBlurEffects = preset.reduceBlur,
                                autoPowerSaveEnabled = preset.autoPowerSave
                            )
                        }
                    },
                    label = { Text(preset.label, fontSize = 11.sp, maxLines = 1) },
                    colors = palette.filterChipColors(selectedContainer = palette.rose),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("perf_preset_${preset.id.lowercase()}")
                )
            }
        }

        if (perf.powerSaveActive) {
            Surface(
                shape = RoundedCornerShape(tokens.smallCornerRadius),
                color = Color(0xFFFFF3E0),
                border = BorderStroke(1.dp, Color(0xFFFB8C00)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.BatterySaver, contentDescription = null, tint = Color(0xFFE65100), modifier = Modifier.size(18.dp))
                    Text(
                        text = "Hemat Daya Aktif${perf.batteryPercent?.let { " ($it%)" } ?: ""}: animasi disetel instan & blur dimatikan sementara. Nilai slider Anda tetap tersimpan.",
                        fontSize = 11.sp,
                        color = Color(0xFF4E342E),
                        lineHeight = 15.sp
                    )
                }
            }
        }

        SettingsSwitchRow(
            title = "Aktifkan Animasi Global",
            subtitle = "Matikan untuk transisi instan 0ms di HP spesifikasi rendah.",
            checked = configState.enableGlobalAnimations,
            onCheckedChange = { on -> onUpdateConfig { it.copy(enableGlobalAnimations = on) } },
            testTagName = "switch_global_animations"
        )

        // Animation Speed Seekbar: 0.1x - 2.0x (default 1.0x)
        Surface(
            shape = RoundedCornerShape(tokens.smallCornerRadius),
            color = palette.cream.copy(alpha = 0.4f),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kecepatan Animasi (Seekbar)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                    ThinHighlightBadge(
                        text = if (configState.enableGlobalAnimations) "${String.format("%.1f", animSlider)}x" else "Mati (0ms)",
                        badgeColor = palette.rose
                    )
                }
                Slider(
                    value = animSlider,
                    onValueChange = {
                        animSlider = PerformancePolicyEngine.clampAnimationSpeed(it)
                    },
                    onValueChangeFinished = {
                        val clamped = PerformancePolicyEngine.clampAnimationSpeed(animSlider)
                        onUpdateConfig { it.copy(animationSpeedScale = clamped) }
                    },
                    valueRange = MIN_ANIMATION_SPEED_SCALE..MAX_ANIMATION_SPEED_SCALE,
                    enabled = configState.enableGlobalAnimations,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.rose,
                        activeTrackColor = palette.rose,
                        inactiveTrackColor = palette.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("slider_animation_speed")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("0.1x (Lambat)", fontSize = 10.sp, color = palette.textMuted)
                    Text("1.0x (Normal)", fontSize = 10.sp, color = palette.textMuted)
                    Text("2.0x (Cepat)", fontSize = 10.sp, color = palette.textMuted)
                }
            }
        }

        // Target FPS Seekbar: 10/24/30/60/70/80/90/100/110/120
        Surface(
            shape = RoundedCornerShape(tokens.smallCornerRadius),
            color = palette.cream.copy(alpha = 0.4f),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Batas Refresh Rate / FPS Target", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                    ThinHighlightBadge("$currentFps FPS", badgeColor = palette.rose)
                }
                Slider(
                    value = fpsIndex,
                    onValueChange = { fpsIndex = it },
                    onValueChangeFinished = {
                        val snapped = PerformancePolicyEngine.fpsAtIndex(fpsIndex.roundToInt())
                        fpsIndex = PerformancePolicyEngine.fpsIndexOf(snapped).toFloat()
                        onUpdateConfig { it.copy(targetRefreshFps = snapped) }
                    },
                    valueRange = 0f..ALLOWED_REFRESH_FPS_STEPS.lastIndex.toFloat(),
                    steps = ALLOWED_REFRESH_FPS_STEPS.size - 2,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.rose,
                        activeTrackColor = palette.rose,
                        inactiveTrackColor = palette.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("slider_target_fps")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ALLOWED_REFRESH_FPS_STEPS.forEach { stepFps ->
                        FilterChip(
                            selected = currentFps == stepFps,
                            onClick = {
                                fpsIndex = PerformancePolicyEngine.fpsIndexOf(stepFps).toFloat()
                                onUpdateConfig { it.copy(targetRefreshFps = stepFps) }
                            },
                            label = { Text("$stepFps", fontSize = 10.5.sp, maxLines = 1) },
                            colors = palette.filterChipColors(selectedContainer = palette.rose),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("fps_chip_$stepFps")
                        )
                    }
                }
            }
        }

        SettingsSwitchRow(
            title = "Mode Hemat Daya Otomatis",
            subtitle = "Baterai saat ini: ${perf.batteryPercent?.let { "$it%" } ?: "Tidak diketahui"}${if (perf.systemPowerSaveActive) " • Penghemat Sistem Aktif" else ""}",
            checked = configState.autoPowerSaveEnabled,
            onCheckedChange = { on -> onUpdateConfig { it.copy(autoPowerSaveEnabled = on) } },
            testTagName = "switch_auto_power_save"
        )

        if (configState.autoPowerSaveEnabled) {
            Surface(
                shape = RoundedCornerShape(tokens.smallCornerRadius),
                color = palette.cream.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ambang Batas Baterai Hemat Daya", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                        ThinHighlightBadge("${batteryThresholdSlider.roundToInt()}%", badgeColor = palette.rose)
                    }
                    Slider(
                        value = batteryThresholdSlider,
                        onValueChange = { batteryThresholdSlider = it.coerceIn(5f, 50f) },
                        onValueChangeFinished = {
                            onUpdateConfig {
                                it.copy(powerSaveBatteryThreshold = batteryThresholdSlider.roundToInt().coerceIn(5, 50))
                            }
                        },
                        valueRange = 5f..50f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.rose,
                            activeTrackColor = palette.rose,
                            inactiveTrackColor = palette.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("slider_battery_threshold")
                    )
                }
            }
        }

        SettingsSwitchRow(
            title = "Kurangi Efek Blur & Transparansi",
            subtitle = "Gunakan latar solid ringan GPU agar scroll & drawer tetap mulus.",
            checked = configState.reduceBlurEffects,
            onCheckedChange = { on -> onUpdateConfig { it.copy(reduceBlurEffects = on) } },
            testTagName = "switch_reduce_blur"
        )
    }
}

/**
 * 4-mode Layout Density selector (Compact, Biasa, Ramai, Grid / Galeri) +
 * Dynamic App Name, 6 sharp lightweight vector logo gallery & Splash Screen ON/OFF switch.
 */
@Composable
fun DensityAndBrandingSection(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val activeDensity = LayoutDensityMode.fromId(configState.layoutDensityMode)
    val activeIcon = AppIconVariant.fromId(configState.appIconVariant)
    var appNameInput by remember(configState.customAppName) { mutableStateOf(configState.customAppName) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Mode Kerapatan Tampilan (4 Mode)",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = palette.dark
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LayoutDensityMode.entries.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { mode ->
                        val selected = activeDensity == mode
                        Surface(
                            onClick = { onUpdateConfig { it.copy(layoutDensityMode = mode.id) } },
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            color = if (selected) palette.softRose else palette.cream.copy(alpha = 0.45f),
                            border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) palette.rose else palette.border),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 62.dp)
                                .testTag("density_mode_${mode.id.lowercase()}")
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(mode.label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                                Text(mode.shortDesc, fontSize = 10.sp, color = palette.textMuted, lineHeight = 13.sp, maxLines = 2)
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = palette.border)

        Text(
            text = "Branding Dinamis: Nama & Ikon Aplikasi",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = palette.dark
        )
        ThinHighlightText(
            text = "Berlaku langsung di Header, Menu Utama, Splash Screen, dan Footer kredit.",
            color = palette.textMuted
        )

        OutlinedTextField(
            value = appNameInput,
            onValueChange = { next ->
                val clean = next.take(24)
                appNameInput = clean
                if (clean.isNotBlank()) {
                    onUpdateConfig { it.copy(customAppName = clean) }
                }
            },
            label = { Text("Nama Aplikasi Kustom") },
            singleLine = true,
            shape = RoundedCornerShape(tokens.smallCornerRadius),
            trailingIcon = {
                if (appNameInput != "AlisaGit") {
                    IconButton(
                        onClick = {
                            appNameInput = "AlisaGit"
                            onUpdateConfig { it.copy(customAppName = "AlisaGit") }
                        }
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset Nama", tint = palette.rose)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_app_name_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            APP_NAME_PRESETS.forEach { preset ->
                FilterChip(
                    selected = configState.customAppName.equals(preset, ignoreCase = true),
                    onClick = {
                        appNameInput = preset
                        onUpdateConfig { it.copy(customAppName = preset) }
                    },
                    label = { Text(preset, fontSize = 11.sp, maxLines = 1) },
                    colors = palette.filterChipColors(selectedContainer = palette.rose),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("app_name_preset_${preset.lowercase().replace(" ", "_")}")
                )
            }
        }

        Text("Pilih Varian Ikon / Logo (6 Gaya Vektor)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIconVariant.entries.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { variant ->
                        val selected = activeIcon == variant
                        Surface(
                            onClick = { onUpdateConfig { it.copy(appIconVariant = variant.id) } },
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            color = if (selected) palette.softRose else palette.cream.copy(alpha = 0.45f),
                            border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) palette.rose else palette.border),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 60.dp)
                                .testTag("icon_variant_${variant.id.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AlisaDynamicAppLogo(variant = variant, size = 34.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(variant.label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = palette.dark, maxLines = 2)
                                    Text(variant.tagline, fontSize = 9.5.sp, color = palette.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        SettingsSwitchRow(
            title = "Tampilkan Splash Screen saat Membuka Aplikasi",
            subtitle = "Menampilkan nama dan ikon vektor pilihan secara singkat saat aplikasi dibuka.",
            checked = configState.enableSplashScreen,
            onCheckedChange = { on -> onUpdateConfig { it.copy(enableSplashScreen = on) } },
            testTagName = "switch_enable_splash"
        )
    }
}

/**
 * Quick Modal Bottom Sheet opened from the Main Menu shortcut ("Tampilan & Performa").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerformanceCustomizationSheet(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val perf = LocalAppPerformance.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.cardBg.copy(alpha = if (perf.effectiveReduceBlur) 1f else 0.96f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.testTag("performance_customization_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Setelan Tampilan, Performa & Kustomisasi",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark,
                        maxLines = 2
                    )
                    ThinHighlightText("Animasi 0.1–2.0x · FPS 10–120 · Poni Samping · Branding")
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = palette.dark)
                }
            }
            HorizontalDivider(color = palette.border)
            AdaptiveControlPanelSettingsSection(configState = configState, onUpdateConfig = onUpdateConfig)
            HorizontalDivider(color = palette.border)
            PerformanceControlsSection(configState = configState, onUpdateConfig = onUpdateConfig)
            HorizontalDivider(color = palette.border)
            DensityAndBrandingSection(configState = configState, onUpdateConfig = onUpdateConfig)
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
