package dev.bagja.alisagit.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.bagja.alisagit.data.model.*
import dev.bagja.alisagit.ui.components.*
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.WorkflowTemplateGenerator
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun InteractiveWorkflowGeneratorDialog(
    appViewModel: AppStateViewModel,
    repo: GitHubRepo,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current
    val owner = remember(repo.fullName) { repo.fullName.substringBefore('/') }

    var workflowFileName by remember(repo.fullName) { mutableStateOf(".github/workflows/build.yml") }
    var targetBranch by remember(repo.fullName) { mutableStateOf(repo.defaultBranch.ifBlank { "main" }) }
    var options by remember(repo.fullName) {
        mutableStateOf(WorkflowTemplateOptions(branchName = repo.defaultBranch.ifBlank { "main" }))
    }
    var yamlText by remember(repo.fullName) {
        mutableStateOf(WorkflowTemplateGenerator.generateAndroidBuildWorkflow(options))
    }

    var availableBranches by remember(repo.fullName) { mutableStateOf<List<GitHubBranch>>(emptyList()) }
    var showBranchPickerDialog by remember { mutableStateOf(false) }

    var isLoadingFromRepo by remember { mutableStateOf(false) }
    var showRepoExplorerDialog by remember { mutableStateOf(false) }

    var isCommitting by remember { mutableStateOf(false) }
    var isCommittingAndRunning by remember { mutableStateOf(false) }
    var commitStage by remember { mutableStateOf("") }
    var commitPercent by remember { mutableIntStateOf(0) }
    var pendingConfirmAction by remember { mutableStateOf<String?>(null) } // "COMMIT_ONLY" or "COMMIT_AND_RUN"

    val localYamlPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loadRes = withContext(Dispatchers.IO) {
                    runCatching {
                        val displayName = resolveDocumentDisplayName(context, uri)
                            ?.takeIf { it.isNotBlank() }
                            ?: "custom-workflow.yml"
                        val text = context.contentResolver.openInputStream(uri)?.use { inp ->
                            inp.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("Tidak dapat membaca isi berkas lokal.")
                        displayName to text
                    }
                }
                loadRes.fold(
                    onSuccess = { (fileName, text) ->
                        if (text.isBlank()) {
                            toastController.showError("Berkas $fileName kosong.")
                        } else {
                            val normalizedName = if (fileName.endsWith(".yml", true) || fileName.endsWith(".yaml", true)) {
                                fileName
                            } else {
                                "$fileName.yml"
                            }
                            workflowFileName = ".github/workflows/$normalizedName"
                            yamlText = text
                            options = WorkflowTemplateGenerator.parseOptionsFromYaml(
                                yaml = text,
                                fallbackBranch = targetBranch.ifBlank { repo.defaultBranch }
                            )
                            toastController.showSuccess("$normalizedName berhasil dimuat dari penyimpanan HP!")
                        }
                    },
                    onFailure = { err ->
                        toastController.showError("Gagal memuat file YAML lokal: ${err.localizedMessage}")
                    }
                )
            }
        }
    }

    LaunchedEffect(repo.fullName) {
        appViewModel.repository.getBranches(owner, repo.name).onSuccess { list ->
            availableBranches = list
        }
    }

    fun applyQuickOptions(nextOptions: WorkflowTemplateOptions) {
        val patched = WorkflowTemplateGenerator.smartPatchYaml(yamlText, options, nextOptions)
        options = nextOptions
        yamlText = patched
    }

    fun loadSpecificWorkflowFile(item: RepoContentItem) {
        scope.launch {
            isLoadingFromRepo = true
            appViewModel.repository.getSingleFileContent(
                owner = owner,
                repo = repo.name,
                path = item.path,
                branch = targetBranch.ifBlank { repo.defaultBranch }
            ).fold(
                onSuccess = { fileContent ->
                    val decoded = runCatching {
                        val cleaned = (fileContent.content ?: "").replace("\n", "").replace("\r", "")
                        String(Base64.decode(cleaned, Base64.DEFAULT), Charsets.UTF_8)
                    }.getOrDefault("")
                    if (decoded.isBlank()) {
                        toastController.showError("Isi file ${item.name} kosong atau gagal didekode.")
                    } else {
                        workflowFileName = item.path
                        yamlText = decoded
                        options = WorkflowTemplateGenerator.parseOptionsFromYaml(
                            yaml = decoded,
                            fallbackBranch = targetBranch.ifBlank { repo.defaultBranch }
                        )
                        toastController.showSuccess("Workflow ${item.name} dimuat ke editor!")
                    }
                    isLoadingFromRepo = false
                },
                onFailure = { err ->
                    isLoadingFromRepo = false
                    toastController.showError("Gagal membaca ${item.name}: ${err.localizedMessage}")
                }
            )
        }
    }

    val isBusy = isCommitting || isCommittingAndRunning || isLoadingFromRepo
    val lineCount = remember(yamlText) { if (yamlText.isEmpty()) 0 else yamlText.split("\n").size }

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ModalToastOverlay()
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .testTag("workflow_generator_dialog"),
            shape = RoundedCornerShape(tokens.cardCornerRadius + 4.dp),
            color = palette.opaqueModalBg(0.97f),
            border = BorderStroke(1.dp, palette.modalBorderColor()),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                // Header + Muat dari Repo button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EDITOR WORKFLOW CI/CD ⚡",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.rose,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = repo.fullName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = palette.dark,
                            maxLines = 1
                        )
                    }

                    IconButton(
                        onClick = { if (!isBusy) onDismiss() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup Editor Workflow", tint = palette.dark)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Dual Source Load Row: "Muat dari Repo" Explorer + "Muat dari Lokal HP" (SAF)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showRepoExplorerDialog = true },
                        enabled = !isBusy,
                        colors = palette.outlinedActionColors(),
                        border = palette.outlinedActionBorder(enabled = !isBusy),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("workflow_load_from_repo_btn")
                    ) {
                        if (isLoadingFromRepo) {
                            Text("Memuat (50%)...", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        } else {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Muat dari Repo", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            localYamlPickerLauncher.launch(arrayOf("application/x-yaml", "text/yaml", "text/plain", "*/*"))
                        },
                        enabled = !isBusy,
                        colors = palette.outlinedActionColors(desiredContentColor = palette.rose),
                        border = palette.outlinedActionBorder(palette.rose, enabled = !isBusy),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("workflow_load_from_local_btn")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Muat dari Lokal HP", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Editable Workflow Filename & Target Branch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = workflowFileName,
                        onValueChange = { workflowFileName = it },
                        label = { Text("Nama File Workflow", fontSize = 10.sp) },
                        placeholder = { Text(".github/workflows/build.yml", fontSize = 11.sp) },
                        singleLine = true,
                        enabled = !isBusy,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = palette.dark),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        modifier = Modifier
                            .weight(1.45f)
                            .testTag("workflow_filename_input")
                    )

                    OutlinedTextField(
                        value = targetBranch,
                        onValueChange = { nextBranch ->
                            targetBranch = nextBranch
                            applyQuickOptions(options.copy(branchName = nextBranch.ifBlank { repo.defaultBranch }))
                        },
                        label = { Text("Target Branch", fontSize = 10.sp) },
                        singleLine = true,
                        enabled = !isBusy,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = palette.dark),
                        trailingIcon = {
                            if (availableBranches.isNotEmpty()) {
                                IconButton(
                                    onClick = { showBranchPickerDialog = true },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Pilih Branch", tint = palette.rose)
                                }
                            }
                        },
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("workflow_target_branch_input")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Quick-Settings Controls (Smart Patch without wiping custom manual YAML)
                Surface(
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    color = palette.cardBg,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pengaturan Cepat (Smart Patch Blok YAML)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.rose
                            )
                            ThinHighlightBadge("$lineCount baris", badgeColor = palette.dark)
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Row 1: on: Triggers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("on:", fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = palette.textMuted)
                            WorkflowQuickChip(
                                label = "push",
                                selected = options.enablePush,
                                testTagName = "wf_toggle_push",
                                onClick = { applyQuickOptions(options.copy(enablePush = !options.enablePush)) }
                            )
                            WorkflowQuickChip(
                                label = "pull_request",
                                selected = options.enablePullRequest,
                                testTagName = "wf_toggle_pr",
                                onClick = { applyQuickOptions(options.copy(enablePullRequest = !options.enablePullRequest)) }
                            )
                            WorkflowQuickChip(
                                label = "workflow_dispatch",
                                selected = options.enableWorkflowDispatch,
                                testTagName = "wf_toggle_dispatch",
                                onClick = { applyQuickOptions(options.copy(enableWorkflowDispatch = !options.enableWorkflowDispatch)) }
                            )
                            WorkflowQuickChip(
                                label = "schedule",
                                selected = options.enableSchedule,
                                testTagName = "wf_toggle_schedule",
                                onClick = { applyQuickOptions(options.copy(enableSchedule = !options.enableSchedule)) }
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Row 2: Build Variant & JDK Version
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Build:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.textMuted)
                            WorkflowQuickChip(
                                label = "assembleDebug",
                                selected = options.buildTask == "assembleDebug",
                                testTagName = "wf_build_debug",
                                onClick = { applyQuickOptions(options.copy(buildTask = "assembleDebug")) }
                            )
                            WorkflowQuickChip(
                                label = "assembleRelease",
                                selected = options.buildTask == "assembleRelease",
                                testTagName = "wf_build_release",
                                onClick = { applyQuickOptions(options.copy(buildTask = "assembleRelease")) }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("JDK:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.textMuted)
                            WorkflowQuickChip(
                                label = "Java 17",
                                selected = options.javaVersion == "17",
                                testTagName = "wf_jdk_17",
                                onClick = { applyQuickOptions(options.copy(javaVersion = "17")) }
                            )
                            WorkflowQuickChip(
                                label = "Java 21",
                                selected = options.javaVersion == "21",
                                testTagName = "wf_jdk_21",
                                onClick = { applyQuickOptions(options.copy(javaVersion = "21")) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Interactive Monospace YAML Editor (spellcheck=false equivalent)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color(0xFF14181F), RoundedCornerShape(tokens.smallCornerRadius))
                        .border(1.dp, palette.border, RoundedCornerShape(tokens.smallCornerRadius))
                        .padding(10.dp)
                ) {
                    val vScroll = rememberScrollState()
                    val hScroll = rememberScrollState()
                    BasicTextField(
                        value = yamlText,
                        onValueChange = { yamlText = it },
                        enabled = !isBusy,
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            lineHeight = 17.sp,
                            color = Color(0xFFF3F4F6)
                        ),
                        cursorBrush = SolidColor(Color(0xFFC8A86B)),
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Ascii
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(vScroll)
                            .horizontalScroll(hScroll)
                            .testTag("workflow_yaml_editor")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Utility Row: Salin YAML & Reset Template
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("GitHub Workflow YAML", yamlText))
                            toastController.showSuccess("Kode YAML disalin ke clipboard!")
                        },
                        enabled = !isBusy && yamlText.isNotBlank(),
                        colors = palette.outlinedActionColors(),
                        border = palette.outlinedActionBorder(enabled = !isBusy && yamlText.isNotBlank()),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("workflow_copy_yaml_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Salin YAML", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }

                    OutlinedButton(
                        onClick = {
                            val defaultOpts = WorkflowTemplateOptions(branchName = targetBranch.ifBlank { repo.defaultBranch })
                            options = defaultOpts
                            yamlText = WorkflowTemplateGenerator.generateAndroidBuildWorkflow(defaultOpts)
                            toastController.showInfo("Template workflow direset ke bawaan.")
                        },
                        enabled = !isBusy,
                        colors = palette.outlinedActionColors(desiredContentColor = palette.rose),
                        border = palette.outlinedActionBorder(palette.rose, enabled = !isBusy),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("workflow_reset_template_btn")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Reset Template", fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                }

                if (isCommitting || isCommittingAndRunning) {
                    Spacer(modifier = Modifier.height(6.dp))
                    InlineLinearProgressBar(
                        stageLabel = commitStage.ifBlank { "Menyimpan workflow..." },
                        percent = commitPercent
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Primary Actions Row: Commit ke Repo & Commit & Langsung Run
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { pendingConfirmAction = "COMMIT_ONLY" },
                        enabled = !isBusy && yamlText.isNotBlank(),
                        colors = palette.outlinedActionColors(),
                        border = palette.outlinedActionBorder(enabled = !isBusy && yamlText.isNotBlank()),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("workflow_commit_only_btn")
                    ) {
                        if (isCommitting) {
                            Text("Commit $commitPercent%", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        } else {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Commit ke Repo", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }

                    Button(
                        onClick = { pendingConfirmAction = "COMMIT_AND_RUN" },
                        enabled = !isBusy && yamlText.isNotBlank(),
                        colors = palette.primaryButtonColors(),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(44.dp)
                            .testTag("workflow_commit_and_run_btn")
                    ) {
                        if (isCommittingAndRunning) {
                            Text("Run $commitPercent%", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        } else {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Commit & Langsung Run", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }

    // Branch quick picker dialog (searchable)
    if (showBranchPickerDialog) {
        val branchNames = remember(availableBranches, targetBranch) {
            (availableBranches.map { it.name } + listOf(repo.defaultBranch)).distinct().filter { it.isNotBlank() }
        }
        var branchSearch by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBranchPickerDialog = false },
            title = { Text("Pilih Target Branch", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = palette.dark) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = branchSearch,
                        onValueChange = { branchSearch = it },
                        placeholder = { Text("🔍 Cari branch...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val filtered = branchNames.filter { branchSearch.isBlank() || it.contains(branchSearch, true) }
                    Column(modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                        filtered.forEach { br ->
                            Surface(
                                onClick = {
                                    targetBranch = br
                                    applyQuickOptions(options.copy(branchName = br))
                                    showBranchPickerDialog = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (br == targetBranch) palette.palePink else Color.Transparent,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.AccountTree, null, tint = palette.rose, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(br, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                OutlinedButton(
                    onClick = { showBranchPickerDialog = false },
                    colors = palette.outlinedActionColors(),
                    border = palette.outlinedActionBorder()
                ) { Text("Tutup") }
            },
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            containerColor = palette.opaqueModalBg(0.97f)
        )
    }

    // Interactive Repository File & Folder Explorer Dialog for Muat dari Repo
    if (showRepoExplorerDialog) {
        RepoWorkflowExplorerDialog(
            appViewModel = appViewModel,
            owner = owner,
            repoName = repo.name,
            branch = targetBranch.ifBlank { repo.defaultBranch },
            onSelectYamlFile = { item ->
                showRepoExplorerDialog = false
                loadSpecificWorkflowFile(item)
            },
            onDismiss = { showRepoExplorerDialog = false }
        )
    }

    // Confirmation Dialog for Commit ke Repo / Commit & Langsung Run
    if (pendingConfirmAction != null) {
        val isRunMode = pendingConfirmAction == "COMMIT_AND_RUN"
        val normalizedPath = WorkflowTemplateGenerator.normalizeWorkflowPath(workflowFileName)
        val cleanBranch = targetBranch.trim().ifBlank { repo.defaultBranch }
        UniversalConfirmDialog(
            title = if (isRunMode) "Commit & Jalankan Workflow?" else "Commit Workflow ke Repo?",
            message = if (isRunMode) {
                "Berkas $normalizedPath akan disimpan ke ${repo.fullName} (branch $cleanBranch), otomatis menyisipkan workflow_dispatch bila belum ada, lalu langsung dijalankan via GitHub Actions."
            } else {
                "Berkas $normalizedPath akan di-commit ke ${repo.fullName} pada branch $cleanBranch."
            },
            confirmText = if (isRunMode) "Commit & Run" else "Commit",
            onConfirm = {
                pendingConfirmAction = null
                scope.launch {
                    if (isRunMode) isCommittingAndRunning = true else isCommitting = true
                    commitPercent = 15
                    commitStage = "Menyiapkan YAML $normalizedPath..."
                    var finalYaml = yamlText
                    var injectedDispatch = false
                    if (isRunMode) {
                        val (patched, wasInjected) = WorkflowTemplateGenerator.ensureWorkflowDispatchInYaml(yamlText)
                        finalYaml = patched
                        injectedDispatch = wasInjected
                        if (wasInjected) {
                            yamlText = patched
                            options = options.copy(enableWorkflowDispatch = true)
                        }
                    }

                    val step1Msg = if (isRunMode) "Menyimpan $normalizedPath & menyiapkan dispatch..." else "Menyimpan $normalizedPath..."
                    commitStage = step1Msg
                    commitPercent = 35
                    toastController.showProgress(step1Msg, 35, cleanBranch)

                    val existingSha = appViewModel.repository
                        .getSingleFileContent(owner, repo.name, normalizedPath, cleanBranch)
                        .getOrNull()?.sha
                    val encoded = Base64.encodeToString(finalYaml.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

                    commitPercent = 65
                    commitStage = "Melakukan commit ke $cleanBranch..."
                    toastController.showProgress(commitStage, 65, normalizedPath)

                    appViewModel.repository.createOrUpdateFile(
                        owner = owner,
                        repo = repo.name,
                        path = normalizedPath,
                        contentBase64 = encoded,
                        commitMessage = if (isRunMode) {
                            "ci: update $normalizedPath and trigger workflow_dispatch"
                        } else {
                            "ci: update $normalizedPath via AlisaGit"
                        },
                        sha = existingSha,
                        branch = cleanBranch
                    ).fold(
                        onSuccess = {
                            if (!isRunMode) {
                                commitPercent = 100
                                isCommitting = false
                                onDismiss()
                                toastController.showSuccess("Workflow $normalizedPath berhasil di-commit!")
                                appViewModel.refreshCiCdRuns()
                            } else {
                                commitPercent = 85
                                commitStage = "Memicu workflow_dispatch..."
                                toastController.showProgress(commitStage, 85, cleanBranch)
                                val fileId = normalizedPath.substringAfterLast('/')
                                appViewModel.repository.triggerWorkflowDispatch(
                                    owner = owner,
                                    repo = repo.name,
                                    workflowIdOrFileName = fileId,
                                    ref = cleanBranch
                                ).fold(
                                    onSuccess = {
                                        commitPercent = 100
                                        isCommittingAndRunning = false
                                        onDismiss()
                                        val note = if (injectedDispatch) " (workflow_dispatch disisipkan otomatis)" else ""
                                        toastController.showSuccess("Workflow di-commit & langsung dijalankan di $cleanBranch!$note")
                                        appViewModel.refreshCiCdRuns()
                                    },
                                    onFailure = { err ->
                                        isCommittingAndRunning = false
                                        toastController.showError("Commit berhasil, namun gagal dispatch: ${err.localizedMessage}")
                                        appViewModel.refreshCiCdRuns()
                                    }
                                )
                            }
                        },
                        onFailure = { err ->
                            isCommitting = false
                            isCommittingAndRunning = false
                            toastController.showError("Gagal commit workflow: ${err.localizedMessage}")
                        }
                    )
                }
            },
            onDismiss = { pendingConfirmAction = null }
        )
    }
}

@Composable
private fun RepoWorkflowExplorerDialog(
    appViewModel: AppStateViewModel,
    owner: String,
    repoName: String,
    branch: String,
    onSelectYamlFile: (RepoContentItem) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val toastController = LocalToastController.current
    val scope = rememberCoroutineScope()

    var currentPath by remember(owner, repoName, branch) { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<RepoContentItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun loadDir(path: String) {
        scope.launch {
            isLoading = true
            errorText = null
            appViewModel.repository.getContents(owner, repoName, path, branch).fold(
                onSuccess = { fetched ->
                    items = fetched.sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
                    currentPath = path
                    isLoading = false
                },
                onFailure = { err ->
                    isLoading = false
                    errorText = "Folder \"$path\" tidak ditemukan di branch $branch (${err.localizedMessage ?: "404"})."
                    if (path.isNotBlank() && items.isEmpty()) {
                        toastController.showInfo("Folder $path belum ada di $branch")
                    }
                }
            )
        }
    }

    LaunchedEffect(owner, repoName, branch) {
        loadDir("")
    }

    val filteredItems = remember(items, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) items
        else items.filter { it.name.contains(q, ignoreCase = true) || it.path.contains(q, ignoreCase = true) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ModalToastOverlay()
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.80f)
                .testTag("repo_workflow_explorer_dialog"),
            shape = RoundedCornerShape(tokens.cardCornerRadius + 4.dp),
            color = palette.opaqueModalBg(0.97f),
            border = BorderStroke(1.dp, palette.modalBorderColor()),
            shadowElevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("JELAJAHI FILE WORKFLOW", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.rose, letterSpacing = 1.2.sp)
                        Text("$owner/$repoName ($branch)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.dark, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup Explorer Workflow", tint = palette.dark)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Shortcut row + Breadcrumb + Up button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AssistChip(
                        onClick = { loadDir("") },
                        label = { Text("root /", fontSize = 10.sp) },
                        leadingIcon = { Icon(Icons.Default.Home, null, modifier = Modifier.size(14.dp)) }
                    )
                    AssistChip(
                        onClick = { loadDir(".github/workflows") },
                        label = { Text(".github/workflows", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Default.AutoFixHigh, null, modifier = Modifier.size(14.dp), tint = palette.rose) }
                    )
                    if (currentPath.isNotBlank()) {
                        AssistChip(
                            onClick = {
                                val parent = currentPath.substringBeforeLast('/', "")
                                loadDir(parent)
                            },
                            label = { Text("⬅️ Kembali (..)", fontSize = 10.sp) }
                        )
                    }
                }

                if (currentPath.isNotBlank()) {
                    Text(
                        text = "Path: /$currentPath",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = palette.rose,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("🔍 Cari file .yml atau folder...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.rose, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Hapus Pencarian", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repo_workflow_explorer_search")
                )

                Spacer(modifier = Modifier.height(6.dp))
                ThinHighlightText("Ketuk folder untuk masuk. Hanya file .yml / .yaml yang dapat dipilih.", color = palette.textMuted)
                Spacer(modifier = Modifier.height(6.dp))

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        InlineLinearProgressBar(
                            stageLabel = "Memuat direktori /${currentPath}...",
                            percent = 45
                        )
                    }
                } else if (errorText != null && filteredItems.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.FolderOff, contentDescription = null, tint = palette.rose, modifier = Modifier.size(36.dp))
                            Text(errorText ?: "Folder kosong", fontSize = 12.sp, color = palette.textMuted)
                            OutlinedButton(
                                onClick = { loadDir("") },
                                colors = palette.outlinedActionColors(),
                                border = palette.outlinedActionBorder()
                            ) {
                                Text("Kembali ke Root")
                            }
                        }
                    }
                } else if (filteredItems.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        ThinHighlightText("Tidak ada berkas/folder yang cocok.", color = palette.textMuted)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(filteredItems, key = { it.path }) { item ->
                            val isDir = item.type == "dir"
                            val isYaml = !isDir && (item.name.endsWith(".yml", true) || item.name.endsWith(".yaml", true))
                            val canTap = isDir || isYaml

                            Surface(
                                onClick = {
                                    if (isDir) {
                                        searchQuery = ""
                                        loadDir(item.path)
                                    } else if (isYaml) {
                                        onSelectYamlFile(item)
                                    }
                                },
                                enabled = canTap,
                                shape = RoundedCornerShape(tokens.smallCornerRadius),
                                color = when {
                                    isDir -> palette.cardBg
                                    isYaml -> palette.palePink.copy(alpha = 0.55f)
                                    else -> palette.cardBg.copy(alpha = 0.4f)
                                },
                                border = BorderStroke(1.dp, if (isYaml) palette.rose else palette.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .alpha(if (canTap) 1f else 0.42f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when {
                                            isDir -> Icons.Default.Folder
                                            isYaml -> Icons.Default.Description
                                            else -> Icons.Default.InsertDriveFile
                                        },
                                        contentDescription = if (isDir) "Folder" else "File",
                                        tint = when {
                                            isDir -> Color(0xFFD97706)
                                            isYaml -> palette.rose
                                            else -> palette.textMuted
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            fontWeight = if (isDir || isYaml) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 13.sp,
                                            color = palette.dark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        ThinHighlightText(
                                            text = when {
                                                isDir -> "Folder · Ketuk untuk membuka"
                                                isYaml -> "${item.path} · Ketuk untuk muat ke editor"
                                                else -> "Bukan file YAML"
                                            },
                                            color = palette.textMuted
                                        )
                                    }
                                    if (isDir || isYaml) {
                                        Icon(
                                            imageVector = if (isDir) Icons.Default.ChevronRight else Icons.Default.DownloadDone,
                                            contentDescription = null,
                                            tint = if (isYaml) palette.rose else palette.dark,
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
}

private fun resolveDocumentDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
}

@Composable
private fun WorkflowQuickChip(
    label: String,
    selected: Boolean,
    testTagName: String,
    onClick: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 10.sp, maxLines = 1, softWrap = false) },
        leadingIcon = if (selected) {
            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(13.dp)) }
        } else null,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = palette.dark,
            selectedLabelColor = palette.contrastOn(palette.dark),
            selectedLeadingIconColor = palette.contrastOn(palette.dark)
        ),
        modifier = Modifier
            .height(30.dp)
            .testTag(testTagName)
    )
}
