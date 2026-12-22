package dev.bagja.alisagit.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.database.AppDatabaseHelper
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.DownloadStorageHelper
import dev.bagja.alisagit.util.DownloadStorageMode
import dev.bagja.alisagit.util.PublicDownloadsHelper
import dev.bagja.alisagit.util.StorageKind
import dev.bagja.alisagit.util.StorageSaveOutcome
import kotlinx.coroutines.launch
import java.io.File

private fun storageKindVisual(kind: StorageKind): Pair<ImageVector, Color> {
    return when (kind) {
        StorageKind.LOCAL -> Icons.Rounded.PhoneAndroid to Color(0xFF2E7D32)
        StorageKind.SD_CARD -> Icons.Rounded.SdCard to Color(0xFF1565C0)
        StorageKind.USB_OTG -> Icons.Rounded.Usb to Color(0xFFEF6C00)
        StorageKind.EXTERNAL_PROVIDER -> Icons.Rounded.CloudQueue to Color(0xFF6A1B9A)
    }
}

private fun classifySavedLabel(treeUriString: String, label: String): StorageKind {
    if (treeUriString.isBlank()) return StorageKind.LOCAL
    val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return StorageKind.LOCAL
    val docId = runCatching {
        android.provider.DocumentsContract.getTreeDocumentId(uri)
    }.getOrDefault("")
    return DownloadStorageHelper.classifyStorage(uri.authority, docId, label)
}

