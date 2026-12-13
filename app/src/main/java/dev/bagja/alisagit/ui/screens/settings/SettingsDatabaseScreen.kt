package dev.bagja.alisagit.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppDatabaseHelper
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.ui.theme.LocalKruzenUiTokens
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsDatabaseScreen(
    repository: GitHubRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current

    val commitHistory by repository.dbHelper.commitHistory.collectAsState()
    val networkLogs by repository.dbHelper.recentLogs.collectAsState()
    val downloads by repository.dbHelper.downloads.collectAsState()
    val stagedFiles by repository.dbHelper.stagedFiles.collectAsState()
    val savedAccounts by repository.dbHelper.savedAccounts.collectAsState()
    val repoWebhooks by repository.dbHelper.repoWebhooks.collectAsState()

    var showResetDbConfirmDialog by remember { mutableStateOf(false) }
    var showClearCacheConfirmDialog by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = repository.dbHelper.exportConfigBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Tidak bisa menulis ke lokasi tujuan")
                }.fold(
                    onSuccess = { toastController.showSuccess("Backup konfigurasi (.json) berhasil diekspor!") },
                    onFailure = { err -> toastController.showError("Gagal mengekspor backup: ${err.localizedMessage}") }
                )
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readRes = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { inp ->
                        inp.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Gagal membaca berkas")
                }
                readRes.fold(
                    onSuccess = { jsonText ->
                        repository.dbHelper.importConfigBackupJson(jsonText).fold(
                            onSuccess = { payload ->
                                toastController.showSuccess(
                                    "Konfigurasi dipulihkan! Tema: ${payload.themeSettings.themeMode.name}, Webhook: ${payload.webhooks.size}"
                                )
                            },
                            onFailure = { err ->
                                toastController.showError("File backup tidak valid: ${err.localizedMessage}")
                            }
                        )
                    },
                    onFailure = { err ->
                        toastController.showError("Gagal membuka berkas JSON: ${err.localizedMessage}")
                    }
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .testTag("settings_database_screen")
    ) {
        SettingsSubPageHeader(
            title = "Database SQLite Backend",
            subtitle = "Status tabel, backup/restore konfigurasi & pembersihan cache",
            onBack = onBack,
            trailingContent = {
                RefreshIconButton(
                    isRefreshing = false,
                    iconSize = 18.dp,
                    contentDescription = "Refresh Database",
                    onClick = {
                        repository.dbHelper.refreshAllSynchronously()
                        toastController.showSuccess("Tabel SQLite dimuat ulang")
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (tokens.isCompact) 14.dp else 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. SQLite Storage Status
            SettingsSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Storage, contentDescription = null, tint = palette.rose, modifier = Modifier.size(20.dp))
                    Text("Status Penyimpanan Lokal", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = palette.dark)
                }
                SettingsInfoRow("Engine SQLite", "${AppDatabaseHelper.DATABASE_NAME} (v${AppDatabaseHelper.DATABASE_VERSION})", palette)
                SettingsInfoRow("Akun Tersimpan", "${savedAccounts.size} akun", palette)
                SettingsInfoRow("Riwayat Commit", "${commitHistory.size} rekaman", palette)
                SettingsInfoRow("Log Jaringan", "${networkLogs.size} log", palette)
                SettingsInfoRow("Antrean / Staging File", "${stagedFiles.size} file", palette)
                SettingsInfoRow("Unduhan Tercatat", "${downloads.size} file", palette)
                SettingsInfoRow("Webhook Vercel", "${repoWebhooks.size} repo", palette)

                HorizontalDivider(color = palette.border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showClearCacheConfirmDialog = true },
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("clear_cache_db_btn")
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.rose)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bersihkan Cache", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                    }

                    Button(
                        onClick = { showResetDbConfirmDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.error.copy(alpha = 0.16f),
                            contentColor = palette.error
                        ),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("reset_db_btn")
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Database", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 2. Backup & Restore Konfigurasi (.json)
            SettingsSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.SettingsBackupRestore, contentDescription = null, tint = palette.rose, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Backup & Restore Konfigurasi (.json)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = palette.dark
                    )
                }
                ThinHighlightText(
                    text = "Ekspor atau pulihkan tema UI, 10 sakelar fitur, default branch, dan webhook Vercel (tanpa menyertakan token akun).",
                    color = palette.textMuted
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                            exportBackupLauncher.launch("alisagit_config_backup_$stamp.json")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.rose, contentColor = palette.cream),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("export_config_backup_btn")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export (.json)", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        border = BorderStroke(1.dp, palette.border),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("import_config_backup_btn")
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.rose)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore (.json)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.rose, maxLines = 1)
                    }
                }
            }

            // 3. Riwayat Commit
            SettingsSectionCard {
                Text(
                    text = "Riwayat Commit Lokal (${commitHistory.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = palette.dark
                )
                ThinHighlightText("Tersimpan di tabel commit_history SQLite", color = palette.textMuted)

                if (commitHistory.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Belum ada catatan commit yang tersimpan di database.",
                            fontSize = 12.sp,
                            color = palette.textMuted
                        )
                    }
                } else {
                    val sdf = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        commitHistory.forEach { commit ->
                            Surface(
                                shape = RoundedCornerShape(tokens.smallCornerRadius),
                                border = BorderStroke(1.dp, palette.border),
                                color = palette.palePink,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${commit.owner}/${commit.repoName}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = palette.dark
                                        )
                                        Text(
                                            text = sdf.format(Date(commit.timestamp)),
                                            fontSize = 10.sp,
                                            color = palette.textMuted
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = commit.commitMessage,
                                        fontSize = 12.sp,
                                        color = palette.dark
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ThinHighlightBadge("SHA: ${commit.commitSha.take(8)}")
                                        ThinHighlightText(
                                            "Branch: ${commit.branch} · ${commit.fileCount} file",
                                            color = palette.textMuted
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

    if (showClearCacheConfirmDialog) {
        UniversalConfirmDialog(
            title = "Bersihkan Cache Staging & Log?",
            message = "File sementara di workspace staging upload dan log jaringan akan dibersihkan tanpa menghapus akun atau pengaturan.",
            confirmText = "Bersihkan",
            cancelText = "Batal",
            isDestructive = true,
            onConfirm = {
                scope.launch {
                    repository.dbHelper.clearStagedWorkspaceFiles()
                    repository.dbHelper.clearLogs()
                    toastController.showSuccess("Cache staging & log jaringan berhasil dibersihkan!")
                }
            },
            onDismiss = { showClearCacheConfirmDialog = false }
        )
    }

    if (showResetDbConfirmDialog) {
        UniversalConfirmDialog(
            title = "Reset Database Backend?",
            message = "Semua riwayat commit lokal, log jaringan, dan kustomisasi akan dikembalikan ke nilai default pabrik.",
            confirmText = "Reset Sekarang",
            cancelText = "Batal",
            isDestructive = true,
            onConfirm = {
                scope.launch {
                    repository.dbHelper.resetDatabase()
                    toastController.showSuccess("Database berhasil di-reset ke nilai default!")
                }
            },
            onDismiss = { showResetDbConfirmDialog = false }
        )
    }
}
