package dev.bagja.alisagit

import dev.bagja.alisagit.data.model.GitHubRepo
import dev.bagja.alisagit.data.model.WorkflowRun
import dev.bagja.alisagit.util.DeltaMergeUtils
import dev.bagja.alisagit.util.FastLogProcessor
import dev.bagja.alisagit.util.LogTxtDownloadScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FastLogProcessorAndDeltaSyncTest {

    @Test
    fun parseAndIndexHandlesLargeLogWithFocusedErrorContext() = runBlocking {
        val sb = StringBuilder()
        repeat(5000) { i ->
            sb.append("INFO: Compiling module file_$i.kt\n")
        }
        sb.append("FAILURE: Build failed with an exception.\n")
        sb.append("* What went wrong:\n")
        sb.append("Execution failed for task ':app:compileDebugKotlin'.\n")
        sb.append("e: MainActivity.kt:42:10 Unresolved reference: foo\n")
        repeat(5000) { i ->
            sb.append("INFO: Cleanup step $i\n")
        }

        val raw = sb.toString()
        val doc = FastLogProcessor.parseAndIndex(raw)

        assertTrue(doc.isLargeLog)
        assertTrue(doc.totalLines >= 10004)
        assertEquals(4, doc.errorCount)
        assertTrue(doc.errorClusters.isNotEmpty())
        assertTrue(doc.errorFocusLines.size in 4..40)

        val errOnly = FastLogProcessor.filterLines(
            doc = doc,
            errorOnlyFilter = true,
            errorFocusSummaryMode = false,
            searchQuery = ""
        )
        assertEquals(4, errOnly.size)

        val searched = FastLogProcessor.filterLines(
            doc = doc,
            errorOnlyFilter = false,
            errorFocusSummaryMode = true,
            searchQuery = "MainActivity"
        )
        assertEquals(1, searched.size)
        assertTrue(searched.first().rawText.contains("MainActivity.kt:42:10"))
    }

    @Test
    fun buildAutoTxtFilenameSupportsRepoBuildMergedAndFallbackOptions() {
        val mergedErr = FastLogProcessor.buildAutoTxtFilename(
            repoFullName = "kruzen/AlisaGit App",
            buildName = "Android Release",
            runId = 88L,
            jobName = "assemble",
            includeRepo = true,
            includeBuild = true,
            scope = LogTxtDownloadScope.ERROR_ONLY
        )
        assertEquals("AlisaGit-App_Android-Release-assemble_run88_error.txt", mergedErr)

        val repoOnlyFull = FastLogProcessor.buildAutoTxtFilename(
            repoFullName = "kruzen/AlisaGit",
            buildName = "Android Release",
            runId = 88L,
            jobName = "assemble",
            includeRepo = true,
            includeBuild = false,
            scope = LogTxtDownloadScope.FULL_LOG
        )
        assertEquals("AlisaGit_run88_full.txt", repoOnlyFull)

        val buildOnlyErr = FastLogProcessor.buildAutoTxtFilename(
            repoFullName = "kruzen/AlisaGit",
            buildName = "CI Build",
            runId = 12L,
            jobName = null,
            includeRepo = false,
            includeBuild = true,
            scope = LogTxtDownloadScope.ERROR_ONLY
        )
        assertEquals("CI-Build_run12_error.txt", buildOnlyErr)

        val neitherFull = FastLogProcessor.buildAutoTxtFilename(
            repoFullName = "kruzen/AlisaGit",
            buildName = "CI Build",
            runId = null,
            jobName = null,
            includeRepo = false,
            includeBuild = false,
            scope = LogTxtDownloadScope.FULL_LOG
        )
        assertEquals("alisagit-log_full.txt", neitherFull)
    }

    @Test
    fun buildExportTxtContentGeneratesErrorOnlyAndFullLogSections() = runBlocking {
        val raw = "Step 1: Setup JDK\ne: Broken.kt:5:1 Syntax error\nStep 2: End"
        val doc = FastLogProcessor.parseAndIndex(raw)

        val errTxt = FastLogProcessor.buildExportTxtContent(
            doc = doc,
            rawLog = raw,
            repoFullName = "kruzen/alisagit",
            buildName = "Build APK",
            runId = 99L,
            jobName = "gradle",
            scope = LogTxtDownloadScope.ERROR_ONLY
        )
        assertTrue(errTxt.contains("ERROR SAJA"))
        assertTrue(errTxt.contains("e: Broken.kt:5:1 Syntax error"))
        assertTrue(errTxt.contains("Repositori : kruzen/alisagit"))

        val fullTxt = FastLogProcessor.buildExportTxtContent(
            doc = doc,
            rawLog = raw,
            repoFullName = "kruzen/alisagit",
            buildName = "Build APK",
            runId = 99L,
            jobName = "gradle",
            scope = LogTxtDownloadScope.FULL_LOG
        )
        assertTrue(fullTxt.contains("FULL LOG"))
        assertTrue(fullTxt.contains("Step 1: Setup JDK"))
        assertTrue(fullTxt.contains("Step 2: End"))
    }

    @Test
    fun deltaMergeUtilsComputesPerPageAndMergesWithoutDroppingOlderCache() {
        assertEquals(
            100,
            DeltaMergeUtils.computeEffectivePerPage(
                enableSmartIncremental = true,
                enablePercentLimit = false,
                refreshLoadPercent = 35,
                hasCachedItems = true,
                forceFull = false
            )
        )
        assertEquals(
            1,
            DeltaMergeUtils.computeEffectivePerPage(
                enableSmartIncremental = true,
                enablePercentLimit = true,
                refreshLoadPercent = 1,
                hasCachedItems = true,
                forceFull = false
            )
        )
        assertEquals(
            10,
            DeltaMergeUtils.computeEffectivePerPage(
                enableSmartIncremental = true,
                enablePercentLimit = true,
                refreshLoadPercent = 1,
                hasCachedItems = false,
                forceFull = false
            )
        )
        assertEquals(
            35,
            DeltaMergeUtils.computeEffectivePerPage(
                enableSmartIncremental = true,
                enablePercentLimit = true,
                refreshLoadPercent = 35,
                hasCachedItems = true,
                forceFull = false
            )
        )
        assertEquals(
            100,
            DeltaMergeUtils.computeEffectivePerPage(
                enableSmartIncremental = true,
                enablePercentLimit = true,
                refreshLoadPercent = 35,
                hasCachedItems = true,
                forceFull = true
            )
        )

        val cachedRepos = listOf(
            GitHubRepo(1L, "repo-a", "kruzen/repo-a", false, "main", "", null),
            GitHubRepo(2L, "repo-b", "kruzen/repo-b", false, "main", "", null)
        )
        val deltaRepos = listOf(
            GitHubRepo(3L, "repo-c", "kruzen/repo-c", false, "main", "", null),
            GitHubRepo(2L, "repo-b", "kruzen/repo-b", true, "main", "", "Updated desc")
        )

        val (mergedRepos, changedRepos) = DeltaMergeUtils.mergeRepositoriesDelta(
            existing = cachedRepos,
            incomingDelta = deltaRepos,
            isPartialFetch = true
        )
        assertEquals(3, mergedRepos.size)
        assertEquals(2, changedRepos)
        assertTrue(mergedRepos.any { it.id == 1L })
        assertTrue(mergedRepos.first { it.id == 2L }.isPrivate)
        assertFalse(mergedRepos.first { it.id == 1L }.isPrivate)

        val cachedRuns = listOf(
            WorkflowRun(
                id = 10L,
                name = "CI",
                headBranch = "main",
                status = "completed",
                conclusion = "success",
                htmlUrl = "https://ex/10",
                createdAt = "2026-01-01T00:00:00Z",
                updatedAt = "2026-01-01T00:01:00Z"
            ),
            WorkflowRun(
                id = 11L,
                name = "CI",
                headBranch = "main",
                status = "in_progress",
                conclusion = null,
                htmlUrl = "https://ex/11",
                createdAt = "2026-01-02T00:00:00Z",
                updatedAt = "2026-01-02T00:00:05Z"
            )
        )
        val deltaRuns = listOf(
            WorkflowRun(
                id = 11L,
                name = "CI",
                headBranch = "main",
                status = "completed",
                conclusion = "failure",
                htmlUrl = "https://ex/11",
                createdAt = "2026-01-02T00:00:00Z",
                updatedAt = "2026-01-02T00:02:00Z"
            )
        )
        val (mergedRuns, changedRuns) = DeltaMergeUtils.mergeWorkflowRunsDelta(
            existing = cachedRuns,
            incomingDelta = deltaRuns,
            isPartialFetch = true
        )
        assertEquals(2, mergedRuns.size)
        assertEquals(1, changedRuns)
        assertEquals("failure", mergedRuns.first { it.id == 11L }.conclusion)
    }
}