/**
 * Reusable Universal Download Storage Switch card supporting:
 * - Switch ON/OFF (OFF = default Download/ lokal)
 * - Sub-modes: Folder Tersimpan (Lokal / SD Card / USB OTG / Provider Eksternal) & Tanya Tiap Unduh
 * - Folder picker via Android SAF OpenDocumentTree with persistable permissions
 * - Safe Reset to default Download/ folder
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadStorageSelectorCard(
    configState: AppConfigEntity,
    compact: Boolean = false,
    compactRowWithSheet: Boolean = false,
    modifier: Modifier = Modifier,
    onConfigUpdated: (AppConfigEntity) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalKruzenPalette.current
    val toastController = LocalToastController.current
    val dbHelper = remember { AppDatabaseHelper.getInstance(context) }

    val activeMode = DownloadStorageMode.fromId(configState.downloadStorageMode)
    val savedKind = remember(configState.customDownloadTreeUri, configState.customDownloadLocationLabel) {
        classifySavedLabel(configState.customDownloadTreeUri, configState.customDownloadLocationLabel)
    }
    val (kindIcon, kindColor) = storageKindVisual(savedKind)

    val pickTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            DownloadStorageHelper.persistTreePermission(
                context = context,
                treeUri = treeUri,
                previousUriString = configState.customDownloadTreeUri
            ).fold(
                onSuccess = { (kind, label) ->
                    scope.launch {
                        val latest = dbHelper.configState.value
                        val next = latest.copy(
                            enableCustomDownloadStorage = true,
                            downloadStorageMode = DownloadStorageMode.SAVED_FOLDER.id,
                            customDownloadTreeUri = treeUri.toString(),
                            customDownloadLocationLabel = label
                        )
                        dbHelper.saveConfig(next)
                        onConfigUpdated(next)
                        toastController.showSuccess("Tujuan unduhan diatur ke ${kind.badge}: $label")
                    }
                },
                onFailure = { err ->
                    toastController.showError("Gagal menyimpan izin folder: ${err.localizedMessage}")
                }
            )
        }
    }

    fun updateCfg(transform: (AppConfigEntity) -> AppConfigEntity) {
        scope.launch {
            val latest = dbHelper.configState.value
            val next = transform(latest)
            dbHelper.saveConfig(next)
            onConfigUpdated(next)
        }
    }

    var showEditSheet by remember { mutableStateOf(false) }

    val shortSummaryText = when {
        !configState.enableCustomDownloadStorage -> "Bawaan • Download/ Lokal"
        activeMode == DownloadStorageMode.ASK_EVERY_TIME -> "Tanya tiap unduh"
        configState.customDownloadLocationLabel.isNotBlank() -> "${savedKind.badge} • ${configState.customDownloadLocationLabel}"
        else -> "Belum memilih folder"
    }

    if (compactRowWithSheet) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .testTag("download_storage_compact_row"),
            shape = RoundedCornerShape(14.dp),
            color = palette.cardBg,
            border = BorderStroke(
                1.dp,
                if (configState.enableCustomDownloadStorage) palette.rose.copy(alpha = 0.55f) else palette.border
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (configState.enableCustomDownloadStorage) {
                        if (activeMode == DownloadStorageMode.ASK_EVERY_TIME) Icons.Rounded.DriveFileMove else kindIcon
                    } else Icons.Rounded.Folder,
                    contentDescription = "Mode Pilih Penyimpanan",
                    tint = if (configState.enableCustomDownloadStorage) palette.rose else palette.dark,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = shortSummaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.dark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { showEditSheet = true },
                    modifier = Modifier.testTag("download_storage_edit_sheet_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Kelola Mode Penyimpanan",
                        tint = palette.rose,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Switch(
                    checked = configState.enableCustomDownloadStorage,
                    onCheckedChange = { enabled ->
                        updateCfg { it.copy(enableCustomDownloadStorage = enabled) }
                    },
                    modifier = Modifier.testTag("download_storage_switch_compact")
                )
            }
        }

        if (showEditSheet) {
            ModalBottomSheet(
                onDismissRequest = { showEditSheet = false },
                containerColor = palette.cardBg,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.testTag("download_storage_edit_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kelola Mode Pilih Penyimpanan",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.dark
                        )
                        IconButton(onClick = { showEditSheet = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = palette.dark)
                        }
                    }
                    DownloadStorageSelectorCard(
                        configState = configState,
                        compact = false,
                        compactRowWithSheet = false,
                        onConfigUpdated = onConfigUpdated
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
        return
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (compact) "download_storage_card_compact" else "download_storage_card"),
        shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, if (configState.enableCustomDownloadStorage) palette.rose.copy(alpha = 0.55f) else palette.border)
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (configState.enableCustomDownloadStorage) {
                        if (activeMode == DownloadStorageMode.ASK_EVERY_TIME) Icons.Rounded.DriveFileMove else kindIcon
                    } else Icons.Rounded.Folder,
                    contentDescription = "Mode Pilih Penyimpanan",
                    tint = if (configState.enableCustomDownloadStorage) palette.rose else palette.dark,
                    modifier = Modifier.size(if (compact) 20.dp else 24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mode Pilih Penyimpanan",
                        fontSize = if (compact) 12.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            !configState.enableCustomDownloadStorage -> "Bawaan • Download/ Lokal"
                            activeMode == DownloadStorageMode.ASK_EVERY_TIME -> "Aktif • Tanya lokasi tiap unduh"
                            configState.customDownloadLocationLabel.isNotBlank() -> configState.customDownloadLocationLabel
                            else -> "Aktif • Belum memilih folder"
                        },
                        fontSize = 11.sp,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = configState.enableCustomDownloadStorage,
                    onCheckedChange = { enabled ->
                        updateCfg { it.copy(enableCustomDownloadStorage = enabled) }
                    },
                    modifier = Modifier.testTag(if (compact) "download_storage_switch_compact" else "download_storage_switch")
                )
            }

            AnimatedVisibility(
                visible = configState.enableCustomDownloadStorage,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DownloadStorageMode.entries.forEach { mode ->
                            FilterChip(
                                selected = activeMode == mode,
                                onClick = { updateCfg { it.copy(downloadStorageMode = mode.id) } },
                                label = { Text(mode.label, fontSize = 11.sp) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (mode == DownloadStorageMode.SAVED_FOLDER) Icons.Rounded.FolderSpecial else Icons.Rounded.DriveFileMove,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("storage_submode_${mode.id.lowercase()}")
                            )
                        }
                    }

                    if (activeMode == DownloadStorageMode.SAVED_FOLDER) {
                        if (configState.customDownloadLocationLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = kindColor.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(kindIcon, contentDescription = savedKind.badge, tint = kindColor, modifier = Modifier.size(18.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = kindColor.copy(alpha = 0.22f)
                                    ) {
                                        Text(
                                            text = savedKind.badge,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = kindColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = configState.customDownloadLocationLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.dark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { pickTreeLauncher.launch(null) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .heightIn(min = 48.dp)
                                    .testTag(if (compact) "pick_storage_folder_btn_compact" else "pick_storage_folder_btn")
                            ) {
                                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (configState.customDownloadTreeUri.isBlank()) "Pilih Folder" else "Ganti Folder",
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }

                            if (configState.customDownloadTreeUri.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        DownloadStorageHelper.releaseTreePermission(context, configState.customDownloadTreeUri)
                                        updateCfg {
                                            it.copy(
                                                enableCustomDownloadStorage = false,
                                                customDownloadTreeUri = "",
                                                customDownloadLocationLabel = ""
                                            )
                                        }
                                        toastController.showInfo("Lokasi unduhan dikembalikan ke Download/ lokal")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("reset_storage_folder_btn")
                                ) {
                                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reset", fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        }

                        if (!compact) {
                            Text(
                                text = "Mendukung Penyimpanan Lokal, SD Card, USB OTG, dan semua provider file eksternal (Google Drive, SMB, Nextcloud, dll.) tanpa izin penyimpanan luas.",
                                fontSize = 10.5.sp,
                                color = palette.textMuted
                            )
                        }
                    } else if (!compact) {
                        Text(
                            text = "Setiap kali mengunduh, pemilih sistem Android akan terbuka sehingga kamu bisa bebas menyimpan ke Lokal, SD Card, USB OTG, atau provider lain.",
                            fontSize = 10.5.sp,
                            color = palette.textMuted
                        )
                    }
                }
            }
        }
    }
}

/**
 * Recovery dialog displayed when a previously saved SD Card / USB OTG / external folder
 * is detached or inaccessible when saving a download.
 */
