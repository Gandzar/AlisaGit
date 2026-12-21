package dev.bagja.alisagit.util

enum class MainMenuDisplayMode(
    val id: String,
    val label: String,
    val description: String
) {
    LIST(
        id = "list",
        label = "List (Bawaan)",
        description = "Tampilan daftar vertikal seperti saat ini"
    ),
    GRID_ROUNDED(
        id = "grid-rounded",
        label = "Grid — Kotak Rounded",
        description = "Semua menu tampil dalam grid responsif bersudut membulat (16dp)"
    ),
    GRID_PILL(
        id = "grid-pill",
        label = "Grid — Bulat / Pill",
        description = "Semua menu tampil dalam grid responsif berbentuk kapsul/bulat penuh"
    );

    companion object {
        fun fromId(raw: String?): MainMenuDisplayMode {
            return entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: LIST
        }
    }
}

object MainMenuOrderHelper {

    val DEFAULT_ORDER_KEYS: List<String> = listOf(
        "dashboard",
        "upload",
        "files",
        "workflows",
        "cicd",
        "downloads",
        "settings",
        "about",
        "theme",
        "api_logs",
        "database",
        "credentials",
        "notifications",
        "system_info",
        "account"
    )

    fun parseOrderCsv(csv: String?): List<String> {
        if (csv.isNullOrBlank()) return emptyList()
        return csv.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun serializeOrder(keys: List<String>): String {
        return keys.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")
    }

    /**
     * Applies a persisted key order to [items] without ever dropping missing/new items.
     */
    fun <T> applyOrder(
        items: List<T>,
        orderCsv: String?,
        keySelector: (T) -> String
    ): List<T> {
        val savedKeys = parseOrderCsv(orderCsv)
        if (savedKeys.isEmpty()) return items

        val byKey = items.associateBy(keySelector)
        val ordered = mutableListOf<T>()
        val usedKeys = mutableSetOf<String>()

        savedKeys.forEach { key ->
            val found = byKey[key]
            if (found != null && usedKeys.add(key)) {
                ordered.add(found)
            }
        }
        items.forEach { item ->
            val key = keySelector(item)
            if (usedKeys.add(key)) {
                ordered.add(item)
            }
        }
        return ordered
    }

    /**
     * Reorders [items] by moving the item at [fromIndex] to [toIndex].
     */
    fun <T> moveItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (fromIndex == toIndex) return items
        if (fromIndex !in items.indices || toIndex !in items.indices) return items
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }
}
