package dev.bagja.alisagit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.ui.screens.settings.SettingsSectionCard
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.FastLogProcessor
import dev.bagja.alisagit.util.LogTxtDownloadScope
import kotlin.math.roundToInt

@Composable
fun DataAccelerationSettingsCard(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    var sliderPercent by remember(configState.refreshLoadPercent) {
        mutableFloatStateOf(configState.refreshLoadPercent.coerceIn(1, 100).toFloat())
    }
    val effectivePercent = sliderPercent.roundToInt().coerceIn(1, 100)
    val sliderEnabled = configState.enableSmartIncrementalRefresh && configState.enableRefreshPercentLimit

    SettingsSectionCard(modifier = modifier.testTag("settings_data_acceleration_card")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Speed, contentDescription = null, tint = palette.rose, modifier = Modifier.size(22.dp))
            Text(
                text = "Percepatan Data (1–100%) & Log Error",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = palette.dark
            )
        }
        ThinHighlightText(
            text = "Ambil data perubahan terbaru secara delta (tanpa muat 100% berulang) dan aktifkan log virtual anti-hang.",
            color = palette.textMuted
        )

        RepoSyncCheckboxRow(
            title = "Mode Cache Cerdas & ETag (304)",
            subtitle = "Tampilkan daftar cache terlebih dahulu saat refresh lalu cek delta/304 dari GitHub tanpa hapus tampilan.",
            checked = configState.enableSmartIncrementalRefresh,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(enableSmartIncrementalRefresh = checked) }
            },
            testTagName = "settings_checkbox_smart_incremental"
        )

        RepoSyncCheckboxRow(
            title = "Batasi Persentase Data Refresh Terbaru",
            subtitle = "Gunakan persentase di bawah untuk hanya mengecek repo/run teratas saat refresh cepat.",
            checked = configState.enableRefreshPercentLimit,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(enableRefreshPercentLimit = checked) }
            },
            testTagName = "settings_checkbox_limit_percent"
        )

        Surface(
            shape = RoundedCornerShape(tokens.smallCornerRadius),
            color = palette.cream.copy(alpha = 0.4f),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Porsi Muat Refresh Terbaru",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.dark
                    )
                    ThinHighlightBadge(
                        text = if (sliderEnabled) "$effectivePercent%" else "100% (Penuh)",
                        badgeColor = if (sliderEnabled) palette.rose else palette.textMuted
                    )
                }

                Slider(
                    value = sliderPercent,
                    onValueChange = { sliderPercent = it.coerceIn(1f, 100f) },
                    onValueChangeFinished = {
                        val clamped = sliderPercent.roundToInt().coerceIn(1, 100)
                        onUpdateConfig { it.copy(refreshLoadPercent = clamped) }
                    },
                    valueRange = 1f..100f,
                    enabled = sliderEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.rose,
                        activeTrackColor = palette.rose,
                        inactiveTrackColor = palette.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_refresh_percent_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("1% (Super Cepat)", fontSize = 10.sp, color = palette.textMuted)
                    Text("50%", fontSize = 10.sp, color = palette.textMuted)
                    Text("100% (Semua)", fontSize = 10.sp, color = palette.textMuted)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(15, 35, 60, 100).forEach { preset ->
                        FilterChip(
                            selected = effectivePercent == preset && sliderEnabled,
                            enabled = sliderEnabled,
                            onClick = {
                                sliderPercent = preset.toFloat()
                                onUpdateConfig { it.copy(refreshLoadPercent = preset) }
                            },
                            label = { Text("$preset%", fontSize = 11.sp) },
                            colors = palette.filterChipColors(selectedContainer = palette.rose),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("settings_refresh_preset_$preset")
                        )
                    }
                }

                ThinHighlightText(
                    text = if (sliderEnabled) {
                        "Saat refresh biasa, AlisaGit mengambil sekitar $effectivePercent% data terbaru lalu menggabungkannya dengan cache."
                    } else {
                        "Nonaktif: selalu memuat 100% daftar saat refresh."
                    },
                    color = palette.textMuted
                )
            }
        }

        RepoSyncCheckboxRow(
            title = "Mode Log Cepat & Virtualisasi Anti-Lag",
            subtitle = "Proses parsing error di background thread & render per baris dengan LazyColumn agar log besar tetap 60fps.",
            checked = configState.enableFastVirtualizedLogs,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(enableFastVirtualizedLogs = checked) }
            },
            testTagName = "settings_checkbox_fast_logs"
        )

        RepoSyncCheckboxRow(
            title = "Tampilkan Ringkasan Error Lebih Dulu",
            subtitle = "Fokus langsung ke baris error + konteks & sediakan tombol 'Muat Log Lengkap' bila diperlukan.",
            checked = configState.enableErrorFirstLogSummary,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(enableErrorFirstLogSummary = checked) }
            },
            testTagName = "settings_checkbox_error_first_summary"
        )
    }
}

