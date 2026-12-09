package com.arvian.jelajahkota.feature.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.model.VisitorPhoto
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.repository.GalleryRepository
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PlaceGalleryViewModel(
    private val galleryRepository: GalleryRepository,
    private val placesRepository: PlacesRepository,
    private val authRepository: AuthRepository,
    private val placeId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaceGalleryUiState(placeId = placeId, isLoading = true))
    val uiState: StateFlow<PlaceGalleryUiState> = _uiState.asStateFlow()

    init {
        observeGallery()
        viewModelScope.launch {
            galleryRepository.refreshPhotosForPlace(placeId)
        }
    }

    private fun observeGallery() {
        viewModelScope.launch {
            combine(
                galleryRepository.getPhotosForPlace(placeId),
                placesRepository.getPlaceById(placeId),
                authRepository.getCurrentUser(),
                galleryRepository.hasMorePhotosForPlace(placeId)
            ) { photos, place, user, hasMore ->
                GallerySnapshot(photos, place?.name.orEmpty(), user, hasMore)
            }.collect { snapshot ->
                _uiState.update { current ->
                    current.copy(
                        placeName = snapshot.placeName,
                        photos = snapshot.photos,
                        currentUser = snapshot.user,
                        hasMore = snapshot.hasMore,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                galleryRepository.refreshPhotosForPlace(placeId)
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
                galleryRepository.loadMorePhotosForPlace(placeId)
            } finally {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun uploadPhoto(bytes: ByteArray, declaredMimeType: String?, caption: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploading = true, errorMessage = null) }
            val result = galleryRepository.uploadPhoto(
                placeId = placeId,
                bytes = bytes,
                declaredMimeType = declaredMimeType,
                caption = caption
            )
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            actionMessage = "Foto berhasil diunggah ke galeri pengunjung!"
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            errorMessage = error.message ?: "Gagal mengunggah foto."
                        )
                    }
                }
            )
        }
    }

    fun updateCaption(photoId: String, caption: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingCaption = true, dialogErrorMessage = null, errorMessage = null) }
            val result = galleryRepository.updatePhotoCaption(
                photoId = photoId,
                caption = caption.trim().take(VisitorPhoto.MAX_CAPTION_LENGTH)
            )
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSavingCaption = false,
                            editCaptionSuccess = true,
                            dialogErrorMessage = null,
                            actionMessage = "Keterangan foto berhasil diperbarui."
                        )
                    }
                },
                onFailure = { error ->
                    val message = error.message ?: "Gagal memperbarui keterangan foto."
                    _uiState.update {
                        it.copy(
                            isSavingCaption = false,
                            dialogErrorMessage = message,
                            errorMessage = message
                        )
                    }
                }
            )
        }
    }

    fun deletePhoto(photo: VisitorPhoto) {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            val result = galleryRepository.deletePhoto(photo)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(actionMessage = "Foto berhasil dihapus.") }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(errorMessage = error.message ?: "Gagal menghapus foto.")
                    }
                }
            )
        }
    }

    fun consumeEditCaptionSuccess() {
        _uiState.update { it.copy(editCaptionSuccess = false) }
    }

    fun reportError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, dialogErrorMessage = null) }
    }

    fun consumeActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    private data class GallerySnapshot(
        val photos: List<VisitorPhoto>,
        val placeName: String,
        val user: User?,
        val hasMore: Boolean
    )

    class Factory(
        private val galleryRepository: GalleryRepository,
        private val placesRepository: PlacesRepository,
        private val authRepository: AuthRepository,
        private val placeId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlaceGalleryViewModel(galleryRepository, placesRepository, authRepository, placeId) as T
        }
    }
}
