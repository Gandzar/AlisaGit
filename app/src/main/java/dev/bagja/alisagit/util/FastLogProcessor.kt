package dev.bagja.alisagit.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogSeverity {
    ERROR,
    WARNING,
    STEP,
    SUCCESS,
    INFO
}

enum class LogTxtDownloadScope {
    ERROR_ONLY,
    FULL_LOG
}

data class IndexedLogLine(
    val lineNumber: Int,
    val rawText: String,
    val severity: LogSeverity
)

data class ErrorSummaryCluster(
    val id: Int,
    val lineNumber: Int,
    val headline: String
)

data class IndexedLogDocument(
    val totalLines: Int = 0,
    val errorCount: Int = 0,
    val warningCount: Int = 0,
    val allLines: List<IndexedLogLine> = emptyList(),
    val errorFocusLines: List<IndexedLogLine> = emptyList(),
    val errorClusters: List<ErrorSummaryCluster> = emptyList(),
    val isLargeLog: Boolean = false
)

object FastLogProcessor {

    private const val LARGE_LOG_LINE_THRESHOLD = 180
    private val INVALID_FILENAME_CHARS = Regex("[^a-zA-Z0-9._-]+")
    private val MULTI_DASH = Regex("-{2,}")

    fun classifySeverity(line: String): LogSeverity {
        if (line.isBlank()) return LogSeverity.INFO
        return when {
            isErrorLine(line) -> LogSeverity.ERROR
            isWarningLine(line) -> LogSeverity.WARNING
            line.contains("BUILD SUCCESSFUL", ignoreCase = true) ||
                line.contains("Succeeded", ignoreCase = true) -> LogSeverity.SUCCESS
            line.startsWith("##[group]") ||
                line.contains("> Task :", ignoreCase = false) ||
                line.startsWith("=== ") -> LogSeverity.STEP
            else -> LogSeverity.INFO
        }
    }

    fun isErrorLine(line: String): Boolean {
        return line.contains("FAILURE:", ignoreCase = true) ||
            line.contains("Execution failed", ignoreCase = true) ||
            line.contains("* What went wrong:", ignoreCase = true) ||
            line.contains("##[error]", ignoreCase = true) ||
            line.contains("FATAL EXCEPTION", ignoreCase = true) ||
            line.contains("BUILD FAILED", ignoreCase = true) ||
            line.contains("ERROR:", ignoreCase = true) ||
            line.contains("e: ", ignoreCase = false) ||
            line.contains("Exception", ignoreCase = false) ||
            line.contains("Caused by:", ignoreCase = true) ||
            line.contains("Process completed with exit code", ignoreCase = true)
    }

    fun isWarningLine(line: String): Boolean {
        return line.contains("w: ", ignoreCase = false) ||
            line.contains("WARNING:", ignoreCase = true) ||
            line.contains("##[warning]", ignoreCase = true) ||
            line.contains("deprecated", ignoreCase = true)
    }

    suspend fun parseAndIndex(
        rawLog: String,
        contextRadius: Int = 3
    ): IndexedLogDocument = withContext(Dispatchers.Default) {
        if (rawLog.isBlank()) {
            return@withContext IndexedLogDocument()
        }

        val allLines = ArrayList<IndexedLogLine>(256)
        val errorIndices = ArrayList<Int>()
        var errCount = 0
        var warnCount = 0

        var start = 0
        val len = rawLog.length
        var lineNum = 1
        while (start <= len) {
            val nl = rawLog.indexOf('\n', start)
            val end = if (nl == -1) len else nl
            var segment = rawLog.substring(start, end)
            if (segment.endsWith('\r')) {
                segment = segment.dropLast(1)
            }
            val sev = classifySeverity(segment)
            val idx = allLines.size
            allLines.add(IndexedLogLine(lineNumber = lineNum, rawText = segment, severity = sev))
            when (sev) {
                LogSeverity.ERROR -> {
                    errCount++
                    errorIndices.add(idx)
                }
                LogSeverity.WARNING -> warnCount++
                else -> Unit
            }
            lineNum++
            if (nl == -1) break
            start = nl + 1
        }

        val clusters = ArrayList<ErrorSummaryCluster>()
        var lastClusterEnd = -100
        errorIndices.forEachIndexed { cIdx, errIdx ->
            if (errIdx - lastClusterEnd > contextRadius + 1) {
                val lineObj = allLines[errIdx]
                clusters.add(
                    ErrorSummaryCluster(
                        id = cIdx + 1,
                        lineNumber = lineObj.lineNumber,
                        headline = lineObj.rawText.trim().take(200)
                    )
                )
            }
            lastClusterEnd = errIdx
        }

        val focusLines: List<IndexedLogLine> = if (errorIndices.isNotEmpty()) {
            val included = HashSet<Int>(errorIndices.size * (contextRadius * 2 + 1))
            val radius = contextRadius.coerceIn(0, 8)
            for (errIdx in errorIndices) {
                val from = (errIdx - radius).coerceAtLeast(0)
                val to = (errIdx + radius).coerceAtMost(allLines.lastIndex)
                for (i in from..to) {
                    included.add(i)
                }
            }
            allLines.filterIndexed { index, _ -> index in included }
        } else {
            // No explicit error keyword matched -> show compact tail so large logs still open instantaneously
            if (allLines.size > 120) allLines.takeLast(120) else allLines
        }

        IndexedLogDocument(
            totalLines = allLines.size,
            errorCount = errCount,
            warningCount = warnCount,
            allLines = allLines,
            errorFocusLines = focusLines,
            errorClusters = clusters,
            isLargeLog = allLines.size >= LARGE_LOG_LINE_THRESHOLD
        )
    }

