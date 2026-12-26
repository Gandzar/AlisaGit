package dev.bagja.alisagit.util

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Exact 10-step target refresh rate options requested by the user.
 */
val ALLOWED_REFRESH_FPS_STEPS: List<Int> = listOf(10, 24, 30, 60, 70, 80, 90, 100, 110, 120)

val APP_NAME_PRESETS: List<String> = listOf(
    "AlisaGit",
    "KruzenLab",
    "GNZ Dev",
    "Alisa Cloud",
    "GitPocket"
)

const val MIN_ANIMATION_SPEED_SCALE = 0.1f
const val MAX_ANIMATION_SPEED_SCALE = 2.0f
const val DEFAULT_ANIMATION_SPEED_SCALE = 1.0f
const val DEFAULT_TARGET_REFRESH_FPS = 60
const val MIN_BATTERY_THRESHOLD = 5
const val MAX_BATTERY_THRESHOLD = 50
const val DEFAULT_BATTERY_THRESHOLD = 20

enum class LayoutDensityMode(val id: String, val label: String, val shortDesc: String) {
    COMPACT("COMPACT", "Compact", "1 baris minimalis & padding rapat"),
    NORMAL("NORMAL", "Biasa", "Seimbang (judul, info ringkas & aksi utama)"),
    DETAILED("DETAILED", "Ramai", "Info lengkap, badge ekstensi & semua tombol"),
    GRID("GRID", "Grid", "Kartu galeri 2 kolom (potret) / 3 kolom (lanskap)");

    companion object {
        fun fromId(id: String?): LayoutDensityMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NORMAL
        }
    }
}

enum class AppIconVariant(val id: String, val label: String, val tagline: String) {
    DEFAULT_TEAL("DEFAULT_TEAL", "Default Teal", "Segar & modern"),
    DARK_GLASS("DARK_GLASS", "Dark Glass", "Kaca gelap elegan"),
    NEON_CYBERPUNK("NEON_CYBERPUNK", "Neon Cyberpunk", "Kontras sian-magenta"),
    MINIMAL_WHITE("MINIMAL_WHITE", "Minimalis Putih", "Bersih & presisi"),
    ANIME_ALYA("ANIME_ALYA", "Anime / Alya", "Pastel perak-biru"),
    SAGE_CLASSIC("SAGE_CLASSIC", "Sage Classic", "Hijau sage tenang");

    companion object {
        fun fromId(id: String?): AppIconVariant {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEFAULT_TEAL
        }
    }
}

enum class ControlPanelMode(val id: String, val label: String, val shortDesc: String) {
    NORMAL("NORMAL", "Normal", "Panel kontrol tampil langsung di atas daftar"),
    EDGE_NOTCH("EDGE_NOTCH", "Poni Samping", "Kapsul kaca vertikal tipis di tepi layar"),
    FLOATING_PILL("FLOATING_PILL", "Tombol Melayang", "Pil melayang bebas geser + Bottom Sheet");

    companion object {
        fun fromId(id: String?): ControlPanelMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NORMAL
        }
    }
}

enum class EdgeNotchSide(val id: String, val label: String) {
    LEFT("LEFT", "Tepi Kiri"),
    RIGHT("RIGHT", "Tepi Kanan");

    companion object {
        fun fromId(id: String?): EdgeNotchSide {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: RIGHT
        }
    }
}

enum class SettingsLayoutMode(val id: String, val label: String, val shortLabel: String, val shortDesc: String) {
    TAB("TAB", "Mode Tab (Default)", "Tab", "Setiap Master Menu menjadi tab fokus yang bisa digeser"),
    ACCORDION("ACCORDION", "Mode Daftar Awal", "Daftar", "Daftar kartu vertikal buka/tutup (Accordion klasik)");

    companion object {
        fun fromId(id: String?): SettingsLayoutMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: TAB
        }
    }
}

enum class SettingsTabPosition(val id: String, val label: String) {
    TOP("TOP", "Atas"),
    BOTTOM("BOTTOM", "Bawah");

    companion object {
        fun fromId(id: String?): SettingsTabPosition {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: TOP
        }
    }
}

enum class SettingsTabLabelStyle(val id: String, val label: String) {
    SHORT("SHORT", "Ringkas"),
    FULL("FULL", "Nama Penuh");

    companion object {
        fun fromId(id: String?): SettingsTabLabelStyle {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SHORT
        }
    }
}

