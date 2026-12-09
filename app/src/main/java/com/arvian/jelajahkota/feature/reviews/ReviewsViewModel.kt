package com.arvian.jelajahkota.feature.reviews

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.domain.model.Review
import com.arvian.jelajahkota.core.domain.model.ReviewMetrics
import com.arvian.jelajahkota.core.domain.model.ReviewReportReason
import com.arvian.jelajahkota.core.domain.model.ReviewSortOption
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import com.arvian.jelajahkota.core.domain.repository.ProfileRepository
import com.arvian.jelajahkota.core.domain.repository.ReviewsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Immutable
data class ReviewsUiState(
    val placeId: String = "",
    val placeName: String = "",
    val searchQuery: String = "",
    val selectedStarFilter: Int? = null,
    val sortOption: ReviewSortOption = ReviewSortOption.NEWEST,
    val reviews: List<Review> = emptyList(),
    val metrics: ReviewMetrics = ReviewMetrics(),
    val currentUser: User? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val isSubmitting: Boolean = false,
    val dialogErrorMessage: String? = null,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
    val submitSuccess: Boolean = false,
    val reportSuccess: Boolean = false
) {
    val isLoggedIn: Boolean get() = currentUser != null

    val userOwnReview: Review?
        get() {
            val uid = currentUser?.id?.takeIf { it.isNotBlank() } ?: return null
            return reviews.firstOrNull { it.userId == uid }
        }

    val hasUserReviewed: Boolean get() = userOwnReview != null

    val filteredReviews: List<Review>
        get() {
            val starFiltered = if (selectedStarFilter == null) {
                reviews
            } else {
                reviews.filter { it.rating.roundToInt().coerceIn(1, 5) == selectedStarFilter }
            }

            val queryFiltered = if (searchQuery.isBlank()) {
                starFiltered
            } else {
                starFiltered.filter {
                    it.content.contains(searchQuery, ignoreCase = true) ||
                        it.authorName.contains(searchQuery, ignoreCase = true)
                }
            }

            val sorted = when (sortOption) {
                ReviewSortOption.NEWEST -> queryFiltered.sortedByDescending { it.createdAtEpochMs }
                ReviewSortOption.MOST_HELPFUL -> queryFiltered.sortedWith(
                    compareByDescending<Review> { it.helpfulCount }
                        .thenByDescending { it.createdAtEpochMs }
                )
                ReviewSortOption.HIGHEST_RATING -> queryFiltered.sortedWith(
                    compareByDescending<Review> { it.rating }
                        .thenByDescending { it.createdAtEpochMs }
                )
                ReviewSortOption.LOWEST_RATING -> queryFiltered.sortedWith(
                    compareBy<Review> { it.rating }
                        .thenByDescending { it.createdAtEpochMs }
                )
            }

            // Pin authenticated user's own review at top so they can spot & edit it easily
            val uid = currentUser?.id?.takeIf { it.isNotBlank() } ?: return sorted
            val (own, others) = sorted.partition { it.userId == uid }
            return own + others
        }
}

