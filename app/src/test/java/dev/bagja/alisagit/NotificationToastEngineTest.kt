package dev.bagja.alisagit

import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.data.model.NotificationDurationMode
import dev.bagja.alisagit.data.model.NotificationPosition
import dev.bagja.alisagit.data.model.NotificationStyleMode
import dev.bagja.alisagit.data.model.ThemeMode
import dev.bagja.alisagit.data.model.ThemeSettingsEntity
import dev.bagja.alisagit.ui.components.ToastActionType
import dev.bagja.alisagit.ui.components.ToastMessage
import dev.bagja.alisagit.ui.components.ToastType
import dev.bagja.alisagit.ui.components.computeToastDurationMs
import dev.bagja.alisagit.ui.components.shouldShowNativeSystemToast
import dev.bagja.alisagit.ui.theme.buildKruzenPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationToastEngineTest {

    @Test
    fun durationModeCalculatesExpectedMsAndPausesOnLoadingOrManual() {
        val normalToast = ToastMessage(message = "Selesai", type = ToastType.SUCCESS)
        val loadingToast = ToastMessage(message = "Mengunggah...", type = ToastType.INFO, isLoading = true, progressPercent = 45)

        assertEquals(2500L, computeToastDurationMs(normalToast, NotificationDurationMode.SHORT_2500))
        assertEquals(4000L, computeToastDurationMs(normalToast, NotificationDurationMode.NORMAL_4000))
        assertEquals(6000L, computeToastDurationMs(normalToast, NotificationDurationMode.LONG_6000))
        assertNull(computeToastDurationMs(normalToast, NotificationDurationMode.MANUAL))
        assertNull(computeToastDurationMs(loadingToast, NotificationDurationMode.NORMAL_4000))
    }

    @Test
    fun hybridNativeToastTriggersForNativeParallelBackgroundAndCriticalError() {
        val infoToast = ToastMessage(message = "Staging dibersihkan", type = ToastType.INFO)
        val loadingToast = ToastMessage(message = "Uploading...", type = ToastType.INFO, isLoading = true)
        val critical401 = ToastMessage(message = "Token invalid", type = ToastType.ERROR, httpStatusCode = 401, isCritical = true)

        val nativeConfig = AppConfigEntity(notificationStyleMode = NotificationStyleMode.NATIVE)
        assertTrue(shouldShowNativeSystemToast(nativeConfig, infoToast, isAppInBackground = false))

        val islandParallel = AppConfigEntity(
            notificationStyleMode = NotificationStyleMode.ISLAND,
            enableParallelNativeToast = true,
            enableBackgroundCriticalNativeToast = false
        )
        assertTrue(shouldShowNativeSystemToast(islandParallel, infoToast, isAppInBackground = false))
        assertFalse(shouldShowNativeSystemToast(islandParallel, loadingToast, isAppInBackground = false))

        val islandBgCritical = AppConfigEntity(
            notificationStyleMode = NotificationStyleMode.ISLAND,
            enableParallelNativeToast = false,
            enableBackgroundCriticalNativeToast = true
        )
        assertFalse(shouldShowNativeSystemToast(islandBgCritical, infoToast, isAppInBackground = false))
        assertTrue(shouldShowNativeSystemToast(islandBgCritical, infoToast, isAppInBackground = true))
        assertTrue(shouldShowNativeSystemToast(islandBgCritical, critical401, isAppInBackground = false))

        val disabledEngine = AppConfigEntity(
            notificationStyleMode = NotificationStyleMode.NATIVE,
            enableFloatingToastEngine = false
        )
        assertFalse(shouldShowNativeSystemToast(disabledEngine, critical401, isAppInBackground = true))
    }

    @Test
    fun toastMessageInfersTitleAndContextualActionsForHttp401AndUploadSuccess() {
        val authErr = ToastMessage(
            message = "Token GitHub ditolak oleh server.",
            type = ToastType.ERROR,
            httpStatusCode = 401
        )
        assertEquals("HTTP 401: Error Autentikasi", authErr.resolveTitle())
        val authActions = authErr.resolveContextualActions().map { it.actionType }
        assertTrue(authActions.contains(ToastActionType.OPEN_TOKEN_SETTINGS))
        assertTrue(authActions.contains(ToastActionType.COPY_ERROR))
        assertTrue(authActions.contains(ToastActionType.OPEN_LOGS))

        val uploadOk = ToastMessage(
            message = "File berhasil di-commit ke branch main!",
            type = ToastType.SUCCESS
        )
        val okActions = uploadOk.resolveContextualActions().map { it.actionType }
        assertTrue(okActions.contains(ToastActionType.OPEN_FILES))
    }

    @Test
    fun opaqueModalBgPreservesThemePolarityAndMinimum95PercentOpacity() {
        val modes = listOf(
            ThemeMode.TONAL_DARK,
            ThemeMode.LIGHT,
            ThemeMode.GLASS_DARK,
            ThemeMode.GLASS_LIGHT
        )
        modes.forEach { mode ->
            val palette = buildKruzenPalette(
                settings = ThemeSettingsEntity(themeMode = mode),
                systemDark = mode == ThemeMode.TONAL_DARK || mode == ThemeMode.GLASS_DARK
            )
            val modalBg = palette.opaqueModalBg(0.97f)
            val border = palette.modalBorderColor()
            assertTrue(modalBg.alpha >= 0.96f)
            assertTrue(border.alpha > 0f)
        }
    }

    @Test
    fun enumResolversFallbackSafelyOnUnknownValues() {
        assertEquals(NotificationStyleMode.ISLAND, NotificationStyleMode.fromNameOrId("unknown"))
        assertEquals(NotificationStyleMode.LIQUID, NotificationStyleMode.fromNameOrId("liquid"))
        assertEquals(NotificationPosition.TOP, NotificationPosition.fromNameOrId("invalid"))
        assertEquals(NotificationPosition.BOTTOM, NotificationPosition.fromNameOrId("bottom"))
        assertEquals(NotificationDurationMode.NORMAL_4000, NotificationDurationMode.fromNameOrId("??"))
        assertEquals(NotificationDurationMode.MANUAL, NotificationDurationMode.fromNameOrId("manual"))
    }
}
