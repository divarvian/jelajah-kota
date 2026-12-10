package com.arvian.jelajahkota.core.domain.validation

import com.arvian.jelajahkota.core.domain.model.PlaceUpsertInput

data class PlaceFieldErrors(
    val nameError: String? = null,
    val cityError: String? = null,
    val categoryError: String? = null,
    val locationError: String? = null,
    val districtError: String? = null,
    val descriptionError: String? = null,
    val durationError: String? = null,
    val ticketPriceError: String? = null,
    val openingHoursError: String? = null,
    val coordinatesError: String? = null
) {
    val hasErrors: Boolean
        get() = nameError != null ||
            cityError != null ||
            categoryError != null ||
            locationError != null ||
            districtError != null ||
            descriptionError != null ||
            durationError != null ||
            ticketPriceError != null ||
            openingHoursError != null ||
            coordinatesError != null

    val firstErrorMessage: String?
        get() = nameError ?: cityError ?: categoryError ?: locationError ?: districtError
            ?: descriptionError ?: durationError ?: ticketPriceError ?: openingHoursError
            ?: coordinatesError
}

object PlaceValidator {
    const val MIN_NAME_LENGTH = 2
    const val MAX_NAME_LENGTH = 120
    const val MIN_LOCATION_LENGTH = 3
    const val MAX_LOCATION_LENGTH = 240
    const val MAX_DISTRICT_LENGTH = 80
    const val MAX_DESCRIPTION_LENGTH = 2000
    const val MAX_FACILITIES = 20
    const val MAX_FACILITY_LENGTH = 40

    val SUGGESTED_FACILITIES: List<String> = listOf(
        "Parkir",
        "Toilet",
        "Mushola",
        "Wi-Fi",
        "Stop Kontak",
        "Ruang Ber-AC",
        "Area Duduk",
        "Spot Foto",
        "Kantin / Kuliner",
        "Ramah Keluarga",
        "Akses Ramah Kursi Roda",
        "Ruang Baca"
    )

