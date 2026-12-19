package dev.bagja.alisagit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SpaceDashboard
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.navigationBars
import dev.bagja.alisagit.data.model.WorkspacePanelType
import dev.bagja.alisagit.data.model.WorkspaceTabItem
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.ui.theme.LocalKruzenUiTokens
import dev.bagja.alisagit.ui.theme.contrastOn
import dev.bagja.alisagit.ui.theme.readableInk

fun WorkspacePanelType.iconVector(selected: Boolean = true): ImageVector = when (this) {
    WorkspacePanelType.EDITOR_PREVIEW -> Icons.Default.Code
    WorkspacePanelType.UPLOADER -> if (selected) Icons.Filled.CloudUpload else Icons.Outlined.CloudUpload
    WorkspacePanelType.DASHBOARD -> if (selected) Icons.Filled.SpaceDashboard else Icons.Outlined.SpaceDashboard
    WorkspacePanelType.FILES -> if (selected) Icons.Filled.FolderCopy else Icons.Outlined.FolderCopy
    WorkspacePanelType.QUICK_MENU -> Icons.Default.Menu
}

@Composable
fun AlisaGitNavigationRail(
    currentScreen: String,
    isMenuOpen: Boolean,
    stagedCount: Int = 0,
    onNavigate: (Screen) -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val railInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)

    Row(modifier = modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = palette.cardBg,
            contentColor = palette.dark,
            windowInsets = railInsets,
            modifier = Modifier
                .width(68.dp)
                .fillMaxHeight()
                .testTag("nav_rail")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val railColors = NavigationRailItemDefaults.colors(
                    selectedIconColor = palette.rose,
                    selectedTextColor = palette.dark,
                    indicatorColor = palette.softRose,
                    unselectedIconColor = palette.textMuted,
                    unselectedTextColor = palette.textMuted
                )

                val isDash = currentScreen == Screen.Dashboard.route && !isMenuOpen
                NavigationRailItem(
                    selected = isDash,
                    onClick = { onNavigate(Screen.Dashboard) },
                    icon = {
                        Icon(
                            imageVector = if (isDash) Icons.Filled.SpaceDashboard else Icons.Outlined.SpaceDashboard,
                            contentDescription = "Dashboard",
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    label = { Text("Dash", fontSize = 9.5.sp, maxLines = 1) },
                    alwaysShowLabel = true,
                    colors = railColors,
                    modifier = Modifier.testTag("rail_nav_dashboard")
                )

                val isUpload = currentScreen == Screen.Upload.route && !isMenuOpen
                NavigationRailItem(
                    selected = isUpload,
                    onClick = { onNavigate(Screen.Upload) },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (stagedCount > 0) {
                                    Badge(
                                        containerColor = palette.rose,
                                        contentColor = palette.contrastOn(palette.rose)
                                    ) {
                                        Text(
                                            text = if (stagedCount > 99) "99+" else "$stagedCount",
                                            fontSize = 8.5.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (isUpload) Icons.Filled.CloudUpload else Icons.Outlined.CloudUpload,
                                contentDescription = "Uploader",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    label = { Text("Upload", fontSize = 9.5.sp, maxLines = 1) },
                    alwaysShowLabel = true,
                    colors = railColors,
                    modifier = Modifier.testTag("rail_nav_uploader")
                )

                val isFiles = currentScreen == Screen.RepoExplorer.route && !isMenuOpen
                NavigationRailItem(
                    selected = isFiles,
                    onClick = { onNavigate(Screen.RepoExplorer) },
                    icon = {
                        Icon(
                            imageVector = if (isFiles) Icons.Filled.FolderCopy else Icons.Outlined.FolderCopy,
                            contentDescription = "Files",
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    label = { Text("Files", fontSize = 9.5.sp, maxLines = 1) },
                    alwaysShowLabel = true,
                    colors = railColors,
                    modifier = Modifier.testTag("rail_nav_files")
                )

                NavigationRailItem(
                    selected = isMenuOpen,
                    onClick = onOpenMenu,
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Menu",
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    label = { Text("Menu", fontSize = 9.5.sp, maxLines = 1) },
                    alwaysShowLabel = true,
                    colors = railColors,
                    modifier = Modifier.testTag("rail_nav_menu")
                )
            }
        }
        VerticalDivider(thickness = 1.dp, color = palette.border)
    }
}

@Composable
fun MinimizedTabsStrip(
    minimizedTabs: List<WorkspaceTabItem>,
    totalTabCount: Int,
    onRestoreTab: (WorkspaceTabItem) -> Unit,
    onCloseTab: (WorkspaceTabItem) -> Unit,
    onTogglePin: (WorkspaceTabItem) -> Unit,
    onAddTabClick: () -> Unit,
    onClearUnpinned: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val hasUnpinned = minimizedTabs.any { !it.isPinned && !it.hasUnsavedChanges }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("minimized_tabs_strip"),
        color = palette.cardBg.copy(alpha = 0.88f),
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onAddTabClick,
                    shape = RoundedCornerShape(tokens.smallCornerRadius),
                    color = palette.softRose,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("workspace_add_tab_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Tambah Tab Workspace",
                            tint = palette.dark,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Tab",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.readableInk(palette.dark, containerColor = palette.softRose)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (minimizedTabs.isEmpty()) {
                        Text(
                            text = "Workspace aktif ($totalTabCount panel) — ketuk + Tab untuk multi-tab",
                            fontSize = 10.5.sp,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    } else {
                        minimizedTabs.forEach { tab ->
                            val unsavedAmber = Color(0xFFF59E0B)
                            val chipBg = if (tab.hasUnsavedChanges) {
                                unsavedAmber.copy(alpha = 0.16f)
                            } else if (tab.isPinned) {
                                palette.palePink
                            } else {
                                palette.cream
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = chipBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (tab.hasUnsavedChanges) unsavedAmber else palette.border
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onRestoreTab(tab) }
                                    .testTag("minimized_tab_${tab.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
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
                                        tint = palette.dark,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = tab.title,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.readableInk(palette.dark, containerColor = chipBg),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = if (tab.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = if (tab.isPinned) "Lepas Pin Tab" else "Sematkan Tab",
                                        tint = if (tab.isPinned) palette.rose else palette.textMuted,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .clickable { onTogglePin(tab) }
                                            .padding(4.dp)
                                            .size(12.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Tutup Tab ${tab.title}",
                                        tint = palette.textMuted,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .clickable { onCloseTab(tab) }
                                            .padding(4.dp)
                                            .size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (hasUnpinned) {
                    IconButton(
                        onClick = onClearUnpinned,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("workspace_clear_cache_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Bersihkan Recent Tabs tanpa pin",
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = palette.border)
        }
    }
}

@Composable
fun AddWorkspaceTabDialog(
    enabledPanels: List<WorkspacePanelType>,
    onSelectPanel: (WorkspacePanelType) -> Unit,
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
                text = "Tambah / Buka Tab Baru",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = palette.dark
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Pilih modul yang diizinkan dari Pengaturan. Jika kedua panel penuh, tab baru muncul di tengah.",
                    fontSize = 12.sp,
                    color = palette.textMuted
                )
                enabledPanels.forEach { panel ->
                    Surface(
                        onClick = {
                            onSelectPanel(panel)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(tokens.smallCornerRadius),
                        color = palette.cream,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("add_tab_option_${panel.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = panel.iconVector(selected = true),
                                contentDescription = panel.label,
                                tint = palette.rose,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = panel.label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.dark
                                )
                                Text(
                                    text = "Label ringkas: ${panel.shortLabel}",
                                    fontSize = 10.5.sp,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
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
