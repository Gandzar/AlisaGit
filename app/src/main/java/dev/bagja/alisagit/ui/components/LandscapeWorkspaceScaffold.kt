package dev.bagja.alisagit.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.bagja.alisagit.data.model.OrientationLayoutProfile
import dev.bagja.alisagit.data.model.RepoContentItem
import dev.bagja.alisagit.data.model.UserProfile
import dev.bagja.alisagit.data.model.WorkspacePanelType
import dev.bagja.alisagit.data.model.WorkspaceTabItem
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.screens.DashboardScreen
import dev.bagja.alisagit.ui.screens.RepoExplorerScreen
import dev.bagja.alisagit.ui.screens.UploadScreen
import dev.bagja.alisagit.util.SplitPaneSide
import dev.bagja.alisagit.util.WorkspaceState
import dev.bagja.alisagit.util.WorkspaceTabManager
import dev.bagja.alisagit.viewmodel.AppStateViewModel
import kotlinx.coroutines.launch

private data class PendingPanelSwitch(
    val side: SplitPaneSide,
    val targetPanel: WorkspacePanelType
)

private enum class PendingTabActionType {
    CLOSE,
    MINIMIZE
}

private data class PendingUnsavedAction(
    val tab: WorkspaceTabItem,
    val action: PendingTabActionType
)

