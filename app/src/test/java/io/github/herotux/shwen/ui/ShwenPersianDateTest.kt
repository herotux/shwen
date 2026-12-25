package io.github.herotux.shwen.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ShwenPersianDateTest {
    @Test
    fun convertsKnownNowruzDatesInBothDirections() {
        val firstOf1403 = LocalDate.of(2024, 3, 20).toEpochDay()
        val firstOf1404 = LocalDate.of(2025, 3, 21).toEpochDay()

        assertEquals(firstOf1403, ShwenPersianDate.parseToEpochDay("۱۴۰۳/۰۱/۰۱"))
        assertEquals(firstOf1404, ShwenPersianDate.parseToEpochDay("1404/01/01"))
        assertEquals("۱۴۰۳/۰۱/۰۱", ShwenPersianDate.formatEpochDay(firstOf1403))
        assertEquals("۱۴۰۴/۰۱/۰۱", ShwenPersianDate.formatEpochDay(firstOf1404))
    }

    @Test
    fun acceptsEsfandThirtyOnlyInJalaliLeapYear() {
        assertEquals(
            LocalDate.of(2025, 3, 20).toEpochDay(),
            ShwenPersianDate.parseToEpochDay("۱۴۰۳/۱۲/۳۰")
        )
    }

    @Test
    fun acceptsPersianAndArabicDigitsAndEmptyOptionalDates() {
        assertEquals(
            LocalDate.of(2024, 3, 20).toEpochDay(),
            ShwenPersianDate.parseToEpochDay("۱۴۰۳/٠١/٠١")
        )
        assertNull(ShwenPersianDate.parseToEpochDay(""))
    }

    @Test
    fun exposesCorrectJalaliMonthLengths() {
        assertEquals(31, ShwenPersianDate.jalaliMonthLength(1403, 1))
        assertEquals(30, ShwenPersianDate.jalaliMonthLength(1403, 7))
        assertEquals(30, ShwenPersianDate.jalaliMonthLength(1403, 12))
        assertEquals(29, ShwenPersianDate.jalaliMonthLength(1402, 12))
        assertEquals(29, ShwenPersianDate.jalaliMonthLength(1600, 12))
    }

    @Test
    fun formatsSelectedDateAndRoundTripsIt() {
        val formatted = ShwenPersianDate.formatJalaliDate(1403, 12, 30)
        assertEquals("۱۴۰۳/۱۲/۳۰", formatted)
        assertEquals(LocalDate.of(2025, 3, 20).toEpochDay(), ShwenPersianDate.parseToEpochDay(formatted))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonexistentJalaliDay() {
        ShwenPersianDate.parseToEpochDay("۱۴۰۲/۱۲/۳۰")
    }
}
