package dev.bagja.alisagit.util

import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.model.AppConfigBackupPayload
import dev.bagja.alisagit.data.model.NotificationDurationMode
import dev.bagja.alisagit.data.model.NotificationPosition
import dev.bagja.alisagit.data.model.NotificationStyleMode
import dev.bagja.alisagit.data.model.RepoWebhookEntity
import com.google.gson.GsonBuilder

object ConfigBackupManager {

    private val gson = GsonBuilder().setPrettyPrinting().create()

    fun exportToJson(
        config: AppConfigEntity,
        webhooks: List<RepoWebhookEntity>
    ): String {
        val payload = AppConfigBackupPayload(
            version = 2,
            exportedAt = System.currentTimeMillis(),
            githubApiUrl = config.githubApiUrl,
            defaultBranch = config.defaultBranch,
            autoReadme = config.autoReadme,
            autoLicense = config.autoLicense,
            autoGitignore = config.autoGitignore,
            useFastHighSpeedEditor = config.useFastHighSpeedEditor,
            enableZipDeepEditor = config.enableZipDeepEditor,
            enableSystemNotifications = config.enableSystemNotifications,
            enableLogErrorAdvisor = config.enableLogErrorAdvisor,
            enableBranchCompare = config.enableBranchCompare,
            enableAutoInstallApk = config.enableAutoInstallApk,
            enableSmartGitignore = config.enableSmartGitignore,
            enableRateLimitPacer = config.enableRateLimitPacer,
            enableVercelWebhook = config.enableVercelWebhook,
            enableGlobalRepoSearch = config.enableGlobalRepoSearch,
            enableGlobalRepoSync = config.enableGlobalRepoSync,
            enableAutoRefreshOnRepoSelect = config.enableAutoRefreshOnRepoSelect,
            enableAutoRefreshOnPickerOpen = config.enableAutoRefreshOnPickerOpen,
            enableAutoRefreshOnTabSwitch = config.enableAutoRefreshOnTabSwitch,
            enableRememberLastRepo = config.enableRememberLastRepo,
            syncUploaderToExistingMode = config.syncUploaderToExistingMode,
            repoAutoRefreshCooldownSec = config.repoAutoRefreshCooldownSec,
            lastSelectedRepoFullName = config.lastSelectedRepoFullName,
            enableSmartIncrementalRefresh = config.enableSmartIncrementalRefresh,
            enableRefreshPercentLimit = config.enableRefreshPercentLimit,
            refreshLoadPercent = config.refreshLoadPercent.coerceIn(1, 100),
            enableFastVirtualizedLogs = config.enableFastVirtualizedLogs,
            enableErrorFirstLogSummary = config.enableErrorFirstLogSummary,
            enableLogTxtDownload = config.enableLogTxtDownload,
            confirmLogTxtTwoPart = config.confirmLogTxtTwoPart,
            logTxtIncludeRepoName = config.logTxtIncludeRepoName,
            logTxtIncludeBuildName = config.logTxtIncludeBuildName,
            logTxtDefaultErrorOnly = config.logTxtDefaultErrorOnly,
            confirmZipArchiveChoice = config.confirmZipArchiveChoice,
            defaultExtractZipWhenPromptOff = config.defaultExtractZipWhenPromptOff,
            enableWrapToFolderAction = config.enableWrapToFolderAction,
            enableInlineUploadFileManager = config.enableInlineUploadFileManager,
            enableAboutMenuShortcut = config.enableAboutMenuShortcut,
            showAboutBaseInspirationCard = config.showAboutBaseInspirationCard,
            notificationStyleMode = config.notificationStyleMode.name,
            notificationPosition = config.notificationPosition.name,
            notificationDurationMode = config.notificationDurationMode.name,
            enableFloatingToastEngine = config.enableFloatingToastEngine,
            enableToastHaptic = config.enableToastHaptic,
            enableParallelNativeToast = config.enableParallelNativeToast,
            enableBackgroundCriticalNativeToast = config.enableBackgroundCriticalNativeToast,
            enableToastDetailedInfo = config.enableToastDetailedInfo,
            enableHttpErrorFloatingToast = config.enableHttpErrorFloatingToast,
            themeSettings = config.themeSettings,
            webhooks = webhooks
        )
        return gson.toJson(payload)
    }

