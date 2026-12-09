package com.arvian.jelajahkota.feature.places

import com.arvian.jelajahkota.core.common.location.LocationProvider
import com.arvian.jelajahkota.core.common.location.UserCoordinates
import com.arvian.jelajahkota.core.domain.model.AppSettings
import com.arvian.jelajahkota.core.domain.model.CategoryItem
import com.arvian.jelajahkota.core.domain.model.CityDestination
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import com.arvian.jelajahkota.core.domain.repository.PlansRepository
import com.arvian.jelajahkota.core.domain.repository.ProfileRepository
import com.arvian.jelajahkota.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakePlacesRepository: FakeHomePlacesRepository
    private lateinit var fakeProfileRepository: FakeHomeProfileRepository
    private lateinit var viewModel: HomeViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakePlacesRepository = FakeHomePlacesRepository()
        fakeProfileRepository = FakeHomeProfileRepository()
        viewModel = HomeViewModel(fakePlacesRepository, fakeProfileRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_loadsCuratedDataAndSyncedUserProfile() = runTest {
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Arvian Diva", state.user?.fullName)
        assertEquals(0, state.unreadNotificationsCount)
        assertEquals(2, state.cityDestinations.size)
        assertEquals(2, state.popularPlaces.size)
        assertEquals(2, state.categories.size)
    }

    @Test
    fun guestMode_exposesNullUserWhileKeepingDiscoveryFeedAvailable() = runTest {
        fakeProfileRepository.setGuest()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.user)
        assertEquals(2, state.popularPlaces.size)
    }

    @Test
    fun inHomeCityAndCategoryFilters_updatePopularAndRecommendedLive() = runTest {
        advanceUntilIdle()

        viewModel.onCitySelected("Malang")
        assertEquals("Malang", viewModel.uiState.value.selectedCityName)
        assertEquals(listOf("bromo"), viewModel.uiState.value.popularPlaces.map { it.id })

        // Tapping same city again toggles off cleanly
        viewModel.onCitySelected("Malang")
        assertNull(viewModel.uiState.value.selectedCityName)
        assertEquals(2, viewModel.uiState.value.popularPlaces.size)

        viewModel.onCategorySelected("Wisata Kota")
        assertEquals(listOf("malioboro"), viewModel.uiState.value.recommendedPlaces.map { it.id })

        viewModel.onClearFilters()
        assertEquals(2, viewModel.uiState.value.filteredPlaces.size)
    }

    @Test
    fun setSelectedCity_andNearestUpcomingPlan_workForHeaderPickerAndReminderBanner() = runTest {
        val today = LocalDate.now()
        val dueSoonPlan = VisitPlan(
            id = "plan_soon",
            placeId = "bromo",
            placeName = "Gunung Bromo",
            placeLocation = "Malang",
            imageResId = 0,
            startDate = "Besok",
            endDate = "Besok",
            durationDays = 1,
            visitorCount = 2,
            startEpochDay = today.plusDays(2).toEpochDay(),
            endEpochDay = today.plusDays(2).toEpochDay()
        )
        val fakePlans = object : PlansRepository {
            override fun getPlans(): Flow<List<VisitPlan>> = flowOf(listOf(dueSoonPlan))
            override fun getPlanById(planId: String): Flow<VisitPlan?> = flowOf(dueSoonPlan)
            override suspend fun savePlan(plan: VisitPlan): Result<VisitPlan> = Result.success(plan)
            override suspend fun updatePlan(
                planId: String,
                startEpochDay: Long,
                endEpochDay: Long,
                visitorCount: Int,
                notes: String
            ): Result<VisitPlan> = Result.success(dueSoonPlan)
            override suspend fun deletePlan(planId: String): Result<Unit> = Result.success(Unit)
        }
        val vm = HomeViewModel(
            placesRepository = fakePlacesRepository,
            profileRepository = fakeProfileRepository,
            plansRepository = fakePlans
        )
        advanceUntilIdle()

        assertEquals("plan_soon", vm.uiState.value.nearestUpcomingPlan?.id)

        // Header city picker sets explicitly without toggling off on repeat selection
        vm.setSelectedCity("Malang")
        assertEquals("Malang", vm.uiState.value.selectedCityName)
        vm.setSelectedCity("Malang")
        assertEquals("Malang", vm.uiState.value.selectedCityName)
        vm.setSelectedCity(null)
        assertNull(vm.uiState.value.selectedCityName)

        // Guest users never see upcoming plan banner
        fakeProfileRepository.setGuest()
        advanceUntilIdle()
        assertNull(vm.uiState.value.nearestUpcomingPlan)
    }

    @Test
    fun locationPrivacyGate_doesNotExposeOrRefreshLocationWhenPreferenceIsDisabled() = runTest {
        val trackingLocation = TrackingLocationProvider(
            sample = UserCoordinates(-7.98, 112.63),
            sampleCity = "Kota Malang"
        )
        val prefs = FakeHomePreferencesRepository(initialSettings = AppSettings(locationEnabled = false))
        val vm = HomeViewModel(
            placesRepository = fakePlacesRepository,
            profileRepository = fakeProfileRepository,
            locationProvider = trackingLocation,
            preferencesRepository = prefs
        )
        advanceUntilIdle()

        assertNull(vm.uiState.value.userLocation)
        assertNull(vm.uiState.value.detectedCityName)
        assertEquals(0, trackingLocation.refreshCalls)

        vm.onRefresh()
        advanceUntilIdle()
        assertEquals(0, trackingLocation.refreshCalls)
        assertNull(vm.uiState.value.userLocation)
        assertNull(vm.uiState.value.detectedCityName)

        // Enabling preference triggers refresh and exposes coordinates + detected city
        prefs.setLocationEnabled(true)
        advanceUntilIdle()
        assertEquals(1, trackingLocation.refreshCalls)
        assertNotNull(vm.uiState.value.userLocation)
        assertEquals("Kota Malang", vm.uiState.value.detectedCityName)
    }

    private class TrackingLocationProvider(
        private val sample: UserCoordinates,
        private val sampleCity: String? = null
    ) : LocationProvider {
        var refreshCalls = 0
        private val _userLocation = MutableStateFlow<UserCoordinates?>(sample)
        override val userLocation: StateFlow<UserCoordinates?> = _userLocation.asStateFlow()
        private val _detectedCityName = MutableStateFlow(sampleCity)
        override val detectedCityName: StateFlow<String?> = _detectedCityName.asStateFlow()
        override fun hasLocationPermission(): Boolean = true
        override fun isDeviceLocationEnabled(): Boolean = true
        override fun refreshLocation() {
            refreshCalls++
            _userLocation.value = sample
            _detectedCityName.value = sampleCity
        }
        override fun clearLocation() {
            _userLocation.value = null
            _detectedCityName.value = null
        }
    }

    private class FakeHomePreferencesRepository(
        initialSettings: AppSettings = AppSettings()
    ) : UserPreferencesRepository {
        private val settings = MutableStateFlow(initialSettings)
        override fun isOnboardingCompleted(): Flow<Boolean> = flowOf(true)
        override suspend fun setOnboardingCompleted(completed: Boolean) {}
        override fun observeAppSettings(): Flow<AppSettings> = settings
        override fun cachedAppSettings(): AppSettings = settings.value
        override suspend fun setLocationEnabled(enabled: Boolean) {
            settings.value = settings.value.copy(locationEnabled = enabled)
        }
        override suspend fun setDarkModeEnabled(enabled: Boolean) {}
        override suspend fun setPlanRemindersEnabled(enabled: Boolean) {}
        override fun getRememberedEmail(): Flow<String?> = flowOf(null)
        override suspend fun setRememberedEmail(email: String?) {}
    }

    private class FakeHomePlacesRepository : PlacesRepository {
        val places = listOf(
            Place(
                id = "malioboro",
                name = "Malioboro",
                location = "DIY",
                city = "Yogyakarta",
                rating = 4.6,
                reviewCount = 100,
                imageResId = 3,
                ticketPrice = "Gratis",
                ticketPriceAmount = 0,
                isPopular = true,
                category = "Wisata Kota"
            ),
            Place(
                id = "bromo",
                name = "Gunung Bromo",
                location = "Malang",
                city = "Malang",
                rating = 4.9,
                reviewCount = 500,
                imageResId = 4,
                ticketPrice = "Rp 29.000",
                ticketPriceAmount = 29_000,
                isPopular = true,
                category = "Pegunungan"
            )
        )

        override fun getCityDestinations(): Flow<List<CityDestination>> = flowOf(
            listOf(
                CityDestination("jogja", "Yogyakarta", 1),
                CityDestination("malang", "Malang", 2)
            )
        )

        override fun getPopularPlaces(): Flow<List<Place>> = flowOf(places.filter { it.isPopular })
        override fun getCategories(): Flow<List<CategoryItem>> = flowOf(
            listOf(
                CategoryItem("cat_city", "Wisata Kota", 4),
                CategoryItem("cat_mountain", "Pegunungan", 5)
            )
        )

        override fun getPlaces(): Flow<List<Place>> = flowOf(places)
        override fun getPlaceById(id: String): Flow<Place?> = flowOf(places.find { it.id == id })
        override fun searchPlaces(query: String, cityId: String?, categoryId: String?): Flow<List<Place>> = flowOf(places)
    }

    private class FakeHomeProfileRepository : ProfileRepository {
        private val user = MutableStateFlow<User?>(
            User(id = "u1", fullName = "Arvian Diva", email = "arvian@jelajahkota.id")
        )

        fun setGuest() {
            user.value = null
        }

        override fun getProfile(): Flow<User?> = user
        override suspend fun updateProfile(
            fullName: String,
            phone: String,
            city: String,
            bio: String,
            birthDate: String,
            gender: String
        ): Result<User> = Result.success(user.value!!)

        override suspend fun updateAvatar(avatarUri: String): Result<User> = Result.success(user.value!!)
        override suspend fun removeAvatar(): Result<User> = Result.success(user.value!!.copy(avatarUrl = null))
    }
}
