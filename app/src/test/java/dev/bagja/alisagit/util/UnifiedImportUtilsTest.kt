package dev.bagja.alisagit.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedImportUtilsTest {

    @Test
    fun parseMultipleUrls_splitsDeduplicatesAndFiltersInvalid() {
        val raw = """
            https://example.com/a.png, https://example.com/b.zip
            not-a-url ftp://old.server/x
            https://example.com/a.png
            https://github.com/user/demo-repo
        """.trimIndent()
        assertEquals(
            listOf(
                "https://example.com/a.png",
                "https://example.com/b.zip",
                "https://github.com/user/demo-repo"
            ),
            UnifiedImportUtils.parseMultipleUrls(raw)
        )
    }

    @Test
    fun parseGitHubRepoUrl_handlesRootTreeBlobAndReserved() {
        val root = UnifiedImportUtils.parseGitHubRepoUrl("https://github.com/kruzen/AlisaGit.git")
        assertNotNull(root)
        assertEquals("kruzen", root!!.owner)
        assertEquals("AlisaGit", root.repo)
        assertNull(root.branch)
        assertFalse(root.isBlob)

        val tree = UnifiedImportUtils.parseGitHubRepoUrl("https://github.com/kruzen/AlisaGit/tree/dev/app/src")
        assertNotNull(tree)
        assertEquals("dev", tree!!.branch)
        assertEquals("app/src", tree.subPath)
        assertFalse(tree.isBlob)

        val blob = UnifiedImportUtils.parseGitHubRepoUrl("https://github.com/kruzen/AlisaGit/blob/main/README.md")
        assertNotNull(blob)
        assertTrue(blob!!.isBlob)
        assertEquals("https://raw.githubusercontent.com/kruzen/AlisaGit/main/README.md", UnifiedImportUtils.suggestRawUrl("https://github.com/kruzen/AlisaGit/blob/main/README.md"))

        assertNull(UnifiedImportUtils.parseGitHubRepoUrl("https://github.com/settings/tokens"))
    }

    @Test
    fun detectUrlKind_detectsMediaArchivesCodeDocsAndRepos() {
        assertEquals(DetectedUrlKind.MEDIA_IMAGE, UnifiedImportUtils.detectUrlKind("https://cdn.site.com/pic.webp"))
        assertEquals(DetectedUrlKind.MEDIA_VIDEO, UnifiedImportUtils.detectUrlKind("https://cdn.site.com/clip.mp4"))
        assertEquals(DetectedUrlKind.MEDIA_AUDIO, UnifiedImportUtils.detectUrlKind("https://cdn.site.com/sfx.mp3"))
        assertEquals(DetectedUrlKind.ARCHIVE, UnifiedImportUtils.detectUrlKind("https://site.com/project.zip"))
        assertEquals(DetectedUrlKind.ARCHIVE, UnifiedImportUtils.detectUrlKind("https://site.com/bundle.tar.gz"))
        assertEquals(DetectedUrlKind.RAW_CODE_OR_TEXT, UnifiedImportUtils.detectUrlKind("https://site.com/app.kt"))
        assertEquals(DetectedUrlKind.DOCUMENT_OR_BINARY, UnifiedImportUtils.detectUrlKind("https://site.com/app-release.apk"))
        assertEquals(DetectedUrlKind.GITHUB_REPO, UnifiedImportUtils.detectUrlKind("https://github.com/user/repo"))
    }

    @Test
    fun shouldSkipByCheckboxes_preservesAllOtherExtensions() {
        assertTrue(UnifiedImportUtils.shouldSkipByCheckboxes(".git/config", removeGit = true, skipNodeModules = false, skipMacOsx = false, skipDsStore = false))
        assertFalse(UnifiedImportUtils.shouldSkipByCheckboxes(".git/config", removeGit = false, skipNodeModules = false, skipMacOsx = false, skipDsStore = false))
        assertTrue(UnifiedImportUtils.shouldSkipByCheckboxes("web/node_modules/pkg/index.js", removeGit = true, skipNodeModules = true, skipMacOsx = false, skipDsStore = false))
        assertTrue(UnifiedImportUtils.shouldSkipByCheckboxes("__MACOSX/._file.png", removeGit = true, skipNodeModules = false, skipMacOsx = true, skipDsStore = false))
        assertTrue(UnifiedImportUtils.shouldSkipByCheckboxes("assets/.DS_Store", removeGit = true, skipNodeModules = false, skipMacOsx = false, skipDsStore = true))

        // Every other extension passes 100%
        assertFalse(UnifiedImportUtils.shouldSkipByCheckboxes("bin/app.apk", removeGit = true, skipNodeModules = true, skipMacOsx = true, skipDsStore = true))
        assertFalse(UnifiedImportUtils.shouldSkipByCheckboxes("models/weights.onnx", removeGit = true, skipNodeModules = true, skipMacOsx = true, skipDsStore = true))
        assertFalse(UnifiedImportUtils.shouldSkipByCheckboxes("src/.env.local", removeGit = true, skipNodeModules = true, skipMacOsx = true, skipDsStore = true))
    }

    @Test
    fun resolveConflictPath_supportsOverwriteRenameAndSkip() {
        val existing = setOf("src/app.kt", "src/app_1.kt")
        assertEquals("src/app.kt", UnifiedImportUtils.resolveConflictPath("src/app.kt", existing, ConflictResolutionMode.OVERWRITE))
        assertEquals("src/app_2.kt", UnifiedImportUtils.resolveConflictPath("src/app.kt", existing, ConflictResolutionMode.AUTO_RENAME))
        assertNull(UnifiedImportUtils.resolveConflictPath("src/app.kt", existing, ConflictResolutionMode.SKIP))
        assertEquals("src/new.kt", UnifiedImportUtils.resolveConflictPath("src/new.kt", existing, ConflictResolutionMode.AUTO_RENAME))
    }

    @Test
    fun applyFolderPrefix_and_templatesWorkCleanly() {
        assertEquals("assets/img/logo.png", UnifiedImportUtils.applyFolderPrefix("/assets//", "img/logo.png"))
        assertEquals("README.md", UnifiedImportUtils.applyFolderPrefix("", "README.md"))
        val (wfPath, wfContent) = UnifiedImportUtils.buildTemplateContent(ManualTemplateKind.WORKFLOW_YML, "MyApp", "dev")
        assertEquals(".github/workflows/build.yml", wfPath)
        assertTrue(wfContent.contains("dev"))
    }
}
