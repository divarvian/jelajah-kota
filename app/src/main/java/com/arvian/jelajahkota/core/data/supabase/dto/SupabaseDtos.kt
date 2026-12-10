package com.arvian.jelajahkota.core.data.supabase.dto

import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.common.date.IndonesianDateFormatter
import com.arvian.jelajahkota.core.domain.model.CategoryItem
import com.arvian.jelajahkota.core.domain.model.CityDestination
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.Review
import com.arvian.jelajahkota.core.domain.model.ReviewMetrics
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.core.domain.model.VisitPlanStatus
import com.arvian.jelajahkota.core.domain.model.VisitorPhoto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

// -----------------------------------------------------------------------------
// Embedded Relation DTOs (3NF PostgREST JOIN projections)
// -----------------------------------------------------------------------------

@Serializable
data class PublicProfileEmbedDto(
    @SerialName("full_name") val fullName: String = "Penjelajah",
    @SerialName("avatar_url") val avatarUrl: String? = null
)

@Serializable
data class NamedRelationDto(
    val name: String = ""
)

@Serializable
data class EmbeddedPlacePhotoDto(
    @SerialName("image_url") val imageUrl: String,
    @SerialName("sort_order") val sortOrder: Int = 0
)

@Serializable
data class PlaceSummaryEmbedDto(
    val name: String = "",
    val location: String = "",
    @SerialName("image_url") val imageUrl: String? = null
)

@Serializable
data class PlaceReviewSummaryDto(
    @SerialName("total_count") val totalCount: Int = 0,
    @SerialName("average_rating") val averageRating: Double = 0.0,
    @SerialName("star_5") val star5: Int = 0,
    @SerialName("star_4") val star4: Int = 0,
    @SerialName("star_3") val star3: Int = 0,
    @SerialName("star_2") val star2: Int = 0,
    @SerialName("star_1") val star1: Int = 0
)

// -----------------------------------------------------------------------------
// Profiles
// -----------------------------------------------------------------------------

@Serializable
data class UserRoleDto(
    @SerialName("user_id") val userId: String,
    val role: String
)

@Serializable
data class ProfileDto(
    val id: String,
    @SerialName("full_name") val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val city: String = "",
    val bio: String = "",
    @SerialName("birth_date") val birthDate: String? = null,
    val gender: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("avatar_storage_path") val avatarStoragePath: String? = null
)

/** Column-safe update payload (never sends protected `email` or `id` column). */
@Serializable
data class ProfileUpdateDto(
    @SerialName("full_name") val fullName: String,
    val phone: String,
    val city: String,
    val bio: String,
    @SerialName("birth_date") val birthDate: String? = null,
    val gender: String? = null
)

/** Column-safe avatar update/removal payload (explicit nulls clear avatar cleanly). */
@Serializable
data class ProfileAvatarUpdateDto(
    @SerialName("avatar_url") val avatarUrl: String?,
    @SerialName("avatar_storage_path") val avatarStoragePath: String?
)

// -----------------------------------------------------------------------------
// Places Directory (3NF: city & category resolved via FK join)
// -----------------------------------------------------------------------------

@Serializable
data class CityDto(
    val id: String,
    val name: String,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0
)

@Serializable
data class CategoryDto(
    val id: String,
    val name: String,
    @SerialName("icon_url") val iconUrl: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0
)

@Serializable
data class PlaceDto(
    val id: String,
    @SerialName("city_id") val cityId: String = "",
    @SerialName("category_id") val categoryId: String = "",
    val name: String,
    val location: String,
    val district: String = "",
    val city: NamedRelationDto? = null,
    val category: NamedRelationDto? = null,
    @SerialName("place_photos") val placePhotos: List<EmbeddedPlacePhotoDto> = emptyList(),
    val description: String = "",
    val facilities: List<String> = emptyList(),
    val duration: String = "1-2 Jam",
    @SerialName("min_duration_minutes") val minDurationMinutes: Int? = null,
    @SerialName("max_duration_minutes") val maxDurationMinutes: Int? = null,
    @SerialName("ticket_price") val ticketPrice: String = "Gratis",
    @SerialName("ticket_price_amount") val ticketPriceAmount: Int = 0,
    @SerialName("opening_hours") val openingHours: String = "07.00 - 18.00 WIB",
    @SerialName("operational_days") val operationalDays: String = "Setiap Hari (Senin - Minggu)",
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    val rating: Double = 0.0,
    @SerialName("review_count") val reviewCount: Int = 0,
    @SerialName("is_popular") val isPopular: Boolean = false,
    @SerialName("is_published") val isPublished: Boolean = true
)

