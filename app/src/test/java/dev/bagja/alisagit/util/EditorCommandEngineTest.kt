package dev.bagja.alisagit.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorCommandEngineTest {

    @Test
    fun detectLineBreakAndStats() {
        assertEquals(LineBreakType.LF, EditorCommandEngine.detectLineBreak("a\nb\nc"))
        assertEquals(LineBreakType.CRLF, EditorCommandEngine.detectLineBreak("a\r\nb"))
        assertEquals(LineBreakType.MIXED, EditorCommandEngine.detectLineBreak("a\r\nb\nc"))
        val stats = EditorCommandEngine.computeStats("halo dunia\nbaris kedua")
        assertEquals(2, stats.lines)
        assertEquals(4, stats.words)
        assertTrue(stats.characters > 15)
    }

    @Test
    fun lineActionsCopyCutDeleteDuplicateCaseIndentComment() {
        val sample = "val a = 1\nval b = 2\nval c = 3"
        val copied = EditorCommandEngine.copyCurrentLine(sample, 12)
        assertEquals("val b = 2", copied.copiedText)

        val dup = EditorCommandEngine.duplicateCurrentLine(sample, 12)
        assertEquals("val a = 1\nval b = 2\nval b = 2\nval c = 3", dup.text)

        val cut = EditorCommandEngine.cutCurrentLine(sample, 12)
        assertEquals("val b = 2", cut.copiedText)
        assertEquals("val a = 1\nval c = 3", cut.text)

        val upper = EditorCommandEngine.transformCurrentLineCase(sample, 12, true)
        assertEquals("val a = 1\nVAL B = 2\nval c = 3", upper.text)

        val indented = EditorCommandEngine.indentCurrentLine(sample, 12)
        assertEquals("val a = 1\n    val b = 2\nval c = 3", indented.text)

        val outdented = EditorCommandEngine.outdentCurrentLine(indented.text, 16)
        assertEquals(sample, outdented.text)

        val commented = EditorCommandEngine.toggleCommentCurrentLine(sample, 12, "Main.kt")
        assertEquals("val a = 1\n// val b = 2\nval c = 3", commented.text)
        val uncommented = EditorCommandEngine.toggleCommentCurrentLine(commented.text, 14, "Main.kt")
        assertEquals(sample, uncommented.text)
    }

    @Test
    fun findFormatAndReplaceAll() {
        val text = "foo Bar foo\nFOO baz"
        val ciMatches = EditorCommandEngine.findMatches(text, "foo", matchCase = false, useRegex = false)
        assertEquals(3, ciMatches.size)
        assertEquals("(0)", EditorCommandEngine.formatMatchCounter(0, -1))
        assertEquals("(3)", EditorCommandEngine.formatMatchCounter(3, -1))
        assertEquals("(2/3)", EditorCommandEngine.formatMatchCounter(3, 1))

        val csMatches = EditorCommandEngine.findMatches(text, "foo", matchCase = true, useRegex = false)
        assertEquals(2, csMatches.size)

        val (replaced, count) = EditorCommandEngine.replaceAllMatches(text, "foo", "qux", matchCase = false, useRegex = false)
        assertEquals(3, count)
        assertEquals("qux Bar qux\nqux baz", replaced)
    }

    @Test
    fun reformatBraceCode() {
        val raw = "fun a() {\nval x=1\n}"
        val formatted = EditorCommandEngine.reformatCode(raw, "Demo.kt")
        assertEquals("fun a() {\n    val x=1\n}", formatted)
    }
}