enum class PerformancePreset(
    val id: String,
    val label: String,
    val animEnabled: Boolean,
    val animSpeed: Float,
    val targetFps: Int,
    val reduceBlur: Boolean,
    val autoPowerSave: Boolean
) {
    MAXIMAL(
        id = "MAXIMAL",
        label = "Maksimal (Blur + 120Hz)",
        animEnabled = true,
        animSpeed = 1.0f,
        targetFps = 120,
        reduceBlur = false,
        autoPowerSave = false
    ),
    BALANCED(
        id = "BALANCED",
        label = "Seimbang",
        animEnabled = true,
        animSpeed = 1.0f,
        targetFps = 60,
        reduceBlur = false,
        autoPowerSave = true
    ),
    BATTERY_SAVER(
        id = "BATTERY_SAVER",
        label = "Hemat Baterai",
        animEnabled = false,
        animSpeed = 0.1f,
        targetFps = 24,
        reduceBlur = true,
        autoPowerSave = true
    )
}

/**
 * 5 main tab keys that share the unified AdaptiveControlPanelHost wrapper.
 */
object AdaptiveTabKeys {
    const val DASHBOARD = "dashboard"
    const val DOWNLOADS = "downloads"
    const val CICD_MONITOR = "cicd"
    const val WORKFLOWS = "workflows"
    const val REPO_EXPLORER = "files"

    val all: List<Pair<String, String>> = listOf(
        DASHBOARD to "Dashboard",
        DOWNLOADS to "Artifak & Unduhan",
        CICD_MONITOR to "Actions & CI/CD",
        WORKFLOWS to "Workflows & Releases",
        REPO_EXPLORER to "Cloud File Manager"
    )
}

data class EffectivePerformanceState(
    val animationsEnabled: Boolean = true,
    val savedAnimationSpeed: Float = DEFAULT_ANIMATION_SPEED_SCALE,
    val effectiveAnimationScale: Float = DEFAULT_ANIMATION_SPEED_SCALE,
    val targetFps: Int = DEFAULT_TARGET_REFRESH_FPS,
    val frameIntervalMs: Long = 16L,
    val reduceBlurSaved: Boolean = false,
    val effectiveReduceBlur: Boolean = false,
    val autoPowerSaveEnabled: Boolean = true,
    val powerSaveThresholdPercent: Int = DEFAULT_BATTERY_THRESHOLD,
    val powerSaveActive: Boolean = false,
    val batteryPercent: Int? = null,
    val systemPowerSaveActive: Boolean = false,
    val autoHideBarsEnabled: Boolean = true,
    val density: LayoutDensityMode = LayoutDensityMode.NORMAL,
    val appName: String = "AlisaGit",
    val iconVariant: AppIconVariant = AppIconVariant.DEFAULT_TEAL,
    val showSplash: Boolean = true
) {
    /**
     * Scales a base duration in milliseconds by the effective animation scale.
     * Note: larger speed multiplier (e.g. 2.0x) = snappier/faster animation (base / 2.0).
     * When effectiveAnimationScale <= 0f (animations off or battery saver active), returns 0ms.
     */
    fun scaledDurationMs(baseMs: Int): Int {
        if (baseMs <= 0) return 0
        if (!animationsEnabled || effectiveAnimationScale <= 0f) return 0
        return (baseMs / effectiveAnimationScale).roundToInt().coerceIn(20, 1800)
    }

    /**
     * Effective frame-aligned duration respecting the user's selected FPS cap.
     */
    fun fpsAlignedDurationMs(baseMs: Int): Int {
        val scaled = scaledDurationMs(baseMs)
        if (scaled == 0) return 0
        val step = frameIntervalMs.toInt().coerceAtLeast(8)
        return ((scaled + step / 2) / step).coerceAtLeast(1) * step
    }
}

object PerformancePolicyEngine {

    private val gson = Gson()
    private val mapType = object : TypeToken<Map<String, String>>() {}.type

    fun snapToAllowedFps(fps: Int): Int {
        return ALLOWED_REFRESH_FPS_STEPS.minByOrNull { abs(it - fps) } ?: DEFAULT_TARGET_REFRESH_FPS
    }

    fun fpsIndexOf(fps: Int): Int {
        val snapped = snapToAllowedFps(fps)
        return ALLOWED_REFRESH_FPS_STEPS.indexOf(snapped).coerceAtLeast(0)
    }

    fun fpsAtIndex(index: Int): Int {
        return ALLOWED_REFRESH_FPS_STEPS[index.coerceIn(0, ALLOWED_REFRESH_FPS_STEPS.lastIndex)]
    }

    fun clampAnimationSpeed(scale: Float): Float {
        if (scale.isNaN() || scale.isInfinite()) return DEFAULT_ANIMATION_SPEED_SCALE
        return ((scale.coerceIn(MIN_ANIMATION_SPEED_SCALE, MAX_ANIMATION_SPEED_SCALE) * 10f).roundToInt()) / 10f
    }

