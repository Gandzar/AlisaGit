package dev.bagja.alisagit.util

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Smart temporary cache manager for AlisaGit previews (video, photo, lazy ZIP entries,
 * and >1 MB GitHub Raw downloads).
 *
 * - Persists while the user minimizes/switches apps (ON_STOP does NOT wipe).
 * - Cleared automatically ONLY when the user explicitly confirms Back Exit.
 * - Monitors total cache size against user-configurable threshold (default 100 MB).
 */
object SmartCacheManager {

    const val DEFAULT_CACHE_LIMIT_MB = 100
    const val LARGE_FILE_THRESHOLD_BYTES = 1L * 1024L * 1024L // 1 MB
    const val QUICK_PREVIEW_BYTES = 500L * 1024L // 500 KB

    private const val ROOT_CACHE_FOLDER = "alisagit_preview_temp_cache"

    private val rawClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .addNetworkInterceptor(BandwidthThrottleInterceptor())
            .addNetworkInterceptor { chain ->
                val req = chain.request()
                val host = req.url.host.lowercase(Locale.ROOT)
                val isGitHub = host == "github.com" ||
                    host.endsWith(".github.com") ||
                    host.endsWith(".githubusercontent.com")
                val cleaned = if (!isGitHub) {
                    req.newBuilder().removeHeader("Authorization").build()
                } else req
                chain.proceed(cleaned)
            }
            .build()
    }

    fun getRootDir(context: Context): File {
        return File(context.cacheDir, ROOT_CACHE_FOLDER).apply { mkdirs() }
    }

    fun getSubDir(context: Context, name: String): File {
        return File(getRootDir(context), name).apply { mkdirs() }
    }

    fun calculateFolderSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) total += f.length()
        }
        return total
    }

    fun getTotalCacheBytes(context: Context): Long {
        return calculateFolderSizeBytes(getRootDir(context))
    }

    fun exceedsThreshold(totalBytes: Long, limitMb: Int): Boolean {
        val safeMb = limitMb.coerceIn(10, 2048)
        return totalBytes > safeMb.toLong() * 1024L * 1024L
    }

    fun clearAllPreviewCache(context: Context): Long {
        val root = getRootDir(context)
        val freed = calculateFolderSizeBytes(root)
        runCatching { root.deleteRecursively() }
        runCatching { root.mkdirs() }
        return freed
    }

    /**
     * Fetches only the first [maxBytes] (default 500 KB) of a remote file for instant
     * large-file preview without stalling the UI or exhausting RAM.
     */
    suspend fun fetchQuickPreviewBytes(
        url: String,
        authHeader: String? = null,
        maxBytes: Long = QUICK_PREVIEW_BYTES
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val reqBuilder = Request.Builder()
                .url(url)
                .header("Range", "bytes=0-${maxBytes - 1}")
            if (!authHeader.isNullOrBlank()) {
                reqBuilder.header("Authorization", authHeader)
            }
            rawClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Gagal memuat pratinjau cepat (HTTP ${resp.code})")
                }
                val stream = resp.body?.byteStream() ?: throw IllegalStateException("Respons kosong")
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var remaining = maxBytes
                while (remaining > 0L) {
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val n = stream.read(buf, 0, toRead)
                    if (n == -1) break
                    out.write(buf, 0, n)
                    remaining -= n
                }
                out.toByteArray()
            }
        }
    }

    /**
     * Streams a full remote file (e.g., GitHub Raw `download_url`) straight to temporary
     * disk cache with progress callbacks (zero full-file RAM buffering).
     */
    suspend fun streamUrlToCacheFile(
        url: String,
        authHeader: String? = null,
        targetFile: File,
        expectedBytes: Long = 0L,
        onProgress: (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit = { _, _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            targetFile.parentFile?.mkdirs()
            val reqBuilder = Request.Builder().url(url)
            if (!authHeader.isNullOrBlank()) {
                reqBuilder.header("Authorization", authHeader)
            }
            rawClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Gagal mengunduh via Raw (HTTP ${resp.code})")
                }
                val body = resp.body ?: throw IllegalStateException("Body respons kosong")
                val total = body.contentLength().takeIf { it > 0L } ?: expectedBytes
                val buf = ByteArray(64 * 1024)
                var readTotal = 0L
                var lastEmit = 0L
                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { fos ->
                        var n: Int
                        while (input.read(buf).also { n = it } != -1) {
                            fos.write(buf, 0, n)
                            readTotal += n
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L) {
                                lastEmit = now
                                val pct = if (total > 0L) ((readTotal * 100L) / total).toInt().coerceIn(0, 99) else 50
                                onProgress(readTotal, total, pct)
                            }
                        }
                    }
                }
                onProgress(readTotal, total.coerceAtLeast(readTotal), 100)
            }
            targetFile
        }.onFailure {
            runCatching { if (targetFile.exists()) targetFile.delete() }
        }
    }
}
