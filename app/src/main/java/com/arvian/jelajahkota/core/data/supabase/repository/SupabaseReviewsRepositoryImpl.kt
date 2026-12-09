package com.arvian.jelajahkota.core.data.supabase.repository

import com.arvian.jelajahkota.core.common.dispatcher.DefaultDispatcherProvider
import com.arvian.jelajahkota.core.common.dispatcher.DispatcherProvider
import com.arvian.jelajahkota.core.data.supabase.SupabaseErrorMapper
import com.arvian.jelajahkota.core.data.supabase.dto.PlaceReviewSummaryDto
import com.arvian.jelajahkota.core.data.supabase.dto.ReviewDto
import com.arvian.jelajahkota.core.data.supabase.dto.ReviewHelpfulVoteDto
import com.arvian.jelajahkota.core.data.supabase.dto.ReviewInsertDto
import com.arvian.jelajahkota.core.data.supabase.dto.ReviewReportInsertDto
import com.arvian.jelajahkota.core.data.supabase.dto.ReviewReportSummaryDto
import com.arvian.jelajahkota.core.data.supabase.dto.ReviewUpdateDto
import com.arvian.jelajahkota.core.data.supabase.dto.SupabaseMappers.toDomain
import com.arvian.jelajahkota.core.domain.model.Review
import com.arvian.jelajahkota.core.domain.model.ReviewMetrics
import com.arvian.jelajahkota.core.domain.model.ReviewReportReason
import com.arvian.jelajahkota.core.domain.repository.ReviewsRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Collections

/**
 * Full 3NF Supabase [ReviewsRepository]:
 * - Joins live `author:public_profiles(full_name, avatar_url)` (never stores stale author copies)
 * - Scopes queries per `place_id` with offset pagination ([PAGE_SIZE])
 * - Enforces 1 review per user per destination (`UNIQUE (place_id, user_id)`) & 5..2000 char rules
 * - Tracks per-user helpful votes & moderation reports
 */
