package dev.bagja.alisagit

import androidx.compose.ui.graphics.Color
import dev.bagja.alisagit.data.model.ThemeSettingsEntity
import dev.bagja.alisagit.ui.theme.SqliteNexoraThemeController
import dev.bagja.alisagit.ui.theme.nexora.DarkMode
import dev.bagja.alisagit.ui.theme.nexora.MotionLevel
import dev.bagja.alisagit.ui.theme.nexora.NexoraThemeSettings
import dev.bagja.alisagit.ui.theme.nexora.ThemePacks
import dev.bagja.alisagit.ui.theme.nexora.UiThemeId
import dev.bagja.alisagit.ui.theme.nexora.packFor
import dev.bagja.alisagit.ui.theme.toNexoraSettings
import dev.bagja.alisagit.ui.theme.withNexoraSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraThemeUnitTest {

    @Test
    fun allEightOriginalThemePacksArePreservedWithExactTokens() {
        assertEquals(8, ThemePacks.size)

        val expectedIds = listOf(
            UiThemeId.LIQUID to 28,
            UiThemeId.PHOTOS to 24,
            UiThemeId.MATERIAL3 to 28,
            UiThemeId.AURORA to 30,
            UiThemeId.SAKURA to 30,
            UiThemeId.MIDNIGHT to 26,
            UiThemeId.FOREST to 26,
            UiThemeId.SUNSET to 30,
        )
        expectedIds.forEach { (id, radius) ->
            val pack = packFor(id)
            assertEquals(radius, pack.radiusDp)
        }

        assertEquals(Color(0xFF4F6BED), packFor(UiThemeId.LIQUID).accent)
        assertEquals("Kaca perak berkilau", packFor(UiThemeId.LIQUID).tagline)
        assertEquals(Color(0xFF000000), packFor(UiThemeId.MIDNIGHT).dark.bg)
        assertEquals("Sunset", packFor(UiThemeId.SUNSET).name)
    }

    @Test
    fun sqliteAdapterRoundTripPreservesAndClampsSettings() {
        val entity = ThemeSettingsEntity(
            nexoraEnabled = true,
            nexoraThemeId = "SAKURA",
            nexoraDarkMode = "DARK",
            nexoraMotionLevel = "CALM",
            nexoraAnimatedBg = false,
            nexoraCardAlpha = 0.80f,
            nexoraGridColumns = 4,
            nexoraNavLabels = false,
        )
        val nx = entity.toNexoraSettings()
        assertEquals(UiThemeId.SAKURA, nx.themeId)
        assertEquals(DarkMode.DARK, nx.darkMode)
        assertEquals(MotionLevel.CALM, nx.motion)
        assertFalse(nx.animatedBg)
        assertEquals(0.80f, nx.cardAlpha, 0.001f)
        assertEquals(4, nx.gridColumns)
        assertFalse(nx.navLabels)

        val updatedEntity = entity.withNexoraSettings(
            NexoraThemeSettings(
                themeId = UiThemeId.FOREST,
                darkMode = DarkMode.LIGHT,
                motion = MotionLevel.OFF,
                animatedBg = true,
                cardAlpha = 1.5f,
                gridColumns = 9,
                navLabels = true,
            ),
            nexoraEnabled = true,
        )
        assertTrue(updatedEntity.nexoraEnabled)
        assertEquals("FOREST", updatedEntity.nexoraThemeId)
        assertEquals("LIGHT", updatedEntity.nexoraDarkMode)
        assertEquals("OFF", updatedEntity.nexoraMotionLevel)
        assertEquals(0.95f, updatedEntity.nexoraCardAlpha, 0.001f)
        assertEquals(5, updatedEntity.nexoraGridColumns)
    }

    @Test
    fun neutralControllerUpdatesStateWithoutStorageCoupling() {
        var latest = NexoraThemeSettings()
        val controller = SqliteNexoraThemeController(latest) { latest = it }
        controller.setTheme(UiThemeId.AURORA)
        assertEquals(UiThemeId.AURORA, latest.themeId)

        val controller2 = SqliteNexoraThemeController(latest) { latest = it }
        controller2.setCardAlpha(0.10f)
        assertEquals(0.30f, latest.cardAlpha, 0.001f)
    }
}
