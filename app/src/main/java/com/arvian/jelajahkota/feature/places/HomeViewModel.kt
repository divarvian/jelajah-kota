package com.arvian.jelajahkota.feature.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.common.location.LocationProvider
import com.arvian.jelajahkota.core.common.location.NoOpLocationProvider
import com.arvian.jelajahkota.core.common.location.UserCoordinates
import com.arvian.jelajahkota.core.common.notification.NoOpPlanReminderScheduler
import com.arvian.jelajahkota.core.common.notification.PlanReminderScheduler
import com.arvian.jelajahkota.core.domain.model.AppSettings
import com.arvian.jelajahkota.core.domain.model.CategoryItem
import com.arvian.jelajahkota.core.domain.model.CityDestination
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.core.domain.model.VisitPlanStatus
import com.arvian.jelajahkota.core.domain.repository.GalleryRepository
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
    private val plansRepository: PlansRepository? = null,
    private val planReminderScheduler: PlanReminderScheduler = NoOpPlanReminderScheduler(),
    private val galleryRepository: GalleryRepository? = null
) : ViewModel() {

    private val initialCities = placesRepository.getCachedCityDestinations()
    private val initialPlaces = placesRepository.getCachedPlaces()
    private val initialCategories = placesRepository.getCachedCategories()
    private val initialSettings = preferencesRepository?.cachedAppSettings() ?: AppSettings()

    @Volatile
    private var isLocationPreferenceEnabled: Boolean = initialSettings.locationEnabled

    private val _uiState = MutableStateFlow(
        HomeUiState(
            isLoading = initialCities.isEmpty() && initialPlaces.isEmpty(),
            allPlaces = initialPlaces,
            cityDestinations = initialCities,
            categories = initialCategories,
            planRemindersEnabled = initialSettings.planRemindersEnabled,
            hasNotificationPermission = planReminderScheduler.hasNotificationPermission(),
            userLocation = if (initialSettings.locationEnabled) locationProvider.userLocation.value else null,
            detectedCityName = if (initialSettings.locationEnabled) locationProvider.detectedCityName.value else null
        )
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadData()
        observeLocationPreference()
        galleryRepository?.let { repo ->
            viewModelScope.launch {
                repo.getAllPhotos().collect { photos ->
                    _uiState.update { it.copy(recentVisitorPhotos = photos.take(8)) }
                }
            }
            viewModelScope.launch {
                repo.refreshAllPhotos()
            }
        }
    }

    private fun observeLocationPreference() {
        val prefs = preferencesRepository ?: return
        viewModelScope.launch {
            prefs.observeAppSettings()
                .map { it.locationEnabled }
                .collect { enabled ->
                    isLocationPreferenceEnabled = enabled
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
                    locationProvider.detectedCityName,
                    settingsFlow,
                    plansFlow,
                    placesRepository.hasCompletedInitialSync()
                ) { coords, detectedCity, settings, plans, syncDone ->
                    AuxSnapshot(coords, detectedCity, settings, plans, syncDone)
                }
            ) { catalog, aux ->
                val today = LocalDate.now()
                val upcoming = if (catalog.user != null) {
                    aux.plans.filter {
                        it.status == VisitPlanStatus.PLANNED && !it.isPastDueOn(today)
                    }.sortedBy { it.startEpochDay }
                } else {
                    emptyList()
                }
                val dueSoonPlans = upcoming.filter { it.daysUntilStart(today) <= 7L }
                val dueSoonCount = dueSoonPlans.size
                HomeDataSnapshot(
                    user = catalog.user,
                    cities = catalog.cities,
                    places = catalog.places,
                    categories = catalog.categories,
                    userLocation = if (aux.settings.locationEnabled) aux.coords else null,
                    detectedCityName = if (aux.settings.locationEnabled) aux.detectedCity else null,
                    upcomingReminders = upcoming,
                    nearestUpcomingPlan = dueSoonPlans.firstOrNull(),
                    dueSoonCount = dueSoonCount,
                    planRemindersEnabled = aux.settings.planRemindersEnabled,
                    hasNotificationPermission = planReminderScheduler.hasNotificationPermission(),
                    isInitialSyncCompleted = aux.syncDone
                )
            }.collect { snapshot ->
                _uiState.update { current ->
                    val stillWaitingInitialData = !snapshot.isInitialSyncCompleted &&
                        snapshot.places.isEmpty() &&
                        snapshot.cities.isEmpty()
                    current.copy(
                        isLoading = stillWaitingInitialData,
                        user = snapshot.user,
                        unreadNotificationsCount = snapshot.dueSoonCount,
                        upcomingReminders = snapshot.upcomingReminders,
                        nearestUpcomingPlan = snapshot.nearestUpcomingPlan,
                        planRemindersEnabled = snapshot.planRemindersEnabled,
                        hasNotificationPermission = snapshot.hasNotificationPermission,
                        allPlaces = snapshot.places,
                        cityDestinations = snapshot.cities,
                        categories = snapshot.categories,
                        userLocation = snapshot.userLocation,
                        detectedCityName = snapshot.detectedCityName
                    )
                }
            }
        }
    }

    fun syncNotificationPermissionStatus() {
        _uiState.update {
            it.copy(hasNotificationPermission = planReminderScheduler.hasNotificationPermission())
        }
    }

    /**
     * Explicit city selection used by the header CityPickerBottomSheet:
     * passing null selects "Semua Wilayah"; passing a city name selects that city directly.
     */
    fun setSelectedCity(cityName: String?) {
        val normalized = cityName?.trim()?.takeIf { it.isNotBlank() }
        _uiState.update { it.copy(selectedCityName = normalized) }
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
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            try {
                val placesResult = placesRepository.refresh()
                val plansResult = plansRepository?.refresh()
                galleryRepository?.refreshAllPhotos()
                if (isLocationPreferenceEnabled && locationProvider.hasLocationPermission()) {
                    locationProvider.refreshLocation()
                }
                val failure = placesResult.exceptionOrNull() ?: plansResult?.exceptionOrNull()
                if (failure != null) {
                    _uiState.update {
                        it.copy(
                            errorMessage = failure.message
                                ?: "Gagal memperbarui katalog. Periksa koneksi internetmu."
                        )
                    }
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        hasNotificationPermission = planReminderScheduler.hasNotificationPermission()
                    )
                }
            }
        }
    }

    fun consumeErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private data class CatalogSnapshot(
        val user: User?,
        val cities: List<CityDestination>,
        val places: List<Place>,
        val categories: List<CategoryItem>
    )

    private data class AuxSnapshot(
        val coords: UserCoordinates?,
        val detectedCity: String?,
        val settings: AppSettings,
        val plans: List<VisitPlan>,
        val syncDone: Boolean
    )

    private data class HomeDataSnapshot(
        val user: User?,
        val cities: List<CityDestination>,
        val places: List<Place>,
        val categories: List<CategoryItem>,
        val userLocation: UserCoordinates?,
        val detectedCityName: String?,
        val upcomingReminders: List<VisitPlan>,
        val nearestUpcomingPlan: VisitPlan?,
        val dueSoonCount: Int,
        val planRemindersEnabled: Boolean,
        val hasNotificationPermission: Boolean,
        val isInitialSyncCompleted: Boolean
    )

    class Factory(
        private val placesRepository: PlacesRepository,
        private val profileRepository: ProfileRepository,
        private val locationProvider: LocationProvider = NoOpLocationProvider(),
        private val preferencesRepository: UserPreferencesRepository? = null,
        private val plansRepository: PlansRepository? = null,
        private val planReminderScheduler: PlanReminderScheduler = NoOpPlanReminderScheduler(),
        private val galleryRepository: GalleryRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                placesRepository = placesRepository,
                profileRepository = profileRepository,
                locationProvider = locationProvider,
                preferencesRepository = preferencesRepository,
                plansRepository = plansRepository,
                planReminderScheduler = planReminderScheduler,
                galleryRepository = galleryRepository
            ) as T
        }
    }
}