@Serializable
data class PlaceInsertDto(
    val id: String,
    @SerialName("city_id") val cityId: String,
    @SerialName("category_id") val categoryId: String,
    val name: String,
    val location: String,
    val district: String,
    val description: String,
    val facilities: List<String>,
    val duration: String,
    @SerialName("min_duration_minutes") val minDurationMinutes: Int?,
    @SerialName("max_duration_minutes") val maxDurationMinutes: Int?,
    @SerialName("ticket_price") val ticketPrice: String,
    @SerialName("ticket_price_amount") val ticketPriceAmount: Int,
    @SerialName("opening_hours") val openingHours: String,
    @SerialName("operational_days") val operationalDays: String,
    @SerialName("image_url") val imageUrl: String?,
    val latitude: Double?,
    val longitude: Double?,
    @SerialName("created_by") val createdBy: String?,
    @SerialName("is_popular") val isPopular: Boolean,
    @SerialName("is_published") val isPublished: Boolean
)

@Serializable
data class PlaceUpdateDto(
    @SerialName("city_id") val cityId: String,
    @SerialName("category_id") val categoryId: String,
    val name: String,
    val location: String,
    val district: String,
    val description: String,
    val facilities: List<String>,
    val duration: String,
    @SerialName("min_duration_minutes") val minDurationMinutes: Int?,
    @SerialName("max_duration_minutes") val maxDurationMinutes: Int?,
    @SerialName("ticket_price") val ticketPrice: String,
    @SerialName("ticket_price_amount") val ticketPriceAmount: Int,
    @SerialName("opening_hours") val openingHours: String,
    @SerialName("operational_days") val operationalDays: String,
    @SerialName("image_url") val imageUrl: String?,
    val latitude: Double?,
    val longitude: Double?,
    @SerialName("is_popular") val isPopular: Boolean,
    @SerialName("is_published") val isPublished: Boolean
)

@Serializable
data class PlacePublishedUpdateDto(
    @SerialName("is_published") val isPublished: Boolean
)

@Serializable
data class PlacePhotoInsertDto(
    @SerialName("place_id") val placeId: String,
    @SerialName("image_url") val imageUrl: String,
    @SerialName("sort_order") val sortOrder: Int = 0
)

// -----------------------------------------------------------------------------
// Reviews, Helpful Votes & Moderation Reports (3NF: author via public_profiles)
// -----------------------------------------------------------------------------

@Serializable
data class ReviewDto(
    val id: String,
    @SerialName("place_id") val placeId: String,
    @SerialName("user_id") val userId: String,
    val rating: Double,
    val content: String,
    @SerialName("helpful_count") val helpfulCount: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    val author: PublicProfileEmbedDto? = null,
    val place: NamedRelationDto? = null
)

@Serializable
data class ReviewInsertDto(
    @SerialName("place_id") val placeId: String,
    @SerialName("user_id") val userId: String,
    val rating: Double,
    val content: String
)

@Serializable
data class ReviewUpdateDto(
    val rating: Double,
    val content: String
)

@Serializable
data class ReviewHelpfulVoteDto(
    @SerialName("review_id") val reviewId: String,
    @SerialName("user_id") val userId: String
)

@Serializable
data class ReviewReportInsertDto(
    @SerialName("review_id") val reviewId: String,
    @SerialName("reporter_id") val reporterId: String,
    val reason: String,
    val details: String = ""
)

@Serializable
data class ReviewReportSummaryDto(
    @SerialName("review_id") val reviewId: String
)

