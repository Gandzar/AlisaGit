package dev.bagja.alisagit.ui.theme

import androidx.compose.material3.ButtonColors
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import dev.bagja.alisagit.data.model.ThemeMode
import dev.bagja.alisagit.data.model.ThemeSettingsEntity
import dev.bagja.alisagit.ui.theme.nexora.MotionLevel
import dev.bagja.alisagit.ui.theme.nexora.NexoraTokens
import dev.bagja.alisagit.ui.theme.nexora.ThemePacks
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    private fun assertButtonColorsMeetWcag(
        label: String,
        palette: KruzenPalette,
        colors: ButtonColors,
        minContrast: Float = 4.5f
    ) {
        val backing = palette.surfaceBacking()
        val enabledContrast = KruzenContrast.contrastRatio(
            foreground = colors.contentColor,
            background = colors.containerColor,
            backingSurface = backing
        )
        assertTrue(
            "$label enabled contrast was $enabledContrast (< $minContrast)",
            enabledContrast >= minContrast
        )

        val disabledBg = if (colors.disabledContainerColor.alpha < 0.05f) {
            backing
        } else {
            colors.disabledContainerColor
        }
        val disabledContrast = KruzenContrast.contrastRatio(
            foreground = colors.disabledContentColor,
            background = disabledBg,
            backingSurface = backing
        )
        assertTrue(
            "$label disabled contrast was $disabledContrast (< $minContrast)",
            disabledContrast >= minContrast
        )
    }

    private fun assertAllButtonsForPalette(name: String, palette: KruzenPalette) {
        assertButtonColorsMeetWcag("$name.primary", palette, palette.primaryButtonColors())
        assertButtonColorsMeetWcag("$name.rose", palette, palette.roseButtonColors())
        assertButtonColorsMeetWcag("$name.accent", palette, palette.accentButtonColors())
        assertButtonColorsMeetWcag("$name.error", palette, palette.errorButtonColors())
        assertButtonColorsMeetWcag("$name.success", palette, palette.successButtonColors())
        assertButtonColorsMeetWcag("$name.outlinedDark", palette, palette.outlinedActionColors(palette.dark))
        assertButtonColorsMeetWcag("$name.outlinedRose", palette, palette.outlinedActionColors(palette.rose))
        assertButtonColorsMeetWcag("$name.outlinedError", palette, palette.outlinedActionColors(palette.error))
        assertButtonColorsMeetWcag(
            "$name.softErrorFill",
            palette,
            palette.outlinedActionColors(palette.error, containerColor = palette.error.copy(alpha = 0.16f))
        )
        assertButtonColorsMeetWcag("$name.textRose", palette, palette.textActionColors(palette.rose))
        assertButtonColorsMeetWcag("$name.textMuted", palette, palette.textActionColors(palette.textMuted))
        assertButtonColorsMeetWcag("$name.chipSelected", palette, palette.chipButtonColors(selected = true))
        assertButtonColorsMeetWcag("$name.chipUnselected", palette, palette.chipButtonColors(selected = false))

        // White/light CTA check: dark ink must be selected on bright surfaces
        val whiteCtaFg = palette.contrastOn(Color.White)
        assertTrue(
            "$name white CTA ink luminance (${whiteCtaFg.luminance()}) must be dark",
            whiteCtaFg.luminance() < 0.25f
        )
        assertTrue(
            "$name white CTA contrast >= 4.5:1",
            KruzenContrast.contrastRatio(whiteCtaFg, Color.White, palette.surfaceBacking()) >= 4.5f
        )
    }

    @Test
    fun allThemeModesMeetWcagContrastInEnabledAndDisabledStates() {
        for (mode in ThemeMode.entries) {
            for (sysDark in listOf(false, true)) {
                val palette = buildKruzenPalette(
                    settings = ThemeSettingsEntity(themeMode = mode),
                    systemDark = sysDark
                )
                assertAllButtonsForPalette("ThemeMode.${mode.name}(sysDark=$sysDark)", palette)
            }
        }
    }

    @Test
    fun allNexoraPacksMeetWcagContrastInLightAndDarkModes() {
        for (pack in ThemePacks) {
            for (isDark in listOf(false, true)) {
                val target = if (isDark) pack.dark else pack.light
                val accent = if (isDark) lerp(pack.accent, Color.White, 0.28f) else pack.accent
                val tokens = NexoraTokens(
                    pack = pack,
                    isDark = isDark,
                    palette = target,
                    accent = accent,
                    motion = MotionLevel.CALM,
                    animatedBg = true,
                    cardAlpha = 0.78f,
                    radius = pack.radiusDp.dp,
                    gridColumns = 3
                )
                val palette = buildNexoraBridgePalette(tokens, ThemeSettingsEntity(nexoraEnabled = true))
                assertAllButtonsForPalette("Nexora.${pack.id.name}(dark=$isDark)", palette)
            }
        }
    }

    @Test
    fun extremeCustomHexOverridesMeetWcagContrast() {
        val extremeHexes = listOf("#FFFFFF", "#000000", "#FDE047", "#F472B6")
        for (mode in listOf(ThemeMode.TONAL_DARK, ThemeMode.LIGHT, ThemeMode.AMOLED_BLACK, ThemeMode.DEFAULT_BRAND)) {
            for (hex in extremeHexes) {
                val settings = ThemeSettingsEntity(
                    themeMode = mode,
                    customPrimaryHex = hex,
                    customSecondaryHex = hex,
                    customAccentHex = hex,
                    customTextHex = hex
                )
                val palette = buildKruzenPalette(settings, systemDark = true)
                assertAllButtonsForPalette("CustomHex(${mode.name},$hex)", palette)
            }
        }
    }
}