@Composable
fun StorageUnavailableFallbackDialog(
    fileName: String,
    reason: String,
    onRepickLocation: () -> Unit,
    onSaveToLocalDownloads: () -> Unit,
    onCancel: () -> Unit
) {
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
                .testTag("storage_unavailable_fallback_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UsbOff,
                        contentDescription = "Penyimpanan Tidak Terjangkau",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lokasi Penyimpanan Tidak Tersedia",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = fileName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRepickLocation,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("storage_fallback_repick_btn")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pilih Ulang Lokasi")
                    }

                    FilledTonalButton(
                        onClick = onSaveToLocalDownloads,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("storage_fallback_local_btn")
                    ) {
                        Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Simpan ke Download Lokal")
                    }

                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("storage_fallback_cancel_btn")
                    ) {
                        Text("Batal")
                    }
                }
            }
        }
    }
}

data class PendingStorageSaveRequest(
    val sourceFile: File,
    val fileName: String,
    val mimeType: String,
    val onProgress: (Int) -> Unit = {},
    val onSuccess: (displayLocation: String) -> Unit = {},
    val onError: (String) -> Unit = {}
)

/**
 * Reusable controller composable handling the full Universal Storage Save flow:
 * - Switch OFF -> Public Download/ lokal
 * - Switch ON + SAVED_FOLDER -> SAF OpenDocumentTree streaming save (auto-rename on conflict)
 * - Switch ON + ASK_EVERY_TIME -> SAF CreateDocument prompt
 * - Detached SD/OTG -> StorageUnavailableFallbackDialog (Pilih Ulang / Download Lokal / Batal)
 */
