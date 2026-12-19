package dev.bagja.alisagit.data.model

import com.google.gson.annotations.SerializedName

enum class UploadArchiveMode {
    ATOMIC_EXTRACT,
    RAW_ZIP
}

data class UserProfile(
    val login: String,
    val name: String? = null,
    val avatarUrl: String? = null,
    val htmlUrl: String? = null,
    val bio: String? = null
)

data class GitHubRepo(
    val id: Long,
    val name: String,
    val fullName: String,
    val isPrivate: Boolean,
    val defaultBranch: String = "main",
    val htmlUrl: String = "",
    val description: String? = null
)

data class FileEntry(
    val path: String,
    val contentBase64: String = "",
    val size: Long,
    var isSelected: Boolean = true,
    val rawRelativePath: String = path,
    val localStagingPath: String? = null
)

data class CommitResult(
    val success: Boolean,
    val commitSha: String? = null,
    val htmlUrl: String? = null,
    val repoUrl: String? = null,
    val fullName: String? = null,
    val fileCount: Int = 0,
    val error: String? = null
)

data class AccountEntity(
    val login: String,
    val name: String? = null,
    val avatarUrl: String? = null,
    val token: String,
    val isOAuth: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

data class RateLimitInfo(
    val limit: Int = 5000,
    val remaining: Int = 5000,
    val resetTimeEpochSeconds: Long = 0L,
    val used: Int = 0
)

data class RepoContentItem(
    val name: String,
    val path: String,
    val sha: String,
    val size: Long,
    val type: String, // "file" or "dir"
    @SerializedName("download_url") val downloadUrl: String? = null,
    @SerializedName("html_url") val htmlUrl: String? = null,
    val content: String? = null,
    val encoding: String? = null
)

data class ContentUpdateRequest(
    val message: String,
    val content: String, // base64
    val sha: String? = null,
    val branch: String? = null
)

data class ContentDeleteRequest(
    val message: String,
    val sha: String,
    val branch: String? = null
)

data class GitHubReleaseAsset(
    val id: Long,
    val name: String,
    val size: Long = 0L,
    @SerializedName("browser_download_url") val browserDownloadUrl: String = ""
)

data class GitHubRelease(
    val id: Long,
    @SerializedName("tag_name") val tagName: String,
    val name: String?,
    val body: String?,
    val prerelease: Boolean,
    @SerializedName("created_at") val createdAt: String?,
    @SerializedName("html_url") val htmlUrl: String?,
    @SerializedName("upload_url") val uploadUrl: String? = null,
    val assets: List<GitHubReleaseAsset>? = null
)

data class CreateReleaseRequest(
    @SerializedName("tag_name") val tagName: String,
    val name: String,
    val body: String,
    val draft: Boolean = false,
    val prerelease: Boolean = false
)

data class ReleaseAssetAttachment(
    val displayName: String,
    val localFilePath: String? = null,
    val contentUriString: String? = null,
    val sizeBytes: Long = 0L
)

data class WorkflowRunsResponse(
    @SerializedName("total_count") val totalCount: Int,
    @SerializedName("workflow_runs") val workflowRuns: List<WorkflowRun>
)

data class WorkflowRun(
    val id: Long,
    val name: String?,
    @SerializedName("head_branch") val headBranch: String?,
    val status: String?, // completed, in_progress, queued
    val conclusion: String?, // success, failure, cancelled
    @SerializedName("html_url") val htmlUrl: String?,
    @SerializedName("created_at") val createdAt: String?,
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class RepoWorkflowsResponse(
    @SerializedName("total_count") val totalCount: Int = 0,
    val workflows: List<RepoWorkflowItem> = emptyList()
)

data class RepoWorkflowItem(
    val id: Long,
    val name: String,
    val path: String,
    val state: String? = null
)

data class WorkflowJobsResponse(
    @SerializedName("total_count") val totalCount: Int,
    val jobs: List<WorkflowJob>
)

data class WorkflowJob(
    val id: Long,
    @SerializedName("run_id") val runId: Long = 0L,
    val name: String,
    val status: String?,
    val conclusion: String?,
    @SerializedName("started_at") val startedAt: String? = null,
    @SerializedName("completed_at") val completedAt: String? = null,
    val steps: List<WorkflowStep> = emptyList()
)

data class WorkflowStep(
    val name: String,
    val status: String?,
    val conclusion: String?,
    val number: Int,
    @SerializedName("started_at") val startedAt: String? = null,
    @SerializedName("completed_at") val completedAt: String? = null
)

data class WorkflowArtifactsResponse(
    @SerializedName("total_count") val totalCount: Int,
    val artifacts: List<WorkflowArtifact>
)

data class WorkflowArtifact(
    val id: Long,
    val name: String,
    @SerializedName("size_in_bytes") val sizeInBytes: Long,
    val expired: Boolean = false,
    @SerializedName("archive_download_url") val archiveDownloadUrl: String? = null,
    @SerializedName("created_at") val createdAt: String? = null
)

data class ExtractedArtifactFile(
    val name: String,
    val relativePath: String,
    val localCachePath: String,
    val sizeBytes: Long,
    val isApk: Boolean,
    val isTextLike: Boolean
)

data class GitHubBranch(
    val name: String,
    val commit: BranchCommit
)

data class BranchCommit(
    val sha: String,
    val url: String?
)

data class GitTreeResponse(
    val sha: String,
    val tree: List<GitTreeNode>,
    val truncated: Boolean = false
)

data class GitTreeNode(
    val path: String,
    val mode: String,
    val type: String, // "blob" or "tree"
    val sha: String,
    val size: Long? = null
)

data class DownloadRecord(
    val id: Long = 0,
    val repoFullName: String,
    val fileName: String,
    val fileType: String, // "apk", "zip", "log", "asset"
    val localPath: String,
    val sizeBytes: Long,
    val sourceRunId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class UploadQueueItem(
    val id: Long = 0,
    val batchId: String,
    val owner: String,
    val repo: String,
    val branch: String,
    val commitMessage: String,
    val uploadMode: String, // "ATOMIC_EXTRACT" or "RAW_ZIP"
    val filePath: String,
    val localStagingPath: String,
    val sizeBytes: Long,
    val blobSha: String? = null,
    val status: String = "PENDING", // "PENDING", "UPLOADED", "FAILED", "DONE"
    val updatedAt: Long = System.currentTimeMillis()
)

data class UserProfileResponse(
    val login: String,
    val name: String?,
    @SerializedName("avatar_url") val avatarUrl: String?,
    @SerializedName("html_url") val htmlUrl: String?,
    val bio: String?
)

data class GitHubRepoResponse(
    val id: Long,
    val name: String,
    @SerializedName("full_name") val fullName: String,
    val private: Boolean,
    @SerializedName("default_branch") val defaultBranch: String?,
    @SerializedName("html_url") val htmlUrl: String?,
    val description: String?
)

data class CreateRepoRequest(
    val name: String,
    val description: String? = null,
    val private: Boolean = true,
    @SerializedName("auto_init") val autoInit: Boolean = true
)

data class BranchRefResponse(
    val ref: String,
    @SerializedName("node_id") val nodeId: String?,
    val url: String?,
    val `object`: RefObject
)

data class RefObject(
    val sha: String,
    val type: String?,
    val url: String?
)

data class CommitDetailResponse(
    val sha: String,
    val tree: TreeObject
)

data class TreeObject(
    val sha: String,
    val url: String?
)

data class BlobRequest(
    val content: String,
    val encoding: String = "base64"
)

data class BlobResponse(
    val sha: String,
    val url: String?
)

data class TreeItem(
    val path: String,
    val mode: String = "100644",
    val type: String = "blob",
    val sha: String
)

data class TreeRequest(
    val tree: List<TreeItem>,
    @SerializedName("base_tree") val baseTree: String? = null
)

data class TreeResponse(
    val sha: String,
    val url: String?
)

data class CommitRequest(
    val message: String,
    val tree: String,
    val parents: List<String>? = null
)

data class CommitResponse(
    val sha: String,
    @SerializedName("html_url") val htmlUrl: String?
)

data class RefRequest(
    val ref: String? = null,
    val sha: String
)

data class RateLimitResponse(
    val resources: RateLimitResources
)

data class RateLimitResources(
    val core: RateLimitCore
)

data class RateLimitCore(
    val limit: Int,
    val remaining: Int,
    val reset: Long,
    val used: Int
)

enum class ThemeMode {
    TONAL_DARK,
    DEFAULT_BRAND,
    LIGHT,
    DARK,
    AMOLED_BLACK,
    GLASS_LIGHT,
    GLASS_DARK,
    GLASS_AURORA,
    SYSTEM
}

enum class UiDensity {
    COMPACT,
    NORMAL,
    NYAMAN
}

enum class NavBarPosition(val label: String) {
    BOTTOM_BAR("Bawah (Bottom Bar)"),
    LEFT_RAIL("Samping Kiri (Rail)")
}

enum class WorkspacePanelType(val label: String, val shortLabel: String) {
    EDITOR_PREVIEW("File Editor & Preview", "Editor"),
    UPLOADER("Uploader / Antrean Upload", "Uploader"),
    DASHBOARD("Dashboard Ringkas", "Dashboard"),
    FILES("Cloud File Manager", "Files"),
    QUICK_MENU("Menu / Pengaturan Cepat", "Menu");

    companion object {
        fun defaultEnabledSet(): List<WorkspacePanelType> = listOf(
            EDITOR_PREVIEW,
            UPLOADER,
            DASHBOARD,
            FILES
        )
    }
}

data class OrientationLayoutProfile(
    val fontScale: Float = 1.0f,
    val uiScale: Float = 1.0f,
    val uiDensity: UiDensity = UiDensity.NYAMAN,
    val navPosition: NavBarPosition = NavBarPosition.BOTTOM_BAR,
    val enableNavigationRail: Boolean = false,
    val enableSplitView: Boolean = false,
    val splitRatio: Float = 0.50f,
    val enableMinimizeToTopBar: Boolean = true,
    val persistRecentTabsCache: Boolean = true,
    val enableUnsavedDynamicNotification: Boolean = true,
    val maxRecentTabs: Int = 5, // 3, 5, 8, or 0 = Tanpa Batas
    val enabledSecondaryPanels: List<WorkspacePanelType> = WorkspacePanelType.defaultEnabledSet(),
    val defaultSecondaryPanel: WorkspacePanelType = WorkspacePanelType.EDITOR_PREVIEW
) {
    fun sanitized(): OrientationLayoutProfile {
        val safePanels = enabledSecondaryPanels.distinct().ifEmpty {
            listOf(WorkspacePanelType.EDITOR_PREVIEW)
        }
        val safeDefault = if (defaultSecondaryPanel in safePanels) {
            defaultSecondaryPanel
        } else {
            safePanels.first()
        }
        val safeMax = when (maxRecentTabs) {
            0, 3, 5, 8 -> maxRecentTabs
            else -> 5
        }
        return copy(
            fontScale = fontScale.coerceIn(0.80f, 1.30f),
            uiScale = uiScale.coerceIn(0.85f, 1.20f),
            splitRatio = splitRatio.coerceIn(0.30f, 0.70f),
            maxRecentTabs = safeMax,
            enabledSecondaryPanels = safePanels,
            defaultSecondaryPanel = safeDefault
        )
    }

    companion object {
        fun defaultPortrait(): OrientationLayoutProfile = OrientationLayoutProfile(
            fontScale = 1.0f,
            uiScale = 1.0f,
            uiDensity = UiDensity.NYAMAN,
            navPosition = NavBarPosition.BOTTOM_BAR,
            enableNavigationRail = false,
            enableSplitView = false,
            splitRatio = 0.50f,
            enableMinimizeToTopBar = true,
            persistRecentTabsCache = true,
            enableUnsavedDynamicNotification = true,
            maxRecentTabs = 5,
            enabledSecondaryPanels = WorkspacePanelType.defaultEnabledSet(),
            defaultSecondaryPanel = WorkspacePanelType.EDITOR_PREVIEW
        )

        fun defaultLandscape(): OrientationLayoutProfile = OrientationLayoutProfile(
            fontScale = 0.90f,
            uiScale = 0.90f,
            uiDensity = UiDensity.COMPACT,
            navPosition = NavBarPosition.LEFT_RAIL,
            enableNavigationRail = true,
            enableSplitView = true,
            splitRatio = 0.50f,
            enableMinimizeToTopBar = true,
            persistRecentTabsCache = true,
            enableUnsavedDynamicNotification = true,
            maxRecentTabs = 5,
            enabledSecondaryPanels = WorkspacePanelType.defaultEnabledSet(),
            defaultSecondaryPanel = WorkspacePanelType.EDITOR_PREVIEW
        )
    }
}

data class WorkspaceTabItem(
    val id: String,
    val panelType: WorkspacePanelType,
    val title: String,
    val subtitle: String = "",
    val targetPath: String? = null,
    val hasUnsavedChanges: Boolean = false,
    val isPinned: Boolean = false,
    val draftContent: String? = null,
    val lastActiveAt: Long = System.currentTimeMillis()
)

enum class NotificationStyleMode(val id: String, val label: String, val shortDesc: String) {
    NATIVE("native", "Native Bawaan", "Toast sistem Android asli di bagian bawah layar"),
    ISLAND("island", "Dynamic Island", "Kapsul spring interaktif dengan aksi cepat inline"),
    LIQUID("liquid", "Liquid Bar", "Kartu border bercahaya dengan gelombang fluida 60fps"),
    CLASSIC("classic", "Classic Notif", "Kartu heads-up SMS dengan preview multi-baris");

    companion object {
        fun fromNameOrId(raw: String?): NotificationStyleMode {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.name.equals(clean, ignoreCase = true) || it.id.equals(clean, ignoreCase = true)
            } ?: ISLAND
        }
    }
}

enum class NotificationPosition(val id: String, val label: String) {
    TOP("top", "Atas (Top)"),
    BOTTOM("bottom", "Bawah (Di atas Navbar)");

    companion object {
        fun fromNameOrId(raw: String?): NotificationPosition {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.name.equals(clean, ignoreCase = true) || it.id.equals(clean, ignoreCase = true)
            } ?: TOP
        }
    }
}

enum class NotificationDurationMode(val id: String, val label: String, val durationMs: Long?) {
    SHORT_2500("2.5s", "2.5s", 2500L),
    NORMAL_4000("4s", "4s", 4000L),
    LONG_6000("6s", "6s", 6000L),
    MANUAL("manual", "Manual Tutup", null);

    companion object {
        fun fromNameOrId(raw: String?): NotificationDurationMode {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.name.equals(clean, ignoreCase = true) || it.id.equals(clean, ignoreCase = true)
            } ?: NORMAL_4000
        }
    }
}

