package com.arvian.jelajahkota.core.domain.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProfileValidatorTest {

    private val fixedToday = LocalDate.of(2026, 11, 24)

    @Test
    fun validFullProfile_normalizesPhoneDateAndGenderToDbContract() {
        val (payload, errors) = ProfileValidator.validate(
            fullName = "  Arvian Diva  ",
            phone = "0812-3456-7890",
            city = "Kota Malang",
            bio = "Penjelajah wisata Jawa Timur",
            birthDate = "06/09/2000",
            gender = "Laki-laki",
            today = fixedToday
        )

        assertFalse(errors.hasErrors)
        assertNotNull(payload)
        assertEquals("Arvian Diva", payload?.fullName)
        assertEquals("+6281234567890", payload?.phone)
        assertEquals("Kota Malang", payload?.city)
        assertEquals("2000-09-06", payload?.birthDateIso)
        assertEquals("male", payload?.genderCode)
    }

    @Test
    fun optionalBlankFields_areAllowedAndMappedToNullOrEmpty() {
        val (payload, errors) = ProfileValidator.validate(
            fullName = "Budi Santoso",
            phone = "",
            city = "",
            bio = "",
            birthDate = "",
            gender = "",
            today = fixedToday
        )

        assertFalse(errors.hasErrors)
        assertEquals("", payload?.phone)
        assertEquals("", payload?.city)
        assertNull(payload?.birthDateIso)
        assertNull(payload?.genderCode)
    }

    @Test
    fun invalidInputs_returnPrecisePerFieldErrors() {
        val (payload, errors) = ProfileValidator.validate(
            fullName = "A",
            phone = "abc123",
            city = "Kota Malang",
            bio = "x".repeat(305),
            birthDate = "2099-05-01",
            gender = "alien",
            today = fixedToday
        )

        assertNull(payload)
        assertTrue(errors.hasErrors)
        assertNotNull(errors.fullNameError)
        assertNotNull(errors.phoneError)
        assertNotNull(errors.bioError)
        assertNotNull(errors.birthDateError)
        assertNotNull(errors.genderError)
    }

    @Test
    fun formatBirthDateForDisplay_andInitialsForName_workCleanly() {
        assertEquals("6 Sep 2000", ProfileValidator.formatBirthDateForDisplay("2000-09-06"))
        assertEquals("12 Apr 1999", ProfileValidator.formatBirthDateForDisplay("12/04/1999"))
        assertEquals("AD", ProfileValidator.initialsForName("Arvian Diva"))
        assertEquals("B", ProfileValidator.initialsForName("Budi"))
        assertEquals("", ProfileValidator.initialsForName("   "))
    }

    @Test
    fun indonesianLocalPhone14Digits_normalizesTo15DigitE164AndRejects16Digits() {
        val (validPayload, validErrors) = ProfileValidator.validate(
            fullName = "Arvian Diva",
            phone = "08123456789012",
            city = "Kota Malang",
            bio = "",
            birthDate = "",
            gender = "",
            today = fixedToday
        )
        assertFalse(validErrors.hasErrors)
        assertEquals("+628123456789012", validPayload?.phone)

        val (tooLongPayload, tooLongErrors) = ProfileValidator.validate(
            fullName = "Arvian Diva",
            phone = "081234567890123",
            city = "Kota Malang",
            bio = "",
            birthDate = "",
            gender = "",
            today = fixedToday
        )
        assertNull(tooLongPayload)
        assertNotNull(tooLongErrors.phoneError)
    }

    @Test
    fun phone62WithoutPlus_normalizesToE164AndInvalidPrefixesReturnDetailedErrors() {
        val (validPayload, validErrors) = ProfileValidator.validate(
            fullName = "Arvian Diva",
            phone = "62812 3456 7890",
            city = "Kota Malang",
            bio = "",
            birthDate = "",
            gender = "",
            today = fixedToday
        )
        assertFalse(validErrors.hasErrors)
        assertEquals("+6281234567890", validPayload?.phone)

        val (_, zeroAfterPlus) = ProfileValidator.validateAndNormalizePhone("+08123456789")
        assertNotNull(zeroAfterPlus)
        assertTrue(zeroAfterPlus!!.contains("diawali angka 0"))

        val (_, zeroAfter62) = ProfileValidator.validateAndNormalizePhone("+620812345678")
        assertNotNull(zeroAfter62)
        assertTrue(zeroAfter62!!.contains("+62"))

        val (_, tooShort) = ProfileValidator.validateAndNormalizePhone("08123")
        assertNotNull(tooShort)
        assertTrue(tooShort!!.contains("minimal 9 digit"))

        val (_, nonDigits) = ProfileValidator.validateAndNormalizePhone("0812abc6789")
        assertNotNull(nonDigits)
        assertTrue(nonDigits!!.contains("hanya boleh berisi angka"))
    }

    @Test
    fun invalidNameAndCityCharacters_areRejectedAndNewlinesCollapsedToSingleLine() {
        val (invalidPayload, invalidErrors) = ProfileValidator.validate(
            fullName = "12345",
            phone = "",
            city = "@@@",
            bio = "",
            birthDate = "",
            gender = "",
            today = fixedToday
        )
        assertNull(invalidPayload)
        assertNotNull(invalidErrors.fullNameError)
        assertNotNull(invalidErrors.cityError)

        val (shortCityPayload, shortCityErrors) = ProfileValidator.validate(
            fullName = "Arvian\nDiva",
            phone = "0812\n34567890",
            city = "A",
            bio = "",
            birthDate = "",
            gender = "",
            today = fixedToday
        )
        assertNull(shortCityPayload)
        assertNull(shortCityErrors.fullNameError)
        assertNull(shortCityErrors.phoneError)
        assertNotNull(shortCityErrors.cityError)

        val (cleanedPayload, cleanedErrors) = ProfileValidator.validate(
            fullName = "Arvian\nDiva",
            phone = "0812\n34567890",
            city = "Kota\nMalang",
            bio = "",
            birthDate = "",
            gender = "",
            today = fixedToday
        )
        assertFalse(cleanedErrors.hasErrors)
        assertEquals("Arvian Diva", cleanedPayload?.fullName)
        assertEquals("+6281234567890", cleanedPayload?.phone)
        assertEquals("Kota Malang", cleanedPayload?.city)
    }
}