class SupabaseReviewsRepositoryImpl(
    private val client: SupabaseClient,
    private val authRepository: SupabaseAuthRepositoryImpl,
    private val onReviewsMutated: (suspend () -> Unit)? = null,
    dispatchers: DispatcherProvider = DefaultDispatcherProvider()
) : ReviewsRepository {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val reviewsByPlace = MutableStateFlow<Map<String, List<Review>>>(emptyMap())
    private val summaryByPlace = MutableStateFlow<Map<String, ReviewMetrics>>(emptyMap())
    private val hasMoreByPlace = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val loadedPlaces = MutableStateFlow<Set<String>>(emptySet())
    private val myReviewsState = MutableStateFlow<List<Review>>(emptyList())
    private val myReviewsLoaded = MutableStateFlow(false)
    private val helpfulVoteIds = MutableStateFlow<Set<String>>(emptySet())
    private val reportedReviewIds = MutableStateFlow<Set<String>>(emptySet())
    private val inFlightHelpfulIds = Collections.synchronizedSet(mutableSetOf<String>())
    @Volatile
    private var lastLoadedUserId: String? = null

    init {
        scope.launch {
            authRepository.getCurrentUser().collect { user ->
                if (user == null) {
                    lastLoadedUserId = null
                    myReviewsState.value = emptyList()
                    helpfulVoteIds.value = emptySet()
                    reportedReviewIds.value = emptySet()
                    myReviewsLoaded.value = true
                } else {
                    if (lastLoadedUserId != null && lastLoadedUserId != user.id) {
                        myReviewsState.value = emptyList()
                        helpfulVoteIds.value = emptySet()
                        reportedReviewIds.value = emptySet()
                        myReviewsLoaded.value = false
                    }
                    lastLoadedUserId = user.id
                    refreshUserReviewState(user.id)
                }
            }
        }
    }

    private suspend fun refreshUserReviewState(userId: String): Result<Unit> {
        return try {
            coroutineScope {
                val myDeferred = async {
                    client.from("reviews")
                        .select(columns = MY_REVIEW_SELECT_COLUMNS) {
                            filter { eq("user_id", userId) }
                            order("created_at", Order.DESCENDING)
                        }
                        .decodeList<ReviewDto>()
                }
                val votesDeferred = async {
                    runCatching {
                        client.from("review_helpful_votes")
                            .select { filter { eq("user_id", userId) } }
                            .decodeList<ReviewHelpfulVoteDto>()
                            .map { it.reviewId }
                            .toSet()
                    }.getOrDefault(emptySet())
                }
                val reportsDeferred = async {
                    runCatching {
                        client.from("review_reports")
                            .select(columns = Columns.raw("review_id")) {
                                filter { eq("reporter_id", userId) }
                            }
                            .decodeList<ReviewReportSummaryDto>()
                            .map { it.reviewId }
                            .toSet()
                    }.getOrDefault(emptySet())
                }

                val myRows = myDeferred.await()
                val votes = votesDeferred.await()
                val reports = reportsDeferred.await()

                helpfulVoteIds.value = votes
                reportedReviewIds.value = reports
                myReviewsState.value = myRows.map { dto ->
                    dto.toDomain(
                        isHelpfulByMe = dto.id in votes,
                        isReportedByMe = dto.id in reports
                    )
                }
            }
            myReviewsLoaded.value = true
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            myReviewsLoaded.value = true
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memuat ulasan Anda.")
                )
            )
        }
    }

    private suspend fun refreshSummaryForPlace(placeId: String) {
        if (placeId.isBlank()) return
        runCatching {
            val dto = client.postgrest.rpc(
                function = "get_place_review_summary",
                parameters = buildJsonObject { put("p_place_id", placeId) }
            ).decodeList<PlaceReviewSummaryDto>().firstOrNull()
            if (dto != null) {
                summaryByPlace.update { it + (placeId to dto.toDomain()) }
            }
        }
    }

    override suspend fun refreshReviewsForPlace(placeId: String): Result<Unit> {
        if (placeId.isBlank()) return Result.success(Unit)
        return try {
            coroutineScope {
                val listDeferred = async {
                    client.from("reviews")
                        .select(columns = PLACE_REVIEW_SELECT_COLUMNS) {
                            filter { eq("place_id", placeId) }
                            order("created_at", Order.DESCENDING)
                            range(0L, PAGE_SIZE.toLong()) // request PAGE_SIZE + 1 to detect hasMore
                        }
                        .decodeList<ReviewDto>()
                }
                val summaryDeferred = async { refreshSummaryForPlace(placeId) }

                val rows = listDeferred.await()
                summaryDeferred.await()

                val hasMore = rows.size > PAGE_SIZE
                val pageItems = rows.take(PAGE_SIZE).map { dto ->
                    dto.toDomain(
                        isHelpfulByMe = dto.id in helpfulVoteIds.value,
                        isReportedByMe = dto.id in reportedReviewIds.value
                    )
                }

                reviewsByPlace.update { it + (placeId to pageItems) }
                hasMoreByPlace.update { it + (placeId to hasMore) }
                loadedPlaces.update { it + placeId }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            loadedPlaces.update { it + placeId }
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memuat daftar ulasan.")
                )
            )
        }
    }

    override suspend fun loadMoreReviewsForPlace(placeId: String): Result<Unit> {
        if (placeId.isBlank()) return Result.success(Unit)
        val existing = reviewsByPlace.value[placeId].orEmpty()
        if (hasMoreByPlace.value[placeId] == false) return Result.success(Unit)

        return try {
            val from = existing.size.toLong()
            val to = from + PAGE_SIZE.toLong() // +1 sentinel for hasMore
            val rows = client.from("reviews")
                .select(columns = PLACE_REVIEW_SELECT_COLUMNS) {
                    filter { eq("place_id", placeId) }
                    order("created_at", Order.DESCENDING)
                    range(from, to)
                }
                .decodeList<ReviewDto>()

            val hasMore = rows.size > PAGE_SIZE
            val newItems = rows.take(PAGE_SIZE).map { dto ->
                dto.toDomain(
                    isHelpfulByMe = dto.id in helpfulVoteIds.value,
                    isReportedByMe = dto.id in reportedReviewIds.value
                )
            }
            val merged = (existing + newItems).distinctBy { it.id }
            reviewsByPlace.update { it + (placeId to merged) }
            hasMoreByPlace.update { it + (placeId to hasMore) }
            loadedPlaces.update { it + placeId }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memuat ulasan lainnya.")
                )
            )
        }
    }

    override suspend fun refreshMyReviews(): Result<Unit> {
        val userId = authRepository.currentUserIdOrNull() ?: return Result.success(Unit)
        return refreshUserReviewState(userId)
    }

    override suspend fun purgeCachedUserContent(userId: String) {
        if (userId.isBlank()) return
        reviewsByPlace.update { current ->
            current.mapValues { (_, list) -> list.filterNot { it.userId == userId } }
        }
        myReviewsState.update { current -> current.filterNot { it.userId == userId } }
        summaryByPlace.value = emptyMap()
        helpfulVoteIds.value = emptySet()
        reportedReviewIds.value = emptySet()
    }

    override suspend fun syncAuthorProfile(userId: String, fullName: String, avatarUrl: String?) {
        if (userId.isBlank()) return
        val cleanName = fullName.ifBlank { "Penjelajah" }
        val cleanAvatar = avatarUrl?.takeIf { it.isNotBlank() }

        reviewsByPlace.update { current ->
            current.mapValues { (_, list) ->
                list.map { r ->
                    if (r.userId == userId) {
                        r.copy(authorName = cleanName, authorAvatarUrl = cleanAvatar)
                    } else {
                        r
                    }
                }
            }
        }
        myReviewsState.update { list ->
            list.map { r ->
                if (r.userId == userId) {
                    r.copy(authorName = cleanName, authorAvatarUrl = cleanAvatar)
                } else {
                    r
                }
            }
        }
    }

    override fun getReviewsForPlace(placeId: String): Flow<List<Review>> =
        combine(reviewsByPlace, helpfulVoteIds, reportedReviewIds) { byPlace, votes, reports ->
            byPlace[placeId].orEmpty().map { review ->
                review.copy(
                    isHelpfulByMe = review.id in votes,
                    isReportedByMe = review.id in reports
                )
            }
        }

    override fun getAllReviews(): Flow<List<Review>> =
        combine(myReviewsState, reviewsByPlace) { mine, byPlace ->
            (mine + byPlace.values.flatten()).distinctBy { it.id }
        }

    override fun getReviewsByUser(userId: String): Flow<List<Review>> =
        myReviewsState.map { list ->
            if (userId.isBlank()) emptyList() else list.filter { it.userId == userId }
        }

    override fun getReviewMetricsForPlace(placeId: String): Flow<ReviewMetrics> =
        combine(getReviewsForPlace(placeId), summaryByPlace) { placeReviews, summaries ->
            summaries[placeId] ?: ReviewMetrics.fromReviews(placeReviews)
        }

    override fun hasMoreReviewsForPlace(placeId: String): Flow<Boolean> =
        hasMoreByPlace.map { it[placeId] == true }

    override fun hasLoadedReviewsForPlace(placeId: String): Flow<Boolean> =
        loadedPlaces.map { placeId in it }

    override fun hasLoadedMyReviews(): Flow<Boolean> = myReviewsLoaded.asStateFlow()

    override suspend fun submitReview(review: Review): Result<Review> {
        val activeUser = authRepository.currentUserOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu untuk menulis ulasan."))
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
        val clampedRating = review.rating.coerceIn(1.0, 5.0)

        val payload = ReviewInsertDto(
            placeId = review.placeId,
            userId = activeUser.id,
            rating = clampedRating,
            content = trimmed
        )

        return try {
            val savedDto = client.from("reviews")
                .insert(payload) { select(columns = MY_REVIEW_SELECT_COLUMNS) }
                .decodeSingle<ReviewDto>()

            val saved = savedDto.toDomain(fallbackPlaceName = review.placeName).let { mapped ->
                if (mapped.authorName == "Penjelajah" && activeUser.fullName.isNotBlank()) {
                    mapped.copy(authorName = activeUser.fullName, authorAvatarUrl = activeUser.avatarUrl)
                } else {
                    mapped
                }
            }

            reviewsByPlace.update { current ->
                val list = current[review.placeId].orEmpty().filterNot { it.id == saved.id }
                current + (review.placeId to (listOf(saved) + list))
            }
            loadedPlaces.update { it + review.placeId }
            myReviewsState.update { current ->
                listOf(saved) + current.filterNot { it.id == saved.id }
            }
            scope.launch {
                refreshSummaryForPlace(review.placeId)
                onReviewsMutated?.invoke()
            }
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(
                        error = e,
                        fallback = "Gagal mengirim ulasan.",
                        duplicateMessage = "Anda sudah pernah mengulas destinasi ini. Gunakan tombol Edit untuk memperbaruinya."
                    )
                )
            )
        }
    }

    override suspend fun updateReview(
        reviewId: String,
        rating: Double,
        content: String
    ): Result<Review> {
        val userId = authRepository.currentUserIdOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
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
        val clampedRating = rating.coerceIn(1.0, 5.0)

        return try {
            val saved = client.from("reviews")
                .update(ReviewUpdateDto(rating = clampedRating, content = trimmed)) {
                    select(columns = MY_REVIEW_SELECT_COLUMNS)
                    filter {
                        eq("id", reviewId)
                        eq("user_id", userId)
                    }
                }
                .decodeSingle<ReviewDto>()
                .toDomain(
                    isHelpfulByMe = reviewId in helpfulVoteIds.value,
                    isReportedByMe = reviewId in reportedReviewIds.value
                )

            reviewsByPlace.update { current ->
                current.mapValues { (_, list) ->
                    list.map { existing ->
                        if (existing.id == reviewId) {
                            saved.copy(placeName = saved.placeName.ifBlank { existing.placeName })
                        } else {
                            existing
                        }
                    }
                }
            }
            myReviewsState.update { current ->
                current.map { existing ->
                    if (existing.id == reviewId) {
                        saved.copy(placeName = saved.placeName.ifBlank { existing.placeName })
                    } else {
                        existing
                    }
                }
            }
            scope.launch {
                refreshSummaryForPlace(saved.placeId)
                onReviewsMutated?.invoke()
            }
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memperbarui ulasan.")
                )
            )
        }
    }

    override suspend fun deleteReview(reviewId: String): Result<Unit> {
        val userId = authRepository.currentUserIdOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        val affectedPlaceId = findCachedReview(reviewId)?.placeId
        return try {
            client.from("reviews").delete {
                filter {
                    eq("id", reviewId)
                    eq("user_id", userId)
                }
            }
            reviewsByPlace.update { current ->
                current.mapValues { (_, list) -> list.filterNot { it.id == reviewId } }
            }
            myReviewsState.update { current -> current.filterNot { it.id == reviewId } }
            helpfulVoteIds.update { it - reviewId }
            reportedReviewIds.update { it - reviewId }
            scope.launch {
                if (!affectedPlaceId.isNullOrBlank()) {
                    refreshSummaryForPlace(affectedPlaceId)
                }
                onReviewsMutated?.invoke()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal menghapus ulasan.")
                )
            )
        }
    }

    override suspend fun toggleHelpful(reviewId: String): Result<Boolean> {
        val userId = authRepository.currentUserIdOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu untuk menilai ulasan."))

        val target = findCachedReview(reviewId)
        if (target != null && target.userId == userId) {
            return Result.failure(IllegalArgumentException("Anda tidak dapat menandai ulasan sendiri sebagai membantu."))
        }

        if (!inFlightHelpfulIds.add(reviewId)) {
            return Result.success(reviewId in helpfulVoteIds.value)
        }

        val wasHelpful = reviewId in helpfulVoteIds.value
        val nextState = !wasHelpful
        val delta = if (nextState) 1 else -1

        // Optimistic update
        applyHelpfulDelta(reviewId, nextState, delta)

        return try {
            if (nextState) {
                client.from("review_helpful_votes")
                    .insert(ReviewHelpfulVoteDto(reviewId = reviewId, userId = userId))
            } else {
                client.from("review_helpful_votes").delete {
                    filter {
                        eq("review_id", reviewId)
                        eq("user_id", userId)
                    }
                }
            }
            Result.success(nextState)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Rollback optimistic update on failure
            applyHelpfulDelta(reviewId, wasHelpful, -delta)
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memperbarui tanda membantu.")
                )
            )
        } finally {
            inFlightHelpfulIds.remove(reviewId)
        }
    }

    override suspend fun reportReview(
        reviewId: String,
        reason: ReviewReportReason,
        details: String
    ): Result<Unit> {
        val userId = authRepository.currentUserIdOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu untuk melaporkan ulasan."))

        val target = findCachedReview(reviewId)
        if (target != null && target.userId == userId) {
            return Result.failure(IllegalArgumentException("Anda tidak dapat melaporkan ulasan milik sendiri."))
        }

        return try {
            client.from("review_reports").insert(
                ReviewReportInsertDto(
                    reviewId = reviewId,
                    reporterId = userId,
                    reason = reason.code,
                    details = details.trim().take(500)
                )
            )
            reportedReviewIds.update { it + reviewId }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val raw = e.message.orEmpty().lowercase()
            if (raw.contains("23505") || raw.contains("duplicate key") || raw.contains("unique constraint")) {
                reportedReviewIds.update { it + reviewId }
            }
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(
                        error = e,
                        fallback = "Gagal mengirim laporan ulasan.",
                        duplicateMessage = "Anda sudah pernah melaporkan ulasan ini."
                    )
                )
            )
        }
    }

    private fun findCachedReview(reviewId: String): Review? =
        reviewsByPlace.value.values.asSequence().flatten().firstOrNull { it.id == reviewId }
            ?: myReviewsState.value.firstOrNull { it.id == reviewId }

    private fun applyHelpfulDelta(reviewId: String, isHelpful: Boolean, delta: Int) {
        helpfulVoteIds.update { current ->
            if (isHelpful) current + reviewId else current - reviewId
        }
        reviewsByPlace.update { current ->
            current.mapValues { (_, list) ->
                list.map { r ->
                    if (r.id == reviewId) {
                        r.copy(
                            helpfulCount = (r.helpfulCount + delta).coerceAtLeast(0),
                            isHelpfulByMe = isHelpful
                        )
                    } else {
                        r
                    }
                }
            }
        }
    }

    companion object {
        const val PAGE_SIZE = 15

        internal val PLACE_REVIEW_SELECT_COLUMNS = Columns.raw(
            "id, place_id, user_id, rating, content, helpful_count, created_at, updated_at, " +
                "author:public_profiles(full_name, avatar_url)"
        )

        internal val MY_REVIEW_SELECT_COLUMNS = Columns.raw(
            "id, place_id, user_id, rating, content, helpful_count, created_at, updated_at, " +
                "author:public_profiles(full_name, avatar_url), place:places(name)"
        )
    }
}
