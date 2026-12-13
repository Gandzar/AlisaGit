package dev.bagja.alisagit.util

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import dev.bagja.alisagit.data.model.FileEntry
import dev.bagja.alisagit.ui.components.ProgressMath
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class IncomingFileMetadata(
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String? = null
)

data class IncomingShareBatchResult(
    val entries: List<FileEntry>,
    val totalBytes: Long,
    val skippedNames: List<String>
)

data class PendingZipIntakeFile(
    val tempCacheFile: File,
    val displayName: String,
    val sizeBytes: Long
)

data class IncomingIntakeSplitResult(
    val nonZipEntries: List<FileEntry>,
    val pendingZipFiles: List<PendingZipIntakeFile>,
    val totalBytes: Long,
    val skippedNames: List<String>
)

object IncomingShareHelper {

    fun isShareOrViewIntent(intent: Intent?): Boolean {
        if (intent == null) return false
        return when (intent.action) {
            Intent.ACTION_SEND,
            Intent.ACTION_SEND_MULTIPLE -> true
            Intent.ACTION_VIEW -> {
                val data = intent.data ?: return false
                val scheme = data.scheme?.lowercase()
                (scheme == "content" || scheme == "file")
            }
            else -> false
        }
    }

    fun extractUrisFromIntent(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val result = linkedSetOf<Uri>()

        when (intent.action) {
            Intent.ACTION_SEND -> {
                val single = getParcelableUriExtra(intent, Intent.EXTRA_STREAM)
                if (single != null) result.add(single)
                collectClipDataUris(intent, result)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = getParcelableUriArrayListExtra(intent, Intent.EXTRA_STREAM)
                if (!list.isNullOrEmpty()) {
                    result.addAll(list)
                }
                collectClipDataUris(intent, result)
            }
            Intent.ACTION_VIEW -> {
                val data = intent.data
                if (data != null && (data.scheme.equals("content", true) || data.scheme.equals("file", true))) {
                    result.add(data)
                }
                collectClipDataUris(intent, result)
            }
        }
        return result.toList()
    }

    private fun collectClipDataUris(intent: Intent, target: MutableSet<Uri>) {
        val clip = intent.clipData ?: return
        for (i in 0 until clip.itemCount) {
            val uri = clip.getItemAt(i)?.uri
            if (uri != null) target.add(uri)
        }
    }

