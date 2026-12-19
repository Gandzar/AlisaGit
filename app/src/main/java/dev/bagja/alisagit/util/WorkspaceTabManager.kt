package dev.bagja.alisagit.util

import dev.bagja.alisagit.data.model.WorkspacePanelType
import dev.bagja.alisagit.data.model.WorkspaceTabItem

enum class SplitPaneSide {
    LEFT,
    RIGHT
}

data class WorkspaceState(
    val tabs: List<WorkspaceTabItem> = emptyList(),
    val leftTabId: String? = null,
    val rightTabId: String? = null,
    val centerFocusTabId: String? = null
) {
    val leftTab: WorkspaceTabItem?
        get() = tabs.firstOrNull { it.id == leftTabId }

    val rightTab: WorkspaceTabItem?
        get() = tabs.firstOrNull { it.id == rightTabId }

    val centerFocusTab: WorkspaceTabItem?
        get() = tabs.firstOrNull { it.id == centerFocusTabId }

    val minimizedTabs: List<WorkspaceTabItem>
        get() = tabs.filter { it.id != leftTabId && it.id != rightTabId && it.id != centerFocusTabId }
            .sortedWith(compareByDescending<WorkspaceTabItem> { it.isPinned }.thenByDescending { it.lastActiveAt })
}

object WorkspaceTabManager {

    fun initialWorkspace(
        leftPanel: WorkspacePanelType = WorkspacePanelType.FILES,
        rightPanel: WorkspacePanelType = WorkspacePanelType.EDITOR_PREVIEW
    ): WorkspaceState {
        val now = System.currentTimeMillis()
        val left = WorkspaceTabItem(
            id = "tab_${leftPanel.name.lowercase()}",
            panelType = leftPanel,
            title = leftPanel.shortLabel,
            subtitle = leftPanel.label,
            lastActiveAt = now
        )
        val right = WorkspaceTabItem(
            id = "tab_${rightPanel.name.lowercase()}",
            panelType = rightPanel,
            title = rightPanel.shortLabel,
            subtitle = rightPanel.label,
            lastActiveAt = now - 1
        )
        return WorkspaceState(
            tabs = listOf(left, right),
            leftTabId = left.id,
            rightTabId = right.id,
            centerFocusTabId = null
        )
    }

    /**
     * Opens a new or existing tab.
     * - If already docked in left/right, updates timestamp and returns unchanged docking.
     * - If both panels are full and [minimizeWhenFull] is true, presents the new tab in
     *   center pop-in focus so the user can inspect or dock it without losing either panel.
     */
    fun openTab(
        state: WorkspaceState,
        item: WorkspaceTabItem,
        minimizeWhenFull: Boolean = true,
        maxRecentTabs: Int = 5,
        nowMs: Long = System.currentTimeMillis()
    ): WorkspaceState {
        val updatedItem = item.copy(lastActiveAt = nowMs)
        val existingIdx = state.tabs.indexOfFirst { it.id == item.id }
        val nextTabs = if (existingIdx >= 0) {
            state.tabs.toMutableList().apply {
                val prev = this[existingIdx]
                this[existingIdx] = prev.copy(
                    title = updatedItem.title,
                    subtitle = updatedItem.subtitle.ifBlank { prev.subtitle },
                    targetPath = updatedItem.targetPath ?: prev.targetPath,
                    lastActiveAt = nowMs
                )
            }
        } else {
            state.tabs + updatedItem
        }

        if (state.leftTabId == item.id || state.rightTabId == item.id) {
            return state.copy(tabs = nextTabs, centerFocusTabId = null)
        }
        if (state.leftTabId == null) {
            return trimState(state.copy(tabs = nextTabs, leftTabId = item.id, centerFocusTabId = null), maxRecentTabs)
        }
        if (state.rightTabId == null) {
            return trimState(state.copy(tabs = nextTabs, rightTabId = item.id, centerFocusTabId = null), maxRecentTabs)
        }

        return if (minimizeWhenFull) {
            trimState(state.copy(tabs = nextTabs, centerFocusTabId = item.id), maxRecentTabs)
        } else {
            trimState(state.copy(tabs = nextTabs, rightTabId = item.id, centerFocusTabId = null), maxRecentTabs)
        }
    }

