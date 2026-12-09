package com.arvian.jelajahkota.core.domain.validation

import com.arvian.jelajahkota.core.common.date.IndonesianDateFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

class AuthValidatorAndReviewValidatorTest {

    @Test
    fun `AuthValidator evaluates email and 3-rule password strength accurately`() {
        assertTrue(AuthValidator.isValidEmail("penjelajah@jelajahkota.id"))
        assertTrue(AuthValidator.isValidEmail("  user+tag@sub.domain.co.id  "))
        assertFalse(AuthValidator.isValidEmail(""))
        assertFalse(AuthValidator.isValidEmail("missing-at.com"))
        assertFalse(AuthValidator.isValidEmail("a@b"))

        val weakShort = AuthValidator.evaluatePassword("Ab1")
        assertFalse(weakShort.hasMinLength)
        assertFalse(weakShort.isValid)
        assertNotNull(weakShort.firstErrorMessage)

        val noUpper = AuthValidator.evaluatePassword("password123")
        assertTrue(noUpper.hasMinLength)
        assertFalse(noUpper.hasUpperAndLowerCase)
        assertTrue(noUpper.hasNumberOrSymbol)
        assertFalse(noUpper.isValid)

        val noDigitOrSymbol = AuthValidator.evaluatePassword("PasswordOnly")
        assertTrue(noDigitOrSymbol.hasMinLength)
        assertTrue(noDigitOrSymbol.hasUpperAndLowerCase)
        assertFalse(noDigitOrSymbol.hasNumberOrSymbol)
        assertFalse(noDigitOrSymbol.isValid)

        val withSymbolOnly = AuthValidator.evaluatePassword("Password!")
        assertTrue(withSymbolOnly.isValid)
        assertNull(withSymbolOnly.firstErrorMessage)

        val withDigitOnly = AuthValidator.evaluatePassword("Password9")
        assertTrue(withDigitOnly.isValid)
        assertNull(withDigitOnly.firstErrorMessage)
    }

    @Test
    fun `ReviewValidator rejects 0 stars short content and provides verbal labels`() {
        assertNotNull(ReviewValidator.validate(0, "Tempat sangat bagus dan rapi!"))
        assertNotNull(ReviewValidator.validate(6, "Tempat sangat bagus dan rapi!"))
        assertNotNull(ReviewValidator.validate(5, "Oke"))
        assertNull(ReviewValidator.validate(5, "Sangat nyaman untuk dikunjungi!"))

        assertEquals("Ketuk bintang untuk memberi penilaian", ReviewValidator.ratingLabel(0))
        assertEquals("Sangat Buruk", ReviewValidator.ratingLabel(1))
        assertEquals("Kurang Memuaskan", ReviewValidator.ratingLabel(2))
        assertEquals("Cukup Baik", ReviewValidator.ratingLabel(3))
        assertEquals("Bagus", ReviewValidator.ratingLabel(4))
        assertEquals("Sangat Bagus", ReviewValidator.ratingLabel(5))
    }

    @Test
    fun `IndonesianDateFormatter formats dates consistently across Indonesian locale`() {
        val date = LocalDate.of(2026, Month.AUGUST, 17)
        assertEquals("17 Agu 2026", IndonesianDateFormatter.dayMonthYear(date))
        assertEquals("17 Agu", IndonesianDateFormatter.dayMonth(date))
        assertEquals("Agustus", IndonesianDateFormatter.monthFull(Month.AUGUST))
        assertEquals("Sen", IndonesianDateFormatter.dayOfWeekShort(DayOfWeek.MONDAY))
        assertEquals("Min", IndonesianDateFormatter.dayOfWeekShort(DayOfWeek.SUNDAY))
    }
}