    fun clampBatteryThreshold(percent: Int): Int {
        return percent.coerceIn(MIN_BATTERY_THRESHOLD, MAX_BATTERY_THRESHOLD)
    }

    fun computeEffectivePerformance(
        animationsEnabled: Boolean,
        savedAnimationSpeed: Float,
        targetFps: Int,
        autoPowerSaveEnabled: Boolean,
        powerSaveThresholdPercent: Int,
        reduceBlurSaved: Boolean,
        autoHideBarsEnabled: Boolean,
        layoutDensityMode: String,
        customAppName: String,
        appIconVariant: String,
        enableSplashScreen: Boolean,
        batteryPercent: Int?,
        systemPowerSaveActive: Boolean
    ): EffectivePerformanceState {
        val clampedSpeed = clampAnimationSpeed(savedAnimationSpeed)
        val clampedThreshold = clampBatteryThreshold(powerSaveThresholdPercent)
        val snappedFps = snapToAllowedFps(targetFps)
        val isLowBattery = batteryPercent != null && batteryPercent in 0..clampedThreshold
        val powerSaveActive = autoPowerSaveEnabled && (systemPowerSaveActive || isLowBattery)

        val effectiveAnimScale = when {
            !animationsEnabled -> 0f
            powerSaveActive -> 0f
            else -> clampedSpeed
        }
        val effectiveReduceBlur = reduceBlurSaved || powerSaveActive
        val effectiveFps = if (powerSaveActive && snappedFps > 30) 30 else snappedFps
        val frameIntervalMs = (1000L / effectiveFps.coerceAtLeast(10)).coerceAtLeast(8L)

        return EffectivePerformanceState(
            animationsEnabled = animationsEnabled,
            savedAnimationSpeed = clampedSpeed,
            effectiveAnimationScale = effectiveAnimScale,
            targetFps = snappedFps,
            frameIntervalMs = frameIntervalMs,
            reduceBlurSaved = reduceBlurSaved,
            effectiveReduceBlur = effectiveReduceBlur,
            autoPowerSaveEnabled = autoPowerSaveEnabled,
            powerSaveThresholdPercent = clampedThreshold,
            powerSaveActive = powerSaveActive,
            batteryPercent = batteryPercent,
            systemPowerSaveActive = systemPowerSaveActive,
            autoHideBarsEnabled = autoHideBarsEnabled,
            density = LayoutDensityMode.fromId(layoutDensityMode),
            appName = customAppName.trim().ifBlank { "AlisaGit" }.take(24),
            iconVariant = AppIconVariant.fromId(appIconVariant),
            showSplash = enableSplashScreen
        )
    }

    /**
     * Enforces mutual exclusivity between EDGE_NOTCH and FLOATING_PILL.
     * Turning EDGE_NOTCH ON turns FLOATING_PILL OFF, and vice versa.
     */
    fun resolveExclusiveMode(
        current: ControlPanelMode,
        toggledMode: ControlPanelMode,
        turnOn: Boolean
    ): ControlPanelMode {
        return when {
            !turnOn && current == toggledMode -> ControlPanelMode.NORMAL
            turnOn -> toggledMode
            else -> current
        }
    }

    fun parsePerTabOverrides(json: String?): Map<String, ControlPanelMode> {
        if (json.isNullOrBlank() || json.trim() == "{}") return emptyMap()
        return runCatching {
            val raw: Map<String, String> = gson.fromJson(json, mapType) ?: emptyMap()
            raw.mapValues { (_, v) -> ControlPanelMode.fromId(v) }
        }.getOrDefault(emptyMap())
    }

    fun encodePerTabOverrides(overrides: Map<String, ControlPanelMode>): String {
        return runCatching {
            gson.toJson(overrides.mapValues { (_, v) -> v.id })
        }.getOrDefault("{}")
    }

    fun resolveControlModeForTab(
        tabKey: String,
        globalModeId: String,
        perTabEnabled: Boolean,
        perTabJson: String
    ): ControlPanelMode {
        val globalMode = ControlPanelMode.fromId(globalModeId)
        if (!perTabEnabled) return globalMode
        val map = parsePerTabOverrides(perTabJson)
        return map[tabKey] ?: globalMode
    }
}

/**
 * Reads live device battery percentage and Android Battery Saver state without extra permissions.
 */
fun readBatteryStatus(context: Context): Pair<Int?, Boolean> {
    val batteryLevel: Int? = runCatching {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        if (cap in 0..100) {
            cap
        } else {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else null
        }
    }.getOrNull()

    val isSystemPowerSave: Boolean = runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }.getOrDefault(false)

    return batteryLevel to isSystemPowerSave
}