// -----------------------------------------------------------------------------
// Favorites & Visit Plans (3NF: visit_plans joins places live)
// -----------------------------------------------------------------------------

@Serializable
data class FavoriteDto(
    @SerialName("user_id") val userId: String,
    @SerialName("place_id") val placeId: String
)

@Serializable
data class VisitPlanDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("place_id") val placeId: String,
    @SerialName("start_date") val startDate: String,
    @SerialName("end_date") val endDate: String,
    @SerialName("visitor_count") val visitorCount: Int = 1,
    val notes: String = "",
    val status: String = "planned",
    @SerialName("created_at") val createdAt: String? = null,
    val place: PlaceSummaryEmbedDto? = null
)

@Serializable
data class VisitPlanInsertDto(
    @SerialName("user_id") val userId: String,
    @SerialName("place_id") val placeId: String,
    @SerialName("start_date") val startDate: String,
    @SerialName("end_date") val endDate: String,
    @SerialName("visitor_count") val visitorCount: Int,
    val notes: String,
    val status: String = "planned"
)

@Serializable
data class VisitPlanUpdateDto(
    @SerialName("start_date") val startDate: String,
    @SerialName("end_date") val endDate: String,
    @SerialName("visitor_count") val visitorCount: Int,
    val notes: String
)

@Serializable
data class VisitPlanStatusUpdateDto(
    val status: String
)

// -----------------------------------------------------------------------------
// Visitor Photo Gallery (3NF: author via public_profiles + caption update)
// -----------------------------------------------------------------------------

@Serializable
data class VisitorPhotoDto(
    val id: String,
    @SerialName("place_id") val placeId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("storage_path") val storagePath: String,
    @SerialName("image_url") val imageUrl: String,
    val caption: String = "",
    @SerialName("mime_type") val mimeType: String = "image/jpeg",
    @SerialName("file_size_bytes") val fileSizeBytes: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    val author: PublicProfileEmbedDto? = null,
    val place: NamedRelationDto? = null
)

@Serializable
data class VisitorPhotoInsertDto(
    @SerialName("place_id") val placeId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("storage_path") val storagePath: String,
    @SerialName("image_url") val imageUrl: String,
    val caption: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("file_size_bytes") val fileSizeBytes: Int
)

@Serializable
data class VisitorPhotoCaptionUpdateDto(
    val caption: String
)

// -----------------------------------------------------------------------------
// Mappers
// -----------------------------------------------------------------------------

object SupabaseMappers {

    private const val EDITED_THRESHOLD_MS = 2_000L

    fun fallbackDrawableForCity(cityId: String): Int = when (cityId.lowercase()) {
        "malang" -> R.drawable.img_destination_kayutangan
        "batu" -> R.drawable.img_destination_night_view
        "kab_malang" -> R.drawable.img_destination_bromo
        "jogja" -> R.drawable.img_city_yogyakarta
        "semarang" -> R.drawable.img_place_kota_lama
        "jkt" -> R.drawable.img_city_jakarta
        "solo" -> R.drawable.img_city_solo
        "bdg" -> R.drawable.img_city_bandung
        "sby" -> R.drawable.img_city_surabaya
        else -> R.drawable.img_destination_alun_tugu
    }

    fun fallbackDrawableForCategory(categoryId: String): Int = when (categoryId.lowercase()) {
        "cat_city" -> R.drawable.img_category_beach
        "cat_heritage" -> R.drawable.img_destination_cafe
        "cat_mountain" -> R.drawable.img_category_mountain
        "cat_nature" -> R.drawable.img_destination_waterfall
        "cat_family" -> R.drawable.img_destination_photo
        "cat_culinary" -> R.drawable.img_destination_culinary
        "cat_cafe" -> R.drawable.img_destination_cafe
        "cat_study" -> R.drawable.img_destination_kayutangan
        "cat_public_space" -> R.drawable.img_destination_alun_tugu
        else -> R.drawable.img_destination_photo
    }

