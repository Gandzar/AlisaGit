package dev.bagja.alisagit.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.model.NotificationDurationMode
import dev.bagja.alisagit.data.model.NotificationPosition
import dev.bagja.alisagit.data.model.NotificationStyleMode
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.theme.*
import kotlinx.coroutines.launch

private enum class NotificationPreviewSample(val label: String) {
    AUTH_401("HTTP 401 Auth"),
    UPLOAD_SUCCESS("Upload Sukses"),
    SYNC_PROGRESS("Progres 68%"),
    WARNING_LIMIT("Peringatan 403")
}

private fun NotificationStyleMode.styleIcon(): ImageVector = when (this) {
    NotificationStyleMode.NATIVE -> Icons.Default.Android
    NotificationStyleMode.ISLAND -> Icons.Default.AutoAwesome
    NotificationStyleMode.LIQUID -> Icons.Default.WaterDrop
    NotificationStyleMode.CLASSIC -> Icons.Default.Sms
}

@Composable
fun SettingsNotificationsScreen(
    repository: GitHubRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current

    val configState by repository.dbHelper.configState.collectAsState()
    var selectedSample by remember { mutableStateOf(NotificationPreviewSample.AUTH_401) }

    fun updateConfigImmediate(transform: (AppConfigEntity) -> AppConfigEntity) {
        scope.launch {
            val updated = transform(repository.dbHelper.configState.value)
            repository.dbHelper.saveConfig(updated)
        }
    }

    fun triggerSamplePreview(sample: NotificationPreviewSample) {
        when (sample) {
            NotificationPreviewSample.AUTH_401 -> toastController.notify(
                title = "HTTP 401: Error Autentikasi",
                message = "Token GitHub ditolak atau masa berlaku sesi sudah berakhir.",
                type = ToastType.ERROR,
                detailText = "Ketuk notifikasi ini untuk memperbarui Personal Access Token atau menyalin pesan error.",
                endpoint = "GET /user (401 Unauthorized)",
                httpStatusCode = 401,
                actionType = ToastActionType.OPEN_TOKEN_SETTINGS,
                targetRoute = "login",
                isCritical = true
            )
            NotificationPreviewSample.UPLOAD_SUCCESS -> toastController.notify(
                title = "Upload Commit Berhasil",
                message = "18 berkas berhasil di-push ke branch main (atomic single-tree).",
                type = ToastType.SUCCESS,
                detailText = "Seluruh berkas dari staging telah diunggah dan siap diperiksa di Cloud File Manager.",
                endpoint = "POST /repos/kruzen/alisagit-app/git/commits (201 Created)",
                httpStatusCode = 201,
                actionType = ToastActionType.OPEN_FILES,
                targetRoute = "repo_explorer"
            )
            NotificationPreviewSample.SYNC_PROGRESS -> toastController.notify(
                title = "Menyinkronkan Repositori...",
                message = "Mengambil pembaruan delta ETag & struktur workflow terbaru.",
                type = ToastType.INFO,
                detailText = "Memuat 35% daftar teratas sesuai batas percepatan.",
                endpoint = "GET /user/repos?per_page=35",
                isLoading = false,
                progressPercent = 68,
                actionType = ToastActionType.OPEN_LOGS
            )
            NotificationPreviewSample.WARNING_LIMIT -> toastController.notify(
                title = "HTTP 403: Rate Limit Mendekati Batas",
                message = "Sisa kuota GitHub API menipis. Pacer memperlambat jeda pengiriman otomatis.",
                type = ToastType.WARNING,
                detailText = "Aktifkan Mode Cache Cerdas & Pacer agar upload massal tidak terputus.",
                endpoint = "GET /rate_limit (403 Forbidden)",
                httpStatusCode = 403,
                actionType = ToastActionType.OPEN_LOGS,
                targetRoute = "settings_network_logs"
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .testTag("settings_notifications_screen")
    ) {
        SettingsSubPageHeader(
            title = "Notifikasi & Toast Engine",
            subtitle = "4 Gaya Visual, Posisi Layar, Durasi, Haptic 10ms & Native Fallback",
            onBack = onBack,
            trailingContent = {
                TextButton(
                    onClick = {
                        updateConfigImmediate {
                            it.copy(
                                notificationStyleMode = NotificationStyleMode.ISLAND,
                                notificationPosition = NotificationPosition.TOP,
                                notificationDurationMode = NotificationDurationMode.NORMAL_4000,
                                enableFloatingToastEngine = true,
                                enableToastHaptic = true,
                                enableParallelNativeToast = false,
                                enableBackgroundCriticalNativeToast = true,
                                enableToastDetailedInfo = true,
                                enableHttpErrorFloatingToast = true
                            )
                        }
                        toastController.showSuccess("Pengaturan notifikasi dikembalikan ke bawaan")
                    },
                    colors = palette.textActionColors(palette.rose),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reset_notification_settings_btn")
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
            // 1. Style Picker (4 Modes)
            SettingsSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = palette.rose, modifier = Modifier.size(21.dp))
                    Text(
                        text = "Pilihan Gaya Notifikasi (4 Mode Ringan GPU)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark
                    )
                }
                ThinHighlightText(
                    text = "Pilih gaya overlay paling depan yang muncul di atas seluruh halaman dan modal dialog.",
                    color = palette.textMuted
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NotificationStyleMode.entries.forEach { mode ->
                        val isSelected = configState.notificationStyleMode == mode
                        Surface(
                            onClick = {
                                updateConfigImmediate { it.copy(notificationStyleMode = mode) }
                            },
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            color = if (isSelected) palette.palePink else palette.cream.copy(alpha = 0.42f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) palette.rose else palette.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notif_style_${mode.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) palette.rose else palette.softRose),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val iconBg = if (isSelected) palette.rose else palette.softRose
                                    Icon(
                                        imageVector = mode.styleIcon(),
                                        contentDescription = null,
                                        tint = if (isSelected) palette.contrastOn(palette.rose) else palette.readableInk(palette.rose, containerColor = iconBg),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.label,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.dark
                                    )
                                    Text(
                                        text = mode.shortDesc,
                                        fontSize = 11.sp,
                                        color = palette.textMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    ThinHighlightBadge("Aktif", badgeColor = palette.rose)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Position & Duration Picker
            SettingsSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = palette.rose, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Posisi Layar & Durasi Tampil",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark
                    )
                }

                Text(
                    text = "Posisi Floating Toast (Non-Native)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.dark
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotificationPosition.entries.forEach { pos ->
                        val selected = configState.notificationPosition == pos
                        FilterChip(
                            selected = selected,
                            enabled = configState.notificationStyleMode != NotificationStyleMode.NATIVE,
                            onClick = { updateConfigImmediate { it.copy(notificationPosition = pos) } },
                            label = { Text(pos.label, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = palette.filterChipColors(selectedContainer = palette.rose),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("notif_position_${pos.id}")
                        )
                    }
                }
                if (configState.notificationStyleMode == NotificationStyleMode.NATIVE) {
                    ThinHighlightText(
                        text = "Mode Native Bawaan mengikuti posisi sistem Android di bagian bawah.",
                        color = palette.textMuted
                    )
                }

                HorizontalDivider(color = palette.border)

                Text(
                    text = "Durasi Tampil Otomatis",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.dark
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NotificationDurationMode.entries.forEach { dur ->
                        val selected = configState.notificationDurationMode == dur
                        FilterChip(
                            selected = selected,
                            onClick = { updateConfigImmediate { it.copy(notificationDurationMode = dur) } },
                            label = { Text(dur.label, fontSize = 11.5.sp, maxLines = 1, softWrap = false) },
                            colors = palette.filterChipColors(selectedContainer = palette.rose),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("notif_duration_${dur.name.lowercase()}")
                        )
                    }
                }
            }

            // 3. Checkbox Customization Toggles
            SettingsSectionCard {
                Text(
                    text = "Kustomisasi Perilaku (Checkbox)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.dark
                )
                ThinHighlightText(
                    text = "Aktifkan atau matikan setiap perilaku notifikasi sesuai kebutuhan Anda.",
                    color = palette.textMuted
                )

                RepoSyncCheckboxRow(
                    title = "Aktifkan Interactive Notification & Floating Toast",
                    subtitle = "Tampilkan notifikasi melayang paling atas tanpa menggeser layout halaman.",
                    checked = configState.enableFloatingToastEngine,
                    onCheckedChange = { checked ->
                        updateConfigImmediate { it.copy(enableFloatingToastEngine = checked) }
                    },
                    testTagName = "notif_checkbox_master_engine"
                )

                RepoSyncCheckboxRow(
                    title = "Getar Haptic Ringan (~10ms)",
                    subtitle = "Berikan umpan balik sentuhan lembut saat notifikasi diketuk, diperluas, atau di-swipe.",
                    checked = configState.enableToastHaptic,
                    onCheckedChange = { checked ->
                        updateConfigImmediate { it.copy(enableToastHaptic = checked) }
                    },
                    testTagName = "notif_checkbox_haptic"
                )

                RepoSyncCheckboxRow(
                    title = "Tampilkan Native Toast Secara Paralel",
                    subtitle = "Kirim juga Toast sistem Android asli bersamaan dengan Dynamic Island / Liquid / Classic.",
                    checked = configState.enableParallelNativeToast,
                    onCheckedChange = { checked ->
                        updateConfigImmediate { it.copy(enableParallelNativeToast = checked) }
                    },
                    testTagName = "notif_checkbox_parallel_native"
                )

                RepoSyncCheckboxRow(
                    title = "Native Toast Otomatis di Background & Error Kritis",
                    subtitle = "Otomatis memunculkan android.widget.Toast saat aplikasi di background atau saat error 401/403/5xx.",
                    checked = configState.enableBackgroundCriticalNativeToast,
                    onCheckedChange = { checked ->
                        updateConfigImmediate { it.copy(enableBackgroundCriticalNativeToast = checked) }
                    },
                    testTagName = "notif_checkbox_bg_critical_native"
                )

                RepoSyncCheckboxRow(
                    title = "Tampilkan Info Detail & Endpoint Lengkap",
                    subtitle = "Sertakan URL endpoint API, kode HTTP, serta saran perbaikan di perluasan/sheet notifikasi.",
                    checked = configState.enableToastDetailedInfo,
                    onCheckedChange = { checked ->
                        updateConfigImmediate { it.copy(enableToastDetailedInfo = checked) }
                    },
                    testTagName = "notif_checkbox_detailed_info"
                )

                RepoSyncCheckboxRow(
                    title = "Tangkap Error HTTP API ke Floating Toast",
                    subtitle = "Gantikan banner alert merah in-page dengan floating toast interaktif di lapisan paling depan.",
                    checked = configState.enableHttpErrorFloatingToast,
                    onCheckedChange = { checked ->
                        updateConfigImmediate { it.copy(enableHttpErrorFloatingToast = checked) }
                    },
                    testTagName = "notif_checkbox_http_error_toast"
                )
            }

            // 4. Test Preview Card
            SettingsSectionCard {
                Text(
                    text = "Uji Coba Langsung (Live Preview)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.dark
                )
                ThinHighlightText(
                    text = "Pilih contoh konteks notifikasi lalu tekan tombol di bawah untuk menguji gaya, posisi, animasi, dan aksi sentuhannya.",
                    color = palette.textMuted
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NotificationPreviewSample.entries.forEach { sample ->
                        FilterChip(
                            selected = selectedSample == sample,
                            onClick = { selectedSample = sample },
                            label = { Text(sample.label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                            colors = palette.filterChipColors(selectedContainer = palette.rose),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                Button(
                    onClick = { triggerSamplePreview(selectedSample) },
                    colors = palette.roseButtonColors(),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("test_preview_notification_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Preview Notifikasi", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
