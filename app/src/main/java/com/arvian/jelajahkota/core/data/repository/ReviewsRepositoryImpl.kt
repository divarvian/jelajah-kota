package com.arvian.jelajahkota.core.data.repository

import com.arvian.jelajahkota.core.domain.model.Review
import com.arvian.jelajahkota.core.domain.model.ReviewMetrics
import com.arvian.jelajahkota.core.domain.model.ReviewReportReason
import com.arvian.jelajahkota.core.domain.repository.ReviewsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class ReviewsRepositoryImpl(
    private val sessionStore: UserSessionStore? = null
) : ReviewsRepository {

    private val reviews = MutableStateFlow(
        listOf(
            Review(
                id = "rev_1",
                placeId = "place_jodipan",
                userId = "user_budi",
                authorName = "Budi Santoso",
                rating = 5.0,
                date = "2 hari lalu",
                content = "Tempatnya sangat bersih, spot fotonya instagramable banget! Warga sekitar juga ramah-ramah dalam menyambut pengunjung.",
                placeName = "Kampung Warna-Warni Jodipan",
                helpfulCount = 6,
                createdAtEpochMs = 1_765_000_000_000L
            ),
            Review(
                id = "rev_2",
                placeId = "place_jodipan",
                userId = "user_dimas",
                authorName = "Dimas Anggara",
                rating = 4.6,
                date = "2 minggu lalu",
                content = "Akses lokasi sangat mudah dijangkau dari stasiun kereta Kota Malang. Jembatan kacanya seru banget buat foto.",
                placeName = "Kampung Warna-Warni Jodipan",
                helpfulCount = 3,
                createdAtEpochMs = 1_764_000_000_000L
            ),
            Review(
                id = "rev_3",
                placeId = "place_kayutangan",
                userId = "user_siti",
                authorName = "Siti Rahmawati",
                rating = 4.8,
                date = "1 minggu lalu",
                content = "Suasana heritage yang sangat kental. Paling bagus dikunjungi sore hari menjelang senja saat lampu-lampu jalan mulai menyala.",
                placeName = "Kayutangan Heritage",
                helpfulCount = 4,
                createdAtEpochMs = 1_764_500_000_000L
            ),
            Review(
                id = "rev_4",
                placeId = "place_bromo",
                userId = "user_nadia",
                authorName = "Nadia Putri",
                rating = 5.0,
                date = "3 hari lalu",
                content = "Sunrise dari Bukit Penanjakan benar-benar luar biasa! Pastikan bawa jaket tebal karena suhu pagi sangat dingin.",
                placeName = "Gunung Bromo & Lautan Pasir",
                helpfulCount = 9,
                createdAtEpochMs = 1_764_900_000_000L
            ),
            Review(
                id = "rev_5",
                placeId = "place_malioboro",
                userId = "user_raka",
                authorName = "Raka Pratama",
                rating = 4.9,
                date = "5 hari lalu",
                content = "Jalur pedestrian sekarang sangat rapi dan nyaman untuk jalan kaki malam hari sambil kulineran gudeg & angkringan.",
                placeName = "Malioboro",
                helpfulCount = 5,
                createdAtEpochMs = 1_764_700_000_000L
            ),
            Review(
                id = "rev_6",
                placeId = "place_kota_lama",
                userId = "user_ayu",
                authorName = "Ayu Lestari",
                rating = 4.7,
                date = "1 minggu lalu",
                content = "Arsitektur kolonialnya terawat dengan sangat apik. Banyak kafe estetik dan toko barang antik yang menarik.",
                placeName = "Kota Lama Semarang",
                helpfulCount = 2,
                createdAtEpochMs = 1_764_400_000_000L
            ),
            Review(
                id = "rev_7",
                placeId = "place_alun_tugu",
                userId = "user_fajar",
                authorName = "Fajar Nugroho",
                rating = 4.6,
                date = "4 hari lalu",
                content = "Taman kota yang sangat asri dan sejuk untuk jogging pagi. Kolam teratai di sekeliling tugu terlihat indah.",
                placeName = "Alun-Alun Tugu Malang",
                helpfulCount = 1,
                createdAtEpochMs = 1_764_800_000_000L
            ),
            Review(
                id = "rev_8",
                placeId = "place_waterfall",
                userId = "user_intan",
                authorName = "Intan Permata",
                rating = 4.7,
                date = "6 hari lalu",
                content = "Air terjunnya segar dan trek menuju lokasi sangat aman untuk keluarga. Taman labirinnya juga seru dicoba!",
                placeName = "Coban Rondo & Taman Labirin",
                helpfulCount = 3,
                createdAtEpochMs = 1_764_600_000_000L
            )
        )
    )

    private val helpfulVotesByUser = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    private val reportedByUser = MutableStateFlow<Map<String, Set<String>>>(emptyMap())

    private fun activeScopeKey(): String = sessionStore?.currentUser?.value?.id ?: "_local_default"

    private fun decoratedReviewsFlow(): Flow<List<Review>> {
        val userFlow = sessionStore?.currentUser ?: flowOf(null)
        return combine(reviews, userFlow, helpfulVotesByUser, reportedByUser) { list, user, votesMap, reportsMap ->
            val key = if (sessionStore == null) "_local_default" else user?.id
            val userVotes = if (key == null) emptySet() else votesMap[key].orEmpty()
            val userReports = if (key == null) emptySet() else reportsMap[key].orEmpty()
            list.map { r ->
                r.copy(
                    isHelpfulByMe = r.id in userVotes,
                    isReportedByMe = r.id in userReports
                )
            }
        }
    }

    override fun getReviewsForPlace(placeId: String): Flow<List<Review>> =
        decoratedReviewsFlow().map { list -> list.filter { it.placeId == placeId } }

    override fun getAllReviews(): Flow<List<Review>> = decoratedReviewsFlow()

    override fun getReviewsByUser(userId: String): Flow<List<Review>> =
        decoratedReviewsFlow().map { list ->
            if (userId.isBlank()) emptyList() else list.filter { it.userId == userId }
        }

    override suspend fun purgeCachedUserContent(userId: String) {
        if (userId.isBlank()) return
        reviews.update { current -> current.filterNot { it.userId == userId } }
        helpfulVotesByUser.update { it - userId }
        reportedByUser.update { it - userId }
    }

    override fun getReviewMetricsForPlace(placeId: String): Flow<ReviewMetrics> =
        getReviewsForPlace(placeId).map { placeReviews ->
            ReviewMetrics.fromReviews(placeReviews)
        }

    override suspend fun syncAuthorProfile(userId: String, fullName: String, avatarUrl: String?) {
        if (userId.isBlank()) return
        val cleanName = fullName.ifBlank { "Penjelajah" }
        val cleanAvatar = avatarUrl?.takeIf { it.isNotBlank() }
        reviews.update { current ->
            current.map { r ->
                if (r.userId == userId) {
                    r.copy(authorName = cleanName, authorAvatarUrl = cleanAvatar)
                } else {
                    r
                }
            }
        }
    }

    override suspend fun submitReview(review: Review): Result<Review> {
        val trimmed = review.content.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Isi ulasan tidak boleh kosong."))
        }
        if (trimmed.length < Review.MIN_CONTENT_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Isi ulasan minimal ${Review.MIN_CONTENT_LENGTH} karakter.")
            )
        }
        if (trimmed.length > Review.MAX_CONTENT_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Isi ulasan maksimal ${Review.MAX_CONTENT_LENGTH} karakter.")
            )
        }
        if (review.rating !in 1.0..5.0) {
            return Result.failure(IllegalArgumentException("Rating harus antara 1 sampai 5."))
        }
        val duplicate = review.userId.isNotBlank() && reviews.value.any {
            it.placeId == review.placeId && it.userId == review.userId
        }
        if (duplicate) {
            return Result.failure(
                IllegalStateException("Anda sudah pernah mengulas destinasi ini. Gunakan tombol Edit untuk memperbaruinya.")
            )
        }
        val saved = review.copy(
            content = trimmed,
            createdAtEpochMs = if (review.createdAtEpochMs > 0L) review.createdAtEpochMs else System.currentTimeMillis()
        )
        reviews.update { current -> listOf(saved) + current }
        return Result.success(saved)
    }

    override suspend fun updateReview(
        reviewId: String,
        rating: Double,
        content: String
    ): Result<Review> {
        val trimmed = content.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Isi ulasan tidak boleh kosong."))
        }
        if (trimmed.length < Review.MIN_CONTENT_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Isi ulasan minimal ${Review.MIN_CONTENT_LENGTH} karakter.")
            )
        }
        if (trimmed.length > Review.MAX_CONTENT_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Isi ulasan maksimal ${Review.MAX_CONTENT_LENGTH} karakter.")
            )
        }
        if (rating !in 1.0..5.0) {
            return Result.failure(IllegalArgumentException("Rating harus antara 1 sampai 5."))
        }
        var updatedReview: Review? = null
        reviews.update { current ->
            current.map { existing ->
                if (existing.id == reviewId) {
                    existing.copy(
                        rating = rating,
                        content = trimmed,
                        isEdited = true
                    ).also { updatedReview = it }
                } else {
                    existing
                }
            }
        }
        return updatedReview?.let { Result.success(it) }
            ?: Result.failure(NoSuchElementException("Ulasan tidak ditemukan."))
    }

    override suspend fun deleteReview(reviewId: String): Result<Unit> {
        val existed = reviews.value.any { it.id == reviewId }
        if (!existed) {
            return Result.failure(NoSuchElementException("Ulasan tidak ditemukan."))
        }
        reviews.update { current -> current.filterNot { it.id == reviewId } }
        return Result.success(Unit)
    }

    override suspend fun toggleHelpful(reviewId: String): Result<Boolean> {
        val target = reviews.value.firstOrNull { it.id == reviewId }
            ?: return Result.failure(NoSuchElementException("Ulasan tidak ditemukan."))
        val activeUserId = sessionStore?.currentUser?.value?.id
        if (sessionStore != null && activeUserId == null) {
            return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu untuk menilai ulasan."))
        }
        if (activeUserId != null && target.userId == activeUserId) {
            return Result.failure(IllegalArgumentException("Anda tidak dapat menandai ulasan sendiri sebagai membantu."))
        }
        val scopeKey = activeScopeKey()
        val wasHelpful = reviewId in helpfulVotesByUser.value[scopeKey].orEmpty()
        val next = !wasHelpful
        helpfulVotesByUser.update { byUser ->
            val current = byUser[scopeKey].orEmpty()
            byUser + (scopeKey to if (next) current + reviewId else current - reviewId)
        }
        reviews.update { current ->
            current.map { existing ->
                if (existing.id == reviewId) {
                    existing.copy(
                        helpfulCount = (existing.helpfulCount + if (next) 1 else -1).coerceAtLeast(0)
                    )
                } else {
                    existing
                }
            }
        }
        return Result.success(next)
    }

    override suspend fun reportReview(
        reviewId: String,
        reason: ReviewReportReason,
        details: String
    ): Result<Unit> {
        val target = reviews.value.firstOrNull { it.id == reviewId }
            ?: return Result.failure(NoSuchElementException("Ulasan tidak ditemukan."))
        val activeUserId = sessionStore?.currentUser?.value?.id
        if (sessionStore != null && activeUserId == null) {
            return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu untuk melaporkan ulasan."))
        }
        if (activeUserId != null && target.userId == activeUserId) {
            return Result.failure(IllegalArgumentException("Anda tidak dapat melaporkan ulasan milik sendiri."))
        }
        val scopeKey = activeScopeKey()
        if (reviewId in reportedByUser.value[scopeKey].orEmpty()) {
            return Result.failure(IllegalStateException("Anda sudah pernah melaporkan ulasan ini."))
        }
        reportedByUser.update { byUser ->
            byUser + (scopeKey to (byUser[scopeKey].orEmpty() + reviewId))
        }
        return Result.success(Unit)
    }
}
