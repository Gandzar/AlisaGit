package dev.bagja.alisagit.util

import java.net.URI

enum class DetectedUrlKind(val label: String) {
    MEDIA_IMAGE("Gambar"),
    MEDIA_VIDEO("Video"),
    MEDIA_AUDIO("Audio"),
    RAW_CODE_OR_TEXT("Kode / Teks"),
    DOCUMENT_OR_BINARY("Dokumen / Binary"),
    ARCHIVE("Arsip"),
    GITHUB_REPO("Repo GitHub")
}

enum class ConflictResolutionMode(val label: String) {
    OVERWRITE("Timpa"),
    AUTO_RENAME("Rename"),
    SKIP("Lewati")
}

enum class ManualTemplateKind(val defaultPath: String, val label: String) {
    README("README.md", "README.md"),
    GITIGNORE(".gitignore", ".gitignore"),
    INDEX_HTML("index.html", "index.html"),
    WORKFLOW_YML(".github/workflows/build.yml", "workflow.yml")
}

data class ParsedGitHubUrl(
    val owner: String,
    val repo: String,
    val branch: String? = null,
    val subPath: String = "",
    val isBlob: Boolean = false
)

object UnifiedImportUtils {

    private val IMAGE_EXTS = setOf("png", "jpg", "jpeg", "webp", "gif", "svg", "bmp", "ico", "avif", "heic")
    private val VIDEO_EXTS = setOf("mp4", "webm", "mov", "mkv", "avi", "m4v", "3gp")
    private val AUDIO_EXTS = setOf("mp3", "wav", "ogg", "m4a", "flac", "aac", "opus")
    private val ARCHIVE_EXTS = setOf("zip", "tar", "gz", "tgz", "bz2", "xz", "7z", "rar")
    private val TEXT_CODE_EXTS = setOf(
        "html", "htm", "xml", "json", "jsonl", "js", "mjs", "cjs", "ts", "tsx", "jsx",
        "kt", "kts", "java", "py", "md", "markdown", "txt", "csv", "tsv", "yml", "yaml",
        "toml", "ini", "cfg", "conf", "properties", "gradle", "css", "scss", "sass", "less",
        "sql", "sh", "bash", "zsh", "bat", "cmd", "ps1", "c", "h", "cpp", "hpp", "cc",
        "cs", "go", "rs", "php", "rb", "swift", "dart", "lua", "r", "vue", "svelte",
        "env", "gitignore", "gitattributes", "editorconfig", "dockerfile", "makefile", "svg"
    )
    private val DOC_BINARY_EXTS = setOf(
        "pdf", "apk", "aab", "jar", "war", "exe", "dmg", "wasm", "ttf", "otf", "woff", "woff2",
        "doc", "docx", "xls", "xlsx", "ppt", "pptx", "sqlite", "db", "bin"
    )

    private val GIT_SEGMENT_REGEX = Regex("(^|/)\\.git(/|$)", RegexOption.IGNORE_CASE)
    private val NODE_MODULES_REGEX = Regex("(^|/)node_modules(/|$)", RegexOption.IGNORE_CASE)
    private val MACOSX_REGEX = Regex("(^|/)__MACOSX(/|$)", RegexOption.IGNORE_CASE)

    const val LARGE_FILE_WARNING_BYTES = 25L * 1024L * 1024L // 25 MB