data class ThemeSettingsEntity(
    val themeMode: ThemeMode = ThemeMode.TONAL_DARK,
    val fontScale: Float = 1.0f,
    val cornerRadiusDp: Int = 16,
    val uiDensity: UiDensity = UiDensity.NYAMAN,
    val customPrimaryHex: String = "",
    val customSecondaryHex: String = "",
    val customAccentHex: String = "",
    val customTextHex: String = "",
    val nexoraEnabled: Boolean = false,
    val nexoraThemeId: String = "LIQUID",
    val nexoraDarkMode: String = "SYSTEM",
    val nexoraMotionLevel: String = "PREMIUM",
    val nexoraAnimatedBg: Boolean = false,
    val nexoraCardAlpha: Float = 0.62f,
    val nexoraGridColumns: Int = 3,
    val nexoraNavLabels: Boolean = true
)

data class RepoWebhookEntity(
    val repoFullName: String,
    val vercelHookUrl: String,
    val lastDeployedAt: Long = 0L
)

data class BranchCompareResponse(
    val status: String? = null,
    @SerializedName("ahead_by") val aheadBy: Int = 0,
    @SerializedName("behind_by") val behindBy: Int = 0,
    @SerializedName("total_commits") val totalCommits: Int = 0,
    @SerializedName("html_url") val htmlUrl: String? = null,
    val files: List<CompareFileItem> = emptyList()
)