    fun parseBackupJson(jsonText: String): Result<AppConfigBackupPayload> {
        return runCatching {
            val cleaned = jsonText.trim()
            require(cleaned.startsWith("{")) { "Format file JSON backup tidak valid." }
            val parsed = gson.fromJson(cleaned, AppConfigBackupPayload::class.java)
                ?: throw IllegalArgumentException("Gagal membaca isi konfigurasi JSON.")
            val ts = parsed.themeSettings
            parsed.copy(
                githubApiUrl = parsed.githubApiUrl.ifBlank { "https://api.github.com/" },
                defaultBranch = parsed.defaultBranch.ifBlank { "main" },
                repoAutoRefreshCooldownSec = parsed.repoAutoRefreshCooldownSec.coerceIn(0, 120),
                refreshLoadPercent = parsed.refreshLoadPercent.coerceIn(1, 100),
                notificationStyleMode = NotificationStyleMode.fromNameOrId(parsed.notificationStyleMode).name,
                notificationPosition = NotificationPosition.fromNameOrId(parsed.notificationPosition).name,
                notificationDurationMode = NotificationDurationMode.fromNameOrId(parsed.notificationDurationMode).name,
                themeSettings = ts.copy(
                    fontScale = ts.fontScale.coerceIn(0.8f, 1.4f),
                    cornerRadiusDp = ts.cornerRadiusDp.coerceIn(6, 30),
                    nexoraThemeId = ts.nexoraThemeId.ifBlank { "LIQUID" },
                    nexoraDarkMode = ts.nexoraDarkMode.ifBlank { "SYSTEM" },
                    nexoraMotionLevel = ts.nexoraMotionLevel.ifBlank { "PREMIUM" },
                    nexoraCardAlpha = if (ts.nexoraCardAlpha <= 0f) 0.62f else ts.nexoraCardAlpha.coerceIn(0.30f, 0.95f),
                    nexoraGridColumns = if (ts.nexoraGridColumns <= 0) 3 else ts.nexoraGridColumns.coerceIn(2, 5)
                )
            )
        }
    }

    fun mergeBackupIntoConfig(
        current: AppConfigEntity,
        backup: AppConfigBackupPayload
    ): AppConfigEntity {
        return current.copy(
            githubApiUrl = backup.githubApiUrl,
            defaultBranch = backup.defaultBranch,
            autoReadme = backup.autoReadme,
            autoLicense = backup.autoLicense,
            autoGitignore = backup.autoGitignore,
            useFastHighSpeedEditor = backup.useFastHighSpeedEditor,
            enableZipDeepEditor = backup.enableZipDeepEditor,
            enableSystemNotifications = backup.enableSystemNotifications,
            enableLogErrorAdvisor = backup.enableLogErrorAdvisor,
            enableBranchCompare = backup.enableBranchCompare,
            enableAutoInstallApk = backup.enableAutoInstallApk,
            enableSmartGitignore = backup.enableSmartGitignore,
            enableRateLimitPacer = backup.enableRateLimitPacer,
            enableVercelWebhook = backup.enableVercelWebhook,
            enableGlobalRepoSearch = backup.enableGlobalRepoSearch,
            enableGlobalRepoSync = backup.enableGlobalRepoSync,
            enableAutoRefreshOnRepoSelect = backup.enableAutoRefreshOnRepoSelect,
            enableAutoRefreshOnPickerOpen = backup.enableAutoRefreshOnPickerOpen,
            enableAutoRefreshOnTabSwitch = backup.enableAutoRefreshOnTabSwitch,
            enableRememberLastRepo = backup.enableRememberLastRepo,
            syncUploaderToExistingMode = backup.syncUploaderToExistingMode,
            repoAutoRefreshCooldownSec = backup.repoAutoRefreshCooldownSec.coerceIn(0, 120),
            lastSelectedRepoFullName = backup.lastSelectedRepoFullName.ifBlank { current.lastSelectedRepoFullName },
            enableSmartIncrementalRefresh = backup.enableSmartIncrementalRefresh,
            enableRefreshPercentLimit = backup.enableRefreshPercentLimit,
            refreshLoadPercent = backup.refreshLoadPercent.coerceIn(1, 100),
            enableFastVirtualizedLogs = backup.enableFastVirtualizedLogs,
            enableErrorFirstLogSummary = backup.enableErrorFirstLogSummary,
            enableLogTxtDownload = backup.enableLogTxtDownload,
            confirmLogTxtTwoPart = backup.confirmLogTxtTwoPart,
            logTxtIncludeRepoName = backup.logTxtIncludeRepoName,
            logTxtIncludeBuildName = backup.logTxtIncludeBuildName,
            logTxtDefaultErrorOnly = backup.logTxtDefaultErrorOnly,
            confirmZipArchiveChoice = backup.confirmZipArchiveChoice,
            defaultExtractZipWhenPromptOff = backup.defaultExtractZipWhenPromptOff,
            enableWrapToFolderAction = backup.enableWrapToFolderAction,
            enableInlineUploadFileManager = backup.enableInlineUploadFileManager,
            enableAboutMenuShortcut = backup.enableAboutMenuShortcut,
            showAboutBaseInspirationCard = backup.showAboutBaseInspirationCard,
            notificationStyleMode = NotificationStyleMode.fromNameOrId(backup.notificationStyleMode),
            notificationPosition = NotificationPosition.fromNameOrId(backup.notificationPosition),
            notificationDurationMode = NotificationDurationMode.fromNameOrId(backup.notificationDurationMode),
            enableFloatingToastEngine = backup.enableFloatingToastEngine,
            enableToastHaptic = backup.enableToastHaptic,
            enableParallelNativeToast = backup.enableParallelNativeToast,
            enableBackgroundCriticalNativeToast = backup.enableBackgroundCriticalNativeToast,
            enableToastDetailedInfo = backup.enableToastDetailedInfo,
            enableHttpErrorFloatingToast = backup.enableHttpErrorFloatingToast,
            themeSettings = backup.themeSettings
        )
    }
}
