package com.arvian.jelajahkota.feature.gallery

import androidx.compose.runtime.Immutable
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.model.VisitorPhoto

@Immutable
data class PlaceGalleryUiState(
    val placeId: String = "",
    val placeName: String = "",
    val photos: List<VisitorPhoto> = emptyList(),
    val currentUser: User? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val isUploading: Boolean = false,
    val isSavingCaption: Boolean = false,
    val editCaptionSuccess: Boolean = false,
    val dialogErrorMessage: String? = null,
    val errorMessage: String? = null,
    val actionMessage: String? = null
) {
    val isLoggedIn: Boolean get() = currentUser != null
}