data class CompareFileItem(
    val filename: String,
    val status: String = "modified",
    val additions: Int = 0,
    val deletions: Int = 0,
    val changes: Int = 0,
    val patch: String? = null
)

data class MergeBranchRequest(
    val base: String,
    val head: String,
    @SerializedName("commit_message") val commitMessage: String
)

data class MergeBranchResponse(
    val sha: String? = null,
    val merged: Boolean = true,
    val message: String? = null
)

data class UpdateRepoRequest(
    @SerializedName("default_branch") val defaultBranch: String
)

data class GlobalCodeSearchResponse(
    @SerializedName("total_count") val totalCount: Int = 0,
    val items: List<GlobalCodeSearchResult> = emptyList()
)

data class GlobalCodeSearchResult(
    val name: String,
    val path: String,
    val sha: String = "",
    @SerializedName("html_url") val htmlUrl: String? = null
)

data class HttpErrorAdvice(
    val statusCode: Int,
    val title: String,
    val meaning: String,
    val cause: String,
    val solution: String,
    val quickActionLabel: String? = null,
    val quickActionRoute: String? = null
)

enum class ImportConflictDecision {
    REPLACE,
    SKIP
}

data class PendingImportConflict(
    val path: String,
    val existingEntry: FileEntry,
    val incomingEntry: FileEntry
)

