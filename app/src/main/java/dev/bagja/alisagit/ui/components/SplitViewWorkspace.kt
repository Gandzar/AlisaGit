package dev.bagja.alisagit.ui.components

import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.bagja.alisagit.data.model.RepoContentItem
import dev.bagja.alisagit.data.model.WorkspacePanelType
import dev.bagja.alisagit.data.model.WorkspaceTabItem
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.ui.theme.LocalKruzenUiTokens
import dev.bagja.alisagit.ui.theme.outlinedActionColors
import dev.bagja.alisagit.ui.theme.primaryButtonColors
import dev.bagja.alisagit.ui.theme.readableInk
import dev.bagja.alisagit.util.SplitPaneSide
import dev.bagja.alisagit.util.WorkspaceState

data class SplitEditorFilePayload(
    val owner: String,
    val repo: String,
    val branch: String,
    val item: RepoContentItem,
    val rawBytes: ByteArray,
    val currentText: String,
    val isImage: Boolean,
    val isBinaryOther: Boolean,
    val isSaving: Boolean = false
) {
    val fullKey: String get() = "$owner/$repo@$branch:${item.path}"

    fun toBase64(): String = Base64.encodeToString(currentText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    companion object {
        private val imageExts = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
        private val textExts = setOf(
            "txt", "md", "json", "xml", "yml", "yaml", "toml", "ini", "cfg", "properties",
            "kt", "kts", "java", "py", "js", "ts", "jsx", "tsx", "html", "css", "scss",
            "c", "cpp", "h", "hpp", "go", "rs", "sh", "bat", "gradle", "sql", "csv", "svg",
            "gitignore", "env", "log"
        )

        fun fromBytes(
            owner: String,
            repo: String,
            branch: String,
            item: RepoContentItem,
            bytes: ByteArray
        ): SplitEditorFilePayload {
            val ext = item.name.substringAfterLast('.', "").lowercase()
            val isImg = ext in imageExts
            val hasNull = bytes.take(512).any { it == 0.toByte() }
            val isBinOther = !isImg && (hasNull && ext !in textExts)
            val text = if (!isImg && !isBinOther) {
                runCatching { bytes.toString(Charsets.UTF_8) }.getOrDefault("")
            } else ""
            return SplitEditorFilePayload(
                owner = owner,
                repo = repo,
                branch = branch,
                item = item,
                rawBytes = bytes,
                currentText = text,
                isImage = isImg,
                isBinaryOther = isBinOther
            )
        }
    }
}

@Composable
fun SplitViewWorkspace(
    workspaceState: WorkspaceState,
    splitRatio: Float,
    enabledPanels: List<WorkspacePanelType>,
    onSplitRatioCommit: (Float) -> Unit,
    onRequestSwitchPanel: (SplitPaneSide, WorkspacePanelType) -> Unit,
    onRequestMinimizeTab: (WorkspaceTabItem) -> Unit,
    onRequestCloseTab: (WorkspaceTabItem) -> Unit,
    onDockCenterTab: (SplitPaneSide) -> Unit,
    onDismissCenterToMinimize: () -> Unit,
    renderPanelContent: @Composable (WorkspaceTabItem, SplitPaneSide?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val density = LocalDensity.current
    var liveRatio by remember(splitRatio) { mutableFloatStateOf(splitRatio.coerceIn(0.30f, 0.70f)) }

    Box(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val totalWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
            val leftTab = workspaceState.leftTab
            val rightTab = workspaceState.rightTab

            Row(modifier = Modifier.fillMaxSize()) {
                // LEFT PANEL
                Box(
                    modifier = Modifier
                        .weight(liveRatio.coerceIn(0.30f, 0.70f))
                        .fillMaxHeight()
                        .testTag("split_panel_left")
                ) {
                    if (leftTab != null) {
                        SplitPaneFrame(
                            sideLabel = "Kiri",
                            tab = leftTab,
                            enabledPanels = enabledPanels,
                            onSelectSwitch = { target -> onRequestSwitchPanel(SplitPaneSide.LEFT, target) },
                            onMinimize = { onRequestMinimizeTab(leftTab) },
                            onClose = { onRequestCloseTab(leftTab) }
                        ) {
                            renderPanelContent(leftTab, SplitPaneSide.LEFT)
                        }
                    } else {
                        EmptySplitPanePlaceholder(
                            sideLabel = "Panel Kiri",
                            enabledPanels = enabledPanels,
                            onPickPanel = { target -> onRequestSwitchPanel(SplitPaneSide.LEFT, target) }
                        )
                    }
                }

                // DRAGGABLE DIVIDER (30% - 70%)
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .fillMaxHeight()
                        .background(palette.border.copy(alpha = 0.25f))
                        .pointerInput(totalWidthPx) {
                            detectHorizontalDragGestures(
                                onDragEnd = { onSplitRatioCommit(liveRatio.coerceIn(0.30f, 0.70f)) },
                                onDragCancel = { onSplitRatioCommit(liveRatio.coerceIn(0.30f, 0.70f)) },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    val deltaRatio = dragAmount / totalWidthPx
                                    liveRatio = (liveRatio + deltaRatio).coerceIn(0.30f, 0.70f)
                                }
                            )
                        }
                        .testTag("split_divider"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.rose.copy(alpha = 0.75f))
                    )
                }

                // RIGHT PANEL
                Box(
                    modifier = Modifier
                        .weight((1f - liveRatio).coerceIn(0.30f, 0.70f))
                        .fillMaxHeight()
                        .testTag("split_panel_right")
                ) {
                    if (rightTab != null) {
                        SplitPaneFrame(
                            sideLabel = "Kanan",
                            tab = rightTab,
                            enabledPanels = enabledPanels,
                            onSelectSwitch = { target -> onRequestSwitchPanel(SplitPaneSide.RIGHT, target) },
                            onMinimize = { onRequestMinimizeTab(rightTab) },
                            onClose = { onRequestCloseTab(rightTab) }
                        ) {
                            renderPanelContent(rightTab, SplitPaneSide.RIGHT)
                        }
                    } else {
                        EmptySplitPanePlaceholder(
                            sideLabel = "Panel Kanan",
                            enabledPanels = enabledPanels,
                            onPickPanel = { target -> onRequestSwitchPanel(SplitPaneSide.RIGHT, target) }
                        )
                    }
                }
            }
        }

        // CENTER POP-IN TAB OVERLAY
        val centerTab = workspaceState.centerFocusTab
        AnimatedVisibility(
            visible = centerTab != null,
            enter = fadeIn() + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioLowBouncy)
            ),
            exit = fadeOut() + scaleOut(targetScale = 0.90f),
            modifier = Modifier.fillMaxSize()
        ) {
            if (centerTab != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.42f))
                        .clickable { onDismissCenterToMinimize() }
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(tokens.cardCornerRadius),
                        color = palette.opaqueModalBg(),
                        border = BorderStroke(1.5.dp, palette.rose.copy(alpha = 0.65f)),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .widthIn(max = 680.dp)
                            .fillMaxHeight(0.86f)
                            .clickable(enabled = false) {}
                            .testTag("center_popin_tab")
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.softRose.copy(alpha = 0.72f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = centerTab.panelType.iconVector(selected = true),
                                    contentDescription = centerTab.title,
                                    tint = palette.dark,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${centerTab.title} (Tab Fokus Tengah)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.readableInk(palette.dark, containerColor = palette.softRose),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { onDockCenterTab(SplitPaneSide.LEFT) },
                                    modifier = Modifier.testTag("dock_center_left_btn")
                                ) {
                                    Text("Dock Kiri", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                                }
                                TextButton(
                                    onClick = { onDockCenterTab(SplitPaneSide.RIGHT) },
                                    modifier = Modifier.testTag("dock_center_right_btn")
                                ) {
                                    Text("Dock Kanan", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.dark)
                                }
                                IconButton(
                                    onClick = onDismissCenterToMinimize,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VerticalAlignBottom,
                                        contentDescription = "Minimize ke Sudut Atas",
                                        tint = palette.dark,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onRequestCloseTab(centerTab) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Tutup Tab Tengah",
                                        tint = palette.dark,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = palette.border)
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                renderPanelContent(centerTab, null)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitPaneFrame(
    sideLabel: String,
    tab: WorkspaceTabItem,
    enabledPanels: List<WorkspacePanelType>,
    onSelectSwitch: (WorkspacePanelType) -> Unit,
    onMinimize: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    val palette = LocalKruzenPalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .background(palette.cardBg.copy(alpha = 0.85f))
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (tab.hasUnsavedChanges) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF59E0B))
                )
            }
            Icon(
                imageVector = tab.panelType.iconVector(selected = true),
                contentDescription = tab.title,
                tint = palette.rose,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = tab.title,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = palette.dark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("panel_switch_btn_${sideLabel.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Ganti Panel $sideLabel",
                        tint = palette.dark,
                        modifier = Modifier.size(17.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = palette.opaqueModalBg()
                ) {
                    enabledPanels.forEach { panel ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = panel.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (panel == tab.panelType) FontWeight.Bold else FontWeight.Normal,
                                    color = palette.dark
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = panel.iconVector(selected = panel == tab.panelType),
                                    contentDescription = null,
                                    tint = palette.rose,
                                    modifier = Modifier.size(17.dp)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                if (panel != tab.panelType) onSelectSwitch(panel)
                            }
                        )
                    }
                }
            }
            IconButton(
                onClick = onMinimize,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("panel_min_btn_${sideLabel.lowercase()}")
            ) {
                Icon(
                    imageVector = Icons.Default.Minimize,
                    contentDescription = "Minimize Panel $sideLabel",
                    tint = palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("panel_close_btn_${sideLabel.lowercase()}")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Tutup Panel $sideLabel",
                    tint = palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = palette.border)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun EmptySplitPanePlaceholder(
    sideLabel: String,
    enabledPanels: List<WorkspacePanelType>,
    onPickPanel: (WorkspacePanelType) -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Visibility,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(30.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "$sideLabel kosong",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = palette.dark
        )
        Text(
            text = "Pilih modul untuk ditampilkan di sini:",
            fontSize = 11.sp,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.widthIn(max = 260.dp)) {
            enabledPanels.forEach { panel ->
                OutlinedButton(
                    onClick = { onPickPanel(panel) },
                    colors = palette.outlinedActionColors(),
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                ) {
                    Icon(panel.iconVector(true), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(panel.label, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun EmbeddedEditorPreviewPanel(
    filePayload: SplitEditorFilePayload?,
    hasUnsavedChanges: Boolean,
    onTextChange: (String) -> Unit,
    onSaveToGitHub: () -> Unit,
    onClearFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    if (filePayload == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Code,
                contentDescription = null,
                tint = palette.rose.copy(alpha = 0.7f),
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "File Editor & Preview",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = palette.dark
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pilih file di panel Cloud File Manager untuk langsung membuka & mengeditnya berdampingan di sini.",
                fontSize = 11.5.sp,
                color = palette.textMuted
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            shape = RoundedCornerShape(tokens.smallCornerRadius),
            color = palette.cardBg,
            border = BorderStroke(1.dp, if (hasUnsavedChanges) Color(0xFFF59E0B) else palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (hasUnsavedChanges) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFF59E0B))
                            )
                        }
                        Text(
                            text = filePayload.item.name,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.dark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${filePayload.owner}/${filePayload.repo}@${filePayload.branch} • ${filePayload.item.path}",
                        fontSize = 9.5.sp,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!filePayload.isImage && !filePayload.isBinaryOther) {
                    Button(
                        onClick = onSaveToGitHub,
                        enabled = hasUnsavedChanges && !filePayload.isSaving,
                        colors = palette.primaryButtonColors(),
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("split_editor_save_btn")
                    ) {
                        if (filePayload.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = palette.cream
                            )
                        } else {
                            Icon(Icons.Default.Save, contentDescription = "Simpan ke GitHub", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Simpan", fontSize = 11.sp)
                        }
                    }
                }
                IconButton(
                    onClick = onClearFile,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup File", tint = palette.textMuted, modifier = Modifier.size(16.dp))
                }
            }
        }

        when {
            filePayload.isImage -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(tokens.smallCornerRadius))
                        .background(palette.cream),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = filePayload.rawBytes,
                        contentDescription = filePayload.item.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(8.dp)
                    )
                }
            }
            filePayload.isBinaryOther -> {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Pratinjau biner (${filePayload.rawBytes.size} bytes). Gunakan Editor Universal atau Unduh.",
                        fontSize = 12.sp,
                        color = palette.textMuted
                    )
                }
            }
            else -> {
                OutlinedTextField(
                    value = filePayload.currentText,
                    onValueChange = onTextChange,
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = palette.dark
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("split_editor_textfield")
                )
            }
        }
    }
}

