package dev.bagja.alisagit.util

import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource
import okio.ForwardingSink
import okio.ForwardingSource
import okio.Sink
import okio.Source
import okio.buffer
import java.io.IOException
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Shared real-time bandwidth limiter with completely independent token buckets
 * for Download and Upload traffic.
 *
 * Units: kilobits per second (kbps), where 0 means Unlimited (no throttling).
 * Range when limited: 10 kbps (~1.25 KB/s) up to 100,000 kbps (100 Mbps).
 */
object BandwidthLimiter {

    const val MIN_LIMIT_KBPS = 10
    const val MAX_FINITE_LIMIT_KBPS = 100_000 // 100 Mbps
    const val UNLIMITED_KBPS = 0

    private const val SLIDER_UNLIMITED_THRESHOLD = 0.97f
    private const val SLIDER_FINITE_MAX = 0.96f
    private const val MAX_CHUNK_BYTES = 16 * 1024

    val PRESET_KBPS_STEPS: List<Int> = listOf(10, 128, 512, 2_000, 10_000, UNLIMITED_KBPS)

    private val downloadEnabled = AtomicBoolean(false)
    private val downloadLimitKbps = AtomicInteger(UNLIMITED_KBPS)
    private val uploadEnabled = AtomicBoolean(false)
    private val uploadLimitKbps = AtomicInteger(UNLIMITED_KBPS)

    private val downloadLock = Any()
    private var downloadNextAvailableNs = 0L

    private val uploadLock = Any()
    private var uploadNextAvailableNs = 0L

    private val downloadBytesWindow = AtomicLong(0L)
    private val uploadBytesWindow = AtomicLong(0L)
    private val windowStartMs = AtomicLong(System.currentTimeMillis())

    fun updateDownloadLimit(enabled: Boolean, kbps: Int) {
        downloadEnabled.set(enabled)
        downloadLimitKbps.set(normalizeLimitKbps(kbps))
        if (!enabled || kbps <= 0) {
            synchronized(downloadLock) { downloadNextAvailableNs = 0L }
        }
    }

    fun updateUploadLimit(enabled: Boolean, kbps: Int) {
        uploadEnabled.set(enabled)
        uploadLimitKbps.set(normalizeLimitKbps(kbps))
        if (!enabled || kbps <= 0) {
            synchronized(uploadLock) { uploadNextAvailableNs = 0L }
        }
    }

    fun normalizeLimitKbps(rawKbps: Int): Int {
        return when {
            rawKbps <= 0 -> UNLIMITED_KBPS
            rawKbps < MIN_LIMIT_KBPS -> MIN_LIMIT_KBPS
            rawKbps > MAX_FINITE_LIMIT_KBPS -> MAX_FINITE_LIMIT_KBPS
            else -> rawKbps
        }
    }

    fun activeDownloadLimitKbps(): Int {
        return if (downloadEnabled.get()) downloadLimitKbps.get() else UNLIMITED_KBPS
    }

    fun activeUploadLimitKbps(): Int {
        return if (uploadEnabled.get()) uploadLimitKbps.get() else UNLIMITED_KBPS
    }

    /**
     * Converts kbps (10..100000 or 0 for Unlimited) into bytes/sec.
     * 1 kbps = 1,000 bits/sec = 125 bytes/sec.
     */
    fun kbpsToBytesPerSecond(kbps: Int): Long {
        if (kbps <= 0) return 0L
        return (kbps.toLong() * 125L).coerceAtLeast(1_250L)
    }

