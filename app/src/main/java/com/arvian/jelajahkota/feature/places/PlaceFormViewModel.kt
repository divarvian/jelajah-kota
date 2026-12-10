package com.arvian.jelajahkota.feature.places

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.domain.model.CategoryItem
import com.arvian.jelajahkota.core.domain.model.CityDestination
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.PlaceHasRelationsException
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import com.arvian.jelajahkota.core.domain.validation.PlaceFieldErrors
import com.arvian.jelajahkota.core.domain.validation.PlaceValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class PlaceFormUiState(
    val placeId: String? = null,
    val isAdmin: Boolean = false,
    val cities: List<CityDestination> = emptyList(),
    val categories: List<CategoryItem> = emptyList(),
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
    val ticketPriceAmountRaw: String = "0",
    val ticketPriceText: String = "",
    val openingHours: String = "08.00 - 17.00 WIB",
    val operationalDays: String = "Setiap Hari (Senin - Minggu)",
    val latitudeRaw: String = "",
    val longitudeRaw: String = "",
    val existingImageUrl: String? = null,
    val hasPendingCoverUpload: Boolean = false,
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
    val errorMessage: String? = null
) {
    val isEditMode: Boolean get() = !placeId.isNullOrBlank()
    val selectedCityName: String
        get() = cities.firstOrNull { it.id == cityId }?.name ?: "Pilih wilayah"
    val selectedCategoryName: String
        get() = categories.firstOrNull { it.id == categoryId }?.name ?: "Pilih kategori"
    val allFacilityOptions: List<String>
        get() = (PlaceValidator.SUGGESTED_FACILITIES + facilities).distinctBy { it.lowercase() }
}

class PlaceFormViewModel(
    private val placesRepository: PlacesRepository,
    private val authRepository: AuthRepository,
    private val placeId: String? = null
) : ViewModel() {

    private var pendingCoverBytes: ByteArray? = null
    private var pendingCoverMimeType: String? = null
    private var hasSeededExisting = placeId.isNullOrBlank()

    private val cachedCities = placesRepository.getCachedCityDestinations()
    private val cachedCategories = placesRepository.getCachedCategories()
    private val cachedPlace = placeId?.takeIf { it.isNotBlank() }?.let(placesRepository::getCachedPlaceById)

    private val _uiState = MutableStateFlow(
        buildInitialState(
            placeId = placeId?.takeIf { it.isNotBlank() },
            existing = cachedPlace,
            cities = cachedCities,
            categories = cachedCategories,
            isAdmin = authRepository.currentUserSnapshot()?.isAdmin == true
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
                authRepository.getCurrentUser()
            ) { cities, categories, allPlaces, user ->
                FormCatalogSnapshot(cities, categories, allPlaces, user?.isAdmin == true)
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
                        isLoading = false
                    )
                }
            }
        }
    }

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

    fun onTicketPriceAmountChange(value: String) {
        val digits = value.filter { it.isDigit() }.take(8)
        _uiState.update {
            it.copy(
                ticketPriceAmountRaw = digits,
                hasChanges = true,
                fieldErrors = it.fieldErrors.copy(ticketPriceError = null)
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

    fun onOpeningHoursChange(value: String) {
        val single = value.replace(Regex("[\\r\\n]+"), " ").take(80)
        _uiState.update {
            it.copy(
                openingHours = single,
                hasChanges = true,
                fieldErrors = it.fieldErrors.copy(openingHoursError = null)
            )
        }
    }

    fun onOperationalDaysChange(value: String) {
        val single = value.replace(Regex("[\\r\\n]+"), " ").take(80)
        _uiState.update { it.copy(operationalDays = single, hasChanges = true) }
    }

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

    fun onPopularChange(enabled: Boolean) {
        _uiState.update { it.copy(isPopular = enabled, hasChanges = true) }
    }

    fun onPublishedChange(enabled: Boolean) {
        _uiState.update { it.copy(isPublished = enabled, hasChanges = true) }
    }

    fun setPendingCoverImage(bytes: ByteArray, mimeType: String) {
        pendingCoverBytes = bytes
        pendingCoverMimeType = mimeType
        _uiState.update { it.copy(hasPendingCoverUpload = true, hasChanges = true, errorMessage = null) }
    }

    fun clearPendingCoverImage() {
        pendingCoverBytes = null
        pendingCoverMimeType = null
        _uiState.update { it.copy(hasPendingCoverUpload = false) }
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isDeleting) return
        if (!state.isAdmin) {
            _uiState.update { it.copy(errorMessage = "Hanya akun admin yang dapat mengelola katalog tempat.") }
            return
        }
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
            ticketPriceText = state.ticketPriceText,
            ticketPriceAmountRaw = state.ticketPriceAmountRaw,
            openingHours = state.openingHours,
            operationalDays = state.operationalDays,
            latitudeRaw = state.latitudeRaw,
            longitudeRaw = state.longitudeRaw,
            imageUrl = state.existingImageUrl,
            isPopular = state.isPopular,
            isPublished = state.isPublished
        )
        if (validated == null) {
            _uiState.update {
                it.copy(fieldErrors = errors, errorMessage = errors.firstErrorMessage)
            }
            return
        }

        val bytes = pendingCoverBytes
        val mime = pendingCoverMimeType
        val isEdit = state.isEditMode
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, fieldErrors = PlaceFieldErrors(), errorMessage = null) }
            val result = if (isEdit) {
                placesRepository.updatePlace(validated, bytes, mime)
            } else {
                placesRepository.createPlace(validated, bytes, mime)
            }
            result.fold(
                onSuccess = { saved ->
                    pendingCoverBytes = null
                    pendingCoverMimeType = null
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            hasChanges = false,
                            hasPendingCoverUpload = false,
                            existingImageUrl = saved.imageUrl,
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
        isAdmin: Boolean
    ): PlaceFormUiState {
        val base = PlaceFormUiState(
            placeId = placeId,
            isAdmin = isAdmin,
            cities = cities,
            categories = categories,
            cityId = cities.firstOrNull()?.id ?: "malang",
            categoryId = categories.firstOrNull()?.id ?: "cat_city",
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
        return base.copy(
            placeId = place.id,
            name = place.name,
            cityId = resolvedCityId,
            categoryId = resolvedCategoryId,
            location = place.location,
            district = place.district,
            description = place.description,
            facilities = place.facilities,
            minDurationRaw = place.minDurationMinutes?.toString().orEmpty(),
            maxDurationRaw = place.maxDurationMinutes?.toString().orEmpty(),
            ticketPriceAmountRaw = place.ticketPriceAmount.toString(),
            ticketPriceText = place.ticketPrice,
            openingHours = place.openingHours,
            operationalDays = place.operationalDays,
            latitudeRaw = place.latitude?.toString().orEmpty(),
            longitudeRaw = place.longitude?.toString().orEmpty(),
            existingImageUrl = place.imageUrl,
            isPopular = place.isPopular,
            isPublished = place.isPublished,
            hasChanges = false
        )
    }

    private data class FormCatalogSnapshot(
        val cities: List<CityDestination>,
        val categories: List<CategoryItem>,
        val places: List<Place>,
        val isAdmin: Boolean
    )

    class Factory(
        private val placesRepository: PlacesRepository,
        private val authRepository: AuthRepository,
        private val placeId: String? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlaceFormViewModel(placesRepository, authRepository, placeId) as T
        }
    }
}
