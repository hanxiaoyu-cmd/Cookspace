package com.pico.cookassistant.domain

import kotlin.math.abs

object TimeFormat {
    fun formatClock(seconds: Int): String {
        val isNegative = seconds < 0
        val absSec = abs(seconds)
        val hrs = absSec / 3600
        val mins = (absSec % 3600) / 60
        val secs = absSec % 60
        val base = if (hrs > 0) {
            "%d:%02d:%02d".format(hrs, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
        return if (isNegative) "+$base" else base
    }

    fun formatHumanDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return when {
            mins == 0 -> "${secs}秒"
            secs == 0 -> "${mins}分钟"
            else -> "${mins}分${secs}秒"
        }
    }
}
