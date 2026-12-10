package com.arvian.jelajahkota.feature.places

import com.arvian.jelajahkota.core.data.location.NominatimAddressDto
import com.arvian.jelajahkota.core.data.location.NominatimGeocodingRepositoryImpl
import com.arvian.jelajahkota.core.data.repository.AuthRepositoryImpl
import com.arvian.jelajahkota.core.data.repository.PlacesRepositoryImpl
import com.arvian.jelajahkota.core.data.repository.UserSessionStore
import com.arvian.jelajahkota.core.domain.model.GeocodingSuggestion
import com.arvian.jelajahkota.core.domain.model.MAX_OFFICIAL_PLACE_PHOTOS
import com.arvian.jelajahkota.core.domain.model.ReverseGeocodingResult
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.repository.GeocodingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlaceFormViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val adminUser = User(
        id = "admin_1",
        fullName = "Admin Katalog",
        email = "admin@jelajahkota.id",
        isAdmin = true
    )

    private val fakeGeocoding = object : GeocodingRepository {
        override suspend fun searchPlaces(
            query: String,
            biasLatitude: Double?,
            biasLongitude: Double?
        ): Result<List<GeocodingSuggestion>> = Result.success(
            listOf(
                GeocodingSuggestion(
                    id = "1",
                    shortTitle = "Alun-Alun Kota Malang",
                    addressLine = "Jl. Merdeka Selatan, Kiduldalem, Kec. Klojen, Kota Malang",
                    district = "Kec. Klojen",
                    city = "Kota Malang",
                    displayName = "Alun-Alun Kota Malang, Jawa Timur",
                    latitude = -7.982613,
                    longitude = 112.630820
                )
            )
        )

        override suspend fun reverseGeocode(
            latitude: Double,
            longitude: Double
        ): Result<ReverseGeocodingResult?> = Result.success(
            ReverseGeocodingResult(
                addressLine = "Jl. Besar Ijen No. 10, Kec. Klojen, Kota Malang",
                district = "Kec. Klojen",
                city = "Kota Malang",
                displayName = "Jl. Besar Ijen No. 10"
            )
        )
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `multi-photo enforces max 8 supports reorder cover promotion and persists ordered gallery`() = runTest {
        val placesRepo = PlacesRepositoryImpl()
        val authRepo = AuthRepositoryImpl(UserSessionStore(initialUser = adminUser))
        val vm = PlaceFormViewModel(placesRepo, authRepo, placeId = null, geocodingRepository = fakeGeocoding)
        advanceUntilIdle()

        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
        val tenPhotos = (1..10).map { PendingPreparedPhoto("content://img/$it", jpeg, "image/webp") }
        vm.addPendingPhotos(tenPhotos)

        assertEquals(MAX_OFFICIAL_PLACE_PHOTOS, vm.uiState.value.photos.size)
        assertNotNull(vm.uiState.value.infoMessage)

        val secondId = vm.uiState.value.photos[1].id
        val firstId = vm.uiState.value.photos[0].id
        vm.setPhotoAsCover(secondId)
        assertEquals(secondId, vm.uiState.value.photos[0].id)
        assertEquals(firstId, vm.uiState.value.photos[1].id)

        vm.movePhotoRight(secondId)
        assertEquals(firstId, vm.uiState.value.photos[0].id)
        assertEquals(secondId, vm.uiState.value.photos[1].id)

        vm.removePhoto(secondId)
        assertEquals(MAX_OFFICIAL_PLACE_PHOTOS - 1, vm.uiState.value.photos.size)

        vm.onNameChange("Taman Demo Multi Foto")
        vm.onLocationChange("Jl. Ijen No. 1, Kota Malang")
        vm.onDistrictChange("Kec. Klojen")
        vm.onDescriptionChange("Taman asri untuk uji multi-foto.")
        vm.onOpenTimeSelected(7, 30)
        vm.onCloseTimeSelected(20, 0)
        vm.save()
        advanceUntilIdle()

        assertEquals("Taman Demo Multi Foto", vm.uiState.value.savedPlaceName)
        val saved = placesRepo.getAllPlacesForAdmin().first().first { it.name == "Taman Demo Multi Foto" }
        assertEquals(MAX_OFFICIAL_PLACE_PHOTOS - 1, saved.galleryImageUrls.size)
        assertEquals(saved.galleryImageUrls.first(), saved.imageUrl)
        assertEquals("07.30 - 20.00 WIB", saved.openingHours)
        assertEquals("Setiap Hari", saved.operationalDays)
        assertEquals("Gratis", saved.ticketPrice)
    }

    @Test
    fun `map picker respects opt-in address apply toggle and preserves manual input when unchecked`() = runTest {
        val placesRepo = PlacesRepositoryImpl()
        val authRepo = AuthRepositoryImpl(UserSessionStore(initialUser = adminUser))
        val vm = PlaceFormViewModel(placesRepo, authRepo, placeId = null, geocodingRepository = fakeGeocoding)
        advanceUntilIdle()

        vm.onLocationChange("Alamat Manual Admin")
        vm.openMapPicker()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.mapPicker.isOpen)

        vm.onMapSearchQueryChange("Alun-Alun")
        vm.submitMapSearch()
        advanceUntilIdle()
        val suggestion = vm.uiState.value.mapPicker.searchResults.first()
        vm.selectMapSearchSuggestion(suggestion)

        // Unchecked confirm updates coordinates only and never overwrites typed address silently
        vm.confirmPickedLocation(applyAddressToForm = false)
        assertFalse(vm.uiState.value.mapPicker.isOpen)
        assertEquals("-7.982613", vm.uiState.value.latitudeRaw)
        assertEquals("112.630820", vm.uiState.value.longitudeRaw)
        assertEquals("Alamat Manual Admin", vm.uiState.value.location)
        assertTrue(vm.uiState.value.hasApplicablePickedAddress)

        // Explicit tap applies the reverse-geocoded address & district
        vm.applyLastPickedAddressToForm()
        assertEquals(suggestion.addressLine, vm.uiState.value.location)
        assertEquals("Kec. Klojen", vm.uiState.value.district)
    }

    @Test
    fun `nominatim address formatter normalizes Indonesian kecamatan prefixes`() {
        val formatted = NominatimGeocodingRepositoryImpl.formatAddress(
            NominatimAddressDto(
                road = "Jalan Semeru",
                houseNumber = "2",
                suburb = "Oro-Oro Dowo",
                cityDistrict = "Klojen Kota Malang",
                city = "Kota Malang"
            ),
            fallbackDisplayName = "fallback"
        )
        assertEquals("Kec. Klojen", formatted.district)
        assertEquals("Jalan Semeru No. 2, Oro-Oro Dowo, Kec. Klojen, Kota Malang", formatted.addressLine)
        assertEquals("Kemantren Kraton", NominatimGeocodingRepositoryImpl.normalizeIndonesianDistrict("Kemantren Kraton"))
        assertEquals("Kec. Lowokwaru", NominatimGeocodingRepositoryImpl.normalizeIndonesianDistrict("Kecamatan Lowokwaru"))
    }
}
