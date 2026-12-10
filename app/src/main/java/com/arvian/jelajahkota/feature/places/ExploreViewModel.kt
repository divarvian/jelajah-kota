package com.arvian.jelajahkota.feature.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.common.location.LocationProvider
import com.arvian.jelajahkota.core.common.location.NoOpLocationProvider
import com.arvian.jelajahkota.core.common.location.UserCoordinates
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import com.arvian.jelajahkota.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExploreViewModel(
    private val placesRepository: PlacesRepository,
    initialQuery: String = "",
    initialCity: String? = null,
    initialCategory: String? = null,
    private val locationProvider: LocationProvider = NoOpLocationProvider(),
    private val preferencesRepository: UserPreferencesRepository? = null,
    private val authRepository: AuthRepository? = null
) : ViewModel() {

    private val cachedPlaces = placesRepository.getCachedPlaces()
    private val cachedCities = placesRepository.getCachedCityDestinations()
    private val cachedCategories = placesRepository.getCachedCategories()
    private val initialLocationEnabled = preferencesRepository?.cachedAppSettings()?.locationEnabled ?: false

    @Volatile
    private var isLocationPreferenceEnabled: Boolean = initialLocationEnabled

    private val _uiState = MutableStateFlow(
        ExploreUiState(
            searchQuery = initialQuery,
            selectedCity = initialCity?.takeIf { it.isNotBlank() && it != "Semua" },
            selectedCategory = initialCategory?.takeIf { it.isNotBlank() && it != "Semua" },
            allPlaces = cachedPlaces,
            isAdmin = authRepository?.currentUserSnapshot()?.isAdmin == true,
            availableCities = buildCityOptions(cachedCities.map { it.name }, cachedPlaces),
            availableCategories = buildCategoryOptions(cachedCategories.map { it.name }, cachedPlaces),
            userLocation = if (initialLocationEnabled) locationProvider.userLocation.value else null,
            isLocationEnabled = initialLocationEnabled,
            isLoading = cachedPlaces.isEmpty()
        )
    )
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    init {
        loadPlaces()
    }

    fun loadPlaces() {
        viewModelScope.launch {
            if (_uiState.value.allPlaces.isEmpty()) {
                _uiState.update { it.copy(isLoading = true) }
            }
            val locationEnabledFlow = preferencesRepository?.observeAppSettings()?.map { it.locationEnabled }
                ?: flowOf(false)
            val isAdminFlow = authRepository?.getCurrentUser()?.map { it?.isAdmin == true }
                ?: flowOf(false)

            combine(
                combine(
                    placesRepository.getPlaces(),
                    placesRepository.getCityDestinations(),
                    placesRepository.getCategories()
                ) { places, cities, categories -> Triple(places, cities, categories) },
                combine(
                    locationProvider.userLocation,
                    locationEnabledFlow,
                    placesRepository.hasCompletedInitialSync(),
                    isAdminFlow
                ) { coords, enabled, syncDone, isAdmin ->
                    ExploreMetaSnapshot(coords, enabled, syncDone, isAdmin)
                }
            ) { (places, cities, categories), meta ->
                isLocationPreferenceEnabled = meta.isLocationEnabled
                ExploreSnapshot(
                    places = places,
                    cities = buildCityOptions(cities.map { it.name }, places),
                    categories = buildCategoryOptions(categories.map { it.name }, places),
                    userLocation = if (meta.isLocationEnabled) meta.userLocation else null,
                    isLocationEnabled = meta.isLocationEnabled,
                    isInitialSyncCompleted = meta.isInitialSyncCompleted,
                    isAdmin = meta.isAdmin
                )
            }.collect { snapshot ->
                _uiState.update { current ->
                    current.copy(
                        allPlaces = snapshot.places,
                        isAdmin = snapshot.isAdmin,
                        availableCities = snapshot.cities,
                        availableCategories = snapshot.categories,
                        userLocation = snapshot.userLocation,
                        isLocationEnabled = snapshot.isLocationEnabled,
                        isLoading = !snapshot.isInitialSyncCompleted && snapshot.places.isEmpty()
                    )
                }
            }
        }
    }

    fun applyExternalFilter(
        query: String = "",
        city: String? = null,
        category: String? = null,
        sortOptionName: String? = null,
        autoFocusSearch: Boolean = false
    ) {
        val parsedSort = sortOptionName?.let { name ->
            runCatching { ExploreSortOption.valueOf(name) }.getOrNull()
        }
        val needsLocationWarning = parsedSort == ExploreSortOption.NEAREST &&
            (!isLocationPreferenceEnabled || !locationProvider.hasLocationPermission())
        if (parsedSort == ExploreSortOption.NEAREST && isLocationPreferenceEnabled && locationProvider.hasLocationPermission()) {
            locationProvider.refreshLocation()
        }
        _uiState.update { current ->
            current.copy(
                searchQuery = query,
                selectedCity = city?.takeIf { it.isNotBlank() && it != "Semua" },
                selectedCategory = category?.takeIf { it.isNotBlank() && it != "Semua" },
                selectedSortOption = if (needsLocationWarning) ExploreSortOption.POPULAR else (parsedSort ?: current.selectedSortOption),
                infoMessage = if (needsLocationWarning) {
                    "Aktifkan Akses Lokasi di Pengaturan untuk mengurutkan berdasarkan jarak terdekat."
                } else {
                    current.infoMessage
                },
                focusSearchToken = if (autoFocusSearch) current.focusSearchToken + 1L else current.focusSearchToken,
                scrollToTopToken = current.scrollToTopToken + 1L
            )
        }
    }

    fun hasLocationPermission(): Boolean = locationProvider.hasLocationPermission()

    fun isDeviceLocationEnabled(): Boolean = locationProvider.isDeviceLocationEnabled()

    fun isLocationPreferenceEnabled(): Boolean = isLocationPreferenceEnabled

    fun onLocationPermissionGrantedForNearest() {
        viewModelScope.launch {
            isLocationPreferenceEnabled = true
            preferencesRepository?.setLocationEnabled(true)
            locationProvider.refreshLocation()
            _uiState.update { it.copy(selectedSortOption = ExploreSortOption.NEAREST, isLocationEnabled = true) }
        }
    }

    fun onRefresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            try {
                val result = placesRepository.refresh()
                if (isLocationPreferenceEnabled && locationProvider.hasLocationPermission()) {
                    locationProvider.refreshLocation()
                }
                result.onFailure { error ->
                    _uiState.update {
                        it.copy(
                            errorMessage = error.message
                                ?: "Gagal memperbarui destinasi. Periksa koneksi internetmu."
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onCitySelected(city: String?) {
        _uiState.update {
            val nextCity = if (it.selectedCity == city || city == "Semua") null else city
            it.copy(selectedCity = nextCity, scrollToTopToken = it.scrollToTopToken + 1L)
        }
    }

    fun onCategorySelected(category: String?) {
        _uiState.update {
            val nextCat = if (it.selectedCategory == category || category == "Semua") null else category
            it.copy(selectedCategory = nextCat, scrollToTopToken = it.scrollToTopToken + 1L)
        }
    }

    fun onSortOptionSelected(sortOption: ExploreSortOption) {
        if (sortOption == ExploreSortOption.NEAREST) {
            if (!isLocationPreferenceEnabled || !locationProvider.hasLocationPermission()) {
                _uiState.update {
                    it.copy(
                        infoMessage = "Aktifkan Akses Lokasi di Pengaturan untuk mengurutkan berdasarkan jarak terdekat."
                    )
                }
                return
            }
            locationProvider.refreshLocation()
        }
        _uiState.update {
            it.copy(selectedSortOption = sortOption, scrollToTopToken = it.scrollToTopToken + 1L)
        }
    }

    fun onToggleView(isGrid: Boolean) {
        _uiState.update { it.copy(isGridView = isGrid) }
    }

    fun onResetFilters() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                selectedCity = null,
                selectedCategory = null,
                selectedSortOption = ExploreSortOption.POPULAR,
                scrollToTopToken = it.scrollToTopToken + 1L
            )
        }
    }

    fun consumeErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun consumeInfoMessage() {
        _uiState.update { it.copy(infoMessage = null) }
    }

    private fun buildCityOptions(
        cityNames: List<String>,
        places: List<Place>
    ): List<String> {
        val activePlaceCities = places.map { it.city.lowercase() }.toSet()
        val ordered = if (activePlaceCities.isEmpty()) {
            cityNames
        } else {
            (cityNames.filter { it.lowercase() in activePlaceCities } + places.map { it.city })
        }
        return listOf("Semua") + ordered.filter { it.isNotBlank() }.distinct()
    }

    private fun buildCategoryOptions(
        categoryNames: List<String>,
        places: List<Place>
    ): List<String> {
        val activeCategories = places.map { it.category.lowercase() }.toSet()
        val ordered = if (activeCategories.isEmpty()) {
            categoryNames
        } else {
            (categoryNames.filter { it.lowercase() in activeCategories } + places.map { it.category })
        }
        return listOf("Semua") + ordered.filter { it.isNotBlank() }.distinct()
    }

    private data class ExploreMetaSnapshot(
        val userLocation: UserCoordinates?,
        val isLocationEnabled: Boolean,
        val isInitialSyncCompleted: Boolean,
        val isAdmin: Boolean
    )

    private data class ExploreSnapshot(
        val places: List<Place>,
        val cities: List<String>,
        val categories: List<String>,
        val userLocation: UserCoordinates?,
        val isLocationEnabled: Boolean,
        val isInitialSyncCompleted: Boolean,
        val isAdmin: Boolean
    )

    class Factory(
        private val placesRepository: PlacesRepository,
        private val initialQuery: String = "",
        private val initialCity: String? = null,
        private val initialCategory: String? = null,
        private val locationProvider: LocationProvider = NoOpLocationProvider(),
        private val preferencesRepository: UserPreferencesRepository? = null,
        private val authRepository: AuthRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ExploreViewModel::class.java)) {
                return ExploreViewModel(
                    placesRepository = placesRepository,
                    initialQuery = initialQuery,
                    initialCity = initialCity,
                    initialCategory = initialCategory,
                    locationProvider = locationProvider,
                    preferencesRepository = preferencesRepository,
                    authRepository = authRepository
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
