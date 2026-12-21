package dev.bagja.alisagit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.bagja.alisagit.ui.theme.*

/**
 * Warning dialog shown when temporary preview cache exceeds user-defined threshold (default 100 MB).
 */
@Composable
fun SmartCacheWarningDialog(
    currentBytes: Long,
    limitMb: Int,
    onClearNow: () -> Unit,
    onLater: () -> Unit
) {
    Dialog(onDismissRequest = onLater) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_cache_warning_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "Peringatan Cache",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Cache Preview Besar",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = "Ukuran temporary cache pratinjau (video, foto, ZIP & file >1 MB) saat ini ${formatCacheBytesReadable(currentBytes)}, melebihi batas $limitMb MB.\n\nCache tetap aman saat minimize dan hanya dihapus otomatis saat keluar lewat tombol Kembali.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onLater,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("cache_warning_later_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Nanti")
                    }
                    Button(
                        onClick = onClearNow,
                        modifier = Modifier
                            .weight(1.35f)
                            .heightIn(min = 48.dp)
                            .testTag("cache_warning_clear_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Hapus Cache Sekarang")
                    }
                }
            }
        }
    }
}

/**
 * Settings card for configuring the Smart Cache warning threshold (default 100 MB),
 * viewing live preview cache size, clearing cache immediately, and opening Gudang Proyek.
 */
@Composable
fun SmartCacheSettingsCard(
    currentBytes: Long,
    limitMb: Int,
    warehouseCount: Int,
    onSelectLimitMb: (Int) -> Unit,
    onClearCacheNow: () -> Unit,
    onOpenWarehouse: () -> Unit
) {
    val presetLimits = listOf(50, 100, 200, 500)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_cache_settings_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Storage,
                    contentDescription = "Cache Preview",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cache Preview & Gudang Proyek",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Terpakai: ${formatCacheBytesReadable(currentBytes)} • Batas peringatan: $limitMb MB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "Batas peringatan ukuran temporary cache preview:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presetLimits.forEach { mb ->
                    FilterChip(
                        selected = limitMb == mb,
                        onClick = { onSelectLimitMb(mb) },
                        label = { Text("$mb MB") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("cache_limit_chip_$mb")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onClearCacheNow,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_clear_preview_cache_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hapus Cache")
                }
                FilledTonalButton(
                    onClick = onOpenWarehouse,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_open_warehouse_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Gudang ($warehouseCount)")
                }
            }

            Text(
                text = "Cache tetap dipertahankan saat aplikasi diminimize atau berpindah aplikasi, dan otomatis dibersihkan saat keluar via konfirmasi tombol Kembali.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
