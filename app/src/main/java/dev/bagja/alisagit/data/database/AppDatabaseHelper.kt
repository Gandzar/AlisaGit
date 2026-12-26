package dev.bagja.alisagit.data.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import dev.bagja.alisagit.data.model.AccountEntity
import dev.bagja.alisagit.data.model.AppConfigBackupPayload
import dev.bagja.alisagit.data.model.DownloadRecord
import dev.bagja.alisagit.data.model.FileEntry
import dev.bagja.alisagit.data.model.NotificationDurationMode
import dev.bagja.alisagit.data.model.NotificationPosition
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dev.bagja.alisagit.data.model.NotificationStyleMode
import dev.bagja.alisagit.data.model.OrientationLayoutProfile
import dev.bagja.alisagit.data.model.RepoUpstreamEntity
import dev.bagja.alisagit.data.model.RepoWebhookEntity
import dev.bagja.alisagit.data.model.ThemeMode
import dev.bagja.alisagit.data.model.ThemeSettingsEntity
import dev.bagja.alisagit.data.model.UiDensity
import dev.bagja.alisagit.data.model.UploadQueueItem
import dev.bagja.alisagit.data.model.WorkspaceTabItem
import dev.bagja.alisagit.util.ConfigBackupManager
import dev.bagja.alisagit.util.NetworkLogDescriber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class AppConfigEntity(
    val clientId: String = "Ov23lizAXWwIXYOXCLKg",
    val clientSecret: String = "1b02b712f931cc0eed574a1c98a581f63d5fadb7",
    val sessionPassword: String = "bagja_uploader_secret_session_key_32char_min",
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
    val notificationStyleMode: NotificationStyleMode = NotificationStyleMode.ISLAND,
    val notificationPosition: NotificationPosition = NotificationPosition.TOP,
    val notificationDurationMode: NotificationDurationMode = NotificationDurationMode.NORMAL_4000,
    val enableFloatingToastEngine: Boolean = true,
    val enableToastHaptic: Boolean = true,
    val enableParallelNativeToast: Boolean = false,
    val enableBackgroundCriticalNativeToast: Boolean = true,
    val enableToastDetailedInfo: Boolean = true,
    val enableHttpErrorFloatingToast: Boolean = true,
    val themeSettings: ThemeSettingsEntity = ThemeSettingsEntity(),
    val portraitProfile: OrientationLayoutProfile = OrientationLayoutProfile.defaultPortrait(),
    val landscapeProfile: OrientationLayoutProfile = OrientationLayoutProfile.defaultLandscape(),
    val recentTabsCache: List<WorkspaceTabItem> = emptyList(),
    val enableHamburgerLongPressFullscreen: Boolean = true,
    val hideSystemBarsInFullscreen: Boolean = true,
    val enableFullscreenDynamicNotification: Boolean = true,
    val fsShowAllTabsPortrait: Boolean = true,
    val fsShowAllTabsLandscape: Boolean = true,
    val fsVisibleTabsCsv: String = DEFAULT_FS_VISIBLE_TABS_CSV,
    val alwaysUseFileNameInCommit: Boolean = false,
    val enableTurboStreamingDownload: Boolean = true,
    val turboDownloadConnections: Int = 6,
    val turboBufferSizeKb: Int = 256,
    val mainMenuMode: String = "list",
    val enableMenuDragDrop: Boolean = false,
    val mainMenuOrderCsv: String = "",
    val previewCacheLimitMb: Int = 100,
    val editorSearchHistoryCsv: String = "",
    val editorWordWrapDefault: Boolean = true,
    val enableCustomDownloadStorage: Boolean = false,
    val downloadStorageMode: String = "SAVED_FOLDER",
    val customDownloadTreeUri: String = "",
    val customDownloadLocationLabel: String = "",
    val enableGlobalAnimations: Boolean = true,
    val animationSpeedScale: Float = 1.0f,
    val targetRefreshFps: Int = 60,
    val autoPowerSaveEnabled: Boolean = true,
    val powerSaveBatteryThreshold: Int = 20,
    val reduceBlurEffects: Boolean = false,
    val autoHideBarsOnScroll: Boolean = true,
    val layoutDensityMode: String = "NORMAL",
    val customAppName: String = "AlisaGit",
    val appIconVariant: String = "DEFAULT_TEAL",
    val enableSplashScreen: Boolean = true,
    val enableAutoPingSession: Boolean = true,
    val controlPanelGlobalMode: String = "NORMAL",
    val controlPanelPerTabEnabled: Boolean = false,
    val controlPanelPerTabJson: String = "{}",
    val edgeNotchSide: String = "RIGHT",
    val edgeNotchYFraction: Float = 0.42f,
    val autoCloseControlPanel: Boolean = true,
    val floatingPillXFraction: Float = 0.82f,
    val floatingPillYFraction: Float = 0.68f,
    val settingsLayoutMode: String = "TAB",
    val settingsTabPosition: String = "TOP",
    val settingsTabShowIcons: Boolean = true,
    val settingsTabShowBadges: Boolean = true,
    val settingsTabLabelStyle: String = "SHORT",
    val settingsTabSwipeEnabled: Boolean = true,
    val enableFloatingRamDebug: Boolean = false,
    val floatingRamOverlayXFraction: Float = 0.04f,
    val floatingRamOverlayYFraction: Float = 0.16f,
    val enableDownloadSpeedLimit: Boolean = false,
    val downloadSpeedLimitKbps: Int = 0,
    val enableUploadSpeedLimit: Boolean = false,
    val uploadSpeedLimitKbps: Int = 0
) {
    val fsVisibleTabKeys: Set<String>
        get() = fsVisibleTabsCsv
            .split(',')
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

    companion object {
        const val DEFAULT_FS_VISIBLE_TABS_CSV =
            "home,dashboard,upload,files,workflows,cicd,downloads,settings,about"
    }
    val effectiveClientId: String
        get() = clientId.ifBlank { "Ov23lizAXWwIXYOXCLKg" }

    val effectiveClientSecret: String
        get() = clientSecret.ifBlank { "1b02b712f931cc0eed574a1c98a581f63d5fadb7" }

    val effectiveSessionPassword: String
        get() = sessionPassword.ifBlank { "bagja_uploader_secret_session_key_32char_min" }
}