@Composable
fun LandscapeSplitWorkspaceHost(
    appViewModel: AppStateViewModel,
    currentUser: UserProfile?,
    activeProfile: OrientationLayoutProfile,
    persistedTabsCache: List<WorkspaceTabItem>,
    onPersistTabsCache: (List<WorkspaceTabItem>) -> Unit,
    onSplitRatioCommit: (Float) -> Unit,
    onNavigateExternal: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    isFullScreen: Boolean = false,
    onUnsavedTabsChanged: (List<String>) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val toastController = LocalToastController.current
    val repository = appViewModel.repository

    var workspaceState by remember {
        val seed = WorkspaceTabManager.initialWorkspace(
            leftPanel = WorkspacePanelType.FILES,
            rightPanel = activeProfile.defaultSecondaryPanel
        )
        val merged = if (activeProfile.persistRecentTabsCache && persistedTabsCache.isNotEmpty()) {
            val existingIds = seed.tabs.map { it.id }.toSet()
            val extra = persistedTabsCache.filter { it.id !in existingIds }
            WorkspaceTabManager.trimState(
                seed.copy(tabs = seed.tabs + extra),
                activeProfile.maxRecentTabs
            )
        } else seed
        mutableStateOf(merged)
    }

    var activeEditorFile by remember { mutableStateOf<SplitEditorFilePayload?>(null) }
    var editorUnsaved by remember { mutableStateOf(false) }

    var showAddTabDialog by remember { mutableStateOf(false) }
    var pendingSwitch by remember { mutableStateOf<PendingPanelSwitch?>(null) }
    var pendingUnsaved by remember { mutableStateOf<PendingUnsavedAction?>(null) }

    LaunchedEffect(workspaceState.tabs, activeProfile.persistRecentTabsCache) {
        if (activeProfile.persistRecentTabsCache) {
            val trimmed = WorkspaceTabManager.trimState(workspaceState, activeProfile.maxRecentTabs)
            onPersistTabsCache(trimmed.tabs)
        }
    }

    LaunchedEffect(workspaceState.tabs, editorUnsaved) {
        val titles = workspaceState.tabs.filter { it.hasUnsavedChanges }.map { it.title }.distinct()
        onUnsavedTabsChanged(titles)
    }

    fun warnUnsavedDynamic(tab: WorkspaceTabItem) {
        if (activeProfile.enableUnsavedDynamicNotification) {
            toastController.notify(
                title = "Perubahan Belum Disimpan",
                message = "Editan di ${tab.title} disimpan sementara — ketuk untuk buka kembali",
                type = ToastType.WARNING,
                durationMs = 5000L,
                onRetry = {
                    workspaceState = WorkspaceTabManager.restoreTab(
                        state = workspaceState,
                        tabId = tab.id,
                        preferredSide = SplitPaneSide.RIGHT,
                        maxRecentTabs = activeProfile.maxRecentTabs
                    )
                }
            )
        }
    }

    fun openPanelAsTab(panel: WorkspacePanelType) {
        val tabId = "tab_${panel.name.lowercase()}"
        val tab = WorkspaceTabItem(
            id = tabId,
            panelType = panel,
            title = panel.shortLabel,
            subtitle = panel.label
        )
        workspaceState = WorkspaceTabManager.openTab(
            state = workspaceState,
            item = tab,
            minimizeWhenFull = activeProfile.enableMinimizeToTopBar,
            maxRecentTabs = activeProfile.maxRecentTabs
        )
    }

    fun openFileInSplitEditor(
        owner: String,
        repo: String,
        branch: String,
        item: RepoContentItem,
        bytes: ByteArray
    ) {
        val payload = SplitEditorFilePayload.fromBytes(owner, repo, branch, item, bytes)
        activeEditorFile = payload
        editorUnsaved = false
        val editorTab = WorkspaceTabItem(
            id = "tab_editor_preview",
            panelType = WorkspacePanelType.EDITOR_PREVIEW,
            title = item.name,
            subtitle = "${item.path}",
            targetPath = item.path,
            hasUnsavedChanges = false
        )
        val alreadyOnSide = workspaceState.leftTab?.panelType == WorkspacePanelType.EDITOR_PREVIEW ||
            workspaceState.rightTab?.panelType == WorkspacePanelType.EDITOR_PREVIEW
        workspaceState = if (alreadyOnSide) {
            WorkspaceTabManager.openTab(
                state = workspaceState,
                item = editorTab,
                minimizeWhenFull = activeProfile.enableMinimizeToTopBar,
                maxRecentTabs = activeProfile.maxRecentTabs
            )
        } else {
            val nextWithTab = workspaceState.copy(
                tabs = workspaceState.tabs.filterNot { it.id == editorTab.id } + editorTab
            )
            if (activeProfile.enableMinimizeToTopBar && nextWithTab.leftTabId != null && nextWithTab.rightTabId != null) {
                WorkspaceTabManager.openTab(
                    state = nextWithTab,
                    item = editorTab,
                    minimizeWhenFull = true,
                    maxRecentTabs = activeProfile.maxRecentTabs
                )
            } else {
                WorkspaceTabManager.dockTab(
                    state = nextWithTab,
                    tabId = editorTab.id,
                    side = SplitPaneSide.RIGHT,
                    maxRecentTabs = activeProfile.maxRecentTabs
                )
            }
        }
    }

    fun saveEditorFile(onDone: (() -> Unit)? = null) {
        val payload = activeEditorFile ?: return
        if (payload.isImage || payload.isBinaryOther) return
        activeEditorFile = payload.copy(isSaving = true)
        scope.launch {
            repository.createOrUpdateFile(
                owner = payload.owner,
                repo = payload.repo,
                path = payload.item.path,
                contentBase64 = payload.toBase64(),
                commitMessage = "Update ${payload.item.name} via AlisaGit Split-View",
                sha = payload.item.sha,
                branch = payload.branch
            ).fold(
                onSuccess = {
                    activeEditorFile = payload.copy(isSaving = false)
                    editorUnsaved = false
                    workspaceState = WorkspaceTabManager.updateTabDraft(
                        state = workspaceState,
                        tabId = "tab_editor_preview",
                        hasUnsaved = false,
                        draftContent = payload.currentText
                    )
                    toastController.showSuccess("${payload.item.name} tersimpan ke GitHub")
                    onDone?.invoke()
                },
                onFailure = { err ->
                    activeEditorFile = payload.copy(isSaving = false)
                    toastController.showError("Gagal simpan ${payload.item.name}: ${err.localizedMessage}")
                }
            )
        }
    }

    fun executeSwitchPanel(side: SplitPaneSide, targetPanel: WorkspacePanelType) {
        val tabId = "tab_${targetPanel.name.lowercase()}"
        val exists = workspaceState.tabs.any { it.id == tabId }
        val base = if (exists) workspaceState else workspaceState.copy(
            tabs = workspaceState.tabs + WorkspaceTabItem(
                id = tabId,
                panelType = targetPanel,
                title = targetPanel.shortLabel,
                subtitle = targetPanel.label
            )
        )
        workspaceState = WorkspaceTabManager.dockTab(
            state = base,
            tabId = tabId,
            side = side,
            maxRecentTabs = activeProfile.maxRecentTabs
        )
    }

    fun requestCloseTab(tab: WorkspaceTabItem) {
        if (tab.hasUnsavedChanges) {
            pendingUnsaved = PendingUnsavedAction(tab, PendingTabActionType.CLOSE)
        } else {
            workspaceState = WorkspaceTabManager.removeTab(workspaceState, tab.id)
        }
    }

    fun requestMinimizeTab(tab: WorkspaceTabItem) {
        if (tab.hasUnsavedChanges) {
            warnUnsavedDynamic(tab)
        }
        workspaceState = WorkspaceTabManager.minimizeTab(
            state = workspaceState,
            tabId = tab.id,
            maxRecentTabs = activeProfile.maxRecentTabs
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = !isFullScreen && (activeProfile.enableMinimizeToTopBar || workspaceState.minimizedTabs.isNotEmpty()),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            MinimizedTabsStrip(
                minimizedTabs = workspaceState.minimizedTabs,
                totalTabCount = listOfNotNull(workspaceState.leftTabId, workspaceState.rightTabId).size,
                onRestoreTab = { tab ->
                    workspaceState = WorkspaceTabManager.restoreTab(
                        state = workspaceState,
                        tabId = tab.id,
                        preferredSide = SplitPaneSide.RIGHT,
                        maxRecentTabs = activeProfile.maxRecentTabs
                    )
                },
                onCloseTab = ::requestCloseTab,
                onTogglePin = { tab ->
                    workspaceState = WorkspaceTabManager.togglePin(workspaceState, tab.id)
                },
                onAddTabClick = { showAddTabDialog = true },
                onClearUnpinned = {
                    workspaceState = WorkspaceTabManager.clearUnpinnedMinimized(workspaceState)
                    toastController.showInfo("Recent tabs tanpa pin dibersihkan")
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        SplitViewWorkspace(
            workspaceState = workspaceState,
            splitRatio = activeProfile.splitRatio,
            enabledPanels = activeProfile.enabledSecondaryPanels,
            onSplitRatioCommit = onSplitRatioCommit,
            onRequestSwitchPanel = { side, target ->
                val current = if (side == SplitPaneSide.LEFT) workspaceState.leftTab else workspaceState.rightTab
                if (current == null) {
                    executeSwitchPanel(side, target)
                } else {
                    pendingSwitch = PendingPanelSwitch(side, target)
                }
            },
            onRequestMinimizeTab = ::requestMinimizeTab,
            onRequestCloseTab = ::requestCloseTab,
            onDockCenterTab = { side ->
                val center = workspaceState.centerFocusTab ?: return@SplitViewWorkspace
                val replaced = if (side == SplitPaneSide.LEFT) workspaceState.leftTab else workspaceState.rightTab
                if (replaced?.hasUnsavedChanges == true) {
                    warnUnsavedDynamic(replaced)
                }
                workspaceState = WorkspaceTabManager.dockTab(
                    state = workspaceState,
                    tabId = center.id,
                    side = side,
                    maxRecentTabs = activeProfile.maxRecentTabs
                )
            },
            onDismissCenterToMinimize = {
                val center = workspaceState.centerFocusTab ?: return@SplitViewWorkspace
                requestMinimizeTab(center)
            },
            renderPanelContent = { tab, _ ->
                when (tab.panelType) {
                    WorkspacePanelType.FILES -> RepoExplorerScreen(
                        appViewModel = appViewModel,
                        currentUser = currentUser,
                        onNavigate = onNavigateExternal,
                        isCompactLandscape = true,
                        alwaysShowItemCheckboxes = true,
                        onOpenFileInSplitEditor = ::openFileInSplitEditor
                    )
                    WorkspacePanelType.UPLOADER -> UploadScreen(
                        appViewModel = appViewModel,
                        currentUser = currentUser,
                        onNavigate = onNavigateExternal
                    )
                    WorkspacePanelType.DASHBOARD -> DashboardScreen(
                        appViewModel = appViewModel,
                        currentUser = currentUser,
                        onNavigate = onNavigateExternal
                    )
                    WorkspacePanelType.EDITOR_PREVIEW -> EmbeddedEditorPreviewPanel(
                        filePayload = activeEditorFile,
                        hasUnsavedChanges = editorUnsaved,
                        onTextChange = { nextText ->
                            val prev = activeEditorFile ?: return@EmbeddedEditorPreviewPanel
                            activeEditorFile = prev.copy(currentText = nextText)
                            editorUnsaved = true
                            workspaceState = WorkspaceTabManager.updateTabDraft(
                                state = workspaceState,
                                tabId = "tab_editor_preview",
                                hasUnsaved = true,
                                draftContent = nextText
                            )
                        },
                        onSaveToGitHub = { saveEditorFile() },
                        onClearFile = {
                            if (editorUnsaved) {
                                val editorTab = workspaceState.tabs.firstOrNull { it.id == "tab_editor_preview" }
                                if (editorTab != null) {
                                    pendingUnsaved = PendingUnsavedAction(editorTab, PendingTabActionType.CLOSE)
                                }
                            } else {
                                activeEditorFile = null
                                editorUnsaved = false
                            }
                        }
                    )
                    WorkspacePanelType.QUICK_MENU -> QuickMenuWorkspacePanel(
                        onNavigate = onNavigateExternal
                    )
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
    }

    if (showAddTabDialog) {
        AddWorkspaceTabDialog(
            enabledPanels = activeProfile.enabledSecondaryPanels,
            onSelectPanel = ::openPanelAsTab,
            onDismiss = { showAddTabDialog = false }
        )
    }

    pendingSwitch?.let { req ->
        val fromTab = if (req.side == SplitPaneSide.LEFT) workspaceState.leftTab else workspaceState.rightTab
        SwitchPanelConfirmDialog(
            side = req.side,
            fromLabel = fromTab?.title ?: "Kosong",
            toLabel = req.targetPanel.label,
            onConfirm = {
                if (fromTab?.hasUnsavedChanges == true) {
                    warnUnsavedDynamic(fromTab)
                }
                executeSwitchPanel(req.side, req.targetPanel)
                pendingSwitch = null
            },
            onDismiss = { pendingSwitch = null }
        )
    }

    pendingUnsaved?.let { req ->
        val isEditor = req.tab.panelType == WorkspacePanelType.EDITOR_PREVIEW &&
            activeEditorFile != null &&
            activeEditorFile?.isImage == false &&
            activeEditorFile?.isBinaryOther == false
        UnsavedTabProtectionDialog(
            tabTitle = req.tab.title,
            canSaveDirectly = isEditor,
            onSaveAndProceed = {
                pendingUnsaved = null
                saveEditorFile {
                    if (req.action == PendingTabActionType.CLOSE) {
                        workspaceState = WorkspaceTabManager.removeTab(workspaceState, req.tab.id)
                        if (isEditor) activeEditorFile = null
                    } else {
                        workspaceState = WorkspaceTabManager.minimizeTab(
                            workspaceState, req.tab.id, activeProfile.maxRecentTabs
                        )
                    }
                }
            },
            onKeepMinimized = {
                pendingUnsaved = null
                warnUnsavedDynamic(req.tab)
                workspaceState = WorkspaceTabManager.minimizeTab(
                    workspaceState, req.tab.id, activeProfile.maxRecentTabs
                )
            },
            onDiscardAndProceed = {
                pendingUnsaved = null
                if (req.tab.panelType == WorkspacePanelType.EDITOR_PREVIEW) {
                    activeEditorFile = null
                    editorUnsaved = false
                }
                workspaceState = WorkspaceTabManager.removeTab(workspaceState, req.tab.id)
            },
            onDismiss = { pendingUnsaved = null }
        )
    }
}