@Composable
fun rememberUniversalStorageSaver(
    configState: AppConfigEntity
): (PendingStorageSaveRequest) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dbHelper = remember { AppDatabaseHelper.getInstance(context) }
    val toastController = LocalToastController.current

    var pendingAskRequest by remember { mutableStateOf<PendingStorageSaveRequest?>(null) }
    var pendingFallback by remember { mutableStateOf<Pair<PendingStorageSaveRequest, String>?>(null) }
    var pendingRepickRequest by remember { mutableStateOf<PendingStorageSaveRequest?>(null) }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { targetUri ->
        val req = pendingAskRequest
        pendingAskRequest = null
        if (targetUri != null && req != null) {
            scope.launch {
                DownloadStorageHelper.saveFileToDocumentUri(
                    context = context,
                    targetUri = targetUri,
                    sourceFile = req.sourceFile,
                    bufferSizeKb = configState.turboBufferSizeKb,
                    onProgress = req.onProgress
                ).fold(
                    onSuccess = {
                        req.onSuccess("Lokasi Pilihan/${req.fileName}")
                    },
                    onFailure = { err ->
                        req.onError(err.localizedMessage ?: "Gagal menyimpan file")
                    }
                )
            }
        } else if (req != null) {
            req.onError("Penyimpanan dibatalkan")
        }
    }

    val repickTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { newTreeUri ->
        val req = pendingRepickRequest
        pendingRepickRequest = null
        if (newTreeUri != null && req != null) {
            DownloadStorageHelper.persistTreePermission(
                context = context,
                treeUri = newTreeUri,
                previousUriString = configState.customDownloadTreeUri
            ).fold(
                onSuccess = { (kind, label) ->
                    scope.launch {
                        val latest = dbHelper.configState.value
                        dbHelper.saveConfig(
                            latest.copy(
                                enableCustomDownloadStorage = true,
                                downloadStorageMode = DownloadStorageMode.SAVED_FOLDER.id,
                                customDownloadTreeUri = newTreeUri.toString(),
                                customDownloadLocationLabel = label
                            )
                        )
                        toastController.showInfo("Menyimpan ke ${kind.badge}: $label")
                        DownloadStorageHelper.saveFileToTreeUri(
                            context = context,
                            treeUri = newTreeUri,
                            sourceFile = req.sourceFile,
                            desiredFileName = req.fileName,
                            mimeType = req.mimeType,
                            bufferSizeKb = configState.turboBufferSizeKb,
                            onProgress = req.onProgress
                        ).fold(
                            onSuccess = { (finalName, _) ->
                                req.onSuccess("$label/$finalName")
                            },
                            onFailure = { err ->
                                req.onError(err.localizedMessage ?: "Gagal menyimpan ke folder baru")
                            }
                        )
                    }
                },
                onFailure = { err ->
                    req.onError("Gagal mengambil izin folder baru: ${err.localizedMessage}")
                }
            )
        }
    }

    val fallbackPair = pendingFallback
    if (fallbackPair != null) {
        val (req, reason) = fallbackPair
        StorageUnavailableFallbackDialog(
            fileName = req.fileName,
            reason = reason,
            onRepickLocation = {
                pendingFallback = null
                pendingRepickRequest = req
                repickTreeLauncher.launch(null)
            },
            onSaveToLocalDownloads = {
                pendingFallback = null
                scope.launch {
                    PublicDownloadsHelper.saveFileToPublicDownloads(
                        context = context,
                        sourceFile = req.sourceFile,
                        fileName = req.fileName,
                        mimeType = req.mimeType
                    ).fold(
                        onSuccess = { path -> req.onSuccess(path) },
                        onFailure = { err -> req.onError(err.localizedMessage ?: "Gagal menyimpan ke Download lokal") }
                    )
                }
            },
            onCancel = {
                pendingFallback = null
                req.onError("Unduhan dibatalkan")
            }
        )
    }

    return { req ->
        scope.launch {
            val latestCfg = dbHelper.configState.value
            val outcome = DownloadStorageHelper.saveFileWithConfiguredStorage(
                context = context,
                sourceFile = req.sourceFile,
                fileName = req.fileName,
                enableCustomStorage = latestCfg.enableCustomDownloadStorage,
                storageModeId = latestCfg.downloadStorageMode,
                savedTreeUriString = latestCfg.customDownloadTreeUri,
                savedLocationLabel = latestCfg.customDownloadLocationLabel,
                bufferSizeKb = latestCfg.turboBufferSizeKb,
                onProgress = req.onProgress
            )
            when (outcome) {
                is StorageSaveOutcome.Saved -> req.onSuccess(outcome.displayLocation)
                is StorageSaveOutcome.NeedsAskEveryTime -> {
                    pendingAskRequest = req
                    createDocLauncher.launch(outcome.fileName)
                }
                is StorageSaveOutcome.TreeUnavailable -> {
                    pendingFallback = req to outcome.reason
                }
                is StorageSaveOutcome.Failed -> req.onError(outcome.message)
            }
        }
    }
}
