package dev.bagja.alisagit.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.NetworkLogRecord
import dev.bagja.alisagit.data.repository.GitHubRepository
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.HttpErrorAdvisor
import dev.bagja.alisagit.util.NetworkLogDescriber
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsNetworkLogsScreen(
    repository: GitHubRepository,
    onNavigate: (Screen) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current

    val configState by repository.dbHelper.configState.collectAsState()
    val networkLogs by repository.dbHelper.recentLogs.collectAsState()
    val latestHttpError by repository.dbHelper.latestHttpError.collectAsState()

    var netSearchQuery by remember { mutableStateOf("") }
    var netStatusFilter by remember { mutableStateOf("ALL") }
    var netMethodFilter by remember { mutableStateOf("ALL") }
    var isTestingPing by remember { mutableStateOf(false) }
    var selectedLogForAdvice by remember { mutableStateOf<NetworkLogRecord?>(null) }

    val filteredNetworkLogs = remember(networkLogs, netSearchQuery, netStatusFilter, netMethodFilter) {
        val q = netSearchQuery.trim()
        networkLogs.filter { log ->
            val matchesStatus = when (netStatusFilter) {
                "SUCCESS" -> log.statusCode in 200..299
                "ERROR" -> log.statusCode >= 400
                "TIMEOUT" -> log.statusCode == 0
                else -> true
            }
            val matchesMethod = netMethodFilter == "ALL" || log.method.equals(netMethodFilter, ignoreCase = true)
            val actionDesc = log.actionSummary.ifBlank { NetworkLogDescriber.describeAction(log.method, log.url) }
            val statusMeaning = NetworkLogDescriber.httpStatusMeaning(log.statusCode)
            val matchesQuery = q.isEmpty() ||
                log.url.contains(q, ignoreCase = true) ||
                log.method.contains(q, ignoreCase = true) ||
                log.summary.contains(q, ignoreCase = true) ||
                actionDesc.contains(q, ignoreCase = true) ||
                log.rawApiMessage.contains(q, ignoreCase = true) ||
                statusMeaning.contains(q, ignoreCase = true) ||
                log.statusCode.toString().contains(q)
            matchesStatus && matchesMethod && matchesQuery
        }
    }

    val methodOptions = remember(networkLogs) {
        listOf("ALL") + networkLogs.map { it.method }.distinct().sorted()
    }
    val sdf = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .testTag("settings_network_logs_screen")
    ) {
        SettingsSubPageHeader(
            title = "Log Jaringan & API (${networkLogs.size})",
            subtitle = "Inspeksi request/response GitHub REST API & Advisor real-time",
            onBack = onBack,
            trailingContent = {
                RefreshIconButton(
                    isRefreshing = isTestingPing,
                    iconSize = 18.dp,
                    contentDescription = "Refresh Log Jaringan",
                    onClick = {
                        repository.dbHelper.refreshAllSynchronously()
                        toastController.showSuccess("Log jaringan dimuat ulang")
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                TextButton(
                    onClick = {
                        scope.launch {
                            isTestingPing = true
                            toastController.showProgress("Menguji koneksi ke GitHub API...", 45)
                            repository.getRepositories()
                            isTestingPing = false
                            toastController.showSuccess("Ping selesai!")
                        }
                    },
                    enabled = !isTestingPing,
                    colors = palette.textActionColors(palette.rose),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Ping", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = {
                        scope.launch {
                            repository.dbHelper.clearLogs()
                            toastController.showSuccess("Log dibersihkan")
                        }
                    },
                    colors = palette.textActionColors(palette.textMuted),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clear_network_logs_btn")
                ) {
                    Text("Bersihkan", fontSize = 12.sp)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = if (tokens.isCompact) 14.dp else 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (configState.enableLogErrorAdvisor &&
                latestHttpError != null &&
                !(configState.enableFloatingToastEngine && configState.enableHttpErrorFloatingToast)
            ) {
                item(key = "error_advisor_banner") {
                    val errLog = latestHttpError!!
                    val advice = remember(errLog) { HttpErrorAdvisor.explain(errLog) }
                    Surface(
                        shape = RoundedCornerShape(tokens.cardCornerRadius),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(advice.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                                IconButton(
                                    onClick = { repository.dbHelper.dismissLatestHttpError() },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Tutup Banner", modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(advice.solution, fontSize = 12.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                            val targetScreen = routeToScreen(advice.quickActionRoute)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!advice.quickActionLabel.isNullOrBlank() && targetScreen != null) {
                                    Button(
                                        onClick = {
                                            repository.dbHelper.dismissLatestHttpError()
                                            onNavigate(targetScreen)
                                        },
                                        colors = palette.errorButtonColors(),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.heightIn(min = 40.dp)
                                    ) {
                                        Text(advice.quickActionLabel, fontSize = 11.sp, maxLines = 1)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { selectedLogForAdvice = errLog },
                                    colors = palette.outlinedActionColors(
                                        desiredContentColor = MaterialTheme.colorScheme.onErrorContainer,
                                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                                    ),
                                    border = palette.outlinedActionBorder(MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Text("Detail (i)", fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "filter_controls") {
                SettingsSectionCard {
                    SearchableDropdownField(
                        title = "Filter Method HTTP",
                        items = methodOptions,
                        selectedItem = netMethodFilter,
                        selectedDisplayText = if (netMethodFilter == "ALL") "Semua Method HTTP (${networkLogs.size})" else "Method: $netMethodFilter",
                        itemLabel = { method -> if (method == "ALL") "Semua Method HTTP" else method },
                        leadingIcon = Icons.Default.FilterList,
                        searchPlaceholder = "🔍 Cari method HTTP...",
                        onSelect = { netMethodFilter = it },
                        modifier = Modifier.fillMaxWidth(),
                        testTagName = "network_log_method_dropdown"
                    )

                    ListSearchAndFilterBar(
                        searchQuery = netSearchQuery,
                        onSearchQueryChange = { netSearchQuery = it },
                        searchPlaceholder = "🔍 Cari endpoint, aksi, status, atau pesan error...",
                        filterOptions = listOf(
                            "ALL" to "Semua",
                            "SUCCESS" to "2xx Sukses",
                            "ERROR" to "Error 4xx/5xx",
                            "TIMEOUT" to "Timeout / 0"
                        ),
                        selectedFilterKey = netStatusFilter,
                        onSelectFilterKey = { netStatusFilter = it },
                        searchTestTag = "network_log_search_input"
                    )
                }
            }

            if (filteredNetworkLogs.isEmpty()) {
                item(key = "empty_logs") {
                    SettingsSectionCard {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (networkLogs.isEmpty()) "Belum ada log panggilan jaringan." else "Tidak ada log jaringan yang cocok dengan filter.",
                                fontSize = 13.sp,
                                color = palette.textMuted
                            )
                        }
                    }
                }
            } else {
                items(filteredNetworkLogs, key = { "${it.id}_${it.timestamp}_${it.url}" }) { log ->
                    val isSuccess = log.statusCode in 200..299
                    val actionDesc = log.actionSummary.ifBlank {
                        NetworkLogDescriber.describeAction(log.method, log.url)
                    }
                    val statusMeaning = NetworkLogDescriber.httpStatusMeaning(log.statusCode)

                    Surface(
                        shape = RoundedCornerShape(tokens.cardCornerRadius),
                        color = if (isSuccess) palette.cardBg else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                        border = BorderStroke(
                            1.dp,
                            if (isSuccess) palette.border else MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            val methodBadgeBg = if (isSuccess) palette.rose else MaterialTheme.colorScheme.error
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = methodBadgeBg,
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Text(
                                    text = log.method,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.contrastOn(methodBadgeBg),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = log.url,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.dark,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = actionDesc,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.rose
                                )
                                ThinHighlightText(
                                    text = "$statusMeaning · ${log.durationMs}ms · ${sdf.format(Date(log.timestamp))}",
                                    fontSize = 10.sp,
                                    color = if (isSuccess) palette.textMuted else palette.error
                                )
                                if (!isSuccess && log.rawApiMessage.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 2.dp)
                                    ) {
                                        Text(
                                            text = "GitHub JSON: \"${log.rawApiMessage}\"",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${log.statusCode}",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (isSuccess) palette.success else palette.error
                                )
                                if (configState.enableLogErrorAdvisor) {
                                    IconButton(
                                        onClick = { selectedLogForAdvice = log },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = "Penjelasan Status HTTP",
                                            tint = if (isSuccess) palette.rose else palette.error,
                                            modifier = Modifier.size(18.dp)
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

    if (selectedLogForAdvice != null) {
        val logItem = selectedLogForAdvice!!
        val advice = remember(logItem) { HttpErrorAdvisor.explain(logItem) }
        AlertDialog(
            onDismissRequest = { selectedLogForAdvice = null },
            title = {
                Text(advice.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = palette.dark)
            },
            text = {
                val actionDesc = logItem.actionSummary.ifBlank {
                    NetworkLogDescriber.describeAction(logItem.method, logItem.url)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${logItem.method} ${logItem.url}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = palette.rose)
                    Text("Aksi Endpoint:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.dark)
                    Text(actionDesc, fontSize = 12.sp, color = palette.textDark)
                    if (logItem.rawApiMessage.isNotBlank()) {
                        Text("Pesan Asli JSON GitHub:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.error)
                        Surface(
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = logItem.rawApiMessage,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    Text("Arti Status HTTP:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.dark)
                    Text(advice.meaning, fontSize = 12.sp, color = palette.textDark)
                    Text("Kemungkinan Penyebab:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.dark)
                    Text(advice.cause, fontSize = 12.sp, color = palette.textDark)
                    Text("Solusi yang Disarankan:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.dark)
                    Surface(
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        color = palette.palePink,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(advice.solution, fontSize = 12.sp, color = palette.dark, modifier = Modifier.padding(10.dp))
                    }
                }
            },
            confirmButton = {
                val targetScreen = routeToScreen(advice.quickActionRoute)
                if (!advice.quickActionLabel.isNullOrBlank() && targetScreen != null) {
                    Button(
                        onClick = {
                            selectedLogForAdvice = null
                            onNavigate(targetScreen)
                        },
                        colors = palette.roseButtonColors()
                    ) {
                        Text(advice.quickActionLabel)
                    }
                } else {
                    Button(
                        onClick = { selectedLogForAdvice = null },
                        colors = palette.roseButtonColors()
                    ) {
                        Text("Mengerti")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { selectedLogForAdvice = null },
                    colors = palette.textActionColors(palette.rose)
                ) {
                    Text("Tutup")
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = palette.opaqueModalBg(0.97f)
        )
    }
}