    fun validate(
        existingId: String?,
        name: String,
        cityId: String,
        categoryId: String,
        location: String,
        district: String,
        description: String,
        facilities: List<String>,
        minDurationRaw: String,
        maxDurationRaw: String,
        ticketPriceText: String,
        ticketPriceAmountRaw: String,
        openingHours: String,
        operationalDays: String,
        latitudeRaw: String,
        longitudeRaw: String,
        imageUrl: String?,
        isPopular: Boolean,
        isPublished: Boolean
    ): Pair<PlaceUpsertInput?, PlaceFieldErrors> {
        val cleanName = collapseLine(name)
        val cleanLocation = collapseLine(location)
        val cleanDistrict = collapseLine(district)
        val cleanDescription = description.trim()
        val cleanHours = collapseLine(openingHours)
        val cleanDays = collapseLine(operationalDays).ifBlank { "Setiap Hari (Senin - Minggu)" }

        val nameError = when {
            cleanName.isBlank() -> "Nama tempat wajib diisi."
            cleanName.length < MIN_NAME_LENGTH -> "Nama tempat minimal $MIN_NAME_LENGTH karakter."
            cleanName.length > MAX_NAME_LENGTH -> "Nama tempat maksimal $MAX_NAME_LENGTH karakter."
            else -> null
        }
        val cityError = if (cityId.isBlank()) "Pilih wilayah tempat." else null
        val categoryError = if (categoryId.isBlank()) "Pilih kategori tempat." else null
        val locationError = when {
            cleanLocation.isBlank() -> "Alamat lengkap wajib diisi."
            cleanLocation.length < MIN_LOCATION_LENGTH -> "Alamat minimal $MIN_LOCATION_LENGTH karakter."
            cleanLocation.length > MAX_LOCATION_LENGTH -> "Alamat maksimal $MAX_LOCATION_LENGTH karakter."
            else -> null
        }
        val districtError = if (cleanDistrict.length > MAX_DISTRICT_LENGTH) {
            "Nama kecamatan maksimal $MAX_DISTRICT_LENGTH karakter."
        } else {
            null
        }
        val descriptionError = when {
            cleanDescription.isBlank() -> "Deskripsi singkat wajib diisi."
            cleanDescription.length > MAX_DESCRIPTION_LENGTH -> "Deskripsi maksimal $MAX_DESCRIPTION_LENGTH karakter."
            else -> null
        }

        val minTrim = minDurationRaw.trim()
        val maxTrim = maxDurationRaw.trim()
        val minMin = if (minTrim.isEmpty()) null else minTrim.toIntOrNull()
        val maxMin = if (maxTrim.isEmpty()) null else maxTrim.toIntOrNull()
        val durationError = when {
            minTrim.isNotEmpty() && (minMin == null || minMin <= 0 || minMin > 1440) ->
                "Durasi minimal harus angka 1–1440 menit."
            maxTrim.isNotEmpty() && (maxMin == null || maxMin <= 0 || maxMin > 1440) ->
                "Durasi maksimal harus angka 1–1440 menit."
            minMin != null && maxMin != null && maxMin < minMin ->
                "Durasi maksimal tidak boleh lebih kecil dari minimal."
            else -> null
        }

        val amountTrim = ticketPriceAmountRaw.trim().replace(".", "").replace(",", "")
        val parsedAmount = if (amountTrim.isEmpty()) 0 else amountTrim.toIntOrNull()
        val ticketPriceError = if (parsedAmount == null || parsedAmount < 0 || parsedAmount > 10_000_000) {
            "Nominal tiket harus berupa angka valid (0 jika gratis)."
        } else {
            null
        }
        val resolvedTicketLabel = collapseLine(ticketPriceText).ifBlank {
            if ((parsedAmount ?: 0) <= 0) "Gratis" else formatRupiah(parsedAmount ?: 0)
        }

        val openingHoursError = if (cleanHours.isBlank()) "Jam operasional wajib diisi." else null

        val latTrim = latitudeRaw.trim().replace(",", ".")
        val lngTrim = longitudeRaw.trim().replace(",", ".")
        val parsedLat = if (latTrim.isEmpty()) null else latTrim.toDoubleOrNull()
        val parsedLng = if (lngTrim.isEmpty()) null else lngTrim.toDoubleOrNull()
        val coordinatesError = when {
            (latTrim.isEmpty()) != (lngTrim.isEmpty()) ->
                "Latitude dan Longitude harus diisi berpasangan atau dikosongkan keduanya."
            latTrim.isNotEmpty() && (parsedLat == null || parsedLat !in -90.0..90.0) ->
                "Latitude tidak valid (rentang -90 sampai 90)."
            lngTrim.isNotEmpty() && (parsedLng == null || parsedLng !in -180.0..180.0) ->
                "Longitude tidak valid (rentang -180 sampai 180)."
            else -> null
        }

        val normalizedFacilities = facilities
            .map { collapseLine(it).take(MAX_FACILITY_LENGTH) }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(MAX_FACILITIES)

        val errors = PlaceFieldErrors(
            nameError = nameError,
            cityError = cityError,
            categoryError = categoryError,
            locationError = locationError,
            districtError = districtError,
            descriptionError = descriptionError,
            durationError = durationError,
            ticketPriceError = ticketPriceError,
            openingHoursError = openingHoursError,
            coordinatesError = coordinatesError
        )
        if (errors.hasErrors) return null to errors

        return PlaceUpsertInput(
            id = existingId?.takeIf { it.isNotBlank() },
            cityId = cityId,
            categoryId = categoryId,
            name = cleanName,
            location = cleanLocation,
            district = cleanDistrict,
            description = cleanDescription,
            facilities = normalizedFacilities,
            minDurationMinutes = minMin,
            maxDurationMinutes = maxMin ?: minMin,
            ticketPrice = resolvedTicketLabel,
            ticketPriceAmount = parsedAmount ?: 0,
            openingHours = cleanHours,
            operationalDays = cleanDays,
            imageUrl = imageUrl?.trim()?.takeIf { it.isNotBlank() },
            latitude = parsedLat,
            longitude = parsedLng,
            isPopular = isPopular,
            isPublished = isPublished
        ) to errors
    }

    fun generateSlugId(name: String, suffix: String): String {
        val base = name.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "tempat" }
        val cleanSuffix = suffix.lowercase().filter { it.isLetterOrDigit() }.take(6).ifBlank { "new" }
        return "place_${base}_$cleanSuffix"
    }

    private fun collapseLine(raw: String): String =
        raw.replace(Regex("[\\r\\n]+"), " ").replace(Regex("\\s{2,}"), " ").trim()

    private fun formatRupiah(amount: Int): String {
        val digits = amount.toString()
        val grouped = digits.reversed().chunked(3).joinToString(".").reversed()
        return "Rp $grouped / orang"
    }
}
