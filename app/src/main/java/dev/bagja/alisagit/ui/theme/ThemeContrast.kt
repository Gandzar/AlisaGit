package dev.bagja.alisagit.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ChipColors
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/**
 * Adaptive WCAG luminance & button contrast engine for AlisaGit.
 * Ensures every button (filled, accent, outlined, text, destructive, success, FAB, CTA card)
 * stays crisp and legible across all ThemeModes, Nexora packs, custom HEX overrides,
 * and normal / pressed / active / disabled states.
 */
object KruzenContrast {
    val DarkInk = Color(0xFF090D16)
    val PureBlack = Color(0xFF000000)
    val PureWhite = Color(0xFFFFFFFF)

    fun opaqueOn(color: Color, backingSurface: Color = DarkInk): Color {
        val opaqueBacking = if (backingSurface.alpha < 0.999f) {
            backingSurface.copy(alpha = 1f)
        } else {
            backingSurface
        }
        return if (color.alpha < 0.999f) {
            color.compositeOver(opaqueBacking)
        } else {
            color
        }
    }

    fun contrastRatio(
        foreground: Color,
        background: Color,
        backingSurface: Color = DarkInk
    ): Float {
        val opaqueBg = opaqueOn(background, backingSurface)
        val opaqueFg = opaqueOn(foreground, opaqueBg)
        val l1 = opaqueFg.luminance()
        val l2 = opaqueBg.luminance()
        return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
    }

    fun isLightSurface(background: Color, backingSurface: Color = DarkInk): Boolean {
        return opaqueOn(background, backingSurface).luminance() > 0.36f
    }

    /**
     * Resolves high-contrast foreground color (>= 4.5:1) against [background].
     * When [background] is white/light, returns high-contrast dark ink (#090D16 or theme-aligned dark ink).
     * When [background] is dark, returns crisp light ink (#FFFFFF or theme cream if high contrast).
     */
    fun bestForeground(
        background: Color,
        preferredInk: Color? = null,
        backingSurface: Color = DarkInk,
        minContrast: Float = 4.5f
    ): Color {
        val opaqueBg = opaqueOn(background, backingSurface)
        val darkRatio = contrastRatio(DarkInk, opaqueBg, backingSurface)
        val whiteRatio = contrastRatio(PureWhite, opaqueBg, backingSurface)
        val preferDarkWinner = darkRatio >= whiteRatio
        val binaryWinner = if (preferDarkWinner) DarkInk else PureWhite

        if (preferredInk != null && preferredInk.alpha >= 0.85f) {
            val opaquePref = opaqueOn(preferredInk, opaqueBg)
            val prefIsDark = opaquePref.luminance() < 0.36f
            val prefContrast = contrastRatio(opaquePref, opaqueBg, backingSurface)
            if (prefIsDark == preferDarkWinner && prefContrast >= max(minContrast, 7.0f)) {
                return if (preferDarkWinner) {
                    // Keep deep theme-harmonized near-black (#090D16 blended gently with theme dark tone)
                    lerp(DarkInk, opaquePref, 0.35f)
                } else {
                    opaquePref
                }
            }
            if (prefIsDark == preferDarkWinner && prefContrast >= minContrast) {
                return if (preferDarkWinner) lerp(DarkInk, opaquePref, 0.2f) else lerp(PureWhite, opaquePref, 0.5f)
            }
        }
        return binaryWinner
    }

    /**
     * Secondary/subtitle text color on a filled button or CTA surface.
     */
    fun subtleForeground(
        background: Color,
        preferredInk: Color? = null,
        backingSurface: Color = DarkInk
    ): Color {
        val opaqueBg = opaqueOn(background, backingSurface)
        val base = bestForeground(opaqueBg, preferredInk, backingSurface)
        val muted = lerp(base, opaqueBg, 0.16f)
        return if (contrastRatio(muted, opaqueBg, backingSurface) >= 4.5f) muted else base
    }

    /**
     * Ensures OutlinedButton / TextButton ink preserves its theme hue while satisfying >= 4.5:1
     * against [backingSurface].
     */
    fun readableAccentInk(
        desiredColor: Color,
        backingSurface: Color,
        minContrast: Float = 4.5f
    ): Color {
        val opaqueBg = opaqueOn(backingSurface, DarkInk)
        val opaqueDesired = opaqueOn(desiredColor, opaqueBg)
        if (contrastRatio(opaqueDesired, opaqueBg) >= minContrast) {
            return opaqueDesired
        }
        val target = bestForeground(opaqueBg)
        for (step in 1..10) {
            val fraction = step / 10f
            val candidate = lerp(opaqueDesired, target, fraction)
            if (contrastRatio(candidate, opaqueBg) >= minContrast) {
                return candidate
            }
        }
        return target
    }