    @Suppress("DEPRECATION")
    private fun getParcelableUriExtra(intent: Intent, name: String): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(name, Uri::class.java)
        } else {
            intent.getParcelableExtra(name) as? Uri
        }
    }

    @Suppress("DEPRECATION")
    private fun getParcelableUriArrayListExtra(intent: Intent, name: String): ArrayList<Uri>? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(name, Uri::class.java)
        } else {
            intent.getParcelableArrayListExtra(name)
        }
    }

    fun sanitizeFileName(rawName: String?, fallbackIndex: Int = 1): String {
        val cleaned = rawName.orEmpty()
            .replace("\\", "/")
            .substringAfterLast('/')
            .trim()
            .replace(Regex("[\\x00-\\x1F]"), "")
            .removePrefix(".")
            .trim()
        return cleaned.ifBlank { "shared_file_$fallbackIndex.bin" }
    }

    fun resolveUriMetadata(contentResolver: ContentResolver, uri: Uri, fallbackIndex: Int = 1): IncomingFileMetadata {
        var displayName: String? = null
        var sizeBytes = -1L
        val mimeType = runCatching { contentResolver.getType(uri) }.getOrNull()

        runCatching {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
        }

        if (sizeBytes <= 0L) {
            runCatching {
                contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0L) sizeBytes = afd.length
                }
            }
        }

        if (displayName.isNullOrBlank()) {
            displayName = uri.lastPathSegment
        }

        val safeName = sanitizeFileName(displayName, fallbackIndex)
        return IncomingFileMetadata(
            displayName = safeName,
            sizeBytes = sizeBytes.coerceAtLeast(-1L),
            mimeType = mimeType
        )
    }

    /**
     * Memisahkan URI non-ZIP (langsung di-stage) dan URI .zip (diamankan lebih dulu ke zipCacheDir
     * agar temporary URI read permission tidak kedaluwarsa saat dialog konfirmasi tampil).
     */
    fun splitAndCacheIncomingUris(
        context: Context,
        uris: List<Uri>,
        stagingDir: File,
        zipCacheDir: File,
        onProgress: (percent: Int, currentName: String, processedCount: Int, totalCount: Int) -> Unit = { _, _, _, _ -> }
    ): IncomingIntakeSplitResult {
        if (!stagingDir.exists()) stagingDir.mkdirs()
        if (!zipCacheDir.exists()) zipCacheDir.mkdirs()

        val resolver = context.contentResolver
        val nonZipEntries = mutableListOf<FileEntry>()
        val pendingZipFiles = mutableListOf<PendingZipIntakeFile>()
        val usedPaths = mutableSetOf<String>()
        val skipped = mutableListOf<String>()
        var cumulativeBytes = 0L
        val total = uris.size.coerceAtLeast(1)

        uris.forEachIndexed { idx, uri ->
            val meta = resolveUriMetadata(resolver, uri, idx + 1)
            val uniquePath = makeUniqueTargetPath(meta.displayName, usedPaths)
            usedPaths.add(uniquePath)

            val stream = runCatching { resolver.openInputStream(uri) }.getOrNull()
            if (stream == null) {
                skipped.add(uniquePath)
                return@forEachIndexed
            }

            if (StagingOperationsHelper.isZipArchive(uniquePath, meta.mimeType)) {
                val cacheFile = File(zipCacheDir, "zip_intake_${UUID.randomUUID()}_$uniquePath")
                var bytesCopied = 0L
                stream.use { input ->
                    FileOutputStream(cacheFile).use { fos ->
                        val buffer = ByteArray(16 * 1024)
                        var n: Int
                        while (input.read(buffer).also { n = it } != -1) {
                            bytesCopied += n
                            if (bytesCopied > ZipExtractor.MAX_FILE_BYTES) {
                                cacheFile.delete()
                                throw IllegalStateException("Arsip \"$uniquePath\" melebihi batas 100 MB.")
                            }
                            if (cumulativeBytes + bytesCopied > ZipExtractor.MAX_BATCH_BYTES) {
                                cacheFile.delete()
                                throw IllegalStateException("Total ukuran berkas kiriman melebihi batas 500 MB per batch.")
                            }
                            fos.write(buffer, 0, n)
                            val filePct = ProgressMath.streamDownloadPercent(
                                bytesRead = bytesCopied,
                                contentLength = meta.sizeBytes,
                                minPct = 5,
                                maxPct = 98
                            )
                            val overallPct = (((idx.toFloat() + filePct / 100f) / total) * 100f).toInt().coerceIn(2, 99)
                            onProgress(overallPct, uniquePath, idx + 1, total)
                        }
                    }
                }
                cumulativeBytes += bytesCopied
                pendingZipFiles.add(
                    PendingZipIntakeFile(
                        tempCacheFile = cacheFile,
                        displayName = uniquePath,
                        sizeBytes = bytesCopied
                    )
                )
            } else {
                stream.use { input ->
                    val entry = ZipExtractor.readRawToStaging(
                        inputStream = input,
                        targetPath = uniquePath,
                        stagingDir = stagingDir,
                        expectedInputBytes = meta.sizeBytes,
                        onProgressPercent = { filePct, _ ->
                            val overallPct = (((idx.toFloat() + filePct / 100f) / total) * 100f).toInt().coerceIn(2, 99)
                            onProgress(overallPct, uniquePath, idx + 1, total)
                        }
                    )
                    cumulativeBytes += entry.size
                    if (cumulativeBytes > ZipExtractor.MAX_BATCH_BYTES) {
                        entry.localStagingPath?.let { runCatching { File(it).delete() } }
                        throw IllegalStateException("Total ukuran berkas kiriman melebihi batas 500 MB per batch.")
                    }
                    nonZipEntries.add(entry)
                }
            }
        }

        onProgress(100, "Intake selesai", nonZipEntries.size + pendingZipFiles.size, total)
        return IncomingIntakeSplitResult(
            nonZipEntries = nonZipEntries,
            pendingZipFiles = pendingZipFiles,
            totalBytes = cumulativeBytes,
            skippedNames = skipped
        )
    }

    fun stageIncomingUris(
        context: Context,
        uris: List<Uri>,
        stagingDir: File,
        onProgress: (percent: Int, currentName: String, processedCount: Int, totalCount: Int) -> Unit = { _, _, _, _ -> }
    ): IncomingShareBatchResult {
        if (!stagingDir.exists()) stagingDir.mkdirs()

        val resolver = context.contentResolver
        val stagedEntries = mutableListOf<FileEntry>()
        val usedPaths = mutableSetOf<String>()
        val skipped = mutableListOf<String>()
        var cumulativeBytes = 0L
        val total = uris.size.coerceAtLeast(1)

        uris.forEachIndexed { idx, uri ->
            val meta = resolveUriMetadata(resolver, uri, idx + 1)
            val uniquePath = makeUniqueTargetPath(meta.displayName, usedPaths)
            usedPaths.add(uniquePath)

            val stream = runCatching { resolver.openInputStream(uri) }.getOrNull()
            if (stream == null) {
                skipped.add(uniquePath)
                return@forEachIndexed
            }

            stream.use { input ->
                val entry = ZipExtractor.readRawToStaging(
                    inputStream = input,
                    targetPath = uniquePath,
                    stagingDir = stagingDir,
                    expectedInputBytes = meta.sizeBytes,
                    onProgressPercent = { filePct, _ ->
                        val overallPct = (((idx.toFloat() + filePct / 100f) / total) * 100f).toInt().coerceIn(2, 99)
                        onProgress(overallPct, uniquePath, idx + 1, total)
                    }
                )
                cumulativeBytes += entry.size
                if (cumulativeBytes > ZipExtractor.MAX_BATCH_BYTES) {
                    entry.localStagingPath?.let { runCatching { File(it).delete() } }
                    throw IllegalStateException("Total ukuran berkas kiriman melebihi batas 500 MB per batch.")
                }
                stagedEntries.add(entry)
            }
        }

        onProgress(100, "Siap diunggah", stagedEntries.size, total)
        return IncomingShareBatchResult(
            entries = stagedEntries,
            totalBytes = cumulativeBytes,
            skippedNames = skipped
        )
    }

    fun makeUniqueTargetPath(desiredName: String, existingPaths: Set<String>): String {
        val clean = ZipExtractor.cleanPath(desiredName).ifBlank { "shared_file.bin" }
        if (!existingPaths.contains(clean)) return clean

        val dotIdx = clean.lastIndexOf('.')
        val base = if (dotIdx > 0) clean.substring(0, dotIdx) else clean
        val ext = if (dotIdx > 0) clean.substring(dotIdx) else ""

        var counter = 2
        while (true) {
            val candidate = "${base}_$counter$ext"
            if (!existingPaths.contains(candidate)) return candidate
            counter++
        }
    }
}
