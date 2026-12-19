package dev.bagja.alisagit.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.model.OrientationLayoutProfile
import dev.bagja.alisagit.data.model.ThemeMode
import dev.bagja.alisagit.data.model.ThemeSettingsEntity
import dev.bagja.alisagit.data.model.UiDensity
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.components.LocalToastController
import dev.bagja.alisagit.ui.components.ThinHighlightText
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.ui.theme.nexora.DarkMode
import dev.bagja.alisagit.ui.theme.nexora.MotionLevel
import dev.bagja.alisagit.ui.theme.nexora.ThemePacks
import kotlinx.coroutines.launch

@Composable
fun SettingsAppearanceScreen(
    repository: GitHubRepository,
    onNavigate: (Screen) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current

    val configState by repository.dbHelper.configState.collectAsState()
    val curTheme = configState.themeSettings

    var hexPrimaryInput by remember(curTheme.customPrimaryHex) { mutableStateOf(curTheme.customPrimaryHex) }
    var hexSecondaryInput by remember(curTheme.customSecondaryHex) { mutableStateOf(curTheme.customSecondaryHex) }
    var hexAccentInput by remember(curTheme.customAccentHex) { mutableStateOf(curTheme.customAccentHex) }
    var hexTextInput by remember(curTheme.customTextHex) { mutableStateOf(curTheme.customTextHex) }

    fun updateConfigImmediate(transform: (AppConfigEntity) -> AppConfigEntity) {
        scope.launch {
            val updated = transform(repository.dbHelper.configState.value)
            repository.dbHelper.saveConfig(updated)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .testTag("settings_appearance_screen")
    ) {
        SettingsSubPageHeader(
            title = "Tema & Tampilan UI",
            subtitle = "Palet Tonal Dark 60fps, Nexora Studio & Skala Teks",
            onBack = onBack,
            trailingContent = {
                TextButton(
                    onClick = {
                        hexPrimaryInput = ""
                        hexSecondaryInput = ""
                        hexAccentInput = ""
                        hexTextInput = ""
                        updateConfigImmediate { it.copy(themeSettings = ThemeSettingsEntity()) }
                        toastController.showSuccess("Tema dikembalikan ke M3 Tonal Dark (AlisaGit)")
                    },
                    colors = palette.textActionColors(palette.rose),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reset_theme_btn")
                ) {
                    Text("Reset", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (tokens.isCompact) 14.dp else 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Quick Shortcut to Notification & Floating Toast Engine
            SettingsSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = palette.rose, modifier = Modifier.size(20.dp))
                        Column {
                            Text("Notifikasi & Floating Toast Engine", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                            ThinHighlightText(
                                text = "Gaya aktif: ${configState.notificationStyleMode.label} • ${configState.notificationPosition.label}",
                                color = palette.textMuted
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onNavigate(Screen.SettingsNotifications) },
                        colors = palette.outlinedActionColors(palette.dark),
                        border = palette.outlinedActionBorder(),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Atur", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Mode Tema Tonal & Klasik
            SettingsSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = palette.rose, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Mode Tema Performa Tinggi & Klasik",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = palette.dark
                    )
                }
                ThinHighlightText(
                    text = "M3 Tonal Dark (#0F1117 / #171A23) adalah mode bawaan bebas blur GPU untuk navigasi instan 60fps.",
                    color = palette.textMuted
                )

                val modeOptions = listOf(
                    ThemeMode.TONAL_DARK to "M3 Tonal Dark (Default)",
                    ThemeMode.DEFAULT_BRAND to "Kruzen Cream",
                    ThemeMode.LIGHT to "Light",
                    ThemeMode.DARK to "Dark",
                    ThemeMode.AMOLED_BLACK to "AMOLED",
                    ThemeMode.GLASS_LIGHT to "Glass Light",
                    ThemeMode.GLASS_DARK to "Glass Dark",
                    ThemeMode.GLASS_AURORA to "Glass Aurora",
                    ThemeMode.SYSTEM to "Sistem"
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    modeOptions.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { (mode, label) ->
                                val selected = !curTheme.nexoraEnabled && curTheme.themeMode == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        updateConfigImmediate {
                                            it.copy(
                                                themeSettings = it.themeSettings.copy(
                                                    nexoraEnabled = false,
                                                    themeMode = mode
                                                )
                                            )
                                        }
                                    },
                                    label = { Text(label, fontSize = 11.sp, maxLines = 1) },
                                    colors = palette.filterChipColors(selectedContainer = palette.rose),
                                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("appearance_mode_${mode.name.lowercase()}")
                                )
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Paket Tema Nexora
            SettingsSectionCard {
                Text("Paket Tema Nexora (8 Palet Visual)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                ThinHighlightText("Aktifkan preset Nexora atau buka Studio Preview untuk simulasi lengkap.", color = palette.textMuted)

                Button(
                    onClick = { onNavigate(Screen.Appearance) },
                    colors = palette.accentButtonColors(),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("debug_open_nexora_appearance_btn")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buka Studio Tema & Demo Preview", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemePacks.forEach { pack ->
                        val selected = curTheme.nexoraEnabled && curTheme.nexoraThemeId == pack.id.name
                        FilterChip(
                            selected = selected,
                            onClick = {
                                updateConfigImmediate {
                                    it.copy(
                                        themeSettings = it.themeSettings.copy(
                                            nexoraEnabled = true,
                                            nexoraThemeId = pack.id.name
                                        )
                                    )
                                }
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(pack.accent)
                                )
                            },
                            label = { Text(pack.name, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                            colors = palette.filterChipColors(selectedContainer = palette.rose),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        DarkMode.SYSTEM to "Sistem",
                        DarkMode.LIGHT to "Terang",
                        DarkMode.DARK to "Gelap"
                    ).forEach { (dm, label) ->
                        FilterChip(
                            selected = curTheme.nexoraEnabled && curTheme.nexoraDarkMode == dm.name,
                            onClick = {
                                updateConfigImmediate {
                                    it.copy(
                                        themeSettings = it.themeSettings.copy(
                                            nexoraEnabled = true,
                                            nexoraDarkMode = dm.name
                                        )
                                    )
                                }
                            },
                            label = { Text(label, fontSize = 11.sp, maxLines = 1) },
                            colors = palette.filterChipColors(selectedContainer = palette.rose),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                        )
                    }
                }

                if (curTheme.nexoraEnabled) {
                    Text("Level Gerakan & Mesh Nexora", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MotionLevel.entries.forEach { m ->
                            FilterChip(
                                selected = curTheme.nexoraMotionLevel == m.name,
                                onClick = {
                                    updateConfigImmediate {
                                        it.copy(themeSettings = it.themeSettings.copy(nexoraMotionLevel = m.name))
                                    }
                                },
                                label = { Text(m.name, fontSize = 11.sp, maxLines = 1) },
                                colors = palette.filterChipColors(selectedContainer = palette.rose),
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                            )
                        }
                    }

                    FeatureToggleRow(
                        title = "Latar Mesh Animasi",
                        subtitle = "Matikan untuk menjaga performa 60fps penuh saat baterai rendah.",
                        checked = curTheme.nexoraAnimatedBg,
                        palette = palette,
                        onCheckedChange = { enabled ->
                            updateConfigImmediate {
                                it.copy(themeSettings = it.themeSettings.copy(nexoraAnimatedBg = enabled))
                            }
                        }
                    )
                }
            }

            // Skala Teks, Radius & Kepadatan UI
            SettingsSectionCard {
                Text("Skala Ukuran Teks & UI", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0.85f to "0.85x", 1.0f to "1.0x", 1.15f to "1.15x", 1.30f to "1.30x").forEach { (scale, label) ->
                        val selected = kotlin.math.abs(curTheme.fontScale - scale) < 0.02f
                        FilterChip(
                            selected = selected,
                            onClick = {
                                updateConfigImmediate {
                                    it.copy(themeSettings = it.themeSettings.copy(fontScale = scale))
                                }
                            },
                            label = { Text(label, fontSize = 11.sp, maxLines = 1) },
                            colors = palette.filterChipColors(selectedContainer = palette.rose),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                        )
                    }
                }

                Text("Radius Sudut Kartu", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(8, 14, 16, 20, 26).forEach { radius ->
                        val selected = curTheme.cornerRadiusDp == radius
                        FilterChip(
                            selected = selected,
                            onClick = {
                                updateConfigImmediate {
                                    it.copy(themeSettings = it.themeSettings.copy(cornerRadiusDp = radius))
                                }
                            },
                            label = { Text("${radius}dp", fontSize = 11.sp, maxLines = 1) },
                            colors = palette.filterChipColors(selectedContainer = palette.rose),
                            shape = RoundedCornerShape(radius.dp.coerceAtMost(14.dp)),
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                        )
                    }
                }

                Text("Kepadatan Tampilan", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        UiDensity.COMPACT to "Padat",
                        UiDensity.NORMAL to "Normal",
                        UiDensity.NYAMAN to "Nyaman"
                    ).forEach { (density, label) ->
                        FilterChip(
                            selected = curTheme.uiDensity == density,
                            onClick = {
                                updateConfigImmediate {
                                    it.copy(themeSettings = it.themeSettings.copy(uiDensity = density))
                                }
                            },
                            label = { Text(label, fontSize = 12.sp, maxLines = 1) },
                            colors = palette.filterChipColors(selectedContainer = palette.rose),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                        )
                    }
                }
            }

            // Kustomisasi Warna Hex
            SettingsSectionCard {
                Text("Kustomisasi Warna Hex (Opsional)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                ThinHighlightText(
                    text = "Pilih swatch cepat atau masukkan kode Hex (#RRGGBB) untuk mengubah warna secara real-time.",
                    color = palette.textMuted
                )

                HexColorPickerRow(
                    label = "Primary / Judul",
                    hexValue = hexPrimaryInput,
                    swatches = listOf("#F1F5F9", "#292426", "#1E3A8A", "#0F766E"),
                    palette = palette,
                    onValueChange = { hexPrimaryInput = it },
                    onApply = { hex ->
                        hexPrimaryInput = hex
                        updateConfigImmediate {
                            it.copy(themeSettings = it.themeSettings.copy(customPrimaryHex = hex.trim()))
                        }
                    }
                )
                HexColorPickerRow(
                    label = "Secondary / Ikon Aksen",
                    hexValue = hexSecondaryInput,
                    swatches = listOf("#7C9BFF", "#BD8E91", "#2563EB", "#10B981"),
                    palette = palette,
                    onValueChange = { hexSecondaryInput = it },
                    onApply = { hex ->
                        hexSecondaryInput = hex
                        updateConfigImmediate {
                            it.copy(themeSettings = it.themeSettings.copy(customSecondaryHex = hex.trim()))
                        }
                    }
                )
                HexColorPickerRow(
                    label = "Accent Highlight",
                    hexValue = hexAccentInput,
                    swatches = listOf("#7C9BFF", "#C8A96B", "#F59E0B", "#EC4899"),
                    palette = palette,
                    onValueChange = { hexAccentInput = it },
                    onApply = { hex ->
                        hexAccentInput = hex
                        updateConfigImmediate {
                            it.copy(themeSettings = it.themeSettings.copy(customAccentHex = hex.trim()))
                        }
                    }
                )
                HexColorPickerRow(
                    label = "Warna Teks Utama",
                    hexValue = hexTextInput,
                    swatches = listOf("#F1F5F9", "#292426", "#CBD5E1", "#1E293B"),
                    palette = palette,
                    onValueChange = { hexTextInput = it },
                    onApply = { hex ->
                        hexTextInput = hex
                        updateConfigImmediate {
                            it.copy(themeSettings = it.themeSettings.copy(customTextHex = hex.trim()))
                        }
                    }
                )
            }

            OrientationProfileSettingsSection(
                portraitProfile = configState.portraitProfile,
                landscapeProfile = configState.landscapeProfile,
                onUpdatePortrait = { next ->
                    updateConfigImmediate { it.copy(portraitProfile = next) }
                },
                onUpdateLandscape = { next ->
                    updateConfigImmediate { it.copy(landscapeProfile = next) }
                },
                onResetPortrait = {
                    updateConfigImmediate { it.copy(portraitProfile = OrientationLayoutProfile.defaultPortrait()) }
                    toastController.showSuccess("Profil Portrait direset ke default.")
                },
                onResetLandscape = {
                    updateConfigImmediate { it.copy(landscapeProfile = OrientationLayoutProfile.defaultLandscape()) }
                    toastController.showSuccess("Profil Landscape direset ke default.")
                },
                enableHamburgerLongPressFullscreen = configState.enableHamburgerLongPressFullscreen,
                hideSystemBarsInFullscreen = configState.hideSystemBarsInFullscreen,
                enableFullscreenDynamicNotification = configState.enableFullscreenDynamicNotification,
                onUpdateFullScreenOptions = { longPress, hideBars, dynamicNotif ->
                    updateConfigImmediate {
                        it.copy(
                            enableHamburgerLongPressFullscreen = longPress,
                            hideSystemBarsInFullscreen = hideBars,
                            enableFullscreenDynamicNotification = dynamicNotif
                        )
                    }
                },
                fsShowAllTabsPortrait = configState.fsShowAllTabsPortrait,
                fsShowAllTabsLandscape = configState.fsShowAllTabsLandscape,
                fsVisibleTabKeys = configState.fsVisibleTabKeys,
                onUpdateFullScreenTabPrefs = { allPortrait, allLandscape, keys ->
                    updateConfigImmediate {
                        it.copy(
                            fsShowAllTabsPortrait = allPortrait,
                            fsShowAllTabsLandscape = allLandscape,
                            fsVisibleTabsCsv = keys.joinToString(",")
                        )
                    }
                }
            )
        }
    }
}
