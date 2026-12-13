package dev.bagja.alisagit.util

import dev.bagja.alisagit.data.model.FileEntry
import java.io.File
import java.util.UUID

data class StagingTransformResult(
    val entries: List<FileEntry>,
    val modifiedPaths: Set<String>,
    val assignedPartByPath: Map<String, Int>,
    val movedCount: Int = 0,
    val destinationFolder: String = ""
)

object StagingOperationsHelper {

    fun cleanRelativePath(raw: String): String {
        return raw.replace("\\", "/")
            .trim()
            .trim('/')
            .split('/')
            .filter { it.isNotBlank() && it != "." && it != ".." }
            .joinToString("/")
    }

    fun sanitizeFolderName(rawFolderName: String): String {
        return cleanRelativePath(rawFolderName)
    }

    fun isLooseRootFile(path: String): Boolean {
        val clean = cleanRelativePath(path)
        return clean.isNotEmpty() && !clean.contains('/')
    }

    fun countRootLooseFiles(entries: List<FileEntry>): Int {
        return entries.count { isLooseRootFile(it.path) }
    }

    fun isZipArchive(fileName: String, mimeType: String? = null): Boolean {
        val lower = fileName.trim().lowercase()
        if (lower.endsWith(".zip")) return true
        val mime = mimeType?.trim()?.lowercase().orEmpty()
        return (mime == "application/zip" || mime == "application/x-zip-compressed" || mime == "application/x-zip") &&
            !lower.endsWith(".apk") && !lower.endsWith(".jar") && !lower.endsWith(".aab")
    }

    /**
     * Membungkus hanya file lepas di direktori root (!path.contains('/')) ke dalam folder baru [rawFolderName].
     * Folder lain yang sudah ada di root tetap dipertahankan utuh di posisinya.
     */
    fun wrapRootLooseFilesIntoFolder(
        entries: List<FileEntry>,
        modifiedPaths: Set<String>,
        assignedPartByPath: Map<String, Int>,
        rawFolderName: String
    ): StagingTransformResult {
        val targetFolder = sanitizeFolderName(rawFolderName)
        require(targetFolder.isNotBlank()) { "Nama folder baru tidak boleh kosong." }

        val rootLoose = entries.filter { isLooseRootFile(it.path) }
        require(rootLoose.isNotEmpty()) { "Tidak ada file lepas di direktori root untuk dibungkus." }

        val nextMap = linkedMapOf<String, FileEntry>()
        val nextModified = modifiedPaths.toMutableSet()
        val nextPartMap = assignedPartByPath.toMutableMap()
        var moved = 0

        // First preserve all existing nested/folder entries cleanly
        entries.forEach { entry ->
            val clean = cleanRelativePath(entry.path)
            if (clean.contains('/')) {
                nextMap[clean] = if (entry.path == clean) entry else entry.copy(path = clean, rawRelativePath = clean)
            }
        }

        // Now move each loose root file into targetFolder/<filename>
        rootLoose.forEach { entry ->
            val cleanOld = cleanRelativePath(entry.path)
            val candidateNew = "$targetFolder/$cleanOld"
            val finalPath = if (!nextMap.containsKey(candidateNew)) {
                candidateNew
            } else {
                makeUniqueRelativePath(candidateNew, nextMap.keys)
            }
            val updatedEntry = entry.copy(
                path = finalPath,
                rawRelativePath = finalPath
            )
            nextMap[finalPath] = updatedEntry

            if (nextModified.remove(entry.path) || nextModified.remove(cleanOld)) {
                nextModified.add(finalPath)
            } else {
                nextModified.add(finalPath)
            }

            val assignedPart = nextPartMap.remove(entry.path) ?: nextPartMap.remove(cleanOld)
            if (assignedPart != null) {
                nextPartMap[finalPath] = assignedPart
            }
            moved++
        }

        return StagingTransformResult(
            entries = nextMap.values.toList(),
            modifiedPaths = nextModified,
            assignedPartByPath = nextPartMap,
            movedCount = moved,
            destinationFolder = targetFolder
        )
    }

