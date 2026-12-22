package dev.bagja.alisagit.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.util.ControlPanelMode
import dev.bagja.alisagit.util.EdgeNotchSide
import dev.bagja.alisagit.util.PerformancePolicyEngine
import kotlin.math.roundToInt

/**
 * Allows child filter chips / branch selectors inside an adaptive control drawer or sheet
 * to auto-close the overlay immediately after a selection when `autoCloseControlPanel` is ON.
 */
val LocalControlPanelAutoClose = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Holds whether any adaptive overlay (Edge Notch Drawer or Floating Pill Sheet) is currently open,
 * so the root Auto-Hide Bar controller pauses while a control panel is open.
 */
val LocalOverlayOpenReporter = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

/**
 * Reusable wrapper for the 5 main tabs (Dashboard, Downloads, CI/CD Monitor, Workflows, Cloud File Manager).
 *
 * - NORMAL: controls stay inline inside the screen flow (zero change to classic layout).
 * - EDGE_NOTCH: folds all controls into a thin vertical Glassmorphism edge capsule (Left or Right,
 *   configurable Y-offset). Tap or swipe-in opens a Floating Glass Side Drawer with dark translucent backdrop.
 * - FLOATING_PILL: folds all controls into a freely draggable floating pill that opens a
 *   Modal Glass Bottom Sheet containing the full active tab controls.
 *
 * Switching modes NEVER resets hoisted search/filter/branch/repo state!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveControlPanelHost(
    tabKey: String,
    tabTitle: String,
    configState: AppConfigEntity,
    onPersistPillPosition: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    controlContent: @Composable () -> Unit,
    bodyContent: @Composable (isOverlayMode: Boolean) -> Unit
) {
    val palette = LocalKruzenPalette.current
    val perf = LocalAppPerformance.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val reportOverlay = LocalOverlayOpenReporter.current

    val activeMode = remember(
        tabKey,
        configState.controlPanelGlobalMode,
        configState.controlPanelPerTabEnabled,
        configState.controlPanelPerTabJson
    ) {
        PerformancePolicyEngine.resolveControlModeForTab(
            tabKey = tabKey,
            globalModeId = configState.controlPanelGlobalMode,
            perTabEnabled = configState.controlPanelPerTabEnabled,
            perTabJson = configState.controlPanelPerTabJson
        )
    }

    val notchSide = remember(configState.edgeNotchSide) {
        EdgeNotchSide.fromId(configState.edgeNotchSide)
    }

    var isPanelOpen by remember(tabKey) { mutableStateOf(false) }

    // Close panel cleanly if user switches back to NORMAL mode
    LaunchedEffect(activeMode) {
        if (activeMode == ControlPanelMode.NORMAL) {
            isPanelOpen = false
        }
    }

    LaunchedEffect(isPanelOpen) {
        reportOverlay(isPanelOpen)
    }
    DisposableEffect(Unit) {
        onDispose { reportOverlay(false) }
    }

    val dismissIfAutoClose: () -> Unit = remember(configState.autoCloseControlPanel) {
        {
            if (configState.autoCloseControlPanel) {
                isPanelOpen = false
            }
        }
    }

    val isOverlayMode = activeMode != ControlPanelMode.NORMAL
    var hostSize by remember { mutableStateOf(IntSize.Zero) }

    var pillXFraction by remember(configState.floatingPillXFraction) {
        mutableFloatStateOf(configState.floatingPillXFraction.coerceIn(0.06f, 0.94f))
    }
    var pillYFraction by remember(configState.floatingPillYFraction) {
        mutableFloatStateOf(configState.floatingPillYFraction.coerceIn(0.14f, 0.84f))
    }

    val glassSurfaceColor = if (perf.effectiveReduceBlur) {
        palette.cardBg.copy(alpha = 0.98f)
    } else {
        palette.cardBg.copy(alpha = 0.86f)
    }
    val scrimColor = if (perf.effectiveReduceBlur) {
        Color.Black.copy(alpha = 0.45f)
    } else {
        Color.Black.copy(alpha = 0.60f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { hostSize = it }
    ) {
        // Main full-screen content area
        CompositionLocalProvider(LocalControlPanelAutoClose provides dismissIfAutoClose) {
            bodyContent(isOverlayMode)
        }

        // EDGE NOTCH vertical Glassmorphism capsule
        if (activeMode == ControlPanelMode.EDGE_NOTCH && hostSize.height > 0) {
            val notchWidthPx = with(density) { 26.dp.toPx() }
            val notchHeightPx = with(density) { 92.dp.toPx() }
            val maxY = (hostSize.height - notchHeightPx - with(density) { 24.dp.toPx() }).coerceAtLeast(0f)
            val yPos = (configState.edgeNotchYFraction.coerceIn(0.14f, 0.84f) * maxY).roundToInt()
            val xPos = if (notchSide == EdgeNotchSide.LEFT) 0 else (hostSize.width - notchWidthPx).roundToInt().coerceAtLeast(0)
            val capsuleShape = if (notchSide == EdgeNotchSide.LEFT) {
                RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
            } else {
                RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(xPos, yPos) }
                    .minimumInteractiveComponentSize()
                    .width(28.dp)
                    .height(92.dp)
                    .shadow(elevation = if (perf.effectiveReduceBlur) 2.dp else 10.dp, shape = capsuleShape)
                    .clip(capsuleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.rose.copy(alpha = if (perf.effectiveReduceBlur) 0.90f else 0.72f),
                                palette.dark.copy(alpha = if (perf.effectiveReduceBlur) 0.92f else 0.68f)
                            )
                        )
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isPanelOpen = true
                    }
                    .pointerInput(notchSide) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                totalDrag += dragAmount
                                val swipedIn = (notchSide == EdgeNotchSide.LEFT && totalDrag > 24f) ||
                                    (notchSide == EdgeNotchSide.RIGHT && totalDrag < -24f)
                                if (swipedIn && !isPanelOpen) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isPanelOpen = true
                                    totalDrag = 0f
                                }
                            }
                        )
                    }
                    .testTag("edge_notch_handle_$tabKey"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (notchSide == EdgeNotchSide.LEFT) Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft,
                        contentDescription = "Buka Panel Kontrol $tabTitle",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.85f))
                    )
                }
            }

            // Floating Glass Side Drawer
            val animMs = perf.scaledDurationMs(220)
            AnimatedVisibility(
                visible = isPanelOpen,
                enter = fadeIn(tween(animMs)),
                exit = fadeOut(tween(animMs))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scrimColor)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (configState.autoCloseControlPanel) {
                                isPanelOpen = false
                            }
                        }
                        .testTag("edge_notch_scrim_$tabKey")
                )
            }

            AnimatedVisibility(
                visible = isPanelOpen,
                enter = slideInHorizontally(
                    animationSpec = tween(animMs),
                    initialOffsetX = { if (notchSide == EdgeNotchSide.LEFT) -it else it }
                ) + fadeIn(tween(animMs)),
                exit = slideOutHorizontally(
                    animationSpec = tween(animMs),
                    targetOffsetX = { if (notchSide == EdgeNotchSide.LEFT) -it else it }
                ) + fadeOut(tween(animMs)),
                modifier = Modifier.align(
                    if (notchSide == EdgeNotchSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd
                )
            ) {
                Surface(
                    shape = if (notchSide == EdgeNotchSide.LEFT) {
                        RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
                    } else {
                        RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
                    },
                    color = glassSurfaceColor,
                    border = BorderStroke(1.dp, palette.rose.copy(alpha = 0.45f)),
                    shadowElevation = if (perf.effectiveReduceBlur) 4.dp else 18.dp,
                    modifier = Modifier
                        .fillMaxHeight(0.86f)
                        .widthIn(min = 290.dp, max = 380.dp)
                        .fillMaxWidth(0.88f)
                        .padding(vertical = 12.dp)
                        .testTag("edge_notch_drawer_$tabKey")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, tint = palette.rose, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "Kontrol • $tabTitle",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.dark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { isPanelOpen = false },
                                modifier = Modifier.testTag("edge_notch_close_$tabKey")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Tutup Panel", tint = palette.dark)
                            }
                        }
                        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 6.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CompositionLocalProvider(LocalControlPanelAutoClose provides dismissIfAutoClose) {
                                controlContent()
                            }
                        }
                    }
                }
            }
        }

        // FLOATING PILL draggable button + Modal Glass Bottom Sheet
        if (activeMode == ControlPanelMode.FLOATING_PILL && hostSize.width > 0 && hostSize.height > 0) {
            val pillSizePxW = with(density) { 126.dp.toPx() }
            val pillSizePxH = with(density) { 48.dp.toPx() }
            val maxX = (hostSize.width - pillSizePxW).coerceAtLeast(1f)
            val maxY = (hostSize.height - pillSizePxH).coerceAtLeast(1f)
            val offsetX = (pillXFraction * maxX).roundToInt()
            val offsetY = (pillYFraction * maxY).roundToInt()

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = palette.rose.copy(alpha = if (perf.effectiveReduceBlur) 0.96f else 0.88f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                shadowElevation = if (perf.effectiveReduceBlur) 4.dp else 12.dp,
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .heightIn(min = 48.dp)
                    .pointerInput(hostSize) {
                        detectDragGestures(
                            onDragEnd = {
                                onPersistPillPosition(pillXFraction, pillYFraction)
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            pillXFraction = (pillXFraction + dragAmount.x / maxX).coerceIn(0.02f, 0.98f)
                            pillYFraction = (pillYFraction + dragAmount.y / maxY).coerceIn(0.08f, 0.90f)
                        }
                    }
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isPanelOpen = true
                    }
                    .testTag("floating_pill_handle_$tabKey")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Buka Kontrol $tabTitle",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Kontrol",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            if (isPanelOpen) {
                ModalBottomSheet(
                    onDismissRequest = { isPanelOpen = false },
                    containerColor = glassSurfaceColor,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    modifier = Modifier.testTag("floating_pill_sheet_$tabKey")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Kontrol • $tabTitle",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.dark
                            )
                            IconButton(
                                onClick = { isPanelOpen = false },
                                modifier = Modifier.testTag("floating_pill_sheet_close_$tabKey")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = palette.dark)
                            }
                        }
                        HorizontalDivider(color = palette.border)
                        CompositionLocalProvider(LocalControlPanelAutoClose provides dismissIfAutoClose) {
                            controlContent()
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
