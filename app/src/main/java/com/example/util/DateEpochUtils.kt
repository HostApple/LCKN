package com.example.util

import java.util.Calendar

object DateEpochUtils {
    private val SHORT_DAYS = arrayOf("THU", "FRI", "SAT", "SUN", "MON", "TUE", "WED")
    private val SHORT_MONTHS = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    fun todayEpochDay(): Long {
        val local = Calendar.getInstance()
        return toEpochDay(
            year = local.get(Calendar.YEAR),
            monthZeroBased = local.get(Calendar.MONTH),
            dayOfMonth = local.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Pure integer civil-to-days (Howard Hinnant algorithm) matching UTC epoch days
     * with zero Calendar/TimeZone/SimpleDateFormat allocations.
     */
    fun toEpochDay(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
        var y = year.toLong()
        val m = (monthZeroBased + 1).toLong()
        if (m <= 2L) y -= 1L
        val era = (if (y >= 0L) y else y - 399L) / 400L
        val yoe = y - era * 400L
        val doy = (153L * (m + if (m > 2L) -3L else 9L) + 2L) / 5L + dayOfMonth.toLong() - 1L
        val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy
        return era * 146097L + doe - 719468L
    }

    fun formatShortDate(epochDay: Long): String {
        val packed = civilFromDays(epochDay)
        val month = ((packed shr 8) and 0xFFL).toInt()
        val day = (packed and 0xFFL).toInt()
        return buildString(5) {
            appendTwoDigits(month)
            append('/')
            appendTwoDigits(day)
        }
    }

    fun formatFullDate(epochDay: Long): String {
        val packed = civilFromDays(epochDay)
        val year = (packed shr 16).toInt()
        val month = ((packed shr 8) and 0xFFL).toInt()
        val day = (packed and 0xFFL).toInt()
        return buildString(10) {
            append(year)
            append('-')
            appendTwoDigits(month)
            append('-')
            appendTwoDigits(day)
        }
    }

    fun formatShortDayOfWeek(epochDay: Long): String {
        val mod = ((epochDay % 7L) + 7L) % 7L
        return SHORT_DAYS[mod.toInt()]
    }

    /** Returns 0 = Sunday .. 6 = Saturday (1970-01-01 was Thursday = 4). */
    fun dayOfWeekSundayZero(epochDay: Long): Int {
        val mod = (((epochDay + 4L) % 7L) + 7L) % 7L
        return mod.toInt()
    }

    /** Returns 1..12 month number. */
    fun monthOfYear(epochDay: Long): Int {
        val packed = civilFromDays(epochDay)
        return ((packed shr 8) and 0xFFL).toInt()
    }

    fun formatShortMonth(epochDay: Long): String {
        val idx = (monthOfYear(epochDay) - 1).coerceIn(0, 11)
        return SHORT_MONTHS[idx]
    }

    private fun civilFromDays(epochDay: Long): Long {
        val z = epochDay + 719468L
        val era = (if (z >= 0L) z else z - 146096L) / 146097L
        val doe = z - era * 146097L
        val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = doy - (153L * mp + 2L) / 5L + 1L
        val m = mp + if (mp < 10L) 3L else -9L
        val year = y + if (m <= 2L) 1L else 0L
        return (year shl 16) or (m shl 8) or d
    }

    private fun StringBuilder.appendTwoDigits(value: Int) {
        if (value < 10) append('0')
        append(value)
    }
}
