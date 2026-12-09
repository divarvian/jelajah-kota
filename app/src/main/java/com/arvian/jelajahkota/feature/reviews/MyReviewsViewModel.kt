package com.arvian.jelajahkota.feature.reviews

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.domain.model.Review
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import com.arvian.jelajahkota.core.domain.repository.ProfileRepository
import com.arvian.jelajahkota.core.domain.repository.ReviewsRepository
import com.arvian.jelajahkota.core.domain.validation.ReviewValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class MyReviewDisplayItem(
    val review: Review,
    val placeImageUrl: String? = null,
    val placeImageResId: Int = 0
)

@Immutable
data class MyReviewsUiState(
    val items: List<MyReviewDisplayItem> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isSubmitting: Boolean = false,
    val editSuccess: Boolean = false,
    val dialogErrorMessage: String? = null,
    val errorMessage: String? = null,
    val actionMessage: String? = null
) {
    val reviews: List<Review>
        get() = items.map { it.review }
}

class MyReviewsViewModel(
    private val reviewsRepository: ReviewsRepository,
    private val profileRepository: ProfileRepository,
    private val placesRepository: PlacesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MyReviewsUiState(isLoading = true))
    val uiState: StateFlow<MyReviewsUiState> = _uiState.asStateFlow()

    init {
        observeMyReviews()
        viewModelScope.launch {
            val result = reviewsRepository.refreshMyReviews()
            result.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message
                            ?: "Gagal memuat ulasan Anda. Periksa koneksi internet Anda."
                    )
                }
            }
        }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            try {
                val result = reviewsRepository.refreshMyReviews()
                result.onFailure { error ->
                    _uiState.update {
                        it.copy(
                            errorMessage = error.message
                                ?: "Gagal menyegarkan ulasan Anda."
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private fun observeMyReviews() {
        viewModelScope.launch {
            combine(
                profileRepository.getProfile(),
                reviewsRepository.getAllReviews(),
                placesRepository.getPlaces(),
                reviewsRepository.hasLoadedMyReviews()
            ) { user, allReviews, places, loaded ->
                if (user == null) {
                    Pair(emptyList<MyReviewDisplayItem>(), loaded)
                } else {
                    val placesById = places.associateBy { it.id }
                    val items = allReviews
                        .filter { it.userId == user.id }
                        .sortedByDescending { it.createdAtEpochMs }
                        .map { review ->
                            val place = placesById[review.placeId]
                            val enriched = if (review.placeName.isBlank()) {
                                review.copy(placeName = place?.name ?: "Destinasi Wisata")
                            } else {
                                review
                            }
                            MyReviewDisplayItem(
                                review = enriched,
                                placeImageUrl = place?.imageUrl,
                                placeImageResId = place?.imageResId ?: 0
                            )
                        }
                    Pair(items, loaded)
                }
            }.collect { (myItems, loaded) ->
                _uiState.update {
                    it.copy(
                        items = myItems,
                        isLoading = !loaded && myItems.isEmpty()
                    )
                }
            }
        }
    }

    fun updateReview(reviewId: String, rating: Int, content: String) {
        if (_uiState.value.isSubmitting) return
        val validationError = ReviewValidator.validate(rating, content)
        if (validationError != null) {
            _uiState.update { it.copy(dialogErrorMessage = validationError, errorMessage = validationError) }
            return
        }
        val trimmed = content.trim()
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, dialogErrorMessage = null, errorMessage = null) }
            val result = reviewsRepository.updateReview(
                reviewId = reviewId,
                rating = rating.coerceIn(1, 5).toDouble(),
                content = trimmed
            )
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            editSuccess = true,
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
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = reviewsRepository.deleteReview(reviewId)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(isSubmitting = false, actionMessage = "Ulasan berhasil dihapus.")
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

    fun consumeEditSuccess() {
        _uiState.update { it.copy(editSuccess = false) }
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

    class Factory(
        private val reviewsRepository: ReviewsRepository,
        private val profileRepository: ProfileRepository,
        private val placesRepository: PlacesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MyReviewsViewModel(reviewsRepository, profileRepository, placesRepository) as T
        }
    }
}
