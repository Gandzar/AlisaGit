package dev.bagja.alisagit.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenLockLandscape
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.model.NavBarPosition
import dev.bagja.alisagit.data.model.OrientationLayoutProfile
import dev.bagja.alisagit.data.model.UiDensity
import dev.bagja.alisagit.data.model.WorkspacePanelType
import dev.bagja.alisagit.ui.components.FULLSCREEN_MENU_TAB_OPTIONS
import dev.bagja.alisagit.ui.components.ThinHighlightText
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.ui.theme.LocalKruzenUiTokens
import dev.bagja.alisagit.ui.theme.filterChipColors
import dev.bagja.alisagit.ui.theme.outlinedActionColors
import kotlin.math.roundToInt

@Composable
fun OrientationProfileSettingsSection(
    portraitProfile: OrientationLayoutProfile,
    landscapeProfile: OrientationLayoutProfile,
    onUpdatePortrait: (OrientationLayoutProfile) -> Unit,
    onUpdateLandscape: (OrientationLayoutProfile) -> Unit,
    onResetPortrait: () -> Unit,
    onResetLandscape: () -> Unit,
    enableHamburgerLongPressFullscreen: Boolean = true,
    hideSystemBarsInFullscreen: Boolean = true,
    enableFullscreenDynamicNotification: Boolean = true,
    onUpdateFullScreenOptions: (Boolean, Boolean, Boolean) -> Unit = { _, _, _ -> },
    fsShowAllTabsPortrait: Boolean = true,
    fsShowAllTabsLandscape: Boolean = true,
    fsVisibleTabKeys: Set<String> = FULLSCREEN_MENU_TAB_OPTIONS.map { it.first }.toSet(),
    onUpdateFullScreenTabPrefs: (Boolean, Boolean, Set<String>) -> Unit = { _, _, _ -> }
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    // 1) Profil Mode Portrait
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
                Icon(
                    imageVector = Icons.Default.ScreenLockPortrait,
                    contentDescription = "Profil Portrait",
                    tint = palette.rose,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Profil Mode Portrait (Tegak)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark
                    )
                    ThinHighlightText(
                        text = "Diterapkan otomatis saat layar tegak tanpa mengubah mode Landscape.",
                        color = palette.textMuted
                    )
                }
            }
        }

        ScaleSliderRow(
            label = "Skala Font Portrait",
            valueText = "${(portraitProfile.fontScale * 100).roundToInt()}%",
            value = portraitProfile.fontScale,
            range = 0.80f..1.30f,
            onValueChange = { onUpdatePortrait(portraitProfile.copy(fontScale = it).sanitized()) }
        )

        ScaleSliderRow(
            label = "Skala Ukuran UI Portrait",
            valueText = "${String.format("%.2f", portraitProfile.uiScale)}x",
            value = portraitProfile.uiScale,
            range = 0.85f..1.20f,
            onValueChange = { onUpdatePortrait(portraitProfile.copy(uiScale = it).sanitized()) }
        )

        Text("Kepadatan Tampilan Portrait", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
        DensityChipsRow(
            selected = portraitProfile.uiDensity,
            onSelect = { onUpdatePortrait(portraitProfile.copy(uiDensity = it).sanitized()) }
        )

        Text("Posisi Navigasi Portrait", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NavBarPosition.entries.forEach { pos ->
                FilterChip(
                    selected = portraitProfile.navPosition == pos,
                    onClick = { onUpdatePortrait(portraitProfile.copy(navPosition = pos).sanitized()) },
                    label = { Text(pos.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = palette.filterChipColors(selectedContainer = palette.rose),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                )
            }
        }

        OutlinedButton(
            onClick = onResetPortrait,
            colors = palette.outlinedActionColors(),
            shape = RoundedCornerShape(tokens.smallCornerRadius),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("reset_portrait_profile_btn")
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Reset ke Default Portrait", fontSize = 12.sp)
        }
    }

    // 2) Profil Mode Landscape & Multi-Tab Workspace
    SettingsSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ScreenLockLandscape,
                contentDescription = "Profil Landscape",
                tint = palette.rose,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = "Profil Mode Landscape & Multi-Tab",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.dark
                )
                ThinHighlightText(
                    text = "Otomatis aktif saat layar miring (Split-View 2 jendela, Navigation Rail, Recent Tabs).",
                    color = palette.textMuted
                )
            }
        }

        ScaleSliderRow(
            label = "Skala Font Landscape",
            valueText = "${(landscapeProfile.fontScale * 100).roundToInt()}%",
            value = landscapeProfile.fontScale,
            range = 0.80f..1.30f,
            onValueChange = { onUpdateLandscape(landscapeProfile.copy(fontScale = it).sanitized()) }
        )

        ScaleSliderRow(
            label = "Skala Ukuran UI Landscape",
            valueText = "${String.format("%.2f", landscapeProfile.uiScale)}x",
            value = landscapeProfile.uiScale,
            range = 0.85f..1.20f,
            onValueChange = { onUpdateLandscape(landscapeProfile.copy(uiScale = it).sanitized()) }
        )

        Text("Kepadatan Tampilan Landscape", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
        DensityChipsRow(
            selected = landscapeProfile.uiDensity,
            onSelect = { onUpdateLandscape(landscapeProfile.copy(uiDensity = it).sanitized()) }
        )

        HorizontalDivider(color = palette.border)

        Text("Fitur Landscape & Workspace", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.dark)
        ProfileCheckboxRow(
            label = "Aktifkan Navigation Rail di mode Landscape",
            checked = landscapeProfile.enableNavigationRail,
            onCheckedChange = { onUpdateLandscape(landscapeProfile.copy(enableNavigationRail = it).sanitized()) },
            testTag = "cb_landscape_nav_rail"
        )
        ProfileCheckboxRow(
            label = "Aktifkan Mode 2 Jendela (Split-View) di Landscape",
            checked = landscapeProfile.enableSplitView,
            onCheckedChange = { onUpdateLandscape(landscapeProfile.copy(enableSplitView = it).sanitized()) },
            testTag = "cb_landscape_split_view"
        )
        ProfileCheckboxRow(
            label = "Aktifkan Minimize ke Sudut Atas saat Tab Baru Muncul",
            checked = landscapeProfile.enableMinimizeToTopBar,
            onCheckedChange = { onUpdateLandscape(landscapeProfile.copy(enableMinimizeToTopBar = it).sanitized()) },
            testTag = "cb_landscape_minimize_topbar"
        )
        ProfileCheckboxRow(
            label = "Simpan Cache Recent Tabs saat Aplikasi Ditutup",
            checked = landscapeProfile.persistRecentTabsCache,
            onCheckedChange = { onUpdateLandscape(landscapeProfile.copy(persistRecentTabsCache = it).sanitized()) },
            testTag = "cb_landscape_persist_tabs"
        )
        ProfileCheckboxRow(
            label = "Tampilkan Peringatan Notifikasi Dinamis untuk Perubahan Belum Disimpan",
            checked = landscapeProfile.enableUnsavedDynamicNotification,
            onCheckedChange = { onUpdateLandscape(landscapeProfile.copy(enableUnsavedDynamicNotification = it).sanitized()) },
            testTag = "cb_landscape_unsaved_notif"
        )

        HorizontalDivider(color = palette.border)

        Text("Full-Screen Immersive Mode (Tekan Lama ☰)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.dark)
        ProfileCheckboxRow(
            label = "Aktifkan Tekan Lama (Long-Press) pada tombol ☰ untuk Full-Screen",
            checked = enableHamburgerLongPressFullscreen,
            onCheckedChange = {
                onUpdateFullScreenOptions(it, hideSystemBarsInFullscreen, enableFullscreenDynamicNotification)
            },
            testTag = "cb_fs_long_press"
        )
        ProfileCheckboxRow(
            label = "Sembunyikan Status Bar Sistem Android saat Full-Screen",
            checked = hideSystemBarsInFullscreen,
            onCheckedChange = {
                onUpdateFullScreenOptions(enableHamburgerLongPressFullscreen, it, enableFullscreenDynamicNotification)
            },
            testTag = "cb_fs_hide_sys_bars"
        )
        ProfileCheckboxRow(
            label = "Tampilkan Notifikasi Dinamis saat Masuk/Keluar Full-Screen",
            checked = enableFullscreenDynamicNotification,
            onCheckedChange = {
                onUpdateFullScreenOptions(enableHamburgerLongPressFullscreen, hideSystemBarsInFullscreen, it)
            },
            testTag = "cb_fs_dynamic_notif"
        )

        ProfileCheckboxRow(
            label = "Tampilkan semua tab di menu Full-Screen (Portrait)",
            checked = fsShowAllTabsPortrait,
            onCheckedChange = {
                onUpdateFullScreenTabPrefs(it, fsShowAllTabsLandscape, fsVisibleTabKeys)
            },
            testTag = "cb_fs_all_tabs_portrait"
        )
        ProfileCheckboxRow(
            label = "Tampilkan semua tab di menu Full-Screen (Landscape)",
            checked = fsShowAllTabsLandscape,
            onCheckedChange = {
                onUpdateFullScreenTabPrefs(fsShowAllTabsPortrait, it, fsVisibleTabKeys)
            },
            testTag = "cb_fs_all_tabs_landscape"
        )

        Text("Pilih Tab Menu Full-Screen (Saat \"Tampilkan semua\" dimatikan)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.textMuted)
        FULLSCREEN_MENU_TAB_OPTIONS.forEach { (key, label) ->
            val checked = key in fsVisibleTabKeys
            ProfileCheckboxRow(
                label = label,
                checked = checked,
                onCheckedChange = { isChecked ->
                    val next = fsVisibleTabKeys.toMutableSet()
                    if (isChecked) next.add(key) else if (next.size > 1) next.remove(key)
                    onUpdateFullScreenTabPrefs(fsShowAllTabsPortrait, fsShowAllTabsLandscape, next)
                },
                testTag = "cb_fs_tab_$key"
            )
        }

        Text("Batas Maksimal Recent Tabs", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(3 to "3 Tab", 5 to "5 Tab", 8 to "8 Tab", 0 to "Tanpa Batas").forEach { (limit, label) ->
                FilterChip(
                    selected = landscapeProfile.maxRecentTabs == limit,
                    onClick = { onUpdateLandscape(landscapeProfile.copy(maxRecentTabs = limit).sanitized()) },
                    label = { Text(label, fontSize = 11.sp, maxLines = 1) },
                    colors = palette.filterChipColors(selectedContainer = palette.rose),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        HorizontalDivider(color = palette.border)

        Text("Tab yang Diizinkan di Split-View & + Tab", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.dark)
        WorkspacePanelType.entries.forEach { panel ->
            val checked = panel in landscapeProfile.enabledSecondaryPanels
            ProfileCheckboxRow(
                label = panel.label,
                checked = checked,
                onCheckedChange = { isChecked ->
                    val current = landscapeProfile.enabledSecondaryPanels.toMutableList()
                    if (isChecked) {
                        if (panel !in current) current.add(panel)
                    } else if (current.size > 1) {
                        current.remove(panel)
                    }
                    onUpdateLandscape(landscapeProfile.copy(enabledSecondaryPanels = current).sanitized())
                },
                testTag = "cb_panel_${panel.name.lowercase()}"
            )
        }

        OutlinedButton(
            onClick = onResetLandscape,
            colors = palette.outlinedActionColors(),
            shape = RoundedCornerShape(tokens.smallCornerRadius),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("reset_landscape_profile_btn")
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Reset ke Default Landscape", fontSize = 12.sp)
        }
    }
}

@Composable
private fun ScaleSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalKruzenPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = palette.palePink,
                border = BorderStroke(1.dp, palette.border)
            ) {
                Text(
                    text = valueText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.dark,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = palette.rose,
                activeTrackColor = palette.rose,
                inactiveTrackColor = palette.border
            )
        )
    }
}

@Composable
private fun DensityChipsRow(
    selected: UiDensity,
    onSelect: (UiDensity) -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            UiDensity.NYAMAN to "Nyaman",
            UiDensity.NORMAL to "Normal",
            UiDensity.COMPACT to "Padat"
        ).forEach { (density, label) ->
            FilterChip(
                selected = selected == density,
                onClick = { onSelect(density) },
                label = { Text(label, fontSize = 11.5.sp, maxLines = 1) },
                colors = palette.filterChipColors(selectedContainer = palette.rose),
                shape = RoundedCornerShape(tokens.smallCornerRadius),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
            )
        }
    }
}

@Composable
private fun ProfileCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalKruzenPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = palette.dark,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = palette.cream,
                checkedTrackColor = palette.rose
            )
        )
    }
}