class ReviewsViewModel(
    private val reviewsRepository: ReviewsRepository,
    private val profileRepository: ProfileRepository,
    private val placeId: String,
    private val placesRepository: PlacesRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewsUiState(placeId = placeId, isLoading = true))
    val uiState: StateFlow<ReviewsUiState> = _uiState.asStateFlow()

    init {
        loadReviews(placeId)
        viewModelScope.launch {
            reviewsRepository.refreshReviewsForPlace(placeId)
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onStarFilterToggle(star: Int) {
        _uiState.update { current ->
            val next = if (current.selectedStarFilter == star) null else star.coerceIn(1, 5)
            current.copy(selectedStarFilter = next)
        }
    }

    fun clearStarFilter() {
        _uiState.update { it.copy(selectedStarFilter = null) }
    }

    fun onSortOptionSelected(option: ReviewSortOption) {
        _uiState.update { it.copy(sortOption = option) }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                reviewsRepository.refreshReviewsForPlace(placeId)
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoadingMore || !state.hasMore) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            try {
                reviewsRepository.loadMoreReviewsForPlace(placeId)
            } finally {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun submitReview(rating: Int, content: String) {
        val trimmedContent = content.trim()
        val validationError = validateReviewContent(trimmedContent)
        if (validationError != null) {
            _uiState.update { it.copy(dialogErrorMessage = validationError, errorMessage = validationError) }
            return
        }
        val state = _uiState.value
        val author = state.currentUser
        if (author == null) {
            val msg = "Silakan masuk terlebih dahulu untuk menulis ulasan."
            _uiState.update { it.copy(dialogErrorMessage = msg, errorMessage = msg) }
            return
        }
        val existingOwn = state.userOwnReview
        if (existingOwn != null) {
            val msg = "Anda sudah pernah mengulas destinasi ini. Gunakan tombol Edit untuk memperbaruinya."
            _uiState.update { it.copy(dialogErrorMessage = msg, errorMessage = msg) }
            return
        }
        val clampedRating = rating.coerceIn(1, 5).toDouble()

        val newReview = Review(
            id = "rev_${System.currentTimeMillis()}",
            placeId = state.placeId,
            userId = author.id,
            authorName = author.fullName.ifBlank { "Penjelajah" },
            authorAvatarUrl = author.avatarUrl,
            authorAvatarResId = author.avatarResId,
            rating = clampedRating,
            date = "Baru saja",
            content = trimmedContent,
            placeName = state.placeName,
            createdAtEpochMs = System.currentTimeMillis()
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, dialogErrorMessage = null, errorMessage = null) }
            val result = reviewsRepository.submitReview(newReview)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            submitSuccess = true,
                            dialogErrorMessage = null,
                            actionMessage = "Terima kasih! Ulasan Anda telah dipublikasikan."
                        )
                    }
                },
                onFailure = { error ->
                    val message = error.message ?: "Gagal mengirim ulasan."
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            dialogErrorMessage = message,
                            errorMessage = message
                        )
                    }
                }
            )
        }
    }

    fun updateReview(reviewId: String, rating: Int, content: String) {
        val trimmedContent = content.trim()
        val validationError = validateReviewContent(trimmedContent)
        if (validationError != null) {
            _uiState.update { it.copy(dialogErrorMessage = validationError, errorMessage = validationError) }
            return
        }
        val clampedRating = rating.coerceIn(1, 5).toDouble()

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, dialogErrorMessage = null, errorMessage = null) }
            val result = reviewsRepository.updateReview(reviewId, clampedRating, trimmedContent)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            submitSuccess = true,
                            dialogErrorMessage = null,
                            actionMessage = "Ulasan berhasil diperbarui."
                        )
                    }
                },
                onFailure = { error ->
                    val message = error.message ?: "Gagal memperbarui ulasan."
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            dialogErrorMessage = message,
                            errorMessage = message
                        )
                    }
                }
            )
        }
    }

    fun deleteReview(reviewId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = reviewsRepository.deleteReview(reviewId)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = "Ulasan berhasil dihapus."
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Gagal menghapus ulasan."
                        )
                    }
                }
            )
        }
    }

    fun toggleHelpful(reviewId: String) {
        viewModelScope.launch {
            val result = reviewsRepository.toggleHelpful(reviewId)
            result.onFailure { error ->
                _uiState.update {
                    it.copy(errorMessage = error.message ?: "Gagal memperbarui tanda membantu.")
                }
            }
        }
    }

    fun reportReview(reviewId: String, reason: ReviewReportReason, details: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, dialogErrorMessage = null, errorMessage = null) }
            val result = reviewsRepository.reportReview(reviewId, reason, details)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            reportSuccess = true,
                            dialogErrorMessage = null,
                            actionMessage = "Terima kasih. Laporan ulasan Anda telah dikirim untuk ditinjau."
                        )
                    }
                },
                onFailure = { error ->
                    val message = error.message ?: "Gagal mengirim laporan ulasan."
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            dialogErrorMessage = message,
                            errorMessage = message
                        )
                    }
                }
            )
        }
    }

    fun consumeSubmitSuccess() {
        _uiState.update { it.copy(submitSuccess = false) }
    }

    fun consumeReportSuccess() {
        _uiState.update { it.copy(reportSuccess = false) }
    }

    fun consumeActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, dialogErrorMessage = null) }
    }

    fun clearDialogError() {
        _uiState.update { it.copy(dialogErrorMessage = null) }
    }

    private fun validateReviewContent(trimmed: String): String? = when {
        trimmed.isBlank() -> "Isi ulasan tidak boleh kosong."
        trimmed.length < Review.MIN_CONTENT_LENGTH ->
            "Isi ulasan minimal ${Review.MIN_CONTENT_LENGTH} karakter."
        trimmed.length > Review.MAX_CONTENT_LENGTH ->
            "Isi ulasan maksimal ${Review.MAX_CONTENT_LENGTH} karakter."
        else -> null
    }

    private fun loadReviews(placeId: String) {
        viewModelScope.launch {
            val resolvedPlaceName = placesRepository?.getPlaceById(placeId)?.firstOrNull()?.name.orEmpty()
            combine(
                reviewsRepository.getReviewsForPlace(placeId),
                reviewsRepository.getReviewMetricsForPlace(placeId),
                profileRepository.getProfile(),
                reviewsRepository.hasMoreReviewsForPlace(placeId)
            ) { list, metrics, user, hasMore ->
                ReviewsSnapshot(list, metrics, user, hasMore)
            }.collect { snapshot ->
                _uiState.update { current ->
                    current.copy(
                        placeName = resolvedPlaceName.ifBlank { current.placeName },
                        reviews = snapshot.reviews,
                        metrics = snapshot.metrics,
                        currentUser = snapshot.user,
                        hasMore = snapshot.hasMore,
                        isLoading = false
                    )
                }
            }
        }
    }

    private data class ReviewsSnapshot(
        val reviews: List<Review>,
        val metrics: ReviewMetrics,
        val user: User?,
        val hasMore: Boolean
    )

    class Factory(
        private val reviewsRepository: ReviewsRepository,
        private val profileRepository: ProfileRepository,
        private val placeId: String,
        private val placesRepository: PlacesRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReviewsViewModel(reviewsRepository, profileRepository, placeId, placesRepository) as T
        }
    }
}
