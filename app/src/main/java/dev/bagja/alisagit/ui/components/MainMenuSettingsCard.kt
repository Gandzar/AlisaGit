package dev.bagja.alisagit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.ui.screens.settings.SettingsSectionCard
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.MainMenuDisplayMode

/**
 * Settings section inside Pengaturan & Control Center for customizing
 * the Main Menu Bottom Sheet style (List / Grid-Rounded / Grid-Pill),
 * enabling Long-Press Drag & Drop, and resetting menu item order.
 */
@Composable
fun MainMenuSettingsCard(
    configState: AppConfigEntity,
    onSelectMode: (MainMenuDisplayMode) -> Unit,
    onToggleDragDrop: (Boolean) -> Unit,
    onResetOrder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val activeMode = MainMenuDisplayMode.fromId(configState.mainMenuMode)
    val hasCustomOrder = configState.mainMenuOrderCsv.isNotBlank()

    SettingsSectionCard(modifier = modifier.testTag("settings_main_menu_style_card")) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.DashboardCustomize,
                contentDescription = null,
                tint = palette.rose,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "Tampilan & Gaya Menu Utama",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = palette.dark
            )
        }
        ThinHighlightText(
            text = "Pilih gaya tampilan Bottom Sheet Menu Utama dan aktifkan pengurutan geser (drag & drop).",
            color = palette.textMuted
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MainMenuDisplayMode.entries.forEach { mode ->
                val isSelected = activeMode == mode
                val icon = when (mode) {
                    MainMenuDisplayMode.LIST -> Icons.Default.ViewList
                    MainMenuDisplayMode.GRID_ROUNDED -> Icons.Default.GridView
                    MainMenuDisplayMode.GRID_PILL -> Icons.Default.Apps
                }
                Surface(
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    color = if (isSelected) palette.softRose else palette.cream.copy(alpha = 0.55f),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) palette.rose else palette.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(tokens.smallCornerRadius))
                        .clickable { onSelectMode(mode) }
                        .testTag("settings_menu_mode_${mode.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onSelectMode(mode) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = palette.rose,
                                unselectedColor = palette.textMuted
                            )
                        )
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) palette.rose else palette.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = palette.dark
                            )
                            Text(
                                text = mode.description,
                                fontSize = 11.sp,
                                color = palette.textMuted,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = palette.border)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onToggleDragDrop(!configState.enableMenuDragDrop) }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = "Aktifkan Geser Menu (Long-Press)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.dark
                )
                Text(
                    text = "Tahan lama item menu di mode Grid untuk menukar posisinya dengan getaran haptic.",
                    fontSize = 10.5.sp,
                    color = palette.textMuted,
                    lineHeight = 14.sp
                )
            }
            Switch(
                checked = configState.enableMenuDragDrop,
                onCheckedChange = onToggleDragDrop,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.cream,
                    checkedTrackColor = palette.rose
                ),
                modifier = Modifier.testTag("settings_switch_menu_drag_drop")
            )
        }

        OutlinedButton(
            onClick = onResetOrder,
            enabled = hasCustomOrder,
            shape = RoundedCornerShape(tokens.smallCornerRadius),
            colors = palette.outlinedActionColors(),
            border = palette.outlinedActionBorder(enabled = hasCustomOrder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_reset_menu_order_btn")
        ) {
            Icon(
                imageVector = Icons.Default.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (hasCustomOrder) "Reset Urutan Bawaan" else "Urutan Sudah Bawaan",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
