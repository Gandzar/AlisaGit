package dev.bagja.alisagit.util

import java.util.Locale

enum class LineBreakType(val label: String) {
    LF("LF (Unix)"),
    CRLF("CRLF (Windows)"),
    MIXED("Campuran (LF/CRLF)"),
    NONE("1 baris")
}

data class EditorFileStats(
    val lines: Int,
    val words: Int,
    val characters: Int
)

data class EditorSearchMatch(
    val start: Int,
    val endExclusive: Int,
    val lineIndex: Int
)

data class LineEditResult(
    val text: String,
    val cursorIndex: Int,
    val copiedText: String? = null
)

/**
 * Pure text manipulation, line actions, statistics, and Find & Replace engine
 * powering the MT Manager-style Fullscreen Code Editor.
 */
object EditorCommandEngine {

    val SYMBOL_BAR_ITEMS: List<String> = listOf(
        "->", "/", "+", "-", "*", "=", "<", ">", "\"", "'", ";", "(", ")", "[", "]", "{", "}", "Tab"
    )

    fun detectLineBreak(text: String): LineBreakType {
        val hasCrlf = text.contains("\r\n")
        val stripped = text.replace("\r\n", "")
        val hasLf = stripped.contains('\n')
        return when {
            hasCrlf && hasLf -> LineBreakType.MIXED
            hasCrlf -> LineBreakType.CRLF
            hasLf -> LineBreakType.LF
            else -> LineBreakType.NONE
        }
    }

    fun computeStats(text: String): EditorFileStats {
        if (text.isEmpty()) return EditorFileStats(lines = 0, words = 0, characters = 0)
        val normalized = text.replace("\r\n", "\n")
        val lines = normalized.count { it == '\n' } + 1
        val words = normalized.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
        return EditorFileStats(lines = lines, words = words, characters = text.length)
    }

    /** Returns (lineStartIndex, lineEndExclusiveWithoutNewline, lineIndex0Based). */
    fun resolveLineBounds(text: String, cursor: Int): Triple<Int, Int, Int> {
        val safeCursor = cursor.coerceIn(0, text.length)
        val start = text.lastIndexOf('\n', (safeCursor - 1).coerceAtLeast(0))
            .let { if (safeCursor == 0 || it == -1) 0 else it + 1 }
        val nextNewline = text.indexOf('\n', safeCursor)
        val end = if (nextNewline == -1) text.length else nextNewline
        val lineIndex = if (start == 0) 0 else text.substring(0, start).count { it == '\n' }
        return Triple(start, end, lineIndex)
    }

    fun lineStartForIndex(text: String, targetLine0Based: Int): Int {
        if (targetLine0Based <= 0 || text.isEmpty()) return 0
        var line = 0
        var i = 0
        while (i < text.length) {
            if (text[i] == '\n') {
                line++
                if (line == targetLine0Based) return (i + 1).coerceAtMost(text.length)
            }
            i++
        }
        return text.length
    }

    fun copyCurrentLine(text: String, cursor: Int): LineEditResult {
        val (start, end, _) = resolveLineBounds(text, cursor)
        return LineEditResult(text = text, cursorIndex = cursor, copiedText = text.substring(start, end))
    }

    fun cutCurrentLine(text: String, cursor: Int): LineEditResult {
        val (start, end, _) = resolveLineBounds(text, cursor)
        val lineContent = text.substring(start, end)
        val updated = deleteCurrentLine(text, cursor)
        return updated.copy(copiedText = lineContent)
    }

    fun deleteCurrentLine(text: String, cursor: Int): LineEditResult {
        if (text.isEmpty()) return LineEditResult("", 0)
        val (start, end, _) = resolveLineBounds(text, cursor)
        val removeFrom = if (end == text.length && start > 0) start - 1 else start
        val removeTo = if (end < text.length) end + 1 else end
        val next = text.removeRange(removeFrom, removeTo)
        return LineEditResult(next, removeFrom.coerceIn(0, next.length))
    }

