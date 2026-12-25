package io.github.herotux.shwen.ui

import android.icu.util.PersianCalendar
import java.util.Locale
import java.util.TimeZone

/** Persian-calendar date conversion backed by Android ICU (API 24+). */
object ShwenPersianDate {
    private val zone = TimeZone.getTimeZone("UTC")
    private val locale = Locale("fa", "IR")

    fun formatEpochDay(epochDay: Long?): String {
        if (epochDay == null) return ""
        val calendar = PersianCalendar(zone, locale).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY + MILLIS_PER_DAY / 2
        }
        return "%04d/%02d/%02d".format(
            Locale.ROOT,
            calendar.get(PersianCalendar.YEAR),
            calendar.get(PersianCalendar.MONTH) + 1,
            calendar.get(PersianCalendar.DAY_OF_MONTH)
        ).map { digit -> if (digit in '0'..'9') ('۰'.code + digit.code - '0'.code).toChar() else digit }.joinToString("")
    }

    fun parseToEpochDay(input: String): Long? {
        val normalized = input.trim()
            .replace('٫', '.')
            .replace('／', '/')
            .map { ch ->
                when (ch) {
                    in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
                    in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
                    else -> ch
                }
            }.joinToString("")
        if (normalized.isBlank()) return null
        val parts = normalized.split('/')
        require(parts.size == 3) { "تاریخ را به شکل سال/ماه/روز وارد کن." }
        val year = parts[0].toInt()
        val month = parts[1].toInt()
        val day = parts[2].toInt()
        require(year in 1200..1600 && month in 1..12 && day in 1..31) { "تاریخ شمسی معتبر نیست." }
        val calendar = PersianCalendar(zone, locale).apply {
            isLenient = false
            clear()
            set(PersianCalendar.YEAR, year)
            set(PersianCalendar.MONTH, month - 1)
            set(PersianCalendar.DAY_OF_MONTH, day)
            set(PersianCalendar.HOUR_OF_DAY, 12)
        }
        return calendar.timeInMillis / MILLIS_PER_DAY
    }

    private const val MILLIS_PER_DAY = 86_400_000L
}
