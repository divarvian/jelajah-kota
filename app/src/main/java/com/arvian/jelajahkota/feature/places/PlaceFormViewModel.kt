package com.arvian.jelajahkota.feature.places

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.common.location.LocationProvider
import com.arvian.jelajahkota.core.common.location.NoOpLocationProvider
import com.arvian.jelajahkota.core.common.location.UserCoordinates
import com.arvian.jelajahkota.core.domain.model.CategoryItem
import com.arvian.jelajahkota.core.domain.model.CityDestination
import com.arvian.jelajahkota.core.domain.model.GeocodingSuggestion
import com.arvian.jelajahkota.core.domain.model.MAX_OFFICIAL_PLACE_PHOTOS
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.PlaceHasRelationsException
import com.arvian.jelajahkota.core.domain.model.PlacePhotoSubmission
import com.arvian.jelajahkota.core.domain.model.ReverseGeocodingResult
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.repository.GeocodingRepository
import com.arvian.jelajahkota.core.domain.repository.NoOpGeocodingRepository
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import com.arvian.jelajahkota.core.domain.validation.PlaceFieldErrors
import com.arvian.jelajahkota.core.domain.validation.PlaceScheduleFormatter
import com.arvian.jelajahkota.core.domain.validation.PlaceValidator
import com.arvian.jelajahkota.core.domain.validation.ScheduleDay
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

@Immutable
data class PlaceFormPhotoItem(
    val id: String,
    val displayUri: String,
    val isNewUpload: Boolean
)

data class PendingPreparedPhoto(
    val previewUriString: String,
    val bytes: ByteArray,
    val mimeType: String
)

@Immutable
data class PlaceMapPickerState(
    val isOpen: Boolean = false,
    val centerLatitude: Double = -7.9797,
    val centerLongitude: Double = 112.6304,
    val cameraMoveToken: Long = 0L,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<GeocodingSuggestion> = emptyList(),
    val searchError: String? = null,
    val hasSearched: Boolean = false,
    val isReverseGeocoding: Boolean = false,
    val resolvedAddress: ReverseGeocodingResult? = null,
    val reverseGeocodeError: String? = null
)

