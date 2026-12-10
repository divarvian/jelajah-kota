package com.arvian.jelajahkota.feature.places

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.PlaceHasRelationsException
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ManagePlaceFilter(val label: String) {
    ALL("Semua"),
    PUBLISHED("Aktif"),
    DRAFT("Draft")
}

@Immutable
data class ManagePlacesUiState(
    val places: List<Place> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: ManagePlaceFilter = ManagePlaceFilter.ALL,
    val isAdmin: Boolean = false,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val busyPlaceId: String? = null,
    val pendingArchivePlace: Place? = null,
    val actionMessage: String? = null,
    val errorMessage: String? = null
) {
    val publishedCount: Int get() = places.count { it.isPublished }
    val draftCount: Int get() = places.count { !it.isPublished }

    val filteredPlaces: List<Place>
        get() {
            val byStatus = when (selectedFilter) {
                ManagePlaceFilter.ALL -> places
                ManagePlaceFilter.PUBLISHED -> places.filter { it.isPublished }
                ManagePlaceFilter.DRAFT -> places.filter { !it.isPublished }
            }
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) return byStatus.sortedBy { it.name.lowercase() }
            return byStatus.filter { place ->
                place.name.lowercase().contains(q) ||
                    place.city.lowercase().contains(q) ||
                    place.district.lowercase().contains(q) ||
                    place.category.lowercase().contains(q)
            }.sortedBy { it.name.lowercase() }
        }
}

class ManagePlacesViewModel(
    private val placesRepository: PlacesRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ManagePlacesUiState(
            isAdmin = authRepository.currentUserSnapshot()?.isAdmin == true
        )
    )
    val uiState: StateFlow<ManagePlacesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                placesRepository.getAllPlacesForAdmin(),
                authRepository.getCurrentUser(),
                placesRepository.hasCompletedInitialSync()
            ) { places, user, syncDone ->
                Triple(places, user?.isAdmin == true, syncDone)
            }.collect { (places, isAdmin, syncDone) ->
                _uiState.update { current ->
                    current.copy(
                        places = places,
                        isAdmin = isAdmin,
                        isLoading = !syncDone && places.isEmpty()
                    )
                }
            }
        }
        viewModelScope.launch {
            placesRepository.refresh()
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query.replace(Regex("[\\r\\n]+"), " ")) }
    }

    fun onSelectFilter(filter: ManagePlaceFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            try {
                placesRepository.refresh().onFailure { error ->
                    _uiState.update {
                        it.copy(errorMessage = error.message ?: "Gagal menyegarkan daftar tempat.")
                    }
                }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun setPublished(place: Place, publish: Boolean) {
        if (_uiState.value.busyPlaceId != null) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(busyPlaceId = place.id, pendingArchivePlace = null, errorMessage = null)
            }
            val result = placesRepository.setPlacePublished(place.id, publish)
            result.fold(
                onSuccess = {
                    val label = if (publish) "dipublikasikan" else "disimpan sebagai draft"
                    _uiState.update {
                        it.copy(busyPlaceId = null, actionMessage = "${place.name} berhasil $label.")
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            busyPlaceId = null,
                            errorMessage = error.message ?: "Gagal memperbarui status publikasi."
                        )
                    }
                }
            )
        }
    }

    fun deletePlace(place: Place) {
        if (_uiState.value.busyPlaceId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyPlaceId = place.id, errorMessage = null) }
            val result = placesRepository.deletePlace(place.id)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(busyPlaceId = null, actionMessage = "${place.name} berhasil dihapus.")
                    }
                },
                onFailure = { error ->
                    if (error is PlaceHasRelationsException) {
                        _uiState.update {
                            it.copy(busyPlaceId = null, pendingArchivePlace = place)
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                busyPlaceId = null,
                                errorMessage = error.message ?: "Gagal menghapus tempat."
                            )
                        }
                    }
                }
            )
        }
    }

    fun dismissArchivePrompt() {
        _uiState.update { it.copy(pendingArchivePlace = null) }
    }

    fun consumeActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun consumeErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    class Factory(
        private val placesRepository: PlacesRepository,
        private val authRepository: AuthRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ManagePlacesViewModel(placesRepository, authRepository) as T
        }
    }
}