    /**
     * Maps normalized slider position [0f..1f] to kbps (0 = Unlimited at right edge).
     * Uses a logarithmic curve so low speeds (10..512 kbps) are easy to dial in precisely.
     */
    fun sliderToKbps(fraction: Float): Int {
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped >= SLIDER_UNLIMITED_THRESHOLD) return UNLIMITED_KBPS
        val norm = (clamped / SLIDER_FINITE_MAX).coerceIn(0f, 1f).toDouble()
        val raw = MIN_LIMIT_KBPS * (MAX_FINITE_LIMIT_KBPS.toDouble() / MIN_LIMIT_KBPS.toDouble()).pow(norm)
        val rounded = when {
            raw < 100.0 -> raw.roundToInt()
            raw < 1_000.0 -> ((raw / 10.0).roundToInt() * 10)
            raw < 10_000.0 -> ((raw / 100.0).roundToInt() * 100)
            else -> ((raw / 1_000.0).roundToInt() * 1_000)
        }
        return rounded.coerceIn(MIN_LIMIT_KBPS, MAX_FINITE_LIMIT_KBPS)
    }

    /**
     * Inverse of [sliderToKbps].
     */
    fun kbpsToSlider(kbps: Int): Float {
        val normalized = normalizeLimitKbps(kbps)
        if (normalized == UNLIMITED_KBPS) return 1f
        val ratio = normalized.toDouble() / MIN_LIMIT_KBPS.toDouble()
        val totalRatio = MAX_FINITE_LIMIT_KBPS.toDouble() / MIN_LIMIT_KBPS.toDouble()
        val norm = (ln(ratio) / ln(totalRatio)).coerceIn(0.0, 1.0)
        return (norm * SLIDER_FINITE_MAX).toFloat().coerceIn(0f, SLIDER_FINITE_MAX)
    }

    /**
     * Formats kbps into a crisp dual-unit label showing kbps/Mbps and approximate KB/s or MB/s.
     */
    fun formatBandwidthLabel(kbps: Int, includeByteEquivalent: Boolean = true): String {
        val normalized = normalizeLimitKbps(kbps)
        if (normalized == UNLIMITED_KBPS) {
            return if (includeByteEquivalent) "Unlimited (Tanpa Batas)" else "Unlimited"
        }
        val mainUnit = if (normalized >= 1_000) {
            val mbps = normalized / 1_000.0
            if (mbps % 1.0 == 0.0) {
                "${mbps.roundToInt()} Mbps"
            } else {
                String.format(Locale.US, "%.1f Mbps", mbps)
            }
        } else {
            "$normalized kbps"
        }
        if (!includeByteEquivalent) return mainUnit

        val kbPerSec = normalized / 8.0
        val bytePart = if (kbPerSec >= 1_000.0) {
            String.format(Locale.US, "~%.2f MB/s", kbPerSec / 1_024.0)
        } else if (kbPerSec >= 100.0) {
            String.format(Locale.US, "~%.0f KB/s", kbPerSec)
        } else {
            String.format(Locale.US, "~%.2f KB/s", kbPerSec)
        }
        return "$mainUnit ($bytePart)"
    }

    fun acquireDownloadQuota(bytes: Long) {
        downloadBytesWindow.addAndGet(bytes)
        val bps = kbpsToBytesPerSecond(activeDownloadLimitKbps())
        if (bps <= 0L || bytes <= 0L) return
        paceWithLock(isDownload = true, bytes = bytes, bytesPerSec = bps)
    }

    fun acquireUploadQuota(bytes: Long) {
        uploadBytesWindow.addAndGet(bytes)
        val bps = kbpsToBytesPerSecond(activeUploadLimitKbps())
        if (bps <= 0L || bytes <= 0L) return
        paceWithLock(isDownload = false, bytes = bytes, bytesPerSec = bps)
    }

    private fun paceWithLock(isDownload: Boolean, bytes: Long, bytesPerSec: Long) {
        val lock = if (isDownload) downloadLock else uploadLock
        val durationNs = ((bytes.toDouble() / bytesPerSec.toDouble()) * 1_000_000_000.0).toLong()
            .coerceAtLeast(1_000L)
        var sleepNs: Long
        synchronized(lock) {
            val nowNs = System.nanoTime()
            val currentNext = if (isDownload) downloadNextAvailableNs else uploadNextAvailableNs
            val scheduledStart = maxOf(nowNs, currentNext)
            val newNext = scheduledStart + durationNs
            if (isDownload) {
                downloadNextAvailableNs = newNext
            } else {
                uploadNextAvailableNs = newNext
            }
            sleepNs = scheduledStart - nowNs
        }
        // Sleep outside lock in responsive slices so cancellation/changes apply quickly
        while (sleepNs > 0L) {
            val sliceNs = sleepNs.coerceAtMost(50_000_000L)
            val ms = sliceNs / 1_000_000L
            val ns = (sliceNs % 1_000_000L).toInt()
            try {
                Thread.sleep(ms, ns)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            }
            sleepNs -= sliceNs
            val latestBps = if (isDownload) {
                kbpsToBytesPerSecond(activeDownloadLimitKbps())
            } else {
                kbpsToBytesPerSecond(activeUploadLimitKbps())
            }
            if (latestBps <= 0L) return
        }
    }

    fun readAndResetRatesKbps(): Pair<Int, Int> {
        val now = System.currentTimeMillis()
        val start = windowStartMs.getAndSet(now)
        val elapsedMs = (now - start).coerceAtLeast(200L)
        val dlBytes = downloadBytesWindow.getAndSet(0L)
        val ulBytes = uploadBytesWindow.getAndSet(0L)
        val dlKbps = ((dlBytes * 8.0) / elapsedMs.toDouble()).roundToInt()
        val ulKbps = ((ulBytes * 8.0) / elapsedMs.toDouble()).roundToInt()
        return dlKbps to ulKbps
    }

    fun maxReadChunkBytes(isDownload: Boolean): Long {
        val bps = if (isDownload) {
            kbpsToBytesPerSecond(activeDownloadLimitKbps())
        } else {
            kbpsToBytesPerSecond(activeUploadLimitKbps())
        }
        if (bps <= 0L) return MAX_CHUNK_BYTES.toLong()
        // For slow limits (e.g. 10 kbps = 1250 B/s), read smaller chunks so progress stays smooth
        return (bps / 4L).coerceIn(512L, MAX_CHUNK_BYTES.toLong())
    }
}