@Immutable
data class PlaceFormUiState(
    val placeId: String? = null,
    val isAdmin: Boolean = false,
    val cities: List<CityDestination> = emptyList(),
    val categories: List<CategoryItem> = emptyList(),
    val photos: List<PlaceFormPhotoItem> = emptyList(),
    val name: String = "",
    val cityId: String = "malang",
    val categoryId: String = "cat_city",
    val location: String = "",
    val district: String = "",
    val description: String = "",
    val facilities: List<String> = emptyList(),
    val customFacilityDraft: String = "",
    val minDurationRaw: String = "60",
    val maxDurationRaw: String = "120",
    val isFreeTicket: Boolean = true,
    val ticketPriceAmountRaw: String = "0",
    val ticketPriceText: String = "",
    val selectedDays: Set<ScheduleDay> = ScheduleDay.ALL,
    val operationalDaysNote: String = "",
    val is24Hours: Boolean = false,
    val openHour: Int = 8,
    val openMinute: Int = 0,
    val closeHour: Int = 17,
    val closeMinute: Int = 0,
    val openingHoursNote: String = "",
    val latitudeRaw: String = "",
    val longitudeRaw: String = "",
    val lastPickedAddress: ReverseGeocodingResult? = null,
    val mapPicker: PlaceMapPickerState = PlaceMapPickerState(),
    val deviceLocation: UserCoordinates? = null,
    val isPopular: Boolean = false,
    val isPublished: Boolean = true,
    val hasChanges: Boolean = false,
    val fieldErrors: PlaceFieldErrors = PlaceFieldErrors(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val savedPlaceName: String? = null,
    val savedIsEdit: Boolean = false,
    val deletedSuccess: Boolean = false,
    val showArchiveFallbackDialog: Boolean = false,
    val infoMessage: String? = null,
    val errorMessage: String? = null
) {
    val isEditMode: Boolean get() = !placeId.isNullOrBlank()
    val remainingPhotoSlots: Int get() = (MAX_OFFICIAL_PLACE_PHOTOS - photos.size).coerceAtLeast(0)
    val selectedCityName: String
        get() = cities.firstOrNull { it.id == cityId }?.name ?: "Pilih wilayah"
    val selectedCategoryName: String
        get() = categories.firstOrNull { it.id == categoryId }?.name ?: "Pilih kategori"
    val allFacilityOptions: List<String>
        get() = (PlaceValidator.SUGGESTED_FACILITIES + facilities).distinctBy { it.lowercase(Locale.ROOT) }
    val formattedOperationalDays: String
        get() = PlaceScheduleFormatter.formatOperationalDays(selectedDays, operationalDaysNote)
    val formattedOpeningHours: String
        get() = PlaceScheduleFormatter.formatOpeningHours(
            is24Hours = is24Hours,
            openHour = openHour,
            openMinute = openMinute,
            closeHour = closeHour,
            closeMinute = closeMinute,
            note = openingHoursNote
        )
    val parsedCoordinates: Pair<Double, Double>?
        get() {
            val lat = latitudeRaw.trim().replace(",", ".").toDoubleOrNull() ?: return null
            val lng = longitudeRaw.trim().replace(",", ".").toDoubleOrNull() ?: return null
            return if (lat in -90.0..90.0 && lng in -180.0..180.0) lat to lng else null
        }
    val hasApplicablePickedAddress: Boolean
        get() {
            val picked = lastPickedAddress ?: return false
            val newAddr = picked.addressLine.trim()
            val newDist = picked.district.trim()
            return (newAddr.isNotBlank() && newAddr != location.trim()) ||
                (newDist.isNotBlank() && newDist != district.trim())
        }
}

class PlaceFormViewModel(
    private val placesRepository: PlacesRepository,
    private val authRepository: AuthRepository,
    private val placeId: String? = null,
    private val geocodingRepository: GeocodingRepository = NoOpGeocodingRepository,
    private val locationProvider: LocationProvider = NoOpLocationProvider()
) : ViewModel() {

    private val pendingPhotoPayloads = LinkedHashMap<String, Pair<ByteArray, String>>()
    private var hasSeededExisting = placeId.isNullOrBlank()
    private var searchJob: Job? = null
    private var reverseGeocodeJob: Job? = null
    private var lastReverseTarget: Pair<Double, Double>? = null

    private val cachedCities = placesRepository.getCachedCityDestinations()
    private val cachedCategories = placesRepository.getCachedCategories()
    private val cachedPlace = placeId?.takeIf { it.isNotBlank() }?.let(placesRepository::getCachedPlaceById)

    private val _uiState = MutableStateFlow(
        buildInitialState(
            placeId = placeId?.takeIf { it.isNotBlank() },
            existing = cachedPlace,
            cities = cachedCities,
            categories = cachedCategories,
            isAdmin = authRepository.currentUserSnapshot()?.isAdmin == true,
            deviceLocation = locationProvider.userLocation.value
        )
    )
    val uiState: StateFlow<PlaceFormUiState> = _uiState.asStateFlow()

    init {
        if (cachedPlace != null) {
            hasSeededExisting = true
        }
        viewModelScope.launch {
            combine(
                placesRepository.getCityDestinations(),
                placesRepository.getCategories(),
                placesRepository.getAllPlacesForAdmin(),
                authRepository.getCurrentUser(),
                locationProvider.userLocation
            ) { cities, categories, allPlaces, user, coords ->
                FormCatalogSnapshot(cities, categories, allPlaces, user?.isAdmin == true, coords)
            }.collect { snapshot ->
                val target = placeId?.takeIf { it.isNotBlank() }?.let { id ->
                    snapshot.places.firstOrNull { it.id == id }
                }
                _uiState.update { current ->
                    val base = if (!hasSeededExisting && target != null) {
                        hasSeededExisting = true
                        applyPlaceToState(current, target, snapshot.cities, snapshot.categories)
                    } else {
                        current
                    }
                    val validCityId = base.cityId.takeIf { id -> snapshot.cities.any { it.id == id } }
                        ?: snapshot.cities.firstOrNull()?.id
                        ?: base.cityId
                    val validCategoryId = base.categoryId.takeIf { id -> snapshot.categories.any { it.id == id } }
                        ?: snapshot.categories.firstOrNull()?.id
                        ?: base.categoryId
                    base.copy(
                        cities = snapshot.cities,
                        categories = snapshot.categories,
                        cityId = validCityId,
                        categoryId = validCategoryId,
                        isAdmin = snapshot.isAdmin,
                        deviceLocation = snapshot.deviceLocation,
                        isLoading = false
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Multi-Photo Management (up to MAX_OFFICIAL_PLACE_PHOTOS = 8)
    // -------------------------------------------------------------------------

    fun addPendingPhotos(items: List<PendingPreparedPhoto>, skippedCount: Int = 0) {
        if (items.isEmpty() && skippedCount == 0) return
        _uiState.update { current ->
            val available = (MAX_OFFICIAL_PLACE_PHOTOS - current.photos.size).coerceAtLeast(0)
            val accepted = items.take(available)
            val droppedForLimit = (items.size - accepted.size).coerceAtLeast(0)
            val newUiItems = accepted.map { item ->
                val id = "local_${UUID.randomUUID()}"
                pendingPhotoPayloads[id] = item.bytes to item.mimeType
                PlaceFormPhotoItem(
                    id = id,
                    displayUri = item.previewUriString,
                    isNewUpload = true
                )
            }
            val notice = when {
                droppedForLimit > 0 && skippedCount > 0 ->
                    "Maksimal $MAX_OFFICIAL_PLACE_PHOTOS foto resmi. $droppedForLimit foto melewati batas dan $skippedCount foto gagal diproses."
                droppedForLimit > 0 ->
                    "Maksimal $MAX_OFFICIAL_PLACE_PHOTOS foto resmi. $droppedForLimit foto tambahan tidak dimasukkan."
                skippedCount > 0 ->
                    "$skippedCount foto tidak dapat diproses. Pastikan format JPEG, PNG, atau WebP."
                else -> current.infoMessage
            }
            current.copy(
                photos = current.photos + newUiItems,
                hasChanges = current.hasChanges || newUiItems.isNotEmpty(),
                infoMessage = notice
            )
        }
    }

    fun removePhoto(photoId: String) {
        pendingPhotoPayloads.remove(photoId)
        _uiState.update { current ->
            val next = current.photos.filterNot { it.id == photoId }
            current.copy(photos = next, hasChanges = current.hasChanges || next.size != current.photos.size)
        }
    }

    fun setPhotoAsCover(photoId: String) {
        _uiState.update { current ->
            val index = current.photos.indexOfFirst { it.id == photoId }
            if (index <= 0) return@update current
            val mutable = current.photos.toMutableList()
            val chosen = mutable.removeAt(index)
            mutable.add(0, chosen)
            current.copy(photos = mutable, hasChanges = true)
        }
    }

    fun movePhotoLeft(photoId: String) {
        movePhoto(photoId, -1)
    }

    fun movePhotoRight(photoId: String) {
        movePhoto(photoId, 1)
    }

    private fun movePhoto(photoId: String, delta: Int) {
        _uiState.update { current ->
            val index = current.photos.indexOfFirst { it.id == photoId }
            val target = index + delta
            if (index < 0 || target !in current.photos.indices) return@update current
            val mutable = current.photos.toMutableList()
            val item = mutable.removeAt(index)
            mutable.add(target, item)
            current.copy(photos = mutable, hasChanges = true)
        }
    }

    // -------------------------------------------------------------------------
    // Basic Info & Facilities
    // -------------------------------------------------------------------------

    fun onNameChange(value: String) {
        val single = value.replace(Regex("[\\r\\n]+"), " ").take(PlaceValidator.MAX_NAME_LENGTH)
        _uiState.update {
            it.copy(name = single, hasChanges = true, fieldErrors = it.fieldErrors.copy(nameError = null))
        }
    }

    fun onCitySelected(cityId: String) {
        _uiState.update {
            it.copy(cityId = cityId, hasChanges = true, fieldErrors = it.fieldErrors.copy(cityError = null))
        }
    }

    fun onCategorySelected(categoryId: String) {
        _uiState.update {
            it.copy(categoryId = categoryId, hasChanges = true, fieldErrors = it.fieldErrors.copy(categoryError = null))
        }
    }

    fun onLocationChange(value: String) {
        val single = value.replace(Regex("[\\r\\n]+"), " ").take(PlaceValidator.MAX_LOCATION_LENGTH)
        _uiState.update {
            it.copy(location = single, hasChanges = true, fieldErrors = it.fieldErrors.copy(locationError = null))
        }
    }

    fun onDistrictChange(value: String) {
        val single = value.replace(Regex("[\\r\\n]+"), " ").take(PlaceValidator.MAX_DISTRICT_LENGTH)
        _uiState.update {
            it.copy(district = single, hasChanges = true, fieldErrors = it.fieldErrors.copy(districtError = null))
        }
    }

    fun onDescriptionChange(value: String) {
        if (value.length > PlaceValidator.MAX_DESCRIPTION_LENGTH) return
        _uiState.update {
            it.copy(description = value, hasChanges = true, fieldErrors = it.fieldErrors.copy(descriptionError = null))
        }
    }

    fun toggleFacility(facility: String) {
        _uiState.update { current ->
            val exists = current.facilities.any { it.equals(facility, ignoreCase = true) }
            val next = if (exists) {
                current.facilities.filterNot { it.equals(facility, ignoreCase = true) }
            } else if (current.facilities.size < PlaceValidator.MAX_FACILITIES) {
                current.facilities + facility
            } else {
                current.facilities
            }
            current.copy(facilities = next, hasChanges = true)
        }
    }

    fun onCustomFacilityDraftChange(value: String) {
        val single = value.replace(Regex("[\\r\\n]+"), " ").take(PlaceValidator.MAX_FACILITY_LENGTH)
        _uiState.update { it.copy(customFacilityDraft = single) }
    }

    fun addCustomFacility() {
        _uiState.update { current ->
            val clean = current.customFacilityDraft.trim().take(PlaceValidator.MAX_FACILITY_LENGTH)
            if (clean.isEmpty()) return@update current
            if (current.facilities.any { it.equals(clean, ignoreCase = true) }) {
                return@update current.copy(customFacilityDraft = "")
            }
            if (current.facilities.size >= PlaceValidator.MAX_FACILITIES) {
                return@update current.copy(errorMessage = "Maksimal ${PlaceValidator.MAX_FACILITIES} fasilitas.")
            }
            current.copy(
                facilities = current.facilities + clean,
                customFacilityDraft = "",
                hasChanges = true
            )
        }
    }

    // -------------------------------------------------------------------------
    // Structured Operational Days, Opening Hours, Duration & Ticket
    // -------------------------------------------------------------------------

    fun selectDaysPreset(days: Set<ScheduleDay>) {
        _uiState.update { it.copy(selectedDays = days, hasChanges = true) }
    }

    fun toggleOperationalDay(day: ScheduleDay) {
        _uiState.update { current ->
            val next = if (day in current.selectedDays) {
                if (current.selectedDays.size <= 1) return@update current
                current.selectedDays - day
            } else {
                current.selectedDays + day
            }
            current.copy(selectedDays = next, hasChanges = true)
        }
    }

    fun onOperationalDaysNoteChange(value: String) {
        val single = value.replace(Regex("[\\r\\n]+"), " ").take(60)
        _uiState.update { it.copy(operationalDaysNote = single, hasChanges = true) }
    }

    fun on24HoursChange(enabled: Boolean) {
        _uiState.update {
            it.copy(
                is24Hours = enabled,
                hasChanges = true,
                fieldErrors = it.fieldErrors.copy(openingHoursError = null)
            )
        }
    }

    fun onOpenTimeSelected(hour: Int, minute: Int) {
        _uiState.update {
            it.copy(
                is24Hours = false,
                openHour = hour.coerceIn(0, 23),
                openMinute = minute.coerceIn(0, 59),
                hasChanges = true,
                fieldErrors = it.fieldErrors.copy(openingHoursError = null)
            )
        }
    }

    fun onCloseTimeSelected(hour: Int, minute: Int) {
        _uiState.update {
            it.copy(
                is24Hours = false,
                closeHour = hour.coerceIn(0, 23),
                closeMinute = minute.coerceIn(0, 59),
                hasChanges = true,
                fieldErrors = it.fieldErrors.copy(openingHoursError = null)
            )
        }
    }

    fun onOpeningHoursNoteChange(value: String) {
        val single = value.replace(Regex("[\\r\\n]+"), " ").take(60)
        _uiState.update { it.copy(openingHoursNote = single, hasChanges = true) }
    }

    fun applyDurationPreset(minMinutes: Int, maxMinutes: Int) {
        _uiState.update {
            it.copy(
                minDurationRaw = minMinutes.toString(),
                maxDurationRaw = maxMinutes.toString(),
                hasChanges = true,
                fieldErrors = it.fieldErrors.copy(durationError = null)
            )
        }
    }

    fun onMinDurationChange(value: String) {
        val digits = value.filter { it.isDigit() }.take(4)
        _uiState.update {
            it.copy(minDurationRaw = digits, hasChanges = true, fieldErrors = it.fieldErrors.copy(durationError = null))
        }
    }

    fun onMaxDurationChange(value: String) {
        val digits = value.filter { it.isDigit() }.take(4)
        _uiState.update {
            it.copy(maxDurationRaw = digits, hasChanges = true, fieldErrors = it.fieldErrors.copy(durationError = null))
        }
    }

    fun onFreeTicketChange(isFree: Boolean) {
        _uiState.update { current ->
            current.copy(
                isFreeTicket = isFree,
                ticketPriceAmountRaw = if (isFree) "0" else current.ticketPriceAmountRaw.takeUnless { it == "0" }.orEmpty(),
                ticketPriceText = if (isFree) {
                    if (current.ticketPriceText.contains("(")) current.ticketPriceText else ""
                } else {
                    current.ticketPriceText.takeUnless { it.equals("Gratis", ignoreCase = true) }.orEmpty()
                },
                hasChanges = true,
                fieldErrors = current.fieldErrors.copy(ticketPriceError = null)
            )
        }
    }

    fun onTicketPriceAmountChange(value: String) {
        val digits = value.filter { it.isDigit() }.take(8)
        _uiState.update {
            it.copy(
                isFreeTicket = false,
                ticketPriceAmountRaw = digits,
                hasChanges = true,
                fieldErrors = it.fieldErrors.copy(ticketPriceError = null)
            )
        }
    }

    fun applyTicketUnitSuffix(suffix: String) {
        _uiState.update { current ->
            val amount = current.ticketPriceAmountRaw.toIntOrNull() ?: 0
            if (amount <= 0) return@update current
            current.copy(
                isFreeTicket = false,
                ticketPriceText = PlaceScheduleFormatter.formatTicketLabel(amount, suffix),
                hasChanges = true
            )
        }
    }

    fun onTicketPriceTextChange(value: String) {
        val single = value.replace(Regex("[\\r\\n]+"), " ").take(80)
        _uiState.update {
            it.copy(
                ticketPriceText = single,
                hasChanges = true,
                fieldErrors = it.fieldErrors.copy(ticketPriceError = null)
            )
        }
    }

    // -------------------------------------------------------------------------
    // Coordinates & Interactive Map Location Picker (OpenStreetMap + Nominatim)
    // -------------------------------------------------------------------------

    fun onLatitudeChange(value: String) {
        val filtered = value.filter { it.isDigit() || it == '-' || it == '.' || it == ',' }.take(15)
        _uiState.update {
            it.copy(
                latitudeRaw = filtered,
                hasChanges = true,
                fieldErrors = it.fieldErrors.copy(coordinatesError = null)
            )
        }
    }

    fun onLongitudeChange(value: String) {
        val filtered = value.filter { it.isDigit() || it == '-' || it == '.' || it == ',' }.take(15)
        _uiState.update {
            it.copy(
                longitudeRaw = filtered,
                hasChanges = true,
                fieldErrors = it.fieldErrors.copy(coordinatesError = null)
            )
        }
    }

    fun clearCoordinates() {
        _uiState.update {
            it.copy(
                latitudeRaw = "",
                longitudeRaw = "",
                lastPickedAddress = null,
                hasChanges = true,
                fieldErrors = it.fieldErrors.copy(coordinatesError = null)
            )
        }
    }

    fun openMapPicker() {
        val state = _uiState.value
        val (initialLat, initialLng) = state.parsedCoordinates
            ?: state.deviceLocation?.let { it.latitude to it.longitude }
            ?: PlaceScheduleFormatter.defaultCoordinatesForCity(state.cityId)
        lastReverseTarget = null
        _uiState.update { current ->
            current.copy(
                mapPicker = PlaceMapPickerState(
                    isOpen = true,
                    centerLatitude = initialLat,
                    centerLongitude = initialLng,
                    cameraMoveToken = current.mapPicker.cameraMoveToken + 1L
                )
            )
        }
        scheduleReverseGeocode(initialLat, initialLng, immediate = true)
    }

    fun dismissMapPicker() {
        searchJob?.cancel()
        reverseGeocodeJob?.cancel()
        _uiState.update { it.copy(mapPicker = it.mapPicker.copy(isOpen = false)) }
    }

    fun onMapSearchQueryChange(query: String) {
        val single = query.replace(Regex("[\\r\\n]+"), " ").take(100)
        _uiState.update { current ->
            current.copy(
                mapPicker = current.mapPicker.copy(
                    searchQuery = single,
                    searchError = null,
                    hasSearched = if (single.isBlank()) false else current.mapPicker.hasSearched,
                    searchResults = if (single.isBlank()) emptyList() else current.mapPicker.searchResults
                )
            )
        }
        searchJob?.cancel()
        if (single.trim().length >= 3) {
            searchJob = viewModelScope.launch {
                delay(700L)
                executeMapSearch(single)
            }
        }
    }

    fun submitMapSearch() {
        val query = _uiState.value.mapPicker.searchQuery.trim()
        searchJob?.cancel()
        if (query.length < 2) {
            _uiState.update {
                it.copy(mapPicker = it.mapPicker.copy(searchError = "Ketik minimal 2 huruf untuk mencari tempat."))
            }
            return
        }
        searchJob = viewModelScope.launch {
            executeMapSearch(query)
        }
    }

    private suspend fun executeMapSearch(query: String) {
        val picker = _uiState.value.mapPicker
        _uiState.update {
            it.copy(mapPicker = it.mapPicker.copy(isSearching = true, searchError = null))
        }
        val result = geocodingRepository.searchPlaces(
            query = query,
            biasLatitude = picker.centerLatitude,
            biasLongitude = picker.centerLongitude
        )
        result.fold(
            onSuccess = { suggestions ->
                _uiState.update {
                    it.copy(
                        mapPicker = it.mapPicker.copy(
                            isSearching = false,
                            searchResults = suggestions,
                            hasSearched = true,
                            searchError = null
                        )
                    )
                }
            },
            onFailure = { error ->
                _uiState.update {
                    it.copy(
                        mapPicker = it.mapPicker.copy(
                            isSearching = false,
                            hasSearched = true,
                            searchError = error.message ?: "Gagal mencari lokasi."
                        )
                    )
                }
            }
        )
    }

    fun selectMapSearchSuggestion(suggestion: GeocodingSuggestion) {
        searchJob?.cancel()
        reverseGeocodeJob?.cancel()
        val resolved = ReverseGeocodingResult(
            addressLine = suggestion.addressLine,
            district = suggestion.district,
            city = suggestion.city,
            displayName = suggestion.displayName
        )
        lastReverseTarget = suggestion.latitude to suggestion.longitude
        _uiState.update { current ->
            current.copy(
                mapPicker = current.mapPicker.copy(
                    centerLatitude = suggestion.latitude,
                    centerLongitude = suggestion.longitude,
                    cameraMoveToken = current.mapPicker.cameraMoveToken + 1L,
                    searchQuery = suggestion.shortTitle,
                    searchResults = emptyList(),
                    hasSearched = false,
                    searchError = null,
                    isReverseGeocoding = false,
                    resolvedAddress = resolved,
                    reverseGeocodeError = null
                )
            )
        }
    }

    fun onMapCenterMoved(latitude: Double, longitude: Double) {
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return
        val prev = lastReverseTarget
        val movedSignificantly = prev == null ||
            abs(prev.first - latitude) >= 0.00003 ||
            abs(prev.second - longitude) >= 0.00003
        _uiState.update { current ->
            current.copy(
                mapPicker = current.mapPicker.copy(
                    centerLatitude = latitude,
                    centerLongitude = longitude
                )
            )
        }
        if (movedSignificantly) {
            scheduleReverseGeocode(latitude, longitude, immediate = false)
        }
    }

    fun moveMapToDeviceLocation(): Boolean {
        if (!locationProvider.hasLocationPermission()) return false
        locationProvider.refreshLocation()
        val coords = locationProvider.userLocation.value ?: _uiState.value.deviceLocation
        if (coords == null) {
            _uiState.update { it.copy(infoMessage = "Sedang mengambil posisi GPS. Coba ketuk sekali lagi sebentar.") }
            return true
        }
        moveMapTo(coords.latitude, coords.longitude)
        return true
    }

    fun onLocationPermissionGrantedForMap() {
        locationProvider.refreshLocation()
        val coords = locationProvider.userLocation.value
        if (coords != null) {
            moveMapTo(coords.latitude, coords.longitude)
        } else {
            _uiState.update { it.copy(infoMessage = "Izin lokasi aktif. Ketuk tombol GPS setelah lokasi terdeteksi.") }
        }
    }

    private fun moveMapTo(latitude: Double, longitude: Double) {
        lastReverseTarget = null
        _uiState.update { current ->
            current.copy(
                mapPicker = current.mapPicker.copy(
                    centerLatitude = latitude,
                    centerLongitude = longitude,
                    cameraMoveToken = current.mapPicker.cameraMoveToken + 1L
                )
            )
        }
        scheduleReverseGeocode(latitude, longitude, immediate = true)
    }

    private fun scheduleReverseGeocode(latitude: Double, longitude: Double, immediate: Boolean) {
        reverseGeocodeJob?.cancel()
        reverseGeocodeJob = viewModelScope.launch {
            if (!immediate) delay(550L)
            lastReverseTarget = latitude to longitude
            _uiState.update {
                it.copy(mapPicker = it.mapPicker.copy(isReverseGeocoding = true, reverseGeocodeError = null))
            }
            geocodingRepository.reverseGeocode(latitude, longitude).fold(
                onSuccess = { address ->
                    _uiState.update {
                        it.copy(
                            mapPicker = it.mapPicker.copy(
                                isReverseGeocoding = false,
                                resolvedAddress = address,
                                reverseGeocodeError = if (address == null) "Nama jalan tidak tersedia di titik ini." else null
                            )
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            mapPicker = it.mapPicker.copy(
                                isReverseGeocoding = false,
                                reverseGeocodeError = error.message ?: "Alamat titik belum dapat dimuat."
                            )
                        )
                    }
                }
            )
        }
    }

    fun confirmPickedLocation(applyAddressToForm: Boolean) {
        searchJob?.cancel()
        reverseGeocodeJob?.cancel()
        val picker = _uiState.value.mapPicker
        val resolved = picker.resolvedAddress
        val latText = String.format(Locale.US, "%.6f", picker.centerLatitude)
        val lngText = String.format(Locale.US, "%.6f", picker.centerLongitude)
        _uiState.update { current ->
            val nextLocation = if (applyAddressToForm && !resolved?.addressLine.isNullOrBlank()) {
                resolved.addressLine.take(PlaceValidator.MAX_LOCATION_LENGTH)
            } else {
                current.location
            }
            val nextDistrict = if (applyAddressToForm && !resolved?.district.isNullOrBlank()) {
                resolved.district.take(PlaceValidator.MAX_DISTRICT_LENGTH)
            } else {
                current.district
            }
            current.copy(
                latitudeRaw = latText,
                longitudeRaw = lngText,
                location = nextLocation,
                district = nextDistrict,
                lastPickedAddress = resolved,
                mapPicker = picker.copy(isOpen = false),
                hasChanges = true,
                fieldErrors = current.fieldErrors.copy(
                    coordinatesError = null,
                    locationError = if (nextLocation.isNotBlank()) null else current.fieldErrors.locationError,
                    districtError = if (nextDistrict.isNotBlank()) null else current.fieldErrors.districtError
                )
            )
        }
    }

    fun applyLastPickedAddressToForm() {
        val picked = _uiState.value.lastPickedAddress ?: return
        _uiState.update { current ->
            val nextLocation = picked.addressLine.trim()
                .takeIf { it.isNotBlank() }
                ?.take(PlaceValidator.MAX_LOCATION_LENGTH)
                ?: current.location
            val nextDistrict = picked.district.trim()
                .takeIf { it.isNotBlank() }
                ?.take(PlaceValidator.MAX_DISTRICT_LENGTH)
                ?: current.district
            current.copy(
                location = nextLocation,
                district = nextDistrict,
                hasChanges = true,
                infoMessage = "Alamat dan kecamatan diisi dari titik peta.",
                fieldErrors = current.fieldErrors.copy(locationError = null, districtError = null)
            )
        }
    }

    // -------------------------------------------------------------------------
    // Flags, Save & Delete
    // -------------------------------------------------------------------------

    fun onPopularChange(enabled: Boolean) {
        _uiState.update { it.copy(isPopular = enabled, hasChanges = true) }
    }

    fun onPublishedChange(enabled: Boolean) {
        _uiState.update { it.copy(isPublished = enabled, hasChanges = true) }
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isDeleting) return
        if (!state.isAdmin) {
            _uiState.update { it.copy(errorMessage = "Hanya akun admin yang dapat mengelola katalog tempat.") }
            return
        }
        val effectiveAmountRaw = if (state.isFreeTicket) "0" else state.ticketPriceAmountRaw
        val effectiveTicketText = if (state.isFreeTicket) {
            state.ticketPriceText.takeIf { it.contains("(") } ?: "Gratis"
        } else {
            state.ticketPriceText
        }
        val firstExistingUrl = state.photos.firstOrNull { !it.isNewUpload }?.displayUri

        val (validated, errors) = PlaceValidator.validate(
            existingId = state.placeId,
            name = state.name,
            cityId = state.cityId,
            categoryId = state.categoryId,
            location = state.location,
            district = state.district,
            description = state.description,
            facilities = state.facilities,
            minDurationRaw = state.minDurationRaw,
            maxDurationRaw = state.maxDurationRaw,
            ticketPriceText = effectiveTicketText,
            ticketPriceAmountRaw = effectiveAmountRaw,
            openingHours = state.formattedOpeningHours,
            operationalDays = state.formattedOperationalDays,
            latitudeRaw = state.latitudeRaw,
            longitudeRaw = state.longitudeRaw,
            imageUrl = firstExistingUrl,
            isPopular = state.isPopular,
            isPublished = state.isPublished
        )
        if (validated == null) {
            _uiState.update {
                it.copy(fieldErrors = errors, errorMessage = errors.firstErrorMessage)
            }
            return
        }

        val submissions = state.photos.take(MAX_OFFICIAL_PLACE_PHOTOS).mapNotNull { item ->
            if (item.isNewUpload) {
                val payload = pendingPhotoPayloads[item.id] ?: return@mapNotNull null
                PlacePhotoSubmission.NewUpload(bytes = payload.first, mimeType = payload.second)
            } else {
                PlacePhotoSubmission.Existing(imageUrl = item.displayUri)
            }
        }
        val isEdit = state.isEditMode
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, fieldErrors = PlaceFieldErrors(), errorMessage = null) }
            val result = if (isEdit) {
                placesRepository.updatePlace(validated, submissions)
            } else {
                placesRepository.createPlace(validated, submissions)
            }
            result.fold(
                onSuccess = { saved ->
                    pendingPhotoPayloads.clear()
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            hasChanges = false,
                            photos = buildPhotoItems(saved),
                            savedPlaceName = saved.name,
                            savedIsEdit = isEdit
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = error.message ?: "Gagal menyimpan data tempat."
                        )
                    }
                }
            )
        }
    }

    fun deleteCurrentPlace() {
        val targetId = _uiState.value.placeId?.takeIf { it.isNotBlank() } ?: return
        if (_uiState.value.isSaving || _uiState.value.isDeleting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, errorMessage = null) }
            val result = placesRepository.deletePlace(targetId)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isDeleting = false, deletedSuccess = true, hasChanges = false) }
                },
                onFailure = { error ->
                    if (error is PlaceHasRelationsException) {
                        _uiState.update { it.copy(isDeleting = false, showArchiveFallbackDialog = true) }
                    } else {
                        _uiState.update {
                            it.copy(isDeleting = false, errorMessage = error.message ?: "Gagal menghapus tempat.")
                        }
                    }
                }
            )
        }
    }

    fun unpublishCurrentPlace() {
        val targetId = _uiState.value.placeId?.takeIf { it.isNotBlank() } ?: return
        if (_uiState.value.isSaving || _uiState.value.isDeleting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, showArchiveFallbackDialog = false, errorMessage = null) }
            placesRepository.setPlacePublished(targetId, false).fold(
                onSuccess = { saved ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            isPublished = false,
                            hasChanges = false,
                            savedPlaceName = saved.name,
                            savedIsEdit = true
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = error.message ?: "Gagal menonaktifkan publikasi.")
                    }
                }
            )
        }
    }

    fun dismissArchiveFallbackDialog() {
        _uiState.update { it.copy(showArchiveFallbackDialog = false) }
    }

    fun reportError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun consumeInfoMessage() {
        _uiState.update { it.copy(infoMessage = null) }
    }

    fun consumeErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun consumeSaved() {
        _uiState.update { it.copy(savedPlaceName = null) }
    }

    fun consumeDeleted() {
        _uiState.update { it.copy(deletedSuccess = false) }
    }

    private fun buildInitialState(
        placeId: String?,
        existing: Place?,
        cities: List<CityDestination>,
        categories: List<CategoryItem>,
        isAdmin: Boolean,
        deviceLocation: UserCoordinates?
    ): PlaceFormUiState {
        val base = PlaceFormUiState(
            placeId = placeId,
            isAdmin = isAdmin,
            cities = cities,
            categories = categories,
            cityId = cities.firstOrNull()?.id ?: "malang",
            categoryId = categories.firstOrNull()?.id ?: "cat_city",
            deviceLocation = deviceLocation,
            isLoading = placeId != null && existing == null
        )
        return if (existing != null) applyPlaceToState(base, existing, cities, categories) else base
    }

    private fun applyPlaceToState(
        base: PlaceFormUiState,
        place: Place,
        cities: List<CityDestination>,
        categories: List<CategoryItem>
    ): PlaceFormUiState {
        val resolvedCityId = place.cityId.takeIf { it.isNotBlank() }
            ?: cities.firstOrNull { it.name.equals(place.city, ignoreCase = true) }?.id
            ?: base.cityId
        val resolvedCategoryId = place.categoryId.takeIf { it.isNotBlank() }
            ?: categories.firstOrNull { it.name.equals(place.category, ignoreCase = true) }?.id
            ?: base.categoryId
        val parsedDays = PlaceScheduleFormatter.parseOperationalDays(place.operationalDays)
        val parsedHours = PlaceScheduleFormatter.parseOpeningHours(place.openingHours)
        val isFree = place.ticketPriceAmount <= 0
        return base.copy(
            placeId = place.id,
            photos = buildPhotoItems(place),
            name = place.name,
            cityId = resolvedCityId,
            categoryId = resolvedCategoryId,
            location = place.location,
            district = place.district,
            description = place.description,
            facilities = place.facilities,
            minDurationRaw = place.minDurationMinutes?.toString().orEmpty(),
            maxDurationRaw = place.maxDurationMinutes?.toString().orEmpty(),
            isFreeTicket = isFree,
            ticketPriceAmountRaw = place.ticketPriceAmount.toString(),
            ticketPriceText = if (isFree && place.ticketPrice.equals("Gratis", ignoreCase = true)) "" else place.ticketPrice,
            selectedDays = parsedDays.selectedDays,
            operationalDaysNote = parsedDays.note,
            is24Hours = parsedHours.is24Hours,
            openHour = parsedHours.openHour,
            openMinute = parsedHours.openMinute,
            closeHour = parsedHours.closeHour,
            closeMinute = parsedHours.closeMinute,
            openingHoursNote = parsedHours.note,
            latitudeRaw = place.latitude?.let { String.format(Locale.US, "%.6f", it) }.orEmpty(),
            longitudeRaw = place.longitude?.let { String.format(Locale.US, "%.6f", it) }.orEmpty(),
            isPopular = place.isPopular,
            isPublished = place.isPublished,
            hasChanges = false
        )
    }

    private fun buildPhotoItems(place: Place): List<PlaceFormPhotoItem> {
        val urls = buildList {
            place.imageUrl?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
            place.galleryImageUrls.map { it.trim() }.filter { it.isNotBlank() }.forEach(::add)
        }.distinct().take(MAX_OFFICIAL_PLACE_PHOTOS)
        return urls.mapIndexed { index, url ->
            PlaceFormPhotoItem(id = "remote_${index}_$url", displayUri = url, isNewUpload = false)
        }
    }

    private data class FormCatalogSnapshot(
        val cities: List<CityDestination>,
        val categories: List<CategoryItem>,
        val places: List<Place>,
        val isAdmin: Boolean,
        val deviceLocation: UserCoordinates?
    )

    class Factory(
        private val placesRepository: PlacesRepository,
        private val authRepository: AuthRepository,
        private val placeId: String? = null,
        private val geocodingRepository: GeocodingRepository = NoOpGeocodingRepository,
        private val locationProvider: LocationProvider = NoOpLocationProvider()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlaceFormViewModel(
                placesRepository = placesRepository,
                authRepository = authRepository,
                placeId = placeId,
                geocodingRepository = geocodingRepository,
                locationProvider = locationProvider
            ) as T
        }
    }
}
