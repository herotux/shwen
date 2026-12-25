package io.github.herotux.shwen.ui

import java.time.LocalDate
import java.util.Locale

/**
 * Offline Jalali/Gregorian conversion using the 33-year Jalali cycle.
 * Stored values remain Gregorian epoch days; only the UI uses Jalali dates.
 */
object ShwenPersianDate {
    fun jalaliMonthStartEpochDay(year: Int, month: Int): Long =
        parseToEpochDay("$year/$month/1") ?: error("ماه شمسی نامعتبر است.")

    fun jalaliMonthLength(year: Int, month: Int): Int {
        require(month in 1..12)
        val nextYear = if (month == 12) year + 1 else year
        val nextMonth = if (month == 12) 1 else month + 1
        return (jalaliMonthStartEpochDay(nextYear, nextMonth) - jalaliMonthStartEpochDay(year, month)).toInt()
    }

    fun formatJalaliDate(year: Int, month: Int, day: Int): String {
        require(day in 1..jalaliMonthLength(year, month)) { "روز واردشده در این ماه شمسی وجود ندارد." }
        return formatEpochDay(parseToEpochDay("$year/$month/$day"))
    }

    fun formatEpochDay(epochDay: Long?): String {
        if (epochDay == null) return ""
        val date = LocalDate.ofEpochDay(epochDay)
        val jalali = gregorianToJalali(date.year, date.monthValue, date.dayOfMonth)
        return String.format(Locale.ROOT, "%04d/%02d/%02d", jalali.year, jalali.month, jalali.day)
            .map { digit ->
                if (digit in '0'..'9') ('۰'.code + digit.code - '0'.code).toChar() else digit
            }.joinToString("")
    }

    fun parseToEpochDay(input: String): Long? {
        val normalized = input.trim()
            .replace('／', '/')
            .replace('-', '/')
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
        val gregorian = jalaliToGregorian(year, month, day)
        val roundTrip = gregorianToJalali(gregorian.year, gregorian.monthValue, gregorian.dayOfMonth)
        require(roundTrip.year == year && roundTrip.month == month && roundTrip.day == day) {
            "روز واردشده در این ماه شمسی وجود ندارد."
        }
        return gregorian.toEpochDay()
    }

    private data class JalaliDate(val year: Int, val month: Int, val day: Int)

    private fun jalaliToGregorian(year: Int, month: Int, day: Int): LocalDate {
        val jy = year + 1595
        var days = -355668 + 365 * jy + (jy / 33) * 8 + ((jy % 33 + 3) / 4) + day
        days += if (month < 7) (month - 1) * 31 else (month - 7) * 30 + 186

        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * ((days - 1) / 36524)
            days = (days - 1) % 36524
            if (days >= 365) days += 1
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val leap = isGregorianLeapYear(gy)
        val monthLengths = intArrayOf(31, if (leap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 0
        while (gm < 12 && gd > monthLengths[gm]) {
            gd -= monthLengths[gm]
            gm++
        }
        return LocalDate.of(gy, gm + 1, gd)
    }

    private fun gregorianToJalali(year: Int, month: Int, day: Int): JalaliDate {
        val gy = year - 1600
        val gm = month - 1
        val gd = day - 1
        var gDayNo = 365 * gy + (gy + 3) / 4 - (gy + 99) / 100 + (gy + 399) / 400
        val gMonthLengths = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        for (index in 0 until gm) gDayNo += gMonthLengths[index]
        if (gm > 1 && isGregorianLeapYear(year)) gDayNo++
        gDayNo += gd

        var jDayNo = gDayNo - 79
        val jNp = jDayNo / 12053
        jDayNo %= 12053
        var jy = 979 + 33 * jNp + 4 * (jDayNo / 1461)
        jDayNo %= 1461
        if (jDayNo >= 366) {
            jy += (jDayNo - 1) / 365
            jDayNo = (jDayNo - 1) % 365
        }
        var jm = 1
        while (jm <= 12) {
            val monthLength = when {
                jm <= 6 -> 31
                jm <= 11 -> 30
                else -> if (isJalaliLeapYear(jy)) 30 else 29
            }
            if (jDayNo < monthLength) break
            jDayNo -= monthLength
            jm++
        }
        return JalaliDate(jy, jm, jDayNo + 1)
    }

    private fun isJalaliLeapYear(year: Int): Boolean = year % 33 in setOf(1, 5, 9, 13, 17, 22, 26, 30)

    private fun isGregorianLeapYear(year: Int): Boolean =
        year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)
}
