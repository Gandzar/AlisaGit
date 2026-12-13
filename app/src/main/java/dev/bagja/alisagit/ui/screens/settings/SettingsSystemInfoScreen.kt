package dev.bagja.alisagit.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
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
import dev.bagja.alisagit.BuildConfig
import dev.bagja.alisagit.data.database.AppDatabaseHelper
import dev.bagja.alisagit.data.model.UserProfile
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.components.AttributionFooter
import dev.bagja.alisagit.ui.components.LocalToastController
import dev.bagja.alisagit.ui.components.ThinHighlightText
import dev.bagja.alisagit.ui.components.UniversalConfirmDialog
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.ui.theme.LocalKruzenUiTokens

@Composable
fun SettingsSystemInfoScreen(
    repository: GitHubRepository,
    currentUser: UserProfile?,
    onLogoutConfirmed: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val context = LocalContext.current
    val toastController = LocalToastController.current
    val configState by repository.dbHelper.configState.collectAsState()

    var showLogoutConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .testTag("settings_system_info_screen")
    ) {
        SettingsSubPageHeader(
            title = "Info Sistem & Versi",
            subtitle = "AlisaGit · BY KRUZENLAB - GANDZAR DEVELOPER",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (tokens.isCompact) 14.dp else 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Identity Hero Card
            SettingsSectionCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        color = palette.palePink,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = palette.rose, modifier = Modifier.size(24.dp))
                        }
                    }
                    Column {
                        Text(
                            text = "AlisaGit",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.dark
                        )
                        Text(
                            text = "BY KRUZENLAB - GANDZAR DEVELOPER",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.rose,
                            letterSpacing = 0.4.sp
                        )
                    }
                }
                ThinHighlightText(
                    text = "Klien manajemen GitHub mobile dengan Atomic Batch Uploader (Git Data API v3), CRUD Files Editor, CI/CD Monitor, dan penerima Quick Upload Android.",
                    color = palette.textMuted
                )

                Surface(
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    color = palette.palePink,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = palette.rose, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = "Quick Upload AlisaGit Aktif",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.dark
                            )
                            ThinHighlightText(
                                text = "Bagikan atau 'Buka Dengan' file .zip, .apk, atau dokumen apa pun dari File Manager/Browser untuk langsung masuk ke antrean upload.",
                                color = palette.textMuted
                            )
                        }
                    }
                }
            }

            // Build & Device Diagnostics Card
            SettingsSectionCard {
                Text("Diagnostik Perangkat & Build", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = palette.dark)

                SettingsInfoRow("Aplikasi", "AlisaGit (BY KRUZENLAB - GANDZAR DEVELOPER)", palette)
                SettingsInfoRow("Package / App ID", "dev.bagja.alisagit", palette)
                SettingsInfoRow("Skema Callback OAuth", "kruzenlab://oauth-callback", palette)
                SettingsInfoRow("Versi APK", "${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})", palette)
                SettingsInfoRow("Perangkat", "${Build.MANUFACTURER} ${Build.MODEL}", palette)
                SettingsInfoRow("Versi Android", "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", palette)
                SettingsInfoRow("Database Backend", "${AppDatabaseHelper.DATABASE_NAME} (v${AppDatabaseHelper.DATABASE_VERSION})", palette)
                SettingsInfoRow("Sesi Pengguna", currentUser?.let { "@${it.login} (${it.name ?: "User"})" } ?: "Belum Terhubung", palette)
                SettingsInfoRow("Mode Demo", if (repository.isDemoMode.value) "Aktif" else "Nonaktif", palette)

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = {
                        val infoText = """
                            AlisaGit — BY KRUZENLAB - GANDZAR DEVELOPER
                            Package / App ID: dev.bagja.alisagit
                            OAuth Callback: kruzenlab://oauth-callback
                            Device: ${Build.MANUFACTURER} ${Build.MODEL}
                            OS: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})
                            Database: ${AppDatabaseHelper.DATABASE_NAME} (v${AppDatabaseHelper.DATABASE_VERSION})
                            Session Password Length: ${configState.sessionPassword.length} chars
                            Active User: ${currentUser?.login ?: "None"}
                            Attribution: Based on open-source architecture by AiraeXiyu (https://github.com/AiraeXiyu/XIYU-GITHUB-UPLOADER)
                        """.trimIndent()

                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("System Diagnostics", infoText))
                        toastController.showSuccess("Laporan diagnostik disalin ke clipboard!")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.rose, contentColor = palette.cream),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("copy_diagnostics_btn")
                ) {
                    Icon(Icons.Default.CopyAll, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Salin Laporan Diagnostik", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                if (currentUser != null) {
                    OutlinedButton(
                        onClick = { showLogoutConfirm = true },
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        border = BorderStroke(1.dp, palette.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("system_info_logout_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = palette.error, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Logout dari @${currentUser.login}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.error)
                    }
                }
            }

            AttributionFooter()
        }
    }

    if (showLogoutConfirm) {
        UniversalConfirmDialog(
            title = "Keluar dari Sesi GitHub?",
            message = "Token aktif untuk @${currentUser?.login ?: "user"} akan dihapus dari memori aplikasi. Anda yakin ingin keluar?",
            confirmText = "Ya, Logout",
            cancelText = "Batal",
            isDestructive = true,
            onConfirm = onLogoutConfirmed,
            onDismiss = { showLogoutConfirm = false }
        )
    }
}