    suspend fun filterLines(
        doc: IndexedLogDocument,
        errorOnlyFilter: Boolean,
        errorFocusSummaryMode: Boolean,
        searchQuery: String
    ): List<IndexedLogLine> = withContext(Dispatchers.Default) {
        val base = when {
            errorOnlyFilter -> doc.allLines.filter { it.severity == LogSeverity.ERROR }
            errorFocusSummaryMode -> doc.errorFocusLines
            else -> doc.allLines
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) base
        else base.filter { it.rawText.contains(q, ignoreCase = true) }
    }

    fun sanitizeSlug(raw: String?, maxLen: Int = 36): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return trimmed
            .replace('/', '-')
            .replace('\\', '-')
            .replace(INVALID_FILENAME_CHARS, "-")
            .replace(MULTI_DASH, "-")
            .trim('-', '.')
            .take(maxLen)
            .trim('-', '.')
    }

    fun buildAutoTxtFilename(
        repoFullName: String?,
        buildName: String?,
        runId: Long?,
        jobName: String?,
        includeRepo: Boolean,
        includeBuild: Boolean,
        scope: LogTxtDownloadScope
    ): String {
        val repoSlug = if (includeRepo) {
            val shortRepo = repoFullName?.substringAfterLast('/')?.ifBlank { repoFullName }
            sanitizeSlug(shortRepo, maxLen = 32)
        } else ""

        val buildRaw = listOfNotNull(
            buildName?.takeIf { it.isNotBlank() },
            jobName?.takeIf { it.isNotBlank() && !it.equals(buildName, ignoreCase = true) }
        ).joinToString("-")
        val buildSlug = if (includeBuild) sanitizeSlug(buildRaw, maxLen = 36) else ""

        val parts = mutableListOf<String>()
        if (repoSlug.isNotEmpty()) parts.add(repoSlug)
        if (buildSlug.isNotEmpty()) parts.add(buildSlug)
        if (parts.isEmpty()) parts.add("alisagit-log")
        if (runId != null && runId > 0L) parts.add("run$runId")
        parts.add(if (scope == LogTxtDownloadScope.ERROR_ONLY) "error" else "full")

        return parts.joinToString("_") + ".txt"
    }

    suspend fun buildExportTxtContent(
        doc: IndexedLogDocument,
        rawLog: String,
        repoFullName: String,
        buildName: String,
        runId: Long?,
        jobName: String?,
        scope: LogTxtDownloadScope
    ): String = withContext(Dispatchers.Default) {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val header = buildString {
            appendLine("=== ALISAGIT BUILD LOG EXPORT (${if (scope == LogTxtDownloadScope.ERROR_ONLY) "ERROR SAJA" else "FULL LOG"}) ===")
            if (repoFullName.isNotBlank()) appendLine("Repositori : $repoFullName")
            if (buildName.isNotBlank()) appendLine("Build      : $buildName")
            if (!jobName.isNullOrBlank()) appendLine("Job        : $jobName")
            if (runId != null && runId > 0L) appendLine("Run ID     : #$runId")
            appendLine("Total Baris: ${doc.totalLines} | Error Terdeteksi: ${doc.errorCount} | Warning: ${doc.warningCount}")
            appendLine("Diekspor   : ${sdf.format(Date())}")
            appendLine("========================================================================")
            appendLine()
        }

        if (scope == LogTxtDownloadScope.FULL_LOG) {
            return@withContext header + rawLog
        }

        val errorBody = if (doc.errorCount > 0) {
            doc.errorFocusLines.joinToString("\n") { line ->
                val tag = if (line.severity == LogSeverity.ERROR) "[ERR]" else "     "
                "L${line.lineNumber.toString().padStart(5, ' ')} $tag ${line.rawText}"
            }
        } else {
            val tail = doc.allLines.takeLast(80)
            if (tail.isEmpty()) {
                rawLog.ifBlank { "Tidak ada isi log." }
            } else {
                "Tidak ditemukan keyword error eksplisit. Menampilkan ${tail.size} baris terakhir:\n\n" +
                    tail.joinToString("\n") { line ->
                        "L${line.lineNumber.toString().padStart(5, ' ')}      ${line.rawText}"
                    }
            }
        }
        header + errorBody + "\n"
    }
}
