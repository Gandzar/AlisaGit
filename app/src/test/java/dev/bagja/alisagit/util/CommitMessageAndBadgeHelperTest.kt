package dev.bagja.alisagit.util

import dev.bagja.alisagit.data.model.FileEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommitMessageAndBadgeHelperTest {

    private fun entry(path: String): FileEntry =
        FileEntry(path = path, size = 10L, contentBase64 = "x", isSelected = true)

    @Test
    fun generateCommitMessage_rotatesAcrossDifferentTemplates() {
        val (first, idx1) = CommitMessageAndBadgeHelper.generateCommitMessage(
            files = listOf(entry("src/Main.kt")),
            alwaysUseFileName = false,
            stepIndex = 0,
            previousMessage = null
        )
        val (second, _) = CommitMessageAndBadgeHelper.generateCommitMessage(
            files = listOf(entry("src/Main.kt")),
            alwaysUseFileName = false,
            stepIndex = idx1,
            previousMessage = first
        )
        assertNotEquals(first, second)
    }

    @Test
    fun generateCommitMessage_alwaysUseFileName_includesSingleAndMultipleNames() {
        val (single1, nextIdx) = CommitMessageAndBadgeHelper.generateCommitMessage(
            files = listOf(entry("app/alisa_2.kt")),
            alwaysUseFileName = true,
            stepIndex = 0
        )
        val (single2, _) = CommitMessageAndBadgeHelper.generateCommitMessage(
            files = listOf(entry("app/alisa_2.kt")),
            alwaysUseFileName = true,
            stepIndex = nextIdx,
            previousMessage = single1
        )
        assertTrue(single1.contains("alisa_2.kt"))
        assertTrue(single2.contains("alisa_2.kt"))
        assertNotEquals(single1, single2)
        assertFalse(single1.contains(": :"))

        val (multi, _) = CommitMessageAndBadgeHelper.generateCommitMessage(
            files = listOf(entry("a.kt"), entry("b.kt"), entry("c.kt")),
            alwaysUseFileName = true,
            stepIndex = 0
        )
        assertTrue(multi.contains("a.kt"))
        assertTrue(multi.contains("b.kt"))
        assertTrue(multi.contains("+1 file"))
    }

    @Test
    fun detectTrailingNumberBadge_mapsSingleDigitsTenAndMultiDigits() {
        val b2 = CommitMessageAndBadgeHelper.detectTrailingNumberBadge("folder/app_2.kt")
        assertNotNull(b2)
        assertEquals(2, b2?.number)
        assertEquals("2️⃣", b2?.symbol)
        assertTrue(b2?.isEmoji == true)

        val b3 = CommitMessageAndBadgeHelper.detectTrailingNumberBadge("backup (3).zip")
        assertEquals(3, b3?.number)
        assertEquals("3️⃣", b3?.symbol)

        val b02 = CommitMessageAndBadgeHelper.detectTrailingNumberBadge("foto_02.png")
        assertEquals(2, b02?.number)
        assertEquals("2️⃣", b02?.symbol)

        val b10 = CommitMessageAndBadgeHelper.detectTrailingNumberBadge("build-10.apk")
        assertEquals(10, b10?.number)
        assertEquals("🔟", b10?.symbol)
        assertTrue(b10?.isEmoji == true)

        val b14 = CommitMessageAndBadgeHelper.detectTrailingNumberBadge("modul14.kt")
        assertEquals(14, b14?.number)
        assertEquals("#14", b14?.symbol)
        assertFalse(b14?.isEmoji == true)

        val bDot = CommitMessageAndBadgeHelper.detectTrailingNumberBadge(".env2")
        assertEquals(2, bDot?.number)
        assertEquals("2️⃣", bDot?.symbol)
    }

    @Test
    fun detectTrailingNumberBadge_ignoresNoDigitsAndTimestamps() {
        assertNull(CommitMessageAndBadgeHelper.detectTrailingNumberBadge("README.md"))
        assertNull(CommitMessageAndBadgeHelper.detectTrailingNumberBadge("app_v2_final.kt"))
        assertNull(CommitMessageAndBadgeHelper.detectTrailingNumberBadge("log_1700000000.txt"))
        assertNull(CommitMessageAndBadgeHelper.detectTrailingNumberBadge(""))
    }
}
