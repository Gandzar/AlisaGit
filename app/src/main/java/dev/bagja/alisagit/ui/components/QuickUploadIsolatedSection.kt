package dev.bagja.alisagit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.model.FileEntry
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.ui.theme.LocalKruzenUiTokens
import dev.bagja.alisagit.util.ZipExtractor
import dev.bagja.alisagit.viewmodel.QuickUploadUiState

@Composable
fun QuickUploadIsolatedSection(
    quickUploadState: QuickUploadUiState,
    legacyStagingEntries: List<FileEntry>,
    onToggleQuickEntry: (String, Boolean) -> Unit,
    onToggleAllQuickEntries: (Boolean) -> Unit,
    onRemoveQuickEntry: (String) -> Unit,
    onClearQuickUpload: () -> Unit,
    onToggleLegacyEntry: (String, Boolean) -> Unit,
    onToggleAllLegacyEntries: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    val quickEntries = quickUploadState.entries
    val quickSelectedCount = remember(quickEntries) { quickEntries.count { it.isSelected } }
    val allQuickSelected = quickEntries.isNotEmpty() && quickSelectedCount == quickEntries.size
    val quickSelectedBytes = remember(quickEntries) {
        quickEntries.filter { it.isSelected }.sumOf { it.size }
    }

    val checkedLegacyPaths = quickUploadState.selectedLegacyStagingPaths
    val legacyCheckedCount = remember(legacyStagingEntries, checkedLegacyPaths) {
        legacyStagingEntries.count { it.path in checkedLegacyPaths }
    }
    val allLegacyChecked = legacyStagingEntries.isNotEmpty() && legacyCheckedCount == legacyStagingEntries.size

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Isolated Quick Upload Queue Card
        Surface(
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            color = palette.cardBg,
            border = BorderStroke(1.5.dp, palette.accent),
            shadowElevation = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_upload_isolated_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.FlashOn,
                            contentDescription = "Quick Upload Terisolasi",
                            tint = palette.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Antrean Quick Upload",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = palette.dark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.accent.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "Terisolasi",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "$quickSelectedCount dari ${quickEntries.size} file dipilih · ${ZipExtractor.formatSize(quickSelectedBytes)}",
                            fontSize = 11.sp,
                            color = palette.textMuted
                        )
                    }
                }

                // Controls row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { onToggleAllQuickEntries(!allQuickSelected) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_upload_toggle_all_btn"),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (allQuickSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (allQuickSelected) "Lepas Semua" else "Pilih Semua",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.dark
                        )
                    }

                    TextButton(
                        onClick = onClearQuickUpload,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_upload_clear_btn"),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Kosongkan",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                HorizontalDivider(color = palette.border)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    quickEntries.forEachIndexed { idx, entry ->
                        val fileName = entry.path.substringAfterLast('/')
                        val folderHint = if (entry.path.contains('/')) entry.path.substringBeforeLast('/') else null
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (entry.isSelected) palette.accent.copy(alpha = 0.08f) else palette.cream.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                if (entry.isSelected) palette.accent.copy(alpha = 0.35f) else palette.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_upload_item_$idx")
                                .clickable { onToggleQuickEntry(entry.path, !entry.isSelected) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = entry.isSelected,
                                    onCheckedChange = { checked -> onToggleQuickEntry(entry.path, checked) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TrailingNumberFileBadge(fileNameOrPath = fileName)
                                        Text(
                                            text = fileName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.dark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }
                                    Text(
                                        text = buildString {
                                            if (!folderHint.isNullOrBlank()) append("$folderHint/ · ")
                                            append(ZipExtractor.formatSize(entry.size))
                                        },
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveQuickEntry(entry.path) },
                                    modifier = Modifier.testTag("quick_upload_remove_btn_$idx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Hapus $fileName dari Quick Upload",
                                        tint = palette.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Separate Legacy Staging Card ("Daftar Staging Proyek Sebelumnya")
        if (legacyStagingEntries.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(tokens.cardCornerRadius),
                color = palette.cardBg,
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_upload_legacy_staging_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.softRose),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = "Staging Proyek Sebelumnya",
                                tint = palette.rose,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daftar Staging Proyek Sebelumnya",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = palette.dark
                            )
                            Text(
                                text = "$legacyCheckedCount dari ${legacyStagingEntries.size} item dicentang untuk ikut di-push",
                                fontSize = 11.sp,
                                color = palette.textMuted
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.softRose.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = palette.rose,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Secara default tidak dicentang. Item yang tidak dicentang tetap tersimpan aman di staging utama.",
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp,
                                color = palette.dark
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { onToggleAllLegacyEntries(!allLegacyChecked) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("legacy_staging_toggle_all_btn"),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (allLegacyChecked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = palette.rose,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (allLegacyChecked) "Lepas Semua" else "Centang Semua",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.dark
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.border.copy(alpha = 0.45f)
                        ) {
                            Text(
                                text = "${legacyStagingEntries.size} tersimpan",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textMuted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = palette.border)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        legacyStagingEntries.forEachIndexed { idx, entry ->
                            val isChecked = entry.path in checkedLegacyPaths
                            val fileName = entry.path.substringAfterLast('/')
                            val folderHint = if (entry.path.contains('/')) entry.path.substringBeforeLast('/') else null
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isChecked) palette.softRose else palette.cream.copy(alpha = 0.35f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isChecked) palette.rose else palette.border
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("legacy_staging_item_$idx")
                                    .clickable { onToggleLegacyEntry(entry.path, !isChecked) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked -> onToggleLegacyEntry(entry.path, checked) }
                                    )
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            TrailingNumberFileBadge(fileNameOrPath = fileName)
                                            Text(
                                                text = fileName,
                                                fontSize = 13.sp,
                                                fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Medium,
                                                color = palette.dark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                        }
                                        Text(
                                            text = buildString {
                                                if (!folderHint.isNullOrBlank()) append("$folderHint/ · ")
                                                append(ZipExtractor.formatSize(entry.size))
                                                if (!isChecked) append(" · tetap disimpan")
                                            },
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            color = if (isChecked) palette.rose else palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
}
