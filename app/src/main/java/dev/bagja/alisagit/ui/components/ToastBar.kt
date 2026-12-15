package dev.bagja.alisagit.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.database.NetworkLogRecord
import dev.bagja.alisagit.data.model.NotificationDurationMode
import dev.bagja.alisagit.data.model.NotificationPosition
import dev.bagja.alisagit.data.model.NotificationStyleMode
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.util.HttpErrorAdvisor
import dev.bagja.alisagit.util.NetworkLogDescriber
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicLong

enum class ToastType {
    SUCCESS,
    ERROR,
    WARNING,
    INFO
}

enum class ToastActionType {
    NONE,
    OPEN_TOKEN_SETTINGS,
    COPY_ERROR,
    RETRY_SYNC,
    OPEN_LOGS,
    OPEN_FILES,
    OPEN_UPLOAD,
    OPEN_STAGING,
    OPEN_DOWNLOADS,
    OPEN_NOTIFICATION_SETTINGS
}

data class ToastActionButton(
    val label: String,
    val actionType: ToastActionType,
    val isPrimary: Boolean = false
)

data class ToastMessage(
    val id: Long = nextToastId(),
    val title: String? = null,
    val message: String,
    val type: ToastType = ToastType.INFO,
    val isLoading: Boolean = false,
    val progressPercent: Int? = null,
    val detailText: String? = null,
    val endpoint: String? = null,
    val httpStatusCode: Int? = null,
    val actionType: ToastActionType = ToastActionType.NONE,
    val targetRoute: String? = null,
    val copyableText: String? = null,
    val durationMs: Long = 3500L,
    val isCritical: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val onRetry: (() -> Unit)? = null
) {
    fun resolveTitle(): String {
        if (!title.isNullOrBlank()) return title
        val lower = message.lowercase()
        return when {
            httpStatusCode == 401 || lower.contains("401") || lower.contains("token") -> "HTTP 401: Error Autentikasi"
            httpStatusCode == 403 || lower.contains("403") || lower.contains("rate limit") -> "HTTP 403: Akses / Rate Limit"
            httpStatusCode == 404 || lower.contains("404") -> "HTTP 404: Target Tidak Ditemukan"
            httpStatusCode == 409 || lower.contains("409") -> "HTTP 409: Konflik SHA Git"
            httpStatusCode == 422 || lower.contains("422") -> "HTTP 422: Payload Ditolak"
            httpStatusCode != null && httpStatusCode >= 500 -> "HTTP $httpStatusCode: Gangguan Server"
            httpStatusCode == 0 -> "Koneksi Terputus / Timeout"
            isLoading -> "Memproses Tugas AlisaGit"
            type == ToastType.SUCCESS -> "Berhasil"
            type == ToastType.ERROR -> "Terjadi Kesalahan"
            type == ToastType.WARNING -> "Peringatan"
            else -> "Informasi AlisaGit"
        }
    }

    fun isCriticalError(): Boolean {
        if (isCritical) return true
        val code = httpStatusCode
        if (code != null && (code == 0 || code == 401 || code == 403 || code >= 500)) return true
        val lower = message.lowercase()
        return type == ToastType.ERROR && (
            lower.contains("401") ||
                lower.contains("403") ||
                lower.contains("token") ||
                lower.contains("gagal upload") ||
                lower.contains("timeout")
            )
    }

    fun resolveCopyPayload(): String {
        return copyableText?.takeIf { it.isNotBlank() } ?: buildString {
            append(resolveTitle())
            append("\n")
            append(message)
            if (!endpoint.isNullOrBlank()) append("\nEndpoint: $endpoint")
            if (!detailText.isNullOrBlank()) append("\nDetail: $detailText")
        }
    }

    fun resolveContextualActions(): List<ToastActionButton> {
        val list = mutableListOf<ToastActionButton>()
        val lower = (message + " " + (detailText ?: "") + " " + (title ?: "")).lowercase()

        when {
            actionType == ToastActionType.OPEN_TOKEN_SETTINGS ||
                httpStatusCode == 401 ||
                lower.contains("401") ||
                lower.contains("token") ||
                lower.contains("otorisasi") -> {
                list.add(ToastActionButton("Perbarui Token", ToastActionType.OPEN_TOKEN_SETTINGS, isPrimary = true))
                list.add(ToastActionButton("Salin Error", ToastActionType.COPY_ERROR))
                list.add(ToastActionButton("Lihat Log", ToastActionType.OPEN_LOGS))
            }

            type == ToastType.ERROR || httpStatusCode == 0 || (httpStatusCode ?: 200) >= 400 -> {
                if (onRetry != null || lower.contains("sync") || lower.contains("upload") || lower.contains("refresh") || lower.contains("gagal")) {
                    list.add(ToastActionButton("Coba Lagi", ToastActionType.RETRY_SYNC, isPrimary = true))
                } else {
                    list.add(ToastActionButton("Lihat Log", ToastActionType.OPEN_LOGS, isPrimary = true))
                }
                if (list.none { it.actionType == ToastActionType.OPEN_LOGS }) {
                    list.add(ToastActionButton("Lihat Log", ToastActionType.OPEN_LOGS))
                }
                list.add(ToastActionButton("Salin Error", ToastActionType.COPY_ERROR))
            }

            type == ToastType.SUCCESS && (lower.contains("staging") || lower.contains("antrean") || lower.contains("ekstrak") || lower.contains("zip")) -> {
                list.add(ToastActionButton("Buka Uploader", ToastActionType.OPEN_UPLOAD, isPrimary = true))
                list.add(ToastActionButton("Buka File", ToastActionType.OPEN_FILES))
            }

            type == ToastType.SUCCESS && (lower.contains("commit") || lower.contains("unggah") || lower.contains("berkas") || lower.contains("branch") || lower.contains("repo")) -> {
                list.add(ToastActionButton("Buka File", ToastActionType.OPEN_FILES, isPrimary = true))
            }

            type == ToastType.SUCCESS && (lower.contains("unduh") || lower.contains("apk") || lower.contains(".txt")) -> {
                list.add(ToastActionButton("Buka Unduhan", ToastActionType.OPEN_DOWNLOADS, isPrimary = true))
            }

            actionType != ToastActionType.NONE -> {
                val label = when (actionType) {
                    ToastActionType.OPEN_FILES -> "Buka File"
                    ToastActionType.OPEN_LOGS -> "Lihat Log"
                    ToastActionType.OPEN_UPLOAD, ToastActionType.OPEN_STAGING -> "Buka Uploader"
                    ToastActionType.OPEN_DOWNLOADS -> "Buka Unduhan"
                    ToastActionType.RETRY_SYNC -> "Coba Lagi"
                    ToastActionType.COPY_ERROR -> "Salin"
                    ToastActionType.OPEN_NOTIFICATION_SETTINGS -> "Atur Toast"
                    else -> "Buka"
                }
                list.add(ToastActionButton(label, actionType, isPrimary = true))
            }
        }
        return list.distinctBy { it.actionType }
    }

    companion object {
        private val idGen = AtomicLong(1L)
        fun nextToastId(): Long = System.currentTimeMillis() * 1000L + (idGen.getAndIncrement() % 1000L)
    }
}

