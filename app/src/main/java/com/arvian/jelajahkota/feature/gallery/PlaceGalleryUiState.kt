package com.arvian.jelajahkota.feature.gallery

import androidx.compose.runtime.Immutable
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.model.VisitorPhoto

@Immutable
data class PlaceGalleryUiState(
    val placeId: String = "",
    val placeName: String = "",
    val photos: List<VisitorPhoto> = emptyList(),
    val availablePlaces: List<Place> = emptyList(),
    val showMineOnly: Boolean = false,
    val selectedPlaceFilterId: String? = null,
    val currentUser: User? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val isUploading: Boolean = false,
    val uploadSuccess: Boolean = false,
    val uploadErrorMessage: String? = null,
    val isSavingCaption: Boolean = false,
    val editCaptionSuccess: Boolean = false,
    val isDeleting: Boolean = false,
    val deleteSuccess: Boolean = false,
    val dialogErrorMessage: String? = null,
    val errorMessage: String? = null,
    val actionMessage: String? = null
) {
    val isGlobalMode: Boolean get() = placeId.isBlank()
    val isLoggedIn: Boolean get() = currentUser != null

    val placeNameLookup: Map<String, String>
        get() = availablePlaces.associate { it.id to it.name }

    val displayedPhotos: List<VisitorPhoto>
        get() {
            if (!isGlobalMode) return photos
            val uid = currentUser?.id
            return photos.filter { photo ->
                val matchesOwner = !showMineOnly || (uid != null && photo.userId == uid)
                val matchesPlace = selectedPlaceFilterId.isNullOrBlank() || photo.placeId == selectedPlaceFilterId
                matchesOwner && matchesPlace
            }
        }
}
