package dev.bagja.alisagit.util

import dev.bagja.alisagit.data.model.RepoContentItem

enum class UploadConflictDecision {
    OVERWRITE_EXISTING,
    SKIP_CONFLICTS
}

data class UploadBatchItem(
    val path: String,
    val displayName: String,
    val contentBase64: String,
    val sizeBytes: Long,
    val existingSha: String? = null
)

data class MultiFileUploadSummary(
    val createdCount: Int,
    val overwrittenCount: Int,
    val skippedCount: Int,
    val commitSha: String? = null
)

object ExplorerFileActionUtils {

    /**
     * Generates a safe suggested duplicate filename:
     * - "config.json" -> "config_copy.json"
     * - "archive.tar.gz" -> "archive.tar_copy.gz"
     * - "Makefile" -> "Makefile_copy"
     * - ".gitignore" -> ".gitignore_copy"
     */
    fun buildDuplicateSuggestedName(fileName: String): String {
        val clean = fileName.trim().substringAfterLast('/').substringAfterLast('\\')
        if (clean.isEmpty()) return "file_copy"

        val lastDot = clean.lastIndexOf('.')
        return if (lastDot <= 0 || lastDot == clean.lastIndex) {
            "${clean}_copy"
        } else {
            val base = clean.substring(0, lastDot)
            val ext = clean.substring(lastDot) // includes '.'
            "${base}_copy$ext"
        }
    }

    /**
     * Normalizes a relative repo path:
     * - Converts backslashes to forward slashes
     * - Trims outer and per-segment whitespace
     * - Removes empty segments / duplicate slashes
     * - Filters "." and ".." traversal segments
     */
    fun sanitizeRelativePath(raw: String): String {
        return raw
            .replace('\\', '/')
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .joinToString("/")
    }

    /**
     * Validates a single file name (must not contain path separators).
     */
    fun isValidSingleFileName(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed == "." || trimmed == "..") return false
        if (trimmed.contains('/') || trimmed.contains('\\')) return false
        return true
    }

    fun joinRepoPath(folderPath: String, fileName: String): String {
        val cleanFolder = sanitizeRelativePath(folderPath)
        val cleanFile = fileName.trim().replace('\\', '/').trim('/')
        return when {
            cleanFolder.isEmpty() -> cleanFile
            cleanFile.isEmpty() -> cleanFolder
            else -> "$cleanFolder/$cleanFile"
        }
    }

    /**
     * Normalizes and deduplicates multi-folder inputs relative to [basePath].
     * Supports single names ("docs") and nested subfolder paths ("folder/x/x/x").
     * Deduplication is case-insensitive while preserving the first encountered casing.
     */
    fun normalizeAndDeduplicateFolderPaths(
        basePath: String,
        rawInputs: List<String>
    ): List<String> {
        val cleanBase = sanitizeRelativePath(basePath)
        val seen = LinkedHashSet<String>()
        val result = ArrayList<String>()

        rawInputs.forEach { raw ->
            val rel = sanitizeRelativePath(raw)
            if (rel.isNotEmpty()) {
                val full = if (cleanBase.isEmpty()) rel else "$cleanBase/$rel"
                val key = full.lowercase()
                if (seen.add(key)) {
                    result.add(full)
                }
            }
        }
        return result
    }

    /**
     * Detects incoming file names that already exist as files in [existingFiles]
     * (case-insensitive comparison, ignoring directories).
     */
    fun detectUploadNameConflicts(
        incomingNames: List<String>,
        existingFiles: List<RepoContentItem>
    ): List<String> {
        val existingSet = existingFiles
            .asSequence()
            .filter { !it.type.equals("dir", ignoreCase = true) }
            .map { it.name.trim().lowercase() }
            .toSet()

        val conflicts = ArrayList<String>()
        val seen = HashSet<String>()
        incomingNames.forEach { name ->
            val clean = name.trim()
            val key = clean.lowercase()
            if (clean.isNotEmpty() && key in existingSet && seen.add(key)) {
                conflicts.add(clean)
            }
        }
        return conflicts
    }

    /**
     * Finds the existing SHA for a file name inside [existingFiles], if present.
     */
    fun findExistingFileSha(
        fileName: String,
        existingFiles: List<RepoContentItem>
    ): String? {
        val key = fileName.trim().lowercase()
        return existingFiles.firstOrNull {
            !it.type.equals("dir", ignoreCase = true) && it.name.trim().lowercase() == key
        }?.sha
    }
}