data class WorkflowDispatchRequest(
    val ref: String,
    val inputs: Map<String, String>? = null
)

data class WorkflowTemplateOptions(
    val branchName: String = "main",
    val enablePush: Boolean = true,
    val enablePullRequest: Boolean = true,
    val enableWorkflowDispatch: Boolean = true,
    val enableSchedule: Boolean = false,
    val scheduleCron: String = "0 0 * * *",
    val buildTask: String = "assembleDebug",
    val javaVersion: String = "21"
)

data class SplitBatchPart(
    val partIndex: Int,
    val repoMode: String = "existing",
    val repoName: String = "",
    val repoDescription: String = "",
    val isPrivate: Boolean = true,
    val selectedExistingRepo: GitHubRepo? = null,
    val branchName: String = "main",
    val commitMessage: String = "Batch part commit via AlisaGit ⚡"
)

data class BuildGarbageScanResult(
    val totalFiles: Int,
    val garbagePaths: Set<String>,
    val garbageBytes: Long,
    val oversizedWarningPaths: Set<String>,
    val overLimitPaths: Set<String>
)

data class RepoUpstreamEntity(
    val repoFullName: String,
    val upstreamFullName: String,
    val copiedBranches: String = "main",
    val lastSyncedAt: Long = 0L
)

data class UpstreamDiffResult(
    val upstreamFullName: String,
    val targetBranch: String,
    val behindBy: Int,
    val aheadBy: Int,
    val status: String,
    val summaryMessage: String
)

