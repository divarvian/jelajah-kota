package com.arvian.jelajahkota.core.data.location

import com.arvian.jelajahkota.BuildConfig
import com.arvian.jelajahkota.core.common.dispatcher.DispatcherProvider
import com.arvian.jelajahkota.core.domain.model.GeocodingSuggestion
import com.arvian.jelajahkota.core.domain.model.ReverseGeocodingResult
import com.arvian.jelajahkota.core.domain.repository.GeocodingRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

/**
 * OpenStreetMap Nominatim geocoding adapter reusing Ktor 3 Android engine.
 * Strictly HTTPS, Indonesia-biased (`countrycodes=id`), includes explicit app User-Agent
 * per Nominatim Usage Policy, and maps Indonesian street + kecamatan cleanly.
 */
class NominatimGeocodingRepositoryImpl(
    private val dispatchers: DispatcherProvider
) : GeocodingRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val httpClient: HttpClient by lazy {
        HttpClient(Android) {
            engine {
                connectTimeout = TIMEOUT_MS
                socketTimeout = TIMEOUT_MS
            }
        }
    }

    override suspend fun searchPlaces(
        query: String,
        biasLatitude: Double?,
        biasLongitude: Double?
    ): Result<List<GeocodingSuggestion>> {
        val clean = query.trim()
        if (clean.length < 2) return Result.success(emptyList())

        return withContext(dispatchers.io) {
            try {
                val response = httpClient.get("$BASE_URL/search") {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                    header(HttpHeaders.AcceptLanguage, "id,en;q=0.7")
                    parameter("q", clean)
                    parameter("format", "jsonv2")
                    parameter("addressdetails", "1")
                    parameter("countrycodes", "id")
                    parameter("limit", "6")
                    if (biasLatitude != null && biasLongitude != null) {
                        val delta = 0.25
                        val left = formatCoord(biasLongitude - delta)
                        val top = formatCoord(biasLatitude + delta)
                        val right = formatCoord(biasLongitude + delta)
                        val bottom = formatCoord(biasLatitude - delta)
                        parameter("viewbox", "$left,$top,$right,$bottom")
                        parameter("bounded", "0")
                    }
                }
                if (response.status == HttpStatusCode.TooManyRequests) {
                    return@withContext Result.failure(
                        IllegalStateException("Pencarian peta terlalu cepat. Tunggu sebentar lalu coba lagi.")
                    )
                }
                if (!response.status.isSuccess()) {
                    return@withContext Result.failure(
                        IllegalStateException("Layanan pencarian lokasi sedang tidak tersedia (${response.status.value}).")
                    )
                }
                val raw = response.bodyAsText()
                val items = json.decodeFromString<List<NominatimPlaceDto>>(raw)
                val mapped = items.mapNotNull { dto ->
                    val lat = dto.lat.toDoubleOrNull() ?: return@mapNotNull null
                    val lon = dto.lon.toDoubleOrNull() ?: return@mapNotNull null
                    val formatted = formatAddress(dto.address, dto.displayName)
                    val shortTitle = dto.name?.trim()?.takeIf { it.isNotBlank() }
                        ?: dto.displayName.substringBefore(",").trim().ifBlank { formatted.addressLine }
                    GeocodingSuggestion(
                        id = dto.placeId.toString(),
                        shortTitle = shortTitle,
                        addressLine = formatted.addressLine,
                        district = formatted.district,
                        city = formatted.city,
                        displayName = dto.displayName,
                        latitude = lat,
                        longitude = lon
                    )
                }
                Result.success(mapped)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                Result.failure(
                    IllegalStateException("Gagal mencari lokasi. Periksa koneksi internetmu lalu coba lagi.")
                )
            }
        }
    }

    override suspend fun reverseGeocode(
        latitude: Double,
        longitude: Double
    ): Result<ReverseGeocodingResult?> = withContext(dispatchers.io) {
        try {
            val response = httpClient.get("$BASE_URL/reverse") {
                header(HttpHeaders.UserAgent, USER_AGENT)
                header(HttpHeaders.AcceptLanguage, "id,en;q=0.7")
                parameter("lat", formatCoord(latitude))
                parameter("lon", formatCoord(longitude))
                parameter("format", "jsonv2")
                parameter("addressdetails", "1")
                parameter("zoom", "18")
            }
            if (response.status == HttpStatusCode.TooManyRequests) {
                return@withContext Result.failure(
                    IllegalStateException("Permintaan alamat terlalu cepat. Geser ulang sebentar lagi.")
                )
            }
            if (!response.status.isSuccess()) {
                return@withContext Result.success(null)
            }
            val raw = response.bodyAsText()
            val dto = json.decodeFromString<NominatimPlaceDto>(raw)
            if (dto.displayName.isBlank()) {
                return@withContext Result.success(null)
            }
            Result.success(formatAddress(dto.address, dto.displayName))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            Result.failure(IllegalStateException("Alamat titik belum dapat dimuat."))
        }
    }

    companion object {
        private const val BASE_URL = "https://nominatim.openstreetmap.org"
        private const val TIMEOUT_MS = 10_000
        val USER_AGENT: String = "JelajahKota-Android/${BuildConfig.VERSION_NAME} (com.arvian.jelajahkota)"

        internal fun formatCoord(value: Double): String = String.format(Locale.US, "%.6f", value)

        internal fun formatAddress(
            address: NominatimAddressDto?,
            fallbackDisplayName: String
        ): ReverseGeocodingResult {
            if (address == null) {
                val compact = fallbackDisplayName.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(4).joinToString(", ")
                return ReverseGeocodingResult(
                    addressLine = compact.ifBlank { fallbackDisplayName.trim() },
                    district = "",
                    city = "",
                    displayName = fallbackDisplayName.trim()
                )
            }

            val street = listOfNotNull(
                address.road?.trim()?.takeIf { it.isNotBlank() },
                address.houseNumber?.trim()?.takeIf { it.isNotBlank() }?.let { "No. $it" }
            ).joinToString(" ")

            val village = address.village?.trim()?.takeIf { it.isNotBlank() }
                ?: address.suburb?.trim()?.takeIf { it.isNotBlank() }
                ?: address.neighbourhood?.trim()?.takeIf { it.isNotBlank() }
                ?: ""

            val rawDistrict = address.cityDistrict?.trim()?.takeIf { it.isNotBlank() }
                ?: address.district?.trim()?.takeIf { it.isNotBlank() }
                ?: address.municipality?.trim()?.takeIf { it.isNotBlank() }
                ?: ""

            val normalizedDistrict = normalizeIndonesianDistrict(rawDistrict)

            val city = address.city?.trim()?.takeIf { it.isNotBlank() }
                ?: address.town?.trim()?.takeIf { it.isNotBlank() }
                ?: address.county?.trim()?.takeIf { it.isNotBlank() }
                ?: ""

            val parts = listOf(street, village, normalizedDistrict, city)
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase(Locale.ROOT) }

            val fallbackCompact = fallbackDisplayName.split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(4)
                .joinToString(", ")

            return ReverseGeocodingResult(
                addressLine = parts.joinToString(", ").ifBlank { fallbackCompact },
                district = normalizedDistrict,
                city = city,
                displayName = fallbackDisplayName.trim()
            )
        }

        internal fun normalizeIndonesianDistrict(raw: String): String {
            val clean = raw.trim()
                .removeSuffix(" Kota Malang")
                .removeSuffix(" Kota Batu")
                .trim()
            if (clean.isBlank()) return ""
            val lower = clean.lowercase(Locale.ROOT)
            return when {
                lower.startsWith("kec.") || lower.startsWith("kecamatan ") ->
                    if (lower.startsWith("kecamatan ")) "Kec. ${clean.substring(10).trim()}" else clean
                lower.startsWith("kemantren ") || lower.startsWith("kapanewon ") -> clean
                else -> "Kec. $clean"
            }
        }
    }
}

@Serializable
internal data class NominatimPlaceDto(
    @SerialName("place_id") val placeId: Long = 0L,
    val name: String? = null,
    @SerialName("display_name") val displayName: String = "",
    val lat: String = "",
    val lon: String = "",
    val address: NominatimAddressDto? = null
)

@Serializable
internal data class NominatimAddressDto(
    val road: String? = null,
    @SerialName("house_number") val houseNumber: String? = null,
    val neighbourhood: String? = null,
    val suburb: String? = null,
    val village: String? = null,
    @SerialName("city_district") val cityDistrict: String? = null,
    val district: String? = null,
    val municipality: String? = null,
    val city: String? = null,
    val town: String? = null,
    val county: String? = null
)
