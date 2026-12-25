package io.github.herotux.shwen.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentLibrarySearchTest {
    @Test
    fun normalizesArabicLettersAndPersianDigits() {
        assertEquals("کارت ملی 123", normalizeDocumentSearchText("كارت ملي ۱۲۳"))
    }

    @Test
    fun normalizesArabicIndicDigitsAndZeroWidthNonJoiner() {
        assertEquals("پاس پورت 456", normalizeDocumentSearchText("پاس‌پورت ٤٥٦"))
    }

    @Test
    fun normalizesWhitespaceAndDiacritics() {
        assertEquals("مدرک شخصی", normalizeDocumentSearchText("  مَدْرَک   شخصی  "))
    }
}
