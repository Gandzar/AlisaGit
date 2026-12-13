package dev.bagja.alisagit

import dev.bagja.alisagit.util.IncomingShareHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class IncomingShareHelperTest {

    @Test
    fun `sanitizeFileName strips directory traversal and hidden prefixes safely`() {
        assertEquals("app-release.apk", IncomingShareHelper.sanitizeFileName("/storage/emulated/0/Download/app-release.apk", 1))
        assertEquals("archive.zip", IncomingShareHelper.sanitizeFileName("..\\..\\archive.zip", 2))
        assertEquals("shared_file_3.bin", IncomingShareHelper.sanitizeFileName("   ", 3))
        assertEquals("shared_file_4.bin", IncomingShareHelper.sanitizeFileName(null, 4))
    }

    @Test
    fun `makeUniqueTargetPath deduplicates repeated filenames with numbered suffixes`() {
        val used = mutableSetOf<String>()
        val first = IncomingShareHelper.makeUniqueTargetPath("build.apk", used)
        used.add(first)
        val second = IncomingShareHelper.makeUniqueTargetPath("build.apk", used)
        used.add(second)
        val third = IncomingShareHelper.makeUniqueTargetPath("build.apk", used)
        used.add(third)

        assertEquals("build.apk", first)
        assertEquals("build_2.apk", second)
        assertEquals("build_3.apk", third)
    }

    @Test
    fun `makeUniqueTargetPath handles extensionless filenames cleanly`() {
        val used = setOf("README", "README_2")
        assertEquals("README_3", IncomingShareHelper.makeUniqueTargetPath("README", used))
    }
}
