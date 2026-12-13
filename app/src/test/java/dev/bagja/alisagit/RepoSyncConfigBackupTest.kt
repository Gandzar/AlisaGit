package dev.bagja.alisagit

import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.util.ConfigBackupManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoSyncConfigBackupTest {

    @Test
    fun exportAndMergePreservesRepoSyncAndAutoRefreshPreferences() {
        val original = AppConfigEntity(
            enableGlobalRepoSync = false,
            enableAutoRefreshOnRepoSelect = true,
            enableAutoRefreshOnPickerOpen = false,
            enableAutoRefreshOnTabSwitch = true,
            enableRememberLastRepo = false,
            syncUploaderToExistingMode = false,
            repoAutoRefreshCooldownSec = 30,
            lastSelectedRepoFullName = "kruzen/alisagit-app"
        )

        val json = ConfigBackupManager.exportToJson(original, emptyList())
        val parsed = ConfigBackupManager.parseBackupJson(json).getOrThrow()

        assertEquals(2, parsed.version)
        assertFalse(parsed.enableGlobalRepoSync)
        assertTrue(parsed.enableAutoRefreshOnRepoSelect)
        assertFalse(parsed.enableAutoRefreshOnPickerOpen)
        assertTrue(parsed.enableAutoRefreshOnTabSwitch)
        assertFalse(parsed.enableRememberLastRepo)
        assertFalse(parsed.syncUploaderToExistingMode)
        assertEquals(30, parsed.repoAutoRefreshCooldownSec)
        assertEquals("kruzen/alisagit-app", parsed.lastSelectedRepoFullName)

        val merged = ConfigBackupManager.mergeBackupIntoConfig(AppConfigEntity(), parsed)
        assertFalse(merged.enableGlobalRepoSync)
        assertEquals(30, merged.repoAutoRefreshCooldownSec)
        assertEquals("kruzen/alisagit-app", merged.lastSelectedRepoFullName)
    }

    @Test
    fun parseClampsOutOfRangeCooldownSeconds() {
        val extreme = AppConfigEntity(repoAutoRefreshCooldownSec = 999)
        val json = ConfigBackupManager.exportToJson(extreme, emptyList())
        val parsed = ConfigBackupManager.parseBackupJson(json).getOrThrow()

        assertEquals(120, parsed.repoAutoRefreshCooldownSec)
    }
}