    fun fallbackDrawableForPlace(placeId: String): Int = when (placeId.lowercase()) {
        "place_jodipan" -> R.drawable.img_destination_jodipan
        "place_kampung_tridi" -> R.drawable.img_destination_jodipan
        "place_kayutangan" -> R.drawable.img_destination_kayutangan
        "place_bromo" -> R.drawable.img_destination_bromo
        "place_alun_tugu" -> R.drawable.img_destination_alun_tugu
        "place_alun_malang" -> R.drawable.img_destination_alun_tugu
        "place_perpus_malang", "place_perpus_um" -> R.drawable.img_destination_kayutangan
        "place_toko_oen" -> R.drawable.img_destination_culinary
        "place_splendid_malang" -> R.drawable.img_destination_alun_tugu
        "place_lafayette_malang", "place_tuin_cafe" -> R.drawable.img_destination_cafe
        "place_museum_brawijaya" -> R.drawable.img_destination_kayutangan
        "place_waterfall" -> R.drawable.img_destination_waterfall
        "place_balekambang" -> R.drawable.img_category_beach
        "place_candi_singosari" -> R.drawable.img_destination_kayutangan
        "place_museum_angkut" -> R.drawable.img_destination_photo
        "place_alun_batu" -> R.drawable.img_destination_night_view
        "place_jatim_park_1" -> R.drawable.img_destination_photo
        "place_jatim_park_2" -> R.drawable.img_destination_photo
        "place_jatim_park_3" -> R.drawable.img_destination_night_view
        "place_malioboro" -> R.drawable.img_place_malioboro
        "place_taman_sari" -> R.drawable.img_city_yogyakarta
        "place_ibarbo_park" -> R.drawable.img_destination_photo
        "place_prambanan" -> R.drawable.img_city_yogyakarta
        "place_kota_lama" -> R.drawable.img_place_kota_lama
        "place_lawang_sewu" -> R.drawable.img_place_kota_lama
        "place_sam_poo_kong" -> R.drawable.img_place_kota_lama
        else -> R.drawable.img_destination_photo
    }

    fun fallbackGalleryForPlace(placeId: String): List<Int> = when (placeId.lowercase()) {
        "place_jodipan" -> listOf(R.drawable.img_destination_jodipan, R.drawable.img_destination_photo, R.drawable.img_destination_cafe)
        "place_kayutangan" -> listOf(R.drawable.img_destination_kayutangan, R.drawable.img_destination_cafe, R.drawable.img_destination_night_view)
        "place_bromo" -> listOf(R.drawable.img_destination_bromo, R.drawable.img_destination_photo, R.drawable.img_destination_night_view)
        "place_alun_tugu" -> listOf(R.drawable.img_destination_alun_tugu, R.drawable.img_destination_night_view)
        "place_waterfall" -> listOf(R.drawable.img_destination_waterfall, R.drawable.img_destination_photo)
        "place_museum_angkut" -> listOf(R.drawable.img_destination_photo, R.drawable.img_destination_night_view, R.drawable.img_destination_cafe)
        "place_alun_batu" -> listOf(R.drawable.img_destination_night_view, R.drawable.img_destination_culinary)
        "place_malioboro" -> listOf(R.drawable.img_place_malioboro, R.drawable.img_destination_night_view, R.drawable.img_destination_culinary)
        "place_kota_lama" -> listOf(R.drawable.img_place_kota_lama, R.drawable.img_destination_cafe)
        else -> listOf(fallbackDrawableForPlace(placeId))
    }

    fun fallbackCityName(cityId: String): String = when (cityId.lowercase()) {
        "malang" -> "Kota Malang"
        "batu" -> "Kota Batu"
        "kab_malang" -> "Kab. Malang"
        "jogja" -> "Yogyakarta"
        "semarang" -> "Semarang"
        else -> "Kota Malang"
    }

    fun ProfileDto.toDomain(isAdmin: Boolean = false): User = User(
        id = id,
        fullName = fullName.ifBlank { email.substringBefore("@").ifBlank { "Penjelajah" } },
        email = email,
        phone = phone,
        city = city,
        bio = bio,
        birthDate = birthDate.orEmpty(),
        gender = gender.orEmpty(),
        avatarUrl = avatarUrl?.takeIf { it.isNotBlank() },
        avatarStoragePath = avatarStoragePath?.takeIf { it.isNotBlank() },
        avatarResId = 0,
        isAdmin = isAdmin
    )