    /**
     * Computes a readable, visually distinct disabled container color that stays harmonized
     * with [backingSurface] without collapsing contrast.
     */
    fun disabledContainerColor(
        enabledContainer: Color,
        backingSurface: Color
    ): Color {
        if (enabledContainer.alpha < 0.05f) return Color.Transparent
        val opaqueBg = opaqueOn(backingSurface, DarkInk)
        val opaqueEnabled = opaqueOn(enabledContainer, opaqueBg)
        val mixed = lerp(opaqueEnabled, opaqueBg, 0.58f)
        return if (contrastRatio(mixed, opaqueBg) >= 1.25f) {
            mixed
        } else {
            val shiftTarget = if (isLightSurface(opaqueBg)) DarkInk else PureWhite
            lerp(opaqueBg, shiftTarget, 0.16f)
        }
    }

    /**
     * Computes a clearly muted yet readable disabled foreground color (>= 4.5:1 on disabled container).
     */
    fun disabledContentColor(
        disabledContainer: Color,
        enabledContent: Color,
        backingSurface: Color,
        minContrast: Float = 4.5f
    ): Color {
        val targetBg = if (disabledContainer.alpha < 0.1f) {
            opaqueOn(backingSurface, DarkInk)
        } else {
            opaqueOn(disabledContainer, backingSurface)
        }
        val crisp = bestForeground(targetBg, preferredInk = enabledContent, backingSurface = backingSurface, minContrast = minContrast)
        for (fraction in listOf(0.28f, 0.20f, 0.12f, 0.0f)) {
            val candidate = lerp(crisp, targetBg, fraction)
            if (contrastRatio(candidate, targetBg) >= minContrast) {
                return candidate
            }
        }
        return crisp
    }

    fun readableOutlineColor(
        desiredBorder: Color,
        backingSurface: Color,
        fallbackInk: Color
    ): Color {
        val opaqueBg = opaqueOn(backingSurface, DarkInk)
        val resolved = opaqueOn(desiredBorder, opaqueBg)
        return if (contrastRatio(resolved, opaqueBg) >= 1.45f) {
            resolved
        } else {
            lerp(opaqueBg, fallbackInk, 0.34f)
        }
    }
}

fun KruzenPalette.surfaceBacking(): Color {
    val base = cream.copy(alpha = 1f)
    return cardBg.compositeOver(base)
}

fun KruzenPalette.contrastOn(
    background: Color,
    preferredInk: Color? = null,
    backingSurface: Color = surfaceBacking()
): Color {
    val fallbackPref = preferredInk ?: if (KruzenContrast.isLightSurface(background, backingSurface)) {
        if (isDark) cream else textDark
    } else {
        if (isDark) textDark else cream
    }
    return KruzenContrast.bestForeground(
        background = background,
        preferredInk = fallbackPref,
        backingSurface = backingSurface
    )
}

fun KruzenPalette.readableInk(
    desiredColor: Color,
    containerColor: Color = Color.Transparent,
    minContrast: Float = 4.5f
): Color {
    val backing = if (containerColor.alpha > 0.1f) {
        KruzenContrast.opaqueOn(containerColor, surfaceBacking())
    } else {
        surfaceBacking()
    }
    return KruzenContrast.readableAccentInk(desiredColor, backing, minContrast = minContrast)
}

fun KruzenPalette.filledButtonColors(
    containerColor: Color = dark,
    preferredContentColor: Color? = null,
    backingSurface: Color = surfaceBacking()
): ButtonColors {
    val resolvedContainer = KruzenContrast.opaqueOn(containerColor, backingSurface)
    val resolvedContent = contrastOn(resolvedContainer, preferredInk = preferredContentColor, backingSurface = backingSurface)
    val disabledBg = KruzenContrast.disabledContainerColor(resolvedContainer, backingSurface)
    val disabledFg = KruzenContrast.disabledContentColor(disabledBg, resolvedContent, backingSurface)
    return ButtonColors(
        containerColor = resolvedContainer,
        contentColor = resolvedContent,
        disabledContainerColor = disabledBg,
        disabledContentColor = disabledFg
    )
}

fun KruzenPalette.primaryButtonColors(): ButtonColors =
    filledButtonColors(containerColor = dark)

fun KruzenPalette.roseButtonColors(): ButtonColors =
    filledButtonColors(containerColor = rose)

fun KruzenPalette.accentButtonColors(): ButtonColors =
    filledButtonColors(containerColor = accent)

fun KruzenPalette.errorButtonColors(): ButtonColors =
    filledButtonColors(containerColor = error)

fun KruzenPalette.successButtonColors(): ButtonColors =
    filledButtonColors(containerColor = success)

fun KruzenPalette.outlinedActionColors(
    desiredContentColor: Color = dark,
    containerColor: Color = Color.Transparent
): ButtonColors {
    val backing = surfaceBacking()
    val effectiveBg = if (containerColor.alpha > 0.1f) {
        KruzenContrast.opaqueOn(containerColor, backing)
    } else {
        backing
    }
    val resolvedContent = KruzenContrast.readableAccentInk(desiredContentColor, effectiveBg)
    val disabledBg = if (containerColor.alpha > 0.1f) {
        KruzenContrast.disabledContainerColor(effectiveBg, backing)
    } else {
        Color.Transparent
    }
    val disabledFg = KruzenContrast.disabledContentColor(disabledBg, resolvedContent, effectiveBg)
    return ButtonColors(
        containerColor = containerColor,
        contentColor = resolvedContent,
        disabledContainerColor = disabledBg,
        disabledContentColor = disabledFg
    )
}

