package dev.bagja.alisagit.util

import dev.bagja.alisagit.data.model.NavBarPosition
import dev.bagja.alisagit.data.model.OrientationLayoutProfile
import dev.bagja.alisagit.data.model.UiDensity
import dev.bagja.alisagit.data.model.WorkspacePanelType
import dev.bagja.alisagit.data.model.WorkspaceTabItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceTabManagerTest {

    @Test
    fun `portrait and landscape defaults remain independent`() {
        val portrait = OrientationLayoutProfile.defaultPortrait()
        val landscape = OrientationLayoutProfile.defaultLandscape()

        assertEquals(1.0f, portrait.fontScale, 0.001f)
        assertEquals(1.0f, portrait.uiScale, 0.001f)
        assertEquals(UiDensity.NYAMAN, portrait.uiDensity)
        assertEquals(NavBarPosition.BOTTOM_BAR, portrait.navPosition)
        assertFalse(portrait.enableSplitView)
        assertFalse(portrait.enableNavigationRail)

        assertEquals(0.90f, landscape.fontScale, 0.001f)
        assertEquals(0.90f, landscape.uiScale, 0.001f)
        assertEquals(UiDensity.COMPACT, landscape.uiDensity)
        assertEquals(NavBarPosition.LEFT_RAIL, landscape.navPosition)
        assertTrue(landscape.enableSplitView)
        assertTrue(landscape.enableNavigationRail)
    }

    @Test
    fun `sanitized clamps scales splitRatio and ensures non-empty enabled panels`() {
        val dirty = OrientationLayoutProfile(
            fontScale = 2.5f,
            uiScale = 0.2f,
            splitRatio = 0.95f,
            maxRecentTabs = 99,
            enabledSecondaryPanels = emptyList(),
            defaultSecondaryPanel = WorkspacePanelType.QUICK_MENU
        )
        val clean = dirty.sanitized()
        assertEquals(1.30f, clean.fontScale, 0.001f)
        assertEquals(0.85f, clean.uiScale, 0.001f)
        assertEquals(0.70f, clean.splitRatio, 0.001f)
        assertEquals(5, clean.maxRecentTabs)
        assertEquals(listOf(WorkspacePanelType.EDITOR_PREVIEW), clean.enabledSecondaryPanels)
        assertEquals(WorkspacePanelType.EDITOR_PREVIEW, clean.defaultSecondaryPanel)
    }

    @Test
    fun `openTab displays center pop-in when both panels full and dockTab minimizes previous`() {
        val initial = WorkspaceTabManager.initialWorkspace(
            leftPanel = WorkspacePanelType.FILES,
            rightPanel = WorkspacePanelType.EDITOR_PREVIEW
        )
        val uploaderTab = WorkspaceTabItem(
            id = "tab_uploader",
            panelType = WorkspacePanelType.UPLOADER,
            title = "Uploader"
        )

        val withCenter = WorkspaceTabManager.openTab(initial, uploaderTab, minimizeWhenFull = true)
        assertEquals("tab_uploader", withCenter.centerFocusTabId)
        assertEquals("tab_files", withCenter.leftTabId)
        assertEquals("tab_editor_preview", withCenter.rightTabId)

        val docked = WorkspaceTabManager.dockTab(withCenter, "tab_uploader", SplitPaneSide.RIGHT)
        assertNull(docked.centerFocusTabId)
        assertEquals("tab_uploader", docked.rightTabId)
        assertEquals(listOf("tab_editor_preview"), docked.minimizedTabs.map { it.id })
    }

    @Test
    fun `minimize and restore preserve unsaved flag and draft content`() {
        val initial = WorkspaceTabManager.initialWorkspace()
        val withDraft = WorkspaceTabManager.updateTabDraft(
            state = initial,
            tabId = "tab_editor_preview",
            hasUnsaved = true,
            draftContent = "hello world"
        )

        val minimized = WorkspaceTabManager.minimizeTab(withDraft, "tab_editor_preview")
        assertNull(minimized.rightTabId)
        val pill = minimized.minimizedTabs.firstOrNull { it.id == "tab_editor_preview" }
        assertNotNull(pill)
        assertTrue(pill!!.hasUnsavedChanges)
        assertEquals("hello world", pill.draftContent)

        val restored = WorkspaceTabManager.restoreTab(minimized, "tab_editor_preview", SplitPaneSide.RIGHT)
        assertEquals("tab_editor_preview", restored.rightTabId)
        assertEquals("hello world", restored.rightTab?.draftContent)
        assertTrue(restored.rightTab?.hasUnsavedChanges == true)
    }

    @Test
    fun `trimState evicts oldest normal minimized tabs without touching pinned or unsaved`() {
        val initial = WorkspaceTabManager.initialWorkspace()
        val extras = listOf(
            WorkspaceTabItem("old_normal", WorkspacePanelType.UPLOADER, "Old", lastActiveAt = 10L),
            WorkspaceTabItem("pinned_old", WorkspacePanelType.DASHBOARD, "Pin", isPinned = true, lastActiveAt = 1L),
            WorkspaceTabItem("unsaved_old", WorkspacePanelType.QUICK_MENU, "Dirty", hasUnsavedChanges = true, lastActiveAt = 2L),
            WorkspaceTabItem("mid_normal", WorkspacePanelType.UPLOADER, "Mid", lastActiveAt = 20L),
            WorkspaceTabItem("new_normal", WorkspacePanelType.DASHBOARD, "New", lastActiveAt = 30L)
        )
        val state = initial.copy(tabs = initial.tabs + extras)

        val trimmed = WorkspaceTabManager.trimState(state, maxRecentTabs = 3)
        val remainingMinIds = trimmed.minimizedTabs.map { it.id }.toSet()

        assertTrue("pinned_old" in remainingMinIds)
        assertTrue("unsaved_old" in remainingMinIds)
        assertTrue("new_normal" in remainingMinIds)
        assertEquals(3, remainingMinIds.size)

        val unlimited = WorkspaceTabManager.trimState(state, maxRecentTabs = 0)
        assertEquals(5, unlimited.minimizedTabs.size)
    }

    @Test
    fun `clearUnpinnedMinimized keeps docked pinned and unsaved tabs`() {
        val initial = WorkspaceTabManager.initialWorkspace()
        val extras = listOf(
            WorkspaceTabItem("t1", WorkspacePanelType.UPLOADER, "T1"),
            WorkspaceTabItem("t2", WorkspacePanelType.DASHBOARD, "T2", isPinned = true),
            WorkspaceTabItem("t3", WorkspacePanelType.QUICK_MENU, "T3", hasUnsavedChanges = true)
        )
        val cleared = WorkspaceTabManager.clearUnpinnedMinimized(initial.copy(tabs = initial.tabs + extras))
        val ids = cleared.tabs.map { it.id }.toSet()

        assertEquals(setOf("tab_files", "tab_editor_preview", "t2", "t3"), ids)
    }

    @Test
    fun `fullscreen immersive config defaults are all enabled`() {
        val cfg = dev.bagja.alisagit.data.database.AppConfigEntity()
        assertTrue(cfg.enableHamburgerLongPressFullscreen)
        assertTrue(cfg.hideSystemBarsInFullscreen)
        assertTrue(cfg.enableFullscreenDynamicNotification)
        assertTrue(cfg.fsShowAllTabsPortrait)
        assertTrue(cfg.fsShowAllTabsLandscape)
        assertTrue("cicd" in cfg.fsVisibleTabKeys)
        assertTrue("files" in cfg.fsVisibleTabKeys)
        assertTrue("upload" in cfg.fsVisibleTabKeys)
        assertEquals(9, cfg.fsVisibleTabKeys.size)
    }
}