/**
 * OkHttp Interceptor that enforces independent Upload (request body) and Download (response body)
 * bandwidth ceilings configured in [BandwidthLimiter].
 */
class BandwidthThrottleInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val originalBody = originalRequest.body
        val throttledRequest = if (originalBody != null && BandwidthLimiter.activeUploadLimitKbps() > 0) {
            originalRequest.newBuilder()
                .method(originalRequest.method, ThrottledRequestBody(originalBody))
                .build()
        } else {
            originalRequest
        }

        val response = chain.proceed(throttledRequest)
        val responseBody = response.body ?: return response
        return if (BandwidthLimiter.activeDownloadLimitKbps() > 0) {
            response.newBuilder()
                .body(ThrottledResponseBody(responseBody))
                .build()
        } else {
            response
        }
    }

    private class ThrottledRequestBody(private val delegate: RequestBody) : RequestBody() {
        override fun contentType(): MediaType? = delegate.contentType()
        override fun contentLength(): Long = try {
            delegate.contentLength()
        } catch (_: IOException) {
            -1L
        }

        override fun writeTo(sink: BufferedSink) {
            val countingSink = object : ForwardingSink(sink) {
                override fun write(source: Buffer, byteCount: Long) {
                    var remaining = byteCount
                    while (remaining > 0L) {
                        val step = minOf(remaining, BandwidthLimiter.maxReadChunkBytes(isDownload = false))
                        super.write(source, step)
                        BandwidthLimiter.acquireUploadQuota(step)
                        remaining -= step
                    }
                }
            }
            val buffered = countingSink.buffer()
            delegate.writeTo(buffered)
            buffered.flush()
        }
    }

    private class ThrottledResponseBody(private val delegate: ResponseBody) : ResponseBody() {
        private var cachedSource: BufferedSource? = null

        override fun contentType(): MediaType? = delegate.contentType()
        override fun contentLength(): Long = delegate.contentLength()

        override fun source(): BufferedSource {
            return cachedSource ?: wrap(delegate.source()).buffer().also { cachedSource = it }
        }

        private fun wrap(source: Source): Source {
            return object : ForwardingSource(source) {
                override fun read(sink: Buffer, byteCount: Long): Long {
                    val limitedCount = minOf(byteCount, BandwidthLimiter.maxReadChunkBytes(isDownload = true))
                    val bytesRead = super.read(sink, limitedCount)
                    if (bytesRead > 0L) {
                        BandwidthLimiter.acquireDownloadQuota(bytesRead)
                    }
                    return bytesRead
                }
            }
        }
    }
}
