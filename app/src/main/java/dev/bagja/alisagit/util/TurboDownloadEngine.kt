package dev.bagja.alisagit.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class ByteRangeSegment(
    val index: Int,
    val startInclusive: Long,
    val endInclusive: Long
) {
    val length: Long get() = (endInclusive - startInclusive) + 1L
}

data class TurboDownloadConfig(
    val enableParallelStreaming: Boolean = true,
    val maxConnections: Int = 6,
    val bufferSizeKb: Int = 256
) {
    val safeConnections: Int get() = TurboDownloadEngine.sanitizeConnections(maxConnections)
    val safeBufferBytes: Int get() = TurboDownloadEngine.sanitizeBufferKb(bufferSizeKb) * 1024
}

/**
 * High-speed, zero-RAM-buffering streaming downloader.
 *
 * Android enforces a hard per-app Java heap limit, so instead of buffering files in RAM,
 * every byte is streamed straight to disk using large I/O buffers and (when supported by
 * the server) multi-connection HTTP Range parallel segments — similar to Chrome/IDM.
 */
object TurboDownloadEngine {

    const val MIN_PARALLEL_SIZE_BYTES = 2L * 1024L * 1024L // 2 MB threshold
    private const val PROGRESS_EMIT_INTERVAL_MS = 180L

