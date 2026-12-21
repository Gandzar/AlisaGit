package dev.bagja.alisagit.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SmartCacheAndPingGuardTest {

    @Test
    fun folderSizeAndThresholdDetection() {
        val tmpDir: File = Files.createTempDirectory("alisagit_cache_test").toFile()
        try {
            val f1 = File(tmpDir, "a.bin").apply { writeBytes(ByteArray(1024)) }
            val sub = File(tmpDir, "sub").apply { mkdirs() }
            val f2 = File(sub, "b.bin").apply { writeBytes(ByteArray(2048)) }
            assertTrue(f1.exists() && f2.exists())
            assertEquals(3072L, SmartCacheManager.calculateFolderSizeBytes(tmpDir))

            val limitMb = 100
            assertFalse(SmartCacheManager.exceedsThreshold(100L * 1024L * 1024L, limitMb))
            assertTrue(SmartCacheManager.exceedsThreshold(100L * 1024L * 1024L + 1L, limitMb))
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun tokenAutoPingCooldownEnforced() {
        TokenAutoPingGuard.resetForTest()
        assertTrue(TokenAutoPingGuard.shouldPing(nowMs = 1_000L))
        TokenAutoPingGuard.markPinged(1_000L)
        assertFalse(TokenAutoPingGuard.shouldPing(nowMs = 15_000L))
        assertFalse(TokenAutoPingGuard.shouldPing(nowMs = 30_999L))
        assertTrue(TokenAutoPingGuard.shouldPing(nowMs = 31_000L))
    }
}