    /**
     * Docks [tabId] into [side]. The previously docked tab on that side automatically shrinks
     * into the minimized/recent tabs strip with its state preserved.
     */
    fun dockTab(
        state: WorkspaceState,
        tabId: String,
        side: SplitPaneSide,
        maxRecentTabs: Int = 5,
        nowMs: Long = System.currentTimeMillis()
    ): WorkspaceState {
        if (state.tabs.none { it.id == tabId }) return state
        val touchedTabs = state.tabs.map { if (it.id == tabId) it.copy(lastActiveAt = nowMs) else it }
        val next = when (side) {
            SplitPaneSide.LEFT -> {
                val newRight = if (state.rightTabId == tabId) state.leftTabId else state.rightTabId
                state.copy(
                    tabs = touchedTabs,
                    leftTabId = tabId,
                    rightTabId = newRight,
                    centerFocusTabId = if (state.centerFocusTabId == tabId) null else state.centerFocusTabId
                )
            }
            SplitPaneSide.RIGHT -> {
                val newLeft = if (state.leftTabId == tabId) state.rightTabId else state.leftTabId
                state.copy(
                    tabs = touchedTabs,
                    leftTabId = newLeft,
                    rightTabId = tabId,
                    centerFocusTabId = if (state.centerFocusTabId == tabId) null else state.centerFocusTabId
                )
            }
        }
        return trimState(next, maxRecentTabs)
    }

    fun minimizeTab(
        state: WorkspaceState,
        tabId: String,
        maxRecentTabs: Int = 5,
        nowMs: Long = System.currentTimeMillis()
    ): WorkspaceState {
        val touched = state.tabs.map { if (it.id == tabId) it.copy(lastActiveAt = nowMs) else it }
        return trimState(
            state.copy(
                tabs = touched,
                leftTabId = if (state.leftTabId == tabId) null else state.leftTabId,
                rightTabId = if (state.rightTabId == tabId) null else state.rightTabId,
                centerFocusTabId = if (state.centerFocusTabId == tabId) null else state.centerFocusTabId
            ),
            maxRecentTabs
        )
    }

    fun restoreTab(
        state: WorkspaceState,
        tabId: String,
        preferredSide: SplitPaneSide = SplitPaneSide.RIGHT,
        maxRecentTabs: Int = 5,
        nowMs: Long = System.currentTimeMillis()
    ): WorkspaceState = dockTab(state, tabId, preferredSide, maxRecentTabs, nowMs)

    fun removeTab(state: WorkspaceState, tabId: String): WorkspaceState {
        val remaining = state.tabs.filterNot { it.id == tabId }
        val nextLeft = if (state.leftTabId == tabId) {
            remaining.firstOrNull { it.id != state.rightTabId }?.id
        } else state.leftTabId
        val nextRight = if (state.rightTabId == tabId) {
            remaining.firstOrNull { it.id != nextLeft }?.id
        } else state.rightTabId
        val nextCenter = if (state.centerFocusTabId == tabId) null else state.centerFocusTabId
        return state.copy(
            tabs = remaining,
            leftTabId = nextLeft,
            rightTabId = nextRight,
            centerFocusTabId = nextCenter
        )
    }

    /**
     * Clears all unpinned minimized/recent tabs (never destroys currently docked or unsaved tabs).
     */
    fun clearUnpinnedMinimized(state: WorkspaceState): WorkspaceState {
        val keepIds = buildSet {
            state.leftTabId?.let(::add)
            state.rightTabId?.let(::add)
            state.centerFocusTabId?.let(::add)
            state.tabs.filter { it.isPinned || it.hasUnsavedChanges }.forEach { add(it.id) }
        }
        return state.copy(tabs = state.tabs.filter { it.id in keepIds })
    }

    fun togglePin(state: WorkspaceState, tabId: String): WorkspaceState {
        return state.copy(
            tabs = state.tabs.map { if (it.id == tabId) it.copy(isPinned = !it.isPinned) else it }
        )
    }

    fun updateTabDraft(
        state: WorkspaceState,
        tabId: String,
        hasUnsaved: Boolean,
        draftContent: String? = null
    ): WorkspaceState {
        return state.copy(
            tabs = state.tabs.map {
                if (it.id == tabId) {
                    it.copy(
                        hasUnsavedChanges = hasUnsaved,
                        draftContent = draftContent ?: it.draftContent
                    )
                } else it
            }
        )
    }

    /**
     * Trims oldest minimized tabs beyond [maxRecentTabs] (0 = unlimited).
     * Never evicts docked, center-focused, pinned, or unsaved tabs.
     */
    fun trimState(state: WorkspaceState, maxRecentTabs: Int): WorkspaceState {
        if (maxRecentTabs <= 0) return state
        val minimized = state.tabs
            .filter { it.id != state.leftTabId && it.id != state.rightTabId && it.id != state.centerFocusTabId }
        if (minimized.size <= maxRecentTabs) return state

        val evictable = minimized
            .filter { !it.isPinned && !it.hasUnsavedChanges }
            .sortedBy { it.lastActiveAt }

        val toRemoveCount = minimized.size - maxRecentTabs
        val removeIds = evictable.take(toRemoveCount).map { it.id }.toSet()
        if (removeIds.isEmpty()) return state
        return state.copy(tabs = state.tabs.filterNot { it.id in removeIds })
    }
}