class ToastController {
    var currentToast by mutableStateOf<ToastMessage?>(null)
        private set

    var isIslandExpanded by mutableStateOf(false)
        internal set

    var isClassicExpanded by mutableStateOf(false)
        internal set

    var liquidDetailToast by mutableStateOf<ToastMessage?>(null)
        internal set

    var isAppInBackground by mutableStateOf(false)
        internal set

    internal val modalOverlayStack = mutableStateListOf<Long>()
    private val modalTokenGen = AtomicLong(100L)

    fun registerModalHost(): Long {
        val token = modalTokenGen.incrementAndGet()
        modalOverlayStack.add(token)
        return token
    }

    fun unregisterModalHost(token: Long) {
        modalOverlayStack.remove(token)
    }

    fun showSuccess(message: String) {
        show(message, ToastType.SUCCESS)
    }

    fun showError(message: String) {
        show(message, ToastType.ERROR, durationMs = 5000L, isCritical = true)
    }

    fun showWarning(message: String) {
        show(message, ToastType.WARNING, durationMs = 4500L)
    }

    fun showInfo(message: String, isLoading: Boolean = false, progressPercent: Int? = null) {
        show(message, ToastType.INFO, isLoading = isLoading, progressPercent = progressPercent)
    }

    fun showProgress(message: String, percent: Int, detail: String? = null) {
        show(
            message = message,
            type = ToastType.INFO,
            isLoading = true,
            progressPercent = percent.coerceIn(0, 100),
            detailText = detail
        )
    }