data class DuplicateRepoOptions(
    val sourceOwner: String,
    val sourceRepo: String,
    val newRepoName: String,
    val description: String? = null,
    val isPrivate: Boolean = true,
    val copyAllBranches: Boolean = false
)

data class RepoPublicKeyResponse(
    @SerializedName("key_id") val keyId: String,
    val key: String
)

data class RepoSecretItem(
    val name: String,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class RepoSecretsListResponse(
    @SerializedName("total_count") val totalCount: Int = 0,
    val secrets: List<RepoSecretItem> = emptyList()
)

data class UpsertSecretRequest(
    @SerializedName("encrypted_value") val encryptedValue: String,
    @SerializedName("key_id") val keyId: String
)

data class AppConfigBackupPayload(
    val version: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val githubApiUrl: String = "https://api.github.com/",
    val defaultBranch: String = "main",
    val autoReadme: Boolean = true,
    val autoLicense: String = "MIT",
    val autoGitignore: String = "Node",
    val useFastHighSpeedEditor: Boolean = true,
    val enableZipDeepEditor: Boolean = true,
    val enableSystemNotifications: Boolean = true,
    val enableLogErrorAdvisor: Boolean = true,
    val enableBranchCompare: Boolean = true,
    val enableAutoInstallApk: Boolean = true,
    val enableSmartGitignore: Boolean = true,
    val enableRateLimitPacer: Boolean = true,
    val enableVercelWebhook: Boolean = true,
    val enableGlobalRepoSearch: Boolean = true,
    val enableGlobalRepoSync: Boolean = true,
    val enableAutoRefreshOnRepoSelect: Boolean = true,
    val enableAutoRefreshOnPickerOpen: Boolean = true,
    val enableAutoRefreshOnTabSwitch: Boolean = true,
    val enableRememberLastRepo: Boolean = true,
    val syncUploaderToExistingMode: Boolean = true,
    val repoAutoRefreshCooldownSec: Int = 15,
    val lastSelectedRepoFullName: String = "",
    val enableSmartIncrementalRefresh: Boolean = true,
    val enableRefreshPercentLimit: Boolean = true,
    val refreshLoadPercent: Int = 35,
    val enableFastVirtualizedLogs: Boolean = true,
    val enableErrorFirstLogSummary: Boolean = true,
    val enableLogTxtDownload: Boolean = true,
    val confirmLogTxtTwoPart: Boolean = true,
    val logTxtIncludeRepoName: Boolean = true,
    val logTxtIncludeBuildName: Boolean = true,
    val logTxtDefaultErrorOnly: Boolean = true,
    val confirmZipArchiveChoice: Boolean = true,
    val defaultExtractZipWhenPromptOff: Boolean = true,
    val enableWrapToFolderAction: Boolean = true,
    val enableInlineUploadFileManager: Boolean = true,
    val enableAboutMenuShortcut: Boolean = true,
    val showAboutBaseInspirationCard: Boolean = true,
    val notificationStyleMode: String = NotificationStyleMode.ISLAND.name,
    val notificationPosition: String = NotificationPosition.TOP.name,
    val notificationDurationMode: String = NotificationDurationMode.NORMAL_4000.name,
    val enableFloatingToastEngine: Boolean = true,
    val enableToastHaptic: Boolean = true,
    val enableParallelNativeToast: Boolean = false,
    val enableBackgroundCriticalNativeToast: Boolean = true,
    val enableToastDetailedInfo: Boolean = true,
    val enableHttpErrorFloatingToast: Boolean = true,
    val themeSettings: ThemeSettingsEntity = ThemeSettingsEntity(),
    val webhooks: List<RepoWebhookEntity> = emptyList()
)