    fun insertBlankLineBelow(text: String, cursor: Int): LineEditResult {
        val (_, end, _) = resolveLineBounds(text, cursor)
        val next = text.substring(0, end) + "\n" + text.substring(end)
        return LineEditResult(next, (end + 1).coerceAtMost(next.length))
    }

    fun duplicateCurrentLine(text: String, cursor: Int): LineEditResult {
        val (start, end, _) = resolveLineBounds(text, cursor)
        val line = text.substring(start, end)
        val insertion = "\n$line"
        val next = text.substring(0, end) + insertion + text.substring(end)
        return LineEditResult(next, (end + insertion.length).coerceAtMost(next.length))
    }

    fun replaceCurrentLine(text: String, cursor: Int, replacement: String): LineEditResult {
        val (start, end, _) = resolveLineBounds(text, cursor)
        val next = text.substring(0, start) + replacement + text.substring(end)
        return LineEditResult(next, (start + replacement.length).coerceAtMost(next.length))
    }

    fun transformCurrentLineCase(text: String, cursor: Int, toUpper: Boolean): LineEditResult {
        val (start, end, _) = resolveLineBounds(text, cursor)
        val line = text.substring(start, end)
        val converted = if (toUpper) line.uppercase(Locale.getDefault()) else line.lowercase(Locale.getDefault())
        val next = text.substring(0, start) + converted + text.substring(end)
        return LineEditResult(next, cursor.coerceIn(0, next.length))
    }

    fun indentCurrentLine(text: String, cursor: Int, spaces: String = "    "): LineEditResult {
        val (start, _, _) = resolveLineBounds(text, cursor)
        val next = text.substring(0, start) + spaces + text.substring(start)
        return LineEditResult(next, (cursor + spaces.length).coerceAtMost(next.length))
    }

    fun outdentCurrentLine(text: String, cursor: Int, maxSpaces: Int = 4): LineEditResult {
        val (start, end, _) = resolveLineBounds(text, cursor)
        val line = text.substring(start, end)
        val removeCount = when {
            line.startsWith("\t") -> 1
            else -> line.takeWhile { it == ' ' }.length.coerceAtMost(maxSpaces)
        }
        if (removeCount == 0) return LineEditResult(text, cursor)
        val next = text.removeRange(start, start + removeCount)
        return LineEditResult(next, (cursor - removeCount).coerceAtLeast(start).coerceAtMost(next.length))
    }

