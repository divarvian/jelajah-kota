package com.arvian.jelajahkota.feature.places

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.common.location.LocationProvider
import com.arvian.jelajahkota.core.common.location.NoOpLocationProvider
import com.arvian.jelajahkota.core.common.location.UserCoordinates
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.PlaceHasRelationsException
import com.arvian.jelajahkota.core.domain.model.Review
import com.arvian.jelajahkota.core.domain.model.ReviewMetrics
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.model.VisitorPhoto
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.repository.FavoritesRepository
import com.arvian.jelajahkota.core.domain.repository.GalleryRepository
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import com.arvian.jelajahkota.core.domain.repository.ReviewsRepository
import com.arvian.jelajahkota.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Immutable
data class PlaceGalleryMedia(
    val key: String,
    val imageUrl: String? = null,
    val drawableResId: Int = 0
)

@Immutable
data class PlaceDetailUiState(
    val place: Place? = null,
    val isFavorite: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isAdmin: Boolean = false,
    val isAdminActionBusy: Boolean = false,
    val deletedSuccess: Boolean = false,
    val showArchiveFallbackDialog: Boolean = false,
    val hasUserReview: Boolean = false,
    val latestReview: Review? = null,
    val reviewsCount: Int = 0,
    val effectiveRating: Double = 0.0,
    val visitorPhotosCount: Int = 0,
    val userLocation: UserCoordinates? = null,
    val isDescriptionExpanded: Boolean = false,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val galleryImages: List<Int>
        get() {
            val p = place ?: return emptyList()
            return if (p.galleryImageResIds.isNotEmpty()) {
                p.galleryImageResIds.distinct()
            } else if (p.imageResId != 0) {
                listOf(p.imageResId)
            } else {
                emptyList()
            }
        }

    val galleryMedia: List<PlaceGalleryMedia>
        get() {
            val p = place ?: return emptyList()
            val remoteUrls = buildList {
                if (!p.imageUrl.isNullOrBlank()) add(p.imageUrl)
                p.galleryImageUrls.filter { it.isNotBlank() }.forEach { add(it) }
            }.distinct()
            if (remoteUrls.isNotEmpty()) {
                return remoteUrls.mapIndexed { idx, url ->
                    PlaceGalleryMedia(key = "url_${idx}_$url", imageUrl = url, drawableResId = p.imageResId)
                }
            }
            return galleryImages.map { resId ->
                PlaceGalleryMedia(key = "res_$resId", imageUrl = null, drawableResId = resId)
            }
        }

    val distanceLabel: String?
        get() {
            val p = place ?: return null
            val loc = userLocation ?: return null
            return p.distanceKmFrom(loc.latitude, loc.longitude)?.let(Place::formatDistanceLabel)
        }
}

