package com.arvian.jelajahkota.core.domain.validation

import com.arvian.jelajahkota.core.domain.model.UserGender
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

data class ValidatedProfilePayload(
    val fullName: String,
    val phone: String,
    val city: String,
    val bio: String,
    val birthDateIso: String?,
    val genderCode: String?
)

data class ProfileFieldErrors(
    val fullNameError: String? = null,
    val phoneError: String? = null,
    val cityError: String? = null,
    val bioError: String? = null,
    val birthDateError: String? = null,
    val genderError: String? = null
) {
    val hasErrors: Boolean
        get() = fullNameError != null ||
            phoneError != null ||
            cityError != null ||
            bioError != null ||
            birthDateError != null ||
            genderError != null

    val firstErrorMessage: String?
        get() = fullNameError ?: phoneError ?: cityError ?: bioError ?: birthDateError ?: genderError
}

/**
 * Pure-Kotlin profile validation & formatting rules aligned 1:1 with PostgreSQL CHECK constraints
 * on `public.profiles` (migration 20261124000003).
 */
object ProfileValidator {

    const val MAX_NAME_LENGTH = 80
    const val MIN_NAME_LENGTH = 2
    const val MIN_CITY_LENGTH = 2
    const val MAX_CITY_LENGTH = 80
    const val MAX_BIO_LENGTH = 300
    val MIN_BIRTH_DATE: LocalDate = LocalDate.of(1900, 1, 1)

    val CURATED_CITIES: List<String> = listOf(
        "Kota Malang",
        "Kota Batu",
        "Kab. Malang",
        "Surabaya",
        "Yogyakarta",
        "Semarang",
        "Solo",
        "Bandung",
        "Jakarta",
        "Denpasar"
    )

    private val nameRegex = Regex("^[\\p{L}\\p{M}.'\\-\\s]+$")
    private val cityRegex = Regex("^[\\p{L}\\p{M}0-9.,'\\-\\s]+$")
    private val phoneAllowedCharsRegex = Regex("^\\+?[0-9]+$")
    private val phoneRegex = Regex("^\\+?[0-9]{9,15}$")
    private val isoDateFormatter = DateTimeFormatter.ofPattern("uuuu-MM-dd")
        .withResolverStyle(ResolverStyle.STRICT)
    private val legacySlashFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu")
        .withResolverStyle(ResolverStyle.STRICT)

    fun validate(
        fullName: String,
        phone: String,
        city: String,
        bio: String,
        birthDate: String,
        gender: String,
        today: LocalDate = LocalDate.now()
    ): Pair<ValidatedProfilePayload?, ProfileFieldErrors> {
        val trimmedName = fullName.replace(Regex("[\\r\\n]+"), " ").replace(Regex("\\s{2,}"), " ").trim()
        val nameError = when {
            trimmedName.isBlank() -> "Nama lengkap tidak boleh kosong."
            trimmedName.length < MIN_NAME_LENGTH -> "Nama lengkap minimal $MIN_NAME_LENGTH karakter."
            trimmedName.length > MAX_NAME_LENGTH -> "Nama lengkap maksimal $MAX_NAME_LENGTH karakter."
            !nameRegex.matches(trimmedName) || trimmedName.none { it.isLetter() } ->
                "Nama lengkap hanya boleh berisi huruf, spasi, titik, atau tanda hubung."
            else -> null
        }

        val (normalizedPhone, phoneError) = validateAndNormalizePhone(phone)
        val trimmedCity = city.replace(Regex("[\\r\\n]+"), " ").replace(Regex("\\s{2,}"), " ").trim()
        val cityError = when {
            trimmedCity.isEmpty() -> null
            trimmedCity.length < MIN_CITY_LENGTH -> "Nama kota minimal $MIN_CITY_LENGTH karakter."
            trimmedCity.length > MAX_CITY_LENGTH -> "Nama kota maksimal $MAX_CITY_LENGTH karakter."
            !cityRegex.matches(trimmedCity) || trimmedCity.none { it.isLetter() } ->
                "Format nama kota tidak valid."
            else -> null
        }

        val trimmedBio = bio.trim()
        val bioError = if (trimmedBio.length > MAX_BIO_LENGTH) {
            "Bio maksimal $MAX_BIO_LENGTH karakter."
        } else {
            null
        }

        val (normalizedBirthDate, birthDateError) = validateBirthDateIso(birthDate, today)
        val (normalizedGender, genderError) = validateGenderCode(gender)

        val errors = ProfileFieldErrors(
            fullNameError = nameError,
            phoneError = phoneError,
            cityError = cityError,
            bioError = bioError,
            birthDateError = birthDateError,
            genderError = genderError
        )

        if (errors.hasErrors) {
            return null to errors
        }

        return ValidatedProfilePayload(
            fullName = trimmedName,
            phone = normalizedPhone,
            city = trimmedCity,
            bio = trimmedBio,
            birthDateIso = normalizedBirthDate,
            genderCode = normalizedGender
        ) to errors
    }

