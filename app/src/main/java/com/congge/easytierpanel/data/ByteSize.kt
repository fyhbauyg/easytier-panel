package com.congge.easytierpanel.data

import java.util.Locale
import kotlin.math.abs

/** Parses and formats the human-readable byte counters returned by easytier-cli. */
object ByteSize {
    private val countPattern = Regex("""^\s*([+-]?\d+(?:\.\d+)?)\s*([A-Za-z]*)\s*$""")

    fun parse(raw: String?): Long? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text == "-") return null
        val match = countPattern.matchEntire(text) ?: return null
        val number = match.groupValues[1].toDoubleOrNull() ?: return null
        val multiplier = when (match.groupValues[2].lowercase(Locale.US)) {
            "", "b" -> 1.0
            "k", "kb", "kib" -> 1024.0
            "m", "mb", "mib" -> 1024.0 * 1024.0
            "g", "gb", "gib" -> 1024.0 * 1024.0 * 1024.0
            "t", "tb", "tib" -> 1024.0 * 1024.0 * 1024.0 * 1024.0
            else -> return null
        }
        val value = number * multiplier
        if (!value.isFinite() || value < 0.0) return null
        return value.toLong()
    }

    /** Formats a byte-per-second value with 1024-based units. */
    fun formatRate(bytesPerSecond: Double?): String {
        if (bytesPerSecond == null || !bytesPerSecond.isFinite()) return "—"
        val value = bytesPerSecond.coerceAtLeast(0.0)
        val units = arrayOf("B/s", "KB/s", "MB/s", "GB/s")
        var scaled = value
        var unit = 0
        while (scaled >= 1024.0 && unit < units.lastIndex) {
            scaled /= 1024.0
            unit++
        }
        val pattern = when {
            value == 0.0 -> "%.0f %s"
            scaled < 10.0 -> "%.2f %s"
            scaled < 100.0 -> "%.1f %s"
            else -> "%.0f %s"
        }
        return String.format(Locale.US, pattern, scaled, units[unit])
    }

    /** Short label for chart axes, e.g. 1.50 KB/s. Keeps the rate unit visible. */
    fun formatRateAxis(bytesPerSecond: Double): String {
        if (!bytesPerSecond.isFinite() || abs(bytesPerSecond) < 0.0001) return "0"
        return formatRate(bytesPerSecond)
    }

    fun formatBytes(bytes: Long?): String {
        if (bytes == null) return "—"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble().coerceAtLeast(0.0)
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        val pattern = if (unit == 0) "%.0f %s" else if (value < 10.0) "%.2f %s" else "%.1f %s"
        return String.format(Locale.US, pattern, value, units[unit])
    }

    fun formatLatency(ms: Double?): String {
        if (ms == null || !ms.isFinite()) return "—"
        val pattern = if (ms < 10.0) "%.2f ms" else "%.1f ms"
        return String.format(Locale.US, pattern, ms)
    }

    /** Peer packet loss is already a percentage number; null/dash stays an em dash. */
    fun formatLossPercent(percent: Double?): String {
        if (percent == null || !percent.isFinite()) return "—"
        val safe = percent.coerceAtLeast(0.0)
        return String.format(Locale.US, "%.1f%%", safe)
    }
}