@Composable
fun QuickMenuWorkspacePanel(
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    val items: List<Triple<String, ImageVector, Screen>> = listOf(
        Triple("Beranda (Hero)", Icons.Default.Home, Screen.Home),
        Triple("Profil Portrait & Landscape", Icons.Default.Palette, Screen.SettingsAppearance),
        Triple("Pusat Pengaturan", Icons.Default.Settings, Screen.SettingsHub),
        Triple("Workflows & Releases", Icons.Default.Build, Screen.WorkflowRelease),
        Triple("Monitor CI/CD", Icons.Default.PlayArrow, Screen.CiCdMonitor),
        Triple("Downloads Manager", Icons.Default.Download, Screen.Downloads),
        Triple("Network & Error Logs", Icons.Default.Terminal, Screen.SettingsNetworkLogs)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Menu & Pengaturan Cepat",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = palette.dark
        )
        items.forEach { (label, icon, target) ->
            Surface(
                onClick = { onNavigate(target) },
                shape = RoundedCornerShape(tokens.smallCornerRadius),
                color = palette.cardBg,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(icon, contentDescription = label, tint = palette.rose, modifier = Modifier.size(18.dp))
                    Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.dark)
                }
            }
        }
    }
}

@Composable
fun SwitchPanelConfirmDialog(
    side: SplitPaneSide,
    fromLabel: String,
    toLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.opaqueModalBg(),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        title = {
            Text(
                text = "Ganti Panel ${if (side == SplitPaneSide.LEFT) "Kiri" else "Kanan"}?",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = palette.dark
            )
        },
        text = {
            Text(
                text = "Tampilan \"$fromLabel\" akan diminimize ke sudut atas (cache) dan diganti dengan \"$toLabel\". Lanjutkan?",
                fontSize = 12.5.sp,
                color = palette.textMuted
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = palette.primaryButtonColors(),
                modifier = Modifier.testTag("confirm_switch_panel_btn")
            ) {
                Text("Ganti Panel")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = palette.dark)
            }
        }
    )
}