class PlaceDetailViewModel(
    private val placesRepository: PlacesRepository,
    private val favoritesRepository: FavoritesRepository,
    private val reviewsRepository: ReviewsRepository,
    private val authRepository: AuthRepository? = null,
    private val placeId: String,
    private val locationProvider: LocationProvider = NoOpLocationProvider(),
    private val preferencesRepository: UserPreferencesRepository? = null,
    private val galleryRepository: GalleryRepository? = null
) : ViewModel() {

    private val initialPlace = placesRepository.getCachedPlaceById(placeId)
    private val initialLocationEnabled = preferencesRepository?.cachedAppSettings()?.locationEnabled ?: false
    private val initialUser = authRepository?.currentUserSnapshot()
    private val initialLoggedIn = initialUser != null

    private val _uiState = MutableStateFlow(
        PlaceDetailUiState(
            place = initialPlace,
            isLoggedIn = initialLoggedIn,
            isAdmin = initialUser?.isAdmin == true,
            reviewsCount = initialPlace?.reviewCount ?: 0,
            effectiveRating = initialPlace?.rating ?: 0.0,
            userLocation = if (initialLocationEnabled) locationProvider.userLocation.value else null,
            isLoading = initialPlace == null
        )
    )
    val uiState: StateFlow<PlaceDetailUiState> = _uiState.asStateFlow()

    init {
        loadDetail()
        viewModelScope.launch {
            reviewsRepository.refreshReviewsForPlace(placeId)
        }
        viewModelScope.launch {
            galleryRepository?.refreshPhotosForPlace(placeId)
        }
    }

    private fun loadDetail() {
        viewModelScope.launch {
            val userFlow = authRepository?.getCurrentUser() ?: flowOf(null)
            val locationEnabledFlow = preferencesRepository?.observeAppSettings()?.map { it.locationEnabled }
                ?: flowOf(false)
            val visitorPhotosFlow = galleryRepository?.getPhotosForPlace(placeId) ?: flowOf(emptyList())

            combine(
                combine(
                    placesRepository.getPlaceById(placeId),
                    favoritesRepository.isFavorite(placeId),
                    reviewsRepository.getReviewsForPlace(placeId),
                    reviewsRepository.getReviewMetricsForPlace(placeId)
                ) { place, isFavorite, reviews, summary ->
                    PrimarySnapshot(place, isFavorite, reviews, summary)
                },
                combine(
                    userFlow,
                    locationProvider.userLocation,
                    locationEnabledFlow,
                    reviewsRepository.hasLoadedReviewsForPlace(placeId)
                ) { user, coords, locationEnabled, reviewsLoaded ->
                    SessionSnapshot(
                        user = user,
                        userLocation = if (locationEnabled) coords else null,
                        reviewsLoaded = reviewsLoaded
                    )
                },
                combine(
                    placesRepository.hasCompletedInitialSync(),
                    visitorPhotosFlow
                ) { syncDone, photos ->
                    AuxSnapshot(syncDone, photos)
                }
            ) { primary, session, aux ->
                DetailSnapshot(
                    place = primary.place,
                    isFavorite = primary.isFavorite,
                    reviews = primary.reviews,
                    summary = primary.summary,
                    currentUser = session.user,
                    isLoggedIn = if (authRepository == null) true else session.user != null,
                    userLocation = session.userLocation,
                    reviewsLoaded = session.reviewsLoaded,
                    initialSyncCompleted = aux.syncDone,
                    visitorPhotosCount = aux.photos.size
                )
            }.collect { snapshot ->
                applySnapshot(snapshot)
            }
        }
    }

    private fun applySnapshot(snapshot: DetailSnapshot) {
        val summary = snapshot.summary
        val placeCount = snapshot.place?.reviewCount ?: 0
        val loadedSize = snapshot.reviews.size

        val liveCount = when {
            snapshot.reviewsLoaded -> summary?.totalReviews ?: loadedSize
            summary != null && summary.totalReviews > 0 -> maxOf(summary.totalReviews, placeCount)
            loadedSize > 0 -> maxOf(loadedSize, placeCount)
            else -> placeCount
        }
        val liveRating = when {
            summary != null && summary.totalReviews > 0 ->
                (summary.overallRating * 10.0).roundToInt() / 10.0
            snapshot.reviewsLoaded -> 0.0
            loadedSize > 0 && placeCount <= loadedSize ->
                (snapshot.reviews.map { it.rating }.average() * 10.0).roundToInt() / 10.0
            loadedSize > 0 ->
                snapshot.place?.rating?.takeIf { it > 0.0 }
                    ?: ((snapshot.reviews.map { it.rating }.average() * 10.0).roundToInt() / 10.0)
            else -> snapshot.place?.rating ?: 0.0
        }

        val currentUserId = snapshot.currentUser?.id
        val hasOwnReview = currentUserId != null && snapshot.reviews.any { it.userId == currentUserId }

        _uiState.update { current ->
            current.copy(
                place = snapshot.place,
                isFavorite = snapshot.isFavorite,
                isLoggedIn = snapshot.isLoggedIn,
                isAdmin = snapshot.currentUser?.isAdmin == true,
                hasUserReview = hasOwnReview,
                latestReview = snapshot.reviews.firstOrNull(),
                reviewsCount = liveCount,
                effectiveRating = liveRating,
                visitorPhotosCount = snapshot.visitorPhotosCount,
                userLocation = snapshot.userLocation,
                isLoading = snapshot.place == null && !snapshot.initialSyncCompleted
            )
        }
    }

    fun onRefresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            try {
                val placeResult = placesRepository.refresh()
                val reviewsResult = reviewsRepository.refreshReviewsForPlace(placeId)
                val galleryResult = galleryRepository?.refreshPhotosForPlace(placeId)
                val failure = placeResult.exceptionOrNull()
                    ?: reviewsResult.exceptionOrNull()
                    ?: galleryResult?.exceptionOrNull()
                if (failure != null) {
                    _uiState.update {
                        it.copy(
                            errorMessage = failure.message
                                ?: "Gagal memperbarui detail destinasi. Periksa koneksi internetmu."
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun toggleFavorite() {
        viewModelScope.launch {
            val wasFavorite = _uiState.value.isFavorite
            val placeName = _uiState.value.place?.name ?: "Destinasi"
            val result = favoritesRepository.toggleFavorite(placeId)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            statusMessage = if (wasFavorite) {
                                "$placeName dihapus dari favorit."
                            } else {
                                "$placeName ditambahkan ke favorit."
                            }
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(errorMessage = error.message ?: "Gagal memperbarui daftar favorit.")
                    }
                }
            )
        }
    }

    fun togglePublished() {
        val currentPlace = _uiState.value.place ?: return
        if (!_uiState.value.isAdmin || _uiState.value.isAdminActionBusy) return
        val nextPublished = !currentPlace.isPublished
        viewModelScope.launch {
            _uiState.update {
                it.copy(isAdminActionBusy = true, showArchiveFallbackDialog = false, errorMessage = null)
            }
            placesRepository.setPlacePublished(currentPlace.id, nextPublished).fold(
                onSuccess = {
                    val msg = if (nextPublished) {
                        "${currentPlace.name} kembali dipublikasikan."
                    } else {
                        "${currentPlace.name} disimpan sebagai draft."
                    }
                    _uiState.update { it.copy(isAdminActionBusy = false, statusMessage = msg) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isAdminActionBusy = false,
                            errorMessage = error.message ?: "Gagal memperbarui status publikasi."
                        )
                    }
                }
            )
        }
    }

    fun deletePlace() {
        val currentPlace = _uiState.value.place ?: return
        if (!_uiState.value.isAdmin || _uiState.value.isAdminActionBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminActionBusy = true, errorMessage = null) }
            placesRepository.deletePlace(currentPlace.id).fold(
                onSuccess = {
                    _uiState.update { it.copy(isAdminActionBusy = false, deletedSuccess = true) }
                },
                onFailure = { error ->
                    if (error is PlaceHasRelationsException) {
                        _uiState.update { it.copy(isAdminActionBusy = false, showArchiveFallbackDialog = true) }
                    } else {
                        _uiState.update {
                            it.copy(
                                isAdminActionBusy = false,
                                errorMessage = error.message ?: "Gagal menghapus destinasi."
                            )
                        }
                    }
                }
            )
        }
    }

    fun unpublishAfterRestrict() {
        val currentPlace = _uiState.value.place ?: return
        if (!currentPlace.isPublished) {
            _uiState.update { it.copy(showArchiveFallbackDialog = false) }
            return
        }
        togglePublished()
    }

    fun dismissArchiveFallbackDialog() {
        _uiState.update { it.copy(showArchiveFallbackDialog = false) }
    }

    fun consumeDeletedSuccess() {
        _uiState.update { it.copy(deletedSuccess = false) }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun consumeErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun toggleDescriptionExpanded() {
        _uiState.update { it.copy(isDescriptionExpanded = !it.isDescriptionExpanded) }
    }

    private data class PrimarySnapshot(
        val place: Place?,
        val isFavorite: Boolean,
        val reviews: List<Review>,
        val summary: ReviewMetrics?
    )

    private data class SessionSnapshot(
        val user: User?,
        val userLocation: UserCoordinates?,
        val reviewsLoaded: Boolean
    )

    private data class AuxSnapshot(
        val syncDone: Boolean,
        val photos: List<VisitorPhoto>
    )

    private data class DetailSnapshot(
        val place: Place?,
        val isFavorite: Boolean,
        val reviews: List<Review>,
        val summary: ReviewMetrics?,
        val currentUser: User?,
        val isLoggedIn: Boolean,
        val userLocation: UserCoordinates?,
        val reviewsLoaded: Boolean,
        val initialSyncCompleted: Boolean,
        val visitorPhotosCount: Int
    )

    class Factory(
        private val placesRepository: PlacesRepository,
        private val favoritesRepository: FavoritesRepository,
        private val reviewsRepository: ReviewsRepository,
        private val authRepository: AuthRepository? = null,
        private val placeId: String,
        private val locationProvider: LocationProvider = NoOpLocationProvider(),
        private val preferencesRepository: UserPreferencesRepository? = null,
        private val galleryRepository: GalleryRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PlaceDetailViewModel::class.java)) {
                return PlaceDetailViewModel(
                    placesRepository = placesRepository,
                    favoritesRepository = favoritesRepository,
                    reviewsRepository = reviewsRepository,
                    authRepository = authRepository,
                    placeId = placeId,
                    locationProvider = locationProvider,
                    preferencesRepository = preferencesRepository,
                    galleryRepository = galleryRepository
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
