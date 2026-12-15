package dev.bagja.alisagit.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.data.model.NotificationPosition
import dev.bagja.alisagit.ui.theme.*
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class NotificationVisualSpec(
    val accent: Color,
    val containerBg: Color,
    val titleColor: Color,
    val bodyColor: Color,
    val icon: ImageVector,
    val statusBadge: String
)

internal fun resolveNotificationVisualSpec(
    toast: ToastMessage,
    palette: KruzenPalette
): NotificationVisualSpec {
    return when (toast.type) {
        ToastType.SUCCESS -> NotificationVisualSpec(
            accent = Color(0xFF22C55E),
            containerBg = if (palette.isDark) Color(0xF50B2418) else Color(0xF5ECFDF5),
            titleColor = if (palette.isDark) Color(0xFFECFDF5) else Color(0xFF064E3B),
            bodyColor = if (palette.isDark) Color(0xFFA7F3D0) else Color(0xFF047857),
            icon = Icons.Default.CheckCircle,
            statusBadge = "SUKSES"
        )
        ToastType.ERROR -> NotificationVisualSpec(
            accent = Color(0xFFEF4444),
            containerBg = if (palette.isDark) Color(0xF52A0E12) else Color(0xF5FEF2F2),
            titleColor = if (palette.isDark) Color(0xFFFEE2E2) else Color(0xFF7F1D1D),
            bodyColor = if (palette.isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
            icon = Icons.Default.ErrorOutline,
            statusBadge = toast.httpStatusCode?.let { "HTTP $it" } ?: "ERROR"
        )
        ToastType.WARNING -> NotificationVisualSpec(
            accent = Color(0xFFF59E0B),
            containerBg = if (palette.isDark) Color(0xF5271D0A) else Color(0xF5FFFBEB),
            titleColor = if (palette.isDark) Color(0xFFFEF3C7) else Color(0xFF78350F),
            bodyColor = if (palette.isDark) Color(0xFFFDE68A) else Color(0xFFB45309),
            icon = Icons.Default.Warning,
            statusBadge = "PERINGATAN"
        )
        ToastType.INFO -> NotificationVisualSpec(
            accent = if (toast.isLoading) Color(0xFF8B5CF6) else Color(0xFF3B82F6),
            containerBg = if (palette.isDark) Color(0xF50F1A30) else Color(0xF5EFF6FF),
            titleColor = if (palette.isDark) Color(0xFFDBEAFE) else Color(0xFF1E3A8A),
            bodyColor = if (palette.isDark) Color(0xFFBFDBFE) else Color(0xFF1D4ED8),
            icon = Icons.Default.Info,
            statusBadge = if (toast.isLoading) "PROSES" else "INFO"
        )
    }
}

internal fun ToastActionType.actionIcon(): ImageVector = when (this) {
    ToastActionType.OPEN_TOKEN_SETTINGS -> Icons.Default.Key
    ToastActionType.COPY_ERROR -> Icons.Default.ContentCopy
    ToastActionType.RETRY_SYNC -> Icons.Default.Refresh
    ToastActionType.OPEN_LOGS -> Icons.Default.Description
    ToastActionType.OPEN_FILES -> Icons.Default.FolderOpen
    ToastActionType.OPEN_UPLOAD, ToastActionType.OPEN_STAGING -> Icons.Default.CloudUpload
    ToastActionType.OPEN_DOWNLOADS -> Icons.Default.Download
    ToastActionType.OPEN_NOTIFICATION_SETTINGS -> Icons.Default.Settings
    ToastActionType.NONE -> Icons.Default.NotificationsActive
}

/**
 * Mode 2: Dynamic Island — Expandable Spring Capsule (#09090B obsidian capsule, 1dp border, shadow,
 * spring width expansion, animated status icon, countdown bar, tap-to-expand quick action pills, swipe-up dismiss).
 */
@Composable
internal fun DynamicIslandNotification(
    toast: ToastMessage,
    spec: NotificationVisualSpec,
    expanded: Boolean,
    showDetailedInfo: Boolean,
    countdownProgress: Float?,
    onToggleExpand: () -> Unit,
    onDismiss: () -> Unit,
    onTriggerHaptic: () -> Unit,
    onExecuteAction: (ToastActionButton) -> Unit,
    modifier: Modifier = Modifier
) {
    var revealed by remember(toast.id) { mutableStateOf(false) }
    LaunchedEffect(toast.id) { revealed = true }

    val capsuleHorizontalPadding by animateDpAsState(
        targetValue = if (expanded) 0.dp else if (revealed) 10.dp else 72.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "island_width_spring"
    )
    val islandSpringScale by animateFloatAsState(
        targetValue = if (expanded) 1.0f else if (revealed) 1.0f else 0.78f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "island_scale_spring"
    )
    val capsuleCorner by animateDpAsState(
        targetValue = if (expanded) 24.dp else 28.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "island_corner_spring"
    )

    var dragOffsetY by remember(toast.id) { mutableFloatStateOf(0f) }
    val pulseTransition = rememberInfiniteTransition(label = "island_icon_pulse")
    val iconScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "island_pulse_scale"
    )

    val actions = remember(toast.id, toast.type, toast.httpStatusCode, toast.actionType, toast.message) {
        toast.resolveContextualActions()
    }
    val resolvedTitle = remember(toast.id) { toast.resolveTitle() }
    val pct = toast.progressPercent ?: if (toast.isLoading) 0 else null
    val animatedPct by animateFloatAsState(
        targetValue = (pct ?: 0) / 100f,
        animationSpec = tween(160),
        label = "island_loading_pct"
    )

    val safePadding = capsuleHorizontalPadding.coerceAtLeast(0.dp)
    val safeCorner = capsuleCorner.coerceAtLeast(8.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = safePadding)
            .graphicsLayer {
                scaleX = islandSpringScale
                scaleY = islandSpringScale
            }
            .offset { IntOffset(0, dragOffsetY.roundToInt().coerceAtMost(24)) }
            .pointerInput(toast.id, expanded) {
                detectDragGestures(
                    onDragEnd = {
                        if (dragOffsetY < -55f) {
                            onTriggerHaptic()
                            if (expanded) onToggleExpand() else onDismiss()
                        }
                        dragOffsetY = 0f
                    },
                    onDragCancel = { dragOffsetY = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetY = (dragOffsetY + dragAmount.y).coerceIn(-160f, 36f)
                    }
                )
            }
    ) {
        Surface(
            onClick = {
                onTriggerHaptic()
                onToggleExpand()
            },
            shape = RoundedCornerShape(safeCorner),
            color = Color(0xFF09090B),
            border = BorderStroke(1.dp, spec.accent.copy(alpha = 0.52f)),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .shadow(14.dp, RoundedCornerShape(safeCorner))
                .testTag("toast_island_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size((30 * if (toast.isLoading || toast.type == ToastType.ERROR) iconScale else 1f).dp)
                            .clip(CircleShape)
                            .background(spec.accent.copy(alpha = 0.18f))
                            .border(1.dp, spec.accent.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (toast.isLoading) {
                            CircularProgressIndicator(
                                progress = { if (pct != null) animatedPct else 0.65f },
                                color = spec.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = spec.statusBadge,
                                tint = spec.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = resolvedTitle,
                                color = Color(0xFFFAFAFA),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = spec.accent.copy(alpha = 0.20f)
                            ) {
                                Text(
                                    text = if (pct != null) "$pct%" else spec.statusBadge,
                                    color = spec.accent,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = toast.message,
                            color = Color(0xFFD4D4D8),
                            fontSize = 11.5.sp,
                            maxLines = if (expanded) 4 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            onTriggerHaptic()
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("toast_dismiss_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup notifikasi",
                            tint = Color(0xFFA1A1AA),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)) + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (showDetailedInfo && !toast.endpoint.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF18181B),
                                border = BorderStroke(0.75.dp, Color(0xFF27272A)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = toast.endpoint,
                                    color = spec.accent,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        if (showDetailedInfo && !toast.detailText.isNullOrBlank()) {
                            Text(
                                text = toast.detailText,
                                color = Color(0xFFE4E4E7),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                        if (actions.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                actions.take(3).forEach { action ->
                                    Surface(
                                        onClick = {
                                            onTriggerHaptic()
                                            onExecuteAction(action)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (action.isPrimary) spec.accent else Color(0xFF18181B),
                                        border = BorderStroke(
                                            1.dp,
                                            if (action.isPrimary) spec.accent else Color(0xFF3F3F46)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 38.dp)
                                            .testTag("toast_action_${action.actionType.name.lowercase()}")
                                    ) {
                                        val primaryPillFg = KruzenContrast.bestForeground(spec.accent)
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = action.actionType.actionIcon(),
                                                contentDescription = null,
                                                tint = if (action.isPrimary) primaryPillFg else Color(0xFFFAFAFA),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = action.label,
                                                color = if (action.isPrimary) primaryPillFg else Color(0xFFFAFAFA),
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                val progressBarValue = when {
                    pct != null -> animatedPct
                    countdownProgress != null -> countdownProgress
                    else -> null
                }
                if (progressBarValue != null) {
                    LinearProgressIndicator(
                        progress = { progressBarValue.coerceIn(0f, 1f) },
                        color = spec.accent,
                        trackColor = Color(0xFF27272A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}

/**
 * Mode 3: Liquid Bar — Rounded card (16.dp) with status glow border and GPU-lightweight
 * Canvas wave motion (pure horizontal sine translation, zero heavy blur).
 * Tap triggers ripple burst & opens Detail Bottom Sheet.
 */
@Composable
internal fun LiquidBarNotification(
    toast: ToastMessage,
    spec: NotificationVisualSpec,
    showDetailedInfo: Boolean,
    countdownProgress: Float?,
    onOpenDetailSheet: () -> Unit,
    onDismiss: () -> Unit,
    onTriggerHaptic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val waveTransition = rememberInfiniteTransition(label = "liquid_wave_transition")
    val wavePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "liquid_wave_phase"
    )

    var rippleBurstActive by remember(toast.id) { mutableStateOf(false) }
    val rippleFraction by animateFloatAsState(
        targetValue = if (rippleBurstActive) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        finishedListener = {
            if (rippleBurstActive) {
                rippleBurstActive = false
                onOpenDetailSheet()
            }
        },
        label = "liquid_ripple_burst"
    )

    var dragX by remember(toast.id) { mutableFloatStateOf(0f) }
    var dragY by remember(toast.id) { mutableFloatStateOf(0f) }

    val resolvedTitle = remember(toast.id) { toast.resolveTitle() }
    val pct = toast.progressPercent ?: if (toast.isLoading) 0 else null

    Surface(
        onClick = {
            onTriggerHaptic()
            rippleBurstActive = true
        },
        shape = RoundedCornerShape(16.dp),
        color = spec.containerBg,
        border = BorderStroke(1.5.dp, spec.accent.copy(alpha = 0.78f)),
        shadowElevation = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
            .pointerInput(toast.id) {
                detectDragGestures(
                    onDragEnd = {
                        if (kotlin.math.abs(dragX) > 120f || dragY < -65f) {
                            onTriggerHaptic()
                            onDismiss()
                        }
                        dragX = 0f
                        dragY = 0f
                    },
                    onDragCancel = {
                        dragX = 0f
                        dragY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragX += dragAmount.x
                        dragY = (dragY + dragAmount.y).coerceIn(-160f, 32f)
                    }
                )
            }
            .testTag("toast_liquid_card")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Lightweight fluid wave Canvas layer (no blur, pure phase translate)
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(16.dp))
            ) {
                val w = size.width
                val h = size.height
                if (w <= 1f || h <= 1f) return@Canvas
                val baseY = h * 0.56f
                val amp = h * 0.14f

                val pathBack = Path().apply {
                    moveTo(0f, h)
                    var x = 0f
                    val step = (w / 24f).coerceAtLeast(10f)
                    while (x <= w + step) {
                        val angle = (x / w) * 2f * PI.toFloat() + wavePhase
                        val y = baseY + sin(angle) * amp
                        lineTo(x.coerceAtMost(w), y)
                        x += step
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = pathBack,
                    color = spec.accent.copy(alpha = 0.16f),
                    style = Fill
                )

                val pathFront = Path().apply {
                    moveTo(0f, h)
                    var x = 0f
                    val step = (w / 24f).coerceAtLeast(10f)
                    while (x <= w + step) {
                        val angle = (x / w) * 2.5f * PI.toFloat() - wavePhase * 1.25f
                        val y = baseY + 6f + sin(angle) * (amp * 0.85f)
                        lineTo(x.coerceAtMost(w), y)
                        x += step
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = pathFront,
                    color = spec.accent.copy(alpha = 0.22f),
                    style = Fill
                )

                if (rippleFraction > 0.01f) {
                    drawCircle(
                        color = spec.accent.copy(alpha = (1f - rippleFraction) * 0.35f),
                        radius = w * 0.75f * rippleFraction,
                        center = Offset(w * 0.5f, h * 0.5f)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(spec.accent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (toast.isLoading) {
                            CircularProgressIndicator(
                                color = spec.accent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = spec.statusBadge,
                                tint = spec.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = resolvedTitle,
                                color = spec.titleColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = spec.accent.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = if (pct != null) "$pct%" else "Ketuk Detail",
                                    color = spec.accent,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = toast.message,
                            color = spec.bodyColor,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (showDetailedInfo && !toast.endpoint.isNullOrBlank()) {
                            Text(
                                text = toast.endpoint,
                                color = spec.accent,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            onTriggerHaptic()
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("toast_dismiss_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup notifikasi",
                            tint = spec.titleColor.copy(alpha = 0.72f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                val barVal = when {
                    pct != null -> pct / 100f
                    countdownProgress != null -> countdownProgress
                    else -> null
                }
                if (barVal != null) {
                    LinearProgressIndicator(
                        progress = { barVal.coerceIn(0f, 1f) },
                        color = spec.accent,
                        trackColor = spec.accent.copy(alpha = 0.20f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}

/**
 * Mode 4: Classic Notif — Heads-Up SMS Style slide-down card with AlisaGit mini header,
 * "Baru saja" label, bold title, multi-line message, tap-to-route, swipe-down expand,
 * swipe-up or horizontal dismiss/archive.
 */
@Composable
internal fun ClassicHeadsUpNotification(
    toast: ToastMessage,
    spec: NotificationVisualSpec,
    expanded: Boolean,
    showDetailedInfo: Boolean,
    position: NotificationPosition,
    onSetExpanded: (Boolean) -> Unit,
    onTapPrimary: (ToastActionButton?) -> Unit,
    onDismiss: () -> Unit,
    onTriggerHaptic: () -> Unit,
    onExecuteAction: (ToastActionButton) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val resolvedTitle = remember(toast.id) { toast.resolveTitle() }
    val actions = remember(toast.id, toast.type, toast.httpStatusCode, toast.actionType, toast.message) {
        toast.resolveContextualActions()
    }
    var dragX by remember(toast.id) { mutableFloatStateOf(0f) }
    var dragY by remember(toast.id) { mutableFloatStateOf(0f) }

    val cardBg = remember(palette.cardBg, palette.cream, spec.accent) {
        lerp(palette.opaqueModalBg(0.97f), spec.accent, if (palette.isDark) 0.08f else 0.05f).copy(alpha = 0.97f)
    }

    Surface(
        onClick = {
            onTriggerHaptic()
            onTapPrimary(actions.firstOrNull())
        },
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, spec.accent.copy(alpha = 0.55f)),
        shadowElevation = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
            .pointerInput(toast.id, expanded, position) {
                detectDragGestures(
                    onDragEnd = {
                        when {
                            kotlin.math.abs(dragX) > 120f -> {
                                onTriggerHaptic()
                                onDismiss()
                            }
                            dragY < -55f -> {
                                onTriggerHaptic()
                                if (expanded && position == NotificationPosition.BOTTOM) onSetExpanded(false) else onDismiss()
                            }
                            dragY > 45f -> {
                                onTriggerHaptic()
                                onSetExpanded(true)
                            }
                        }
                        dragX = 0f
                        dragY = 0f
                    },
                    onDragCancel = {
                        dragX = 0f
                        dragY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragX += dragAmount.x
                        dragY += dragAmount.y
                    }
                )
            }
            .testTag("toast_classic_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // App mini header row ("AlisaGit · Baru saja")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(spec.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = "AlisaGit",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark
                    )
                    Text(
                        text = "• Baru saja",
                        fontSize = 10.5.sp,
                        color = palette.textMuted
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = {
                            onTriggerHaptic()
                            onSetExpanded(!expanded)
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Perluas pesan",
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            onTriggerHaptic()
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("toast_dismiss_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup notifikasi",
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Text(
                text = resolvedTitle,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = palette.dark,
                maxLines = if (expanded) 3 else 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = toast.message,
                fontSize = 12.sp,
                color = palette.textDark,
                lineHeight = 16.5.sp,
                maxLines = if (expanded) 10 else 3,
                overflow = TextOverflow.Ellipsis
            )

            if (toast.progressPercent != null) {
                LinearProgressIndicator(
                    progress = { (toast.progressPercent / 100f).coerceIn(0f, 1f) },
                    color = spec.accent,
                    trackColor = palette.border,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (showDetailedInfo && !toast.endpoint.isNullOrBlank()) {
                        Text(
                            text = "Endpoint: ${toast.endpoint}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = spec.accent
                        )
                    }
                    if (showDetailedInfo && !toast.detailText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.cream.copy(alpha = 0.6f),
                            border = BorderStroke(0.75.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = toast.detailText,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                color = palette.textDark,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    if (actions.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            actions.take(2).forEach { act ->
                                OutlinedButton(
                                    onClick = {
                                        onTriggerHaptic()
                                        onExecuteAction(act)
                                    },
                                    colors = palette.outlinedActionColors(),
                                    border = palette.outlinedActionBorder(),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 38.dp)
                                        .testTag("toast_action_${act.actionType.name.lowercase()}")
                                ) {
                                    Text(act.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Detail Bottom Sheet Drawer opened when user taps a Liquid Bar notification.
 * Swipe down closes automatically via ModalBottomSheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiquidNotificationDetailSheet(
    toast: ToastMessage,
    onDismiss: () -> Unit,
    onTriggerHaptic: () -> Unit,
    onExecuteAction: (ToastActionButton) -> Unit
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val spec = remember(toast.id, palette.isDark) { resolveNotificationVisualSpec(toast, palette) }
    val actions = remember(toast.id) { toast.resolveContextualActions() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.opaqueModalBg(0.97f),
        contentColor = palette.dark,
        scrimColor = Color.Black.copy(alpha = 0.55f),
        dragHandle = { BottomSheetDefaults.DragHandle(color = palette.textMuted.copy(alpha = 0.45f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .navigationBarsPadding()
                .padding(bottom = 22.dp)
                .testTag("liquid_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(spec.accent.copy(alpha = 0.18f))
                        .border(1.dp, spec.accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = spec.statusBadge,
                        tint = spec.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = spec.accent.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = spec.statusBadge,
                            color = spec.accent,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = toast.resolveTitle(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(tokens.smallCornerRadius),
                color = palette.palePink.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, palette.modalBorderColor()),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Pesan Utama",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.rose
                    )
                    Text(
                        text = toast.message,
                        fontSize = 13.sp,
                        color = palette.textDark,
                        lineHeight = 18.sp
                    )
                    if (!toast.endpoint.isNullOrBlank()) {
                        HorizontalDivider(color = palette.border)
                        Text(
                            text = "Endpoint / Sumber",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.rose
                        )
                        Text(
                            text = toast.endpoint,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = spec.accent
                        )
                    }
                    if (!toast.detailText.isNullOrBlank()) {
                        HorizontalDivider(color = palette.border)
                        Text(
                            text = "Detail & Rekomendasi Penyebab",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.rose
                        )
                        Text(
                            text = toast.detailText,
                            fontSize = 12.sp,
                            color = palette.textDark,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            if (actions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.forEach { act ->
                        if (act.isPrimary) {
                            Button(
                                onClick = {
                                    onTriggerHaptic()
                                    onExecuteAction(act)
                                    onDismiss()
                                },
                                colors = palette.filledButtonColors(containerColor = spec.accent),
                                shape = RoundedCornerShape(tokens.smallCornerRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("liquid_sheet_action_${act.actionType.name.lowercase()}")
                            ) {
                                Icon(act.actionType.actionIcon(), contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(act.label, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    onTriggerHaptic()
                                    onExecuteAction(act)
                                    onDismiss()
                                },
                                colors = palette.outlinedActionColors(),
                                border = palette.outlinedActionBorder(desiredColor = palette.modalBorderColor()),
                                shape = RoundedCornerShape(tokens.smallCornerRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("liquid_sheet_action_${act.actionType.name.lowercase()}")
                            ) {
                                Icon(act.actionType.actionIcon(), contentDescription = null, modifier = Modifier.size(18.dp), tint = LocalContentColor.current)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(act.label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            TextButton(
                onClick = {
                    onTriggerHaptic()
                    onDismiss()
                },
                colors = palette.textActionColors(palette.textMuted),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Tutup", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
