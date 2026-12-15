package dev.bagja.alisagit.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.ui.components.ThinHighlightText
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*

internal fun routeToScreen(route: String?): Screen? = when (route) {
    Screen.Home.route -> Screen.Home
    Screen.Login.route -> Screen.Login
    Screen.Upload.route -> Screen.Upload
    Screen.RepoExplorer.route -> Screen.RepoExplorer
    Screen.Dashboard.route -> Screen.Dashboard
    Screen.WorkflowRelease.route -> Screen.WorkflowRelease
    Screen.CiCdMonitor.route -> Screen.CiCdMonitor
    Screen.Downloads.route -> Screen.Downloads
    Screen.Appearance.route -> Screen.Appearance
    Screen.SettingsHub.route, "debug_panel" -> Screen.SettingsHub
    Screen.SettingsCredentials.route -> Screen.SettingsCredentials
    Screen.SettingsNotifications.route -> Screen.SettingsNotifications
    Screen.SettingsAppearance.route -> Screen.SettingsAppearance
    Screen.SettingsNetworkLogs.route -> Screen.SettingsNetworkLogs
    Screen.SettingsDatabase.route -> Screen.SettingsDatabase
    Screen.SettingsSystemInfo.route -> Screen.SettingsSystemInfo
    Screen.About.route -> Screen.About
    else -> null
}

@Composable
fun SettingsSubPageHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    val palette = LocalKruzenPalette.current

    BackHandler(onBack = onBack)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.cream,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onBack)
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("settings_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali ke Pengaturan",
                        tint = palette.rose,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "← Pengaturan",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.rose,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.dark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    content = trailingContent
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                )
            }
            HorizontalDivider(thickness = 1.dp, color = palette.border)
        }
    }
}

@Composable
fun SettingsSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    Surface(
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        border = BorderStroke(1.dp, palette.border),
        color = palette.cardBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(tokens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
fun FeatureToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: KruzenPalette,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalKruzenUiTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(tokens.smallCornerRadius))
            .background(palette.palePink.copy(alpha = 0.7f))
            .clickable { onCheckedChange(!checked) }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
            ThinHighlightText(text = subtitle, fontSize = 11.sp, color = palette.textMuted)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
fun HexColorPickerRow(
    label: String,
    hexValue: String,
    swatches: List<String>,
    palette: KruzenPalette,
    onValueChange: (String) -> Unit,
    onApply: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                swatches.forEach { hex ->
                    val swatchColor = parseHexColorOrNull(hex) ?: palette.dark
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (hexValue.equals(hex, ignoreCase = true)) 2.dp else 1.dp,
                                color = if (hexValue.equals(hex, ignoreCase = true)) palette.accent else palette.border,
                                shape = CircleShape
                            )
                            .clickable { onApply(hex) }
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = hexValue,
                onValueChange = onValueChange,
                placeholder = { Text("#RRGGBB (kosong = bawaan)", fontSize = 11.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { onApply(hexValue) },
                colors = palette.outlinedActionColors(palette.dark),
                border = palette.outlinedActionBorder(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.minimumInteractiveComponentSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text("Terapkan", fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
fun SettingsInfoRow(label: String, value: String, palette: KruzenPalette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 12.sp, color = palette.textMuted)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.dark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