@Composable
fun LogTxtDownloadSettingsCard(
    configState: AppConfigEntity,
    sampleRepoFullName: String?,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    SettingsSectionCard(modifier = modifier.testTag("settings_log_txt_card")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Description, contentDescription = null, tint = palette.rose, modifier = Modifier.size(22.dp))
            Text(
                text = "Unduh Log Error (.txt) & Nama Otomatis",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = palette.dark
            )
        }
        ThinHighlightText(
            text = "Kustomisasi tombol unduh log .txt, konfirmasi 2 bagian (Error Saja / Full Log), dan komponen nama file otomatis.",
            color = palette.textMuted
        )

        RepoSyncCheckboxRow(
            title = "Aktifkan Tombol Unduh Log (.txt)",
            subtitle = "Tampilkan tombol 'Unduh TXT' pada viewer log CI/CD Monitor & Workflows.",
            checked = configState.enableLogTxtDownload,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(enableLogTxtDownload = checked) }
            },
            testTagName = "settings_checkbox_enable_log_txt"
        )

        RepoSyncCheckboxRow(
            title = "Konfirmasi 2 Bagian (Error Saja & Full Log)",
            subtitle = "Tampilkan dialog pilihan bagian Error Saja (.txt) atau Full Log (.txt) sebelum menyimpan.",
            checked = configState.confirmLogTxtTwoPart,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(confirmLogTxtTwoPart = checked) }
            },
            testTagName = "settings_checkbox_confirm_two_part"
        )

        RepoSyncCheckboxRow(
            title = "Sertakan Nama Repositori di Nama File .txt",
            subtitle = "Tambahkan nama repo otomatis pada file hasil unduhan.",
            checked = configState.logTxtIncludeRepoName,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(logTxtIncludeRepoName = checked) }
            },
            testTagName = "settings_checkbox_txt_include_repo"
        )

        RepoSyncCheckboxRow(
            title = "Sertakan Nama Build / Workflow di Nama File .txt",
            subtitle = "Gabungkan nama build/workflow dengan repo (atau tampilkan nama build saja jika repo tidak dicentang).",
            checked = configState.logTxtIncludeBuildName,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(logTxtIncludeBuildName = checked) }
            },
            testTagName = "settings_checkbox_txt_include_build"
        )

        RepoSyncCheckboxRow(
            title = "Default Unduh Cepat: Error Saja",
            subtitle = "Jika konfirmasi 2 bagian dimatikan, langsung unduh baris Error Saja (OFF = langsung Full Log).",
            checked = configState.logTxtDefaultErrorOnly,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(logTxtDefaultErrorOnly = checked) }
            },
            testTagName = "settings_checkbox_txt_default_error"
        )

        val previewRepo = sampleRepoFullName?.takeIf { it.isNotBlank() } ?: "kruzen/alisagit-app"
        val previewErrName = remember(previewRepo, configState.logTxtIncludeRepoName, configState.logTxtIncludeBuildName) {
            FastLogProcessor.buildAutoTxtFilename(
                repoFullName = previewRepo,
                buildName = "Android Build APK",
                runId = 1042L,
                jobName = "assembleRelease",
                includeRepo = configState.logTxtIncludeRepoName,
                includeBuild = configState.logTxtIncludeBuildName,
                scope = LogTxtDownloadScope.ERROR_ONLY
            )
        }
        val previewFullName = remember(previewRepo, configState.logTxtIncludeRepoName, configState.logTxtIncludeBuildName) {
            FastLogProcessor.buildAutoTxtFilename(
                repoFullName = previewRepo,
                buildName = "Android Build APK",
                runId = 1042L,
                jobName = "assembleRelease",
                includeRepo = configState.logTxtIncludeRepoName,
                includeBuild = configState.logTxtIncludeBuildName,
                scope = LogTxtDownloadScope.FULL_LOG
            )
        }

        Surface(
            shape = RoundedCornerShape(tokens.smallCornerRadius),
            color = palette.palePink.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, palette.rose.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_txt_filename_preview_box")
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Pratinjau Nama File Otomatis:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                Text(
                    text = "• Error: $previewErrName",
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.rose,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "• Full : $previewFullName",
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.dark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AccelerationAndLogSettingsCards(
    configState: AppConfigEntity,
    sampleRepoFullName: String?,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        DataAccelerationSettingsCard(
            configState = configState,
            onUpdateConfig = onUpdateConfig
        )
        LogTxtDownloadSettingsCard(
            configState = configState,
            sampleRepoFullName = sampleRepoFullName,
            onUpdateConfig = onUpdateConfig
        )
    }
}

@Composable
fun TurboDownloadSettingsSection(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val connectionSteps = remember { listOf(2, 3, 4, 5, 6, 7, 8) }
    val bufferStepsKb = remember { listOf(64, 128, 256, 512) }

    SettingsSectionCard(modifier = modifier.testTag("settings_turbo_download_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "⚡ Mode Download Turbo & Streaming (Anti-Batas RAM)",
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = palette.dark,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            ThinHighlightBadge(
                text = if (configState.enableTurboStreamingDownload) {
                    "${configState.turboDownloadConnections}x · ${configState.turboBufferSizeKb} KB"
                } else {
                    "1x · ${configState.turboBufferSizeKb} KB"
                },
                badgeColor = if (configState.enableTurboStreamingDownload) palette.rose else palette.textMuted
            )
        }
        ThinHighlightText(
            text = "Android membatasi RAM tiap aplikasi. Mode ini menulis file langsung ke disk (hampir 0 MB RAM) dan memecah unduhan ke beberapa koneksi paralel seperti Chrome/IDM agar lebih cepat.",
            color = palette.textMuted
        )

        RepoSyncCheckboxRow(
            title = "Aktifkan Download Turbo Paralel (Zero-RAM Buffer)",
            subtitle = "Gunakan multi-koneksi HTTP Range otomatis untuk artifak besar (>= 2 MB) dan fallback aman ke streaming 1 jalur jika server tidak mendukung Range.",
            checked = configState.enableTurboStreamingDownload,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(enableTurboStreamingDownload = checked) }
            },
            testTagName = "settings_checkbox_turbo_download"
        )

        Surface(
            shape = RoundedCornerShape(tokens.smallCornerRadius),
            color = palette.cream.copy(alpha = 0.4f),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Jumlah Koneksi Paralel (2x–8x)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.dark
                        )
                        ThinHighlightBadge(
                            text = if (configState.enableTurboStreamingDownload) "${configState.turboDownloadConnections}x" else "Nonaktif (1x)",
                            badgeColor = if (configState.enableTurboStreamingDownload) palette.rose else palette.textMuted
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        connectionSteps.forEach { conns ->
                            FilterChip(
                                selected = configState.turboDownloadConnections == conns,
                                enabled = configState.enableTurboStreamingDownload,
                                onClick = {
                                    onUpdateConfig { it.copy(turboDownloadConnections = conns) }
                                },
                                label = { Text("${conns}x", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                colors = palette.filterChipColors(selectedContainer = palette.rose),
                                shape = RoundedCornerShape(tokens.smallCornerRadius),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_turbo_conn_$conns")
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.border)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ukuran Buffer Streaming Disk",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.dark
                        )
                        ThinHighlightBadge(
                            text = "${configState.turboBufferSizeKb} KB",
                            badgeColor = palette.rose
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        bufferStepsKb.forEach { kb ->
                            FilterChip(
                                selected = configState.turboBufferSizeKb == kb,
                                onClick = {
                                    onUpdateConfig { it.copy(turboBufferSizeKb = kb) }
                                },
                                label = { Text("$kb KB", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                colors = palette.filterChipColors(selectedContainer = palette.rose),
                                shape = RoundedCornerShape(tokens.smallCornerRadius),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_turbo_buffer_$kb")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UploadZipAndFileManagerSettingsCard(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier,
    includeAboutToggles: Boolean = false
) {
    val palette = LocalKruzenPalette.current

    SettingsSectionCard(modifier = modifier.testTag("settings_upload_zip_fm_card")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = palette.rose, modifier = Modifier.size(22.dp))
            Text(
                text = if (includeAboutToggles) {
                    "Upload, ZIP, File Manager & Tentang Aplikasi"
                } else {
                    "Upload, ZIP & Manajemen File Inline"
                },
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = palette.dark
            )
        }
        ThinHighlightText(
            text = "Semua perilaku Quick Upload, dialog konfirmasi .zip, Bungkus Folder Baru, & Manajemen File Inline dapat disesuaikan via switch.",
            color = palette.textMuted
        )

        RepoSyncCheckboxRow(
            title = "Dialog Konfirmasi File ZIP (Quick Upload & Biasa)",
            subtitle = "Saat file .zip dipilih atau dibagikan, tampilkan pilihan 'Upload ZIP Utuh' atau 'Ekstrak Dulu Baru Upload'.",
            checked = configState.confirmZipArchiveChoice,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(confirmZipArchiveChoice = checked) }
            },
            testTagName = "settings_checkbox_confirm_zip_choice"
        )

        RepoSyncCheckboxRow(
            title = "Default Ekstrak ZIP Saat Konfirmasi Nonaktif",
            subtitle = "Jika dialog konfirmasi ZIP dimatikan, ekstrak isi .zip otomatis (OFF = unggah sebagai file .zip utuh).",
            checked = configState.defaultExtractZipWhenPromptOff,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(defaultExtractZipWhenPromptOff = checked) }
            },
            testTagName = "settings_checkbox_default_extract_zip"
        )

        RepoSyncCheckboxRow(
            title = "Aktifkan Tombol Bungkus ke Folder Baru",
            subtitle = "Tampilkan tombol 'Bungkus Root' untuk membungkus file lepas di root ke dalam satu folder baru.",
            checked = configState.enableWrapToFolderAction,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(enableWrapToFolderAction = checked) }
            },
            testTagName = "settings_checkbox_wrap_to_folder"
        )

        RepoSyncCheckboxRow(
            title = "Manajemen File Inline Lengkap di Upload & Quick Upload",
            subtitle = "Sediakan Pindah, Salin, Rename, Hapus, Duplikat, Editor & Preview identik langsung di layar Upload.",
            checked = configState.enableInlineUploadFileManager,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(enableInlineUploadFileManager = checked) }
            },
            testTagName = "settings_checkbox_inline_file_manager"
        )

        RepoSyncCheckboxRow(
            title = "Selalu Gunakan Nama File sebagai Pesan Commit",
            subtitle = "Otomatis isi pesan commit memakai nama file yang dipilih di Uploader.",
            checked = configState.alwaysUseFileNameInCommit,
            onCheckedChange = { checked ->
                onUpdateConfig { it.copy(alwaysUseFileNameInCommit = checked) }
            },
            testTagName = "settings_checkbox_always_filename_commit"
        )

        if (includeAboutToggles) {
            RepoSyncCheckboxRow(
                title = "Pintasan Tentang Aplikasi di Menu Utama",
                subtitle = "Tampilkan entri 'Tentang Aplikasi' di Menu Utama agar bisa dibuka cepat dari layar mana saja.",
                checked = configState.enableAboutMenuShortcut,
                onCheckedChange = { checked ->
                    onUpdateConfig { it.copy(enableAboutMenuShortcut = checked) }
                },
                testTagName = "settings_checkbox_about_menu_shortcut"
            )

            RepoSyncCheckboxRow(
                title = "Tampilkan Kartu Base & Inspirasi Proyek (AiraeXiyu)",
                subtitle = "Sertakan kartu atribusi & tautan repositori sumber XIYU-GITHUB-UPLOADER di halaman Tentang Aplikasi.",
                checked = configState.showAboutBaseInspirationCard,
                onCheckedChange = { checked ->
                    onUpdateConfig { it.copy(showAboutBaseInspirationCard = checked) }
                },
                testTagName = "settings_checkbox_about_base_card"
            )
        }
    }
}

@Composable
fun UploadAndAboutSettingsCard(
    configState: AppConfigEntity,
    onUpdateConfig: ((AppConfigEntity) -> AppConfigEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        UploadZipAndFileManagerSettingsCard(
            configState = configState,
            onUpdateConfig = onUpdateConfig,
            includeAboutToggles = true
        )
        TurboDownloadSettingsSection(
            configState = configState,
            onUpdateConfig = onUpdateConfig
        )
        DownloadStorageSelectorCard(
            configState = configState,
            compact = false
        )
    }
}

