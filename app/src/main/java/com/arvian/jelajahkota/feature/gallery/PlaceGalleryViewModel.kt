package com.arvian.jelajahkota.feature.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.domain.model.Place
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
    private val placeId: String = "",
    initialShowMineOnly: Boolean = false
) : ViewModel() {

    private val isGlobalMode = placeId.isBlank()

    private val _uiState = MutableStateFlow(
        PlaceGalleryUiState(
            placeId = placeId,
            placeName = if (isGlobalMode) "" else placesRepository.getCachedPlaceById(placeId)?.name.orEmpty(),
            availablePlaces = placesRepository.getCachedPlaces().sortedBy { it.name.lowercase() },
            showMineOnly = isGlobalMode && initialShowMineOnly,
            isLoading = true
        )
    )
    val uiState: StateFlow<PlaceGalleryUiState> = _uiState.asStateFlow()

    init {
        observeGallery()
        viewModelScope.launch {
            val result = if (isGlobalMode) {
                galleryRepository.refreshAllPhotos()
            } else {
                galleryRepository.refreshPhotosForPlace(placeId)
            }
            result.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message
                            ?: "Gagal memuat galeri foto. Periksa koneksi internetmu."
                    )
                }
            }
        }
    }

    private fun observeGallery() {
        viewModelScope.launch {
            val photosFlow = if (isGlobalMode) {
                galleryRepository.getAllPhotos()
            } else {
                galleryRepository.getPhotosForPlace(placeId)
            }
            val hasMoreFlow = if (isGlobalMode) {
                galleryRepository.hasMoreAllPhotos()
            } else {
                galleryRepository.hasMorePhotosForPlace(placeId)
            }
            val loadedFlow = if (isGlobalMode) {
                galleryRepository.hasLoadedAllPhotos()
            } else {
                galleryRepository.hasLoadedPhotosForPlace(placeId)
            }

            combine(
                combine(
                    photosFlow,
                    placesRepository.getPlaces(),
                    authRepository.getCurrentUser()
                ) { photos, places, user -> Triple(photos, places, user) },
                combine(hasMoreFlow, loadedFlow) { hasMore, loaded -> Pair(hasMore, loaded) }
            ) { (photos, places, user), (hasMore, loaded) ->
                val resolvedName = if (isGlobalMode) {
                    ""
                } else {
                    places.firstOrNull { it.id == placeId }?.name.orEmpty()
                }
                GallerySnapshot(
                    photos = photos,
                    placeName = resolvedName,
                    places = places.sortedBy { it.name.lowercase() },
                    user = user,
                    hasMore = hasMore,
                    hasLoaded = loaded
                )
            }.collect { snapshot ->
                val nameById = snapshot.places.associate { it.id to it.name }
                val enrichedPhotos = snapshot.photos.map { photo ->
                    if (photo.placeName.isNotBlank()) photo
                    else photo.copy(placeName = nameById[photo.placeId].orEmpty())
                }
                _uiState.update { current ->
                    current.copy(
                        placeName = snapshot.placeName.ifBlank { current.placeName },
                        photos = enrichedPhotos,
                        availablePlaces = snapshot.places,
                        currentUser = snapshot.user,
                        showMineOnly = if (snapshot.user == null) false else current.showMineOnly,
                        hasMore = snapshot.hasMore,
                        isLoading = !snapshot.hasLoaded && enrichedPhotos.isEmpty()
                    )
                }
            }
        }
    }

    fun setShowMineOnly(mineOnly: Boolean) {
        if (!isGlobalMode) return
        _uiState.update { it.copy(showMineOnly = mineOnly && it.currentUser != null) }
    }

    fun selectPlaceFilter(filterPlaceId: String?) {
        if (!isGlobalMode) return
        _uiState.update { current ->
            val next = if (filterPlaceId.isNullOrBlank() || current.selectedPlaceFilterId == filterPlaceId) {
                null
            } else {
                filterPlaceId
            }
            current.copy(selectedPlaceFilterId = next)
        }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            try {
                val result = if (isGlobalMode) {
                    galleryRepository.refreshAllPhotos()
                } else {
                    galleryRepository.refreshPhotosForPlace(placeId)
                }
                result.onFailure { error ->
                    _uiState.update {
                        it.copy(
                            errorMessage = error.message
                                ?: "Gagal menyegarkan galeri foto. Periksa koneksi internetmu."
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoadingMore || !state.hasMore) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, errorMessage = null) }
            try {
                val result = if (isGlobalMode) {
                    galleryRepository.loadMoreAllPhotos()
                } else {
                    galleryRepository.loadMorePhotosForPlace(placeId)
                }
                result.onFailure { error ->
                    _uiState.update {
                        it.copy(errorMessage = error.message ?: "Gagal memuat foto lainnya.")
                    }
                }
            } finally {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun uploadPhoto(
        bytes: ByteArray,
        declaredMimeType: String?,
        caption: String,
        targetPlaceId: String = placeId
    ) {
        if (_uiState.value.isUploading) return
        val resolvedPlaceId = targetPlaceId.trim().ifBlank { placeId }
        if (resolvedPlaceId.isBlank()) {
            _uiState.update {
                it.copy(uploadErrorMessage = "Pilih destinasi terlebih dahulu sebelum mengunggah foto.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isUploading = true, uploadErrorMessage = null, errorMessage = null)
            }
            val result = galleryRepository.uploadPhoto(
                placeId = resolvedPlaceId,
                bytes = bytes,
                declaredMimeType = declaredMimeType,
                caption = caption.trim().take(VisitorPhoto.MAX_CAPTION_LENGTH)
            )
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            uploadSuccess = true,
                            uploadErrorMessage = null,
                            actionMessage = "Foto berhasil diunggah ke galeri pengunjung!"
                        )
                    }
                },
                onFailure = { error ->
                    val message = error.message ?: "Gagal mengunggah foto."
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            uploadErrorMessage = message
                        )
                    }
                }
            )
        }
    }

    fun updateCaption(photoId: String, caption: String) {
        if (_uiState.value.isSavingCaption) return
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
                            dialogErrorMessage = message
                        )
                    }
                }
            )
        }
    }

    fun deletePhoto(photo: VisitorPhoto) {
        if (_uiState.value.isDeleting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, errorMessage = null) }
            val result = galleryRepository.deletePhoto(photo)
            result.fold(
                onSuccess = {
                    val partialWarning = galleryRepository.consumePartialDeleteWarning()
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            deleteSuccess = true,
                            actionMessage = partialWarning ?: "Foto berhasil dihapus."
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            errorMessage = error.message ?: "Gagal menghapus foto."
                        )
                    }
                }
            )
        }
    }

    fun consumeUploadSuccess() {
        _uiState.update { it.copy(uploadSuccess = false) }
    }

    fun consumeEditCaptionSuccess() {
        _uiState.update { it.copy(editCaptionSuccess = false) }
    }

    fun consumeDeleteSuccess() {
        _uiState.update { it.copy(deleteSuccess = false) }
    }

    fun clearUploadError() {
        _uiState.update { it.copy(uploadErrorMessage = null) }
    }

    fun reportError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun clearError() {
        _uiState.update {
            it.copy(errorMessage = null, dialogErrorMessage = null, uploadErrorMessage = null)
        }
    }

    fun consumeActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    private data class GallerySnapshot(
        val photos: List<VisitorPhoto>,
        val placeName: String,
        val places: List<Place>,
        val user: User?,
        val hasMore: Boolean,
        val hasLoaded: Boolean
    )

    class Factory(
        private val galleryRepository: GalleryRepository,
        private val placesRepository: PlacesRepository,
        private val authRepository: AuthRepository,
        private val placeId: String = "",
        private val initialShowMineOnly: Boolean = false
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlaceGalleryViewModel(
                galleryRepository = galleryRepository,
                placesRepository = placesRepository,
                authRepository = authRepository,
                placeId = placeId,
                initialShowMineOnly = initialShowMineOnly
            ) as T
        }
    }
}