    fun show(
        message: String,
        type: ToastType = ToastType.INFO,
        isLoading: Boolean = false,
        progressPercent: Int? = null,
        detailText: String? = null,
        durationMs: Long = 3500L,
        isCritical: Boolean = false
    ) {
        notify(
            title = null,
            message = message,
            type = type,
            isLoading = isLoading,
            progressPercent = progressPercent,
            detailText = detailText,
            durationMs = durationMs,
            isCritical = isCritical
        )
    }

    fun notify(
        title: String? = null,
        message: String,
        type: ToastType = ToastType.INFO,
        detailText: String? = null,
        endpoint: String? = null,
        httpStatusCode: Int? = null,
        actionType: ToastActionType = ToastActionType.NONE,
        targetRoute: String? = null,
        copyableText: String? = null,
        isLoading: Boolean = false,
        progressPercent: Int? = null,
        durationMs: Long = 4000L,
        isCritical: Boolean = false,
        onRetry: (() -> Unit)? = null
    ) {
        isIslandExpanded = false
        isClassicExpanded = false
        currentToast = ToastMessage(
            title = title,
            message = message,
            type = type,
            isLoading = isLoading,
            progressPercent = progressPercent?.coerceIn(0, 100),
            detailText = detailText,
            endpoint = endpoint,
            httpStatusCode = httpStatusCode,
            actionType = actionType,
            targetRoute = targetRoute,
            copyableText = copyableText,
            durationMs = durationMs,
            isCritical = isCritical || type == ToastType.ERROR,
            onRetry = onRetry
        )
    }

    fun notifyFromHttpError(log: NetworkLogRecord, onRetry: (() -> Unit)? = null) {
        val advice = HttpErrorAdvisor.explain(log)
        val actionDesc = log.actionSummary.ifBlank { NetworkLogDescriber.describeAction(log.method, log.url) }
        val actionType = when (log.statusCode) {
            401 -> ToastActionType.OPEN_TOKEN_SETTINGS
            409, 422 -> ToastActionType.OPEN_FILES
            else -> ToastActionType.OPEN_LOGS
        }
        notify(
            title = advice.title,
            message = advice.meaning,
            type = ToastType.ERROR,
            detailText = advice.solution,
            endpoint = "${log.method} ${log.url} (${log.statusCode}) • $actionDesc",
            httpStatusCode = log.statusCode,
            actionType = actionType,
            targetRoute = advice.quickActionRoute,
            copyableText = "${advice.title}\nEndpoint: ${log.method} ${log.url}\nHTTP: ${log.statusCode}\nAPI: ${log.rawApiMessage}\nSolusi: ${advice.solution}",
            isCritical = log.statusCode == 0 || log.statusCode == 401 || log.statusCode == 403 || log.statusCode >= 500,
            onRetry = onRetry
        )
    }

    fun dismiss() {
        isIslandExpanded = false
        isClassicExpanded = false
        currentToast = null
    }

    fun closeLiquidDetailSheet() {
        liquidDetailToast = null
    }
}

val LocalToastController = compositionLocalOf { ToastController() }
val LocalToastConfig = compositionLocalOf { AppConfigEntity() }
val LocalToastActionHandler = compositionLocalOf<(ToastMessage, ToastActionButton) -> Unit> { { _, _ -> } }

internal fun computeToastDurationMs(
    toast: ToastMessage,
    durationMode: NotificationDurationMode
): Long? {
    if (toast.isLoading) return null
    return durationMode.durationMs
}

