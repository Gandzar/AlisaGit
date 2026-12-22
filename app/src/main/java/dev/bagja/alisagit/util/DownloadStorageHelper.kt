package dev.bagja.alisagit.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.Locale

enum class DownloadStorageMode(val id: String, val label: String) {
    SAVED_FOLDER("SAVED_FOLDER", "Folder Tersimpan"),
    ASK_EVERY_TIME("ASK_EVERY_TIME", "Tanya Tiap Unduh");

    companion object {
        fun fromId(id: String?): DownloadStorageMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SAVED_FOLDER
        }
    }
}

enum class StorageKind(val badge: String) {
    LOCAL("LOKAL"),
    SD_CARD("SD CARD"),
    USB_OTG("USB OTG"),
    EXTERNAL_PROVIDER("PROVIDER LAIN")
}

sealed class StorageSaveOutcome {
    data class Saved(
        val displayLocation: String,
        val savedFileName: String,
        val uriString: String? = null
    ) : StorageSaveOutcome()

    data class NeedsAskEveryTime(
        val fileName: String,
        val mimeType: String
    ) : StorageSaveOutcome()

    data class TreeUnavailable(
        val reason: String,
        val lastLabel: String
    ) : StorageSaveOutcome()

    data class Failed(val message: String) : StorageSaveOutcome()
}

/**
 * Zero-permission universal download storage helper powered by Android SAF (DocumentsContract).
 * Supports Internal/Local storage, SD Cards, USB OTG drives, and third-party DocumentProviders
 * (Google Drive, SMB, Nextcloud, etc.) without requesting broad storage permissions.
 */
object DownloadStorageHelper {

    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    fun classifyStorage(authority: String?, treeDocId: String?, rootHint: String = ""): StorageKind {
        val safeAuth = (authority ?: "").lowercase(Locale.ROOT)
        val safeDocId = (treeDocId ?: "").lowercase(Locale.ROOT)
        val safeHint = rootHint.lowercase(Locale.ROOT)

        if (safeHint.contains("usb") || safeHint.contains("otg") || safeDocId.contains("usb") || safeDocId.contains("otg")) {
            return StorageKind.USB_OTG
        }
        if (safeAuth == EXTERNAL_STORAGE_AUTHORITY) {
            return when {
                safeDocId.startsWith("primary:") || safeDocId.startsWith("home:") -> StorageKind.LOCAL
                safeDocId.contains(':') -> StorageKind.SD_CARD
                else -> StorageKind.LOCAL
            }
        }
        if (safeAuth.isBlank()) return StorageKind.LOCAL
        return StorageKind.EXTERNAL_PROVIDER
    }

    fun buildFriendlyLocationLabel(
        kind: StorageKind,
        folderName: String,
        volumeLabel: String = ""
    ): String {
        val cleanFolder = folderName.trim().ifBlank { "Folder Pilihan" }
        val prefix = when (kind) {
            StorageKind.LOCAL -> "Lokal"
            StorageKind.SD_CARD -> volumeLabel.ifBlank { "SD Card" }
            StorageKind.USB_OTG -> volumeLabel.ifBlank { "USB OTG" }
            StorageKind.EXTERNAL_PROVIDER -> volumeLabel.ifBlank { "Eksternal" }
        }
        return "$prefix • $cleanFolder"
    }

    fun resolveUniqueFileName(desiredName: String, existingNames: Set<String>): String {
        val clean = desiredName.trim().ifBlank { "download.bin" }
        val lowerExisting = existingNames.map { it.lowercase(Locale.ROOT) }.toSet()
        if (!lowerExisting.contains(clean.lowercase(Locale.ROOT))) return clean

        val dotIdx = clean.lastIndexOf('.')
        val base = if (dotIdx > 0) clean.substring(0, dotIdx) else clean
        val ext = if (dotIdx > 0) clean.substring(dotIdx) else ""
        var counter = 1
        while (counter <= 999) {
            val candidate = "$base ($counter)$ext"
            if (!lowerExisting.contains(candidate.lowercase(Locale.ROOT))) return candidate
            counter++
        }
        return "${base}_${System.currentTimeMillis()}$ext"
    }

