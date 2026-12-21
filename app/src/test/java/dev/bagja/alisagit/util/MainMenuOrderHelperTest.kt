package dev.bagja.alisagit.util

import org.junit.Assert.assertEquals
import org.junit.Test

class MainMenuOrderHelperTest {

    @Test
    fun fromId_parsesAllModesAndDefaultsToList() {
        assertEquals(MainMenuDisplayMode.LIST, MainMenuDisplayMode.fromId("list"))
        assertEquals(MainMenuDisplayMode.GRID_ROUNDED, MainMenuDisplayMode.fromId("grid-rounded"))
        assertEquals(MainMenuDisplayMode.GRID_PILL, MainMenuDisplayMode.fromId("grid-pill"))
        assertEquals(MainMenuDisplayMode.LIST, MainMenuDisplayMode.fromId("unknown"))
        assertEquals(MainMenuDisplayMode.LIST, MainMenuDisplayMode.fromId(null))
    }

    @Test
    fun applyOrder_respectsSavedOrderAndAppendsNewItemsWithoutDropping() {
        val items = listOf("dashboard", "upload", "files", "downloads")
        val reordered = MainMenuOrderHelper.applyOrder(
            items = items,
            orderCsv = "downloads,missing_item,upload,downloads",
            keySelector = { it }
        )

        assertEquals(listOf("downloads", "upload", "dashboard", "files"), reordered)
    }

    @Test
    fun moveItem_swapsPositionsCorrectlyAndHandlesInvalidBounds() {
        val items = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "c", "a", "d"), MainMenuOrderHelper.moveItem(items, 0, 2))
        assertEquals(listOf("a", "d", "b", "c"), MainMenuOrderHelper.moveItem(items, 3, 1))
        assertEquals(items, MainMenuOrderHelper.moveItem(items, 1, 1))
        assertEquals(items, MainMenuOrderHelper.moveItem(items, -1, 2))
        assertEquals(items, MainMenuOrderHelper.moveItem(items, 0, 99))
    }

    @Test
    fun serializeOrder_deduplicatesAndTrims() {
        val csv = MainMenuOrderHelper.serializeOrder(listOf(" a ", "b", "", "a", "c "))
        assertEquals("a,b,c", csv)
    }
}