    fun validateAndNormalizePhone(raw: String): Pair<String, String?> {
        val trimmed = raw.replace(Regex("[\\r\\n]+"), "").trim()
        if (trimmed.isEmpty()) return "" to null
        val stripped = trimmed.replace(Regex("[\\s\\-()]+"), "")
        if (!phoneAllowedCharsRegex.matches(stripped)) {
            return stripped to "Nomor telepon hanya boleh berisi angka dan awalan +."
        }
        val normalized = when {
            stripped.startsWith("0") && stripped.length >= 2 -> "+62${stripped.substring(1)}"
            stripped.startsWith("62") && stripped.length >= 10 -> "+$stripped"
            else -> stripped
        }
        val digitCount = normalized.count { it.isDigit() }
        return when {
            normalized.startsWith("+0") ->
                normalized to "Kode negara setelah + tidak boleh diawali angka 0."
            normalized.startsWith("+620") ->
                normalized to "Setelah +62 langsung tulis nomor tanpa angka 0 di depan."
            digitCount < 9 -> normalized to "Nomor telepon terlalu pendek (minimal 9 digit)."
            digitCount > 15 -> normalized to "Nomor telepon terlalu panjang (maksimal 15 digit)."
            phoneRegex.matches(normalized) -> normalized to null
            else -> normalized to "Format nomor telepon tidak valid. Contoh: 081234567890."
        }
    }

    fun validateBirthDateIso(
        raw: String,
        today: LocalDate = LocalDate.now()
    ): Pair<String?, String?> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null to null

        val parsed = runCatching { LocalDate.parse(trimmed, isoDateFormatter) }
            .recoverCatching { LocalDate.parse(trimmed, legacySlashFormatter) }
            .getOrNull()
            ?: return null to "Format tanggal lahir tidak valid. Pilih tanggal melalui kalender."

        return when {
            parsed.isBefore(MIN_BIRTH_DATE) -> null to "Tanggal lahir tidak valid (minimal tahun 1900)."
            parsed.isAfter(today) -> null to "Tanggal lahir tidak boleh di masa depan."
            else -> parsed.format(isoDateFormatter) to null
        }
    }

    fun validateGenderCode(raw: String): Pair<String?, String?> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null to null
        val gender = UserGender.fromRaw(trimmed)
        return if (gender != null) {
            gender.code to null
        } else {
            null to "Pilih jenis kelamin dari opsi yang tersedia."
        }
    }

    fun formatBirthDateForDisplay(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val parsed = runCatching { LocalDate.parse(trimmed, isoDateFormatter) }
            .recoverCatching { LocalDate.parse(trimmed, legacySlashFormatter) }
            .getOrNull()
            ?: return trimmed
        val monthShort = when (parsed.month) {
            Month.JANUARY -> "Jan"
            Month.FEBRUARY -> "Feb"
            Month.MARCH -> "Mar"
            Month.APRIL -> "Apr"
            Month.MAY -> "Mei"
            Month.JUNE -> "Jun"
            Month.JULY -> "Jul"
            Month.AUGUST -> "Agu"
            Month.SEPTEMBER -> "Sep"
            Month.OCTOBER -> "Okt"
            Month.NOVEMBER -> "Nov"
            Month.DECEMBER -> "Des"
        }
        return "${parsed.dayOfMonth} $monthShort ${parsed.year}"
    }

    fun initialsForName(fullName: String?): String {
        val parts = fullName?.trim()
            ?.split(Regex("\\s+"))
            ?.filter { it.isNotBlank() }
            .orEmpty()
        if (parts.isEmpty()) return ""
        return when (parts.size) {
            1 -> parts[0].take(1).uppercase()
            else -> "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
        }
    }
}
