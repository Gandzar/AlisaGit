package dev.bagja.alisagit.util

import dev.bagja.alisagit.data.model.FileEntry

data class TrailingNumberBadge(
    val number: Int,
    val rawDigits: String,
    val symbol: String,
    val isEmoji: Boolean
)

/**
 * Helpers for:
 * 1. Rotating/varied commit messages & "always use file name" commit generation.
 * 2. Detecting trailing numbers in filenames and mapping them to front badges/emoji.
 */
object CommitMessageAndBadgeHelper {

    private val generalCommitTemplates = listOf(
        "feat: perbarui modul & komponen ({count} file)",
        "chore: sinkronisasi proyek terbaru via AlisaGit ⚡",
        "refactor: rapikan struktur & optimalkan berkas ({count} file)",
        "fix: perbaikan minor & pembaruan sumber ({count} file)",
        "update: revisi berkas & konfigurasi terkini",
        "build: perbarui aset & paket aplikasi ({count} file)",
        "style: penyesuaian kode & tata letak ({count} file)",
        "perf: peningkatan performa & pembersihan berkas",
        "chore(sync): push batch {count} berkas ke repositori",
        "feat(release): kirim pembaruan terbaru via AlisaGit ✨",
        "docs: perbarui isi & catatan proyek ({count} file)",
        "ops: unggah pembaruan proyek otomatis"
    )

    private val singleFileVerbs = listOf(
        "update: ",
        "feat: tambah ",
        "chore: sinkronisasi ",
        "fix: perbarui ",
        "upload: kirim "
    )

    private val multiFileVerbs = listOf(
        "update: ",
        "feat: unggah ",
        "chore: sinkronisasi ",
        "push: kirim "
    )

    private val trailingDigitsRegex = Regex("(\\d+)\\s*\\)?$")

    private val digitKeycaps = arrayOf(
        "0️⃣", "1️⃣", "2️⃣", "3️⃣", "4️⃣",
        "5️⃣", "6️⃣", "7️⃣", "8️⃣", "9️⃣"
    )

    /**
     * Generates a fresh commit message that rotates across templates so commits
     * aren't stuck on the same message. When [alwaysUseFileName] is true and
     * [files] is non-empty, the generated message always includes the file name(s).
     */
    fun generateCommitMessage(
        files: List<FileEntry>,
        alwaysUseFileName: Boolean,
        stepIndex: Int,
        previousMessage: String? = null
    ): Pair<String, Int> {
        val count = files.size.coerceAtLeast(1)
        val safeIdx = if (stepIndex < 0) 0 else stepIndex

        if (alwaysUseFileName && files.isNotEmpty()) {
            val fileNames = files.map { it.path.substringAfterLast('/') }.filter { it.isNotBlank() }
            if (fileNames.isNotEmpty()) {
                val verbs = if (fileNames.size == 1) singleFileVerbs else multiFileVerbs
                var idx = safeIdx % verbs.size
                var candidate = formatFileNameCommit(verbs[idx], fileNames)
                if (previousMessage != null && candidate == previousMessage && verbs.size > 1) {
                    idx = (idx + 1) % verbs.size
                    candidate = formatFileNameCommit(verbs[idx], fileNames)
                }
                return candidate to ((idx + 1) % verbs.size)
            }
        }

        var idx = safeIdx % generalCommitTemplates.size
        var candidate = generalCommitTemplates[idx].replace("{count}", count.toString())
        if (previousMessage != null && candidate == previousMessage && generalCommitTemplates.size > 1) {
            idx = (idx + 1) % generalCommitTemplates.size
            candidate = generalCommitTemplates[idx].replace("{count}", count.toString())
        }
        return candidate to ((idx + 1) % generalCommitTemplates.size)
    }

    private fun formatFileNameCommit(verbPrefix: String, fileNames: List<String>): String {
        val summary = when (fileNames.size) {
            1 -> fileNames.first()
            2 -> "${fileNames[0]}, ${fileNames[1]}"
            else -> "${fileNames[0]}, ${fileNames[1]} (+${fileNames.size - 2} file)"
        }
        return "$verbPrefix$summary"
    }

    /**
     * Detects a trailing number at the end of the file's base name (ignoring extension),
     * e.g. `app_2.kt` -> 2️⃣, `backup (10).zip` -> 🔟, `foto-12.png` -> #12.
     */
    fun detectTrailingNumberBadge(fileNameOrPath: String): TrailingNumberBadge? {
        val baseName = fileNameOrPath.substringAfterLast('/').trim()
        if (baseName.isEmpty()) return null

        val lastDot = baseName.lastIndexOf('.')
        val stem = if (lastDot > 0) baseName.substring(0, lastDot) else baseName

        val match = trailingDigitsRegex.find(stem) ?: return null
        val rawDigits = match.groupValues[1]
        if (rawDigits.isEmpty()) return null

        // Ignore excessively long numeric strings (e.g. unix timestamps) to keep badges tidy
        if (rawDigits.length > 4) return null

        val num = rawDigits.toIntOrNull() ?: return null
        val (symbol, isEmoji) = when {
            num in 0..9 -> digitKeycaps[num] to true
            num == 10 -> "🔟" to true
            else -> "#$num" to false
        }

        return TrailingNumberBadge(
            number = num,
            rawDigits = rawDigits,
            symbol = symbol,
            isEmoji = isEmoji
        )
    }
}
