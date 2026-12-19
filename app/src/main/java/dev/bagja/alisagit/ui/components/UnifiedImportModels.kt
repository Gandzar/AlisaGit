package dev.bagja.alisagit.ui.components

import android.content.Context
import android.net.Uri
import android.util.Base64
import dev.bagja.alisagit.data.model.FileEntry
import dev.bagja.alisagit.data.model.GitTreeNode
import dev.bagja.alisagit.util.ConflictResolutionMode
import dev.bagja.alisagit.util.DetectedUrlKind
import dev.bagja.alisagit.util.UnifiedImportUtils
import dev.bagja.alisagit.util.ZipExtractor
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipInputStream

enum class UnifiedQueueSource(val badge: String) {
    MANUAL("Manual"),
    TEMPLATE("Template"),
    DEVICE("Perangkat"),
    URL_DIRECT("URL"),
    URL_ZIP("ZIP"),
    GITHUB_REPO("Repo")
}

data class UnifiedQueueItem(
    val id: String = UUID.randomUUID().toString(),
    val targetPath: String,
    val displayName: String,
    val sizeBytes: Long,
    val source: UnifiedQueueSource,
    val isSelected: Boolean = true,
    val isEditableText: Boolean = false,
    val textContent: String? = null,
    val localStagingPath: String? = null,
    val contentUri: Uri? = null,
    val detectedKind: DetectedUrlKind = DetectedUrlKind.RAW_CODE_OR_TEXT,
    val conflictMode: ConflictResolutionMode = ConflictResolutionMode.OVERWRITE,
    val mimeType: String? = null,
    val sourceUrl: String? = null
) {
    val isLargeFileWarning: Boolean
        get() = sizeBytes >= UnifiedImportUtils.LARGE_FILE_WARNING_BYTES
}

data class TreePickerEntry(
    val path: String,
    val sizeBytes: Long,
    val stagingPath: String? = null,
    val gitNode: GitTreeNode? = null
)

data class PendingArchiveChoice(
    val fileName: String,
    val sizeBytes: Long,
    val localZipFile: File,
    val source: UnifiedQueueSource,
    val sourceUrl: String? = null
)

data class RepoBrowserRequest(
    val owner: String,
    val repo: String,
    val initialBranch: String?,
    val initialSubPath: String,
    val originalUrl: String
)

/**
 * Extracts a ZIP archive into [stagingDir] keeping EVERY file extension intact
 * (only skipping internal `.git` if [removeGit] is checked right away during extraction).
 */
fun extractZipToTreePickerEntries(
    zipFile: File,
    stagingDir: File,
    removeGit: Boolean,
    onProgress: (String, Int) -> Unit = { _, _ -> }
): List<TreePickerEntry> {
    if (!stagingDir.exists()) stagingDir.mkdirs()
    val result = ArrayList<TreePickerEntry>()
    val totalLen = zipFile.length().coerceAtLeast(1L)
    var processedBytes = 0L
    var idx = 0
    val buf = ByteArray(16 * 1024)

    FileInputStream(zipFile).use { fis ->
        ZipInputStream(fis).use { zis ->
            var entry = zis.nextEntry
            while (entry != null && result.size < ZipExtractor.MAX_FILES_COUNT) {
                val clean = ZipExtractor.cleanPath(entry.name)
                val skipGit = removeGit && UnifiedImportUtils.shouldSkipByCheckboxes(
                    path = clean,
                    removeGit = true,
                    skipNodeModules = false,
                    skipMacOsx = false,
                    skipDsStore = false
                )
                if (!entry.isDirectory && clean.isNotBlank() && !skipGit) {
                    val outFile = File(stagingDir, "uzip_${System.nanoTime()}_${idx++}.bin")
                    var fileBytes = 0L
                    FileOutputStream(outFile).use { fos ->
                        var n: Int
                        while (zis.read(buf).also { n = it } != -1) {
                            fileBytes += n
                            processedBytes += n
                            if (fileBytes > ZipExtractor.MAX_FILE_BYTES) {
                                outFile.delete()
                                throw IllegalStateException("File \"$clean\" melebihi batas 100 MB.")
                            }
                            fos.write(buf, 0, n)
                        }
                    }
                    result.add(
                        TreePickerEntry(
                            path = clean,
                            sizeBytes = fileBytes,
                            stagingPath = outFile.absolutePath
                        )
                    )
                    val pct = ((processedBytes * 90L) / totalLen).toInt().coerceIn(5, 95)
                    onProgress("Mengekstrak (${result.size}): ${clean.substringAfterLast('/')}", pct)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    // Strip single wrapper root folder if every entry shares it
    val stripped = if (result.size > 1) {
        val firstSeg = result.first().path.substringBefore('/')
        if (firstSeg.isNotBlank() && !firstSeg.startsWith(".") && result.all { it.path.startsWith("$firstSeg/") }) {
            result.map { it.copy(path = it.path.removePrefix("$firstSeg/")) }
        } else result
    } else result

    onProgress("Ekstraksi selesai (${stripped.size} file)", 100)
    return stripped.sortedBy { it.path.lowercase() }
}

/**
 * Materializes a [UnifiedQueueItem] into a disk-staged or Base64 [FileEntry] ready for
 * AlisaGit's Uploader staging queue or direct atomic GitHub commit.
 */
fun UnifiedQueueItem.materializeToFileEntry(
    context: Context,
    stagingDir: File,
    finalPath: String
): FileEntry {
    if (!stagingDir.exists()) stagingDir.mkdirs()

    if (isEditableText && textContent != null) {
        val bytes = textContent.toByteArray(Charsets.UTF_8)
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return FileEntry(
            path = finalPath,
            contentBase64 = b64,
            size = bytes.size.toLong(),
            isSelected = true,
            rawRelativePath = finalPath
        )
    }

    val existingStaging = localStagingPath?.let { File(it) }?.takeIf { it.exists() }
    if (existingStaging != null) {
        return FileEntry(
            path = finalPath,
            contentBase64 = "",
            size = existingStaging.length(),
            isSelected = true,
            rawRelativePath = finalPath,
            localStagingPath = existingStaging.absolutePath
        )
    }

    val uri = contentUri ?: throw IllegalStateException("Sumber file tidak tersedia untuk $displayName")
    val outFile = File(stagingDir, "uni_${System.nanoTime()}_${displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")}")
    var total = 0L
    context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(outFile).use { fos ->
            val buf = ByteArray(16 * 1024)
            var n: Int
            while (input.read(buf).also { n = it } != -1) {
                total += n
                if (total > ZipExtractor.MAX_FILE_BYTES) {
                    outFile.delete()
                    throw IllegalStateException("File \"$displayName\" melebihi batas 100 MB.")
                }
                fos.write(buf, 0, n)
            }
        }
    } ?: throw IllegalStateException("Tidak dapat membuka file $displayName dari perangkat.")

    return FileEntry(
        path = finalPath,
        contentBase64 = "",
        size = total,
        isSelected = true,
        rawRelativePath = finalPath,
        localStagingPath = outFile.absolutePath
    )
}