    fun CityDto.toDomain(): CityDestination = CityDestination(
        id = id,
        name = name,
        imageResId = fallbackDrawableForCity(id),
        imageUrl = imageUrl
    )

    fun CategoryDto.toDomain(): CategoryItem = CategoryItem(
        id = id,
        name = name,
        iconResId = fallbackDrawableForCategory(id),
        iconUrl = iconUrl
    )

    fun PlaceDto.toDomain(
        cityNameById: Map<String, String> = emptyMap(),
        categoryNameById: Map<String, String> = emptyMap()
    ): Place {
        val sortedPhotoUrls = placePhotos
            .sortedBy { it.sortOrder }
            .map { it.imageUrl }
            .filter { it.isNotBlank() }

        val resolvedCity = city?.name?.takeIf { it.isNotBlank() }
            ?: cityNameById[cityId]?.takeIf { it.isNotBlank() }
            ?: fallbackCityName(cityId)

        val resolvedCategory = category?.name?.takeIf { it.isNotBlank() }
            ?: categoryNameById[categoryId].orEmpty()

        return Place(
            id = id,
            name = name,
            location = location,
            district = district,
            city = resolvedCity,
            rating = rating,
            reviewCount = reviewCount,
            imageResId = fallbackDrawableForPlace(id),
            imageUrl = imageUrl,
            galleryImageResIds = if (sortedPhotoUrls.isNotEmpty() || !imageUrl.isNullOrBlank()) emptyList() else fallbackGalleryForPlace(id),
            galleryImageUrls = sortedPhotoUrls,
            description = description,
            facilities = facilities.filter { it.isNotBlank() },
            duration = Place.formatDurationRange(minDurationMinutes, maxDurationMinutes, duration),
            minDurationMinutes = minDurationMinutes,
            maxDurationMinutes = maxDurationMinutes,
            ticketPrice = ticketPrice,
            ticketPriceAmount = ticketPriceAmount,
            openingHours = openingHours,
            operationalDays = operationalDays,
            latitude = latitude,
            longitude = longitude,
            isPopular = isPopular,
            isPublished = isPublished,
            category = resolvedCategory,
            cityId = cityId,
            categoryId = categoryId
        )
    }

    fun ReviewDto.toDomain(
        fallbackPlaceName: String = "",
        isHelpfulByMe: Boolean = false,
        isReportedByMe: Boolean = false
    ): Review {
        val resolvedPlaceName = place?.name?.takeIf { it.isNotBlank() } ?: fallbackPlaceName
        val createdEpoch = parseIsoEpochMs(createdAt)
        val edited = isTimestampEdited(createdAt, updatedAt)
        return Review(
            id = id,
            placeId = placeId,
            userId = userId,
            authorName = author?.fullName?.takeIf { it.isNotBlank() } ?: "Penjelajah",
            authorAvatarUrl = author?.avatarUrl?.takeIf { it.isNotBlank() },
            authorAvatarResId = 0,
            rating = rating,
            date = formatTimestampLabel(createdAt),
            content = content,
            placeName = resolvedPlaceName,
            isEdited = edited,
            helpfulCount = helpfulCount.coerceAtLeast(0),
            isHelpfulByMe = isHelpfulByMe,
            isReportedByMe = isReportedByMe,
            createdAtEpochMs = createdEpoch
        )
    }