fun KruzenPalette.outlinedActionBorder(
    desiredColor: Color = border,
    enabled: Boolean = true,
    width: Dp = 1.dp
): BorderStroke {
    val backing = surfaceBacking()
    val resolved = KruzenContrast.readableOutlineColor(desiredColor, backing, readableInk(dark))
    val finalColor = if (enabled) resolved else resolved.copy(alpha = 0.55f)
    return BorderStroke(width, finalColor)
}

fun KruzenPalette.textActionColors(
    desiredContentColor: Color = rose
): ButtonColors {
    val backing = surfaceBacking()
    val resolvedContent = KruzenContrast.readableAccentInk(desiredContentColor, backing)
    val disabledFg = KruzenContrast.disabledContentColor(Color.Transparent, resolvedContent, backing)
    return ButtonColors(
        containerColor = Color.Transparent,
        contentColor = resolvedContent,
        disabledContainerColor = Color.Transparent,
        disabledContentColor = disabledFg
    )
}

fun KruzenPalette.chipButtonColors(
    selected: Boolean,
    selectedBg: Color = dark,
    unselectedBg: Color = cardBg
): ButtonColors {
    return if (selected) {
        filledButtonColors(containerColor = selectedBg)
    } else {
        outlinedActionColors(desiredContentColor = dark, containerColor = unselectedBg)
    }
}

@Composable
fun KruzenPalette.filterChipColors(
    selectedContainer: Color = rose,
    unselectedContainer: Color = Color.Transparent,
    unselectedLabel: Color = dark
): SelectableChipColors {
    val backing = surfaceBacking()
    val resolvedSelectedBg = KruzenContrast.opaqueOn(selectedContainer, backing)
    val resolvedSelectedFg = contrastOn(resolvedSelectedBg, backingSurface = backing)
    val resolvedUnselectedBg = if (unselectedContainer.alpha > 0.1f) {
        KruzenContrast.opaqueOn(unselectedContainer, backing)
    } else {
        backing
    }
    val resolvedUnselectedFg = KruzenContrast.readableAccentInk(unselectedLabel, resolvedUnselectedBg)
    val disabledBg = KruzenContrast.disabledContainerColor(resolvedUnselectedBg, backing)
    val disabledFg = KruzenContrast.disabledContentColor(disabledBg, resolvedUnselectedFg, backing)
    val disabledSelectedBg = KruzenContrast.disabledContainerColor(resolvedSelectedBg, backing)
    val disabledSelectedFg = KruzenContrast.disabledContentColor(disabledSelectedBg, resolvedSelectedFg, backing)

    return FilterChipDefaults.filterChipColors(
        containerColor = unselectedContainer,
        labelColor = resolvedUnselectedFg,
        iconColor = resolvedUnselectedFg,
        disabledContainerColor = if (unselectedContainer.alpha > 0.1f) disabledBg else Color.Transparent,
        disabledLabelColor = disabledFg,
        disabledLeadingIconColor = disabledFg,
        disabledTrailingIconColor = disabledFg,
        selectedContainerColor = resolvedSelectedBg,
        disabledSelectedContainerColor = disabledSelectedBg,
        selectedLabelColor = resolvedSelectedFg,
        selectedLeadingIconColor = resolvedSelectedFg,
        selectedTrailingIconColor = resolvedSelectedFg
    )
}

@Composable
fun KruzenPalette.assistChipColors(
    desiredLabel: Color = dark,
    containerColor: Color = cardBg
): ChipColors {
    val backing = surfaceBacking()
    val resolvedBg = KruzenContrast.opaqueOn(containerColor, backing)
    val resolvedFg = KruzenContrast.readableAccentInk(desiredLabel, resolvedBg)
    val disabledBg = KruzenContrast.disabledContainerColor(resolvedBg, backing)
    val disabledFg = KruzenContrast.disabledContentColor(disabledBg, resolvedFg, backing)

    return AssistChipDefaults.assistChipColors(
        containerColor = resolvedBg,
        labelColor = resolvedFg,
        leadingIconContentColor = resolvedFg,
        trailingIconContentColor = resolvedFg,
        disabledContainerColor = disabledBg,
        disabledLabelColor = disabledFg,
        disabledLeadingIconContentColor = disabledFg,
        disabledTrailingIconContentColor = disabledFg
    )
}

@Suppress("unused")
@Composable
fun contrastCheckedButtonDefaults(
    containerColor: Color,
    contentColor: Color? = null
): ButtonColors {
    val palette = LocalKruzenPalette.current
    return palette.filledButtonColors(
        containerColor = containerColor,
        preferredContentColor = contentColor
    )
}
