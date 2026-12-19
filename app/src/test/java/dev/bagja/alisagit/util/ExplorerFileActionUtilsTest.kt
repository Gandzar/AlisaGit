package dev.bagja.alisagit.util

import dev.bagja.alisagit.data.model.RepoContentItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExplorerFileActionUtilsTest {

    @Test
    fun buildDuplicateSuggestedName_handlesExtensionsDotfilesAndExtensionless() {
        assertEquals("config_copy.json", ExplorerFileActionUtils.buildDuplicateSuggestedName("config.json"))
        assertEquals("archive.tar_copy.gz", ExplorerFileActionUtils.buildDuplicateSuggestedName("archive.tar.gz"))
        assertEquals("Makefile_copy", ExplorerFileActionUtils.buildDuplicateSuggestedName("Makefile"))
        assertEquals(".gitignore_copy", ExplorerFileActionUtils.buildDuplicateSuggestedName(".gitignore"))
        assertEquals("file_copy", ExplorerFileActionUtils.buildDuplicateSuggestedName("   "))
    }

    @Test
    fun sanitizeRelativePath_normalizesSlashesSpacesAndTraversal() {
        assertEquals("src/ui/components", ExplorerFileActionUtils.sanitizeRelativePath(" /src // ui \\ components/ "))
        assertEquals("folder/x/x/x", ExplorerFileActionUtils.sanitizeRelativePath("folder///x/./x/../x/"))
        assertEquals("", ExplorerFileActionUtils.sanitizeRelativePath(" /// .. / . "))
    }

    @Test
    fun isValidSingleFileName_rejectsSeparatorsAndBlanks() {
        assertTrue(ExplorerFileActionUtils.isValidSingleFileName("README.md"))
        assertTrue(ExplorerFileActionUtils.isValidSingleFileName(".env.example"))
        assertFalse(ExplorerFileActionUtils.isValidSingleFileName(""))
        assertFalse(ExplorerFileActionUtils.isValidSingleFileName("src/file.kt"))
        assertFalse(ExplorerFileActionUtils.isValidSingleFileName("dir\\file.kt"))
        assertFalse(ExplorerFileActionUtils.isValidSingleFileName(".."))
    }

    @Test
    fun normalizeAndDeduplicateFolderPaths_supportsRootNestedAndDeduplication() {
        val fromRoot = ExplorerFileActionUtils.normalizeAndDeduplicateFolderPaths(
            basePath = "",
            rawInputs = listOf("docs", " src // ui / ", "DOCS", "   ", "folder/x/x/x")
        )
        assertEquals(listOf("docs", "src/ui", "folder/x/x/x"), fromRoot)

        val fromSubfolder = ExplorerFileActionUtils.normalizeAndDeduplicateFolderPaths(
            basePath = "app/src",
            rawInputs = listOf("/main/java/", "main/JAVA", "res/drawable")
        )
        assertEquals(listOf("app/src/main/java", "app/src/res/drawable"), fromSubfolder)
    }

    @Test
    fun detectUploadNameConflicts_matchesFilesCaseInsensitivelyAndIgnoresDirs() {
        val existing = listOf(
            RepoContentItem(name = "README.md", path = "README.md", sha = "sha1", size = 100, type = "file"),
            RepoContentItem(name = "assets", path = "assets", sha = "sha2", size = 0, type = "dir"),
            RepoContentItem(name = "app.kt", path = "app.kt", sha = "sha3", size = 250, type = "file")
        )

        val conflicts = ExplorerFileActionUtils.detectUploadNameConflicts(
            incomingNames = listOf("readme.md", "assets", "new.txt", "APP.KT", "readme.md"),
            existingFiles = existing
        )
        assertEquals(listOf("readme.md", "APP.KT"), conflicts)
        assertEquals("sha1", ExplorerFileActionUtils.findExistingFileSha("readme.md", existing))
        assertEquals(null, ExplorerFileActionUtils.findExistingFileSha("assets", existing))
    }
}