internal fun shouldShowNativeSystemToast(
    config: AppConfigEntity,
    toast: ToastMessage,
    isAppInBackground: Boolean
): Boolean {
    if (!config.enableFloatingToastEngine) return false
    if (config.notificationStyleMode == NotificationStyleMode.NATIVE) return true
    if (config.enableParallelNativeToast && !toast.isLoading) return true
    if (config.enableBackgroundCriticalNativeToast && (isAppInBackground || toast.isCriticalError())) {
        return !toast.isLoading
    }
    return false
}

internal fun executeDefaultToastAction(
    context: Context,
    toast: ToastMessage,
    action: ToastActionButton,
    controller: ToastController,
    onNavigateRoute: (String) -> Unit
) {
    when (action.actionType) {
        ToastActionType.COPY_ERROR -> {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("AlisaGit Error", toast.resolveCopyPayload()))
            Toast.makeText(context, "Detail error disalin ke clipboard", Toast.LENGTH_SHORT).show()
            controller.dismiss()
        }
        ToastActionType.OPEN_TOKEN_SETTINGS -> {
            controller.dismiss()
            onNavigateRoute(toast.targetRoute ?: "login")
        }
        ToastActionType.RETRY_SYNC -> {
            val retry = toast.onRetry
            controller.dismiss()
            if (retry != null) {
                retry()
            } else {
                onNavigateRoute(toast.targetRoute ?: "settings_network_logs")
            }
        }
        ToastActionType.OPEN_LOGS -> {
            controller.dismiss()
            onNavigateRoute("settings_network_logs")
        }
        ToastActionType.OPEN_FILES -> {
            controller.dismiss()
            onNavigateRoute("repo_explorer")
        }
        ToastActionType.OPEN_UPLOAD, ToastActionType.OPEN_STAGING -> {
            controller.dismiss()
            onNavigateRoute("upload")
        }
        ToastActionType.OPEN_DOWNLOADS -> {
            controller.dismiss()
            onNavigateRoute("downloads")
        }
        ToastActionType.OPEN_NOTIFICATION_SETTINGS -> {
            controller.dismiss()
            onNavigateRoute("settings_notifications")
        }
        ToastActionType.NONE -> {
            val route = toast.targetRoute
            controller.dismiss()
            if (!route.isNullOrBlank()) {
                onNavigateRoute(route)
            }
        }
    }
}