    private val turboClient: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 12
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addNetworkInterceptor(BandwidthThrottleInterceptor())
            .addNetworkInterceptor { chain ->
                val req = chain.request()
                val host = req.url.host.lowercase(Locale.ROOT)
                val isGitHubDomain = host == "github.com" ||
                    host.endsWith(".github.com") ||
                    host.endsWith(".githubusercontent.com")
                val cleaned = if (!isGitHubDomain) {
                    req.newBuilder()
                        .removeHeader("Authorization")
                        .removeHeader("X-GitHub-Api-Version")
                        .build()
                } else {
                    req
                }
                chain.proceed(cleaned)
            }
            .build()
    }

    private val noRedirectClient: OkHttpClient by lazy {
        turboClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    fun sanitizeConnections(raw: Int): Int = raw.coerceIn(1, 8)

    fun sanitizeBufferKb(raw: Int): Int = when {
        raw <= 64 -> 64
        raw <= 128 -> 128
        raw <= 256 -> 256
        else -> 512
    }

    /**
     * Splits [totalSize] bytes evenly across up to [maxConnections] non-overlapping
     * inclusive HTTP Range segments.
     */
    fun computeByteRanges(
        totalSize: Long,
        maxConnections: Int,
        minParallelBytes: Long = MIN_PARALLEL_SIZE_BYTES
    ): List<ByteRangeSegment> {
        if (totalSize <= 0L) return emptyList()
        val conns = sanitizeConnections(maxConnections)
        if (conns <= 1 || totalSize < minParallelBytes) {
            return listOf(ByteRangeSegment(0, 0L, totalSize - 1L))
        }
        val effectiveConns = conns.toLong().coerceAtMost(totalSize)
        val baseChunk = totalSize / effectiveConns
        val remainder = totalSize % effectiveConns

        val result = ArrayList<ByteRangeSegment>(effectiveConns.toInt())
        var cursor = 0L
        for (i in 0 until effectiveConns.toInt()) {
            val extra = if (i < remainder) 1L else 0L
            val chunkLen = baseChunk + extra
            val end = cursor + chunkLen - 1L
            result.add(ByteRangeSegment(i, cursor, end))
            cursor = end + 1L
        }
        return result
    }

    fun formatSpeed(bytesPerSecond: Long): String {
        if (bytesPerSecond <= 0L) return "0 KB/s"
        val kb = bytesPerSecond / 1024.0
        return if (kb >= 1024.0) {
            String.format(Locale.US, "%.1f MB/s", kb / 1024.0)
        } else {
            String.format(Locale.US, "%.0f KB/s", kb)
        }
    }

    /**
     * Downloads a GitHub Actions Artifact ZIP directly to [destFile] with zero RAM buffering.
     * Automatically resolves the signed CDN redirect URL so parallel HTTP Range chunks never
     * hit GitHub API rate limits or leak Authorization headers.
     */
    suspend fun downloadGitHubArtifact(
        apiUrl: String,
        authHeader: String,
        destFile: File,
        expectedSizeBytes: Long,
        config: TurboDownloadConfig,
        onProgress: (downloadedBytes: Long, totalBytes: Long, bytesPerSec: Long, activeThreads: Int) -> Unit
    ): Result<Long> = withContext(Dispatchers.IO) {
        destFile.parentFile?.mkdirs()

        // Step 1: Resolve signed CDN URL cleanly (GitHub returns 302 to Azure/S3 signed URL)
        val resolvedUrl = resolveRedirectUrl(apiUrl, authHeader)
        val useDirectCdn = resolvedUrl != apiUrl

        if (config.enableParallelStreaming && config.safeConnections > 1) {
            val probe = probeRangeSupport(
                url = resolvedUrl,
                authHeader = if (useDirectCdn) null else authHeader
            )
            val totalSize = probe.contentLength.takeIf { it > 0L } ?: expectedSizeBytes
            if (probe.supportsRanges && totalSize >= MIN_PARALLEL_SIZE_BYTES) {
                val segments = computeByteRanges(totalSize, config.safeConnections)
                if (segments.size > 1) {
                    val parallelRes = runCatching {
                        downloadParallelSegments(
                            url = resolvedUrl,
                            authHeader = if (useDirectCdn) null else authHeader,
                            destFile = destFile,
                            totalSize = totalSize,
                            segments = segments,
                            bufferBytes = config.safeBufferBytes,
                            onProgress = onProgress
                        )
                    }
                    if (parallelRes.isSuccess) {
                        return@withContext Result.success(destFile.length())
                    }
                    // Fallback gracefully to single high-buffer stream if server rejected partial requests
                    runCatching { if (destFile.exists()) destFile.delete() }
                }
            }
        }

        // Single-stream high-buffer fallback (still direct-to-disk, zero RAM buffering!)
        downloadSingleStream(
            url = resolvedUrl,
            authHeader = if (useDirectCdn) null else authHeader,
            destFile = destFile,
            expectedSizeBytes = expectedSizeBytes,
            bufferBytes = config.safeBufferBytes,
            onProgress = onProgress
        )
    }

    private fun resolveRedirectUrl(apiUrl: String, authHeader: String): String {
        return runCatching {
            val req = Request.Builder()
                .url(apiUrl)
                .header("Authorization", authHeader)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .get()
                .build()
            noRedirectClient.newCall(req).execute().use { resp ->
                if (resp.code in 300..399) {
                    resp.header("Location")?.takeIf { it.isNotBlank() } ?: apiUrl
                } else {
                    apiUrl
                }
            }
        }.getOrDefault(apiUrl)
    }

    private data class RangeProbe(val supportsRanges: Boolean, val contentLength: Long)

    private fun probeRangeSupport(url: String, authHeader: String?): RangeProbe {
        return runCatching {
            val reqBuilder = Request.Builder()
                .url(url)
                .header("Range", "bytes=0-0")
            if (!authHeader.isNullOrBlank()) {
                reqBuilder.header("Authorization", authHeader)
            }
            turboClient.newCall(reqBuilder.build()).execute().use { resp ->
                val isPartial = resp.code == 206
                val contentRange = resp.header("Content-Range")
                val parsedTotal = contentRange
                    ?.substringAfterLast('/', "")
                    ?.trim()
                    ?.toLongOrNull()
                    ?: resp.header("Content-Length")?.toLongOrNull()
                    ?: -1L
                RangeProbe(
                    supportsRanges = isPartial && parsedTotal > 0L,
                    contentLength = parsedTotal
                )
            }
        }.getOrDefault(RangeProbe(false, -1L))
    }

    private suspend fun downloadParallelSegments(
        url: String,
        authHeader: String?,
        destFile: File,
        totalSize: Long,
        segments: List<ByteRangeSegment>,
        bufferBytes: Int,
        onProgress: (downloadedBytes: Long, totalBytes: Long, bytesPerSec: Long, activeThreads: Int) -> Unit
    ) = coroutineScope {
        // Pre-allocate destination file so every worker writes straight to its own offset on disk
        RandomAccessFile(destFile, "rw").use { raf ->
            raf.setLength(totalSize)
        }

        val downloaded = AtomicLong(0L)
        val lastEmitMs = AtomicLong(0L)
        val startMs = System.currentTimeMillis()
        val activeThreads = segments.size

        val jobs = segments.map { seg ->
            async(Dispatchers.IO) {
                var attempt = 0
                var lastErr: Exception? = null
                while (attempt < 2) {
                    try {
                        val reqBuilder = Request.Builder()
                            .url(url)
                            .header("Range", "bytes=${seg.startInclusive}-${seg.endInclusive}")
                        if (!authHeader.isNullOrBlank()) {
                            reqBuilder.header("Authorization", authHeader)
                        }
                        turboClient.newCall(reqBuilder.build()).execute().use { resp ->
                            if (resp.code != 206) {
                                throw IllegalStateException("Server returned HTTP ${resp.code} instead of 206")
                            }
                            val body = resp.body ?: throw IllegalStateException("Empty response body")
                            val buf = ByteArray(bufferBytes)
                            var writtenInSeg = 0L
                            RandomAccessFile(destFile, "rw").use { raf ->
                                raf.seek(seg.startInclusive)
                                body.byteStream().use { input ->
                                    var n: Int
                                    while (input.read(buf).also { n = it } != -1) {
                                        raf.write(buf, 0, n)
                                        writtenInSeg += n
                                        val totalRead = downloaded.addAndGet(n.toLong())
                                        val now = System.currentTimeMillis()
                                        val prev = lastEmitMs.get()
                                        if (now - prev >= PROGRESS_EMIT_INTERVAL_MS && lastEmitMs.compareAndSet(prev, now)) {
                                            val elapsedSec = ((now - startMs).coerceAtLeast(1L)) / 1000.0
                                            val speed = (totalRead / elapsedSec).toLong()
                                            onProgress(totalRead, totalSize, speed, activeThreads)
                                        }
                                    }
                                }
                            }
                            if (writtenInSeg != seg.length) {
                                throw IllegalStateException("Incomplete chunk ${seg.index}: $writtenInSeg/${seg.length}")
                            }
                        }
                        return@async
                    } catch (e: Exception) {
                        lastErr = e
                        attempt++
                    }
                }
                throw lastErr ?: IllegalStateException("Chunk ${seg.index} failed")
            }
        }

        jobs.awaitAll()
        val elapsedSec = ((System.currentTimeMillis() - startMs).coerceAtLeast(1L)) / 1000.0
        onProgress(totalSize, totalSize, (totalSize / elapsedSec).toLong(), activeThreads)
    }

    private fun downloadSingleStream(
        url: String,
        authHeader: String?,
        destFile: File,
        expectedSizeBytes: Long,
        bufferBytes: Int,
        onProgress: (downloadedBytes: Long, totalBytes: Long, bytesPerSec: Long, activeThreads: Int) -> Unit
    ): Result<Long> {
        return try {
            val reqBuilder = Request.Builder().url(url)
            if (!authHeader.isNullOrBlank()) {
                reqBuilder.header("Authorization", authHeader)
            }
            turboClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful || resp.body == null) {
                    return Result.failure(Exception("Gagal mengunduh artifak (HTTP ${resp.code})"))
                }
                val body = resp.body!!
                val totalLen = body.contentLength().takeIf { it > 0L } ?: expectedSizeBytes
                val buf = ByteArray(bufferBytes)
                var readTotal = 0L
                var lastEmit = 0L
                val startMs = System.currentTimeMillis()

                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        var n: Int
                        while (input.read(buf).also { n = it } != -1) {
                            output.write(buf, 0, n)
                            readTotal += n
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= PROGRESS_EMIT_INTERVAL_MS) {
                                lastEmit = now
                                val elapsedSec = ((now - startMs).coerceAtLeast(1L)) / 1000.0
                                onProgress(readTotal, totalLen, (readTotal / elapsedSec).toLong(), 1)
                            }
                        }
                    }
                }
                val elapsedSec = ((System.currentTimeMillis() - startMs).coerceAtLeast(1L)) / 1000.0
                onProgress(readTotal, totalLen.coerceAtLeast(readTotal), (readTotal / elapsedSec).toLong(), 1)
                Result.success(destFile.length())
            }
        } catch (e: Exception) {
            if (destFile.exists()) destFile.delete()
            Result.failure(e)
        }
    }
}
