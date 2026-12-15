package dev.bagja.alisagit

import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.model.NotificationDurationMode
import dev.bagja.alisagit.data.model.NotificationPosition
import dev.bagja.alisagit.data.model.NotificationStyleMode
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

    @Test
    fun exportAndMergePreservesAccelerationPercentAndLogTxtSettings() {
        val original = AppConfigEntity(
            enableSmartIncrementalRefresh = false,
            enableRefreshPercentLimit = true,
            refreshLoadPercent = 42,
            enableFastVirtualizedLogs = false,
            enableErrorFirstLogSummary = true,
            enableLogTxtDownload = false,
            confirmLogTxtTwoPart = false,
            logTxtIncludeRepoName = false,
            logTxtIncludeBuildName = true,
            logTxtDefaultErrorOnly = false
        )

        val json = ConfigBackupManager.exportToJson(original, emptyList())
        val parsed = ConfigBackupManager.parseBackupJson(json).getOrThrow()

        assertFalse(parsed.enableSmartIncrementalRefresh)
        assertTrue(parsed.enableRefreshPercentLimit)
        assertEquals(42, parsed.refreshLoadPercent)
        assertFalse(parsed.enableFastVirtualizedLogs)
        assertTrue(parsed.enableErrorFirstLogSummary)
        assertFalse(parsed.enableLogTxtDownload)
        assertFalse(parsed.confirmLogTxtTwoPart)
        assertFalse(parsed.logTxtIncludeRepoName)
        assertTrue(parsed.logTxtIncludeBuildName)
        assertFalse(parsed.logTxtDefaultErrorOnly)

        val merged = ConfigBackupManager.mergeBackupIntoConfig(AppConfigEntity(), parsed)
        assertEquals(42, merged.refreshLoadPercent)
        assertFalse(merged.confirmLogTxtTwoPart)
        assertFalse(merged.logTxtIncludeRepoName)
        assertFalse(merged.logTxtDefaultErrorOnly)
    }

    @Test
    fun parseClampsRefreshLoadPercentToOneThroughHundred() {
        val tooLow = ConfigBackupManager.parseBackupJson(
            ConfigBackupManager.exportToJson(AppConfigEntity(refreshLoadPercent = -5), emptyList())
        ).getOrThrow()
        val tooHigh = ConfigBackupManager.parseBackupJson(
            ConfigBackupManager.exportToJson(AppConfigEntity(refreshLoadPercent = 250), emptyList())
        ).getOrThrow()

        assertEquals(1, tooLow.refreshLoadPercent)
        assertEquals(100, tooHigh.refreshLoadPercent)
    }

    @Test
    fun exportAndMergePreservesUploadAndAboutCheckboxPreferences() {
        val original = AppConfigEntity(
            confirmZipArchiveChoice = false,
            defaultExtractZipWhenPromptOff = false,
            enableWrapToFolderAction = false,
            enableInlineUploadFileManager = false,
            enableAboutMenuShortcut = false,
            showAboutBaseInspirationCard = false
        )

        val json = ConfigBackupManager.exportToJson(original, emptyList())
        val parsed = ConfigBackupManager.parseBackupJson(json).getOrThrow()

        assertFalse(parsed.confirmZipArchiveChoice)
        assertFalse(parsed.defaultExtractZipWhenPromptOff)
        assertFalse(parsed.enableWrapToFolderAction)
        assertFalse(parsed.enableInlineUploadFileManager)
        assertFalse(parsed.enableAboutMenuShortcut)
        assertFalse(parsed.showAboutBaseInspirationCard)

        val merged = ConfigBackupManager.mergeBackupIntoConfig(AppConfigEntity(), parsed)
        assertFalse(merged.confirmZipArchiveChoice)
        assertFalse(merged.defaultExtractZipWhenPromptOff)
        assertFalse(merged.enableWrapToFolderAction)
        assertFalse(merged.enableInlineUploadFileManager)
        assertFalse(merged.enableAboutMenuShortcut)
        assertFalse(merged.showAboutBaseInspirationCard)
    }

    @Test
    fun exportAndMergePreservesNotificationToastEnginePreferences() {
        val original = AppConfigEntity(
            notificationStyleMode = NotificationStyleMode.LIQUID,
            notificationPosition = NotificationPosition.BOTTOM,
            notificationDurationMode = NotificationDurationMode.LONG_6000,
            enableFloatingToastEngine = false,
            enableToastHaptic = false,
            enableParallelNativeToast = true,
            enableBackgroundCriticalNativeToast = false,
            enableToastDetailedInfo = false,
            enableHttpErrorFloatingToast = false
        )

        val json = ConfigBackupManager.exportToJson(original, emptyList())
        val parsed = ConfigBackupManager.parseBackupJson(json).getOrThrow()

        assertEquals(NotificationStyleMode.LIQUID.name, parsed.notificationStyleMode)
        assertEquals(NotificationPosition.BOTTOM.name, parsed.notificationPosition)
        assertEquals(NotificationDurationMode.LONG_6000.name, parsed.notificationDurationMode)
        assertFalse(parsed.enableFloatingToastEngine)
        assertFalse(parsed.enableToastHaptic)
        assertTrue(parsed.enableParallelNativeToast)
        assertFalse(parsed.enableBackgroundCriticalNativeToast)
        assertFalse(parsed.enableToastDetailedInfo)
        assertFalse(parsed.enableHttpErrorFloatingToast)

        val merged = ConfigBackupManager.mergeBackupIntoConfig(AppConfigEntity(), parsed)
        assertEquals(NotificationStyleMode.LIQUID, merged.notificationStyleMode)
        assertEquals(NotificationPosition.BOTTOM, merged.notificationPosition)
        assertEquals(NotificationDurationMode.LONG_6000, merged.notificationDurationMode)
        assertFalse(merged.enableFloatingToastEngine)
        assertFalse(merged.enableToastHaptic)
        assertTrue(merged.enableParallelNativeToast)
        assertFalse(merged.enableBackgroundCriticalNativeToast)
        assertFalse(merged.enableToastDetailedInfo)
        assertFalse(merged.enableHttpErrorFloatingToast)
    }
}
