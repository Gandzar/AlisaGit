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

        val tabMatch = SettingsMasterCatalog.filterCategories("accordion")
        assertTrue(tabMatch.any { it.id == "appearance_layout" })

        assertTrue(SettingsMasterCatalog.filterCategories("zzznonexistent").isEmpty())
    }

    @Test
    fun settingsLayoutEnums_defaultToTabTopShortAndFallbackSafely() {
        assertEquals(SettingsLayoutMode.TAB, SettingsLayoutMode.fromId(null))
        assertEquals(SettingsLayoutMode.TAB, SettingsLayoutMode.fromId(""))
        assertEquals(SettingsLayoutMode.TAB, SettingsLayoutMode.fromId("unknown"))
        assertEquals(SettingsLayoutMode.TAB, SettingsLayoutMode.fromId("tab"))
        assertEquals(SettingsLayoutMode.ACCORDION, SettingsLayoutMode.fromId("accordion"))
        assertEquals(SettingsLayoutMode.ACCORDION, SettingsLayoutMode.fromId("ACCORDION"))

        assertEquals(SettingsTabPosition.TOP, SettingsTabPosition.fromId(null))
        assertEquals(SettingsTabPosition.TOP, SettingsTabPosition.fromId("middle"))
        assertEquals(SettingsTabPosition.BOTTOM, SettingsTabPosition.fromId("bottom"))

        assertEquals(SettingsTabLabelStyle.SHORT, SettingsTabLabelStyle.fromId(null))
        assertEquals(SettingsTabLabelStyle.SHORT, SettingsTabLabelStyle.fromId("invalid"))
        assertEquals(SettingsTabLabelStyle.FULL, SettingsTabLabelStyle.fromId("full"))

        val defaultConfig = dev.bagja.alisagit.data.database.AppConfigEntity()
        assertEquals("TAB", defaultConfig.settingsLayoutMode)
        assertEquals("TOP", defaultConfig.settingsTabPosition)
        assertTrue(defaultConfig.settingsTabShowIcons)
        assertTrue(defaultConfig.settingsTabShowBadges)
        assertEquals("SHORT", defaultConfig.settingsTabLabelStyle)
        assertTrue(defaultConfig.settingsTabSwipeEnabled)

        assertEquals(7, SettingsMasterCatalog.categories.size)
        assertTrue(SettingsMasterCatalog.categories.all { it.shortLabel.isNotBlank() && it.shortLabel.length <= 12 })
    }

    @Test
    fun bandwidthLimiter_sliderRoundtripIndependenceAndFormattingWork() {
        // 10 kbps at left edge, Unlimited at right edge
        assertEquals(BandwidthLimiter.MIN_LIMIT_KBPS, BandwidthLimiter.sliderToKbps(0f))
        assertEquals(BandwidthLimiter.UNLIMITED_KBPS, BandwidthLimiter.sliderToKbps(1f))
        assertEquals(BandwidthLimiter.UNLIMITED_KBPS, BandwidthLimiter.sliderToKbps(0.98f))
        assertEquals(1f, BandwidthLimiter.kbpsToSlider(BandwidthLimiter.UNLIMITED_KBPS), 0.001f)
        assertEquals(0f, BandwidthLimiter.kbpsToSlider(10), 0.001f)

        // Normalization
        assertEquals(BandwidthLimiter.UNLIMITED_KBPS, BandwidthLimiter.normalizeLimitKbps(0))
        assertEquals(BandwidthLimiter.UNLIMITED_KBPS, BandwidthLimiter.normalizeLimitKbps(-5))
        assertEquals(BandwidthLimiter.MIN_LIMIT_KBPS, BandwidthLimiter.normalizeLimitKbps(3))
        assertEquals(BandwidthLimiter.MAX_FINITE_LIMIT_KBPS, BandwidthLimiter.normalizeLimitKbps(500_000))

        // Mid-range roundtrip check
        val midPresets = listOf(10, 64, 128, 512, 2_000, 10_000, 50_000)
        midPresets.forEach { preset ->
            val slider = BandwidthLimiter.kbpsToSlider(preset)
            val decoded = BandwidthLimiter.sliderToKbps(slider)
            assertTrue("Expected decoded $decoded close to $preset", kotlin.math.abs(decoded - preset) <= preset * 0.15)
        }

        // Complete independence between Download and Upload limits
        BandwidthLimiter.updateDownloadLimit(enabled = true, kbps = 128)
        BandwidthLimiter.updateUploadLimit(enabled = false, kbps = 512)
        assertEquals(128, BandwidthLimiter.activeDownloadLimitKbps())
        assertEquals(BandwidthLimiter.UNLIMITED_KBPS, BandwidthLimiter.activeUploadLimitKbps())

        BandwidthLimiter.updateDownloadLimit(enabled = false, kbps = 128)
        BandwidthLimiter.updateUploadLimit(enabled = true, kbps = 256)
        assertEquals(BandwidthLimiter.UNLIMITED_KBPS, BandwidthLimiter.activeDownloadLimitKbps())
        assertEquals(256, BandwidthLimiter.activeUploadLimitKbps())

        // Reset clean state
        BandwidthLimiter.updateUploadLimit(enabled = false, kbps = 0)
        assertEquals(BandwidthLimiter.UNLIMITED_KBPS, BandwidthLimiter.activeUploadLimitKbps())

        // Dual-unit labels
        assertTrue(BandwidthLimiter.formatBandwidthLabel(0).contains("Unlimited"))
        assertTrue(BandwidthLimiter.formatBandwidthLabel(10).contains("10 kbps"))
        assertTrue(BandwidthLimiter.formatBandwidthLabel(10).contains("KB/s"))
        assertTrue(BandwidthLimiter.formatBandwidthLabel(2_000).contains("2 Mbps"))

        // Search catalog coverage
        assertTrue(SettingsMasterCatalog.filterCategories("unlimited").any { it.id == "notif_anim_perf" })
        assertTrue(SettingsMasterCatalog.filterCategories("kbps").any { it.id == "notif_anim_perf" })
        assertTrue(SettingsMasterCatalog.filterCategories("heap").any { it.id == "notif_anim_perf" })

        val defaultConfig = dev.bagja.alisagit.data.database.AppConfigEntity()
        assertFalse(defaultConfig.enableFloatingRamDebug)
        assertFalse(defaultConfig.enableDownloadSpeedLimit)
        assertFalse(defaultConfig.enableUploadSpeedLimit)
        assertEquals(0, defaultConfig.downloadSpeedLimitKbps)
        assertEquals(0, defaultConfig.uploadSpeedLimitKbps)
    }
}
