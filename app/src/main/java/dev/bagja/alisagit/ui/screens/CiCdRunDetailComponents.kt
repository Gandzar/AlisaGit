package dev.bagja.alisagit.ui.screens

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.bagja.alisagit.data.model.*
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.FastLogProcessor
import dev.bagja.alisagit.util.IndexedLogDocument
import dev.bagja.alisagit.util.PublicDownloadsHelper
import dev.bagja.alisagit.util.ZipExtractor
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.time.Duration
import java.time.Instant

@Composable
internal fun CiCdRunCard(
    run: WorkflowRun,
    repoFullName: String = "",
    isCancelling: Boolean = false,
    isRerunning: Boolean = false,
    onClick: () -> Unit,
    onCancel: (() -> Unit)? = null,
    onRerun: (() -> Unit)? = null,
    onMakeRelease: (() -> Unit)? = null
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val isSuccess = run.conclusion == "success"
    val isFailure = run.conclusion == "failure"
    val isCancelled = run.conclusion == "cancelled"
    val isActive = run.status == "queued" || run.status == "in_progress" || run.status == "waiting" || run.status == "pending"

    val statusLabel = when {
        isSuccess -> "Success"
        isFailure -> "Failed"
        isCancelled -> "Cancelled"
        isActive -> if (run.status == "queued") "Queued" else "In Progress"
        else -> (run.conclusion ?: run.status ?: "Completed").replaceFirstChar { it.uppercase() }
    }
    val statusColor = when {
        isSuccess -> Color(0xFF16A34A)
        isFailure -> Color(0xFFDC2626)
        isCancelled -> Color(0xFF6B7280)
        else -> Color(0xFFD97706)
    }
    val durationText = remember(run.createdAt, run.updatedAt, run.status) {
        computeIsoDuration(run.createdAt, run.updatedAt, isActive)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cicd_run_card_${run.id}")
    ) {
        Column(modifier = Modifier.padding(tokens.cardPadding)) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when {
                        isSuccess -> Icons.Default.CheckCircle
                        isFailure -> Icons.Default.Cancel
                        isCancelled -> Icons.Default.DoNotDisturbOn
                        else -> Icons.Default.HourglassBottom
                    },
                    contentDescription = statusLabel,
                    tint = statusColor,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = run.name ?: "Workflow Run #${run.id}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ThinHighlightBadge(statusLabel, badgeColor = statusColor)
                        ThinHighlightBadge(durationText)
                        ThinHighlightText("Branch: ${run.headBranch ?: "main"}", color = palette.textMuted)
                    }
                }
                Icon(Icons.Default.ChevronRight, contentDescription = "Buka Detail", tint = palette.rose)
            }

            if (onCancel != null || onRerun != null || onMakeRelease != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onCancel != null) {
                        val errColor = palette.readableInk(MaterialTheme.colorScheme.error)
                        OutlinedButton(
                            onClick = onCancel,
                            enabled = !isCancelling,
                            colors = palette.outlinedActionColors(desiredContentColor = MaterialTheme.colorScheme.error),
                            border = palette.outlinedActionBorder(MaterialTheme.colorScheme.error, enabled = !isCancelling),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("cancel_run_btn_${run.id}")
                        ) {
                            if (isCancelling) {
                                Icon(Icons.Default.HourglassBottom, contentDescription = null, tint = if (!isCancelling) errColor else LocalContentColor.current, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Membatalkan...", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.StopCircle, contentDescription = null, tint = errColor, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Cancel Workflow", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (onRerun != null) {
                        OutlinedButton(
                            onClick = onRerun,
                            enabled = !isRerunning,
                            colors = palette.outlinedActionColors(),
                            border = palette.outlinedActionBorder(enabled = !isRerunning),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("rerun_run_btn_${run.id}")
                        ) {
                            val iconTint = if (!isRerunning) palette.readableInk(palette.rose) else LocalContentColor.current
                            if (isRerunning) {
                                Icon(Icons.Default.HourglassBottom, contentDescription = null, tint = iconTint, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Memicu...", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.Replay, contentDescription = null, tint = iconTint, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Re-run", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (onMakeRelease != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        OutlinedButton(
                            onClick = onMakeRelease,
                            colors = palette.outlinedActionColors(),
                            border = palette.outlinedActionBorder(),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("make_release_from_run_${run.id}")
                        ) {
                            Icon(Icons.Default.NewReleases, contentDescription = null, tint = palette.readableInk(Color(0xFF16A34A)), modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Jadikan Release (Auto-APK)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            val runWebUrl = GitHubLinkBuilder.workflowRunUrl(repoFullName, run.id, run.htmlUrl)
            if (runWebUrl.startsWith("http")) {
                Spacer(modifier = Modifier.height(8.dp))
                CopyAndOpenUrlButtons(
                    url = runWebUrl,
                    label = "URL Build #${run.id}",
                    copyText = "Salin Link Run",
                    openText = "Buka Browser",
                    copyTestTag = "cicd_copy_run_url_${run.id}",
                    openTestTag = "cicd_open_run_url_${run.id}"
                )
            }
        }
    }
}

@Composable
internal fun QuickReleaseFromRunDialog(
    appViewModel: AppStateViewModel,
    repo: GitHubRepo,
    run: WorkflowRun,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val toastController = LocalToastController.current

    var tagName by remember(run.id) { mutableStateOf("v1.0.${(run.id % 1000).coerceAtLeast(1)}") }
    var releaseTitle by remember(run.id) { mutableStateOf("${run.name ?: "Android Build"} #${run.id}") }
    var releaseNotes by remember(run.id) {
        mutableStateOf(
            "Build otomatis dari GitHub Actions Run #${run.id}\n" +
                "Branch: ${run.headBranch ?: repo.defaultBranch}\n" +
                "Lampiran APK diekstrak otomatis dari artifak build."
        )
    }
    var isPrerelease by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }
    var progressLabel by remember { mutableStateOf("") }
    var progressPercent by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = { if (!isPublishing) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.NewReleases, contentDescription = null, tint = Color(0xFF16A34A))
                Text("Jadikan GitHub Release", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = palette.dark)
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                ThinHighlightText(
                    text = "Artifak ZIP dari Run #${run.id} pada ${repo.fullName} akan otomatis diperiksa, diekstrak .apk-nya di memori sementara, lalu diunggah ke GitHub Releases.",
                    color = palette.textMuted
                )

                OutlinedTextField(
                    value = tagName,
                    onValueChange = { tagName = it },
                    label = { Text("Tag Version (misal v1.0.5)") },
                    singleLine = true,
                    enabled = !isPublishing,
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier.fillMaxWidth().testTag("quick_release_tag_input")
                )

                OutlinedTextField(
                    value = releaseTitle,
                    onValueChange = { releaseTitle = it },
                    label = { Text("Judul Release") },
                    singleLine = true,
                    enabled = !isPublishing,
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier.fillMaxWidth().testTag("quick_release_title_input")
                )

                OutlinedTextField(
                    value = releaseNotes,
                    onValueChange = { releaseNotes = it },
                    label = { Text("Catatan Rilis / Changelog") },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !isPublishing,
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tandai sebagai Pre-release", fontSize = 12.sp, color = palette.dark)
                    Switch(checked = isPrerelease, onCheckedChange = { isPrerelease = it }, enabled = !isPublishing)
                }

                if (isPublishing) {
                    InlineLinearProgressBar(
                        stageLabel = progressLabel.ifBlank { "Memproses release..." },
                        percent = progressPercent
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (tagName.isBlank()) {
                        toastController.showError("Tag version tidak boleh kosong!")
                        return@Button
                    }
                    isPublishing = true
                    progressLabel = "Memulai proses release..."
                    progressPercent = 4
                    appViewModel.publishRunAsRelease(
                        run = run,
                        tagName = tagName,
                        releaseTitle = releaseTitle,
                        releaseNotes = releaseNotes,
                        prerelease = isPrerelease,
                        onProgress = { progressLabel = it },
                        onProgressPercent = { msg, pct ->
                            progressLabel = msg
                            progressPercent = pct
                        },
                        onError = { err ->
                            isPublishing = false
                            toastController.showError(err)
                        },
                        onSuccess = { rel, apkCount ->
                            isPublishing = false
                            onDismiss()
                            val apkNote = if (apkCount > 0) " + $apkCount file .apk dilampirkan!" else " (tanpa lampiran APK)."
                            toastController.showSuccess("Release ${rel.tagName} berhasil dipublikasikan$apkNote")
                        }
                    )
                },
                enabled = !isPublishing && tagName.isNotBlank(),
                colors = palette.primaryButtonColors(),
                modifier = Modifier.testTag("publish_quick_release_btn")
            ) {
                Text(if (isPublishing) "Publikasi ($progressPercent%)..." else "Publikasikan Release")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = { if (!isPublishing) onDismiss() },
                enabled = !isPublishing,
                colors = palette.outlinedActionColors(),
                border = palette.outlinedActionBorder(enabled = !isPublishing)
            ) {
                Text("Batal")
            }
        },
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        containerColor = palette.opaqueModalBg(0.97f)
    )
}

@Composable
internal fun CiCdRunDetailDialog(
    appViewModel: AppStateViewModel,
    owner: String,
    repoName: String,
    run: WorkflowRun,
    onOpenRunLatest: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current
    val state by appViewModel.cicdState.collectAsState()
    val configState by appViewModel.repository.dbHelper.configState.collectAsState()

    var detailTab by remember { mutableIntStateOf(0) } // 0: Jobs & Steps, 1: Error Logs, 2: Artifacts & Files
    var previewTextFile by remember { mutableStateOf<Pair<ExtractedArtifactFile, String>?>(null) }
    var pendingSafFile by remember { mutableStateOf<Pair<String, File>?>(null) } // (displayName, localFile)
    var pendingSafExtractedMeta by remember { mutableStateOf<ExtractedArtifactFile?>(null) }

    val safDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val filePair = pendingSafFile
        val extractedMeta = pendingSafExtractedMeta
        pendingSafFile = null
        pendingSafExtractedMeta = null
        if (uri != null && filePair != null) {
            val (displayName, srcFile) = filePair
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            FileInputStream(srcFile).use { inp -> inp.copyTo(out) }
                        }
                    }
                    if (extractedMeta != null) {
                        appViewModel.registerExtractedArtifactInDownloads(
                            repoFullName = "$owner/$repoName",
                            file = extractedMeta,
                            runId = run.id
                        )
                    }
                    toastController.showSuccess("$displayName berhasil disimpan ke penyimpanan HP!")
                } catch (e: Exception) {
                    toastController.showError("Gagal menyimpan berkas: ${e.localizedMessage}")
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ModalToastOverlay()
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.90f)
                .testTag("cicd_run_detail_dialog"),
            shape = RoundedCornerShape(tokens.cardCornerRadius + 4.dp),
            color = palette.opaqueModalBg(0.97f),
            border = BorderStroke(1.dp, palette.modalBorderColor()),
            shadowElevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = run.name ?: "Build Run #${run.id}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = palette.dark,
                            maxLines = 1
                        )
                        val dur = computeIsoDuration(run.createdAt, run.updatedAt, run.status != "completed")
                        ThinHighlightText(
                            text = "Run #${run.id} · ${run.headBranch ?: "main"} · Durasi: $dur · Jobs: ${state.jobs.size}",
                            color = palette.textMuted
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup", tint = palette.dark)
                    }
                }

                // Quick Run Control Bar (Cancel / Re-run / Run Latest Commit)
                val isRunActive = run.status == "queued" || run.status == "in_progress" || run.status == "waiting" || run.status == "pending"
                val isCancellingThis = state.cancellingRunId == run.id
                val isRerunningThis = state.rerunningRunId == run.id
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isRunActive) {
                        OutlinedButton(
                            onClick = {
                                appViewModel.cancelCiCdRun(
                                    runId = run.id,
                                    onError = { toastController.showError(it) },
                                    onSuccess = { toastController.showSuccess("Workflow run #${run.id} dibatalkan!") }
                                )
                            },
                            enabled = !isCancellingThis,
                            colors = palette.outlinedActionColors(desiredContentColor = MaterialTheme.colorScheme.error),
                            border = palette.outlinedActionBorder(MaterialTheme.colorScheme.error, enabled = !isCancellingThis),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp).testTag("detail_cancel_run_btn")
                        ) {
                            Icon(
                                imageVector = if (isCancellingThis) Icons.Default.HourglassBottom else Icons.Default.StopCircle,
                                contentDescription = null,
                                tint = if (!isCancellingThis) palette.readableInk(MaterialTheme.colorScheme.error) else LocalContentColor.current,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isCancellingThis) "Membatalkan..." else "Cancel Workflow",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                appViewModel.rerunCiCdRun(
                                    runId = run.id,
                                    onError = { toastController.showError(it) },
                                    onSuccess = { toastController.showSuccess("Re-run run #${run.id} dimulai!") }
                                )
                            },
                            enabled = !isRerunningThis,
                            colors = palette.outlinedActionColors(),
                            border = palette.outlinedActionBorder(enabled = !isRerunningThis),
                            shape = RoundedCornerShape(tokens.smallCornerRadius),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp).testTag("detail_rerun_run_btn")
                        ) {
                            Icon(
                                imageVector = if (isRerunningThis) Icons.Default.HourglassBottom else Icons.Default.Replay,
                                contentDescription = null,
                                tint = if (!isRerunningThis) palette.readableInk(palette.rose) else LocalContentColor.current,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isRerunningThis) "Memicu..." else "Re-run (Commit Sama)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Button(
                        onClick = onOpenRunLatest,
                        colors = palette.primaryButtonColors(),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp).testTag("detail_run_latest_btn")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.readableInk(palette.accent, containerColor = palette.dark), modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Run Commit Terbaru", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    CopyAndOpenUrlButtons(
                        url = GitHubLinkBuilder.workflowRunUrl("$owner/$repoName", run.id, run.htmlUrl),
                        label = "URL Workflow Run #${run.id}",
                        copyText = "Salin Link Run",
                        openText = "Buka Browser",
                        copyTestTag = "detail_copy_run_url_btn",
                        openTestTag = "detail_open_run_url_btn"
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Tabs inside Run Detail
                TabRow(
                    selectedTabIndex = detailTab,
                    containerColor = palette.cardBg,
                    contentColor = palette.dark
                ) {
                    Tab(
                        selected = detailTab == 0,
                        onClick = { detailTab = 0 },
                        text = { Text("Jobs (${state.jobs.size})", fontSize = 11.sp) }
                    )
                    Tab(
                        selected = detailTab == 1,
                        onClick = { detailTab = 1 },
                        text = { Text("Error Logs", fontSize = 11.sp) }
                    )
                    Tab(
                        selected = detailTab == 2,
                        onClick = { detailTab = 2 },
                        text = { Text("Artifacts (${state.artifacts.size})", fontSize = 11.sp) }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OperationProgressCard(
                    progress = state.operationProgress,
                    modifier = Modifier.padding(bottom = 8.dp),
                    testTagName = "cicd_detail_operation_progress_card"
                )

                when (detailTab) {
                    0 -> {
                        if (state.isLoadingJobs) {
                            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                InlineLinearProgressBar(
                                    stageLabel = state.operationProgress.stageLabel.ifBlank { "Mengambil daftar jobs & steps..." },
                                    percent = state.operationProgress.percent.takeIf { it > 0 } ?: 45,
                                    detailText = state.operationProgress.detailText
                                )
                            }
                        } else if (state.jobs.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                ThinHighlightText("Tidak ada rincian job ditemukan untuk run #${run.id}.", color = palette.textMuted)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(state.jobs, key = { it.id }) { job ->
                                    Surface(
                                        shape = RoundedCornerShape(tokens.cardCornerRadius),
                                        color = palette.cardBg,
                                        border = BorderStroke(1.dp, palette.border),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(job.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.dark)
                                                    val jDur = computeIsoDuration(job.startedAt, job.completedAt, job.status != "completed")
                                                    ThinHighlightText(
                                                        text = "${job.conclusion ?: job.status ?: "running"} · $jDur · ${job.steps.size} steps",
                                                        color = palette.textMuted
                                                    )
                                                }
                                                Button(
                                                    onClick = {
                                                        appViewModel.loadCiCdJobLog(job.id) { toastController.showError(it) }
                                                        detailTab = 1
                                                    },
                                                    colors = palette.primaryButtonColors(),
                                                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(34.dp)
                                                ) {
                                                    Text("Lihat Log", fontSize = 10.sp)
                                                }
                                            }
                                            if (job.steps.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(8.dp))
                                                HorizontalDivider(color = palette.border)
                                                Spacer(modifier = Modifier.height(6.dp))
                                                job.steps.forEach { step ->
                                                    val stepFail = step.conclusion == "failure"
                                                    val stepOk = step.conclusion == "success"
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = when {
                                                                stepOk -> Icons.Default.CheckCircle
                                                                stepFail -> Icons.Default.Error
                                                                else -> Icons.Default.Schedule
                                                            },
                                                            contentDescription = null,
                                                            tint = when {
                                                                stepOk -> Color(0xFF16A34A)
                                                                stepFail -> Color(0xFFDC2626)
                                                                else -> Color(0xFFD97706)
                                                            },
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = "${step.number}. ${step.name}",
                                                            fontSize = 11.sp,
                                                            color = if (stepFail) Color(0xFFDC2626) else palette.dark,
                                                            fontWeight = if (stepFail) FontWeight.Bold else FontWeight.Normal,
                                                            modifier = Modifier.weight(1f)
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

                    1 -> {
                        val activeJobName = remember(state.jobs, state.selectedJobId) {
                            state.jobs.find { it.id == state.selectedJobId }?.name
                        }
                        val effectiveBuildName = run.name ?: "Workflow Run #${run.id}"
                        VirtualizedLogViewer(
                            rawLog = state.rawJobLog,
                            indexedDoc = state.indexedJobLog,
                            isLoading = state.isLoadingJobLog,
                            isIndexing = state.isIndexingJobLog,
                            loadingLabel = state.operationProgress.stageLabel.ifBlank { "Mengunduh log job..." },
                            loadingPercent = state.operationProgress.percent.takeIf { it > 0 } ?: 50,
                            configState = configState,
                            repoFullName = "$owner/$repoName",
                            buildName = effectiveBuildName,
                            runId = run.id,
                            jobName = activeJobName,
                            onExportLogTxt = { exportScope, onErr, onOk ->
                                appViewModel.exportLogToTxt(
                                    repoFullName = "$owner/$repoName",
                                    buildName = effectiveBuildName,
                                    runId = run.id,
                                    jobName = activeJobName,
                                    rawLog = state.rawJobLog,
                                    indexedDoc = state.indexedJobLog,
                                    scope = exportScope,
                                    onError = onErr,
                                    onSuccess = onOk
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    2 -> {
                        // Dual-Mode Artifacts: "Unduh & Ekstrak (Unzip)" vs "Unduh ZIP (Utuh)"
                        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                            Text("Daftar Artifacts (${state.artifacts.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.dark)
                            ThinHighlightText(
                                text = "Pilih ekstrak langsung ke folder Download/ HP atau simpan arsip .zip utuh tanpa diekstrak.",
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            if (state.artifacts.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                                    color = palette.cardBg,
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Tidak ada artifact pada run #${run.id} ($owner/$repoName).",
                                        fontSize = 12.sp,
                                        color = palette.textMuted,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            } else {
                                state.artifacts.forEach { art ->
                                    val isExtracting = state.activeArtifactId == art.id
                                    val isDownloadingRaw = state.activeRawZipArtifactId == art.id
                                    val anyBusy = state.activeArtifactId != null || state.activeRawZipArtifactId != null
                                    Surface(
                                        shape = RoundedCornerShape(tokens.cardCornerRadius),
                                        color = palette.cardBg,
                                        border = BorderStroke(1.dp, palette.border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp)
                                            .testTag("cicd_artifact_card_${art.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.FolderZip, null, tint = palette.rose, modifier = Modifier.size(22.dp))
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(art.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.dark)
                                                    ThinHighlightText(
                                                        text = "${ZipExtractor.formatSize(art.sizeInBytes)} · " +
                                                            if (art.expired) "Kadaluarsa" else "Siap diunduh",
                                                        color = palette.textMuted
                                                    )
                                                }
                                                ThinHighlightBadge(
                                                    text = if (art.expired) "Expired" else "ZIP",
                                                    badgeColor = if (art.expired) Color(0xFFDC2626) else palette.rose
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(10.dp))

                                            // Side-by-side Dual-Mode Action Buttons
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = {
                                                        toastController.showProgress("Mengunduh & mengekstrak ${art.name}...", 4)
                                                        appViewModel.extractCiCdArtifactToCache(
                                                            artifact = art,
                                                            saveExtractedToPublicDownloads = true,
                                                            onProgress = { s, p, d ->
                                                                toastController.showProgress(s, p, d)
                                                            },
                                                            onError = { toastController.showError(it) },
                                                            onSuccess = { files, savedPubCount ->
                                                                val msg = if (savedPubCount > 0) {
                                                                    "${art.name} diekstrak (${files.size} berkas) & disimpan ke Download/ HP!"
                                                                } else {
                                                                    "${art.name} diekstrak (${files.size} berkas) & masuk tab Downloads!"
                                                                }
                                                                toastController.showSuccess(msg)
                                                            }
                                                        )
                                                    },
                                                    enabled = !art.expired && !anyBusy,
                                                    colors = palette.primaryButtonColors(),
                                                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(38.dp)
                                                        .testTag("artifact_unzip_btn_${art.id}")
                                                ) {
                                                    if (isExtracting) {
                                                        Text("Ekstrak ${state.operationProgress.percent}%", fontSize = 10.sp, maxLines = 1, softWrap = false)
                                                    } else {
                                                        Icon(Icons.Default.Unarchive, contentDescription = null, modifier = Modifier.size(14.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Unduh & Ekstrak (Unzip)", fontSize = 10.sp, maxLines = 1, softWrap = false)
                                                    }
                                                }

                                                OutlinedButton(
                                                    onClick = {
                                                        toastController.showProgress("Mengunduh ${art.name}.zip utuh...", 4)
                                                        appViewModel.downloadRawCiCdArtifactZip(
                                                            artifact = art,
                                                            onProgress = { s, p, d ->
                                                                toastController.showProgress(s, p, d)
                                                            },
                                                            onError = { toastController.showError(it) },
                                                            onSuccess = { rec, savedPublic ->
                                                                if (savedPublic) {
                                                                    toastController.showSuccess("${rec.fileName} (utuh) tersimpan di Download/ HP & tab Downloads!")
                                                                } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                                                    pendingSafExtractedMeta = null
                                                                    pendingSafFile = rec.fileName to File(rec.localPath)
                                                                    safDocumentLauncher.launch(rec.fileName)
                                                                } else {
                                                                    toastController.showSuccess("${rec.fileName} tersimpan di tab Downloads!")
                                                                }
                                                            }
                                                        )
                                                    },
                                                    enabled = !art.expired && !anyBusy,
                                                    colors = palette.outlinedActionColors(),
                                                    border = palette.outlinedActionBorder(enabled = !art.expired && !anyBusy),
                                                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(38.dp)
                                                        .testTag("artifact_raw_zip_btn_${art.id}")
                                                ) {
                                                    if (isDownloadingRaw) {
                                                        Text("Unduh ${state.operationProgress.percent}%", fontSize = 10.sp, maxLines = 1, softWrap = false)
                                                    } else {
                                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Unduh ZIP (Utuh)", fontSize = 10.sp, maxLines = 1, softWrap = false)
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(8.dp))
                                            val artBrowserUrl = GitHubLinkBuilder.artifactBrowserUrl("$owner/$repoName", run.id, art.id)
                                            CopyAndOpenUrlButtons(
                                                url = artBrowserUrl,
                                                label = "URL Unduh Artifact ${art.name}",
                                                copyText = "Salin Link Artifact",
                                                openText = "Unduh di Browser",
                                                copyTestTag = "artifact_copy_url_btn_${art.id}",
                                                openTestTag = "artifact_open_url_btn_${art.id}"
                                            )
                                        }
                                    }
                                }
                            }

                            if (state.extractedArtifactFiles.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = palette.border)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Hasil Ekstraksi: ${state.extractedFromArtifactName ?: "Artifact"} (${state.extractedArtifactFiles.size} file)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = palette.dark
                                )
                                ThinHighlightText(
                                    text = "Klik .apk untuk simpan ke folder Download/ HP; klik .log/.txt untuk baca isi.",
                                    color = palette.textMuted
                                )
                                Spacer(modifier = Modifier.height(8.dp))

                                state.extractedArtifactFiles.forEach { fileItem ->
                                    Surface(
                                        onClick = {
                                            when {
                                                fileItem.isApk -> {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                        scope.launch {
                                                            PublicDownloadsHelper.saveFileToPublicDownloads(
                                                                context = context,
                                                                sourceFile = File(fileItem.localCachePath),
                                                                fileName = fileItem.name,
                                                                mimeType = "application/vnd.android.package-archive"
                                                            ).fold(
                                                                onSuccess = {
                                                                    appViewModel.registerExtractedArtifactInDownloads(
                                                                        repoFullName = "$owner/$repoName",
                                                                        file = fileItem,
                                                                        runId = run.id
                                                                    )
                                                                    toastController.showSuccess("APK ${fileItem.name} disimpan ke Download/ HP & tab Downloads!")
                                                                },
                                                                onFailure = { err ->
                                                                    toastController.showError("Gagal simpan APK: ${err.localizedMessage}")
                                                                }
                                                            )
                                                        }
                                                    } else {
                                                        pendingSafExtractedMeta = fileItem
                                                        pendingSafFile = fileItem.name to File(fileItem.localCachePath)
                                                        safDocumentLauncher.launch(fileItem.name)
                                                    }
                                                }
                                                fileItem.isTextLike -> {
                                                    scope.launch {
                                                        val txt = withContext(Dispatchers.IO) {
                                                            val f = File(fileItem.localCachePath)
                                                            if (f.exists()) f.readText() else ""
                                                        }
                                                        previewTextFile = fileItem to txt
                                                    }
                                                }
                                                else -> {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                        scope.launch {
                                                            PublicDownloadsHelper.saveFileToPublicDownloads(
                                                                context = context,
                                                                sourceFile = File(fileItem.localCachePath),
                                                                fileName = fileItem.name
                                                            ).fold(
                                                                onSuccess = { path ->
                                                                    toastController.showSuccess("Disimpan ke $path")
                                                                },
                                                                onFailure = { err ->
                                                                    toastController.showError(err.localizedMessage ?: "Gagal menyimpan berkas")
                                                                }
                                                            )
                                                        }
                                                    } else {
                                                        pendingSafExtractedMeta = fileItem
                                                        pendingSafFile = fileItem.name to File(fileItem.localCachePath)
                                                        safDocumentLauncher.launch(fileItem.name)
                                                    }
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                                        color = palette.palePink.copy(alpha = 0.45f),
                                        border = BorderStroke(0.5.dp, palette.border),
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    fileItem.isApk -> Icons.Default.Android
                                                    fileItem.isTextLike -> Icons.Default.Description
                                                    else -> Icons.Default.InsertDriveFile
                                                },
                                                contentDescription = null,
                                                tint = if (fileItem.isApk) Color(0xFF16A34A) else palette.dark,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(fileItem.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                                                ThinHighlightText("${fileItem.relativePath} · ${ZipExtractor.formatSize(fileItem.sizeBytes)}", color = palette.textMuted)
                                            }
                                            ThinHighlightBadge(
                                                text = when {
                                                    fileItem.isApk -> "Simpan APK"
                                                    fileItem.isTextLike -> "Baca Log"
                                                    else -> "Simpan"
                                                },
                                                badgeColor = if (fileItem.isApk) Color(0xFF16A34A) else palette.rose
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
    }

    // Extracted Log / Text Reader Dialog using fast VirtualizedLogViewer + Unduh TXT
    if (previewTextFile != null) {
        val (fileMeta, contentText) = previewTextFile!!
        val indexedPreview by produceState(initialValue = IndexedLogDocument(), key1 = contentText) {
            value = FastLogProcessor.parseAndIndex(contentText)
        }
        AlertDialog(
            onDismissRequest = { previewTextFile = null },
            title = {
                Text(fileMeta.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = palette.dark, maxLines = 1)
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                ) {
                    VirtualizedLogViewer(
                        rawLog = contentText,
                        indexedDoc = indexedPreview,
                        isLoading = false,
                        isIndexing = contentText.isNotBlank() && indexedPreview.totalLines == 0,
                        configState = configState,
                        repoFullName = "$owner/$repoName",
                        buildName = run.name ?: "Build #${run.id}",
                        runId = run.id,
                        jobName = fileMeta.name,
                        onExportLogTxt = { exportScope, onErr, onOk ->
                            appViewModel.exportLogToTxt(
                                repoFullName = "$owner/$repoName",
                                buildName = run.name ?: "Build #${run.id}",
                                runId = run.id,
                                jobName = fileMeta.name,
                                rawLog = contentText,
                                indexedDoc = indexedPreview,
                                scope = exportScope,
                                onError = onErr,
                                onSuccess = onOk
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { previewTextFile = null },
                    colors = palette.primaryButtonColors()
                ) {
                    Text("Tutup")
                }
            },
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            containerColor = palette.opaqueModalBg(0.97f)
        )
    }
}

private fun computeIsoDuration(startIso: String?, endIso: String?, isActive: Boolean): String {
    if (isActive) return "Berjalan..."
    if (startIso.isNullOrBlank() || endIso.isNullOrBlank()) return "-"
    return try {
        val s = Instant.parse(startIso)
        val e = Instant.parse(endIso)
        val secs = Duration.between(s, e).seconds.coerceAtLeast(0)
        val mins = secs / 60
        val rem = secs % 60
        if (mins > 0) "${mins}m ${rem}s" else "${rem}s"
    } catch (_: Exception) {
        "-"
    }
}
