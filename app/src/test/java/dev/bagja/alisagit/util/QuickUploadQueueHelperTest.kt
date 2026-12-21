package dev.bagja.alisagit.util

import dev.bagja.alisagit.data.model.FileEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickUploadQueueHelperTest {

    private fun entry(path: String, content: String = "x", selected: Boolean = true): FileEntry =
        FileEntry(
            path = path,
            size = content.length.toLong(),
            contentBase64 = content,
            isSelected = selected
        )

    @Test
    fun mergeIncomingQuickUpload_keepsIsolatedAndDefaultsSelected() {
        val existingQuick = listOf(entry("shared/a.txt", "old-a", selected = false))
        val incoming = listOf(
            entry("shared/a.txt", "new-a", selected = false),
            entry("shared/b.txt", "b", selected = false)
        )

        val merged = QuickUploadQueueHelper.mergeIncomingQuickUpload(existingQuick, incoming)

        assertEquals(2, merged.size)
        assertTrue(merged.all { it.isSelected })
        assertEquals("new-a", merged.first { it.path == "shared/a.txt" }.contentBase64)
        assertEquals("b", merged.first { it.path == "shared/b.txt" }.contentBase64)
    }

    @Test
    fun mergeForPush_defaultUncheckedLegacy_includesOnlySelectedQuickUpload() {
        val quick = listOf(
            entry("quick/one.kt", "1", selected = true),
            entry("quick/skipped.kt", "2", selected = false)
        )
        val legacy = listOf(
            entry("project/old1.kt", "o1", selected = true),
            entry("project/old2.kt", "o2", selected = true)
        )

        val result = QuickUploadQueueHelper.mergeForPush(
            quickEntries = quick,
            legacyEntries = legacy,
            checkedLegacyPaths = emptySet()
        )

        assertEquals(listOf("quick/one.kt"), result.map { it.path })
    }

    @Test
    fun mergeForPush_checkedLegacySubset_mergesOnlyCheckedItems() {
        val quick = listOf(entry("quick/new.kt", "new", selected = true))
        val legacy = listOf(
            entry("project/keep.kt", "keep", selected = true),
            entry("project/include.kt", "inc", selected = false)
        )

        val result = QuickUploadQueueHelper.mergeForPush(
            quickEntries = quick,
            legacyEntries = legacy,
            checkedLegacyPaths = setOf("project/include.kt")
        )

        assertEquals(listOf("quick/new.kt", "project/include.kt"), result.map { it.path })
    }

    @Test
    fun mergeForPush_duplicatePath_prioritizesQuickUploadEntry() {
        val quick = listOf(entry("src/Main.kt", "quick-version", selected = true))
        val legacy = listOf(
            entry("src/Main.kt", "legacy-version", selected = true),
            entry("src/Keep.kt", "keep-version", selected = true)
        )

        val result = QuickUploadQueueHelper.mergeForPush(
            quickEntries = quick,
            legacyEntries = legacy,
            checkedLegacyPaths = setOf("src/Main.kt")
        )

        assertEquals(1, result.size)
        assertEquals("quick-version", result.first().contentBase64)
    }

    @Test
    fun filterRemainingLegacy_removesOnlyCheckedPathsAndKeepsUncheckedIntact() {
        val legacy = listOf(
            entry("project/keep1.kt", "k1"),
            entry("project/checked.kt", "c1"),
            entry("project/keep2.kt", "k2")
        )

        val remaining = QuickUploadQueueHelper.filterRemainingLegacy(
            legacyEntries = legacy,
            checkedLegacyPaths = setOf("project/checked.kt")
        )

        assertEquals(listOf("project/keep1.kt", "project/keep2.kt"), remaining.map { it.path })
    }

    @Test
    fun filterRemainingLegacy_emptyCheckedSet_preservesAllLegacyItems() {
        val legacy = listOf(entry("a.kt"), entry("b.kt"))

        val remaining = QuickUploadQueueHelper.filterRemainingLegacy(legacy, emptySet())

        assertEquals(legacy, remaining)
    }

    @Test
    fun summarizePushSelection_formatsExpectedLabels() {
        assertEquals(
            "2 file Quick Upload + 1 staging lama",
            QuickUploadQueueHelper.summarizePushSelection(2, 1)
        )
        assertEquals(
            "3 file Quick Upload",
            QuickUploadQueueHelper.summarizePushSelection(3, 0)
        )
        assertEquals(
            "1 file staging lama",
            QuickUploadQueueHelper.summarizePushSelection(0, 1)
        )
        assertEquals(
            "0 file dipilih",
            QuickUploadQueueHelper.summarizePushSelection(0, 0)
        )
    }
}
