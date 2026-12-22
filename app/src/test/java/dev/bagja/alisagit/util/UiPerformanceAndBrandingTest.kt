package dev.bagja.alisagit.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiPerformanceAndBrandingTest {

    @Test
    fun allowedRefreshFpsSteps_matchesExactTenStepsRequested() {
        assertEquals(
            listOf(10, 24, 30, 60, 70, 80, 90, 100, 110, 120),
            ALLOWED_REFRESH_FPS_STEPS
        )
        assertEquals(10, ALLOWED_REFRESH_FPS_STEPS.size)
        assertEquals(60, DEFAULT_TARGET_REFRESH_FPS)
    }

    @Test
    fun snapToAllowedFps_andIndexConversion_workForAllBoundaryValues() {
        assertEquals(10, PerformancePolicyEngine.snapToAllowedFps(5))
        assertEquals(24, PerformancePolicyEngine.snapToAllowedFps(22))
        assertEquals(60, PerformancePolicyEngine.snapToAllowedFps(58))
        assertEquals(100, PerformancePolicyEngine.snapToAllowedFps(101))
        assertEquals(120, PerformancePolicyEngine.snapToAllowedFps(144))

        ALLOWED_REFRESH_FPS_STEPS.forEachIndexed { idx, fps ->
            assertEquals(idx, PerformancePolicyEngine.fpsIndexOf(fps))
            assertEquals(fps, PerformancePolicyEngine.fpsAtIndex(idx))
        }
        assertEquals(10, PerformancePolicyEngine.fpsAtIndex(-3))
        assertEquals(120, PerformancePolicyEngine.fpsAtIndex(99))
    }

    @Test
    fun computeEffectivePerformance_clampsSpeedAndPreservesSavedValueOnBatterySaver() {
        val lowBattery = PerformancePolicyEngine.computeEffectivePerformance(
            animationsEnabled = true,
            savedAnimationSpeed = 1.6f,
            targetFps = 120,
            autoPowerSaveEnabled = true,
            powerSaveThresholdPercent = 20,
            reduceBlurSaved = false,
            autoHideBarsEnabled = true,
            layoutDensityMode = "GRID",
            customAppName = "KruzenLab",
            appIconVariant = "NEON_CYBERPUNK",
            enableSplashScreen = true,
            batteryPercent = 15,
            systemPowerSaveActive = false
        )
        assertTrue(lowBattery.powerSaveActive)
        assertEquals(1.6f, lowBattery.savedAnimationSpeed, 0.001f)
        assertEquals(0f, lowBattery.effectiveAnimationScale, 0.001f)
        assertEquals(0, lowBattery.scaledDurationMs(300))
        assertTrue(lowBattery.effectiveReduceBlur)
        assertFalse(lowBattery.reduceBlurSaved)
        assertEquals(LayoutDensityMode.GRID, lowBattery.density)
        assertEquals("KruzenLab", lowBattery.appName)
        assertEquals(AppIconVariant.NEON_CYBERPUNK, lowBattery.iconVariant)

        val disabledAnims = PerformancePolicyEngine.computeEffectivePerformance(
            animationsEnabled = false,
            savedAnimationSpeed = 9.9f,
            targetFps = 90,
            autoPowerSaveEnabled = false,
            powerSaveThresholdPercent = 20,
            reduceBlurSaved = false,
            autoHideBarsEnabled = true,
            layoutDensityMode = "UNKNOWN",
            customAppName = "   ",
            appIconVariant = "UNKNOWN",
            enableSplashScreen = false,
            batteryPercent = 90,
            systemPowerSaveActive = false
        )
        assertEquals(MAX_ANIMATION_SPEED_SCALE, disabledAnims.savedAnimationSpeed, 0.001f)
        assertEquals(0f, disabledAnims.effectiveAnimationScale, 0.001f)
        assertEquals(0, disabledAnims.scaledDurationMs(250))
        assertEquals(LayoutDensityMode.NORMAL, disabledAnims.density)
        assertEquals("AlisaGit", disabledAnims.appName)
        assertEquals(AppIconVariant.DEFAULT_TEAL, disabledAnims.iconVariant)
    }

    @Test
    fun computeEffectivePerformance_systemPowerSaveAlsoOverridesWithoutMutation() {
        val sysSave = PerformancePolicyEngine.computeEffectivePerformance(
            animationsEnabled = true,
            savedAnimationSpeed = 0.0f, // clamps to 0.1f
            targetFps = 60,
            autoPowerSaveEnabled = true,
            powerSaveThresholdPercent = 15,
            reduceBlurSaved = false,
            autoHideBarsEnabled = true,
            layoutDensityMode = "COMPACT",
            customAppName = "AlisaGit",
            appIconVariant = "ANIME_ALYA",
            enableSplashScreen = true,
            batteryPercent = 85,
            systemPowerSaveActive = true
        )
        assertTrue(sysSave.powerSaveActive)
        assertEquals(MIN_ANIMATION_SPEED_SCALE, sysSave.savedAnimationSpeed, 0.001f)
        assertEquals(0f, sysSave.effectiveAnimationScale, 0.001f)
        assertTrue(sysSave.effectiveReduceBlur)
    }

    @Test
    fun resolveExclusiveMode_enforcesMutualExclusivityBetweenEdgeNotchAndFloatingPill() {
        assertEquals(
            ControlPanelMode.EDGE_NOTCH,
            PerformancePolicyEngine.resolveExclusiveMode(
                current = ControlPanelMode.FLOATING_PILL,
                toggledMode = ControlPanelMode.EDGE_NOTCH,
                turnOn = true
            )
        )
        assertEquals(
            ControlPanelMode.FLOATING_PILL,
            PerformancePolicyEngine.resolveExclusiveMode(
                current = ControlPanelMode.EDGE_NOTCH,
                toggledMode = ControlPanelMode.FLOATING_PILL,
                turnOn = true
            )
        )
        assertEquals(
            ControlPanelMode.NORMAL,
            PerformancePolicyEngine.resolveExclusiveMode(
                current = ControlPanelMode.EDGE_NOTCH,
                toggledMode = ControlPanelMode.EDGE_NOTCH,
                turnOn = false
            )
        )
        assertEquals(
            ControlPanelMode.FLOATING_PILL,
            PerformancePolicyEngine.resolveExclusiveMode(
                current = ControlPanelMode.FLOATING_PILL,
                toggledMode = ControlPanelMode.EDGE_NOTCH,
                turnOn = false
            )
        )
    }

    @Test
    fun perTabOverrides_encodeDecodeAndResolveCorrectly() {
        val overrides = mapOf(
            AdaptiveTabKeys.DASHBOARD to ControlPanelMode.EDGE_NOTCH,
            AdaptiveTabKeys.DOWNLOADS to ControlPanelMode.FLOATING_PILL
        )
        val encoded = PerformancePolicyEngine.encodePerTabOverrides(overrides)
        val parsed = PerformancePolicyEngine.parsePerTabOverrides(encoded)
        assertEquals(ControlPanelMode.EDGE_NOTCH, parsed[AdaptiveTabKeys.DASHBOARD])
        assertEquals(ControlPanelMode.FLOATING_PILL, parsed[AdaptiveTabKeys.DOWNLOADS])

        assertEquals(
            ControlPanelMode.FLOATING_PILL,
            PerformancePolicyEngine.resolveControlModeForTab(
                tabKey = AdaptiveTabKeys.DOWNLOADS,
                globalModeId = ControlPanelMode.NORMAL.id,
                perTabEnabled = true,
                perTabJson = encoded
            )
        )
        assertEquals(
            ControlPanelMode.NORMAL,
            PerformancePolicyEngine.resolveControlModeForTab(
                tabKey = AdaptiveTabKeys.DOWNLOADS,
                globalModeId = ControlPanelMode.NORMAL.id,
                perTabEnabled = false,
                perTabJson = encoded
            )
        )
        assertEquals(
            ControlPanelMode.EDGE_NOTCH,
            PerformancePolicyEngine.resolveControlModeForTab(
                tabKey = AdaptiveTabKeys.REPO_EXPLORER,
                globalModeId = ControlPanelMode.EDGE_NOTCH.id,
                perTabEnabled = true,
                perTabJson = encoded
            )
        )
    }

    @Test
    fun settingsMasterCatalog_filterCategoriesMatchesKeywordsAndReturnsAllOnBlank() {
        assertEquals(7, SettingsMasterCatalog.filterCategories("").size)
        assertEquals(7, SettingsMasterCatalog.filterCategories("   ").size)

        val fpsMatch = SettingsMasterCatalog.filterCategories("fps")
        assertTrue(fpsMatch.any { it.id == "notif_anim_perf" })

        val poniMatch = SettingsMasterCatalog.filterCategories("poni")
        assertTrue(poniMatch.any { it.id == "appearance_layout" })

        val storageMatch = SettingsMasterCatalog.filterCategories("otg")
        assertTrue(storageMatch.any { it.id == "storage_cache_db" })

        val pingMatch = SettingsMasterCatalog.filterCategories("401")
        assertTrue(pingMatch.any { it.id == "account_session" })
        assertTrue(pingMatch.any { it.id == "network_logs_diag" })

        val turboConnMatch = SettingsMasterCatalog.filterCategories("5x")
        assertTrue(turboConnMatch.any { it.id == "notif_anim_perf" })

        val turboBufferMatch = SettingsMasterCatalog.filterCategories("512")
        assertTrue(turboBufferMatch.any { it.id == "notif_anim_perf" })

        val accelMatch = SettingsMasterCatalog.filterCategories("100%")
        assertTrue(accelMatch.any { it.id == "notif_anim_perf" })

        val pacerMatch = SettingsMasterCatalog.filterCategories("pacer")
        assertTrue(pacerMatch.any { it.id == "extra_experimental" })

        val cooldownMatch = SettingsMasterCatalog.filterCategories("cooldown")
        assertTrue(cooldownMatch.any { it.id == "extra_experimental" })

        val txtMatch = SettingsMasterCatalog.filterCategories("txt")
        assertTrue(txtMatch.any { it.id == "extra_experimental" })

        assertTrue(SettingsMasterCatalog.filterCategories("zzznonexistent").isEmpty())
    }
}
