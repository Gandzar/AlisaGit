package dev.bagja.alisagit.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TurboDownloadEngineTest {

    @Test
    fun computeByteRanges_splitsLargeFileEvenlyWithoutGapsOrOverlaps() {
        val total = 10L * 1024L * 1024L + 3L // 10 MB + 3 bytes
        val segments = TurboDownloadEngine.computeByteRanges(total, maxConnections = 6)

        assertEquals(6, segments.size)
        assertEquals(0L, segments.first().startInclusive)
        assertEquals(total - 1L, segments.last().endInclusive)
        assertEquals(total, segments.sumOf { it.length })

        for (i in 0 until segments.lastIndex) {
            assertEquals(segments[i].endInclusive + 1L, segments[i + 1].startInclusive)
        }
    }

    @Test
    fun computeByteRanges_smallFileUsesSingleStream() {
        val small = 500L * 1024L // 500 KB < 2 MB threshold
        val segments = TurboDownloadEngine.computeByteRanges(small, maxConnections = 6)

        assertEquals(1, segments.size)
        assertEquals(0L, segments.first().startInclusive)
        assertEquals(small - 1L, segments.first().endInclusive)
    }

    @Test
    fun computeByteRanges_emptyOrZeroReturnsEmpty() {
        assertTrue(TurboDownloadEngine.computeByteRanges(0L, 6).isEmpty())
        assertTrue(TurboDownloadEngine.computeByteRanges(-10L, 6).isEmpty())
    }

    @Test
    fun sanitizers_clampConnectionsAndSnapBufferKb() {
        assertEquals(1, TurboDownloadEngine.sanitizeConnections(0))
        assertEquals(6, TurboDownloadEngine.sanitizeConnections(6))
        assertEquals(8, TurboDownloadEngine.sanitizeConnections(32))

        assertEquals(64, TurboDownloadEngine.sanitizeBufferKb(16))
        assertEquals(128, TurboDownloadEngine.sanitizeBufferKb(100))
        assertEquals(256, TurboDownloadEngine.sanitizeBufferKb(256))
        assertEquals(512, TurboDownloadEngine.sanitizeBufferKb(1024))
    }

    @Test
    fun formatSpeed_formatsKbAndMbCleanly() {
        assertEquals("0 KB/s", TurboDownloadEngine.formatSpeed(0L))
        assertEquals("512 KB/s", TurboDownloadEngine.formatSpeed(512L * 1024L))
        assertEquals("2.5 MB/s", TurboDownloadEngine.formatSpeed((2.5 * 1024 * 1024).toLong()))
    }
}
