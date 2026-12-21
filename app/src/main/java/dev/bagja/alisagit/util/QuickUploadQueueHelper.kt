package dev.bagja.alisagit.util

import dev.bagja.alisagit.data.model.FileEntry

/**
 * Pure helper functions for isolating Quick Upload (Share intent) files
 * from the existing project staging queue and handling selective merge/cleanup.
 */
object QuickUploadQueueHelper {

    /**
     * Merges incoming Share/Quick Upload entries into the temporary Quick Upload queue.
     * Incoming files default to selected=true and replace matching paths within the
     * Quick Upload queue itself without touching main project staging.
     */
    fun mergeIncomingQuickUpload(
        existing: List<FileEntry>,
        incoming: List<FileEntry>
    ): List<FileEntry> {
        if (incoming.isEmpty()) return existing
        val normalizedIncoming = incoming.map { it.copy(isSelected = true) }
        val incomingPaths = normalizedIncoming.map { it.path }.toSet()
        return existing.filterNot { it.path in incomingPaths } + normalizedIncoming
    }

    /**
     * Combines ONLY selected Quick Upload entries with legacy staging entries whose
     * path is explicitly checked by the user.
     * If a path exists in both lists, the Quick Upload version takes priority so
     * duplicate tree entries are never pushed.
     */
    fun mergeForPush(
        quickEntries: List<FileEntry>,
        legacyEntries: List<FileEntry>,
        checkedLegacyPaths: Set<String>
    ): List<FileEntry> {
        val selectedQuick = quickEntries.filter { it.isSelected }
        val quickPaths = selectedQuick.map { it.path }.toSet()
        val selectedLegacy = legacyEntries.filter { entry ->
            entry.path in checkedLegacyPaths && entry.path !in quickPaths
        }
        return selectedQuick + selectedLegacy
    }

    /**
     * Returns only the legacy staging entries that were NOT checked in Quick Upload,
     * preserving all unchecked items intact in the main staging queue.
     */
    fun filterRemainingLegacy(
        legacyEntries: List<FileEntry>,
        checkedLegacyPaths: Set<String>
    ): List<FileEntry> {
        if (checkedLegacyPaths.isEmpty()) return legacyEntries
        return legacyEntries.filterNot { it.path in checkedLegacyPaths }
    }

    /**
     * Human-readable summary of what will be pushed in a Quick Upload commit.
     */
    fun summarizePushSelection(
        quickSelectedCount: Int,
        legacyCheckedCount: Int
    ): String {
        return when {
            quickSelectedCount > 0 && legacyCheckedCount > 0 ->
                "$quickSelectedCount file Quick Upload + $legacyCheckedCount staging lama"
            quickSelectedCount > 0 ->
                "$quickSelectedCount file Quick Upload"
            legacyCheckedCount > 0 ->
                "$legacyCheckedCount file staging lama"
            else ->
                "0 file dipilih"
        }
    }
}
