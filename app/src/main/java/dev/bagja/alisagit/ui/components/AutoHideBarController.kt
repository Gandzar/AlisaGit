package dev.bagja.alisagit.ui.components

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Coordinates zero-jump Auto-Hide behavior for the top Header and Bottom Navigation Bar.
 *
 * Rules:
 * - Scrolling DOWN past 44.dp from top with downward delta > 15.dp hides bars.
 * - Scrolling UP with delta > 10.dp or returning within 10.dp of the top shows bars.
 * - Automatically paused & forced visible whenever disabled or any modal/sheet/search is active.
 */
@Stable
class AutoHideBarState(
    private val hideThresholdPx: Float,
    private val downDeltaThresholdPx: Float,
    private val upDeltaThresholdPx: Float,
    private val topShowThresholdPx: Float
) {
    var barsVisible by mutableStateOf(true)
        internal set

    private var cumulativeScrollPx by mutableFloatStateOf(0f)
    private var downwardAccumPx by mutableFloatStateOf(0f)
    private var upwardAccumPx by mutableFloatStateOf(0f)

    internal var enabled: Boolean = true
    internal var paused: Boolean = false

    fun reveal() {
        barsVisible = true
        downwardAccumPx = 0f
        upwardAccumPx = 0f
    }

    fun resetScrollTracking() {
        cumulativeScrollPx = 0f
        reveal()
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            if (!enabled || paused) {
                if (!barsVisible) barsVisible = true
                return Offset.Zero
            }
            val dy = consumed.y
            if (dy == 0f) {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    downwardAccumPx = 0f
                    upwardAccumPx += available.y
                    cumulativeScrollPx = (cumulativeScrollPx - available.y).coerceAtLeast(0f)
                    if (upwardAccumPx >= upDeltaThresholdPx || cumulativeScrollPx <= topShowThresholdPx) {
                        reveal()
                    }
                }
                return Offset.Zero
            }

            // consumed.y < 0 means user is scrolling DOWN toward later items
            cumulativeScrollPx = (cumulativeScrollPx - dy).coerceAtLeast(0f)

            if (cumulativeScrollPx <= topShowThresholdPx) {
                reveal()
                return Offset.Zero
            }

            if (dy < 0f) {
                upwardAccumPx = 0f
                downwardAccumPx += -dy
                if (cumulativeScrollPx >= hideThresholdPx && downwardAccumPx >= downDeltaThresholdPx) {
                    barsVisible = false
                    downwardAccumPx = 0f
                }
            } else {
                downwardAccumPx = 0f
                upwardAccumPx += dy
                if (upwardAccumPx >= upDeltaThresholdPx) {
                    barsVisible = true
                    upwardAccumPx = 0f
                }
            }
            return Offset.Zero
        }
    }
}

@Composable
fun rememberAutoHideBarState(
    enabled: Boolean,
    paused: Boolean,
    resetKey: Any? = Unit
): AutoHideBarState {
    val density = LocalDensity.current
    val state = remember(density) {
        with(density) {
            AutoHideBarState(
                hideThresholdPx = 44.dp.toPx(),
                downDeltaThresholdPx = 15.dp.toPx(),
                upDeltaThresholdPx = 10.dp.toPx(),
                topShowThresholdPx = 10.dp.toPx()
            )
        }
    }
    LaunchedEffect(enabled, paused) {
        state.enabled = enabled
        state.paused = paused
        if (!enabled || paused) {
            state.reveal()
        }
    }
    LaunchedEffect(resetKey) {
        state.resetScrollTracking()
    }
    return state
}
