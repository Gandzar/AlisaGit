package dev.bagja.alisagit.util

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class LazyZipPreviewHelperTest {

    @Test
    fun listLazilyAndExtractOnlyRequestedEntry() = runBlocking {
        val tempDir = Files.createTempDirectory("alisagit_lazy_zip_test").toFile()
        val cacheDir = File(tempDir, "extract_cache")
        val zipFile = File(tempDir, "sample.zip")
        try {
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                zos.putNextEntry(ZipEntry("docs/readme.txt"))
                zos.write("Halo dari ZIP".toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("media/other.txt"))
                zos.write("Jangan diekstrak".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            val entries = LazyZipPreviewHelper.listEntries(zipFile).getOrThrow()
            assertEquals(2, entries.size)
            assertFalse("Cache harus tetap kosong sebelum entry dipilih", cacheDir.exists())

            val extracted = LazyZipPreviewHelper.extractSingleEntry(
                zipFile = zipFile,
                entryName = "docs/readme.txt",
                targetCacheDir = cacheDir
            ).getOrThrow()

            assertTrue(extracted.exists())
            assertEquals("Halo dari ZIP", extracted.readText(Charsets.UTF_8))
            assertEquals(1, cacheDir.listFiles()?.size ?: 0)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
