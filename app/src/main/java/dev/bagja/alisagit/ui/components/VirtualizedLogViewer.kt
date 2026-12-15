package dev.bagja.alisagit.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.model.DownloadRecord
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.FastLogProcessor
import dev.bagja.alisagit.util.IndexedLogDocument
import dev.bagja.alisagit.util.IndexedLogLine
import dev.bagja.alisagit.util.LogSeverity
import dev.bagja.alisagit.util.LogTxtDownloadScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

@Composable
fun VirtualizedLogViewer(
    rawLog: String,
    indexedDoc: IndexedLogDocument,
    isLoading: Boolean,
    isIndexing: Boolean = false,
    loadingLabel: String = "Mengunduh log...",
    loadingPercent: Int = 50,
    configState: AppConfigEntity,
    repoFullName: String,
    buildName: String,
    runId: Long? = null,
    jobName: String? = null,
    onExportLogTxt: (
        scope: LogTxtDownloadScope,
        onError: (String) -> Unit,
        onSuccess: (record: DownloadRecord, publicPath: String?) -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current

    var errorOnlyFilter by remember { mutableStateOf(false) }
    var errorFocusSummaryMode by remember(indexedDoc.totalLines, configState.enableErrorFirstLogSummary) {
        mutableStateOf(
            configState.enableErrorFirstLogSummary &&
                (indexedDoc.errorCount > 0 || indexedDoc.isLargeLog)
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    var wrapLines by remember { mutableStateOf(true) }
    var displayedLines by remember { mutableStateOf<List<IndexedLogLine>>(emptyList()) }
    var isFiltering by remember { mutableStateOf(false) }
    var showDownloadConfirmDialog by remember { mutableStateOf(false) }
    var isExportingTxt by remember { mutableStateOf(false) }
    var pendingSafTxtFile by remember { mutableStateOf<Pair<String, File>?>(null) }

    val listState = rememberLazyListState()
    val sharedHorizontalScroll = rememberScrollState()

    val safCreateTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val pending = pendingSafTxtFile
        pendingSafTxtFile = null
        if (uri != null && pending != null) {
            val (displayName, srcFile) = pending
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            FileInputStream(srcFile).use { inp -> inp.copyTo(out) }
                        }
                    }
                    toastController.showSuccess("$displayName berhasil disimpan ke penyimpanan HP!")
                } catch (e: Exception) {
                    toastController.showError("Gagal menyimpan file .txt: ${e.localizedMessage}")
                }
            }
        }
    }

    LaunchedEffect(indexedDoc, errorOnlyFilter, errorFocusSummaryMode, searchQuery) {
        if (indexedDoc.totalLines == 0) {
            displayedLines = emptyList()
            isFiltering = false
            return@LaunchedEffect
        }
        isFiltering = true
        displayedLines = FastLogProcessor.filterLines(
            doc = indexedDoc,
            errorOnlyFilter = errorOnlyFilter,
            errorFocusSummaryMode = errorFocusSummaryMode && configState.enableErrorFirstLogSummary,
            searchQuery = searchQuery
        )
        isFiltering = false
    }

    fun executeTxtExport(downloadScope: LogTxtDownloadScope) {
        isExportingTxt = true
        onExportLogTxt(
            downloadScope,
            { err ->
                isExportingTxt = false
                toastController.showError(err)
            },
            { record, publicPath ->
                isExportingTxt = false
                if (!publicPath.isNullOrBlank()) {
                    toastController.showSuccess("${record.fileName} disimpan ke Download/AlisaGit & Downloads Manager!")
                } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    pendingSafTxtFile = record.fileName to File(record.localPath)
                    safCreateTxtLauncher.launch(record.fileName)
                } else {
                    toastController.showSuccess("${record.fileName} tersimpan di Downloads Manager!")
                }
            }
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Search + Copy + Unduh TXT toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari error / baris...", fontSize = 11.sp) },
                singleLine = true,
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = "Bersihkan Pencarian", tint = palette.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(tokens.smallCornerRadius),
                modifier = Modifier
                    .weight(1f)
                    .testTag("log_viewer_search_input")
            )

            IconButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val copyText = if (errorOnlyFilter && displayedLines.isNotEmpty()) {
                        displayedLines.joinToString("\n") { "L${it.lineNumber}: ${it.rawText}" }
                    } else {
                        rawLog
                    }
                    clipboard.setPrimaryClip(ClipData.newPlainText("AlisaGit Log", copyText))
                    toastController.showSuccess("Log disalin ke clipboard!")
                },
                enabled = rawLog.isNotBlank(),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("log_viewer_copy_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Salin Log", tint = palette.dark)
            }

            if (configState.enableLogTxtDownload) {
                Button(
                    onClick = {
                        if (configState.confirmLogTxtTwoPart) {
                            showDownloadConfirmDialog = true
                        } else {
                            val defaultScope = if (configState.logTxtDefaultErrorOnly) {
                                LogTxtDownloadScope.ERROR_ONLY
                            } else {
                                LogTxtDownloadScope.FULL_LOG
                            }
                            executeTxtExport(defaultScope)
                        }
                    },
                    enabled = !isLoading && !isIndexing && !isExportingTxt && rawLog.isNotBlank(),
                    colors = palette.roseButtonColors(),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("download_log_txt_btn")
                ) {
                    Icon(
                        imageVector = if (isExportingTxt) Icons.Default.HourglassBottom else Icons.Default.Download,
                        contentDescription = "Unduh TXT",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isExportingTxt) "Ekspor..." else "Unduh TXT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Filter & Wrap mode chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (configState.enableErrorFirstLogSummary) {
                FilterChip(
                    selected = errorFocusSummaryMode && !errorOnlyFilter,
                    onClick = {
                        errorOnlyFilter = false
                        errorFocusSummaryMode = true
                    },
                    label = { Text("Ringkasan Error (${indexedDoc.errorFocusLines.size})", fontSize = 10.5.sp) },
                    colors = palette.filterChipColors(selectedContainer = palette.rose),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("log_mode_summary_chip")
                )
            }

            FilterChip(
                selected = errorOnlyFilter,
                onClick = {
                    errorOnlyFilter = !errorOnlyFilter
                    if (errorOnlyFilter) errorFocusSummaryMode = false
                },
                label = { Text("Error Saja (${indexedDoc.errorCount})", fontSize = 10.5.sp) },
                colors = palette.filterChipColors(selectedContainer = palette.rose),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("log_mode_errors_chip")
            )

            FilterChip(
                selected = !errorFocusSummaryMode && !errorOnlyFilter,
                onClick = {
                    errorOnlyFilter = false
                    errorFocusSummaryMode = false
                },
                label = { Text("Full Log (${indexedDoc.totalLines})", fontSize = 10.5.sp) },
                colors = palette.filterChipColors(selectedContainer = palette.rose),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("log_mode_full_chip")
            )

            FilterChip(
                selected = wrapLines,
                onClick = { wrapLines = !wrapLines },
                label = { Text("Wrap: ${if (wrapLines) "ON" else "OFF"}", fontSize = 10.5.sp) },
                colors = palette.filterChipColors(selectedContainer = palette.rose),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("log_wrap_toggle_chip")
            )
        }

        // Error-First Summary Card (shows quick jump pills + "Muat Log Lengkap" button)
        if (!isLoading && !isIndexing && configState.enableErrorFirstLogSummary && indexedDoc.totalLines > 0 && (indexedDoc.errorCount > 0 || errorFocusSummaryMode)) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(tokens.smallCornerRadius),
                color = if (indexedDoc.errorCount > 0) Color(0xFF2B171B) else palette.cardBg,
                border = BorderStroke(
                    1.dp,
                    if (indexedDoc.errorCount > 0) Color(0xFFEF4444).copy(alpha = 0.55f) else palette.border
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("error_first_summary_card")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (indexedDoc.errorCount > 0) {
                                    "⚠️ ${indexedDoc.errorCount} Error · ${indexedDoc.warningCount} Warning"
                                } else {
                                    "✓ Ringkasan Cepat (${indexedDoc.errorFocusLines.size}/${indexedDoc.totalLines} baris)"
                                },
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (indexedDoc.errorCount > 0) Color(0xFFFCA5A5) else palette.dark
                            )
                            Text(
                                text = "Total ${indexedDoc.totalLines} baris · Mode cepat anti-lag aktif",
                                fontSize = 10.sp,
                                color = if (indexedDoc.errorCount > 0) Color(0xFFFECACA).copy(alpha = 0.8f) else palette.textMuted
                            )
                        }
                        if (errorFocusSummaryMode && indexedDoc.totalLines > indexedDoc.errorFocusLines.size) {
                            val summaryCardBg = if (indexedDoc.errorCount > 0) Color(0xFF2B171B) else palette.cardBg
                            OutlinedButton(
                                onClick = {
                                    errorOnlyFilter = false
                                    errorFocusSummaryMode = false
                                },
                                colors = palette.outlinedActionColors(
                                    desiredContentColor = if (indexedDoc.errorCount > 0) Color(0xFFFCA5A5) else palette.rose,
                                    containerColor = summaryCardBg
                                ),
                                shape = RoundedCornerShape(tokens.smallCornerRadius),
                                border = palette.outlinedActionBorder(
                                    if (indexedDoc.errorCount > 0) Color(0xFFFCA5A5).copy(alpha = 0.65f) else palette.rose
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .testTag("load_full_log_btn")
                            ) {
                                Text(
                                    text = "Muat Log Lengkap (${indexedDoc.totalLines})",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (indexedDoc.errorClusters.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            indexedDoc.errorClusters.take(8).forEach { cluster ->
                                AssistChip(
                                    onClick = {
                                        val targetIdx = displayedLines.indexOfFirst { it.lineNumber >= cluster.lineNumber }
                                        if (targetIdx >= 0) {
                                            scope.launch { listState.animateScrollToItem(targetIdx) }
                                        } else {
                                            errorFocusSummaryMode = false
                                            errorOnlyFilter = false
                                        }
                                    },
                                    colors = palette.assistChipColors(
                                        desiredLabel = if (indexedDoc.errorCount > 0) Color(0xFFFCA5A5) else palette.dark,
                                        containerColor = if (indexedDoc.errorCount > 0) Color(0xFF3F1D24) else palette.cardBg
                                    ),
                                    label = {
                                        Text(
                                            text = "L${cluster.lineNumber}: ${cluster.headline.take(30)}",
                                            fontSize = 10.sp,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.testTag("error_cluster_jump_${cluster.lineNumber}")
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Main Terminal Viewport
        Surface(
            shape = RoundedCornerShape(tokens.smallCornerRadius),
            color = Color(0xFF14181F),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                isLoading || isIndexing -> {
                    Box(modifier = Modifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.Center) {
                        InlineLinearProgressBar(
                            stageLabel = if (isIndexing) "Mengindeks baris error di latar belakang..." else loadingLabel,
                            percent = if (isIndexing) 88 else loadingPercent.coerceIn(5, 95)
                        )
                    }
                }
                rawLog.isBlank() -> {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        ThinHighlightText("Belum ada log yang dimuat.", color = Color(0xFF9CA3AF))
                    }
                }
                !configState.enableFastVirtualizedLogs -> {
                    // Legacy non-virtualized fallback when user unchecks fast log mode
                    Text(
                        text = remember(displayedLines, rawLog) {
                            if (displayedLines.isNotEmpty()) displayedLines.joinToString("\n") { it.rawText } else rawLog
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = Color(0xFFF3F4F6),
                        softWrap = wrapLines,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState())
                            .let { m -> if (!wrapLines) m.horizontalScroll(sharedHorizontalScroll) else m }
                    )
                }
                isFiltering && displayedLines.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = palette.rose)
                    }
                }
                displayedLines.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        ThinHighlightText(
                            text = if (errorOnlyFilter) "Tidak ditemukan baris error eksplisit pada log ini."
                            else "Tidak ada baris log yang cocok dengan filter.",
                            color = Color(0xFF9CA3AF)
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("virtualized_log_lazy_column")
                    ) {
                        items(displayedLines, key = { it.lineNumber }) { line ->
                            val lineColor = when (line.severity) {
                                LogSeverity.ERROR -> Color(0xFFFF6B6B)
                                LogSeverity.WARNING -> Color(0xFFFBBF24)
                                LogSeverity.SUCCESS -> Color(0xFF4ADE80)
                                LogSeverity.STEP -> Color(0xFF60A5FA)
                                LogSeverity.INFO -> Color(0xFFE5E7EB)
                            }
                            val bgColor = when (line.severity) {
                                LogSeverity.ERROR -> Color(0x33EF4444)
                                LogSeverity.WARNING -> Color(0x1AF59E0B)
                                else -> Color.Transparent
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bgColor)
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = line.lineNumber.toString().padStart(4, ' '),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    lineHeight = 15.sp,
                                    color = Color(0xFF6B7280),
                                    modifier = Modifier.width(40.dp)
                                )
                                Text(
                                    text = line.rawText,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = if (line.severity == LogSeverity.ERROR) FontWeight.SemiBold else FontWeight.Normal,
                                    color = lineColor,
                                    softWrap = wrapLines,
                                    modifier = Modifier
                                        .weight(1f)
                                        .let { m -> if (!wrapLines) m.horizontalScroll(sharedHorizontalScroll) else m }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDownloadConfirmDialog) {
        val errFilename = remember(repoFullName, buildName, runId, jobName, configState) {
            FastLogProcessor.buildAutoTxtFilename(
                repoFullName = repoFullName,
                buildName = buildName,
                runId = runId,
                jobName = jobName,
                includeRepo = configState.logTxtIncludeRepoName,
                includeBuild = configState.logTxtIncludeBuildName,
                scope = LogTxtDownloadScope.ERROR_ONLY
            )
        }
        val fullFilename = remember(repoFullName, buildName, runId, jobName, configState) {
            FastLogProcessor.buildAutoTxtFilename(
                repoFullName = repoFullName,
                buildName = buildName,
                runId = runId,
                jobName = jobName,
                includeRepo = configState.logTxtIncludeRepoName,
                includeBuild = configState.logTxtIncludeBuildName,
                scope = LogTxtDownloadScope.FULL_LOG
            )
        }

        AlertDialog(
            onDismissRequest = { showDownloadConfirmDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Description, contentDescription = null, tint = palette.rose)
                    Text("Konfirmasi Unduh Log (.txt)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = palette.dark)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThinHighlightText(
                        text = "Pilih bagian log yang ingin disimpan ke file .txt (nama otomatis sesuai pengaturan Repo/Build):",
                        color = palette.textMuted
                    )

                    // Bagian 1: Error Saja (.txt)
                    Surface(
                        onClick = {
                            showDownloadConfirmDialog = false
                            executeTxtExport(LogTxtDownloadScope.ERROR_ONLY)
                        },
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        color = if (configState.logTxtDefaultErrorOnly) palette.palePink else palette.cream.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (configState.logTxtDefaultErrorOnly) 1.5.dp else 1.dp,
                            color = if (configState.logTxtDefaultErrorOnly) palette.rose else palette.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_download_error_txt_btn")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                                Text("1. Unduh Error Saja (.txt)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.dark)
                            }
                            Text(
                                text = "${indexedDoc.errorCount} error terdeteksi · ${indexedDoc.errorFocusLines.size} baris fokus + konteks",
                                fontSize = 11.sp,
                                color = palette.textMuted
                            )
                            Text(
                                text = "File: $errFilename",
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = palette.rose,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Bagian 2: Full Log (.txt)
                    Surface(
                        onClick = {
                            showDownloadConfirmDialog = false
                            executeTxtExport(LogTxtDownloadScope.FULL_LOG)
                        },
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        color = if (!configState.logTxtDefaultErrorOnly) palette.palePink else palette.cream.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (!configState.logTxtDefaultErrorOnly) 1.5.dp else 1.dp,
                            color = if (!configState.logTxtDefaultErrorOnly) palette.rose else palette.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_download_full_txt_btn")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Article, contentDescription = null, tint = palette.rose, modifier = Modifier.size(18.dp))
                                Text("2. Unduh Full Log (.txt)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.dark)
                            }
                            Text(
                                text = "Seluruh isi log lengkap (${indexedDoc.totalLines} baris)",
                                fontSize = 11.sp,
                                color = palette.textMuted
                            )
                            Text(
                                text = "File: $fullFilename",
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = palette.rose,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(
                    onClick = { showDownloadConfirmDialog = false },
                    colors = palette.outlinedActionColors(palette.dark),
                    border = palette.outlinedActionBorder(),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Batal")
                }
            },
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            containerColor = palette.opaqueModalBg(0.97f),
            modifier = Modifier.testTag("log_txt_download_confirm_dialog")
        )
    }
}
