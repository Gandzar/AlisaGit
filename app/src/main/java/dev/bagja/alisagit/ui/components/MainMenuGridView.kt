package dev.bagja.alisagit.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*
import dev.bagja.alisagit.util.MainMenuDisplayMode
import dev.bagja.alisagit.util.MainMenuOrderHelper

/**
 * Shared responsive Grid renderer for both [MainMenuDisplayMode.GRID_ROUNDED] (16.dp corners)
 * and [MainMenuDisplayMode.GRID_PILL] (capsule/full-rounded corners), with optional
 * long-press drag & drop reordering, haptic feedback, elevated drag scale, and dashed target border.
 */
@Composable
fun MainMenuGridView(
    items: List<MenuActionItem>,
    mode: MainMenuDisplayMode,
    currentScreen: String,
    isLandscape: Boolean,
    enableDragDrop: Boolean,
    onItemClick: (MenuActionItem) -> Unit,
    onReorder: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val haptic = LocalHapticFeedback.current

    val isPill = mode == MainMenuDisplayMode.GRID_PILL
    val cornerShape = if (isPill) RoundedCornerShape(50) else RoundedCornerShape(16.dp)

    var draggingKey by remember { mutableStateOf<String?>(null) }
    var hoverTargetKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }

    // Keep bounds clean if item list shrinks/changes
    val currentKeys = remember(items) { items.map { it.key }.toSet() }
    LaunchedEffect(currentKeys) {
        itemBounds.keys.retainAll(currentKeys)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isPill) "main_menu_grid_pill" else "main_menu_grid_rounded")
    ) {
        val columnCount = when {
            isLandscape && maxWidth >= 780.dp -> 5
            isLandscape -> 4
            else -> 3
        }
        val rows = remember(items, columnCount) { items.chunked(columnCount) }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (enableDragDrop) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.palePink.copy(alpha = 0.7f),
                    border = BorderStroke(0.75.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragIndicator,
                            contentDescription = null,
                            tint = palette.rose,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Tahan lama item menu untuk menggeser & menukar posisinya.",
                            fontSize = 10.5.sp,
                            color = palette.dark
                        )
                    }
                }
            }

            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { item ->
                        val isSelected = currentScreen == item.screen.route ||
                            (item.screen == Screen.SettingsHub && currentScreen.startsWith("settings_"))
                        val isDragging = draggingKey == item.key
                        val isDropTarget = hoverTargetKey == item.key && draggingKey != null && !isDragging

                        val targetScale by animateFloatAsState(
                            targetValue = if (isDragging) 1.08f else 1f,
                            label = "menu_drag_scale"
                        )

                        val tileBg = if (isSelected) palette.softRose else palette.cream
                        val tileBorderColor = when {
                            isDragging -> palette.rose
                            isSelected -> palette.rose
                            else -> palette.border
                        }
                        val dashColor = palette.rose

                        val dragModifier = if (enableDragDrop) {
                            Modifier.pointerInput(item.key, items.map { it.key }) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        draggingKey = item.key
                                        hoverTargetKey = item.key
                                        dragOffset = Offset.Zero
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffset += dragAmount
                                        val origin = itemBounds[item.key]
                                        if (origin != null) {
                                            val center = origin.center + dragOffset
                                            val target = itemBounds.entries.firstOrNull { (k, rect) ->
                                                k != item.key && rect.contains(center)
                                            }?.key
                                            hoverTargetKey = target ?: item.key
                                        }
                                    },
                                    onDragEnd = {
                                        val fromKey = draggingKey
                                        val toKey = hoverTargetKey
                                        if (fromKey != null && toKey != null && fromKey != toKey) {
                                            val fromIdx = items.indexOfFirst { it.key == fromKey }
                                            val toIdx = items.indexOfFirst { it.key == toKey }
                                            if (fromIdx >= 0 && toIdx >= 0) {
                                                val reordered = MainMenuOrderHelper.moveItem(items, fromIdx, toIdx)
                                                onReorder(reordered.map { it.key })
                                            }
                                        }
                                        draggingKey = null
                                        hoverTargetKey = null
                                        dragOffset = Offset.Zero
                                    },
                                    onDragCancel = {
                                        draggingKey = null
                                        hoverTargetKey = null
                                        dragOffset = Offset.Zero
                                    }
                                )
                            }
                        } else {
                            Modifier
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .zIndex(if (isDragging) 10f else 0f)
                                .onGloballyPositioned { coords ->
                                    itemBounds[item.key] = coords.boundsInRoot()
                                }
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationX = dragOffset.x
                                        translationY = dragOffset.y
                                    }
                                    scaleX = targetScale
                                    scaleY = targetScale
                                }
                                .then(
                                    if (isDropTarget) {
                                        Modifier.drawWithContent {
                                            drawContent()
                                            val radiusPx = if (isPill) size.height / 2f else 16.dp.toPx()
                                            drawRoundRect(
                                                color = dashColor,
                                                cornerRadius = CornerRadius(radiusPx, radiusPx),
                                                style = Stroke(
                                                    width = 2.dp.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                                                )
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .then(dragModifier)
                                .testTag("${item.testTag}_grid")
                        ) {
                            Surface(
                                shape = cornerShape,
                                color = tileBg,
                                border = if (isDropTarget) null else BorderStroke(
                                    width = if (isDragging || isSelected) 1.5.dp else 1.dp,
                                    color = tileBorderColor
                                ),
                                shadowElevation = if (isDragging) 10.dp else 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = if (isPill) 94.dp else 98.dp)
                                    .clip(cornerShape)
                                    .clickable(enabled = !isDragging) { onItemClick(item) }
                            ) {
                                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp)) {
                                    if (!item.badgeText.isNullOrBlank()) {
                                        Badge(
                                            containerColor = palette.rose,
                                            contentColor = palette.contrastOn(palette.rose),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .testTag("menu_badge_${item.key}")
                                        ) {
                                            Text(
                                                text = item.badgeText,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    } else if (enableDragDrop) {
                                        Icon(
                                            imageVector = Icons.Default.DragIndicator,
                                            contentDescription = null,
                                            tint = palette.textMuted.copy(alpha = 0.45f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(13.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.Center),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(if (isPill) 42.dp else 40.dp)
                                                .clip(if (isPill) CircleShape else RoundedCornerShape(12.dp))
                                                .background(if (isSelected) palette.rose else palette.palePink),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = item.icon,
                                                contentDescription = item.title,
                                                tint = if (isSelected) {
                                                    palette.contrastOn(palette.rose)
                                                } else {
                                                    palette.readableInk(palette.rose, containerColor = palette.palePink)
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        Text(
                                            text = item.shortTitle,
                                            fontSize = 11.sp,
                                            lineHeight = 13.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = palette.dark,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Fill trailing empty slots so tiles keep uniform width on the last row
                    val missingSlots = columnCount - rowItems.size
                    repeat(missingSlots) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