data class CommitRecord(
    val id: Long = 0,
    val repoName: String,
    val owner: String,
    val commitSha: String,
    val branch: String,
    val fileCount: Int,
    val commitMessage: String,
    val htmlUrl: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class NetworkLogRecord(
    val id: Long = 0,
    val method: String,
    val url: String,
    val statusCode: Int,
    val durationMs: Long,
    val summary: String,
    val actionSummary: String = "",
    val rawApiMessage: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

enum class WarehouseCategory(val badgeLabel: String) {
    EDIT_CODE("EDIT KODE"),
    PENDING_UPLOAD("UPLOAD TERTUNDA"),
    STAGING("STAGING"),
    ZIP_REVIEW("ZIP REVIEW"),
    COMMIT_DRAFT("DRAF COMMIT")
}

data class WarehouseItem(
    val id: Long = 0,
    val title: String,
    val category: WarehouseCategory,
    val repoFullName: String = "",
    val branch: String = "main",
    val targetPath: String = "",
    val contentPreview: String = "",
    val payloadContent: String = "",
    val commitMessage: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

class AppDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "kruzenlab_backend.db"
        const val DATABASE_VERSION = 24
        private val gson = Gson()

        private const val TABLE_CONFIG = "app_config"
        private const val COL_ID = "id"
        private const val COL_CLIENT_ID = "client_id"
        private const val COL_CLIENT_SECRET = "client_secret"
        private const val COL_SESSION_PASSWORD = "session_password"
        private const val COL_API_URL = "github_api_url"
        private const val COL_DEFAULT_BRANCH = "default_branch"
        private const val COL_AUTO_README = "auto_readme"
        private const val COL_AUTO_LICENSE = "auto_license"
        private const val COL_AUTO_GITIGNORE = "auto_gitignore"
        private const val COL_FAST_EDITOR = "use_fast_high_speed_editor"
        private const val COL_ZIP_DEEP_EDITOR = "enable_zip_deep_editor"
        private const val COL_SYS_NOTIF = "enable_system_notifications"
        private const val COL_LOG_ADVISOR = "enable_log_error_advisor"
        private const val COL_BRANCH_COMPARE = "enable_branch_compare"
        private const val COL_AUTO_INSTALL_APK = "enable_auto_install_apk"
        private const val COL_SMART_GITIGNORE = "enable_smart_gitignore"
        private const val COL_RATE_PACER = "enable_rate_limit_pacer"
        private const val COL_VERCEL_HOOK = "enable_vercel_webhook"
        private const val COL_GLOBAL_SEARCH = "enable_global_repo_search"
        private const val COL_THEME_MODE = "theme_mode"
        private const val COL_FONT_SCALE = "font_scale"
        private const val COL_CORNER_RADIUS_DP = "corner_radius_dp"
        private const val COL_UI_DENSITY = "ui_density"
        private const val COL_HEX_PRIMARY = "custom_primary_hex"
        private const val COL_HEX_SECONDARY = "custom_secondary_hex"
        private const val COL_HEX_ACCENT = "custom_accent_hex"
        private const val COL_HEX_TEXT = "custom_text_hex"
        private const val COL_NEXORA_ENABLED = "nexora_enabled"
        private const val COL_NEXORA_THEME_ID = "nexora_theme_id"
        private const val COL_NEXORA_DARK_MODE = "nexora_dark_mode"
        private const val COL_NEXORA_MOTION = "nexora_motion_level"
        private const val COL_NEXORA_ANIMATED_BG = "nexora_animated_bg"
        private const val COL_NEXORA_CARD_ALPHA = "nexora_card_alpha"
        private const val COL_NEXORA_GRID_COLS = "nexora_grid_columns"
        private const val COL_NEXORA_NAV_LABELS = "nexora_nav_labels"
        private const val COL_GLOBAL_REPO_SYNC = "enable_global_repo_sync"
        private const val COL_AUTO_REFRESH_SELECT = "enable_auto_refresh_select"
        private const val COL_AUTO_REFRESH_PICKER = "enable_auto_refresh_picker"
        private const val COL_AUTO_REFRESH_TAB = "enable_auto_refresh_tab"
        private const val COL_REMEMBER_LAST_REPO = "enable_remember_last_repo"
        private const val COL_SYNC_UPLOADER_EXISTING = "sync_uploader_existing_mode"
        private const val COL_AUTO_REFRESH_COOLDOWN = "repo_auto_refresh_cooldown_sec"
        private const val COL_LAST_SELECTED_REPO = "last_selected_repo_full_name"
        private const val COL_SMART_INCREMENTAL_REFRESH = "enable_smart_incremental_refresh"
        private const val COL_REFRESH_PERCENT_LIMIT = "enable_refresh_percent_limit"
        private const val COL_REFRESH_LOAD_PERCENT = "refresh_load_percent"
        private const val COL_FAST_VIRTUALIZED_LOGS = "enable_fast_virtualized_logs"
        private const val COL_ERROR_FIRST_LOG_SUMMARY = "enable_error_first_log_summary"
        private const val COL_LOG_TXT_DOWNLOAD = "enable_log_txt_download"
        private const val COL_CONFIRM_LOG_TXT_TWO_PART = "confirm_log_txt_two_part"
        private const val COL_LOG_TXT_INCLUDE_REPO = "log_txt_include_repo_name"
        private const val COL_LOG_TXT_INCLUDE_BUILD = "log_txt_include_build_name"
        private const val COL_LOG_TXT_DEFAULT_ERROR_ONLY = "log_txt_default_error_only"
        private const val COL_CONFIRM_ZIP_CHOICE = "confirm_zip_archive_choice"
        private const val COL_DEFAULT_EXTRACT_ZIP = "default_extract_zip_prompt_off"
        private const val COL_ENABLE_WRAP_FOLDER = "enable_wrap_to_folder_action"
        private const val COL_ENABLE_INLINE_UPLOAD_FM = "enable_inline_upload_file_manager"
        private const val COL_ENABLE_ABOUT_MENU = "enable_about_menu_shortcut"
        private const val COL_SHOW_ABOUT_BASE = "show_about_base_inspiration_card"
        private const val COL_NOTIF_STYLE_MODE = "notification_style_mode"
        private const val COL_NOTIF_POSITION = "notification_position"
        private const val COL_NOTIF_DURATION = "notification_duration_mode"
        private const val COL_ENABLE_TOAST_ENGINE = "enable_floating_toast_engine"
        private const val COL_ENABLE_TOAST_HAPTIC = "enable_toast_haptic"
        private const val COL_ENABLE_PARALLEL_NATIVE_TOAST = "enable_parallel_native_toast"
        private const val COL_ENABLE_BG_CRITICAL_TOAST = "enable_bg_critical_native_toast"
        private const val COL_ENABLE_TOAST_DETAIL = "enable_toast_detailed_info"
        private const val COL_ENABLE_HTTP_ERR_TOAST = "enable_http_error_floating_toast"
        private const val COL_PORTRAIT_PROFILE_JSON = "portrait_profile_json"
        private const val COL_LANDSCAPE_PROFILE_JSON = "landscape_profile_json"
        private const val COL_RECENT_TABS_CACHE_JSON = "recent_tabs_cache_json"
        private const val COL_ENABLE_LP_FULLSCREEN = "enable_hamburger_lp_fullscreen"
        private const val COL_HIDE_SYS_BARS_FULLSCREEN = "hide_system_bars_fullscreen"
        private const val COL_ENABLE_FS_DYNAMIC_NOTIF = "enable_fullscreen_dynamic_notif"
        private const val COL_FS_SHOW_ALL_PORTRAIT = "fs_show_all_tabs_portrait"
        private const val COL_FS_SHOW_ALL_LANDSCAPE = "fs_show_all_tabs_landscape"
        private const val COL_FS_VISIBLE_TABS_CSV = "fs_visible_tabs_csv"
        private const val COL_ALWAYS_USE_FILENAME_COMMIT = "always_use_filename_commit"
        private const val COL_ENABLE_TURBO_DOWNLOAD = "enable_turbo_streaming_download"
        private const val COL_TURBO_CONNECTIONS = "turbo_download_connections"
        private const val COL_TURBO_BUFFER_KB = "turbo_buffer_size_kb"
        private const val COL_MAIN_MENU_MODE = "main_menu_mode"
        private const val COL_ENABLE_MENU_DRAG_DROP = "enable_menu_drag_drop"
        private const val COL_MAIN_MENU_ORDER_CSV = "main_menu_order_csv"
        private const val COL_PREVIEW_CACHE_LIMIT_MB = "preview_cache_limit_mb"
        private const val COL_EDITOR_SEARCH_HISTORY_CSV = "editor_search_history_csv"
        private const val COL_EDITOR_WORD_WRAP_DEFAULT = "editor_word_wrap_default"
        private const val COL_ENABLE_CUSTOM_DL_STORAGE = "enable_custom_download_storage"
        private const val COL_DL_STORAGE_MODE = "download_storage_mode"
        private const val COL_CUSTOM_DL_TREE_URI = "custom_download_tree_uri"
        private const val COL_CUSTOM_DL_LOCATION_LABEL = "custom_download_location_label"
        private const val COL_ENABLE_GLOBAL_ANIM = "enable_global_animations"
        private const val COL_ANIM_SPEED_SCALE = "animation_speed_scale"
        private const val COL_TARGET_REFRESH_FPS = "target_refresh_fps"
        private const val COL_AUTO_POWER_SAVE = "auto_power_save_enabled"
        private const val COL_POWER_SAVE_THRESHOLD = "power_save_battery_threshold"
        private const val COL_REDUCE_BLUR_EFFECTS = "reduce_blur_effects"
        private const val COL_AUTO_HIDE_BARS = "auto_hide_bars_on_scroll"
        private const val COL_LAYOUT_DENSITY_MODE = "layout_density_mode"
        private const val COL_CUSTOM_APP_NAME = "custom_app_name"
        private const val COL_APP_ICON_VARIANT = "app_icon_variant"
        private const val COL_ENABLE_SPLASH_SCREEN = "enable_splash_screen"
        private const val COL_ENABLE_AUTO_PING_SESSION = "enable_auto_ping_session"
        private const val COL_CTRL_PANEL_GLOBAL_MODE = "control_panel_global_mode"
        private const val COL_CTRL_PANEL_PER_TAB_ENABLED = "control_panel_per_tab_enabled"
        private const val COL_CTRL_PANEL_PER_TAB_JSON = "control_panel_per_tab_json"
        private const val COL_EDGE_NOTCH_SIDE = "edge_notch_side"
        private const val COL_EDGE_NOTCH_Y_FRACTION = "edge_notch_y_fraction"
        private const val COL_AUTO_CLOSE_CTRL_PANEL = "auto_close_control_panel"
        private const val COL_FLOATING_PILL_X = "floating_pill_x_fraction"
        private const val COL_FLOATING_PILL_Y = "floating_pill_y_fraction"
        private const val COL_SETTINGS_LAYOUT_MODE = "settings_layout_mode"
        private const val COL_SETTINGS_TAB_POSITION = "settings_tab_position"
        private const val COL_SETTINGS_TAB_SHOW_ICONS = "settings_tab_show_icons"
        private const val COL_SETTINGS_TAB_SHOW_BADGES = "settings_tab_show_badges"
        private const val COL_SETTINGS_TAB_LABEL_STYLE = "settings_tab_label_style"
        private const val COL_SETTINGS_TAB_SWIPE_ENABLED = "settings_tab_swipe_enabled"
        private const val COL_ENABLE_FLOATING_RAM_DEBUG = "enable_floating_ram_debug"
        private const val COL_FLOATING_RAM_X = "floating_ram_overlay_x_fraction"
        private const val COL_FLOATING_RAM_Y = "floating_ram_overlay_y_fraction"
        private const val COL_ENABLE_DL_SPEED_LIMIT = "enable_download_speed_limit"
        private const val COL_DL_SPEED_LIMIT_KBPS = "download_speed_limit_kbps"
        private const val COL_ENABLE_UL_SPEED_LIMIT = "enable_upload_speed_limit"
        private const val COL_UL_SPEED_LIMIT_KBPS = "upload_speed_limit_kbps"

        private const val TABLE_ACCOUNTS = "saved_accounts"
        private const val COL_ACC_LOGIN = "login"
        private const val COL_ACC_NAME = "name"
        private const val COL_ACC_AVATAR = "avatar_url"
        private const val COL_ACC_TOKEN = "token"
        private const val COL_ACC_IS_OAUTH = "is_oauth"
        private const val COL_ACC_ADDED_AT = "added_at"

        private const val TABLE_COMMITS = "commit_history"
        private const val COL_REPO_NAME = "repo_name"
        private const val COL_OWNER = "owner"
        private const val COL_COMMIT_SHA = "commit_sha"
        private const val COL_BRANCH = "branch"
        private const val COL_FILE_COUNT = "file_count"
        private const val COL_MESSAGE = "commit_message"
        private const val COL_HTML_URL = "html_url"
        private const val COL_TIMESTAMP = "timestamp"

        private const val TABLE_LOGS = "network_logs"
        private const val COL_METHOD = "method"
        private const val COL_URL = "url"
        private const val COL_STATUS_CODE = "status_code"
        private const val COL_DURATION_MS = "duration_ms"
        private const val COL_SUMMARY = "summary"
        private const val COL_ACTION_SUMMARY = "action_summary"
        private const val COL_RAW_API_MESSAGE = "raw_api_message"

        private const val TABLE_DOWNLOADS = "downloads"
        private const val COL_DL_REPO = "repo_full_name"
        private const val COL_DL_FILENAME = "file_name"
        private const val COL_DL_TYPE = "file_type"
        private const val COL_DL_LOCAL_PATH = "local_path"
        private const val COL_DL_SIZE = "size_bytes"
        private const val COL_DL_RUN_ID = "source_run_id"
        private const val COL_DL_CREATED_AT = "created_at"

        private const val TABLE_UPLOAD_QUEUE = "upload_queue"
        private const val COL_UQ_BATCH_ID = "batch_id"
        private const val COL_UQ_OWNER = "owner"
        private const val COL_UQ_REPO = "repo"
        private const val COL_UQ_BRANCH = "branch"
        private const val COL_UQ_MSG = "commit_message"
        private const val COL_UQ_MODE = "upload_mode"
        private const val COL_UQ_FILE_PATH = "file_path"
        private const val COL_UQ_LOCAL_PATH = "local_staging_path"
        private const val COL_UQ_SIZE = "size_bytes"
        private const val COL_UQ_BLOB_SHA = "blob_sha"
        private const val COL_UQ_STATUS = "status"
        private const val COL_UQ_UPDATED_AT = "updated_at"

        private const val TABLE_WEBHOOKS = "repo_webhooks"
        private const val COL_WH_REPO = "repo_full_name"
        private const val COL_WH_URL = "vercel_hook_url"
        private const val COL_WH_LAST_AT = "last_deployed_at"

        private const val TABLE_UPSTREAMS = "repo_upstreams"
        private const val COL_UP_REPO = "repo_full_name"
        private const val COL_UP_SOURCE = "upstream_full_name"
        private const val COL_UP_BRANCHES = "copied_branches"
        private const val COL_UP_SYNCED_AT = "last_synced_at"

        private const val TABLE_STAGING_FILES = "staging_files"
        private const val COL_ST_PATH = "path"
        private const val COL_ST_RAW_PATH = "raw_relative_path"
        private const val COL_ST_LOCAL_PATH = "local_staging_path"
        private const val COL_ST_CONTENT_B64 = "content_base64"
        private const val COL_ST_SIZE = "size_bytes"
        private const val COL_ST_SELECTED = "is_selected"
        private const val COL_ST_MODIFIED = "is_modified"
        private const val COL_ST_UPDATED_AT = "updated_at"

        private const val TABLE_WAREHOUSE = "project_warehouse"
        private const val COL_PW_ID = "id"
        private const val COL_PW_TITLE = "title"
        private const val COL_PW_CATEGORY = "category"
        private const val COL_PW_REPO = "repo_full_name"
        private const val COL_PW_BRANCH = "branch"
        private const val COL_PW_PATH = "target_path"
        private const val COL_PW_PREVIEW = "content_preview"
        private const val COL_PW_PAYLOAD = "payload_content"
        private const val COL_PW_COMMIT_MSG = "commit_message"
        private const val COL_PW_UPDATED_AT = "updated_at"

        @Volatile
        private var instance: AppDatabaseHelper? = null

        fun getInstance(context: Context): AppDatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: AppDatabaseHelper(context.applicationContext).also { instance = it }
            }
        }
    }

    private val appContext: Context = context.applicationContext
    private val stagingDbLock = Any()

    private val _configState = MutableStateFlow(AppConfigEntity())
    val configState: StateFlow<AppConfigEntity> = _configState.asStateFlow()

    private val _recentLogs = MutableStateFlow<List<NetworkLogRecord>>(emptyList())
    val recentLogs: StateFlow<List<NetworkLogRecord>> = _recentLogs.asStateFlow()

    private val _latestHttpError = MutableStateFlow<NetworkLogRecord?>(null)
    val latestHttpError: StateFlow<NetworkLogRecord?> = _latestHttpError.asStateFlow()

    private val _commitHistory = MutableStateFlow<List<CommitRecord>>(emptyList())
    val commitHistory: StateFlow<List<CommitRecord>> = _commitHistory.asStateFlow()

    private val _savedAccounts = MutableStateFlow<List<AccountEntity>>(emptyList())
    val savedAccounts: StateFlow<List<AccountEntity>> = _savedAccounts.asStateFlow()

    private val _downloads = MutableStateFlow<List<DownloadRecord>>(emptyList())
    val downloads: StateFlow<List<DownloadRecord>> = _downloads.asStateFlow()

    private val _uploadQueue = MutableStateFlow<List<UploadQueueItem>>(emptyList())
    val uploadQueue: StateFlow<List<UploadQueueItem>> = _uploadQueue.asStateFlow()

    private val _repoWebhooks = MutableStateFlow<List<RepoWebhookEntity>>(emptyList())
    val repoWebhooks: StateFlow<List<RepoWebhookEntity>> = _repoWebhooks.asStateFlow()

    private val _repoUpstreams = MutableStateFlow<List<RepoUpstreamEntity>>(emptyList())
    val repoUpstreams: StateFlow<List<RepoUpstreamEntity>> = _repoUpstreams.asStateFlow()

    private val _stagedFiles = MutableStateFlow<List<FileEntry>>(emptyList())
    val stagedFiles: StateFlow<List<FileEntry>> = _stagedFiles.asStateFlow()

    private val _modifiedStagedPaths = MutableStateFlow<Set<String>>(emptySet())
    val modifiedStagedPaths: StateFlow<Set<String>> = _modifiedStagedPaths.asStateFlow()

    private val _warehouseItems = MutableStateFlow<List<WarehouseItem>>(emptyList())
    val warehouseItems: StateFlow<List<WarehouseItem>> = _warehouseItems.asStateFlow()

    init {
        loadConfigSynchronously()
        refreshLogsSynchronously()
        refreshCommitsSynchronously()
        refreshAccountsSynchronously()
        refreshDownloadsSynchronously()
        refreshUploadQueueSynchronously()
        refreshWebhooksSynchronously()
        refreshUpstreamsSynchronously()
        refreshStagedFilesSynchronously()
        refreshWarehouseSynchronously()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_CONFIG (
                $COL_ID INTEGER PRIMARY KEY,
                $COL_CLIENT_ID TEXT,
                $COL_CLIENT_SECRET TEXT,
                $COL_SESSION_PASSWORD TEXT,
                $COL_API_URL TEXT,
                $COL_DEFAULT_BRANCH TEXT,
                $COL_AUTO_README INTEGER,
                $COL_AUTO_LICENSE TEXT,
                $COL_AUTO_GITIGNORE TEXT,
                $COL_FAST_EDITOR INTEGER DEFAULT 1,
                $COL_ZIP_DEEP_EDITOR INTEGER DEFAULT 1,
                $COL_SYS_NOTIF INTEGER DEFAULT 1,
                $COL_LOG_ADVISOR INTEGER DEFAULT 1,
                $COL_BRANCH_COMPARE INTEGER DEFAULT 1,
                $COL_AUTO_INSTALL_APK INTEGER DEFAULT 1,
                $COL_SMART_GITIGNORE INTEGER DEFAULT 1,
                $COL_RATE_PACER INTEGER DEFAULT 1,
                $COL_VERCEL_HOOK INTEGER DEFAULT 1,
                $COL_GLOBAL_SEARCH INTEGER DEFAULT 1,
                $COL_THEME_MODE TEXT DEFAULT 'TONAL_DARK',
                $COL_FONT_SCALE REAL DEFAULT 1.0,
                $COL_CORNER_RADIUS_DP INTEGER DEFAULT 16,
                $COL_UI_DENSITY TEXT DEFAULT 'NYAMAN',
                $COL_HEX_PRIMARY TEXT DEFAULT '',
                $COL_HEX_SECONDARY TEXT DEFAULT '',
                $COL_HEX_ACCENT TEXT DEFAULT '',
                $COL_HEX_TEXT TEXT DEFAULT '',
                $COL_NEXORA_ENABLED INTEGER DEFAULT 0,
                $COL_NEXORA_THEME_ID TEXT DEFAULT 'LIQUID',
                $COL_NEXORA_DARK_MODE TEXT DEFAULT 'SYSTEM',
                $COL_NEXORA_MOTION TEXT DEFAULT 'PREMIUM',
                $COL_NEXORA_ANIMATED_BG INTEGER DEFAULT 0,
                $COL_NEXORA_CARD_ALPHA REAL DEFAULT 0.62,
                $COL_NEXORA_GRID_COLS INTEGER DEFAULT 3,
                $COL_NEXORA_NAV_LABELS INTEGER DEFAULT 1,
                $COL_GLOBAL_REPO_SYNC INTEGER DEFAULT 1,
                $COL_AUTO_REFRESH_SELECT INTEGER DEFAULT 1,
                $COL_AUTO_REFRESH_PICKER INTEGER DEFAULT 1,
                $COL_AUTO_REFRESH_TAB INTEGER DEFAULT 1,
                $COL_REMEMBER_LAST_REPO INTEGER DEFAULT 1,
                $COL_SYNC_UPLOADER_EXISTING INTEGER DEFAULT 1,
                $COL_AUTO_REFRESH_COOLDOWN INTEGER DEFAULT 15,
                $COL_LAST_SELECTED_REPO TEXT DEFAULT '',
                $COL_SMART_INCREMENTAL_REFRESH INTEGER DEFAULT 1,
                $COL_REFRESH_PERCENT_LIMIT INTEGER DEFAULT 1,
                $COL_REFRESH_LOAD_PERCENT INTEGER DEFAULT 35,
                $COL_FAST_VIRTUALIZED_LOGS INTEGER DEFAULT 1,
                $COL_ERROR_FIRST_LOG_SUMMARY INTEGER DEFAULT 1,
                $COL_LOG_TXT_DOWNLOAD INTEGER DEFAULT 1,
                $COL_CONFIRM_LOG_TXT_TWO_PART INTEGER DEFAULT 1,
                $COL_LOG_TXT_INCLUDE_REPO INTEGER DEFAULT 1,
                $COL_LOG_TXT_INCLUDE_BUILD INTEGER DEFAULT 1,
                $COL_LOG_TXT_DEFAULT_ERROR_ONLY INTEGER DEFAULT 1,
                $COL_CONFIRM_ZIP_CHOICE INTEGER DEFAULT 1,
                $COL_DEFAULT_EXTRACT_ZIP INTEGER DEFAULT 1,
                $COL_ENABLE_WRAP_FOLDER INTEGER DEFAULT 1,
                $COL_ENABLE_INLINE_UPLOAD_FM INTEGER DEFAULT 1,
                $COL_ENABLE_ABOUT_MENU INTEGER DEFAULT 1,
                $COL_SHOW_ABOUT_BASE INTEGER DEFAULT 1,
                $COL_NOTIF_STYLE_MODE TEXT DEFAULT 'ISLAND',
                $COL_NOTIF_POSITION TEXT DEFAULT 'TOP',
                $COL_NOTIF_DURATION TEXT DEFAULT 'NORMAL_4000',
                $COL_ENABLE_TOAST_ENGINE INTEGER DEFAULT 1,
                $COL_ENABLE_TOAST_HAPTIC INTEGER DEFAULT 1,
                $COL_ENABLE_PARALLEL_NATIVE_TOAST INTEGER DEFAULT 0,
                $COL_ENABLE_BG_CRITICAL_TOAST INTEGER DEFAULT 1,
                $COL_ENABLE_TOAST_DETAIL INTEGER DEFAULT 1,
                $COL_ENABLE_HTTP_ERR_TOAST INTEGER DEFAULT 1,
                $COL_PORTRAIT_PROFILE_JSON TEXT DEFAULT '',
                $COL_LANDSCAPE_PROFILE_JSON TEXT DEFAULT '',
                $COL_RECENT_TABS_CACHE_JSON TEXT DEFAULT '[]',
                $COL_ENABLE_LP_FULLSCREEN INTEGER DEFAULT 1,
                $COL_HIDE_SYS_BARS_FULLSCREEN INTEGER DEFAULT 1,
                $COL_ENABLE_FS_DYNAMIC_NOTIF INTEGER DEFAULT 1,
                $COL_FS_SHOW_ALL_PORTRAIT INTEGER DEFAULT 1,
                $COL_FS_SHOW_ALL_LANDSCAPE INTEGER DEFAULT 1,
                $COL_FS_VISIBLE_TABS_CSV TEXT DEFAULT '${AppConfigEntity.DEFAULT_FS_VISIBLE_TABS_CSV}',
                $COL_ALWAYS_USE_FILENAME_COMMIT INTEGER DEFAULT 0,
                $COL_ENABLE_TURBO_DOWNLOAD INTEGER DEFAULT 1,
                $COL_TURBO_CONNECTIONS INTEGER DEFAULT 6,
                $COL_TURBO_BUFFER_KB INTEGER DEFAULT 256,
                $COL_MAIN_MENU_MODE TEXT DEFAULT 'list',
                $COL_ENABLE_MENU_DRAG_DROP INTEGER DEFAULT 0,
                $COL_MAIN_MENU_ORDER_CSV TEXT DEFAULT '',
                $COL_PREVIEW_CACHE_LIMIT_MB INTEGER DEFAULT 100,
                $COL_EDITOR_SEARCH_HISTORY_CSV TEXT DEFAULT '',
                $COL_EDITOR_WORD_WRAP_DEFAULT INTEGER DEFAULT 1,
                $COL_ENABLE_CUSTOM_DL_STORAGE INTEGER DEFAULT 0,
                $COL_DL_STORAGE_MODE TEXT DEFAULT 'SAVED_FOLDER',
                $COL_CUSTOM_DL_TREE_URI TEXT DEFAULT '',
                $COL_CUSTOM_DL_LOCATION_LABEL TEXT DEFAULT '',
                $COL_ENABLE_GLOBAL_ANIM INTEGER DEFAULT 1,
                $COL_ANIM_SPEED_SCALE REAL DEFAULT 1.0,
                $COL_TARGET_REFRESH_FPS INTEGER DEFAULT 60,
                $COL_AUTO_POWER_SAVE INTEGER DEFAULT 1,
                $COL_POWER_SAVE_THRESHOLD INTEGER DEFAULT 20,
                $COL_REDUCE_BLUR_EFFECTS INTEGER DEFAULT 0,
                $COL_AUTO_HIDE_BARS INTEGER DEFAULT 1,
                $COL_LAYOUT_DENSITY_MODE TEXT DEFAULT 'NORMAL',
                $COL_CUSTOM_APP_NAME TEXT DEFAULT 'AlisaGit',
                $COL_APP_ICON_VARIANT TEXT DEFAULT 'DEFAULT_TEAL',
                $COL_ENABLE_SPLASH_SCREEN INTEGER DEFAULT 1,
                $COL_ENABLE_AUTO_PING_SESSION INTEGER DEFAULT 1,
                $COL_CTRL_PANEL_GLOBAL_MODE TEXT DEFAULT 'NORMAL',
                $COL_CTRL_PANEL_PER_TAB_ENABLED INTEGER DEFAULT 0,
                $COL_CTRL_PANEL_PER_TAB_JSON TEXT DEFAULT '{}',
                $COL_EDGE_NOTCH_SIDE TEXT DEFAULT 'RIGHT',
                $COL_EDGE_NOTCH_Y_FRACTION REAL DEFAULT 0.42,
                $COL_AUTO_CLOSE_CTRL_PANEL INTEGER DEFAULT 1,
                $COL_FLOATING_PILL_X REAL DEFAULT 0.82,
                $COL_FLOATING_PILL_Y REAL DEFAULT 0.68,
                $COL_SETTINGS_LAYOUT_MODE TEXT DEFAULT 'TAB',
                $COL_SETTINGS_TAB_POSITION TEXT DEFAULT 'TOP',
                $COL_SETTINGS_TAB_SHOW_ICONS INTEGER DEFAULT 1,
                $COL_SETTINGS_TAB_SHOW_BADGES INTEGER DEFAULT 1,
                $COL_SETTINGS_TAB_LABEL_STYLE TEXT DEFAULT 'SHORT',
                $COL_SETTINGS_TAB_SWIPE_ENABLED INTEGER DEFAULT 1,
                $COL_ENABLE_FLOATING_RAM_DEBUG INTEGER DEFAULT 0,
                $COL_FLOATING_RAM_X REAL DEFAULT 0.04,
                $COL_FLOATING_RAM_Y REAL DEFAULT 0.16,
                $COL_ENABLE_DL_SPEED_LIMIT INTEGER DEFAULT 0,
                $COL_DL_SPEED_LIMIT_KBPS INTEGER DEFAULT 0,
                $COL_ENABLE_UL_SPEED_LIMIT INTEGER DEFAULT 0,
                $COL_UL_SPEED_LIMIT_KBPS INTEGER DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ACCOUNTS (
                $COL_ACC_LOGIN TEXT PRIMARY KEY,
                $COL_ACC_NAME TEXT,
                $COL_ACC_AVATAR TEXT,
                $COL_ACC_TOKEN TEXT,
                $COL_ACC_IS_OAUTH INTEGER,
                $COL_ACC_ADDED_AT INTEGER
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_COMMITS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_REPO_NAME TEXT,
                $COL_OWNER TEXT,
                $COL_COMMIT_SHA TEXT,
                $COL_BRANCH TEXT,
                $COL_FILE_COUNT INTEGER,
                $COL_MESSAGE TEXT,
                $COL_HTML_URL TEXT,
                $COL_TIMESTAMP INTEGER
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_LOGS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_METHOD TEXT,
                $COL_URL TEXT,
                $COL_STATUS_CODE INTEGER,
                $COL_DURATION_MS INTEGER,
                $COL_SUMMARY TEXT,
                $COL_ACTION_SUMMARY TEXT DEFAULT '',
                $COL_RAW_API_MESSAGE TEXT DEFAULT '',
                $COL_TIMESTAMP INTEGER
            )
            """.trimIndent()
        )

        createDownloadsAndQueueTables(db)
        createWebhooksTable(db)
        createUpstreamsTable(db)
        createStagingFilesTable(db)
        createWarehouseTable(db)

        val initialValues = ContentValues().apply {
            put(COL_ID, 1)
            put(COL_CLIENT_ID, "Ov23lizAXWwIXYOXCLKg")
            put(COL_CLIENT_SECRET, "1b02b712f931cc0eed574a1c98a581f63d5fadb7")
            put(COL_SESSION_PASSWORD, "bagja_uploader_secret_session_key_32char_min")
            put(COL_API_URL, "https://api.github.com/")
            put(COL_DEFAULT_BRANCH, "main")
            put(COL_AUTO_README, 1)
            put(COL_AUTO_LICENSE, "MIT")
            put(COL_AUTO_GITIGNORE, "Node")
            put(COL_FAST_EDITOR, 1)
            put(COL_ZIP_DEEP_EDITOR, 1)
            put(COL_SYS_NOTIF, 1)
            put(COL_LOG_ADVISOR, 1)
            put(COL_BRANCH_COMPARE, 1)
            put(COL_AUTO_INSTALL_APK, 1)
            put(COL_SMART_GITIGNORE, 1)
            put(COL_RATE_PACER, 1)
            put(COL_VERCEL_HOOK, 1)
            put(COL_GLOBAL_SEARCH, 1)
            put(COL_THEME_MODE, ThemeMode.TONAL_DARK.name)
            put(COL_FONT_SCALE, 1.0f)
            put(COL_CORNER_RADIUS_DP, 16)
            put(COL_UI_DENSITY, UiDensity.NYAMAN.name)
            put(COL_HEX_PRIMARY, "")
            put(COL_HEX_SECONDARY, "")
            put(COL_HEX_ACCENT, "")
            put(COL_HEX_TEXT, "")
            put(COL_NEXORA_ENABLED, 0)
            put(COL_NEXORA_THEME_ID, "LIQUID")
            put(COL_NEXORA_DARK_MODE, "SYSTEM")
            put(COL_NEXORA_MOTION, "PREMIUM")
            put(COL_NEXORA_ANIMATED_BG, 0)
            put(COL_NEXORA_CARD_ALPHA, 0.62f)
            put(COL_NEXORA_GRID_COLS, 3)
            put(COL_NEXORA_NAV_LABELS, 1)
            put(COL_GLOBAL_REPO_SYNC, 1)
            put(COL_AUTO_REFRESH_SELECT, 1)
            put(COL_AUTO_REFRESH_PICKER, 1)
            put(COL_AUTO_REFRESH_TAB, 1)
            put(COL_REMEMBER_LAST_REPO, 1)
            put(COL_SYNC_UPLOADER_EXISTING, 1)
            put(COL_AUTO_REFRESH_COOLDOWN, 15)
            put(COL_LAST_SELECTED_REPO, "")
            put(COL_SMART_INCREMENTAL_REFRESH, 1)
            put(COL_REFRESH_PERCENT_LIMIT, 1)
            put(COL_REFRESH_LOAD_PERCENT, 35)
            put(COL_FAST_VIRTUALIZED_LOGS, 1)
            put(COL_ERROR_FIRST_LOG_SUMMARY, 1)
            put(COL_LOG_TXT_DOWNLOAD, 1)
            put(COL_CONFIRM_LOG_TXT_TWO_PART, 1)
            put(COL_LOG_TXT_INCLUDE_REPO, 1)
            put(COL_LOG_TXT_INCLUDE_BUILD, 1)
            put(COL_LOG_TXT_DEFAULT_ERROR_ONLY, 1)
            put(COL_CONFIRM_ZIP_CHOICE, 1)
            put(COL_DEFAULT_EXTRACT_ZIP, 1)
            put(COL_ENABLE_WRAP_FOLDER, 1)
            put(COL_ENABLE_INLINE_UPLOAD_FM, 1)
            put(COL_ENABLE_ABOUT_MENU, 1)
            put(COL_SHOW_ABOUT_BASE, 1)
            put(COL_NOTIF_STYLE_MODE, NotificationStyleMode.ISLAND.name)
            put(COL_NOTIF_POSITION, NotificationPosition.TOP.name)
            put(COL_NOTIF_DURATION, NotificationDurationMode.NORMAL_4000.name)
            put(COL_ENABLE_TOAST_ENGINE, 1)
            put(COL_ENABLE_TOAST_HAPTIC, 1)
            put(COL_ENABLE_PARALLEL_NATIVE_TOAST, 0)
            put(COL_ENABLE_BG_CRITICAL_TOAST, 1)
            put(COL_ENABLE_TOAST_DETAIL, 1)
            put(COL_ENABLE_HTTP_ERR_TOAST, 1)
            put(COL_PORTRAIT_PROFILE_JSON, gson.toJson(OrientationLayoutProfile.defaultPortrait()))
            put(COL_LANDSCAPE_PROFILE_JSON, gson.toJson(OrientationLayoutProfile.defaultLandscape()))
            put(COL_RECENT_TABS_CACHE_JSON, "[]")
            put(COL_ENABLE_LP_FULLSCREEN, 1)
            put(COL_HIDE_SYS_BARS_FULLSCREEN, 1)
            put(COL_ENABLE_FS_DYNAMIC_NOTIF, 1)
            put(COL_FS_SHOW_ALL_PORTRAIT, 1)
            put(COL_FS_SHOW_ALL_LANDSCAPE, 1)
            put(COL_FS_VISIBLE_TABS_CSV, AppConfigEntity.DEFAULT_FS_VISIBLE_TABS_CSV)
            put(COL_ALWAYS_USE_FILENAME_COMMIT, 0)
            put(COL_ENABLE_TURBO_DOWNLOAD, 1)
            put(COL_TURBO_CONNECTIONS, 6)
            put(COL_TURBO_BUFFER_KB, 256)
            put(COL_MAIN_MENU_MODE, "list")
            put(COL_ENABLE_MENU_DRAG_DROP, 0)
            put(COL_MAIN_MENU_ORDER_CSV, "")
            put(COL_PREVIEW_CACHE_LIMIT_MB, 100)
            put(COL_EDITOR_SEARCH_HISTORY_CSV, "")
            put(COL_EDITOR_WORD_WRAP_DEFAULT, 1)
            put(COL_ENABLE_CUSTOM_DL_STORAGE, 0)
            put(COL_DL_STORAGE_MODE, "SAVED_FOLDER")
            put(COL_CUSTOM_DL_TREE_URI, "")
            put(COL_CUSTOM_DL_LOCATION_LABEL, "")
            put(COL_ENABLE_GLOBAL_ANIM, 1)
            put(COL_ANIM_SPEED_SCALE, 1.0f)
            put(COL_TARGET_REFRESH_FPS, 60)
            put(COL_AUTO_POWER_SAVE, 1)
            put(COL_POWER_SAVE_THRESHOLD, 20)
            put(COL_REDUCE_BLUR_EFFECTS, 0)
            put(COL_AUTO_HIDE_BARS, 1)
            put(COL_LAYOUT_DENSITY_MODE, "NORMAL")
            put(COL_CUSTOM_APP_NAME, "AlisaGit")
            put(COL_APP_ICON_VARIANT, "DEFAULT_TEAL")
            put(COL_ENABLE_SPLASH_SCREEN, 1)
            put(COL_ENABLE_AUTO_PING_SESSION, 1)
            put(COL_CTRL_PANEL_GLOBAL_MODE, "NORMAL")
            put(COL_CTRL_PANEL_PER_TAB_ENABLED, 0)
            put(COL_CTRL_PANEL_PER_TAB_JSON, "{}")
            put(COL_EDGE_NOTCH_SIDE, "RIGHT")
            put(COL_EDGE_NOTCH_Y_FRACTION, 0.42f)
            put(COL_AUTO_CLOSE_CTRL_PANEL, 1)
            put(COL_FLOATING_PILL_X, 0.82f)
            put(COL_FLOATING_PILL_Y, 0.68f)
            put(COL_SETTINGS_LAYOUT_MODE, "TAB")
            put(COL_SETTINGS_TAB_POSITION, "TOP")
            put(COL_SETTINGS_TAB_SHOW_ICONS, 1)
            put(COL_SETTINGS_TAB_SHOW_BADGES, 1)
            put(COL_SETTINGS_TAB_LABEL_STYLE, "SHORT")
            put(COL_SETTINGS_TAB_SWIPE_ENABLED, 1)
            put(COL_ENABLE_FLOATING_RAM_DEBUG, 0)
            put(COL_FLOATING_RAM_X, 0.04f)
            put(COL_FLOATING_RAM_Y, 0.16f)
            put(COL_ENABLE_DL_SPEED_LIMIT, 0)
            put(COL_DL_SPEED_LIMIT_KBPS, 0)
            put(COL_ENABLE_UL_SPEED_LIMIT, 0)
            put(COL_UL_SPEED_LIMIT_KBPS, 0)
        }
        db.insertWithOnConflict(TABLE_CONFIG, null, initialValues, SQLiteDatabase.CONFLICT_IGNORE)
    }

    private fun createDownloadsAndQueueTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_DOWNLOADS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_DL_REPO TEXT,
                $COL_DL_FILENAME TEXT,
                $COL_DL_TYPE TEXT,
                $COL_DL_LOCAL_PATH TEXT,
                $COL_DL_SIZE INTEGER,
                $COL_DL_RUN_ID INTEGER,
                $COL_DL_CREATED_AT INTEGER
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_UPLOAD_QUEUE (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_UQ_BATCH_ID TEXT,
                $COL_UQ_OWNER TEXT,
                $COL_UQ_REPO TEXT,
                $COL_UQ_BRANCH TEXT,
                $COL_UQ_MSG TEXT,
                $COL_UQ_MODE TEXT,
                $COL_UQ_FILE_PATH TEXT,
                $COL_UQ_LOCAL_PATH TEXT,
                $COL_UQ_SIZE INTEGER,
                $COL_UQ_BLOB_SHA TEXT,
                $COL_UQ_STATUS TEXT,
                $COL_UQ_UPDATED_AT INTEGER
            )
            """.trimIndent()
        )
    }

    private fun createWebhooksTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_WEBHOOKS (
                $COL_WH_REPO TEXT PRIMARY KEY,
                $COL_WH_URL TEXT,
                $COL_WH_LAST_AT INTEGER DEFAULT 0
            )
            """.trimIndent()
        )
    }

    private fun createUpstreamsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_UPSTREAMS (
                $COL_UP_REPO TEXT PRIMARY KEY,
                $COL_UP_SOURCE TEXT,
                $COL_UP_BRANCHES TEXT DEFAULT 'main',
                $COL_UP_SYNCED_AT INTEGER DEFAULT 0
            )
            """.trimIndent()
        )
    }

    private fun createStagingFilesTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_STAGING_FILES (
                $COL_ST_PATH TEXT PRIMARY KEY,
                $COL_ST_RAW_PATH TEXT,
                $COL_ST_LOCAL_PATH TEXT,
                $COL_ST_CONTENT_B64 TEXT,
                $COL_ST_SIZE INTEGER DEFAULT 0,
                $COL_ST_SELECTED INTEGER DEFAULT 1,
                $COL_ST_MODIFIED INTEGER DEFAULT 0,
                $COL_ST_UPDATED_AT INTEGER DEFAULT 0
            )
            """.trimIndent()
        )
    }

    private fun createWarehouseTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_WAREHOUSE (
                $COL_PW_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_PW_TITLE TEXT NOT NULL,
                $COL_PW_CATEGORY TEXT NOT NULL,
                $COL_PW_REPO TEXT DEFAULT '',
                $COL_PW_BRANCH TEXT DEFAULT 'main',
                $COL_PW_PATH TEXT DEFAULT '',
                $COL_PW_PREVIEW TEXT DEFAULT '',
                $COL_PW_PAYLOAD TEXT DEFAULT '',
                $COL_PW_COMMIT_MSG TEXT DEFAULT '',
                $COL_PW_UPDATED_AT INTEGER DEFAULT 0
            )
            """.trimIndent()
        )
    }

    private fun ensureTableColumn(db: SQLiteDatabase, tableName: String, columnName: String, definition: String) {
        val existingCols = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info($tableName)", null).use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIdx >= 0) existingCols.add(cursor.getString(nameIdx))
            }
        }
        if (!existingCols.contains(columnName)) {
            db.execSQL("ALTER TABLE $tableName ADD COLUMN $columnName $definition")
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 3) {
            createDownloadsAndQueueTables(db)
            db.execSQL(
                "UPDATE $TABLE_CONFIG SET $COL_CLIENT_ID = 'Ov23lizAXWwIXYOXCLKg' WHERE $COL_CLIENT_ID IS NULL OR $COL_CLIENT_ID = ''"
            )
            db.execSQL(
                "UPDATE $TABLE_CONFIG SET $COL_CLIENT_SECRET = '1b02b712f931cc0eed574a1c98a581f63d5fadb7' WHERE $COL_CLIENT_SECRET IS NULL OR $COL_CLIENT_SECRET = ''"
            )
        }
        if (oldVersion < 4) {
            ensureTableColumn(db, TABLE_CONFIG, COL_FAST_EDITOR, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_ZIP_DEEP_EDITOR, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_SYS_NOTIF, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_LOG_ADVISOR, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_BRANCH_COMPARE, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_AUTO_INSTALL_APK, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_SMART_GITIGNORE, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_RATE_PACER, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_VERCEL_HOOK, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_GLOBAL_SEARCH, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_THEME_MODE, "TEXT DEFAULT 'TONAL_DARK'")
            ensureTableColumn(db, TABLE_CONFIG, COL_FONT_SCALE, "REAL DEFAULT 1.0")
            ensureTableColumn(db, TABLE_CONFIG, COL_HEX_PRIMARY, "TEXT DEFAULT ''")
            ensureTableColumn(db, TABLE_CONFIG, COL_HEX_SECONDARY, "TEXT DEFAULT ''")
            ensureTableColumn(db, TABLE_CONFIG, COL_HEX_ACCENT, "TEXT DEFAULT ''")
            ensureTableColumn(db, TABLE_CONFIG, COL_HEX_TEXT, "TEXT DEFAULT ''")
            createWebhooksTable(db)
        }
        if (oldVersion < 5) {
            ensureTableColumn(db, TABLE_CONFIG, COL_CORNER_RADIUS_DP, "INTEGER DEFAULT 16")
            ensureTableColumn(db, TABLE_CONFIG, COL_UI_DENSITY, "TEXT DEFAULT 'NYAMAN'")
            ensureTableColumn(db, TABLE_LOGS, COL_ACTION_SUMMARY, "TEXT DEFAULT ''")
            ensureTableColumn(db, TABLE_LOGS, COL_RAW_API_MESSAGE, "TEXT DEFAULT ''")
        }
        if (oldVersion < 6) {
            createUpstreamsTable(db)
        }
        if (oldVersion < 7) {
            createStagingFilesTable(db)
        }
        if (oldVersion < 8) {
            ensureTableColumn(db, TABLE_CONFIG, COL_NEXORA_ENABLED, "INTEGER DEFAULT 0")
            ensureTableColumn(db, TABLE_CONFIG, COL_NEXORA_THEME_ID, "TEXT DEFAULT 'LIQUID'")
            ensureTableColumn(db, TABLE_CONFIG, COL_NEXORA_DARK_MODE, "TEXT DEFAULT 'SYSTEM'")
            ensureTableColumn(db, TABLE_CONFIG, COL_NEXORA_MOTION, "TEXT DEFAULT 'PREMIUM'")
            ensureTableColumn(db, TABLE_CONFIG, COL_NEXORA_ANIMATED_BG, "INTEGER DEFAULT 0")
            ensureTableColumn(db, TABLE_CONFIG, COL_NEXORA_CARD_ALPHA, "REAL DEFAULT 0.62")
            ensureTableColumn(db, TABLE_CONFIG, COL_NEXORA_GRID_COLS, "INTEGER DEFAULT 3")
            ensureTableColumn(db, TABLE_CONFIG, COL_NEXORA_NAV_LABELS, "INTEGER DEFAULT 1")
        }
        if (oldVersion < 9) {
            db.execSQL(
                "UPDATE $TABLE_CONFIG SET $COL_THEME_MODE = 'TONAL_DARK', $COL_NEXORA_ENABLED = 0, $COL_NEXORA_ANIMATED_BG = 0 WHERE $COL_ID = 1"
            )
        }
        if (oldVersion < 10) {
            ensureTableColumn(db, TABLE_CONFIG, COL_GLOBAL_REPO_SYNC, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_AUTO_REFRESH_SELECT, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_AUTO_REFRESH_PICKER, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_AUTO_REFRESH_TAB, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_REMEMBER_LAST_REPO, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_SYNC_UPLOADER_EXISTING, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_AUTO_REFRESH_COOLDOWN, "INTEGER DEFAULT 15")
            ensureTableColumn(db, TABLE_CONFIG, COL_LAST_SELECTED_REPO, "TEXT DEFAULT ''")
        }
        if (oldVersion < 11) {
            ensureTableColumn(db, TABLE_CONFIG, COL_SMART_INCREMENTAL_REFRESH, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_REFRESH_PERCENT_LIMIT, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_REFRESH_LOAD_PERCENT, "INTEGER DEFAULT 35")
            ensureTableColumn(db, TABLE_CONFIG, COL_FAST_VIRTUALIZED_LOGS, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_ERROR_FIRST_LOG_SUMMARY, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_LOG_TXT_DOWNLOAD, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_CONFIRM_LOG_TXT_TWO_PART, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_LOG_TXT_INCLUDE_REPO, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_LOG_TXT_INCLUDE_BUILD, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_LOG_TXT_DEFAULT_ERROR_ONLY, "INTEGER DEFAULT 1")
        }
        if (oldVersion < 12) {
            ensureTableColumn(db, TABLE_CONFIG, COL_CONFIRM_ZIP_CHOICE, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_DEFAULT_EXTRACT_ZIP, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_WRAP_FOLDER, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_INLINE_UPLOAD_FM, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_ABOUT_MENU, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_SHOW_ABOUT_BASE, "INTEGER DEFAULT 1")
        }
        if (oldVersion < 13) {
            ensureTableColumn(db, TABLE_CONFIG, COL_NOTIF_STYLE_MODE, "TEXT DEFAULT 'ISLAND'")
            ensureTableColumn(db, TABLE_CONFIG, COL_NOTIF_POSITION, "TEXT DEFAULT 'TOP'")
            ensureTableColumn(db, TABLE_CONFIG, COL_NOTIF_DURATION, "TEXT DEFAULT 'NORMAL_4000'")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_TOAST_ENGINE, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_TOAST_HAPTIC, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_PARALLEL_NATIVE_TOAST, "INTEGER DEFAULT 0")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_BG_CRITICAL_TOAST, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_TOAST_DETAIL, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_HTTP_ERR_TOAST, "INTEGER DEFAULT 1")
        }
        if (oldVersion < 14) {
            ensureTableColumn(db, TABLE_CONFIG, COL_PORTRAIT_PROFILE_JSON, "TEXT DEFAULT ''")
            ensureTableColumn(db, TABLE_CONFIG, COL_LANDSCAPE_PROFILE_JSON, "TEXT DEFAULT ''")
            ensureTableColumn(db, TABLE_CONFIG, COL_RECENT_TABS_CACHE_JSON, "TEXT DEFAULT '[]'")
        }
        if (oldVersion < 15) {
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_LP_FULLSCREEN, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_HIDE_SYS_BARS_FULLSCREEN, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_FS_DYNAMIC_NOTIF, "INTEGER DEFAULT 1")
        }
        if (oldVersion < 16) {
            ensureTableColumn(db, TABLE_CONFIG, COL_FS_SHOW_ALL_PORTRAIT, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_FS_SHOW_ALL_LANDSCAPE, "INTEGER DEFAULT 1")
            ensureTableColumn(
                db,
                TABLE_CONFIG,
                COL_FS_VISIBLE_TABS_CSV,
                "TEXT DEFAULT '${AppConfigEntity.DEFAULT_FS_VISIBLE_TABS_CSV}'"
            )
        }
        if (oldVersion < 17) {
            ensureTableColumn(db, TABLE_CONFIG, COL_ALWAYS_USE_FILENAME_COMMIT, "INTEGER DEFAULT 0")
        }
        if (oldVersion < 18) {
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_TURBO_DOWNLOAD, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_TURBO_CONNECTIONS, "INTEGER DEFAULT 6")
            ensureTableColumn(db, TABLE_CONFIG, COL_TURBO_BUFFER_KB, "INTEGER DEFAULT 256")
        }
        if (oldVersion < 19) {
            ensureTableColumn(db, TABLE_CONFIG, COL_MAIN_MENU_MODE, "TEXT DEFAULT 'list'")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_MENU_DRAG_DROP, "INTEGER DEFAULT 0")
            ensureTableColumn(db, TABLE_CONFIG, COL_MAIN_MENU_ORDER_CSV, "TEXT DEFAULT ''")
        }
        if (oldVersion < 20) {
            ensureTableColumn(db, TABLE_CONFIG, COL_PREVIEW_CACHE_LIMIT_MB, "INTEGER DEFAULT 100")
            ensureTableColumn(db, TABLE_CONFIG, COL_EDITOR_SEARCH_HISTORY_CSV, "TEXT DEFAULT ''")
            ensureTableColumn(db, TABLE_CONFIG, COL_EDITOR_WORD_WRAP_DEFAULT, "INTEGER DEFAULT 1")
            createWarehouseTable(db)
        }
        if (oldVersion < 21) {
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_CUSTOM_DL_STORAGE, "INTEGER DEFAULT 0")
            ensureTableColumn(db, TABLE_CONFIG, COL_DL_STORAGE_MODE, "TEXT DEFAULT 'SAVED_FOLDER'")
            ensureTableColumn(db, TABLE_CONFIG, COL_CUSTOM_DL_TREE_URI, "TEXT DEFAULT ''")
            ensureTableColumn(db, TABLE_CONFIG, COL_CUSTOM_DL_LOCATION_LABEL, "TEXT DEFAULT ''")
        }
        if (oldVersion < 22) {
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_GLOBAL_ANIM, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_ANIM_SPEED_SCALE, "REAL DEFAULT 1.0")
            ensureTableColumn(db, TABLE_CONFIG, COL_TARGET_REFRESH_FPS, "INTEGER DEFAULT 60")
            ensureTableColumn(db, TABLE_CONFIG, COL_AUTO_POWER_SAVE, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_POWER_SAVE_THRESHOLD, "INTEGER DEFAULT 20")
            ensureTableColumn(db, TABLE_CONFIG, COL_REDUCE_BLUR_EFFECTS, "INTEGER DEFAULT 0")
            ensureTableColumn(db, TABLE_CONFIG, COL_AUTO_HIDE_BARS, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_LAYOUT_DENSITY_MODE, "TEXT DEFAULT 'NORMAL'")
            ensureTableColumn(db, TABLE_CONFIG, COL_CUSTOM_APP_NAME, "TEXT DEFAULT 'AlisaGit'")
            ensureTableColumn(db, TABLE_CONFIG, COL_APP_ICON_VARIANT, "TEXT DEFAULT 'DEFAULT_TEAL'")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_SPLASH_SCREEN, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_AUTO_PING_SESSION, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_CTRL_PANEL_GLOBAL_MODE, "TEXT DEFAULT 'NORMAL'")
            ensureTableColumn(db, TABLE_CONFIG, COL_CTRL_PANEL_PER_TAB_ENABLED, "INTEGER DEFAULT 0")
            ensureTableColumn(db, TABLE_CONFIG, COL_CTRL_PANEL_PER_TAB_JSON, "TEXT DEFAULT '{}'")
            ensureTableColumn(db, TABLE_CONFIG, COL_EDGE_NOTCH_SIDE, "TEXT DEFAULT 'RIGHT'")
            ensureTableColumn(db, TABLE_CONFIG, COL_EDGE_NOTCH_Y_FRACTION, "REAL DEFAULT 0.42")
            ensureTableColumn(db, TABLE_CONFIG, COL_AUTO_CLOSE_CTRL_PANEL, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_FLOATING_PILL_X, "REAL DEFAULT 0.82")
            ensureTableColumn(db, TABLE_CONFIG, COL_FLOATING_PILL_Y, "REAL DEFAULT 0.68")
        }
        if (oldVersion < 23) {
            ensureTableColumn(db, TABLE_CONFIG, COL_SETTINGS_LAYOUT_MODE, "TEXT DEFAULT 'TAB'")
            ensureTableColumn(db, TABLE_CONFIG, COL_SETTINGS_TAB_POSITION, "TEXT DEFAULT 'TOP'")
            ensureTableColumn(db, TABLE_CONFIG, COL_SETTINGS_TAB_SHOW_ICONS, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_SETTINGS_TAB_SHOW_BADGES, "INTEGER DEFAULT 1")
            ensureTableColumn(db, TABLE_CONFIG, COL_SETTINGS_TAB_LABEL_STYLE, "TEXT DEFAULT 'SHORT'")
            ensureTableColumn(db, TABLE_CONFIG, COL_SETTINGS_TAB_SWIPE_ENABLED, "INTEGER DEFAULT 1")
        }
        if (oldVersion < 24) {
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_FLOATING_RAM_DEBUG, "INTEGER DEFAULT 0")
            ensureTableColumn(db, TABLE_CONFIG, COL_FLOATING_RAM_X, "REAL DEFAULT 0.04")
            ensureTableColumn(db, TABLE_CONFIG, COL_FLOATING_RAM_Y, "REAL DEFAULT 0.16")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_DL_SPEED_LIMIT, "INTEGER DEFAULT 0")
            ensureTableColumn(db, TABLE_CONFIG, COL_DL_SPEED_LIMIT_KBPS, "INTEGER DEFAULT 0")
            ensureTableColumn(db, TABLE_CONFIG, COL_ENABLE_UL_SPEED_LIMIT, "INTEGER DEFAULT 0")
            ensureTableColumn(db, TABLE_CONFIG, COL_UL_SPEED_LIMIT_KBPS, "INTEGER DEFAULT 0")
        }
    }

    private fun android.database.Cursor.getIntOrDefault(col: String, default: Int): Int {
        val idx = getColumnIndex(col)
        return if (idx >= 0 && !isNull(idx)) getInt(idx) else default
    }

    private fun android.database.Cursor.getFloatOrDefault(col: String, default: Float): Float {
        val idx = getColumnIndex(col)
        return if (idx >= 0 && !isNull(idx)) getFloat(idx) else default
    }

    private fun android.database.Cursor.getStringOrDefault(col: String, default: String): String {
        val idx = getColumnIndex(col)
        return if (idx >= 0 && !isNull(idx)) getString(idx) ?: default else default
    }

    private fun loadConfigSynchronously() {
        try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT * FROM $TABLE_CONFIG WHERE $COL_ID = 1", null)
            if (cursor.moveToFirst()) {
                val rawCid = cursor.getStringOrDefault(COL_CLIENT_ID, "")
                val rawCsec = cursor.getStringOrDefault(COL_CLIENT_SECRET, "")
                val themeModeRaw = cursor.getStringOrDefault(COL_THEME_MODE, ThemeMode.TONAL_DARK.name)
                val themeMode = runCatching { ThemeMode.valueOf(themeModeRaw) }.getOrDefault(ThemeMode.TONAL_DARK)
                val densityRaw = cursor.getStringOrDefault(COL_UI_DENSITY, UiDensity.NYAMAN.name)
                val uiDensity = runCatching { UiDensity.valueOf(densityRaw) }.getOrDefault(UiDensity.NYAMAN)

                val entity = AppConfigEntity(
                    clientId = rawCid.ifBlank { "Ov23lizAXWwIXYOXCLKg" },
                    clientSecret = rawCsec.ifBlank { "1b02b712f931cc0eed574a1c98a581f63d5fadb7" },
                    sessionPassword = cursor.getStringOrDefault(COL_SESSION_PASSWORD, "")
                        .ifBlank { "bagja_uploader_secret_session_key_32char_min" },
                    githubApiUrl = cursor.getStringOrDefault(COL_API_URL, "")
                        .ifBlank { "https://api.github.com/" },
                    defaultBranch = cursor.getStringOrDefault(COL_DEFAULT_BRANCH, "")
                        .ifBlank { "main" },
                    autoReadme = cursor.getIntOrDefault(COL_AUTO_README, 1) == 1,
                    autoLicense = cursor.getStringOrDefault(COL_AUTO_LICENSE, "MIT"),
                    autoGitignore = cursor.getStringOrDefault(COL_AUTO_GITIGNORE, "Node"),
                    useFastHighSpeedEditor = cursor.getIntOrDefault(COL_FAST_EDITOR, 1) == 1,
                    enableZipDeepEditor = cursor.getIntOrDefault(COL_ZIP_DEEP_EDITOR, 1) == 1,
                    enableSystemNotifications = cursor.getIntOrDefault(COL_SYS_NOTIF, 1) == 1,
                    enableLogErrorAdvisor = cursor.getIntOrDefault(COL_LOG_ADVISOR, 1) == 1,
                    enableBranchCompare = cursor.getIntOrDefault(COL_BRANCH_COMPARE, 1) == 1,
                    enableAutoInstallApk = cursor.getIntOrDefault(COL_AUTO_INSTALL_APK, 1) == 1,
                    enableSmartGitignore = cursor.getIntOrDefault(COL_SMART_GITIGNORE, 1) == 1,
                    enableRateLimitPacer = cursor.getIntOrDefault(COL_RATE_PACER, 1) == 1,
                    enableVercelWebhook = cursor.getIntOrDefault(COL_VERCEL_HOOK, 1) == 1,
                    enableGlobalRepoSearch = cursor.getIntOrDefault(COL_GLOBAL_SEARCH, 1) == 1,
                    enableGlobalRepoSync = cursor.getIntOrDefault(COL_GLOBAL_REPO_SYNC, 1) == 1,
                    enableAutoRefreshOnRepoSelect = cursor.getIntOrDefault(COL_AUTO_REFRESH_SELECT, 1) == 1,
                    enableAutoRefreshOnPickerOpen = cursor.getIntOrDefault(COL_AUTO_REFRESH_PICKER, 1) == 1,
                    enableAutoRefreshOnTabSwitch = cursor.getIntOrDefault(COL_AUTO_REFRESH_TAB, 1) == 1,
                    enableRememberLastRepo = cursor.getIntOrDefault(COL_REMEMBER_LAST_REPO, 1) == 1,
                    syncUploaderToExistingMode = cursor.getIntOrDefault(COL_SYNC_UPLOADER_EXISTING, 1) == 1,
                    repoAutoRefreshCooldownSec = cursor.getIntOrDefault(COL_AUTO_REFRESH_COOLDOWN, 15).coerceIn(0, 120),
                    lastSelectedRepoFullName = cursor.getStringOrDefault(COL_LAST_SELECTED_REPO, ""),
                    enableSmartIncrementalRefresh = cursor.getIntOrDefault(COL_SMART_INCREMENTAL_REFRESH, 1) == 1,
                    enableRefreshPercentLimit = cursor.getIntOrDefault(COL_REFRESH_PERCENT_LIMIT, 1) == 1,
                    refreshLoadPercent = cursor.getIntOrDefault(COL_REFRESH_LOAD_PERCENT, 35).coerceIn(1, 100),
                    enableFastVirtualizedLogs = cursor.getIntOrDefault(COL_FAST_VIRTUALIZED_LOGS, 1) == 1,
                    enableErrorFirstLogSummary = cursor.getIntOrDefault(COL_ERROR_FIRST_LOG_SUMMARY, 1) == 1,
                    enableLogTxtDownload = cursor.getIntOrDefault(COL_LOG_TXT_DOWNLOAD, 1) == 1,
                    confirmLogTxtTwoPart = cursor.getIntOrDefault(COL_CONFIRM_LOG_TXT_TWO_PART, 1) == 1,
                    logTxtIncludeRepoName = cursor.getIntOrDefault(COL_LOG_TXT_INCLUDE_REPO, 1) == 1,
                    logTxtIncludeBuildName = cursor.getIntOrDefault(COL_LOG_TXT_INCLUDE_BUILD, 1) == 1,
                    logTxtDefaultErrorOnly = cursor.getIntOrDefault(COL_LOG_TXT_DEFAULT_ERROR_ONLY, 1) == 1,
                    confirmZipArchiveChoice = cursor.getIntOrDefault(COL_CONFIRM_ZIP_CHOICE, 1) == 1,
                    defaultExtractZipWhenPromptOff = cursor.getIntOrDefault(COL_DEFAULT_EXTRACT_ZIP, 1) == 1,
                    enableWrapToFolderAction = cursor.getIntOrDefault(COL_ENABLE_WRAP_FOLDER, 1) == 1,
                    enableInlineUploadFileManager = cursor.getIntOrDefault(COL_ENABLE_INLINE_UPLOAD_FM, 1) == 1,
                    enableAboutMenuShortcut = cursor.getIntOrDefault(COL_ENABLE_ABOUT_MENU, 1) == 1,
                    showAboutBaseInspirationCard = cursor.getIntOrDefault(COL_SHOW_ABOUT_BASE, 1) == 1,
                    notificationStyleMode = NotificationStyleMode.fromNameOrId(
                        cursor.getStringOrDefault(COL_NOTIF_STYLE_MODE, NotificationStyleMode.ISLAND.name)
                    ),
                    notificationPosition = NotificationPosition.fromNameOrId(
                        cursor.getStringOrDefault(COL_NOTIF_POSITION, NotificationPosition.TOP.name)
                    ),
                    notificationDurationMode = NotificationDurationMode.fromNameOrId(
                        cursor.getStringOrDefault(COL_NOTIF_DURATION, NotificationDurationMode.NORMAL_4000.name)
                    ),
                    enableFloatingToastEngine = cursor.getIntOrDefault(COL_ENABLE_TOAST_ENGINE, 1) == 1,
                    enableToastHaptic = cursor.getIntOrDefault(COL_ENABLE_TOAST_HAPTIC, 1) == 1,
                    enableParallelNativeToast = cursor.getIntOrDefault(COL_ENABLE_PARALLEL_NATIVE_TOAST, 0) == 1,
                    enableBackgroundCriticalNativeToast = cursor.getIntOrDefault(COL_ENABLE_BG_CRITICAL_TOAST, 1) == 1,
                    enableToastDetailedInfo = cursor.getIntOrDefault(COL_ENABLE_TOAST_DETAIL, 1) == 1,
                    enableHttpErrorFloatingToast = cursor.getIntOrDefault(COL_ENABLE_HTTP_ERR_TOAST, 1) == 1,
                    themeSettings = ThemeSettingsEntity(
                        themeMode = themeMode,
                        fontScale = cursor.getFloatOrDefault(COL_FONT_SCALE, 1.0f).coerceIn(0.8f, 1.4f),
                        cornerRadiusDp = cursor.getIntOrDefault(COL_CORNER_RADIUS_DP, 16).coerceIn(6, 28),
                        uiDensity = uiDensity,
                        customPrimaryHex = cursor.getStringOrDefault(COL_HEX_PRIMARY, ""),
                        customSecondaryHex = cursor.getStringOrDefault(COL_HEX_SECONDARY, ""),
                        customAccentHex = cursor.getStringOrDefault(COL_HEX_ACCENT, ""),
                        customTextHex = cursor.getStringOrDefault(COL_HEX_TEXT, ""),
                        nexoraEnabled = cursor.getIntOrDefault(COL_NEXORA_ENABLED, 0) == 1,
                        nexoraThemeId = cursor.getStringOrDefault(COL_NEXORA_THEME_ID, "LIQUID").ifBlank { "LIQUID" },
                        nexoraDarkMode = cursor.getStringOrDefault(COL_NEXORA_DARK_MODE, "SYSTEM").ifBlank { "SYSTEM" },
                        nexoraMotionLevel = cursor.getStringOrDefault(COL_NEXORA_MOTION, "PREMIUM").ifBlank { "PREMIUM" },
                        nexoraAnimatedBg = cursor.getIntOrDefault(COL_NEXORA_ANIMATED_BG, 0) == 1,
                        nexoraCardAlpha = cursor.getFloatOrDefault(COL_NEXORA_CARD_ALPHA, 0.62f).coerceIn(0.30f, 0.95f),
                        nexoraGridColumns = cursor.getIntOrDefault(COL_NEXORA_GRID_COLS, 3).coerceIn(2, 5),
                        nexoraNavLabels = cursor.getIntOrDefault(COL_NEXORA_NAV_LABELS, 1) == 1
                    ),
                    portraitProfile = parseProfile(
                        cursor.getStringOrDefault(COL_PORTRAIT_PROFILE_JSON, ""),
                        OrientationLayoutProfile.defaultPortrait()
                    ),
                    landscapeProfile = parseProfile(
                        cursor.getStringOrDefault(COL_LANDSCAPE_PROFILE_JSON, ""),
                        OrientationLayoutProfile.defaultLandscape()
                    ),
                    recentTabsCache = parseRecentTabs(
                        cursor.getStringOrDefault(COL_RECENT_TABS_CACHE_JSON, "[]")
                    ),
                    enableHamburgerLongPressFullscreen = cursor.getIntOrDefault(COL_ENABLE_LP_FULLSCREEN, 1) == 1,
                    hideSystemBarsInFullscreen = cursor.getIntOrDefault(COL_HIDE_SYS_BARS_FULLSCREEN, 1) == 1,
                    enableFullscreenDynamicNotification = cursor.getIntOrDefault(COL_ENABLE_FS_DYNAMIC_NOTIF, 1) == 1,
                    fsShowAllTabsPortrait = cursor.getIntOrDefault(COL_FS_SHOW_ALL_PORTRAIT, 1) == 1,
                    fsShowAllTabsLandscape = cursor.getIntOrDefault(COL_FS_SHOW_ALL_LANDSCAPE, 1) == 1,
                    fsVisibleTabsCsv = cursor.getStringOrDefault(
                        COL_FS_VISIBLE_TABS_CSV,
                        AppConfigEntity.DEFAULT_FS_VISIBLE_TABS_CSV
                    ),
                    alwaysUseFileNameInCommit = cursor.getIntOrDefault(COL_ALWAYS_USE_FILENAME_COMMIT, 0) == 1,
                    enableTurboStreamingDownload = cursor.getIntOrDefault(COL_ENABLE_TURBO_DOWNLOAD, 1) == 1,
                    turboDownloadConnections = cursor.getIntOrDefault(COL_TURBO_CONNECTIONS, 6).coerceIn(1, 8),
                    turboBufferSizeKb = cursor.getIntOrDefault(COL_TURBO_BUFFER_KB, 256).coerceIn(64, 512),
                    mainMenuMode = cursor.getStringOrDefault(COL_MAIN_MENU_MODE, "list"),
                    enableMenuDragDrop = cursor.getIntOrDefault(COL_ENABLE_MENU_DRAG_DROP, 0) == 1,
                    mainMenuOrderCsv = cursor.getStringOrDefault(COL_MAIN_MENU_ORDER_CSV, ""),
                    previewCacheLimitMb = cursor.getIntOrDefault(COL_PREVIEW_CACHE_LIMIT_MB, 100).coerceIn(25, 2048),
                    editorSearchHistoryCsv = cursor.getStringOrDefault(COL_EDITOR_SEARCH_HISTORY_CSV, ""),
                    editorWordWrapDefault = cursor.getIntOrDefault(COL_EDITOR_WORD_WRAP_DEFAULT, 1) == 1,
                    enableCustomDownloadStorage = cursor.getIntOrDefault(COL_ENABLE_CUSTOM_DL_STORAGE, 0) == 1,
                    downloadStorageMode = cursor.getStringOrDefault(COL_DL_STORAGE_MODE, "SAVED_FOLDER").ifBlank { "SAVED_FOLDER" },
                    customDownloadTreeUri = cursor.getStringOrDefault(COL_CUSTOM_DL_TREE_URI, ""),
                    customDownloadLocationLabel = cursor.getStringOrDefault(COL_CUSTOM_DL_LOCATION_LABEL, ""),
                    enableGlobalAnimations = cursor.getIntOrDefault(COL_ENABLE_GLOBAL_ANIM, 1) == 1,
                    animationSpeedScale = dev.bagja.alisagit.util.PerformancePolicyEngine.clampAnimationSpeed(
                        cursor.getFloatOrDefault(COL_ANIM_SPEED_SCALE, 1.0f)
                    ),
                    targetRefreshFps = dev.bagja.alisagit.util.PerformancePolicyEngine.snapToAllowedFps(
                        cursor.getIntOrDefault(COL_TARGET_REFRESH_FPS, 60)
                    ),
                    autoPowerSaveEnabled = cursor.getIntOrDefault(COL_AUTO_POWER_SAVE, 1) == 1,
                    powerSaveBatteryThreshold = dev.bagja.alisagit.util.PerformancePolicyEngine.clampBatteryThreshold(
                        cursor.getIntOrDefault(COL_POWER_SAVE_THRESHOLD, 20)
                    ),
                    reduceBlurEffects = cursor.getIntOrDefault(COL_REDUCE_BLUR_EFFECTS, 0) == 1,
                    autoHideBarsOnScroll = cursor.getIntOrDefault(COL_AUTO_HIDE_BARS, 1) == 1,
                    layoutDensityMode = cursor.getStringOrDefault(COL_LAYOUT_DENSITY_MODE, "NORMAL").ifBlank { "NORMAL" },
                    customAppName = cursor.getStringOrDefault(COL_CUSTOM_APP_NAME, "AlisaGit").ifBlank { "AlisaGit" },
                    appIconVariant = cursor.getStringOrDefault(COL_APP_ICON_VARIANT, "DEFAULT_TEAL").ifBlank { "DEFAULT_TEAL" },
                    enableSplashScreen = cursor.getIntOrDefault(COL_ENABLE_SPLASH_SCREEN, 1) == 1,
                    enableAutoPingSession = cursor.getIntOrDefault(COL_ENABLE_AUTO_PING_SESSION, 1) == 1,
                    controlPanelGlobalMode = cursor.getStringOrDefault(COL_CTRL_PANEL_GLOBAL_MODE, "NORMAL").ifBlank { "NORMAL" },
                    controlPanelPerTabEnabled = cursor.getIntOrDefault(COL_CTRL_PANEL_PER_TAB_ENABLED, 0) == 1,
                    controlPanelPerTabJson = cursor.getStringOrDefault(COL_CTRL_PANEL_PER_TAB_JSON, "{}").ifBlank { "{}" },
                    edgeNotchSide = cursor.getStringOrDefault(COL_EDGE_NOTCH_SIDE, "RIGHT").ifBlank { "RIGHT" },
                    edgeNotchYFraction = cursor.getFloatOrDefault(COL_EDGE_NOTCH_Y_FRACTION, 0.42f).coerceIn(0.14f, 0.84f),
                    autoCloseControlPanel = cursor.getIntOrDefault(COL_AUTO_CLOSE_CTRL_PANEL, 1) == 1,
                    floatingPillXFraction = cursor.getFloatOrDefault(COL_FLOATING_PILL_X, 0.82f).coerceIn(0.06f, 0.94f),
                    floatingPillYFraction = cursor.getFloatOrDefault(COL_FLOATING_PILL_Y, 0.68f).coerceIn(0.12f, 0.86f),
                    settingsLayoutMode = dev.bagja.alisagit.util.SettingsLayoutMode.fromId(
                        cursor.getStringOrDefault(COL_SETTINGS_LAYOUT_MODE, "TAB")
                    ).id,
                    settingsTabPosition = dev.bagja.alisagit.util.SettingsTabPosition.fromId(
                        cursor.getStringOrDefault(COL_SETTINGS_TAB_POSITION, "TOP")
                    ).id,
                    settingsTabShowIcons = cursor.getIntOrDefault(COL_SETTINGS_TAB_SHOW_ICONS, 1) == 1,
                    settingsTabShowBadges = cursor.getIntOrDefault(COL_SETTINGS_TAB_SHOW_BADGES, 1) == 1,
                    settingsTabLabelStyle = dev.bagja.alisagit.util.SettingsTabLabelStyle.fromId(
                        cursor.getStringOrDefault(COL_SETTINGS_TAB_LABEL_STYLE, "SHORT")
                    ).id,
                    settingsTabSwipeEnabled = cursor.getIntOrDefault(COL_SETTINGS_TAB_SWIPE_ENABLED, 1) == 1,
                    enableFloatingRamDebug = cursor.getIntOrDefault(COL_ENABLE_FLOATING_RAM_DEBUG, 0) == 1,
                    floatingRamOverlayXFraction = cursor.getFloatOrDefault(COL_FLOATING_RAM_X, 0.04f).coerceIn(0.02f, 0.90f),
                    floatingRamOverlayYFraction = cursor.getFloatOrDefault(COL_FLOATING_RAM_Y, 0.16f).coerceIn(0.06f, 0.88f),
                    enableDownloadSpeedLimit = cursor.getIntOrDefault(COL_ENABLE_DL_SPEED_LIMIT, 0) == 1,
                    downloadSpeedLimitKbps = dev.bagja.alisagit.util.BandwidthLimiter.normalizeLimitKbps(
                        cursor.getIntOrDefault(COL_DL_SPEED_LIMIT_KBPS, 0)
                    ),
                    enableUploadSpeedLimit = cursor.getIntOrDefault(COL_ENABLE_UL_SPEED_LIMIT, 0) == 1,
                    uploadSpeedLimitKbps = dev.bagja.alisagit.util.BandwidthLimiter.normalizeLimitKbps(
                        cursor.getIntOrDefault(COL_UL_SPEED_LIMIT_KBPS, 0)
                    )
                )
                _configState.value = entity
                dev.bagja.alisagit.util.BandwidthLimiter.updateDownloadLimit(
                    enabled = entity.enableDownloadSpeedLimit,
                    kbps = entity.downloadSpeedLimitKbps
                )
                dev.bagja.alisagit.util.BandwidthLimiter.updateUploadLimit(
                    enabled = entity.enableUploadSpeedLimit,
                    kbps = entity.uploadSpeedLimitKbps
                )
            }
            cursor.close()
        } catch (_: Exception) {}
    }

    suspend fun saveConfig(config: AppConfigEntity) = withContext(Dispatchers.IO) {
        val normalized = config.copy(
            clientId = config.clientId.trim().ifEmpty { "Ov23lizAXWwIXYOXCLKg" },
            clientSecret = config.clientSecret.trim().ifEmpty { "1b02b712f931cc0eed574a1c98a581f63d5fadb7" },
            sessionPassword = config.sessionPassword.trim().ifEmpty { "bagja_uploader_secret_session_key_32char_min" },
            githubApiUrl = config.githubApiUrl.trim().ifEmpty { "https://api.github.com/" },
            defaultBranch = config.defaultBranch.trim().ifEmpty { "main" }
        )
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_CLIENT_ID, normalized.clientId)
            put(COL_CLIENT_SECRET, normalized.clientSecret)
            put(COL_SESSION_PASSWORD, normalized.sessionPassword)
            put(COL_API_URL, normalized.githubApiUrl)
            put(COL_DEFAULT_BRANCH, normalized.defaultBranch)
            put(COL_AUTO_README, if (normalized.autoReadme) 1 else 0)
            put(COL_AUTO_LICENSE, normalized.autoLicense.trim())
            put(COL_AUTO_GITIGNORE, normalized.autoGitignore.trim())
            put(COL_FAST_EDITOR, if (normalized.useFastHighSpeedEditor) 1 else 0)
            put(COL_ZIP_DEEP_EDITOR, if (normalized.enableZipDeepEditor) 1 else 0)
            put(COL_SYS_NOTIF, if (normalized.enableSystemNotifications) 1 else 0)
            put(COL_LOG_ADVISOR, if (normalized.enableLogErrorAdvisor) 1 else 0)
            put(COL_BRANCH_COMPARE, if (normalized.enableBranchCompare) 1 else 0)
            put(COL_AUTO_INSTALL_APK, if (normalized.enableAutoInstallApk) 1 else 0)
            put(COL_SMART_GITIGNORE, if (normalized.enableSmartGitignore) 1 else 0)
            put(COL_RATE_PACER, if (normalized.enableRateLimitPacer) 1 else 0)
            put(COL_VERCEL_HOOK, if (normalized.enableVercelWebhook) 1 else 0)
            put(COL_GLOBAL_SEARCH, if (normalized.enableGlobalRepoSearch) 1 else 0)
            put(COL_THEME_MODE, normalized.themeSettings.themeMode.name)
            put(COL_FONT_SCALE, normalized.themeSettings.fontScale)
            put(COL_CORNER_RADIUS_DP, normalized.themeSettings.cornerRadiusDp)
            put(COL_UI_DENSITY, normalized.themeSettings.uiDensity.name)
            put(COL_HEX_PRIMARY, normalized.themeSettings.customPrimaryHex.trim())
            put(COL_HEX_SECONDARY, normalized.themeSettings.customSecondaryHex.trim())
            put(COL_HEX_ACCENT, normalized.themeSettings.customAccentHex.trim())
            put(COL_HEX_TEXT, normalized.themeSettings.customTextHex.trim())
            put(COL_NEXORA_ENABLED, if (normalized.themeSettings.nexoraEnabled) 1 else 0)
            put(COL_NEXORA_THEME_ID, normalized.themeSettings.nexoraThemeId.ifBlank { "LIQUID" })
            put(COL_NEXORA_DARK_MODE, normalized.themeSettings.nexoraDarkMode.ifBlank { "SYSTEM" })
            put(COL_NEXORA_MOTION, normalized.themeSettings.nexoraMotionLevel.ifBlank { "PREMIUM" })
            put(COL_NEXORA_ANIMATED_BG, if (normalized.themeSettings.nexoraAnimatedBg) 1 else 0)
            put(COL_NEXORA_CARD_ALPHA, normalized.themeSettings.nexoraCardAlpha.coerceIn(0.30f, 0.95f))
            put(COL_NEXORA_GRID_COLS, normalized.themeSettings.nexoraGridColumns.coerceIn(2, 5))
            put(COL_NEXORA_NAV_LABELS, if (normalized.themeSettings.nexoraNavLabels) 1 else 0)
            put(COL_GLOBAL_REPO_SYNC, if (normalized.enableGlobalRepoSync) 1 else 0)
            put(COL_AUTO_REFRESH_SELECT, if (normalized.enableAutoRefreshOnRepoSelect) 1 else 0)
            put(COL_AUTO_REFRESH_PICKER, if (normalized.enableAutoRefreshOnPickerOpen) 1 else 0)
            put(COL_AUTO_REFRESH_TAB, if (normalized.enableAutoRefreshOnTabSwitch) 1 else 0)
            put(COL_REMEMBER_LAST_REPO, if (normalized.enableRememberLastRepo) 1 else 0)
            put(COL_SYNC_UPLOADER_EXISTING, if (normalized.syncUploaderToExistingMode) 1 else 0)
            put(COL_AUTO_REFRESH_COOLDOWN, normalized.repoAutoRefreshCooldownSec.coerceIn(0, 120))
            put(COL_LAST_SELECTED_REPO, normalized.lastSelectedRepoFullName.trim())
            put(COL_SMART_INCREMENTAL_REFRESH, if (normalized.enableSmartIncrementalRefresh) 1 else 0)
            put(COL_REFRESH_PERCENT_LIMIT, if (normalized.enableRefreshPercentLimit) 1 else 0)
            put(COL_REFRESH_LOAD_PERCENT, normalized.refreshLoadPercent.coerceIn(1, 100))
            put(COL_FAST_VIRTUALIZED_LOGS, if (normalized.enableFastVirtualizedLogs) 1 else 0)
            put(COL_ERROR_FIRST_LOG_SUMMARY, if (normalized.enableErrorFirstLogSummary) 1 else 0)
            put(COL_LOG_TXT_DOWNLOAD, if (normalized.enableLogTxtDownload) 1 else 0)
            put(COL_CONFIRM_LOG_TXT_TWO_PART, if (normalized.confirmLogTxtTwoPart) 1 else 0)
            put(COL_LOG_TXT_INCLUDE_REPO, if (normalized.logTxtIncludeRepoName) 1 else 0)
            put(COL_LOG_TXT_INCLUDE_BUILD, if (normalized.logTxtIncludeBuildName) 1 else 0)
            put(COL_LOG_TXT_DEFAULT_ERROR_ONLY, if (normalized.logTxtDefaultErrorOnly) 1 else 0)
            put(COL_CONFIRM_ZIP_CHOICE, if (normalized.confirmZipArchiveChoice) 1 else 0)
            put(COL_DEFAULT_EXTRACT_ZIP, if (normalized.defaultExtractZipWhenPromptOff) 1 else 0)
            put(COL_ENABLE_WRAP_FOLDER, if (normalized.enableWrapToFolderAction) 1 else 0)
            put(COL_ENABLE_INLINE_UPLOAD_FM, if (normalized.enableInlineUploadFileManager) 1 else 0)
            put(COL_ENABLE_ABOUT_MENU, if (normalized.enableAboutMenuShortcut) 1 else 0)
            put(COL_SHOW_ABOUT_BASE, if (normalized.showAboutBaseInspirationCard) 1 else 0)
            put(COL_NOTIF_STYLE_MODE, normalized.notificationStyleMode.name)
            put(COL_NOTIF_POSITION, normalized.notificationPosition.name)
            put(COL_NOTIF_DURATION, normalized.notificationDurationMode.name)
            put(COL_ENABLE_TOAST_ENGINE, if (normalized.enableFloatingToastEngine) 1 else 0)
            put(COL_ENABLE_TOAST_HAPTIC, if (normalized.enableToastHaptic) 1 else 0)
            put(COL_ENABLE_PARALLEL_NATIVE_TOAST, if (normalized.enableParallelNativeToast) 1 else 0)
            put(COL_ENABLE_BG_CRITICAL_TOAST, if (normalized.enableBackgroundCriticalNativeToast) 1 else 0)
            put(COL_ENABLE_TOAST_DETAIL, if (normalized.enableToastDetailedInfo) 1 else 0)
            put(COL_ENABLE_HTTP_ERR_TOAST, if (normalized.enableHttpErrorFloatingToast) 1 else 0)
            val safePortrait = normalized.portraitProfile.sanitized()
            val safeLandscape = normalized.landscapeProfile.sanitized()
            val safeTabs = if (safeLandscape.persistRecentTabsCache) normalized.recentTabsCache else emptyList()
            put(COL_PORTRAIT_PROFILE_JSON, gson.toJson(safePortrait))
            put(COL_LANDSCAPE_PROFILE_JSON, gson.toJson(safeLandscape))
            put(COL_RECENT_TABS_CACHE_JSON, gson.toJson(safeTabs))
            put(COL_ENABLE_LP_FULLSCREEN, if (normalized.enableHamburgerLongPressFullscreen) 1 else 0)
            put(COL_HIDE_SYS_BARS_FULLSCREEN, if (normalized.hideSystemBarsInFullscreen) 1 else 0)
            put(COL_ENABLE_FS_DYNAMIC_NOTIF, if (normalized.enableFullscreenDynamicNotification) 1 else 0)
            put(COL_FS_SHOW_ALL_PORTRAIT, if (normalized.fsShowAllTabsPortrait) 1 else 0)
            put(COL_FS_SHOW_ALL_LANDSCAPE, if (normalized.fsShowAllTabsLandscape) 1 else 0)
            put(COL_FS_VISIBLE_TABS_CSV, normalized.fsVisibleTabsCsv)
            put(COL_ALWAYS_USE_FILENAME_COMMIT, if (normalized.alwaysUseFileNameInCommit) 1 else 0)
            put(COL_ENABLE_TURBO_DOWNLOAD, if (normalized.enableTurboStreamingDownload) 1 else 0)
            put(COL_TURBO_CONNECTIONS, normalized.turboDownloadConnections.coerceIn(1, 8))
            put(COL_TURBO_BUFFER_KB, normalized.turboBufferSizeKb.coerceIn(64, 512))
            put(COL_MAIN_MENU_MODE, normalized.mainMenuMode.ifBlank { "list" })
            put(COL_ENABLE_MENU_DRAG_DROP, if (normalized.enableMenuDragDrop) 1 else 0)
            put(COL_MAIN_MENU_ORDER_CSV, normalized.mainMenuOrderCsv)
            put(COL_PREVIEW_CACHE_LIMIT_MB, normalized.previewCacheLimitMb.coerceIn(25, 2048))
            put(COL_EDITOR_SEARCH_HISTORY_CSV, normalized.editorSearchHistoryCsv)
            put(COL_EDITOR_WORD_WRAP_DEFAULT, if (normalized.editorWordWrapDefault) 1 else 0)
            put(COL_ENABLE_CUSTOM_DL_STORAGE, if (normalized.enableCustomDownloadStorage) 1 else 0)
            put(COL_DL_STORAGE_MODE, normalized.downloadStorageMode.ifBlank { "SAVED_FOLDER" })
            put(COL_CUSTOM_DL_TREE_URI, normalized.customDownloadTreeUri)
            put(COL_CUSTOM_DL_LOCATION_LABEL, normalized.customDownloadLocationLabel)
            put(COL_ENABLE_GLOBAL_ANIM, if (normalized.enableGlobalAnimations) 1 else 0)
            put(COL_ANIM_SPEED_SCALE, dev.bagja.alisagit.util.PerformancePolicyEngine.clampAnimationSpeed(normalized.animationSpeedScale))
            put(COL_TARGET_REFRESH_FPS, dev.bagja.alisagit.util.PerformancePolicyEngine.snapToAllowedFps(normalized.targetRefreshFps))
            put(COL_AUTO_POWER_SAVE, if (normalized.autoPowerSaveEnabled) 1 else 0)
            put(COL_POWER_SAVE_THRESHOLD, dev.bagja.alisagit.util.PerformancePolicyEngine.clampBatteryThreshold(normalized.powerSaveBatteryThreshold))
            put(COL_REDUCE_BLUR_EFFECTS, if (normalized.reduceBlurEffects) 1 else 0)
            put(COL_AUTO_HIDE_BARS, if (normalized.autoHideBarsOnScroll) 1 else 0)
            put(COL_LAYOUT_DENSITY_MODE, normalized.layoutDensityMode.ifBlank { "NORMAL" })
            put(COL_CUSTOM_APP_NAME, normalized.customAppName.trim().ifBlank { "AlisaGit" }.take(24))
            put(COL_APP_ICON_VARIANT, normalized.appIconVariant.ifBlank { "DEFAULT_TEAL" })
            put(COL_ENABLE_SPLASH_SCREEN, if (normalized.enableSplashScreen) 1 else 0)
            put(COL_ENABLE_AUTO_PING_SESSION, if (normalized.enableAutoPingSession) 1 else 0)
            put(COL_CTRL_PANEL_GLOBAL_MODE, normalized.controlPanelGlobalMode.ifBlank { "NORMAL" })
            put(COL_CTRL_PANEL_PER_TAB_ENABLED, if (normalized.controlPanelPerTabEnabled) 1 else 0)
            put(COL_CTRL_PANEL_PER_TAB_JSON, normalized.controlPanelPerTabJson.ifBlank { "{}" })
            put(COL_EDGE_NOTCH_SIDE, normalized.edgeNotchSide.ifBlank { "RIGHT" })
            put(COL_EDGE_NOTCH_Y_FRACTION, normalized.edgeNotchYFraction.coerceIn(0.14f, 0.84f))
            put(COL_AUTO_CLOSE_CTRL_PANEL, if (normalized.autoCloseControlPanel) 1 else 0)
            put(COL_FLOATING_PILL_X, normalized.floatingPillXFraction.coerceIn(0.06f, 0.94f))
            put(COL_FLOATING_PILL_Y, normalized.floatingPillYFraction.coerceIn(0.12f, 0.86f))
            put(COL_SETTINGS_LAYOUT_MODE, dev.bagja.alisagit.util.SettingsLayoutMode.fromId(normalized.settingsLayoutMode).id)
            put(COL_SETTINGS_TAB_POSITION, dev.bagja.alisagit.util.SettingsTabPosition.fromId(normalized.settingsTabPosition).id)
            put(COL_SETTINGS_TAB_SHOW_ICONS, if (normalized.settingsTabShowIcons) 1 else 0)
            put(COL_SETTINGS_TAB_SHOW_BADGES, if (normalized.settingsTabShowBadges) 1 else 0)
            put(COL_SETTINGS_TAB_LABEL_STYLE, dev.bagja.alisagit.util.SettingsTabLabelStyle.fromId(normalized.settingsTabLabelStyle).id)
            put(COL_SETTINGS_TAB_SWIPE_ENABLED, if (normalized.settingsTabSwipeEnabled) 1 else 0)
            put(COL_ENABLE_FLOATING_RAM_DEBUG, if (normalized.enableFloatingRamDebug) 1 else 0)
            put(COL_FLOATING_RAM_X, normalized.floatingRamOverlayXFraction.coerceIn(0.02f, 0.90f))
            put(COL_FLOATING_RAM_Y, normalized.floatingRamOverlayYFraction.coerceIn(0.06f, 0.88f))
            val dlNorm = dev.bagja.alisagit.util.BandwidthLimiter.normalizeLimitKbps(normalized.downloadSpeedLimitKbps)
            val ulNorm = dev.bagja.alisagit.util.BandwidthLimiter.normalizeLimitKbps(normalized.uploadSpeedLimitKbps)
            put(COL_ENABLE_DL_SPEED_LIMIT, if (normalized.enableDownloadSpeedLimit) 1 else 0)
            put(COL_DL_SPEED_LIMIT_KBPS, dlNorm)
            put(COL_ENABLE_UL_SPEED_LIMIT, if (normalized.enableUploadSpeedLimit) 1 else 0)
            put(COL_UL_SPEED_LIMIT_KBPS, ulNorm)
        }
        val rows = db.update(TABLE_CONFIG, values, "$COL_ID = 1", null)
        if (rows == 0) {
            values.put(COL_ID, 1)
            db.insertWithOnConflict(TABLE_CONFIG, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
        val committed = normalized.copy(
            downloadSpeedLimitKbps = dev.bagja.alisagit.util.BandwidthLimiter.normalizeLimitKbps(normalized.downloadSpeedLimitKbps),
            uploadSpeedLimitKbps = dev.bagja.alisagit.util.BandwidthLimiter.normalizeLimitKbps(normalized.uploadSpeedLimitKbps),
            portraitProfile = normalized.portraitProfile.sanitized(),
            landscapeProfile = normalized.landscapeProfile.sanitized(),
            recentTabsCache = if (normalized.landscapeProfile.sanitized().persistRecentTabsCache) normalized.recentTabsCache else emptyList()
        )
        _configState.value = committed
        dev.bagja.alisagit.util.BandwidthLimiter.updateDownloadLimit(
            enabled = committed.enableDownloadSpeedLimit,
            kbps = committed.downloadSpeedLimitKbps
        )
        dev.bagja.alisagit.util.BandwidthLimiter.updateUploadLimit(
            enabled = committed.enableUploadSpeedLimit,
            kbps = committed.uploadSpeedLimitKbps
        )
    }

    private fun parseProfile(rawJson: String, fallback: OrientationLayoutProfile): OrientationLayoutProfile {
        if (rawJson.isBlank()) return fallback
        return runCatching {
            val parsed = gson.fromJson(rawJson, OrientationLayoutProfile::class.java)
            (parsed ?: fallback).sanitized()
        }.getOrDefault(fallback)
    }

    private fun parseRecentTabs(rawJson: String): List<WorkspaceTabItem> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val type = object : TypeToken<List<WorkspaceTabItem>>() {}.type
            gson.fromJson<List<WorkspaceTabItem>>(rawJson, type) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    suspend fun saveRepoWebhook(repoFullName: String, url: String) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) {
            db.delete(TABLE_WEBHOOKS, "$COL_WH_REPO = ?", arrayOf(repoFullName))
        } else {
            val values = ContentValues().apply {
                put(COL_WH_REPO, repoFullName)
                put(COL_WH_URL, cleanUrl)
                put(COL_WH_LAST_AT, 0L)
            }
            db.insertWithOnConflict(TABLE_WEBHOOKS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
        refreshWebhooksSynchronously()
    }

    suspend fun markWebhookDeployed(repoFullName: String) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_WH_LAST_AT, System.currentTimeMillis())
        }
        db.update(TABLE_WEBHOOKS, values, "$COL_WH_REPO = ?", arrayOf(repoFullName))
        refreshWebhooksSynchronously()
    }

    suspend fun deleteRepoWebhook(repoFullName: String) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.delete(TABLE_WEBHOOKS, "$COL_WH_REPO = ?", arrayOf(repoFullName))
        refreshWebhooksSynchronously()
    }

    fun getWebhookForRepo(repoFullName: String): RepoWebhookEntity? {
        return _repoWebhooks.value.firstOrNull { it.repoFullName == repoFullName }
    }

    private fun refreshWebhooksSynchronously() {
        try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT * FROM $TABLE_WEBHOOKS ORDER BY $COL_WH_REPO ASC", null)
            val list = mutableListOf<RepoWebhookEntity>()
            while (cursor.moveToNext()) {
                list.add(
                    RepoWebhookEntity(
                        repoFullName = cursor.getString(cursor.getColumnIndexOrThrow(COL_WH_REPO)) ?: "",
                        vercelHookUrl = cursor.getString(cursor.getColumnIndexOrThrow(COL_WH_URL)) ?: "",
                        lastDeployedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_WH_LAST_AT))
                    )
                )
            }
            cursor.close()
            _repoWebhooks.value = list
        } catch (_: Exception) {}
    }

    suspend fun saveRepoUpstream(entity: RepoUpstreamEntity) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_UP_REPO, entity.repoFullName)
            put(COL_UP_SOURCE, entity.upstreamFullName)
            put(COL_UP_BRANCHES, entity.copiedBranches)
            put(COL_UP_SYNCED_AT, entity.lastSyncedAt)
        }
        db.insertWithOnConflict(TABLE_UPSTREAMS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        refreshUpstreamsSynchronously()
    }

    suspend fun markUpstreamSynced(repoFullName: String) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_UP_SYNCED_AT, System.currentTimeMillis())
        }
        db.update(TABLE_UPSTREAMS, values, "$COL_UP_REPO = ?", arrayOf(repoFullName))
        refreshUpstreamsSynchronously()
    }

    fun getUpstreamForRepo(repoFullName: String): RepoUpstreamEntity? {
        return _repoUpstreams.value.firstOrNull { it.repoFullName.equals(repoFullName, ignoreCase = true) }
    }

    private fun refreshUpstreamsSynchronously() {
        try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT * FROM $TABLE_UPSTREAMS ORDER BY $COL_UP_SYNCED_AT DESC", null)
            val list = mutableListOf<RepoUpstreamEntity>()
            while (cursor.moveToNext()) {
                list.add(
                    RepoUpstreamEntity(
                        repoFullName = cursor.getStringOrDefault(COL_UP_REPO, ""),
                        upstreamFullName = cursor.getStringOrDefault(COL_UP_SOURCE, ""),
                        copiedBranches = cursor.getStringOrDefault(COL_UP_BRANCHES, "main"),
                        lastSyncedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_UP_SYNCED_AT))
                    )
                )
            }
            cursor.close()
            _repoUpstreams.value = list
        } catch (_: Exception) {}
    }

    fun exportConfigBackupJson(): String {
        return ConfigBackupManager.exportToJson(_configState.value, _repoWebhooks.value)
    }

    suspend fun importConfigBackupJson(jsonText: String): Result<AppConfigBackupPayload> = withContext(Dispatchers.IO) {
        val parsed = ConfigBackupManager.parseBackupJson(jsonText)
        if (parsed.isFailure) return@withContext Result.failure(parsed.exceptionOrNull()!!)
        val payload = parsed.getOrThrow()
        val mergedConfig = ConfigBackupManager.mergeBackupIntoConfig(_configState.value, payload)
        saveConfig(mergedConfig)
        payload.webhooks.forEach { wh ->
            if (wh.repoFullName.isNotBlank() && wh.vercelHookUrl.isNotBlank()) {
                saveRepoWebhook(wh.repoFullName, wh.vercelHookUrl)
            }
        }
        Result.success(payload)
    }

    suspend fun insertDownload(record: DownloadRecord): Long = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_DL_REPO, record.repoFullName)
            put(COL_DL_FILENAME, record.fileName)
            put(COL_DL_TYPE, record.fileType)
            put(COL_DL_LOCAL_PATH, record.localPath)
            put(COL_DL_SIZE, record.sizeBytes)
            if (record.sourceRunId != null) put(COL_DL_RUN_ID, record.sourceRunId) else putNull(COL_DL_RUN_ID)
            put(COL_DL_CREATED_AT, record.createdAt)
        }
        val id = db.insert(TABLE_DOWNLOADS, null, values)
        refreshDownloadsSynchronously()
        id
    }

    suspend fun deleteDownload(id: Long) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.delete(TABLE_DOWNLOADS, "$COL_ID = ?", arrayOf(id.toString()))
        refreshDownloadsSynchronously()
    }

    fun refreshDownloads() {
        refreshDownloadsSynchronously()
    }

    private fun refreshDownloadsSynchronously() {
        try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT * FROM $TABLE_DOWNLOADS ORDER BY $COL_DL_CREATED_AT DESC", null)
            val list = mutableListOf<DownloadRecord>()
            while (cursor.moveToNext()) {
                val runIdIdx = cursor.getColumnIndexOrThrow(COL_DL_RUN_ID)
                list.add(
                    DownloadRecord(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                        repoFullName = cursor.getString(cursor.getColumnIndexOrThrow(COL_DL_REPO)) ?: "",
                        fileName = cursor.getString(cursor.getColumnIndexOrThrow(COL_DL_FILENAME)) ?: "",
                        fileType = cursor.getString(cursor.getColumnIndexOrThrow(COL_DL_TYPE)) ?: "asset",
                        localPath = cursor.getString(cursor.getColumnIndexOrThrow(COL_DL_LOCAL_PATH)) ?: "",
                        sizeBytes = cursor.getLong(cursor.getColumnIndexOrThrow(COL_DL_SIZE)),
                        sourceRunId = if (cursor.isNull(runIdIdx)) null else cursor.getLong(runIdIdx),
                        createdAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_DL_CREATED_AT))
                    )
                )
            }
            cursor.close()
            _downloads.value = list
        } catch (_: Exception) {}
    }

    suspend fun enqueueUploadBatch(items: List<UploadQueueItem>) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            items.forEach { item ->
                val values = ContentValues().apply {
                    put(COL_UQ_BATCH_ID, item.batchId)
                    put(COL_UQ_OWNER, item.owner)
                    put(COL_UQ_REPO, item.repo)
                    put(COL_UQ_BRANCH, item.branch)
                    put(COL_UQ_MSG, item.commitMessage)
                    put(COL_UQ_MODE, item.uploadMode)
                    put(COL_UQ_FILE_PATH, item.filePath)
                    put(COL_UQ_LOCAL_PATH, item.localStagingPath)
                    put(COL_UQ_SIZE, item.sizeBytes)
                    put(COL_UQ_BLOB_SHA, item.blobSha)
                    put(COL_UQ_STATUS, item.status)
                    put(COL_UQ_UPDATED_AT, item.updatedAt)
                }
                db.insert(TABLE_UPLOAD_QUEUE, null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        refreshUploadQueueSynchronously()
    }

    fun getBatchItemsSync(batchId: String): List<UploadQueueItem> {
        val list = mutableListOf<UploadQueueItem>()
        try {
            val db = readableDatabase
            val cursor = db.rawQuery(
                "SELECT * FROM $TABLE_UPLOAD_QUEUE WHERE $COL_UQ_BATCH_ID = ? ORDER BY $COL_ID ASC",
                arrayOf(batchId)
            )
            while (cursor.moveToNext()) {
                list.add(
                    UploadQueueItem(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                        batchId = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_BATCH_ID)),
                        owner = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_OWNER)),
                        repo = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_REPO)),
                        branch = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_BRANCH)),
                        commitMessage = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_MSG)),
                        uploadMode = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_MODE)),
                        filePath = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_FILE_PATH)),
                        localStagingPath = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_LOCAL_PATH)),
                        sizeBytes = cursor.getLong(cursor.getColumnIndexOrThrow(COL_UQ_SIZE)),
                        blobSha = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_BLOB_SHA)),
                        status = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_STATUS)),
                        updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_UQ_UPDATED_AT))
                    )
                )
            }
            cursor.close()
        } catch (_: Exception) {}
        return list
    }

    fun updateQueueItemCheckpointSync(itemId: Long, blobSha: String?, status: String) {
        try {
            val db = writableDatabase
            val values = ContentValues().apply {
                if (blobSha != null) put(COL_UQ_BLOB_SHA, blobSha)
                put(COL_UQ_STATUS, status)
                put(COL_UQ_UPDATED_AT, System.currentTimeMillis())
            }
            db.update(TABLE_UPLOAD_QUEUE, values, "$COL_ID = ?", arrayOf(itemId.toString()))
            refreshUploadQueueSynchronously()
        } catch (_: Exception) {}
    }

    fun markBatchDoneSync(batchId: String) {
        try {
            val db = writableDatabase
            val values = ContentValues().apply {
                put(COL_UQ_STATUS, "DONE")
                put(COL_UQ_UPDATED_AT, System.currentTimeMillis())
            }
            db.update(TABLE_UPLOAD_QUEUE, values, "$COL_UQ_BATCH_ID = ?", arrayOf(batchId))
            refreshUploadQueueSynchronously()
        } catch (_: Exception) {}
    }

    private fun refreshUploadQueueSynchronously() {
        try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT * FROM $TABLE_UPLOAD_QUEUE ORDER BY $COL_ID DESC LIMIT 100", null)
            val list = mutableListOf<UploadQueueItem>()
            while (cursor.moveToNext()) {
                list.add(
                    UploadQueueItem(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                        batchId = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_BATCH_ID)),
                        owner = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_OWNER)),
                        repo = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_REPO)),
                        branch = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_BRANCH)),
                        commitMessage = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_MSG)),
                        uploadMode = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_MODE)),
                        filePath = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_FILE_PATH)),
                        localStagingPath = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_LOCAL_PATH)),
                        sizeBytes = cursor.getLong(cursor.getColumnIndexOrThrow(COL_UQ_SIZE)),
                        blobSha = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_BLOB_SHA)),
                        status = cursor.getString(cursor.getColumnIndexOrThrow(COL_UQ_STATUS)),
                        updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_UQ_UPDATED_AT))
                    )
                )
            }
            cursor.close()
            _uploadQueue.value = list
        } catch (_: Exception) {}
    }

    suspend fun saveAccount(account: AccountEntity) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_ACC_LOGIN, account.login)
            put(COL_ACC_NAME, account.name)
            put(COL_ACC_AVATAR, account.avatarUrl)
            put(COL_ACC_TOKEN, account.token)
            put(COL_ACC_IS_OAUTH, if (account.isOAuth) 1 else 0)
            put(COL_ACC_ADDED_AT, account.addedAt)
        }
        db.insertWithOnConflict(TABLE_ACCOUNTS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        refreshAccountsSynchronously()
    }

    suspend fun removeAccount(login: String) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.delete(TABLE_ACCOUNTS, "$COL_ACC_LOGIN = ?", arrayOf(login))
        refreshAccountsSynchronously()
    }

    private fun refreshAccountsSynchronously() {
        try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT * FROM $TABLE_ACCOUNTS ORDER BY $COL_ACC_ADDED_AT DESC", null)
            val list = mutableListOf<AccountEntity>()
            while (cursor.moveToNext()) {
                list.add(
                    AccountEntity(
                        login = cursor.getString(cursor.getColumnIndexOrThrow(COL_ACC_LOGIN)),
                        name = cursor.getString(cursor.getColumnIndexOrThrow(COL_ACC_NAME)),
                        avatarUrl = cursor.getString(cursor.getColumnIndexOrThrow(COL_ACC_AVATAR)),
                        token = cursor.getString(cursor.getColumnIndexOrThrow(COL_ACC_TOKEN)),
                        isOAuth = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ACC_IS_OAUTH)) == 1,
                        addedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ACC_ADDED_AT))
                    )
                )
            }
            cursor.close()
            _savedAccounts.value = list
        } catch (_: Exception) {}
    }

    suspend fun recordCommit(record: CommitRecord) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_REPO_NAME, record.repoName)
            put(COL_OWNER, record.owner)
            put(COL_COMMIT_SHA, record.commitSha)
            put(COL_BRANCH, record.branch)
            put(COL_FILE_COUNT, record.fileCount)
            put(COL_MESSAGE, record.commitMessage)
            put(COL_HTML_URL, record.htmlUrl)
            put(COL_TIMESTAMP, record.timestamp)
        }
        db.insert(TABLE_COMMITS, null, values)
        refreshCommitsSynchronously()
    }

    fun refreshAllSynchronously() {
        loadConfigSynchronously()
        refreshLogsSynchronously()
        refreshCommitsSynchronously()
        refreshAccountsSynchronously()
        refreshDownloadsSynchronously()
        refreshUploadQueueSynchronously()
        refreshWebhooksSynchronously()
        refreshUpstreamsSynchronously()
    }

    private fun refreshCommitsSynchronously() {
        try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT * FROM $TABLE_COMMITS ORDER BY $COL_TIMESTAMP DESC LIMIT 50", null)
            val list = mutableListOf<CommitRecord>()
            while (cursor.moveToNext()) {
                list.add(
                    CommitRecord(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                        repoName = cursor.getString(cursor.getColumnIndexOrThrow(COL_REPO_NAME)),
                        owner = cursor.getString(cursor.getColumnIndexOrThrow(COL_OWNER)),
                        commitSha = cursor.getString(cursor.getColumnIndexOrThrow(COL_COMMIT_SHA)),
                        branch = cursor.getString(cursor.getColumnIndexOrThrow(COL_BRANCH)),
                        fileCount = cursor.getInt(cursor.getColumnIndexOrThrow(COL_FILE_COUNT)),
                        commitMessage = cursor.getString(cursor.getColumnIndexOrThrow(COL_MESSAGE)),
                        htmlUrl = cursor.getString(cursor.getColumnIndexOrThrow(COL_HTML_URL)),
                        timestamp = cursor.getLong(cursor.getColumnIndexOrThrow(COL_TIMESTAMP))
                    )
                )
            }
            cursor.close()
            _commitHistory.value = list
        } catch (_: Exception) {}
    }

    fun addInMemoryLog(
        method: String,
        url: String,
        statusCode: Int,
        durationMs: Long,
        summary: String,
        actionSummary: String = NetworkLogDescriber.describeAction(method, url),
        rawApiMessage: String = ""
    ) {
        try {
            val resolvedAction = actionSummary.ifBlank { NetworkLogDescriber.describeAction(method, url) }
            val record = NetworkLogRecord(
                id = System.currentTimeMillis(),
                method = method,
                url = url,
                statusCode = statusCode,
                durationMs = durationMs,
                summary = summary,
                actionSummary = resolvedAction,
                rawApiMessage = rawApiMessage
            )
            val current = _recentLogs.value.toMutableList()
            current.add(0, record)
            _recentLogs.value = current.take(100)
            if (statusCode == 0 || statusCode >= 400) {
                _latestHttpError.value = record
            }

            val db = writableDatabase
            val values = ContentValues().apply {
                put(COL_METHOD, method)
                put(COL_URL, url)
                put(COL_STATUS_CODE, statusCode)
                put(COL_DURATION_MS, durationMs)
                put(COL_SUMMARY, summary)
                put(COL_ACTION_SUMMARY, resolvedAction)
                put(COL_RAW_API_MESSAGE, rawApiMessage)
                put(COL_TIMESTAMP, record.timestamp)
            }
            db.insert(TABLE_LOGS, null, values)
        } catch (_: Exception) {}
    }

    fun dismissLatestHttpError() {
        _latestHttpError.value = null
    }

    private fun refreshLogsSynchronously() {
        try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT * FROM $TABLE_LOGS ORDER BY $COL_TIMESTAMP DESC LIMIT 100", null)
            val list = mutableListOf<NetworkLogRecord>()
            while (cursor.moveToNext()) {
                val methodVal = cursor.getStringOrDefault(COL_METHOD, "GET")
                val urlVal = cursor.getStringOrDefault(COL_URL, "")
                val storedAction = cursor.getStringOrDefault(COL_ACTION_SUMMARY, "")
                list.add(
                    NetworkLogRecord(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                        method = methodVal,
                        url = urlVal,
                        statusCode = cursor.getInt(cursor.getColumnIndexOrThrow(COL_STATUS_CODE)),
                        durationMs = cursor.getLong(cursor.getColumnIndexOrThrow(COL_DURATION_MS)),
                        summary = cursor.getStringOrDefault(COL_SUMMARY, ""),
                        actionSummary = storedAction.ifBlank { NetworkLogDescriber.describeAction(methodVal, urlVal) },
                        rawApiMessage = cursor.getStringOrDefault(COL_RAW_API_MESSAGE, ""),
                        timestamp = cursor.getLong(cursor.getColumnIndexOrThrow(COL_TIMESTAMP))
                    )
                )
            }
            cursor.close()
            _recentLogs.value = list
        } catch (_: Exception) {}
    }

    suspend fun clearLogs() = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.delete(TABLE_LOGS, null, null)
        _recentLogs.value = emptyList()
        _latestHttpError.value = null
    }

    suspend fun resetDatabase() = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.delete(TABLE_COMMITS, null, null)
        db.delete(TABLE_LOGS, null, null)
        db.delete(TABLE_UPLOAD_QUEUE, null, null)
        db.delete(TABLE_STAGING_FILES, null, null)
        val resetConfig = AppConfigEntity()
        saveConfig(resetConfig)
        _commitHistory.value = emptyList()
        _recentLogs.value = emptyList()
        _latestHttpError.value = null
        _uploadQueue.value = emptyList()
        _stagedFiles.value = emptyList()
        _modifiedStagedPaths.value = emptySet()
    }

    private fun stagingWorkspaceDir(): java.io.File {
        return java.io.File(appContext.filesDir, "kruzen_staging_workspace").apply {
            if (!exists()) mkdirs()
        }
    }

    private fun normalizeEntryForSqlite(entry: FileEntry): FileEntry {
        if (entry.localStagingPath.isNullOrBlank() && entry.contentBase64.length > 32768) {
            return try {
                val bytes = android.util.Base64.decode(entry.contentBase64, android.util.Base64.DEFAULT)
                val safeName = java.util.UUID.randomUUID().toString() + "_" +
                    entry.path.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"), "_").take(40)
                val outFile = java.io.File(stagingWorkspaceDir(), safeName)
                outFile.writeBytes(bytes)
                entry.copy(
                    contentBase64 = "",
                    localStagingPath = outFile.absolutePath,
                    size = bytes.size.toLong()
                )
            } catch (_: Exception) {
                entry
            }
        }
        return entry
    }

    fun refreshStagedFilesSynchronously() {
        synchronized(stagingDbLock) {
            try {
                val db = readableDatabase
                val list = mutableListOf<FileEntry>()
                val modSet = mutableSetOf<String>()
                db.rawQuery("SELECT * FROM $TABLE_STAGING_FILES ORDER BY $COL_ST_PATH ASC", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        val path = cursor.getStringOrDefault(COL_ST_PATH, "")
                        if (path.isBlank()) continue
                        val rawPath = cursor.getStringOrDefault(COL_ST_RAW_PATH, path).ifBlank { path }
                        val localPath = cursor.getStringOrDefault(COL_ST_LOCAL_PATH, "").ifBlank { null }
                        val b64 = cursor.getStringOrDefault(COL_ST_CONTENT_B64, "")
                        val sizeIdx = cursor.getColumnIndex(COL_ST_SIZE)
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                        val selected = cursor.getIntOrDefault(COL_ST_SELECTED, 1) == 1
                        val modified = cursor.getIntOrDefault(COL_ST_MODIFIED, 0) == 1
                        if (modified) modSet.add(path)
                        list.add(
                            FileEntry(
                                path = path,
                                contentBase64 = b64,
                                size = size,
                                isSelected = selected,
                                rawRelativePath = rawPath,
                                localStagingPath = localPath
                            )
                        )
                    }
                }
                _stagedFiles.value = list
                _modifiedStagedPaths.value = modSet
            } catch (_: Exception) {}
        }
    }

    fun replaceAllStagedFiles(
        entries: List<FileEntry>,
        modifiedPaths: Set<String> = _modifiedStagedPaths.value
    ) {
        synchronized(stagingDbLock) {
            val normalized = entries.map { normalizeEntryForSqlite(it) }
            val validModified = modifiedPaths.intersect(normalized.map { it.path }.toSet())
            _stagedFiles.value = normalized
            _modifiedStagedPaths.value = validModified
            try {
                val db = writableDatabase
                db.beginTransaction()
                try {
                    db.delete(TABLE_STAGING_FILES, null, null)
                    val now = System.currentTimeMillis()
                    normalized.forEach { entry ->
                        val values = ContentValues().apply {
                            put(COL_ST_PATH, entry.path)
                            put(COL_ST_RAW_PATH, entry.rawRelativePath)
                            put(COL_ST_LOCAL_PATH, entry.localStagingPath ?: "")
                            put(COL_ST_CONTENT_B64, if (entry.localStagingPath.isNullOrBlank()) entry.contentBase64 else "")
                            put(COL_ST_SIZE, entry.size)
                            put(COL_ST_SELECTED, if (entry.isSelected) 1 else 0)
                            put(COL_ST_MODIFIED, if (entry.path in validModified) 1 else 0)
                            put(COL_ST_UPDATED_AT, now)
                        }
                        db.insertWithOnConflict(TABLE_STAGING_FILES, null, values, SQLiteDatabase.CONFLICT_REPLACE)
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            } catch (_: Exception) {}
        }
    }

    fun updateStagedFileContent(path: String, updatedBytes: ByteArray) {
        synchronized(stagingDbLock) {
            val existing = _stagedFiles.value.firstOrNull { it.path == path } ?: return
            val targetLocalFile = if (!existing.localStagingPath.isNullOrBlank()) {
                java.io.File(existing.localStagingPath).apply { parentFile?.mkdirs() }
            } else {
                val safeName = java.util.UUID.randomUUID().toString() + "_" +
                    path.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"), "_").take(40)
                java.io.File(stagingWorkspaceDir(), safeName)
            }
            runCatching { targetLocalFile.writeBytes(updatedBytes) }
            val updatedEntry = existing.copy(
                contentBase64 = "",
                localStagingPath = targetLocalFile.absolutePath,
                size = updatedBytes.size.toLong()
            )
            val nextList = _stagedFiles.value.map { if (it.path == path) updatedEntry else it }
            val nextModified = _modifiedStagedPaths.value + path
            replaceAllStagedFiles(nextList, nextModified)
        }
    }

    fun markStagedPathModified(path: String) {
        synchronized(stagingDbLock) {
            val nextMod = _modifiedStagedPaths.value + path
            _modifiedStagedPaths.value = nextMod
            try {
                val db = writableDatabase
                val values = ContentValues().apply {
                    put(COL_ST_MODIFIED, 1)
                    put(COL_ST_UPDATED_AT, System.currentTimeMillis())
                }
                db.update(TABLE_STAGING_FILES, values, "$COL_ST_PATH = ?", arrayOf(path))
            } catch (_: Exception) {}
        }
    }

    fun clearStagedWorkspaceFiles() {
        synchronized(stagingDbLock) {
            runCatching { stagingWorkspaceDir().deleteRecursively() }
            replaceAllStagedFiles(emptyList(), emptySet())
        }
    }

    // ==================== GUDANG PROYEK (PROJECT WAREHOUSE) ====================

    private fun refreshWarehouseSynchronously() {
        try {
            val db = readableDatabase
            createWarehouseTable(db)
            val list = mutableListOf<WarehouseItem>()
            db.rawQuery(
                "SELECT * FROM $TABLE_WAREHOUSE ORDER BY $COL_PW_UPDATED_AT DESC",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val catRaw = cursor.getStringOrDefault(COL_PW_CATEGORY, WarehouseCategory.EDIT_CODE.name)
                    val category = runCatching { WarehouseCategory.valueOf(catRaw) }
                        .getOrDefault(WarehouseCategory.EDIT_CODE)
                    list.add(
                        WarehouseItem(
                            id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_PW_ID)),
                            title = cursor.getStringOrDefault(COL_PW_TITLE, "Draf"),
                            category = category,
                            repoFullName = cursor.getStringOrDefault(COL_PW_REPO, ""),
                            branch = cursor.getStringOrDefault(COL_PW_BRANCH, "main"),
                            targetPath = cursor.getStringOrDefault(COL_PW_PATH, ""),
                            contentPreview = cursor.getStringOrDefault(COL_PW_PREVIEW, ""),
                            payloadContent = cursor.getStringOrDefault(COL_PW_PAYLOAD, ""),
                            commitMessage = cursor.getStringOrDefault(COL_PW_COMMIT_MSG, ""),
                            updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_PW_UPDATED_AT))
                        )
                    )
                }
            }
            _warehouseItems.value = list
        } catch (_: Exception) {
            _warehouseItems.value = emptyList()
        }
    }

    suspend fun insertWarehouseItem(item: WarehouseItem): Long = withContext(Dispatchers.IO) {
        val db = writableDatabase
        createWarehouseTable(db)
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put(COL_PW_TITLE, item.title.ifBlank { item.targetPath.substringAfterLast('/').ifBlank { "Draf Proyek" } })
            put(COL_PW_CATEGORY, item.category.name)
            put(COL_PW_REPO, item.repoFullName)
            put(COL_PW_BRANCH, item.branch.ifBlank { "main" })
            put(COL_PW_PATH, item.targetPath)
            put(COL_PW_PREVIEW, item.contentPreview.take(280))
            put(COL_PW_PAYLOAD, item.payloadContent)
            put(COL_PW_COMMIT_MSG, item.commitMessage)
            put(COL_PW_UPDATED_AT, now)
        }
        val rowId = if (item.id > 0L) {
            val updated = db.update(TABLE_WAREHOUSE, values, "$COL_PW_ID = ?", arrayOf(item.id.toString()))
            if (updated > 0) item.id else db.insert(TABLE_WAREHOUSE, null, values)
        } else {
            db.insert(TABLE_WAREHOUSE, null, values)
        }
        refreshWarehouseSynchronously()
        rowId
    }

    suspend fun deleteWarehouseItem(id: Long) = withContext(Dispatchers.IO) {
        try {
            val db = writableDatabase
            db.delete(TABLE_WAREHOUSE, "$COL_PW_ID = ?", arrayOf(id.toString()))
            refreshWarehouseSynchronously()
        } catch (_: Exception) {}
    }

    suspend fun clearWarehouseItems() = withContext(Dispatchers.IO) {
        try {
            val db = writableDatabase
            db.delete(TABLE_WAREHOUSE, null, null)
            refreshWarehouseSynchronously()
        } catch (_: Exception) {}
    }
}