    fun renameStagedFolder(
        entries: List<FileEntry>,
        modifiedPaths: Set<String>,
        assignedPartByPath: Map<String, Int>,
        oldFolderPath: String,
        rawNewFolderName: String
    ): StagingTransformResult {
        val cleanOldFolder = sanitizeFolderName(oldFolderPath)
        val cleanNewName = sanitizeFolderName(rawNewFolderName)
        require(cleanOldFolder.isNotBlank()) { "Folder asal tidak valid." }
        require(cleanNewName.isNotBlank()) { "Nama folder baru tidak boleh kosong." }

        val targetFolder = if (cleanNewName.contains('/')) {
            cleanNewName
        } else {
            val parent = if (cleanOldFolder.contains('/')) cleanOldFolder.substringBeforeLast('/') + "/" else ""
            "$parent$cleanNewName"
        }
        val oldPrefix = "$cleanOldFolder/"

        val nextMap = linkedMapOf<String, FileEntry>()
        val nextModified = modifiedPaths.toMutableSet()
        val nextPartMap = assignedPartByPath.toMutableMap()
        var moved = 0

        entries.forEach { entry ->
            val clean = cleanRelativePath(entry.path)
            if (!clean.startsWith(oldPrefix) && clean != cleanOldFolder) {
                nextMap[clean] = entry
            }
        }

        entries.forEach { entry ->
            val clean = cleanRelativePath(entry.path)
            if (clean.startsWith(oldPrefix)) {
                val remainder = clean.removePrefix(oldPrefix)
                val destPath = "$targetFolder/$remainder"
                val finalPath = if (nextMap.containsKey(destPath)) makeUniqueRelativePath(destPath, nextMap.keys) else destPath
                nextMap[finalPath] = entry.copy(path = finalPath, rawRelativePath = finalPath)

                nextModified.remove(entry.path)
                nextModified.remove(clean)
                nextModified.add(finalPath)

                val part = nextPartMap.remove(entry.path) ?: nextPartMap.remove(clean)
                if (part != null) nextPartMap[finalPath] = part
                moved++
            }
        }

        require(moved > 0) { "Folder '$cleanOldFolder' tidak ditemukan di staging." }

        return StagingTransformResult(
            entries = nextMap.values.toList(),
            modifiedPaths = nextModified,
            assignedPartByPath = nextPartMap,
            movedCount = moved,
            destinationFolder = targetFolder
        )
    }

    fun copyOrMoveStagedFolder(
        entries: List<FileEntry>,
        modifiedPaths: Set<String>,
        assignedPartByPath: Map<String, Int>,
        sourceFolderPath: String,
        destParentFolder: String,
        isCopy: Boolean,
        workspaceDir: File?
    ): StagingTransformResult {
        val cleanSource = sanitizeFolderName(sourceFolderPath)
        require(cleanSource.isNotBlank()) { "Folder asal tidak valid." }
        val cleanDestParent = sanitizeFolderName(destParentFolder)
        val folderLeaf = cleanSource.substringAfterLast('/')
        val targetFolder = if (cleanDestParent.isBlank()) folderLeaf else "$cleanDestParent/$folderLeaf"
        val oldPrefix = "$cleanSource/"

        require(!targetFolder.startsWith(oldPrefix) && targetFolder != cleanSource) {
            "Tidak dapat memindahkan/menyalin folder ke dalam dirinya sendiri."
        }

        val nextMap = linkedMapOf<String, FileEntry>()
        val nextModified = modifiedPaths.toMutableSet()
        val nextPartMap = assignedPartByPath.toMutableMap()
        var touched = 0

        entries.forEach { entry ->
            val clean = cleanRelativePath(entry.path)
            if (isCopy || (!clean.startsWith(oldPrefix) && clean != cleanSource)) {
                nextMap[clean] = entry
            }
        }

        entries.forEach { entry ->
            val clean = cleanRelativePath(entry.path)
            if (clean.startsWith(oldPrefix)) {
                val remainder = clean.removePrefix(oldPrefix)
                val destPath = "$targetFolder/$remainder"
                val newLocalPath = if (isCopy && !entry.localStagingPath.isNullOrBlank() && workspaceDir != null) {
                    val srcFile = File(entry.localStagingPath)
                    if (srcFile.exists()) {
                        workspaceDir.mkdirs()
                        val copyFile = File(workspaceDir, "${UUID.randomUUID()}_${remainder.substringAfterLast('/')}")
                        runCatching { srcFile.copyTo(copyFile, overwrite = true) }
                        copyFile.absolutePath
                    } else entry.localStagingPath
                } else entry.localStagingPath

                val updated = entry.copy(
                    path = destPath,
                    rawRelativePath = destPath,
                    localStagingPath = newLocalPath
                )
                nextMap[destPath] = updated
                if (!isCopy) {
                    nextModified.remove(entry.path)
                    nextModified.remove(clean)
                    val part = nextPartMap.remove(entry.path) ?: nextPartMap.remove(clean)
                    if (part != null) nextPartMap[destPath] = part
                } else {
                    val part = nextPartMap[entry.path] ?: nextPartMap[clean]
                    if (part != null) nextPartMap[destPath] = part
                }
                nextModified.add(destPath)
                touched++
            }
        }

        return StagingTransformResult(
            entries = nextMap.values.toList(),
            modifiedPaths = nextModified,
            assignedPartByPath = nextPartMap,
            movedCount = touched,
            destinationFolder = targetFolder
        )
    }

    fun makeUniqueRelativePath(desiredPath: String, existingPaths: Set<String>): String {
        val clean = cleanRelativePath(desiredPath).ifBlank { "file.bin" }
        if (!existingPaths.contains(clean)) return clean
        val parent = if (clean.contains('/')) clean.substringBeforeLast('/') + "/" else ""
        val fileName = clean.substringAfterLast('/')
        val dotIdx = fileName.lastIndexOf('.')
        val base = if (dotIdx > 0) fileName.substring(0, dotIdx) else fileName
        val ext = if (dotIdx > 0) fileName.substring(dotIdx) else ""
        var counter = 2
        while (true) {
            val candidate = "$parent${base}_$counter$ext"
            if (!existingPaths.contains(candidate)) return candidate
            counter++
        }
    }
}
