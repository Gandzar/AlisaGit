package dev.bagja.alisagit.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile

data class LazyZipEntryInfo(
    val name: String,
    val displayName: String,
    val sizeBytes: Long,
    val compressedSizeBytes: Long,
    val isDirectory: Boolean
) {
    val ext: String get() = displayName.substringAfterLast('.', "").lowercase()
    val isImage: Boolean get() = ext in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
    val isVideo: Boolean get() = ext in setOf("mp4", "mkv", "webm", "3gp", "mov", "avi")
    val isAudio: Boolean get() = ext in setOf("mp3", "wav", "ogg", "m4a", "aac")
}

/**
 * Reads ZIP central directory lazily without extracting contents into RAM.
 * Extracts only the single entry requested by the user into the temporary preview cache.
 */
object LazyZipPreviewHelper {

    suspend fun listEntries(zipFile: File): Result<List<LazyZipEntryInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val out = mutableListOf<LazyZipEntryInfo>()
            ZipFile(zipFile).use { zf ->
                val entries = zf.entries()
                while (entries.hasMoreElements()) {
                    val e = entries.nextElement()
                    val clean = e.name.replace('\\', '/').trimStart('/')
                    if (clean.isEmpty()) continue
                    val display = clean.trimEnd('/').substringAfterLast('/')
                    out.add(
                        LazyZipEntryInfo(
                            name = e.name,
                            displayName = display,
                            sizeBytes = e.size.coerceAtLeast(0L),
                            compressedSizeBytes = e.compressedSize.coerceAtLeast(0L),
                            isDirectory = e.isDirectory
                        )
                    )
                }
            }
            out.sortedWith(compareByDescending<LazyZipEntryInfo> { it.isDirectory }.thenBy { it.name.lowercase() })
        }
    }

    suspend fun extractSingleEntry(
        zipFile: File,
        entryName: String,
        targetCacheDir: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            targetCacheDir.mkdirs()
            val rootCanonical = targetCacheDir.canonicalPath
            val safeFileName = entryName.replace('\\', '/')
                .substringAfterLast('/')
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { "entry.bin" }
            val outFile = File(targetCacheDir, "${zipFile.nameWithoutExtension.take(18)}_${safeFileName}")
            if (!outFile.canonicalPath.startsWith(rootCanonical + File.separator)) {
                throw SecurityException("Invalid ZIP entry path")
            }

            ZipFile(zipFile).use { zf ->
                val entry = zf.getEntry(entryName)
                    ?: throw IllegalArgumentException("Entry tidak ditemukan di dalam ZIP: $entryName")
                zf.getInputStream(entry).use { input ->
                    FileOutputStream(outFile).use { fos ->
                        val buf = ByteArray(64 * 1024)
                        var n: Int
                        while (input.read(buf).also { n = it } != -1) {
                            fos.write(buf, 0, n)
                        }
                    }
                }
            }
            outFile
        }
    }
}