    fun persistTreePermission(
        context: Context,
        treeUri: Uri,
        previousUriString: String = ""
    ): Result<Pair<StorageKind, String>> {
        return runCatching {
            val resolver = context.contentResolver
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            resolver.takePersistableUriPermission(treeUri, flags)

            if (previousUriString.isNotBlank() && previousUriString != treeUri.toString()) {
                releaseTreePermission(context, previousUriString)
            }

            val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrDefault("")
            val folderName = resolveTreeDisplayName(context, treeUri, docId)
                .ifBlank { docId.substringAfterLast('/', docId.substringAfterLast(':', "Folder")) }
            val volumeHint = docId.substringBefore(':', "")
            val kind = classifyStorage(treeUri.authority, docId, "$folderName $volumeHint")
            val label = buildFriendlyLocationLabel(kind, folderName)
            kind to label
        }
    }

    fun releaseTreePermission(context: Context, treeUriString: String) {
        if (treeUriString.isBlank()) return
        runCatching {
            val uri = Uri.parse(treeUriString)
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.releasePersistableUriPermission(uri, flags)
        }
    }

    fun isTreeAccessible(context: Context, treeUri: Uri): Boolean {
        return runCatching {
            val resolver = context.contentResolver
            val hasPermission = resolver.persistedUriPermissions.any { perm ->
                perm.uri == treeUri && perm.isWritePermission
            }
            if (!hasPermission) return@runCatching false

            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            resolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null,
                null,
                null
            )?.use { cursor ->
                cursor.moveToFirst()
            } ?: false
        }.getOrDefault(false)
    }

    fun listDirectChildNames(context: Context, treeUri: Uri): Set<String> {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val names = mutableSetOf<String>()
            context.contentResolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        names.add(cursor.getString(nameIdx))
                    }
                }
            }
            names
        }.getOrDefault(emptySet())
    }

    suspend fun saveFileToTreeUri(
        context: Context,
        treeUri: Uri,
        sourceFile: File,
        desiredFileName: String,
        mimeType: String = PublicDownloadsHelper.guessMimeType(desiredFileName),
        bufferSizeKb: Int = 256,
        onProgress: (percent: Int) -> Unit = {}
    ): Result<Pair<String, Uri>> = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() < 0L) {
            return@withContext Result.failure(IllegalStateException("Berkas sumber tidak ditemukan: $desiredFileName"))
        }
        val resolver = context.contentResolver
        var createdDocUri: Uri? = null
        try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            val existingNames = listDirectChildNames(context, treeUri)
            val finalName = resolveUniqueFileName(desiredFileName, existingNames)

            createdDocUri = DocumentsContract.createDocument(resolver, parentDocUri, mimeType, finalName)
                ?: return@withContext Result.failure(
                    IllegalStateException("Tidak dapat membuat file di folder tujuan. Pastikan SD Card/USB OTG masih terpasang.")
                )

            val safeBuf = ByteArray(bufferSizeKb.coerceIn(32, 512) * 1024)
            val total = sourceFile.length().coerceAtLeast(1L)
            var copied = 0L
            var lastPct = -1

            resolver.openOutputStream(createdDocUri, "w")?.use { out ->
                FileInputStream(sourceFile).use { inp ->
                    var n: Int
                    while (inp.read(safeBuf).also { n = it } != -1) {
                        out.write(safeBuf, 0, n)
                        copied += n
                        val pct = ((copied * 100L) / total).toInt().coerceIn(0, 99)
                        if (pct != lastPct) {
                            lastPct = pct
                            onProgress(pct)
                        }
                    }
                    out.flush()
                }
            } ?: return@withContext Result.failure(
                IllegalStateException("Gagal membuka stream tulis pada lokasi penyimpanan terpilih.")
            )
            onProgress(100)
            Result.success(finalName to createdDocUri)
        } catch (e: Exception) {
            createdDocUri?.let { uri ->
                runCatching { DocumentsContract.deleteDocument(resolver, uri) }
            }
            Result.failure(e)
        }
    }

    suspend fun saveFileToDocumentUri(
        context: Context,
        targetUri: Uri,
        sourceFile: File,
        bufferSizeKb: Int = 256,
        onProgress: (percent: Int) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!sourceFile.exists()) {
            return@withContext Result.failure(IllegalStateException("Berkas sumber tidak ditemukan"))
        }
        try {
            val safeBuf = ByteArray(bufferSizeKb.coerceIn(32, 512) * 1024)
            val total = sourceFile.length().coerceAtLeast(1L)
            var copied = 0L
            var lastPct = -1
            context.contentResolver.openOutputStream(targetUri, "w")?.use { out ->
                FileInputStream(sourceFile).use { inp ->
                    var n: Int
                    while (inp.read(safeBuf).also { n = it } != -1) {
                        out.write(safeBuf, 0, n)
                        copied += n
                        val pct = ((copied * 100L) / total).toInt().coerceIn(0, 99)
                        if (pct != lastPct) {
                            lastPct = pct
                            onProgress(pct)
                        }
                    }
                    out.flush()
                }
            } ?: return@withContext Result.failure(IllegalStateException("Gagal membuka output stream tujuan"))
            onProgress(100)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Unified save router driven by the user's Universal Storage Switch configuration.
     */
    suspend fun saveFileWithConfiguredStorage(
        context: Context,
        sourceFile: File,
        fileName: String,
        enableCustomStorage: Boolean,
        storageModeId: String,
        savedTreeUriString: String,
        savedLocationLabel: String,
        bufferSizeKb: Int = 256,
        onProgress: (percent: Int) -> Unit = {}
    ): StorageSaveOutcome {
        val mime = PublicDownloadsHelper.guessMimeType(fileName)
        if (!enableCustomStorage) {
            return PublicDownloadsHelper.saveFileToPublicDownloads(context, sourceFile, fileName, mime).fold(
                onSuccess = { path -> StorageSaveOutcome.Saved(path, fileName) },
                onFailure = { err -> StorageSaveOutcome.Failed(err.localizedMessage ?: "Gagal menyimpan ke Download lokal") }
            )
        }

        return when (DownloadStorageMode.fromId(storageModeId)) {
            DownloadStorageMode.ASK_EVERY_TIME -> {
                StorageSaveOutcome.NeedsAskEveryTime(fileName = fileName, mimeType = mime)
            }
            DownloadStorageMode.SAVED_FOLDER -> {
                if (savedTreeUriString.isBlank()) {
                    return StorageSaveOutcome.TreeUnavailable(
                        reason = "Belum ada folder penyimpanan (Lokal / SD Card / USB OTG) yang dipilih.",
                        lastLabel = savedLocationLabel
                    )
                }
                val treeUri = runCatching { Uri.parse(savedTreeUriString) }.getOrNull()
                    ?: return StorageSaveOutcome.TreeUnavailable(
                        reason = "Alamat folder penyimpanan tidak valid.",
                        lastLabel = savedLocationLabel
                    )
                val accessible = withContext(Dispatchers.IO) { isTreeAccessible(context, treeUri) }
                if (!accessible) {
                    return StorageSaveOutcome.TreeUnavailable(
                        reason = "Lokasi \"$savedLocationLabel\" sedang tidak terpasang atau izin aksesnya dicabut (SD Card / USB OTG terlepas?).",
                        lastLabel = savedLocationLabel
                    )
                }
                saveFileToTreeUri(
                    context = context,
                    treeUri = treeUri,
                    sourceFile = sourceFile,
                    desiredFileName = fileName,
                    mimeType = mime,
                    bufferSizeKb = bufferSizeKb,
                    onProgress = onProgress
                ).fold(
                    onSuccess = { (finalName, createdUri) ->
                        val label = savedLocationLabel.ifBlank { "Folder Pilihan" }
                        StorageSaveOutcome.Saved(
                            displayLocation = "$label/$finalName",
                            savedFileName = finalName,
                            uriString = createdUri.toString()
                        )
                    },
                    onFailure = { err ->
                        StorageSaveOutcome.TreeUnavailable(
                            reason = err.localizedMessage ?: "Gagal menulis ke lokasi \"$savedLocationLabel\".",
                            lastLabel = savedLocationLabel
                        )
                    }
                )
            }
        }
    }

    private fun resolveTreeDisplayName(context: Context, treeUri: Uri, docId: String): String {
        return runCatching {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getString(idx) else ""
                } else ""
            } ?: ""
        }.getOrDefault("")
    }
}
