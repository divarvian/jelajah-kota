package com.arvian.jelajahkota.feature.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.common.location.LocationProvider
import com.arvian.jelajahkota.core.common.location.NoOpLocationProvider
import com.arvian.jelajahkota.core.common.location.UserCoordinates
import com.arvian.jelajahkota.core.domain.model.AppSettings
import com.arvian.jelajahkota.core.domain.model.CategoryItem
import com.arvian.jelajahkota.core.domain.model.CityDestination
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.core.domain.model.VisitPlanStatus
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import com.arvian.jelajahkota.core.domain.repository.PlansRepository
import com.arvian.jelajahkota.core.domain.repository.ProfileRepository
import com.arvian.jelajahkota.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

class HomeViewModel(
    private val placesRepository: PlacesRepository,
    private val profileRepository: ProfileRepository,
    private val locationProvider: LocationProvider = NoOpLocationProvider(),
    private val preferencesRepository: UserPreferencesRepository? = null,
    private val plansRepository: PlansRepository? = null
) : ViewModel() {

    private val initialCities = placesRepository.getCachedCityDestinations()
    private val initialPlaces = placesRepository.getCachedPlaces()
    private val initialCategories = placesRepository.getCachedCategories()

    private val _uiState = MutableStateFlow(
        HomeUiState(
            isLoading = initialCities.isEmpty() && initialPlaces.isEmpty(),
            allPlaces = initialPlaces,
            cityDestinations = initialCities,
            categories = initialCategories,
            userLocation = locationProvider.userLocation.value
        )
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadData()
        observeLocationPreference()
    }

    private fun observeLocationPreference() {
        val prefs = preferencesRepository ?: return
        viewModelScope.launch {
            prefs.observeAppSettings()
                .map { it.locationEnabled }
                .collect { enabled ->
                    if (enabled && locationProvider.hasLocationPermission()) {
                        locationProvider.refreshLocation()
                    } else if (!enabled) {
                        locationProvider.clearLocation()
                    }
                }
        }
    }

    private fun loadData() {
        viewModelScope.launch {
            val settingsFlow = preferencesRepository?.observeAppSettings() ?: flowOf(AppSettings())
            val plansFlow = plansRepository?.getPlans() ?: flowOf(emptyList())

            combine(
                combine(
                    profileRepository.getProfile(),
                    placesRepository.getCityDestinations(),
                    placesRepository.getPlaces(),
                    placesRepository.getCategories()
                ) { user, cities, places, categories ->
                    CatalogSnapshot(user, cities, places, categories)
                },
                combine(
                    locationProvider.userLocation,
                    settingsFlow,
                    plansFlow
                ) { coords, settings, plans ->
                    Triple(coords, settings, plans)
                }
            ) { catalog, (coords, settings, plans) ->
                val today = LocalDate.now()
                val upcoming = if (catalog.user != null) {
                    plans.filter { it.statusOn(today) != VisitPlanStatus.COMPLETED }
                        .sortedBy { it.startEpochDay }
                } else {
                    emptyList()
                }
                val dueSoonCount = upcoming.count { it.daysUntilStart(today) <= 7L }
                HomeDataSnapshot(
                    user = catalog.user,
                    cities = catalog.cities,
                    places = catalog.places,
                    categories = catalog.categories,
                    userLocation = if (settings.locationEnabled) coords else null,
                    upcomingReminders = upcoming,
                    dueSoonCount = dueSoonCount,
                    planRemindersEnabled = settings.planRemindersEnabled
                )
            }.collect { snapshot ->
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        user = snapshot.user,
                        unreadNotificationsCount = snapshot.dueSoonCount,
                        upcomingReminders = snapshot.upcomingReminders,
                        planRemindersEnabled = snapshot.planRemindersEnabled,
                        allPlaces = snapshot.places,
                        cityDestinations = snapshot.cities,
                        categories = snapshot.categories,
                        userLocation = snapshot.userLocation
                    )
                }
            }
        }
    }

    fun onCitySelected(cityName: String?) {
        _uiState.update { current ->
            val next = if (cityName.isNullOrBlank() || current.selectedCityName.equals(cityName, ignoreCase = true)) {
                null
            } else {
                cityName
            }
            current.copy(selectedCityName = next)
        }
    }

    fun onCategorySelected(categoryName: String?) {
        _uiState.update { current ->
            val next = if (
                categoryName.isNullOrBlank() ||
                categoryName == "Semua" ||
                current.selectedCategoryName.equals(categoryName, ignoreCase = true)
            ) {
                null
            } else {
                categoryName
            }
            current.copy(selectedCategoryName = next)
        }
    }

    fun onClearFilters() {
        _uiState.update { it.copy(selectedCityName = null, selectedCategoryName = null) }
    }

    fun onRefresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                placesRepository.refresh()
                plansRepository?.refresh()
                if (locationProvider.hasLocationPermission()) {
                    locationProvider.refreshLocation()
                }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private data class CatalogSnapshot(
        val user: User?,
        val cities: List<CityDestination>,
        val places: List<Place>,
        val categories: List<CategoryItem>
    )

    private data class HomeDataSnapshot(
        val user: User?,
        val cities: List<CityDestination>,
        val places: List<Place>,
        val categories: List<CategoryItem>,
        val userLocation: UserCoordinates?,
        val upcomingReminders: List<VisitPlan>,
        val dueSoonCount: Int,
        val planRemindersEnabled: Boolean
    )

    class Factory(
        private val placesRepository: PlacesRepository,
        private val profileRepository: ProfileRepository,
        private val locationProvider: LocationProvider = NoOpLocationProvider(),
        private val preferencesRepository: UserPreferencesRepository? = null,
        private val plansRepository: PlansRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                placesRepository = placesRepository,
                profileRepository = profileRepository,
                locationProvider = locationProvider,
                preferencesRepository = preferencesRepository,
                plansRepository = plansRepository
            ) as T
        }
    }
}
