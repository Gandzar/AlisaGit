package dev.bagja.alisagit.ui.navigation

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Dashboard : Screen("dashboard")
    data object RepoExplorer : Screen("repo_explorer")
    data object Upload : Screen("upload")
    data object WorkflowRelease : Screen("workflow_release")
    data object CiCdMonitor : Screen("cicd_monitor")
    data object Downloads : Screen("downloads")
    data object Login : Screen("login")
    data object Appearance : Screen("appearance")

    // Nested Settings Hub + Full-Screen Sub-Pages & About
    data object SettingsHub : Screen("settings_hub")
    data object SettingsCredentials : Screen("settings_credentials")
    data object SettingsNotifications : Screen("settings_notifications")
    data object SettingsAppearance : Screen("settings_appearance")
    data object SettingsNetworkLogs : Screen("settings_network_logs")
    data object SettingsDatabase : Screen("settings_database")
    data object SettingsSystemInfo : Screen("settings_system_info")
    data object About : Screen("about")
}
