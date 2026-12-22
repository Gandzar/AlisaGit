package dev.bagja.alisagit.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.bagja.alisagit.data.model.AccountEntity
import dev.bagja.alisagit.data.model.UserProfile
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.OAuthHelper
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    repository: GitHubRepository,
    currentUser: UserProfile?,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigate(Screen.Dashboard) }

    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current

    var tokenInput by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }

    // Saved accounts from database
    val savedAccounts by repository.dbHelper.savedAccounts.collectAsState()
    var accountToRemove by remember { mutableStateOf<AccountEntity?>(null) }
    var accountToSwitch by remember { mutableStateOf<AccountEntity?>(null) }
    var showDisconnectConfirm by remember { mutableStateOf(false) }

    // OAuth configuration states
    var clientIdInput by remember { mutableStateOf(repository.dbHelper.configState.value.clientId) }
    var clientSecretInput by remember { mutableStateOf(repository.dbHelper.configState.value.clientSecret) }
    var sessionPasswordInput by remember { mutableStateOf(repository.dbHelper.configState.value.sessionPassword) }
    var showClientSecret by remember { mutableStateOf(false) }
    var showSessionPassword by remember { mutableStateOf(false) }
    var isOAuthSettingsExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .verticalScroll(scrollState)
            .imePadding()
            .padding(
                start = if (tokens.isCompact) 14.dp else 20.dp,
                end = if (tokens.isCompact) 14.dp else 20.dp,
                top = if (tokens.isCompact) 14.dp else 20.dp,
                bottom = 88.dp
            )
            .testTag("login_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Back to dashboard button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onNavigate(Screen.Dashboard) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("login_back_dashboard_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali ke Dashboard",
                    tint = palette.dark
                )
            }
            Text(
                text = "Kembali ke Dashboard",
                fontSize = 12.sp,
                color = palette.textMuted
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Main Login Card
        Surface(
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.dp, palette.border),
            color = palette.cardBg,
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_card")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.dark),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "⚡",
                        fontSize = 26.sp,
                        color = palette.cream
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "ALISAGIT · BY KRUZENLAB - GANDZAR DEVELOPER",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.rose,
                    letterSpacing = 1.4.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Akses Langsung GitHub",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    textAlign = TextAlign.Center,
                    color = palette.dark
                )

                Spacer(modifier = Modifier.height(4.dp))

                ThinHighlightText(
                    text = "Otentikasi multi-akun, OAuth 2.0 Chrome Redirect, atau GitHub PAT.",
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Active Account Banner
                if (currentUser != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.palePink,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Akun Aktif: @${currentUser.login}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = palette.dark
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onNavigate(Screen.Dashboard) },
                                    colors = palette.primaryButtonColors(),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("open_dashboard_from_login")
                                ) {
                                    Text("Buka Dashboard", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = { showDisconnectConfirm = true },
                                    border = palette.outlinedActionBorder(palette.border),
                                    colors = palette.outlinedActionColors(desiredContentColor = palette.rose),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("login_disconnect_btn")
                                ) {
                                    Text("Putuskan", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // Saved Accounts Quick Switch Section
                if (savedAccounts.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.palePink.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Akun Tersimpan (${savedAccounts.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.dark
                            )
                            ThinHighlightText("1-Klik switch")
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        savedAccounts.forEach { acc ->
                            val isCurrent = acc.login == currentUser?.login
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) else palette.cardBg,
                                border = BorderStroke(0.5.dp, palette.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!acc.avatarUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = acc.avatarUrl,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Icon(Icons.Default.AccountCircle, null, modifier = Modifier.size(24.dp), tint = palette.rose)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = "@${acc.login}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        ThinHighlightText(text = if (acc.isOAuth) "OAuth login" else "PAT token")
                                    }

                                    if (!isCurrent) {
                                        Button(
                                            onClick = { accountToSwitch = acc },
                                            colors = palette.primaryButtonColors(),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            modifier = Modifier.heightIn(min = 34.dp)
                                        ) {
                                            Text("Switch", fontSize = 10.sp)
                                        }
                                    } else {
                                        ThinHighlightBadge("Aktif")
                                    }

                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = { accountToRemove = acc },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Hapus akun", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // PRIMARY BUTTON: Chrome GitHub Redirect Login
                Button(
                    onClick = {
                        val activeClientId = OAuthHelper.getClientId(context)
                        val launched = OAuthHelper.launchChromeOAuth(context, activeClientId)
                        if (launched) {
                            toastController.showProgress("Membuka otorisasi GitHub di Chrome...", 30)
                        } else {
                            toastController.showError("Gagal membuka Chrome.")
                        }
                    },
                    colors = palette.primaryButtonColors(),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("chrome_github_login_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = palette.readableInk(palette.accent, containerColor = palette.dark)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Masuk via Chrome (GitHub Redirect)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        OAuthHelper.openChromeForTokenCreation(context)
                        toastController.showInfo("Membuka halaman token GitHub di Chrome...")
                    },
                    shape = RoundedCornerShape(22.dp),
                    border = palette.outlinedActionBorder(palette.border),
                    colors = palette.outlinedActionColors(
                        desiredContentColor = palette.dark,
                        containerColor = palette.cardBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_chrome_token_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.VpnKey,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = palette.readableInk(palette.rose, containerColor = palette.cardBg)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Buat Token GitHub di Chrome (1-Klik)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = palette.border)
                    Text(
                        text = "ATAU TEMPEL TOKEN (PAT)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = palette.border)
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text("GitHub Token (PAT)", fontSize = 12.sp) },
                    placeholder = { Text("ghp_... atau github_pat_...", fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showToken = !showToken },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_token_visibility_btn")
                        ) {
                            Icon(
                                imageVector = if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showToken) "Sembunyikan Token" else "Tampilkan Token",
                                tint = palette.textMuted
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.rose,
                        unfocusedBorderColor = palette.border,
                        focusedLabelColor = palette.rose
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("github_token_input")
                )

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.palePink.copy(alpha = 0.7f),
                    border = BorderStroke(0.5.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = palette.rose,
                            modifier = Modifier.size(14.dp).padding(top = 1.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        ThinHighlightText(
                            text = "Tips >1.000 File: Disarankan Classic PAT (ghp_..., No Expiration) dengan scope 'repo' & 'workflow' agar sesi tidak putus HTTP 401 di tengah push.",
                            fontSize = 10.sp,
                            color = palette.dark
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        if (tokenInput.isBlank()) {
                            toastController.showError("Masukkan token GitHub Anda!")
                            return@Button
                        }
                        isLoading = true
                        toastController.showProgress("Memverifikasi token GitHub...", 45)
                        scope.launch {
                            repository.loginWithToken(tokenInput).fold(
                                onSuccess = { profile ->
                                    isLoading = false
                                    toastController.showSuccess("Selamat datang @${profile.login}!")
                                    tokenInput = ""
                                    onNavigate(Screen.Dashboard)
                                },
                                onFailure = { error ->
                                    isLoading = false
                                    toastController.showError("Gagal verifikasi: ${error.localizedMessage}")
                                }
                            )
                        }
                    },
                    enabled = !isLoading && tokenInput.isNotBlank(),
                    colors = palette.primaryButtonColors(),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("connect_github_btn")
                ) {
                    if (isLoading) {
                        Text("Memverifikasi Token (45%)...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Text("Verifikasi & Simpan Akun", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Expandable OAuth & Session Config with Fallback & Eye Toggles
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.palePink.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { isOAuthSettingsExpanded = !isOAuthSettingsExpanded },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = palette.rose, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "OAuth & Session Settings (Fallback Bawaan)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.dark
                                )
                            }
                            Icon(
                                imageVector = if (isOAuthSettingsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = palette.rose,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (isOAuthSettingsExpanded) {
                            Spacer(modifier = Modifier.height(10.dp))

                            ThinHighlightText(
                                text = "Petunjuk: Jika kolom berikut dikosongkan, aplikasi otomatis menggunakan kredensial fallback default tanpa error."
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            OutlinedTextField(
                                value = clientIdInput,
                                onValueChange = { clientIdInput = it },
                                label = { Text("Client ID (Opsional)", fontSize = 11.sp) },
                                placeholder = { Text(OAuthHelper.FALLBACK_CLIENT_ID, fontSize = 11.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            OutlinedTextField(
                                value = clientSecretInput,
                                onValueChange = { clientSecretInput = it },
                                label = { Text("Client Secret (Opsional)", fontSize = 11.sp) },
                                placeholder = { Text(OAuthHelper.FALLBACK_CLIENT_SECRET, fontSize = 10.sp) },
                                singleLine = true,
                                visualTransformation = if (showClientSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showClientSecret = !showClientSecret },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("toggle_login_client_secret_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (showClientSecret) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showClientSecret) "Sembunyikan Client Secret" else "Tampilkan Client Secret",
                                            tint = palette.textMuted
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            OutlinedTextField(
                                value = sessionPasswordInput,
                                onValueChange = { sessionPasswordInput = it },
                                label = { Text("Session Password (Min 32 Char)", fontSize = 11.sp) },
                                placeholder = { Text(OAuthHelper.FALLBACK_SESSION_PASSWORD, fontSize = 10.sp) },
                                singleLine = true,
                                visualTransformation = if (showSessionPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showSessionPassword = !showSessionPassword },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("toggle_login_session_password_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (showSessionPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showSessionPassword) "Sembunyikan Session Password" else "Tampilkan Session Password",
                                            tint = palette.textMuted
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            ThinHighlightText(
                                text = "Status Fallback: ${if (clientIdInput.isBlank()) "Default aktif (${OAuthHelper.FALLBACK_CLIENT_ID})" else "Kustom aktif"}"
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Button(
                                onClick = {
                                    scope.launch {
                                        val cur = repository.dbHelper.configState.value
                                        repository.dbHelper.saveConfig(
                                            cur.copy(
                                                clientId = clientIdInput.trim(),
                                                clientSecret = clientSecretInput.trim(),
                                                sessionPassword = sessionPasswordInput.trim().ifEmpty { OAuthHelper.FALLBACK_SESSION_PASSWORD }
                                            )
                                        )
                                        OAuthHelper.saveOAuthCredentials(
                                            context,
                                            clientIdInput,
                                            clientSecretInput,
                                            sessionPasswordInput.ifEmpty { OAuthHelper.FALLBACK_SESSION_PASSWORD }
                                        )
                                        toastController.showSuccess("Konfigurasi OAuth & Sesi tersimpan!")
                                    }
                                },
                                colors = palette.primaryButtonColors(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Simpan Konfigurasi Sesi", fontSize = 11.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        repository.enableDemoMode()
                        toastController.showSuccess("Masuk ke Mode Demo Workspace AlisaGit")
                        onNavigate(Screen.Dashboard)
                    },
                    shape = RoundedCornerShape(18.dp),
                    border = palette.outlinedActionBorder(palette.border),
                    colors = palette.outlinedActionColors(
                        desiredContentColor = palette.dark,
                        containerColor = palette.palePink
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("demo_mode_btn")
                ) {
                    Text(
                        text = "⚡ Masuk Mode Demo Workspace (Tanpa Akun)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        AttributionFooter()
    }

    // Modal: Explicit Confirmation Before Logout / Disconnect
    if (showDisconnectConfirm) {
        UniversalConfirmDialog(
            title = "Putuskan Sesi GitHub?",
            message = "Anda akan keluar dari akun @${currentUser?.login ?: "user"}. Token sesi aktif akan dihapus dari memori aplikasi.",
            confirmText = "Ya, Putuskan",
            cancelText = "Batal",
            isDestructive = true,
            onConfirm = {
                repository.logout()
                toastController.showSuccess("Sesi akun diputuskan")
            },
            onDismiss = { showDisconnectConfirm = false }
        )
    }

    // Modal: Confirmation for Switching Account
    if (accountToSwitch != null) {
        val target = accountToSwitch!!
        UniversalConfirmDialog(
            title = "Beralih Akun",
            message = "Apakah Anda ingin mengganti sesi aktif ke @${target.login}?",
            confirmText = "Beralih",
            onConfirm = {
                scope.launch {
                    toastController.showProgress("Beralih ke @${target.login}...", 50)
                    repository.switchAccount(target).fold(
                        onSuccess = {
                            toastController.showSuccess("Beralih ke @${it.login}")
                            onNavigate(Screen.Dashboard)
                        },
                        onFailure = { err ->
                            toastController.showError("Gagal beralih: ${err.localizedMessage}")
                        }
                    )
                }
            },
            onDismiss = { accountToSwitch = null }
        )
    }

    // Modal: Confirmation for Removing Account
    if (accountToRemove != null) {
        val target = accountToRemove!!
        UniversalConfirmDialog(
            title = "Hapus Akun Tersimpan",
            message = "Hapus token akun @${target.login} dari penyimpanan lokal perangkat?",
            confirmText = "Hapus",
            isDestructive = true,
            onConfirm = {
                scope.launch {
                    repository.removeAccount(target.login)
                    toastController.showSuccess("Akun @${target.login} dihapus dari daftar tersimpan")
                }
            },
            onDismiss = { accountToRemove = null }
        )
    }
}
