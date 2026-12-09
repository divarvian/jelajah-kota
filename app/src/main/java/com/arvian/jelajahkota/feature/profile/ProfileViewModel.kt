package com.arvian.jelajahkota.feature.profile

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.common.location.LocationProvider
import com.arvian.jelajahkota.core.common.location.NoOpLocationProvider
import com.arvian.jelajahkota.core.common.notification.NoOpPlanReminderScheduler
import com.arvian.jelajahkota.core.common.notification.PlanReminderScheduler
import com.arvian.jelajahkota.core.domain.model.AppSettings
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.model.UserGender
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.repository.FavoritesRepository
import com.arvian.jelajahkota.core.domain.repository.PlansRepository
import com.arvian.jelajahkota.core.domain.repository.ProfileRepository
import com.arvian.jelajahkota.core.domain.repository.ReviewsRepository
import com.arvian.jelajahkota.core.domain.repository.UserPreferencesRepository
import com.arvian.jelajahkota.core.domain.validation.AuthValidator
import com.arvian.jelajahkota.core.domain.validation.ProfileFieldErrors
import com.arvian.jelajahkota.core.domain.validation.ProfileValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ProfileUiState(
    val user: User? = null,
    val draftFullName: String = "",
    val draftPhone: String = "",
    val draftCity: String = "",
    val draftBio: String = "",
    val draftBirthDate: String = "",
    val draftGender: String = "",
    val fieldErrors: ProfileFieldErrors = ProfileFieldErrors(),
    val validationErrorTick: Int = 0,
    val settings: AppSettings = AppSettings(),
    val hasLocationPermission: Boolean = true,
    val isDeviceLocationEnabled: Boolean = true,
    val detectedCityName: String? = null,
    val hasNotificationPermission: Boolean = true,
    val favoritesCount: Int = 0,
    val plansCount: Int = 0,
    val reviewsCount: Int = 0,
    val isRefreshing: Boolean = false,
    val isSaving: Boolean = false,
    val isSigningOut: Boolean = false,
    val saveSuccess: Boolean = false,
    val avatarUpdated: Boolean = false,
    val avatarRemoved: Boolean = false,
    val passwordChanged: Boolean = false,
    val accountDeleted: Boolean = false,
    val signedOut: Boolean = false,
    val dialogErrorMessage: String? = null,
    val actionMessage: String? = null,
    val errorMessage: String? = null
) {
    val isLoggedIn: Boolean get() = user != null
    val hasCustomAvatar: Boolean get() = !user?.avatarUrl.isNullOrBlank()
    val locationEnabled: Boolean get() = settings.locationEnabled
    val effectiveLocationEnabled: Boolean get() = settings.locationEnabled && hasLocationPermission
    val darkModeEnabled: Boolean get() = settings.darkModeEnabled
    val planRemindersEnabled: Boolean get() = settings.planRemindersEnabled
    val effectivePlanRemindersEnabled: Boolean get() = settings.planRemindersEnabled && hasNotificationPermission

    val hasUnsavedProfileChanges: Boolean
        get() {
            val currentUser = user ?: return false
            val originalGender = UserGender.fromRaw(currentUser.gender)?.code.orEmpty()
            return draftFullName.trim() != currentUser.fullName.trim() ||
                draftPhone.trim() != currentUser.phone.trim() ||
                draftCity.trim() != currentUser.city.trim() ||
                draftBio.trim() != currentUser.bio.trim() ||
                draftBirthDate.trim() != currentUser.birthDate.trim() ||
                draftGender != originalGender
        }
}

class ProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val authRepository: AuthRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val favoritesRepository: FavoritesRepository,
    private val plansRepository: PlansRepository,
    private val reviewsRepository: ReviewsRepository,
    private val locationProvider: LocationProvider = NoOpLocationProvider(),
    private val planReminderScheduler: PlanReminderScheduler = NoOpPlanReminderScheduler()
) : ViewModel() {

    private val initialUser = authRepository.currentUserSnapshot()
    private val initialSettings = preferencesRepository.cachedAppSettings() ?: AppSettings()

    private val _uiState = MutableStateFlow(
        ProfileUiState(
            user = initialUser,
            draftFullName = initialUser?.fullName.orEmpty(),
            draftPhone = initialUser?.phone.orEmpty(),
            draftCity = initialUser?.city.orEmpty(),
            draftBio = initialUser?.bio.orEmpty(),
            draftBirthDate = initialUser?.birthDate.orEmpty(),
            draftGender = UserGender.fromRaw(initialUser?.gender)?.code.orEmpty(),
            settings = initialSettings,
            hasLocationPermission = locationProvider.hasLocationPermission(),
            isDeviceLocationEnabled = locationProvider.isDeviceLocationEnabled(),
            detectedCityName = if (initialSettings.locationEnabled && locationProvider.hasLocationPermission()) {
                locationProvider.detectedCityName.value
            } else {
                null
            },
            hasNotificationPermission = planReminderScheduler.hasNotificationPermission()
        )
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private var hasSeededDraft = initialUser != null

    init {
        observeState()
    }

    private fun observeState() {
        viewModelScope.launch {
            launch {
                combine(
                    profileRepository.getProfile(),
                    preferencesRepository.observeAppSettings(),
                    favoritesRepository.getFavoritePlaceIds(),
                    plansRepository.getPlans(),
                    reviewsRepository.getAllReviews()
                ) { user, settings, favoriteIds, plans, reviews ->
                    val userReviewsCount = if (user != null) {
                        reviews.count { it.userId == user.id }
                    } else {
                        0
                    }
                    ProfileSnapshot(
                        user = user,
                        settings = settings,
                        favoritesCount = if (user != null) favoriteIds.size else 0,
                        plansCount = if (user != null) plans.size else 0,
                        reviewsCount = userReviewsCount
                    )
                }.collect { snapshot ->
                    val locGranted = locationProvider.hasLocationPermission()
                    _uiState.update { current ->
                        val shouldSeed = !hasSeededDraft || current.user?.id != snapshot.user?.id
                        if (snapshot.user != null && shouldSeed) {
                            hasSeededDraft = true
                        }
                        if (snapshot.user == null) {
                            hasSeededDraft = false
                        }
                        val normalizedGender = UserGender.fromRaw(snapshot.user?.gender)?.code.orEmpty()
                        current.copy(
                            user = snapshot.user,
                            draftFullName = if (shouldSeed) snapshot.user?.fullName.orEmpty() else current.draftFullName,
                            draftPhone = if (shouldSeed) snapshot.user?.phone.orEmpty() else current.draftPhone,
                            draftCity = if (shouldSeed) snapshot.user?.city.orEmpty() else current.draftCity,
                            draftBio = if (shouldSeed) snapshot.user?.bio.orEmpty() else current.draftBio,
                            draftBirthDate = if (shouldSeed) snapshot.user?.birthDate.orEmpty() else current.draftBirthDate,
                            draftGender = if (shouldSeed) normalizedGender else current.draftGender,
                            settings = snapshot.settings,
                            hasLocationPermission = locGranted,
                            isDeviceLocationEnabled = locationProvider.isDeviceLocationEnabled(),
                            detectedCityName = if (snapshot.settings.locationEnabled && locGranted) {
                                locationProvider.detectedCityName.value
                            } else {
                                null
                            },
                            favoritesCount = snapshot.favoritesCount,
                            plansCount = snapshot.plansCount,
                            reviewsCount = snapshot.reviewsCount
                        )
                    }
                }
            }

            launch {
                locationProvider.detectedCityName.collect { city ->
                    _uiState.update { current ->
                        val allowCity = current.effectiveLocationEnabled
                        current.copy(detectedCityName = if (allowCity) city else null)
                    }
                }
            }
        }
    }

    fun syncSystemPermissions() {
        val locGranted = locationProvider.hasLocationPermission()
        val gpsEnabled = locationProvider.isDeviceLocationEnabled()
        val notifGranted = planReminderScheduler.hasNotificationPermission()
        if (!locGranted) {
            locationProvider.clearLocation()
        } else if (_uiState.value.settings.locationEnabled) {
            locationProvider.refreshLocation()
        }
        if (!notifGranted) {
            planReminderScheduler.cancelAll()
        }
        _uiState.update {
            val allowCity = it.settings.locationEnabled && locGranted
            it.copy(
                hasLocationPermission = locGranted,
                isDeviceLocationEnabled = gpsEnabled,
                detectedCityName = if (allowCity) locationProvider.detectedCityName.value else null,
                hasNotificationPermission = notifGranted
            )
        }
    }

    fun refreshProfile() {
        if (_uiState.value.isRefreshing || !_uiState.value.isLoggedIn) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            try {
                val favResult = favoritesRepository.refresh()
                val planResult = plansRepository.refresh()
                val revResult = reviewsRepository.refreshMyReviews()
                val failure = favResult.exceptionOrNull()
                    ?: planResult.exceptionOrNull()
                    ?: revResult.exceptionOrNull()
                if (failure != null) {
                    _uiState.update {
                        it.copy(
                            errorMessage = failure.message
                                ?: "Gagal menyegarkan data profil. Periksa koneksi internetmu."
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun onFullNameChange(name: String) {
        val singleLine = name.replace(Regex("[\\r\\n]+"), " ")
        if (singleLine.length > ProfileValidator.MAX_NAME_LENGTH) return
        _uiState.update {
            it.copy(
                draftFullName = singleLine,
                fieldErrors = it.fieldErrors.copy(fullNameError = null),
                errorMessage = null
            )
        }
    }

    fun onBioChange(bio: String) {
        if (bio.length > ProfileValidator.MAX_BIO_LENGTH) return
        _uiState.update {
            it.copy(
                draftBio = bio,
                fieldErrors = it.fieldErrors.copy(bioError = null),
                errorMessage = null
            )
        }
    }

    fun onCityChange(city: String) {
        val singleLine = city.replace(Regex("[\\r\\n]+"), " ")
        if (singleLine.length > ProfileValidator.MAX_CITY_LENGTH) return
        _uiState.update {
            it.copy(
                draftCity = singleLine,
                fieldErrors = it.fieldErrors.copy(cityError = null),
                errorMessage = null
            )
        }
    }

    fun applyDetectedCityToDraft() {
        val city = _uiState.value.detectedCityName?.takeIf { it.isNotBlank() } ?: return
        onCityChange(city)
    }

    fun onPhoneChange(phone: String) {
        val filtered = phone
            .replace(Regex("[\\r\\n]+"), "")
            .filterIndexed { index, ch ->
                ch.isDigit() || (ch == '+' && index == 0) || ch == ' ' || ch == '-'
            }
        if (filtered.length > 20) return
        _uiState.update {
            it.copy(
                draftPhone = filtered,
                fieldErrors = it.fieldErrors.copy(phoneError = null),
                errorMessage = null
            )
        }
    }

    fun onBirthDateChange(birthDateIso: String) {
        _uiState.update {
            it.copy(
                draftBirthDate = birthDateIso,
                fieldErrors = it.fieldErrors.copy(birthDateError = null),
                errorMessage = null
            )
        }
    }

    fun onGenderChange(genderCode: String) {
        val normalized = UserGender.fromRaw(genderCode)?.code ?: genderCode
        _uiState.update {
            val next = if (it.draftGender == normalized && normalized.isNotBlank()) "" else normalized
            it.copy(
                draftGender = next,
                fieldErrors = it.fieldErrors.copy(genderError = null),
                errorMessage = null
            )
        }
    }

    fun hasLocationPermission(): Boolean = locationProvider.hasLocationPermission()

    fun isDeviceLocationEnabled(): Boolean = locationProvider.isDeviceLocationEnabled()

    fun hasNotificationPermission(): Boolean = planReminderScheduler.hasNotificationPermission()

    fun toggleLocation(enabled: Boolean) {
        val hasPerm = locationProvider.hasLocationPermission()
        val gpsEnabled = locationProvider.isDeviceLocationEnabled()
        _uiState.update {
            it.copy(
                settings = it.settings.copy(locationEnabled = enabled),
                hasLocationPermission = hasPerm,
                isDeviceLocationEnabled = gpsEnabled,
                detectedCityName = if (enabled && hasPerm) locationProvider.detectedCityName.value else null
            )
        }
        if (enabled && hasPerm) {
            locationProvider.refreshLocation()
        } else if (!enabled) {
            locationProvider.clearLocation()
        }
        viewModelScope.launch {
            preferencesRepository.setLocationEnabled(enabled)
        }
    }

    fun toggleDarkMode(enabled: Boolean) {
        _uiState.update { it.copy(settings = it.settings.copy(darkModeEnabled = enabled)) }
        viewModelScope.launch {
            preferencesRepository.setDarkModeEnabled(enabled)
        }
    }

    fun togglePlanReminders(enabled: Boolean) {
        val hasPerm = planReminderScheduler.hasNotificationPermission()
        _uiState.update {
            it.copy(
                settings = it.settings.copy(planRemindersEnabled = enabled),
                hasNotificationPermission = hasPerm
            )
        }
        if (!enabled) {
            planReminderScheduler.cancelAll()
        }
        viewModelScope.launch {
            preferencesRepository.setPlanRemindersEnabled(enabled)
        }
    }

    fun saveProfile() {
        val state = _uiState.value
        if (state.isSaving) return
        val (validated, errors) = ProfileValidator.validate(
            fullName = state.draftFullName,
            phone = state.draftPhone,
            city = state.draftCity,
            bio = state.draftBio,
            birthDate = state.draftBirthDate,
            gender = state.draftGender
        )
        if (validated == null) {
            _uiState.update {
                it.copy(
                    fieldErrors = errors,
                    errorMessage = errors.firstErrorMessage,
                    validationErrorTick = it.validationErrorTick + 1
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    fieldErrors = ProfileFieldErrors(),
                    errorMessage = null
                )
            }
            val result = profileRepository.updateProfile(
                fullName = validated.fullName,
                phone = validated.phone,
                city = validated.city,
                bio = validated.bio,
                birthDate = validated.birthDateIso.orEmpty(),
                gender = validated.genderCode.orEmpty()
            )
            result.fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            user = updated,
                            draftFullName = updated.fullName,
                            draftPhone = updated.phone,
                            draftCity = updated.city,
                            draftBio = updated.bio,
                            draftBirthDate = updated.birthDate,
                            draftGender = updated.gender,
                            saveSuccess = true
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = error.message ?: "Gagal menyimpan profil.")
                    }
                }
            )
        }
    }

    fun uploadAvatar(uri: String) {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = profileRepository.updateAvatar(uri)
            result.fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(isSaving = false, user = updated, avatarUpdated = true)
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = error.message ?: "Gagal memperbarui foto.")
                    }
                }
            )
        }
    }

    fun uploadAvatarBytes(bytes: ByteArray, declaredMimeType: String?) {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = profileRepository.uploadAvatar(bytes, declaredMimeType)
            result.fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(isSaving = false, user = updated, avatarUpdated = true)
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = error.message ?: "Gagal mengunggah foto profil.")
                    }
                }
            )
        }
    }

    fun removeAvatar() {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = profileRepository.removeAvatar()
            result.fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            user = updated,
                            avatarRemoved = true,
                            actionMessage = "Foto profil dihapus. Kembali ke inisial monogram."
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = error.message ?: "Gagal menghapus foto profil.")
                    }
                }
            )
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        if (_uiState.value.isSaving) return
        val passwordCheck = AuthValidator.evaluatePassword(newPassword)
        val validationError = when {
            currentPassword.isBlank() -> "Kata sandi saat ini wajib diisi."
            !passwordCheck.isValid -> passwordCheck.firstErrorMessage
                ?: "Pastikan seluruh kriteria kata sandi baru terpenuhi."
            newPassword != confirmPassword -> "Konfirmasi kata sandi baru tidak cocok."
            currentPassword == newPassword -> "Kata sandi baru harus berbeda dari kata sandi saat ini."
            else -> null
        }
        if (validationError != null) {
            _uiState.update { it.copy(dialogErrorMessage = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, dialogErrorMessage = null) }
            val result = authRepository.changePassword(currentPassword, newPassword)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            passwordChanged = true,
                            dialogErrorMessage = null,
                            actionMessage = "Kata sandi berhasil diperbarui."
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            dialogErrorMessage = error.message ?: "Gagal mengubah kata sandi."
                        )
                    }
                }
            )
        }
    }

    fun deleteAccount(confirmationText: String) {
        if (_uiState.value.isSaving) return
        if (!confirmationText.trim().equals(DELETE_CONFIRM_KEYWORD, ignoreCase = true)) {
            _uiState.update {
                it.copy(dialogErrorMessage = "Ketik \"$DELETE_CONFIRM_KEYWORD\" untuk mengonfirmasi penghapusan akun.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, dialogErrorMessage = null) }
            val result = authRepository.deleteAccount()
            result.fold(
                onSuccess = {
                    planReminderScheduler.cancelAll()
                    preferencesRepository.setRememberedEmail(null)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            accountDeleted = true,
                            dialogErrorMessage = null,
                            actionMessage = "Akun dan seluruh datamu telah dihapus secara permanen."
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            dialogErrorMessage = error.message ?: "Gagal menghapus akun."
                        )
                    }
                }
            )
        }
    }

    fun reportError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun signOut() {
        if (_uiState.value.isSigningOut) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningOut = true, errorMessage = null) }
            planReminderScheduler.cancelAll()
            val result = authRepository.signOut()
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSigningOut = false,
                            signedOut = true
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSigningOut = false,
                            errorMessage = error.message ?: "Gagal keluar dari akun."
                        )
                    }
                }
            )
        }
    }

    fun consumeSaveSuccess() {
        _uiState.update { it.copy(saveSuccess = false) }
    }

    fun consumeAvatarUpdated() {
        _uiState.update { it.copy(avatarUpdated = false) }
    }

    fun consumeAvatarRemoved() {
        _uiState.update { it.copy(avatarRemoved = false) }
    }

    fun consumePasswordChanged() {
        _uiState.update { it.copy(passwordChanged = false) }
    }

    fun consumeAccountDeleted() {
        _uiState.update { it.copy(accountDeleted = false) }
    }

    fun consumeActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun consumeSignedOut() {
        _uiState.update { it.copy(signedOut = false) }
    }

    fun clearDialogError() {
        _uiState.update { it.copy(dialogErrorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, dialogErrorMessage = null) }
    }

    private data class ProfileSnapshot(
        val user: User?,
        val settings: AppSettings,
        val favoritesCount: Int,
        val plansCount: Int,
        val reviewsCount: Int
    )

    companion object {
        const val DELETE_CONFIRM_KEYWORD = "HAPUS"
    }

    class Factory(
        private val profileRepository: ProfileRepository,
        private val authRepository: AuthRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val favoritesRepository: FavoritesRepository,
        private val plansRepository: PlansRepository,
        private val reviewsRepository: ReviewsRepository,
        private val locationProvider: LocationProvider = NoOpLocationProvider(),
        private val planReminderScheduler: PlanReminderScheduler = NoOpPlanReminderScheduler()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ProfileViewModel(
                profileRepository = profileRepository,
                authRepository = authRepository,
                preferencesRepository = preferencesRepository,
                favoritesRepository = favoritesRepository,
                plansRepository = plansRepository,
                reviewsRepository = reviewsRepository,
                locationProvider = locationProvider,
                planReminderScheduler = planReminderScheduler
            ) as T
        }
    }
}