    fun commentPrefixForFile(fileNameOrPath: String): String {
        val ext = fileNameOrPath.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "py", "sh", "bash", "yml", "yaml", "toml", "rb", "ini", "conf", "properties", "env" -> "# "
            "sql", "lua" -> "-- "
            "html", "xml", "svg", "md" -> "<!-- "
            else -> "// "
        }
    }

    fun toggleCommentCurrentLine(text: String, cursor: Int, fileNameOrPath: String): LineEditResult {
        val (start, end, _) = resolveLineBounds(text, cursor)
        val line = text.substring(start, end)
        val leadingWs = line.takeWhile { it == ' ' || it == '\t' }
        val body = line.substring(leadingWs.length)
        val prefix = commentPrefixForFile(fileNameOrPath)
        val isHtml = prefix == "<!-- "

        val updatedBody = if (isHtml) {
            if (body.startsWith("<!-- ") && body.endsWith(" -->")) {
                body.removePrefix("<!-- ").removeSuffix(" -->")
            } else if (body.startsWith("<!--") && body.endsWith("-->")) {
                body.removePrefix("<!--").removeSuffix("-->").trim()
            } else {
                "<!-- $body -->"
            }
        } else {
            val trimmedPrefix = prefix.trimEnd()
            when {
                body.startsWith(prefix) -> body.removePrefix(prefix)
                body.startsWith(trimmedPrefix) -> body.removePrefix(trimmedPrefix).removePrefix(" ")
                else -> "$prefix$body"
            }
        }
        val nextLine = leadingWs + updatedBody
        val next = text.substring(0, start) + nextLine + text.substring(end)
        val nextCursor = (start + nextLine.length).coerceAtMost(next.length)
        return LineEditResult(next, nextCursor)
    }

    /** Lightweight deterministic indentation & trailing-whitespace reformatter. */
    fun reformatCode(text: String, fileNameOrPath: String): String {
        val ext = fileNameOrPath.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val braceLang = ext in setOf("kt", "kts", "java", "js", "jsx", "ts", "tsx", "json", "css", "scss", "c", "cpp", "cs", "go", "rs", "gradle")
        val lines = text.replace("\r\n", "\n").split('\n')
        if (!braceLang) {
            return lines.joinToString("\n") { it.trimEnd() }
        }
        var indent = 0
        val out = ArrayList<String>(lines.size)
        for (raw in lines) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                out.add("")
                continue
            }
            val startsWithClose = trimmed.startsWith('}') || trimmed.startsWith(']') || trimmed.startsWith(')')
            if (startsWithClose) indent = (indent - 1).coerceAtLeast(0)
            out.add("    ".repeat(indent) + trimmed)
            val opens = trimmed.count { it == '{' || it == '[' }
            val closes = trimmed.count { it == '}' || it == ']' }
            val delta = opens - closes + (if (startsWithClose) 1 else 0)
            indent = (indent + delta).coerceAtLeast(0)
        }
        return out.joinToString("\n")
    }

    fun findMatches(
        text: String,
        query: String,
        matchCase: Boolean = false,
        useRegex: Boolean = false
    ): List<EditorSearchMatch> {
        if (query.isEmpty() || text.isEmpty()) return emptyList()
        val lineStarts = buildList {
            add(0)
            for (i in text.indices) {
                if (text[i] == '\n') add(i + 1)
            }
        }
        fun lineOf(offset: Int): Int {
            var lo = 0
            var hi = lineStarts.lastIndex
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (lineStarts[mid] <= offset) lo = mid + 1 else hi = mid - 1
            }
            return hi.coerceAtLeast(0)
        }

        val matches = mutableListOf<EditorSearchMatch>()
        if (useRegex) {
            val regex = runCatching {
                val opts = if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE)
                Regex(query, opts)
            }.getOrNull() ?: return emptyList()
            for (m in regex.findAll(text)) {
                if (m.range.isEmpty()) continue
                matches.add(EditorSearchMatch(m.range.first, m.range.last + 1, lineOf(m.range.first)))
                if (matches.size >= 2000) break
            }
        } else {
            var idx = 0
            while (idx < text.length) {
                val found = text.indexOf(query, startIndex = idx, ignoreCase = !matchCase)
                if (found < 0) break
                matches.add(EditorSearchMatch(found, found + query.length, lineOf(found)))
                idx = found + query.length.coerceAtLeast(1)
                if (matches.size >= 2000) break
            }
        }
        return matches
    }

    /** Formats header match counter strictly as `(0)`, `(8)`, or `(2/8)`. */
    fun formatMatchCounter(totalMatches: Int, activeIndex0Based: Int): String {
        if (totalMatches <= 0) return "(0)"
        return if (activeIndex0Based in 0 until totalMatches) {
            "(${activeIndex0Based + 1}/$totalMatches)"
        } else {
            "($totalMatches)"
        }
    }

    fun replaceSingleMatch(text: String, match: EditorSearchMatch, replacement: String): String {
        if (match.start < 0 || match.endExclusive > text.length || match.start > match.endExclusive) return text
        return text.substring(0, match.start) + replacement + text.substring(match.endExclusive)
    }

    fun replaceAllMatches(
        text: String,
        query: String,
        replacement: String,
        matchCase: Boolean,
        useRegex: Boolean
    ): Pair<String, Int> {
        if (query.isEmpty() || text.isEmpty()) return text to 0
        val matches = findMatches(text, query, matchCase, useRegex)
        if (matches.isEmpty()) return text to 0
        val sb = StringBuilder(text.length)
        var cursor = 0
        for (m in matches) {
            sb.append(text, cursor, m.start)
            sb.append(replacement)
            cursor = m.endExclusive
        }
        sb.append(text, cursor, text.length)
        return sb.toString() to matches.size
    }
}
