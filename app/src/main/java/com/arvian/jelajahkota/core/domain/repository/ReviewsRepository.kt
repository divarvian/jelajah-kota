package com.arvian.jelajahkota.core.domain.repository

import com.arvian.jelajahkota.core.domain.model.Review
import com.arvian.jelajahkota.core.domain.model.ReviewMetrics
import com.arvian.jelajahkota.core.domain.model.ReviewReportReason
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface ReviewsRepository {
    fun getReviewsForPlace(placeId: String): Flow<List<Review>>
    fun getAllReviews(): Flow<List<Review>>
    fun getReviewsByUser(userId: String): Flow<List<Review>>
    fun getReviewMetricsForPlace(placeId: String): Flow<ReviewMetrics>
    fun hasMoreReviewsForPlace(placeId: String): Flow<Boolean> = flowOf(false)
    fun hasLoadedReviewsForPlace(placeId: String): Flow<Boolean> = flowOf(true)
    fun hasLoadedMyReviews(): Flow<Boolean> = flowOf(true)

    suspend fun refreshReviewsForPlace(placeId: String): Result<Unit> = Result.success(Unit)
    suspend fun loadMoreReviewsForPlace(placeId: String): Result<Unit> = Result.success(Unit)
    suspend fun refreshMyReviews(): Result<Unit> = Result.success(Unit)
    suspend fun syncAuthorProfile(userId: String, fullName: String, avatarUrl: String?) = Unit
    suspend fun purgeCachedUserContent(userId: String) = Unit

    suspend fun submitReview(review: Review): Result<Review>
    suspend fun updateReview(reviewId: String, rating: Double, content: String): Result<Review>
    suspend fun deleteReview(reviewId: String): Result<Unit>
    suspend fun toggleHelpful(reviewId: String): Result<Boolean>
    suspend fun reportReview(
        reviewId: String,
        reason: ReviewReportReason,
        details: String = ""
    ): Result<Unit>
}
