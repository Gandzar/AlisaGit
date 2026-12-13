package dev.bagja.alisagit.util

import dev.bagja.alisagit.data.model.GitHubRepo
import dev.bagja.alisagit.data.model.WorkflowRun

enum class IncrementalSyncOutcome {
    NOT_MODIFIED_304,
    DELTA_MERGED,
    FULL_LOADED
}

data class IncrementalSyncResult<T>(
    val items: List<T>,
    val outcome: IncrementalSyncOutcome,
    val fetchedCount: Int,
    val updatedOrNewCount: Int
)

object DeltaMergeUtils {

    /**
     * Merges a partial/newest-first delta batch of repositories into an existing cached list.
     * Updated or newly created repos move cleanly to the top while previously cached repos
     * not present in the delta batch remain preserved below without disappearing.
     */
    fun mergeRepositoriesDelta(
        existing: List<GitHubRepo>,
        incomingDelta: List<GitHubRepo>,
        isPartialFetch: Boolean
    ): Pair<List<GitHubRepo>, Int> {
        if (!isPartialFetch || existing.isEmpty()) {
            val prevById = existing.associateBy { it.id }
            val changed = incomingDelta.count { prevById[it.id] != it }
            return incomingDelta to changed
        }

        val incomingIds = incomingDelta.mapTo(HashSet(incomingDelta.size)) { it.id }
        val prevById = existing.associateBy { it.id }
        val changedCount = incomingDelta.count { prevById[it.id] != it }
        val preservedTail = existing.filter { it.id !in incomingIds }
        return (incomingDelta + preservedTail) to changedCount
    }

    /**
     * Merges newest workflow runs into previously cached runs by run ID so active/new runs
     * update at the top while older runs remain cached when partial refresh is used.
     */
    fun mergeWorkflowRunsDelta(
        existing: List<WorkflowRun>,
        incomingDelta: List<WorkflowRun>,
        isPartialFetch: Boolean
    ): Pair<List<WorkflowRun>, Int> {
        if (!isPartialFetch || existing.isEmpty()) {
            val prevById = existing.associateBy { it.id }
            val changed = incomingDelta.count { prevById[it.id] != it }
            return incomingDelta to changed
        }

        val incomingIds = incomingDelta.mapTo(HashSet(incomingDelta.size)) { it.id }
        val prevById = existing.associateBy { it.id }
        val changedCount = incomingDelta.count { prevById[it.id] != it }
        val preservedTail = existing.filter { it.id !in incomingIds }
        return (incomingDelta + preservedTail) to changedCount
    }

    fun computeEffectivePerPage(
        enableSmartIncremental: Boolean,
        enablePercentLimit: Boolean,
        refreshLoadPercent: Int,
        hasCachedItems: Boolean,
        forceFull: Boolean,
        defaultFullPerPage: Int = 100,
        minPerPage: Int = 1
    ): Int {
        if (forceFull || !enableSmartIncremental) return defaultFullPerPage
        if (!enablePercentLimit) return defaultFullPerPage
        val clampedPct = refreshLoadPercent.coerceIn(1, 100)
        // Always ensure a sensible floor on cold start if empty cache, otherwise honor 1..100% directly
        val scaled = kotlin.math.ceil(defaultFullPerPage * (clampedPct / 100.0)).toInt()
        return if (!hasCachedItems) {
            scaled.coerceIn(minPerPage.coerceAtLeast(10).coerceAtMost(defaultFullPerPage), defaultFullPerPage)
        } else {
            scaled.coerceIn(minPerPage, defaultFullPerPage)
        }
    }
}