@Composable
fun UnsavedTabProtectionDialog(
    tabTitle: String,
    canSaveDirectly: Boolean,
    onSaveAndProceed: () -> Unit,
    onKeepMinimized: () -> Unit,
    onDiscardAndProceed: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.opaqueModalBg(),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        title = {
            Text(
                text = "Perubahan Belum Disimpan",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = palette.dark
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tab \"$tabTitle\" memiliki perubahan yang belum disimpan. Pilih tindakan yang diinginkan:",
                    fontSize = 12.5.sp,
                    color = palette.textMuted
                )
                if (canSaveDirectly) {
                    Button(
                        onClick = onSaveAndProceed,
                        colors = palette.primaryButtonColors(),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("unsaved_save_btn")
                    ) {
                        Text("Simpan & Lanjut", fontSize = 12.sp)
                    }
                }
                OutlinedButton(
                    onClick = onKeepMinimized,
                    colors = palette.outlinedActionColors(),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("unsaved_minimize_btn")
                ) {
                    Text("Biarkan di Minimize (Simpan di Cache)", fontSize = 11.5.sp)
                }
                OutlinedButton(
                    onClick = onDiscardAndProceed,
                    colors = palette.outlinedActionColors(),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("unsaved_discard_btn")
                ) {
                    Text("Tutup Tanpa Simpan", fontSize = 12.sp, color = palette.error)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = palette.dark)
            }
        }
    )
}