@Composable
fun ToastHost(
    controller: ToastController,
    configState: AppConfigEntity = LocalToastConfig.current,
    topPadding: Dp = 12.dp,
    bottomBarClearance: Dp = 76.dp,
    onActionTriggered: ((ToastMessage, ToastActionButton) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val toast = controller.currentToast
    val activeModalStackEmpty = controller.modalOverlayStack.isEmpty()

    // Native android.widget.Toast dispatcher (Native mode, Parallel mode, or Background/Critical fallback)
    LaunchedEffect(toast?.id, toast?.isLoading, configState.notificationStyleMode, configState.enableParallelNativeToast, configState.enableBackgroundCriticalNativeToast, controller.isAppInBackground) {
        val current = toast ?: return@LaunchedEffect
        if (shouldShowNativeSystemToast(configState, current, controller.isAppInBackground)) {
            val title = current.resolveTitle()
            val formatted = if (title.equals(current.message, ignoreCase = true)) {
                "AlisaGit: ${current.message}"
            } else {
                "AlisaGit • $title: ${current.message}"
            }
            val length = if (current.type == ToastType.ERROR) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            runCatching {
                Toast.makeText(context.applicationContext, formatted, length).show()
            }
        }
    }

    // Countdown progress tracker for floating non-native modes
    var countdownFraction by remember(toast?.id) { mutableFloatStateOf(1f) }
    val targetDurationMs = toast?.let { computeToastDurationMs(it, configState.notificationDurationMode) }
    val isPaused = controller.isIslandExpanded || controller.isClassicExpanded || controller.liquidDetailToast != null

    LaunchedEffect(toast?.id, toast?.isLoading, targetDurationMs, isPaused, configState.notificationStyleMode) {
        val current = toast ?: return@LaunchedEffect
        if (configState.notificationStyleMode == NotificationStyleMode.NATIVE && !configState.enableParallelNativeToast) {
            // Auto clear state after short native display
            delay(3500L)
            if (controller.currentToast?.id == current.id) controller.dismiss()
            return@LaunchedEffect
        }
        val duration = targetDurationMs ?: return@LaunchedEffect
        if (isPaused) return@LaunchedEffect
        val start = System.currentTimeMillis()
        while (true) {
            val elapsed = System.currentTimeMillis() - start
            val remainingRatio = (1f - elapsed.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            countdownFraction = remainingRatio
            if (elapsed >= duration) break
            delay(50L)
        }
        if (controller.currentToast?.id == current.id && !controller.isIslandExpanded && controller.liquidDetailToast == null) {
            controller.dismiss()
        }
    }

    val shouldRenderComposePopup = activeModalStackEmpty &&
        configState.enableFloatingToastEngine &&
        configState.notificationStyleMode != NotificationStyleMode.NATIVE

    if (shouldRenderComposePopup) {
        FloatingToastPopupContent(
            controller = controller,
            configState = configState,
            countdownFraction = countdownFraction,
            topPadding = topPadding,
            bottomBarClearance = bottomBarClearance,
            onActionTriggered = onActionTriggered
        )
    }

    // Liquid Bar Detail Bottom Sheet Drawer (also rendered cleanly at root)
    val detailToast = controller.liquidDetailToast
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val fallbackHandler = LocalToastActionHandler.current
    if (detailToast != null && activeModalStackEmpty) {
        LiquidNotificationDetailSheet(
            toast = detailToast,
            onDismiss = { controller.closeLiquidDetailSheet() },
            onTriggerHaptic = {
                if (configState.enableToastHaptic) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            },
            onExecuteAction = { act ->
                (onActionTriggered ?: fallbackHandler).invoke(detailToast, act)
            }
        )
    }
}

/**
 * Place inside any Compose Dialog ("Pilih Repositori", AlertDialog, etc.) so the floating toast
 * renders in the topmost Android Dialog window on top of open modals!
 */
@Composable
fun ModalToastOverlay(
    topPadding: Dp = 14.dp,
    bottomBarClearance: Dp = 18.dp
) {
    val controller = LocalToastController.current
    val configState = LocalToastConfig.current
    val actionHandler = LocalToastActionHandler.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    val hostToken = remember { controller.registerModalHost() }
    DisposableEffect(hostToken) {
        onDispose { controller.unregisterModalHost(hostToken) }
    }

    val isTopmostModal = controller.modalOverlayStack.lastOrNull() == hostToken
    val toast = controller.currentToast
    var countdownFraction by remember(toast?.id) { mutableFloatStateOf(1f) }
    val durationMs = toast?.let { computeToastDurationMs(it, configState.notificationDurationMode) }
    val isPaused = controller.isIslandExpanded || controller.isClassicExpanded || controller.liquidDetailToast != null

    LaunchedEffect(toast?.id, durationMs, isPaused, isTopmostModal) {
        if (!isTopmostModal || durationMs == null || isPaused || toast == null) return@LaunchedEffect
        val start = System.currentTimeMillis()
        while (true) {
            val elapsed = System.currentTimeMillis() - start
            countdownFraction = (1f - elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            if (elapsed >= durationMs) break
            delay(50L)
        }
    }

    if (isTopmostModal && configState.enableFloatingToastEngine && configState.notificationStyleMode != NotificationStyleMode.NATIVE) {
        FloatingToastPopupContent(
            controller = controller,
            configState = configState,
            countdownFraction = countdownFraction,
            topPadding = topPadding,
            bottomBarClearance = bottomBarClearance,
            onActionTriggered = actionHandler
        )
        val detailToast = controller.liquidDetailToast
        if (detailToast != null) {
            LiquidNotificationDetailSheet(
                toast = detailToast,
                onDismiss = { controller.closeLiquidDetailSheet() },
                onTriggerHaptic = {
                    if (configState.enableToastHaptic) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                },
                onExecuteAction = { act ->
                    actionHandler.invoke(detailToast, act)
                }
            )
        }
    }
}

@Composable
private fun FloatingToastPopupContent(
    controller: ToastController,
    configState: AppConfigEntity,
    countdownFraction: Float,
    topPadding: Dp,
    bottomBarClearance: Dp,
    onActionTriggered: ((ToastMessage, ToastActionButton) -> Unit)?
) {
    val palette = LocalKruzenPalette.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val fallbackHandler = LocalToastActionHandler.current
    val resolvedHandler = onActionTriggered ?: fallbackHandler
    val toast = controller.currentToast
    val position = configState.notificationPosition

    val triggerHaptic: () -> Unit = {
        if (configState.enableToastHaptic) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    val animatedCountdown by animateFloatAsState(
        targetValue = countdownFraction,
        animationSpec = tween(durationMillis = 80, easing = LinearEasing),
        label = "toast_countdown_bar"
    )

    if (toast != null) {
        val isBottom = position == NotificationPosition.BOTTOM
        Popup(
            alignment = if (isBottom) Alignment.BottomCenter else Alignment.TopCenter,
            properties = PopupProperties(
                focusable = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                clippingEnabled = false
            )
        ) {
            val containerModifier = if (isBottom) {
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 14.dp, end = 14.dp, bottom = bottomBarClearance)
            } else {
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 14.dp, end = 14.dp, top = topPadding)
            }

            val isExpandedIsland =
                configState.notificationStyleMode == NotificationStyleMode.ISLAND && controller.isIslandExpanded

            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(180)) + slideInVertically(
                    initialOffsetY = { if (isBottom) it else -it }
                ),
                exit = fadeOut(tween(150)) + slideOutVertically(
                    targetOffsetY = { if (isBottom) it else -it }
                ),
                modifier = if (isExpandedIsland) Modifier.fillMaxSize() else containerModifier
            ) {
                val spec = remember(toast.id, toast.type, toast.isLoading, palette.isDark) {
                    resolveNotificationVisualSpec(toast, palette)
                }
                val barCountdown = if (configState.notificationDurationMode == NotificationDurationMode.MANUAL) {
                    null
                } else {
                    animatedCountdown
                }

                Box(
                    modifier = if (isExpandedIsland) {
                        Modifier
                            .fillMaxSize()
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                controller.isIslandExpanded = false
                            }
                            .then(containerModifier)
                    } else {
                        Modifier.fillMaxWidth()
                    },
                    contentAlignment = if (isExpandedIsland) {
                        if (isBottom) Alignment.BottomCenter else Alignment.TopCenter
                    } else {
                        Alignment.Center
                    }
                ) {
                    when (configState.notificationStyleMode) {
                        NotificationStyleMode.ISLAND -> DynamicIslandNotification(
                            toast = toast,
                            spec = spec,
                            expanded = controller.isIslandExpanded,
                            showDetailedInfo = configState.enableToastDetailedInfo,
                            countdownProgress = barCountdown,
                            onToggleExpand = { controller.isIslandExpanded = !controller.isIslandExpanded },
                            onDismiss = { controller.dismiss() },
                            onTriggerHaptic = triggerHaptic,
                            onExecuteAction = { act -> resolvedHandler(toast, act) }
                        )

                        NotificationStyleMode.LIQUID -> LiquidBarNotification(
                            toast = toast,
                            spec = spec,
                            showDetailedInfo = configState.enableToastDetailedInfo,
                            countdownProgress = barCountdown,
                            onOpenDetailSheet = { controller.liquidDetailToast = toast },
                            onDismiss = { controller.dismiss() },
                            onTriggerHaptic = triggerHaptic
                        )

                        NotificationStyleMode.CLASSIC, NotificationStyleMode.NATIVE -> ClassicHeadsUpNotification(
                            toast = toast,
                            spec = spec,
                            expanded = controller.isClassicExpanded,
                            showDetailedInfo = configState.enableToastDetailedInfo,
                            position = position,
                            onSetExpanded = { controller.isClassicExpanded = it },
                            onTapPrimary = { primary ->
                                if (primary != null) {
                                    resolvedHandler(toast, primary)
                                } else {
                                    controller.dismiss()
                                }
                            },
                            onDismiss = { controller.dismiss() },
                            onTriggerHaptic = triggerHaptic,
                            onExecuteAction = { act -> resolvedHandler(toast, act) }
                        )
                    }
                }
            }
        }
    }
}
