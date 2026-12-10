package com.arvian.jelajahkota.core.domain.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlaceValidatorTest {

    @Test
    fun `rejects missing required fields and unpaired coordinates`() {
        val (result, errors) = PlaceValidator.validate(
            existingId = null,
            name = " ",
            cityId = "",
            categoryId = "",
            location = "A",
            district = "",
            description = "",
            facilities = emptyList(),
            minDurationRaw = "180",
            maxDurationRaw = "60",
            ticketPriceText = "",
            ticketPriceAmountRaw = "-5",
            openingHours = "",
            operationalDays = "",
            latitudeRaw = "-7.982613",
            longitudeRaw = "",
            imageUrl = null,
            isPopular = false,
            isPublished = true
        )
        assertNull(result)
        assertNotNull(errors.nameError)
        assertNotNull(errors.cityError)
        assertNotNull(errors.categoryError)
        assertNotNull(errors.locationError)
        assertNotNull(errors.descriptionError)
        assertNotNull(errors.durationError)
        assertNotNull(errors.ticketPriceError)
        assertNotNull(errors.openingHoursError)
        assertNotNull(errors.coordinatesError)
    }

    @Test
    fun `normalizes facilities deduplicates case-insensitively and formats default rupiah label`() {
        val (result, errors) = PlaceValidator.validate(
            existingId = null,
            name = "  Alun-Alun   Kota Malang ",
            cityId = "malang",
            categoryId = "cat_public_space",
            location = "Jl. Merdeka Selatan",
            district = " Kec. Klojen ",
            description = "  Ruang terbuka hijau di pusat kota.  ",
            facilities = listOf("Parkir", " parkir ", "Toilet", "  "),
            minDurationRaw = "60",
            maxDurationRaw = "",
            ticketPriceText = "",
            ticketPriceAmountRaw = "15000",
            openingHours = "07.00 - 21.00 WIB",
            operationalDays = "",
            latitudeRaw = "-7,982613",
            longitudeRaw = "112,630820",
            imageUrl = "https://example.com/cover.webp",
            isPopular = true,
            isPublished = false
        )
        assertEquals(false, errors.hasErrors)
        assertNotNull(result)
        requireNotNull(result)
        assertEquals("Alun-Alun Kota Malang", result.name)
        assertEquals("Kec. Klojen", result.district)
        assertEquals(listOf("Parkir", "Toilet"), result.facilities)
        assertEquals(60, result.minDurationMinutes)
        assertEquals(60, result.maxDurationMinutes)
        assertEquals("Rp 15.000 / orang", result.ticketPrice)
        assertEquals(15_000, result.ticketPriceAmount)
        assertEquals("Setiap Hari (Senin - Minggu)", result.operationalDays)
        assertEquals(-7.982613, result.latitude!!, 0.000001)
        assertEquals(112.630820, result.longitude!!, 0.000001)
        assertEquals(false, result.isPublished)
    }

    @Test
    fun `generateSlugId creates lowercase underscore id with sanitized suffix`() {
        assertEquals(
            "place_toko_oen_malang_a1b2c3",
            PlaceValidator.generateSlugId("Toko Oen & Malang!", "A1-B2-C3-ZZ")
        )
    }
}
