package dev.bagja.alisagit.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.ui.components.LocalAppPerformance
import dev.bagja.alisagit.ui.components.SettingsSwitchRow
import dev.bagja.alisagit.ui.components.ThinHighlightBadge
import dev.bagja.alisagit.ui.components.ThinHighlightText
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.MasterSettingsCategoryDef
import dev.bagja.alisagit.util.SettingsLayoutMode
import dev.bagja.alisagit.util.SettingsTabLabelStyle
import dev.bagja.alisagit.util.SettingsTabPosition

/**
 * Compact header mode switcher allowing instant switching between Tab Mode (default)
 * and original Accordion List Mode without crowding narrow phone headers.
 */
@Composable
fun SettingsHeaderLayoutToggleBar(
    currentMode: SettingsLayoutMode,
    tabPosition: SettingsTabPosition,
    onSelectMode: (SettingsLayoutMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    Surface(
        shape = RoundedCornerShape(tokens.smallCornerRadius),
        color = palette.cardBg.copy(alpha = if (tokens.isGlass) 0.78f else 0.96f),
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_header_layout_toggle_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SettingsLayoutMode.entries.forEach { mode ->
                val selected = mode == currentMode
                val icon = if (mode == SettingsLayoutMode.TAB) Icons.Rounded.Tab else Icons.Rounded.ViewAgenda
                Surface(
                    shape = RoundedCornerShape((tokens.smallCornerRadius - 2.dp).coerceAtLeast(6.dp)),
                    color = if (selected) palette.rose else palette.palePink.copy(alpha = 0.25f),
                    border = if (selected) null else BorderStroke(0.5.dp, palette.border.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape((tokens.smallCornerRadius - 2.dp).coerceAtLeast(6.dp)))
                        .clickable(role = Role.Tab) { onSelectMode(mode) }
                        .testTag(
                            if (mode == SettingsLayoutMode.TAB) "settings_header_mode_tab_btn"
                            else "settings_header_mode_accordion_btn"
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) palette.cream else palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (mode == SettingsLayoutMode.TAB) {
                                "Mode Tab (${tabPosition.label})"
                            } else {
                                "Daftar Awal"
                            },
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) palette.cream else palette.dark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Scrollable horizontal capsule tab bar for Settings Hub Master Menu categories.
 * Supports TOP/BOTTOM placement, optional icons, optional status/count badges, and SHORT/FULL labels.
 */
@Composable
fun SettingsMasterTabBar(
    categories: List<MasterSettingsCategoryDef>,
    selectedIndex: Int,
    position: SettingsTabPosition,
    showIcons: Boolean,
    showBadges: Boolean,
    labelStyle: SettingsTabLabelStyle,
    iconForCategory: (String) -> ImageVector,
    badgeForCategory: (String) -> Pair<String?, Boolean>,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val listState = rememberLazyListState()

    LaunchedEffect(selectedIndex, categories.size) {
        if (selectedIndex in categories.indices) {
            listState.animateScrollToItem(
                index = selectedIndex,
                scrollOffset = -120
            )
        }
    }

    val isBottom = position == SettingsTabPosition.BOTTOM

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (tokens.isGlass) palette.cardBg.copy(alpha = 0.86f)
                else palette.cream
            )
            .testTag("settings_master_tab_bar_${position.id.lowercase()}")
    ) {
        if (isBottom) {
            HorizontalDivider(color = palette.border)
        }

        LazyRow(
            state = listState,
            contentPadding = PaddingValues(
                horizontal = if (tokens.isCompact) 12.dp else 16.dp,
                vertical = 8.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(categories, key = { _, cat -> cat.id }) { index, category ->
                val isSelected = index == selectedIndex
                val (badgeText, isAlertBadge) = badgeForCategory(category.id)
                val displayLabel = if (labelStyle == SettingsTabLabelStyle.SHORT) {
                    category.shortLabel
                } else {
                    category.title
                }

                Surface(
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    color = when {
                        isSelected -> palette.rose
                        tokens.isGlass -> palette.cardBg.copy(alpha = 0.72f)
                        else -> palette.palePink.copy(alpha = 0.42f)
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.25.dp else 1.dp,
                        color = when {
                            isSelected -> palette.rose
                            isAlertBadge && showBadges -> palette.error.copy(alpha = 0.65f)
                            else -> palette.border
                        }
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(tokens.smallCornerRadius))
                        .clickable(role = Role.Tab) { onSelectTab(index) }
                        .testTag("settings_tab_${category.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = if (tokens.isCompact) 10.dp else 12.dp,
                            vertical = 8.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (showIcons) {
                            Icon(
                                imageVector = iconForCategory(category.id),
                                contentDescription = null,
                                tint = if (isSelected) palette.cream else if (isAlertBadge) palette.error else palette.rose,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = displayLabel,
                                fontSize = if (labelStyle == SettingsTabLabelStyle.SHORT) 12.5.sp else 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSelected) palette.cream else palette.dark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (showBadges) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (!badgeText.isNullOrBlank()) {
                                        if (isAlertBadge) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) palette.cream else palette.error)
                                            )
                                        }
                                        Text(
                                            text = badgeText,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = when {
                                                isSelected -> palette.cream.copy(alpha = 0.90f)
                                                isAlertBadge -> palette.error
                                                else -> palette.rose
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "•",
                                            fontSize = 9.sp,
                                            color = if (isSelected) palette.cream.copy(alpha = 0.65f) else palette.textMuted
                                        )
                                    }
                                    Text(
                                        text = "${category.optionCount} opsi",
                                        fontSize = 9.5.sp,
                                        color = if (isSelected) palette.cream.copy(alpha = 0.85f) else palette.textMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!isBottom) {
            HorizontalDivider(color = palette.border)
        }
    }
}

/**
 * Full Settings Hub Layout & Tab Customization card placed inside
 * "Tampilan, Tema & Tata Letak (UI/UX)" Master Menu.
 */
@Composable
fun SettingsHubLayoutCustomizationCard(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val perf = LocalAppPerformance.current

    val activeMode = SettingsLayoutMode.fromId(configState.settingsLayoutMode)
    val activePos = SettingsTabPosition.fromId(configState.settingsTabPosition)
    val activeLabelStyle = SettingsTabLabelStyle.fromId(configState.settingsTabLabelStyle)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_hub_tab_customization_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Tab, contentDescription = null, tint = palette.rose, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tata Letak & Kustomisasi Tab Pengaturan",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.dark
                )
                ThinHighlightText(
                    text = "Mode Tab dijadikan default. Mode Daftar/Accordion awal tetap dipertahankan 100%.",
                    color = palette.textMuted
                )
            }
            ThinHighlightBadge(
                text = activeMode.shortLabel,
                badgeColor = palette.rose
            )
        }

        // Mode Utama Selector (TAB vs ACCORDION)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsLayoutMode.entries.forEach { mode ->
                val selected = mode == activeMode
                Surface(
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    color = if (selected) palette.rose else palette.palePink.copy(alpha = 0.35f),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) palette.rose else palette.border
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(tokens.smallCornerRadius))
                        .clickable(role = Role.RadioButton) {
                            onUpdateConfig { it.copy(settingsLayoutMode = mode.id) }
                        }
                        .testTag("settings_custom_layout_mode_${mode.id.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (mode == SettingsLayoutMode.TAB) Icons.Rounded.Tab else Icons.Rounded.ViewAgenda,
                                contentDescription = null,
                                tint = if (selected) palette.cream else palette.rose,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = mode.label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) palette.cream else palette.dark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = mode.shortDesc,
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            color = if (selected) palette.cream.copy(alpha = 0.88f) else palette.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = activeMode == SettingsLayoutMode.TAB,
            enter = expandVertically(tween(perf.scaledDurationMs(200))) + fadeIn(tween(perf.scaledDurationMs(160))),
            exit = shrinkVertically(tween(perf.scaledDurationMs(160))) + fadeOut(tween(perf.scaledDurationMs(120)))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Tab Bar Position (TOP / BOTTOM)
                Text(
                    text = "Posisi Bar Tab",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.dark
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsTabPosition.entries.forEach { pos ->
                        val selected = pos == activePos
                        OutlinedButton(
                            onClick = { onUpdateConfig { it.copy(settingsTabPosition = pos.id) } },
                            colors = if (selected) {
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = palette.rose.copy(alpha = 0.16f),
                                    contentColor = palette.rose
                                )
                            } else {
                                palette.outlinedActionColors(palette.dark)
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) palette.rose else palette.border
                            ),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_tab_pos_${pos.id.lowercase()}")
                        ) {
                            Icon(
                                imageVector = if (pos == SettingsTabPosition.TOP) Icons.Rounded.VerticalAlignTop else Icons.Rounded.VerticalAlignBottom,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Tab di ${pos.label}",
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Tab Label Style (SHORT / FULL)
                Text(
                    text = "Gaya Label Tab",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.dark
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsTabLabelStyle.entries.forEach { style ->
                        val selected = style == activeLabelStyle
                        OutlinedButton(
                            onClick = { onUpdateConfig { it.copy(settingsTabLabelStyle = style.id) } },
                            colors = if (selected) {
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = palette.rose.copy(alpha = 0.16f),
                                    contentColor = palette.rose
                                )
                            } else {
                                palette.outlinedActionColors(palette.dark)
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) palette.rose else palette.border
                            ),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_tab_label_${style.id.lowercase()}")
                        ) {
                            Text(
                                text = style.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                SettingsSwitchRow(
                    title = "Tampilkan Ikon Tab",
                    subtitle = "Sertakan ikon kategori di samping teks setiap tab Master Menu.",
                    checked = configState.settingsTabShowIcons,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(settingsTabShowIcons = on) } },
                    testTagName = "settings_tab_switch_icons"
                )
                SettingsSwitchRow(
                    title = "Tampilkan Badge Status & Jumlah Item",
                    subtitle = "Tampilkan info status (mis. Error 401, FPS, commit) dan jumlah opsi di setiap tab.",
                    checked = configState.settingsTabShowBadges,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(settingsTabShowBadges = on) } },
                    testTagName = "settings_tab_switch_badges"
                )
                SettingsSwitchRow(
                    title = "Geser Layar Antar Tab (Swipe)",
                    subtitle = "Izinkan usap kiri/kanan pada isi halaman untuk berpindah tab Master Menu.",
                    checked = configState.settingsTabSwipeEnabled,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(settingsTabSwipeEnabled = on) } },
                    testTagName = "settings_tab_switch_swipe"
                )
            }
        }
    }
}