    fun VisitPlanDto.toDomain(
        fallbackPlaceName: String = "Destinasi Wisata",
        fallbackPlaceLocation: String = "",
        fallbackImageUrl: String? = null
    ): VisitPlan {
        val parsedStart = runCatching { LocalDate.parse(startDate) }.getOrElse { LocalDate.now() }
        val parsedEnd = runCatching { LocalDate.parse(endDate) }.getOrElse { parsedStart }
        val duration = (ChronoUnit.DAYS.between(parsedStart, parsedEnd).toInt() + 1).coerceAtLeast(1)
        val formattedStart = "${IndonesianDateFormatter.dayOfWeekShort(parsedStart.dayOfWeek)}, ${IndonesianDateFormatter.dayMonthYear(parsedStart)}"
        val formattedEnd = "${IndonesianDateFormatter.dayOfWeekShort(parsedEnd.dayOfWeek)}, ${IndonesianDateFormatter.dayMonthYear(parsedEnd)}"
        return VisitPlan(
            id = id,
            placeId = placeId,
            placeName = place?.name?.takeIf { it.isNotBlank() } ?: fallbackPlaceName,
            placeLocation = place?.location?.takeIf { it.isNotBlank() } ?: fallbackPlaceLocation,
            imageResId = fallbackDrawableForPlace(placeId),
            imageUrl = place?.imageUrl?.takeIf { it.isNotBlank() } ?: fallbackImageUrl,
            startDate = formattedStart,
            endDate = formattedEnd,
            durationDays = duration,
            visitorCount = visitorCount,
            notes = notes,
            status = VisitPlanStatus.fromCode(status),
            startEpochDay = parsedStart.toEpochDay(),
            endEpochDay = parsedEnd.toEpochDay(),
            createdAt = parseIsoEpochMs(createdAt)
        )
    }

    fun PlaceReviewSummaryDto.toDomain(): ReviewMetrics = ReviewMetrics(
        overallRating = averageRating.coerceIn(0.0, 5.0),
        totalReviews = totalCount.coerceAtLeast(0),
        starCounts = mapOf(
            5 to star5.coerceAtLeast(0),
            4 to star4.coerceAtLeast(0),
            3 to star3.coerceAtLeast(0),
            2 to star2.coerceAtLeast(0),
            1 to star1.coerceAtLeast(0)
        )
    )

    fun VisitorPhotoDto.toDomain(fallbackPlaceName: String = ""): VisitorPhoto = VisitorPhoto(
        id = id,
        placeId = placeId,
        placeName = place?.name?.takeIf { it.isNotBlank() } ?: fallbackPlaceName,
        userId = userId,
        uploaderName = author?.fullName?.takeIf { it.isNotBlank() } ?: "Penjelajah",
        uploaderAvatarUrl = author?.avatarUrl?.takeIf { it.isNotBlank() },
        storagePath = storagePath,
        imageUrl = imageUrl,
        fallbackResId = 0,
        caption = caption,
        createdAtLabel = formatTimestampLabel(createdAt),
        isEdited = isTimestampEdited(createdAt, updatedAt)
    )

    fun extractStoragePathFromPublicUrl(publicUrl: String?, bucketName: String): String? {
        if (publicUrl.isNullOrBlank()) return null
        val marker = "/storage/v1/object/public/$bucketName/"
        val idx = publicUrl.indexOf(marker)
        if (idx < 0) return null
        return publicUrl.substring(idx + marker.length).substringBefore('?').takeIf { it.isNotBlank() }
    }

    fun isTimestampEdited(createdAt: String?, updatedAt: String?): Boolean {
        if (createdAt.isNullOrBlank() || updatedAt.isNullOrBlank()) return false
        val created = parseIsoEpochMs(createdAt)
        val updated = parseIsoEpochMs(updatedAt)
        return created > 0L && updated - created > EDITED_THRESHOLD_MS
    }

    fun parseIsoEpochMs(isoString: String?): Long {
        if (isoString.isNullOrBlank()) return 0L
        return runCatching { Instant.parse(isoString).toEpochMilli() }.getOrDefault(0L)
    }

    fun formatTimestampLabel(isoString: String?): String {
        if (isoString.isNullOrBlank()) return "Baru saja"
        return runCatching {
            val instant = Instant.parse(isoString)
            val date = instant.atZone(ZoneId.systemDefault()).toLocalDate()
            IndonesianDateFormatter.dayMonthYear(date)
        }.getOrElse { "Baru saja" }
    }
}