    fun parseMultipleUrls(rawInput: String): List<String> {
        if (rawInput.isBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        rawInput
            .split(Regex("[\\r\\n,;]+|\\s+"))
            .map { it.trim().trimEnd('.', ')', '>') }
            .filter { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
            .forEach { seen.add(it) }
        return seen.toList()
    }

    fun parseGitHubRepoUrl(rawUrl: String): ParsedGitHubUrl? {
        val clean = rawUrl.trim()
        val uri = runCatching { URI(clean) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
        if (host != "github.com") return null

        val segments = uri.path.orEmpty()
            .trim('/')
            .split('/')
            .filter { it.isNotBlank() }

        if (segments.size < 2) return null

        val owner = segments[0]
        val repo = segments[1].removeSuffix(".git")
        if (owner.isBlank() || repo.isBlank()) return null

        // Ignore non-repo top-level GitHub routes
        val reservedOwners = setOf("settings", "marketplace", "explore", "topics", "notifications", "features", "pricing", "orgs", "about")
        if (owner.lowercase() in reservedOwners) return null

        return when {
            segments.size == 2 -> ParsedGitHubUrl(owner = owner, repo = repo)
            segments.size >= 4 && segments[2].equals("tree", ignoreCase = true) -> {
                val branch = segments[3]
                val subPath = if (segments.size > 4) segments.drop(4).joinToString("/") else ""
                ParsedGitHubUrl(owner = owner, repo = repo, branch = branch, subPath = subPath, isBlob = false)
            }
            segments.size >= 4 && segments[2].equals("blob", ignoreCase = true) -> {
                val branch = segments[3]
                val subPath = if (segments.size > 4) segments.drop(4).joinToString("/") else ""
                ParsedGitHubUrl(owner = owner, repo = repo, branch = branch, subPath = subPath, isBlob = true)
            }
            else -> ParsedGitHubUrl(owner = owner, repo = repo)
        }
    }

    fun suggestRawUrl(rawUrl: String): String? {
        val clean = rawUrl.trim()
        val gh = parseGitHubRepoUrl(clean)
        if (gh != null && gh.isBlob && !gh.branch.isNullOrBlank() && gh.subPath.isNotBlank()) {
            return "https://raw.githubusercontent.com/${gh.owner}/${gh.repo}/${gh.branch}/${gh.subPath}"
        }
        if (clean.contains("github.com") && clean.contains("/blob/")) {
            return clean
                .replaceFirst("github.com", "raw.githubusercontent.com")
                .replaceFirst("/blob/", "/")
        }
        val driveRegex = Regex("https?://drive\\.google\\.com/file/d/([^/]+)")
        val driveMatch = driveRegex.find(clean)
        if (driveMatch != null) {
            val id = driveMatch.groupValues[1]
            return "https://drive.google.com/uc?export=download&id=$id"
        }
        return null
    }

    fun extractFileNameFromUrl(url: String, contentDisposition: String? = null): String {
        if (!contentDisposition.isNullOrBlank()) {
            val utf8Match = Regex("filename\\*=UTF-8''([^;\\r\\n]+)", RegexOption.IGNORE_CASE).find(contentDisposition)
            if (utf8Match != null) {
                val decoded = runCatching { java.net.URLDecoder.decode(utf8Match.groupValues[1].trim('"', ' '), "UTF-8") }.getOrNull()
                if (!decoded.isNullOrBlank()) return sanitizeExtractedName(decoded)
            }
            val normalMatch = Regex("filename=([^;\\r\\n]+)", RegexOption.IGNORE_CASE).find(contentDisposition)
            if (normalMatch != null) {
                val raw = normalMatch.groupValues[1].trim('"', '\'', ' ')
                if (raw.isNotBlank()) return sanitizeExtractedName(raw)
            }
        }

        val noQuery = url.trim().substringBefore('#').substringBefore('?')
        val tail = noQuery.substringAfterLast('/')
        if (tail.isNotBlank() && tail.contains('.')) {
            return sanitizeExtractedName(tail)
        }
        val gh = parseGitHubRepoUrl(url)
        if (gh != null) {
            return if (gh.subPath.isNotBlank()) sanitizeExtractedName(gh.subPath.substringAfterLast('/'))
            else "${gh.repo}.zip"
        }
        return if (tail.isNotBlank()) sanitizeExtractedName(tail) else "downloaded_file"
    }

    private fun sanitizeExtractedName(raw: String): String {
        return raw.replace('\\', '/')
            .substringAfterLast('/')
            .trim()
            .replace(Regex("[<>:\"|?*\\u0000-\\u001F]"), "_")
            .ifBlank { "downloaded_file" }
    }

    fun extensionOf(nameOrPath: String): String {
        val tail = nameOrPath.trim().substringBefore('#').substringBefore('?').substringAfterLast('/').substringAfterLast('\\')
        val lastDot = tail.lastIndexOf('.')
        if (lastDot <= 0 || lastDot == tail.lastIndex) return ""
        return tail.substring(lastDot + 1).lowercase()
    }

    fun detectUrlKind(
        url: String,
        contentType: String? = null,
        fileNameHint: String? = null
    ): DetectedUrlKind {
        val gh = parseGitHubRepoUrl(url)
        if (gh != null && !gh.isBlob) {
            return DetectedUrlKind.GITHUB_REPO
        }

        val lowerUrl = url.lowercase().substringBefore('#').substringBefore('?')
        if (lowerUrl.endsWith(".tar.gz") || lowerUrl.endsWith(".tar.bz2") || lowerUrl.endsWith(".tar.xz")) {
            return DetectedUrlKind.ARCHIVE
        }
        val candidateName = fileNameHint?.takeIf { it.isNotBlank() } ?: lowerUrl.substringAfterLast('/')
        val lowerName = candidateName.lowercase()
        if (lowerName.endsWith(".tar.gz") || lowerName.endsWith(".tar.bz2") || lowerName.endsWith(".tar.xz")) {
            return DetectedUrlKind.ARCHIVE
        }

        val ext = extensionOf(candidateName).ifEmpty { extensionOf(lowerUrl) }
        val mime = contentType?.lowercase()?.substringBefore(';')?.trim().orEmpty()

        return when {
            ext in ARCHIVE_EXTS || mime == "application/zip" || mime == "application/x-zip-compressed" ||
                mime == "application/gzip" || mime == "application/x-tar" || mime == "application/x-7z-compressed" ->
                DetectedUrlKind.ARCHIVE
            ext in IMAGE_EXTS || mime.startsWith("image/") -> DetectedUrlKind.MEDIA_IMAGE
            ext in VIDEO_EXTS || mime.startsWith("video/") -> DetectedUrlKind.MEDIA_VIDEO
            ext in AUDIO_EXTS || mime.startsWith("audio/") -> DetectedUrlKind.MEDIA_AUDIO
            ext in TEXT_CODE_EXTS || mime.startsWith("text/") || mime == "application/json" ||
                mime == "application/xml" || mime == "application/javascript" || mime == "application/yaml" ->
                DetectedUrlKind.RAW_CODE_OR_TEXT
            ext in DOC_BINARY_EXTS -> DetectedUrlKind.DOCUMENT_OR_BINARY
            else -> DetectedUrlKind.DOCUMENT_OR_BINARY
        }
    }

    fun isExtractableZip(fileName: String, mimeType: String? = null): Boolean {
        val lower = fileName.trim().lowercase()
        if (lower.endsWith(".zip")) return true
        val mime = mimeType?.lowercase()?.substringBefore(';')?.trim().orEmpty()
        return (mime == "application/zip" || mime == "application/x-zip-compressed") &&
            !lower.endsWith(".apk") && !lower.endsWith(".aab") && !lower.endsWith(".jar")
    }

    fun isEditableTextExtension(fileNameOrPath: String): Boolean {
        val lower = fileNameOrPath.trim().substringAfterLast('/').lowercase()
        if (lower == "dockerfile" || lower == "makefile" || lower == ".gitignore" || lower == ".env") return true
        val ext = extensionOf(lower)
        return ext in TEXT_CODE_EXTS && ext != "svg" // svg can be edited as text too, keep true
            || ext == "svg"
    }

    /**
     * Checks whether a relative path should be skipped based on explicit user checkboxes.
     * All other extensions are guaranteed to pass 100%.
     */
    fun shouldSkipByCheckboxes(
        path: String,
        removeGit: Boolean,
        skipNodeModules: Boolean,
        skipMacOsx: Boolean,
        skipDsStore: Boolean
    ): Boolean {
        val clean = ZipExtractor.cleanPath(path)
        if (clean.isBlank()) return true
        if (removeGit && GIT_SEGMENT_REGEX.containsMatchIn(clean)) return true
        if (skipNodeModules && NODE_MODULES_REGEX.containsMatchIn(clean)) return true
        if (skipMacOsx && MACOSX_REGEX.containsMatchIn(clean)) return true
        if (skipDsStore && clean.substringAfterLast('/').equals(".ds_store", ignoreCase = true)) return true
        return false
    }

    fun applyFolderPrefix(prefix: String, relativePath: String): String {
        val cleanPrefix = ExplorerFileActionUtils.sanitizeRelativePath(prefix)
        val cleanPath = ExplorerFileActionUtils.sanitizeRelativePath(relativePath)
        return when {
            cleanPrefix.isEmpty() -> cleanPath
            cleanPath.isEmpty() -> cleanPrefix
            else -> "$cleanPrefix/$cleanPath"
        }
    }

    fun resolveConflictPath(
        targetPath: String,
        existingPathsLower: Set<String>,
        mode: ConflictResolutionMode
    ): String? {
        val clean = ExplorerFileActionUtils.sanitizeRelativePath(targetPath)
        if (clean.isEmpty()) return null
        if (clean.lowercase() !in existingPathsLower) return clean

        return when (mode) {
            ConflictResolutionMode.OVERWRITE -> clean
            ConflictResolutionMode.SKIP -> null
            ConflictResolutionMode.AUTO_RENAME -> {
                val folder = clean.substringBeforeLast('/', "")
                val name = clean.substringAfterLast('/')
                val dotIdx = name.lastIndexOf('.')
                val base = if (dotIdx <= 0) name else name.substring(0, dotIdx)
                val ext = if (dotIdx <= 0) "" else name.substring(dotIdx)
                var counter = 1
                while (counter < 10_000) {
                    val candidateName = "${base}_${counter}$ext"
                    val candidate = ExplorerFileActionUtils.joinRepoPath(folder, candidateName)
                    if (candidate.lowercase() !in existingPathsLower) return candidate
                    counter++
                }
                ExplorerFileActionUtils.joinRepoPath(folder, "${base}_${System.currentTimeMillis()}$ext")
            }
        }
    }

    fun buildTemplateContent(
        kind: ManualTemplateKind,
        projectName: String,
        branchName: String
    ): Pair<String, String> {
        val safeName = projectName.trim().ifBlank { "alisagit-project" }
        val safeBranch = branchName.trim().ifBlank { "main" }
        return when (kind) {
            ManualTemplateKind.README -> kind.defaultPath to """
                # $safeName

                > Managed with AlisaGit ⚡

                ## Deskripsi
                Proyek ini diunggah secara atomic menggunakan AlisaGit · BY KRUZENLAB - GANDZAR DEVELOPER.

                ## Branch Aktif
                `$safeBranch`
            """.trimIndent() + "\n"

            ManualTemplateKind.GITIGNORE -> kind.defaultPath to """
                # Build & Dependencies
                node_modules/
                build/
                .gradle/
                dist/
                out/
                __pycache__/
                *.pyc

                # OS & IDE
                .DS_Store
                Thumbs.db
                .idea/
                *.iml
                .env
                .env.local
            """.trimIndent() + "\n"

            ManualTemplateKind.INDEX_HTML -> kind.defaultPath to """
                <!DOCTYPE html>
                <html lang="id">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>$safeName</title>
                </head>
                <body>
                  <main>
                    <h1>$safeName ⚡</h1>
                    <p>Dibuat melalui AlisaGit.</p>
                  </main>
                </body>
                </html>
            """.trimIndent() + "\n"

            ManualTemplateKind.WORKFLOW_YML -> kind.defaultPath to
                WorkflowTemplateGenerator.generateAndroidBuildWorkflow(safeBranch)
        }
    }

    fun extractCommonTopFolders(paths: List<String>): List<String> {
        val folders = LinkedHashSet<String>()
        paths.forEach { raw ->
            val clean = ExplorerFileActionUtils.sanitizeRelativePath(raw)
            val parts = clean.split('/')
            for (i in 1 until parts.size) {
                folders.add(parts.take(i).joinToString("/"))
            }
        }
        return folders.toList()
    }
}
