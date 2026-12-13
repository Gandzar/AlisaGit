package dev.bagja.alisagit

import dev.bagja.alisagit.data.model.FileEntry
import dev.bagja.alisagit.util.StagingOperationsHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StagingOperationsTest {

    private fun entry(path: String, size: Long = 128L): FileEntry {
        return FileEntry(
            path = path,
            size = size,
            isSelected = true,
            rawRelativePath = path
        )
    }

    @Test
    fun wrapRootLooseFilesIntoFolder_wrapsOnlyLooseRootFilesAndKeepsExistingFolders() {
        val initial = listOf(
            entry("README.md"),
            entry("build.gradle.kts"),
            entry("src/Main.kt"),
            entry("docs/guide.md")
        )
        val result = StagingOperationsHelper.wrapRootLooseFilesIntoFolder(
            entries = initial,
            modifiedPaths = setOf("README.md"),
            assignedPartByPath = mapOf("README.md" to 2, "src/Main.kt" to 1),
            rawFolderName = "my-bundle"
        )

        val paths = result.entries.map { it.path }.toSet()
        assertEquals(2, result.movedCount)
        assertEquals("my-bundle", result.destinationFolder)
        assertTrue(paths.contains("my-bundle/README.md"))
        assertTrue(paths.contains("my-bundle/build.gradle.kts"))
        assertTrue(paths.contains("src/Main.kt"))
        assertTrue(paths.contains("docs/guide.md"))
        assertFalse(paths.contains("README.md"))
        assertFalse(paths.contains("build.gradle.kts"))
        assertEquals(2, result.assignedPartByPath["my-bundle/README.md"])
        assertEquals(1, result.assignedPartByPath["src/Main.kt"])
        assertTrue(result.modifiedPaths.contains("my-bundle/README.md"))
    }

    @Test
    fun wrapRootLooseFilesIntoFolder_resolvesCollisionSafely() {
        val initial = listOf(
            entry("config.json"),
            entry("bundle/config.json")
        )
        val result = StagingOperationsHelper.wrapRootLooseFilesIntoFolder(
            entries = initial,
            modifiedPaths = emptySet(),
            assignedPartByPath = emptyMap(),
            rawFolderName = "/bundle/"
        )

        val paths = result.entries.map { it.path }.toSet()
        assertTrue(paths.contains("bundle/config.json"))
        assertTrue(paths.contains("bundle/config_2.json"))
    }

    @Test
    fun renameStagedFolder_movesAllNestedEntriesAndPreservesSplitParts() {
        val initial = listOf(
            entry("old/a.txt"),
            entry("old/sub/b.txt"),
            entry("other/c.txt")
        )
        val result = StagingOperationsHelper.renameStagedFolder(
            entries = initial,
            modifiedPaths = emptySet(),
            assignedPartByPath = mapOf("old/sub/b.txt" to 3),
            oldFolderPath = "old",
            rawNewFolderName = "renamed"
        )

        val paths = result.entries.map { it.path }.toSet()
        assertEquals(2, result.movedCount)
        assertTrue(paths.contains("renamed/a.txt"))
        assertTrue(paths.contains("renamed/sub/b.txt"))
        assertTrue(paths.contains("other/c.txt"))
        assertFalse(paths.contains("old/a.txt"))
        assertEquals(3, result.assignedPartByPath["renamed/sub/b.txt"])
    }

    @Test
    fun copyOrMoveStagedFolder_copiesWithoutDeletingSourceAndMovesWithCleanup() {
        val initial = listOf(
            entry("app/Main.kt"),
            entry("app/res/strings.xml")
        )
        val copied = StagingOperationsHelper.copyOrMoveStagedFolder(
            entries = initial,
            modifiedPaths = emptySet(),
            assignedPartByPath = emptyMap(),
            sourceFolderPath = "app",
            destParentFolder = "backup",
            isCopy = true,
            workspaceDir = null
        )
        val copiedPaths = copied.entries.map { it.path }.toSet()
        assertTrue(copiedPaths.contains("app/Main.kt"))
        assertTrue(copiedPaths.contains("backup/app/Main.kt"))
        assertTrue(copiedPaths.contains("backup/app/res/strings.xml"))

        val moved = StagingOperationsHelper.copyOrMoveStagedFolder(
            entries = initial,
            modifiedPaths = emptySet(),
            assignedPartByPath = emptyMap(),
            sourceFolderPath = "app",
            destParentFolder = "packages",
            isCopy = false,
            workspaceDir = null
        )
        val movedPaths = moved.entries.map { it.path }.toSet()
        assertFalse(movedPaths.contains("app/Main.kt"))
        assertTrue(movedPaths.contains("packages/app/Main.kt"))
        assertTrue(movedPaths.contains("packages/app/res/strings.xml"))
    }

    @Test
    fun isZipArchive_identifiesZipCorrectlyWhileExcludingApk() {
        assertTrue(StagingOperationsHelper.isZipArchive("project.zip", null))
        assertTrue(StagingOperationsHelper.isZipArchive("archive.ZIP", "application/octet-stream"))
        assertTrue(StagingOperationsHelper.isZipArchive("download", "application/zip"))
        assertFalse(StagingOperationsHelper.isZipArchive("app-release.apk", "application/zip"))
        assertFalse(StagingOperationsHelper.isZipArchive("library.jar", "application/zip"))
        assertFalse(StagingOperationsHelper.isZipArchive("README.md", "text/markdown"))
    }
}
