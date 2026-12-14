package com.congge.easytierpanel.data

import android.content.Context
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

/** User-tunable foreground sampler and chart history settings. */
data class SamplingSettings(
    val intervalMs: Int = DEFAULT_INTERVAL_MS,
    val maxPoints: Int = DEFAULT_MAX_POINTS,
) {
    val windowMillis: Long get() = intervalMs.toLong() * maxPoints

    /** X-axis caption for the full rolling window, e.g. "-120 秒". */
    fun windowLabel(): String {
        val seconds = windowMillis / 1000.0
        val whole = abs(seconds - floor(seconds)) < 0.0001
        val text = when {
            whole -> String.format(Locale.US, "%.0f", seconds)
            seconds >= 100.0 -> String.format(Locale.US, "%.0f", seconds)
            else -> String.format(Locale.US, "%.1f", seconds).trimEnd('0').trimEnd('.')
        }
        return "-$text 秒"
    }

    /** Small live badge on the network-status card. */
    fun intervalChipLabel(): String {
        if (intervalMs < 1000) return "每 $intervalMs ms 采样"
        val seconds = intervalMs / 1000.0
        val number = if (abs(seconds - floor(seconds)) < 0.0001) {
            String.format(Locale.US, "%.0f", seconds)
        } else {
            String.format(Locale.US, "%.1f", seconds).trimEnd('0').trimEnd('.')
        }
        return "每 $number 秒采样"
    }

    companion object {
        const val MIN_INTERVAL_MS = 16
        const val MAX_INTERVAL_MS = 5_000
        const val MIN_POINTS = 10
        const val MAX_POINTS = 2_000
        const val DEFAULT_INTERVAL_MS = 2_000
        const val DEFAULT_MAX_POINTS = 120

        fun sanitize(intervalMs: Int?, maxPoints: Int?): SamplingSettings = SamplingSettings(
            intervalMs = intervalMs?.coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS) ?: DEFAULT_INTERVAL_MS,
            maxPoints = maxPoints?.coerceIn(MIN_POINTS, MAX_POINTS) ?: DEFAULT_MAX_POINTS,
        )

        /** Strict numeric validation for the settings dialog; never silently clamps user input. */
        fun parseInputs(intervalText: String, pointsText: String): SamplingParseResult {
            val interval = intervalText.trim().toIntOrNull()
                ?: return SamplingParseResult(null, "采样率请输入整数，范围 $MIN_INTERVAL_MS ~ $MAX_INTERVAL_MS ms")
            if (interval !in MIN_INTERVAL_MS..MAX_INTERVAL_MS) {
                return SamplingParseResult(null, "采样率间隔需在 $MIN_INTERVAL_MS ~ $MAX_INTERVAL_MS ms 之间")
            }
            val points = pointsText.trim().toIntOrNull()
                ?: return SamplingParseResult(null, "采样点请输入整数，范围 $MIN_POINTS ~ $MAX_POINTS")
            if (points !in MIN_POINTS..MAX_POINTS) {
                return SamplingParseResult(null, "曲线采样点需在 $MIN_POINTS ~ $MAX_POINTS 之间")
            }
            return SamplingParseResult(SamplingSettings(interval, points), null)
        }
    }
}

data class SamplingParseResult(
    val settings: SamplingSettings?,
    val error: String?,
)

/** SharedPreferences-backed; survives process restarts and same-signature app updates. */
class SamplingSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SamplingSettings {
        val interval = prefs.getInt(KEY_INTERVAL, SamplingSettings.DEFAULT_INTERVAL_MS)
        val points = prefs.getInt(KEY_POINTS, SamplingSettings.DEFAULT_MAX_POINTS)
        return SamplingSettings.sanitize(interval, points)
    }

    fun save(settings: SamplingSettings) {
        val safe = SamplingSettings.sanitize(settings.intervalMs, settings.maxPoints)
        prefs.edit()
            .putInt(KEY_INTERVAL, safe.intervalMs)
            .putInt(KEY_POINTS, safe.maxPoints)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "easytier_panel_settings"
        const val KEY_INTERVAL = "sample_interval_ms"
        const val KEY_POINTS = "max_history_points"
    }
}
