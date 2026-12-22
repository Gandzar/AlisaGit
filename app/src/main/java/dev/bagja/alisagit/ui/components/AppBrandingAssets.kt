package dev.bagja.alisagit.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.util.AppIconVariant
import dev.bagja.alisagit.util.EffectivePerformanceState
import kotlinx.coroutines.delay

/**
 * Global performance, layout density, and dynamic branding state provided at app root.
 */
val LocalAppPerformance = staticCompositionLocalOf { EffectivePerformanceState() }

/**
 * Lightweight, resolution-independent vector emblem supporting 6 distinct visual styles.
 */
@Composable
fun AlisaDynamicAppLogo(
    variant: AppIconVariant,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val (bgStart, bgEnd, strokeColor, accentDot) = when (variant) {
        AppIconVariant.DEFAULT_TEAL -> listOf(
            Color(0xFF0F766E),
            Color(0xFF14B8A6),
            Color(0xFFF0FDFA),
            Color(0xFF99F6E4)
        )
        AppIconVariant.DARK_GLASS -> listOf(
            Color(0xFF0F172A),
            Color(0xFF334155),
            Color(0xFFE2E8F0),
            Color(0xFF7C9BFF)
        )
        AppIconVariant.NEON_CYBERPUNK -> listOf(
            Color(0xFF1B0B2E),
            Color(0xFF4C1D95),
            Color(0xFF22D3EE),
            Color(0xFFF472B6)
        )
        AppIconVariant.MINIMAL_WHITE -> listOf(
            Color(0xFFF8FAFC),
            Color(0xFFE2E8F0),
            Color(0xFF0F172A),
            Color(0xFF3B82F6)
        )
        AppIconVariant.ANIME_ALYA -> listOf(
            Color(0xFFDBEAFE),
            Color(0xFFEDE9FE),
            Color(0xFF312E81),
            Color(0xFFF43F5E)
        )
        AppIconVariant.SAGE_CLASSIC -> listOf(
            Color(0xFF6B8E78),
            Color(0xFF4B6B58),
            Color(0xFFF7F4EE),
            Color(0xFFD9C7A3)
        )
    }

    val shapeRadius = size * 0.28f

    Canvas(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(shapeRadius))
    ) {
        val w = this.size.width
        val h = this.size.height
        val corner = CornerRadius(w * 0.28f, h * 0.28f)

        // Gradient rounded square background
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(bgStart, bgEnd),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            cornerRadius = corner,
            size = Size(w, h)
        )

        // Subtle rim highlight for glass/minimal variants
        if (variant == AppIconVariant.DARK_GLASS || variant == AppIconVariant.NEON_CYBERPUNK || variant == AppIconVariant.MINIMAL_WHITE) {
            drawRoundRect(
                color = if (variant == AppIconVariant.MINIMAL_WHITE) Color(0xFFCBD5E1) else Color.White.copy(alpha = 0.22f),
                cornerRadius = corner,
                size = Size(w, h),
                style = Stroke(width = w * 0.045f)
            )
        }

        // Anime/Alya ribbon spark accent
        if (variant == AppIconVariant.ANIME_ALYA) {
            drawCircle(
                color = Color.White.copy(alpha = 0.65f),
                radius = w * 0.22f,
                center = Offset(w * 0.24f, h * 0.22f)
            )
            // Small four-point star
            val sx = w * 0.78f
            val sy = h * 0.22f
            val sr = w * 0.09f
            val star = Path().apply {
                moveTo(sx, sy - sr)
                lineTo(sx + sr * 0.3f, sy - sr * 0.3f)
                lineTo(sx + sr, sy)
                lineTo(sx + sr * 0.3f, sy + sr * 0.3f)
                lineTo(sx, sy + sr)
                lineTo(sx - sr * 0.3f, sy + sr * 0.3f)
                lineTo(sx - sr, sy)
                lineTo(sx - sr * 0.3f, sy - sr * 0.3f)
                close()
            }
            drawPath(star, color = accentDot)
        }

        // Stylized "A" + Git Branch monogram
        val strokeW = w * 0.095f
        val aPath = Path().apply {
            moveTo(w * 0.27f, h * 0.76f)
            lineTo(w * 0.50f, h * 0.24f)
            lineTo(w * 0.73f, h * 0.76f)
        }
        drawPath(
            path = aPath,
            color = strokeColor,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Horizontal Git crossbar with branch node
        drawLine(
            color = accentDot,
            start = Offset(w * 0.36f, h * 0.58f),
            end = Offset(w * 0.64f, h * 0.58f),
            strokeWidth = strokeW * 0.85f,
            cap = StrokeCap.Round
        )

        // Top vertex node & bottom branch nodes
        drawCircle(color = accentDot, radius = w * 0.075f, center = Offset(w * 0.50f, h * 0.24f))
        drawCircle(color = strokeColor, radius = w * 0.055f, center = Offset(w * 0.27f, h * 0.76f))
        drawCircle(color = accentDot, radius = w * 0.065f, center = Offset(w * 0.73f, h * 0.76f))
    }
}

/**
 * Lightweight optional launch splash displaying the user's chosen custom name & vector icon.
 * Respects effective animation scale and tap-to-skip.
 */
@Composable
fun AlisaDynamicSplashScreen(
    appName: String,
    variant: AppIconVariant,
    effectiveAnimScale: Float,
    onFinished: () -> Unit
) {
    val palette = LocalKruzenPalette.current
    val logoScale = remember { Animatable(if (effectiveAnimScale <= 0f) 1f else 0.72f) }
    val alphaAnim = remember { Animatable(1f) }
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (effectiveAnimScale > 0f) {
            val enterMs = (420 / effectiveAnimScale).toInt().coerceIn(140, 800)
            logoScale.animateTo(1f, animationSpec = tween(enterMs, easing = FastOutSlowInEasing))
            delay((560 / effectiveAnimScale).toLong().coerceIn(220L, 1000L))
            alphaAnim.animateTo(0f, animationSpec = tween((260 / effectiveAnimScale).toInt().coerceIn(100, 420)))
        } else {
            delay(380L)
        }
        if (!dismissed) {
            dismissed = true
            onFinished()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(alphaAnim.value)
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.cream, palette.softRose.copy(alpha = 0.55f), palette.cream)
                )
            )
            .clickable {
                if (!dismissed) {
                    dismissed = true
                    onFinished()
                }
            }
            .testTag("dynamic_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.scale(logoScale.value)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 10.dp,
                color = Color.Transparent
            ) {
                AlisaDynamicAppLogo(variant = variant, size = 96.dp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = appName,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.dark,
                    letterSpacing = 0.4.sp
                )
                Text(
                    text = "BY KRUZENLAB - GANDZAR DEVELOPER",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.rose,
                    letterSpacing = 1.2.sp
                )
            }
            Text(
                text = "Ketuk untuk lewati",
                fontSize = 11.sp,
                color = palette.textMuted.copy(alpha = 0.7f)
            )
        }
    }
}
