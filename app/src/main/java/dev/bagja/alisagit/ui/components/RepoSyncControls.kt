package dev.bagja.alisagit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.ui.theme.*

@Composable
fun RepoSyncCheckboxRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTagName: String? = null
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    Surface(
        shape = RoundedCornerShape(tokens.smallCornerRadius),
        color = if (checked) palette.palePink.copy(alpha = 0.65f) else palette.cream.copy(alpha = 0.35f),
        border = BorderStroke(
            width = if (checked) 1.dp else 0.75.dp,
            color = if (checked) palette.rose.copy(alpha = 0.55f) else palette.border
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(tokens.smallCornerRadius))
            .clickable(role = Role.Checkbox) { onCheckedChange(!checked) }
            .let { m -> if (testTagName != null) m.testTag(testTagName) else m }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(
                    checkedColor = palette.rose,
                    uncheckedColor = palette.textMuted,
                    checkmarkColor = palette.cream
                ),
                modifier = Modifier.minimumInteractiveComponentSize()
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.dark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = palette.textMuted,
                    lineHeight = 14.sp
                )
            }
        }
    }
}

@Composable
fun RepoSyncCooldownChips(
    cooldownSec: Int,
    onSelectCooldown: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val options = listOf(0 to "Instan (0d)", 15 to "15d", 30 to "30d", 60 to "60d")

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Jeda Cooldown Auto-Refresh (Hemat Rate Limit API)",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.dark
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (sec, label) ->
                val selected = cooldownSec == sec
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCooldown(sec) },
                    label = {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.rose,
                        selectedLabelColor = palette.contrastOn(palette.rose),
                        labelColor = palette.readableInk(palette.dark)
                    ),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("cooldown_chip_$sec")
                )
            }
        }
    }
}

@Composable
fun RepoSyncQuickPanel(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    activeRepoName: String? = null,
    onSyncNow: (() -> Unit)? = null,
    onForceRefreshAll: (() -> Unit)? = null,
    isRefreshing: Boolean = false
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        if (!compact && !activeRepoName.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(tokens.smallCornerRadius),
                color = palette.palePink,
                border = BorderStroke(1.dp, palette.rose.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null, tint = palette.rose, modifier = Modifier.size(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Repositori Aktif Global", fontSize = 10.sp, color = palette.textMuted)
                        Text(activeRepoName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.dark, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        RepoSyncCheckboxRow(
            title = "Sinkronkan ke Semua Tab & Halaman",
            subtitle = if (compact) "Pilih repo di mana saja otomatis menyamakan Explorer, Uploader, Workflows & CI/CD."
            else "Saat dicentang, memilih repositori di salah satu halaman otomatis menyamakan seluruh tab & daftar repo.",
            checked = configState.enableGlobalRepoSync,
            onCheckedChange = { checked -> onUpdateConfig { it.copy(enableGlobalRepoSync = checked) } },
            testTagName = if (compact) "picker_checkbox_global_sync" else "settings_checkbox_global_sync"
        )

        RepoSyncCheckboxRow(
            title = "Auto-Refresh Saat Pilih Repositori",
            subtitle = "Muat ulang branch, isi folder, workflows, atau riwayat CI/CD begitu repo diganti.",
            checked = configState.enableAutoRefreshOnRepoSelect,
            onCheckedChange = { checked -> onUpdateConfig { it.copy(enableAutoRefreshOnRepoSelect = checked) } },
            testTagName = if (compact) "picker_checkbox_refresh_select" else "settings_checkbox_refresh_select"
        )

        RepoSyncCheckboxRow(
            title = "Auto-Refresh Saat Buka Pemilih Repo",
            subtitle = "Perbarui daftar repositori dari GitHub otomatis ketika dropdown pemilih dibuka.",
            checked = configState.enableAutoRefreshOnPickerOpen,
            onCheckedChange = { checked -> onUpdateConfig { it.copy(enableAutoRefreshOnPickerOpen = checked) } },
            testTagName = if (compact) "picker_checkbox_refresh_picker" else "settings_checkbox_refresh_picker"
        )

        RepoSyncCheckboxRow(
            title = "Auto-Refresh Saat Pindah Tab / Halaman",
            subtitle = "Segarkan data tab yang sedang dibuka di latar belakang saat berpindah halaman.",
            checked = configState.enableAutoRefreshOnTabSwitch,
            onCheckedChange = { checked -> onUpdateConfig { it.copy(enableAutoRefreshOnTabSwitch = checked) } },
            testTagName = if (compact) "picker_checkbox_refresh_tab" else "settings_checkbox_refresh_tab"
        )

        if (!compact) {
            RepoSyncCheckboxRow(
                title = "Ingat Repositori Terakhir",
                subtitle = "Buka otomatis repositori terakhir yang Anda pilih ketika aplikasi dijalankan ulang.",
                checked = configState.enableRememberLastRepo,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(enableRememberLastRepo = checked) } },
                testTagName = "settings_checkbox_remember_last_repo"
            )

            RepoSyncCheckboxRow(
                title = "Sinkron Uploader ke Mode Repo Tersedia",
                subtitle = "Arahkan target Uploader otomatis ke mode 'Repo Tersedia' mengikuti repo yang dipilih.",
                checked = configState.syncUploaderToExistingMode,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(syncUploaderToExistingMode = checked) } },
                testTagName = "settings_checkbox_sync_uploader_existing"
            )
        }

        RepoSyncCooldownChips(
            cooldownSec = configState.repoAutoRefreshCooldownSec,
            onSelectCooldown = { sec -> onUpdateConfig { it.copy(repoAutoRefreshCooldownSec = sec) } }
        )

        if (!compact && (onSyncNow != null || onForceRefreshAll != null)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onSyncNow != null) {
                    OutlinedButton(
                        onClick = onSyncNow,
                        colors = palette.outlinedActionColors(),
                        border = palette.outlinedActionBorder(),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("sync_all_tabs_now_btn")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, tint = palette.readableInk(palette.rose), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Samakan Tab", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                if (onForceRefreshAll != null) {
                    Button(
                        onClick = onForceRefreshAll,
                        enabled = !isRefreshing,
                        colors = palette.roseButtonColors(),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("force_refresh_repos_now_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isRefreshing) "Memuat..." else "Refresh Repo", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}
