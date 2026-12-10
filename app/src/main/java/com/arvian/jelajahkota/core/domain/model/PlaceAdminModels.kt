package com.arvian.jelajahkota.core.domain.model

const val MAX_OFFICIAL_PLACE_PHOTOS = 8

sealed interface PlacePhotoSubmission {
    data class Existing(val imageUrl: String) : PlacePhotoSubmission

    class NewUpload(
        val bytes: ByteArray,
        val mimeType: String?
    ) : PlacePhotoSubmission
}

data class PlaceUpsertInput(
    val id: String? = null,
    val cityId: String,
    val categoryId: String,
    val name: String,
    val location: String,
    val district: String = "",
    val description: String = "",
    val facilities: List<String> = emptyList(),
    val minDurationMinutes: Int? = 60,
    val maxDurationMinutes: Int? = 120,
    val ticketPrice: String = "Gratis",
    val ticketPriceAmount: Int = 0,
    val openingHours: String = "08.00 - 17.00 WIB",
    val operationalDays: String = "Setiap Hari",
    val imageUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isPopular: Boolean = false,
    val isPublished: Boolean = true
)

/**
 * Thrown when an admin attempts to permanently delete a place that is still referenced
 * by user-owned reviews, visit plans, or visitor photos (`ON DELETE RESTRICT`, SQLSTATE 23503).
 */
class PlaceHasRelationsException(
    message: String = "Tempat ini masih memiliki ulasan, rencana kunjungan, atau foto pengunjung sehingga tidak dapat dihapus permanen. Nonaktifkan publikasinya agar disembunyikan dari pengguna."
) : IllegalStateException(message)
