package dev.bagja.alisagit.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.OAuthHelper
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.launch

@Composable
fun SettingsCredentialsScreen(
    repository: GitHubRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    appViewModel: AppStateViewModel? = null
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current

    val configState by repository.dbHelper.configState.collectAsState()
    val repoWebhooks by repository.dbHelper.repoWebhooks.collectAsState()
    val activeGlobalRepo by (appViewModel?.activeGlobalRepo?.collectAsState() ?: remember { mutableStateOf(null) })
    val isGlobalRefreshingRepos by (appViewModel?.isRefreshingRepos?.collectAsState() ?: remember { mutableStateOf(false) })

    var clientId by remember(configState.clientId) { mutableStateOf(configState.clientId) }
    var clientSecret by remember(configState.clientSecret) { mutableStateOf(configState.clientSecret) }
    var sessionPassword by remember(configState.sessionPassword) { mutableStateOf(configState.sessionPassword) }
    var apiUrl by remember(configState.githubApiUrl) { mutableStateOf(configState.githubApiUrl) }
    var defaultBranch by remember(configState.defaultBranch) { mutableStateOf(configState.defaultBranch) }
    var autoReadme by remember(configState.autoReadme) { mutableStateOf(configState.autoReadme) }
    var autoLicense by remember(configState.autoLicense) { mutableStateOf(configState.autoLicense) }
    var autoGitignore by remember(configState.autoGitignore) { mutableStateOf(configState.autoGitignore) }

    var showSessionPassword by remember { mutableStateOf(false) }
    var showClientSecret by remember { mutableStateOf(false) }
    var showSaveConfigConfirmDialog by remember { mutableStateOf(false) }

    fun updateConfigImmediate(transform: (AppConfigEntity) -> AppConfigEntity) {
        scope.launch {
            val updated = transform(repository.dbHelper.configState.value)
            repository.dbHelper.saveConfig(updated)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .testTag("settings_credentials_screen")
    ) {
        SettingsSubPageHeader(
            title = "Kustomisasi Kredensial & Sesi",
            subtitle = "OAuth Client ID/Secret, Session Password, Default Branch & Safety Toggles",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (tokens.isCompact) 14.dp else 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Credentials & Session Card
            SettingsSectionCard {
                Text(
                    text = "Kredensial OAuth & Sesi Backend",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = palette.dark
                )
                ThinHighlightText(
                    text = "Tersedia nilai fallback otomatis jika kolom dikosongkan. Gunakan ikon mata untuk menampilkan/menyembunyikan secret.",
                    color = palette.textMuted
                )

                OutlinedTextField(
                    value = sessionPassword,
                    onValueChange = { sessionPassword = it },
                    label = { Text("SESSION_PASSWORD (Backend Secret)") },
                    singleLine = true,
                    visualTransformation = if (showSessionPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(12.dp),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showSessionPassword = !showSessionPassword },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("toggle_session_password_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showSessionPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showSessionPassword) "Sembunyikan Session Password" else "Tampilkan Session Password",
                                    tint = palette.rose
                                )
                            }
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Session Password", sessionPassword))
                                    toastController.showSuccess("Password sesi disalin!")
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Salin", tint = palette.rose, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("config_session_password_input")
                )

                val len = sessionPassword.length
                val isValidLen = len >= 32
                ThinHighlightText(
                    text = if (isValidLen) "✓ Panjang: $len karakter (Memenuhi syarat >= 32 char)"
                    else "⚠️ Panjang: $len karakter (Disarankan minimal 32 karakter)",
                    color = if (isValidLen) palette.success else MaterialTheme.colorScheme.error
                )

                OutlinedTextField(
                    value = clientId,
                    onValueChange = { clientId = it },
                    label = { Text("GitHub OAuth Client ID") },
                    placeholder = { Text(OAuthHelper.FALLBACK_CLIENT_ID) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("config_client_id_input")
                )
                ThinHighlightText(
                    text = "Fallback: ${if (clientId.isBlank()) "Aktif (${OAuthHelper.FALLBACK_CLIENT_ID})" else "Nilai kustom aktif"}",
                    color = palette.textMuted
                )

                OutlinedTextField(
                    value = clientSecret,
                    onValueChange = { clientSecret = it },
                    label = { Text("GitHub OAuth Client Secret") },
                    placeholder = { Text("Masukkan Client Secret atau kosongkan untuk fallback") },
                    singleLine = true,
                    visualTransformation = if (showClientSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showClientSecret = !showClientSecret },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_client_secret_visibility")
                        ) {
                            Icon(
                                imageVector = if (showClientSecret) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showClientSecret) "Sembunyikan Client Secret" else "Tampilkan Client Secret",
                                tint = palette.rose
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("config_client_secret_input")
                )
                ThinHighlightText(
                    text = "Fallback: ${if (clientSecret.isBlank()) "Default aktif" else "Nilai kustom aktif (${clientSecret.length} karakter)"}",
                    color = palette.textMuted
                )

                OutlinedTextField(
                    value = apiUrl,
                    onValueChange = { apiUrl = it },
                    label = { Text("GitHub API Base URL") },
                    placeholder = { Text("https://api.github.com/") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("config_api_url_input")
                )

                OutlinedTextField(
                    value = defaultBranch,
                    onValueChange = { defaultBranch = it },
                    label = { Text("Default Git Branch") },
                    placeholder = { Text("main") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Template Standar Upload", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = autoReadme,
                        onClick = { autoReadme = !autoReadme },
                        label = { Text("Auto README", fontSize = 11.sp) },
                        colors = palette.filterChipColors(selectedContainer = palette.rose),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    FilterChip(
                        selected = autoLicense.isNotEmpty(),
                        onClick = {
                            autoLicense = when (autoLicense) {
                                "MIT" -> "Apache 2.0"
                                "Apache 2.0" -> ""
                                else -> "MIT"
                            }
                        },
                        label = { Text("Licence: ${autoLicense.ifBlank { "Off" }}", fontSize = 11.sp) },
                        colors = palette.filterChipColors(selectedContainer = palette.rose),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    FilterChip(
                        selected = autoGitignore.isNotEmpty(),
                        onClick = {
                            autoGitignore = when (autoGitignore) {
                                "Node" -> "Android"
                                "Android" -> "Python"
                                "Python" -> ""
                                else -> "Node"
                            }
                        },
                        label = { Text(".gitignore: ${autoGitignore.ifBlank { "Off" }}", fontSize = 11.sp) },
                        colors = palette.filterChipColors(selectedContainer = palette.rose),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }

                SettingsSwitchRow(
                    title = "Auto-Ping Sesi GitHub (rate_limit)",
                    subtitle = "Cek keaktifan token secara diam-diam (HTTP 200 silent / alert non-blocking bila HTTP 401).",
                    checked = configState.enableAutoPingSession,
                    onCheckedChange = { enabled ->
                        updateConfigImmediate { it.copy(enableAutoPingSession = enabled) }
                    },
                    testTagName = "credentials_switch_auto_ping"
                )

                Button(
                    onClick = { showSaveConfigConfirmDialog = true },
                    colors = palette.roseButtonColors(),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("save_config_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Simpan ke Database Backend", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            // 1B. Global Repository Sync & Auto-Refresh Customization (Checkboxes)
            SettingsSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Sync, contentDescription = null, tint = palette.rose, modifier = Modifier.size(22.dp))
                    Text(
                        text = "Sinkronisasi & Auto-Refresh Repositori",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = palette.dark
                    )
                }
                ThinHighlightText(
                    text = "Kustomisasi perilaku semua pemilih repositori menggunakan checkbox di bawah ini. Tersimpan otomatis ke SQLite.",
                    color = palette.textMuted
                )

                RepoSyncQuickPanel(
                    configState = configState,
                    onUpdateConfig = { transform ->
                        if (appViewModel != null) {
                            appViewModel.updateRepoSyncPreferences(transform)
                        } else {
                            updateConfigImmediate(transform)
                        }
                    },
                    compact = false,
                    activeRepoName = activeGlobalRepo?.fullName ?: configState.lastSelectedRepoFullName.ifBlank { null },
                    onSyncNow = if (appViewModel != null) {
                        {
                            appViewModel.syncCurrentGlobalRepoAcrossAllTabs()
                            toastController.showSuccess("Repositori aktif disinkronkan ke semua tab!")
                        }
                    } else null,
                    onForceRefreshAll = if (appViewModel != null) {
                        {
                            appViewModel.refreshRepoPickerIfAllowed(force = true) { summary, err ->
                                if (err == null) {
                                    toastController.showSuccess(
                                        summary?.buildToastMessage("Daftar repositori diperbarui")
                                            ?: "Daftar repositori diperbarui"
                                    )
                                } else {
                                    toastController.showError(err)
                                }
                            }
                        }
                    } else null,
                    isRefreshing = isGlobalRefreshingRepos
                )
            }

            // 1C. Incremental Data Refresh (1-100%), Fast Logs & Auto .txt Export Customization
            AccelerationAndLogSettingsCards(
                configState = configState,
                sampleRepoFullName = activeGlobalRepo?.fullName ?: configState.lastSelectedRepoFullName.ifBlank { null },
                onUpdateConfig = { transform ->
                    if (appViewModel != null) {
                        appViewModel.updateRepoSyncPreferences(transform)
                    } else {
                        updateConfigImmediate(transform)
                    }
                }
            )

            // 1D. Quick Upload, ZIP Confirmation, Wrap to Folder, Inline File Manager & About Screen Checkboxes
            UploadAndAboutSettingsCard(
                configState = configState,
                onUpdateConfig = { transform ->
                    if (appViewModel != null) {
                        appViewModel.updateRepoSyncPreferences(transform)
                    } else {
                        updateConfigImmediate(transform)
                    }
                }
            )

            // 2. Master Feature Control Toggles (10 Safety Switches)
            SafetyTogglesSettingsCard(
                configState = configState,
                onUpdateConfig = ::updateConfigImmediate,
                includeWordWrapToggle = false
            )

            // 3. Vercel Deploy Hooks Manager (only if toggle is ON)
            if (configState.enableVercelWebhook) {
                VercelWebhookManagerCard(
                    repository = repository,
                    configState = configState,
                    repoWebhooks = repoWebhooks,
                    onUpdateConfig = { transform ->
                        if (appViewModel != null) {
                            appViewModel.updateRepoSyncPreferences(transform)
                        } else {
                            updateConfigImmediate(transform)
                        }
                    },
                    appViewModel = appViewModel
                )
            }
        }
    }

    if (showSaveConfigConfirmDialog) {
        UniversalConfirmDialog(
            title = "Simpan Konfigurasi & Kredensial?",
            message = "Perubahan pada Client ID, Secret, API Base URL, dan Session Password akan disimpan secara persisten di database SQLite.",
            confirmText = "Simpan",
            onConfirm = {
                scope.launch {
                    val newConfig = configState.copy(
                        clientId = clientId.trim(),
                        clientSecret = clientSecret.trim(),
                        sessionPassword = sessionPassword.trim().ifEmpty { OAuthHelper.FALLBACK_SESSION_PASSWORD },
                        githubApiUrl = apiUrl.trim().ifEmpty { "https://api.github.com/" },
                        defaultBranch = defaultBranch.trim().ifEmpty { "main" },
                        autoReadme = autoReadme,
                        autoLicense = autoLicense,
                        autoGitignore = autoGitignore
                    )
                    repository.dbHelper.saveConfig(newConfig)
                    OAuthHelper.saveOAuthCredentials(
                        context,
                        clientId.trim(),
                        clientSecret.trim(),
                        sessionPassword.trim().ifEmpty { OAuthHelper.FALLBACK_SESSION_PASSWORD }
                    )
                    repository.updateApiBaseUrl(newConfig.githubApiUrl)
                    toastController.showSuccess("Konfigurasi & Session Password tersimpan ke Database!")
                }
            },
            onDismiss = { showSaveConfigConfirmDialog = false }
        )
    }
}
