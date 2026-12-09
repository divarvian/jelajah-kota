package com.arvian.jelajahkota.feature.auth

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.repository.UserPreferencesRepository
import com.arvian.jelajahkota.core.domain.validation.AuthValidator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class SignInUiState(
    val email: String = "",
    val password: String = "",
    val rememberMe: Boolean = false,
    val isLoading: Boolean = false,
    val emailError: String? = null,
    val passwordError: String? = null,
    val errorMessage: String? = null,
    val canResendVerification: Boolean = false,
    val isResendingVerification: Boolean = false,
    val resendCooldownSeconds: Int = 0,
    val resendStatusMessage: String? = null,
    val resendErrorMessage: String? = null,
    val isSuccess: Boolean = false
)

class SignInViewModel(
    private val authRepository: AuthRepository,
    private val preferencesRepository: UserPreferencesRepository? = null,
    initialEmail: String = ""
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SignInUiState(email = initialEmail.trim())
    )
    val uiState: StateFlow<SignInUiState> = _uiState.asStateFlow()

    private var resendCooldownJob: Job? = null

    init {
        if (initialEmail.isBlank()) {
            preferencesRepository?.let { prefs ->
                viewModelScope.launch {
                    val savedEmail = prefs.getRememberedEmail().firstOrNull()
                    if (!savedEmail.isNullOrBlank()) {
                        _uiState.update { current ->
                            if (current.email.isBlank()) {
                                current.copy(email = savedEmail, rememberMe = true)
                            } else {
                                current
                            }
                        }
                    }
                }
            }
        }
    }

    fun onEmailChange(email: String) {
        _uiState.update {
            it.copy(
                email = email,
                emailError = null,
                errorMessage = null,
                canResendVerification = false,
                resendStatusMessage = null,
                resendErrorMessage = null
            )
        }
    }

    fun onPasswordChange(password: String) {
        _uiState.update {
            it.copy(
                password = password,
                passwordError = null,
                errorMessage = null
            )
        }
    }

    fun onRememberMeChange(rememberMe: Boolean) {
        _uiState.update { it.copy(rememberMe = rememberMe) }
    }

    fun signIn() {
        val state = _uiState.value
        if (state.isLoading) return

        val trimmedEmail = state.email.trim()
        if (trimmedEmail.isBlank()) {
            _uiState.update {
                it.copy(emailError = "Email tidak boleh kosong.", errorMessage = null)
            }
            return
        }
        if (!AuthValidator.isValidEmail(trimmedEmail)) {
            _uiState.update {
                it.copy(emailError = "Masukkan alamat email yang valid.", errorMessage = null)
            }
            return
        }
        if (state.password.isBlank()) {
            _uiState.update {
                it.copy(passwordError = "Kata sandi tidak boleh kosong.", errorMessage = null)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    emailError = null,
                    passwordError = null,
                    errorMessage = null,
                    canResendVerification = false,
                    resendStatusMessage = null,
                    resendErrorMessage = null
                )
            }
            val result = authRepository.signIn(trimmedEmail, state.password)
            result.fold(
                onSuccess = {
                    preferencesRepository?.setRememberedEmail(
                        if (state.rememberMe) trimmedEmail else null
                    )
                    _uiState.update { it.copy(isLoading = false, isSuccess = true) }
                },
                onFailure = { error ->
                    val message = error.message ?: "Gagal masuk."
                    val normalized = message.lowercase()
                    val unconfirmed = normalized.contains("verifikasi") ||
                        normalized.contains("konfirmasi") ||
                        normalized.contains("not confirmed")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = message,
                            canResendVerification = unconfirmed
                        )
                    }
                }
            )
        }
    }

    fun resendVerificationEmail() {
        val state = _uiState.value
        if (state.isResendingVerification || state.resendCooldownSeconds > 0) return
        val trimmedEmail = state.email.trim()
        if (!AuthValidator.isValidEmail(trimmedEmail)) {
            _uiState.update { it.copy(emailError = "Masukkan alamat email yang valid.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isResendingVerification = true,
                    resendStatusMessage = null,
                    resendErrorMessage = null
                )
            }
            val result = authRepository.resendVerificationEmail(trimmedEmail)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isResendingVerification = false,
                            resendStatusMessage = "Email verifikasi telah dikirim ulang ke $trimmedEmail."
                        )
                    }
                    startResendCooldown()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isResendingVerification = false,
                            resendErrorMessage = error.message ?: "Gagal mengirim ulang email verifikasi."
                        )
                    }
                }
            )
        }
    }

    private fun startResendCooldown() {
        resendCooldownJob?.cancel()
        _uiState.update { it.copy(resendCooldownSeconds = RESEND_COOLDOWN_SECONDS) }
        resendCooldownJob = viewModelScope.launch {
            while (_uiState.value.resendCooldownSeconds > 0) {
                delay(1000L)
                _uiState.update {
                    it.copy(resendCooldownSeconds = (it.resendCooldownSeconds - 1).coerceAtLeast(0))
                }
            }
        }
    }

    fun consumeSuccess() {
        _uiState.update { it.copy(isSuccess = false) }
    }

    class Factory(
        private val authRepository: AuthRepository,
        private val preferencesRepository: UserPreferencesRepository? = null,
        private val initialEmail: String = ""
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SignInViewModel(authRepository, preferencesRepository, initialEmail) as T
        }
    }

    private companion object {
        const val RESEND_COOLDOWN_SECONDS = 60
    }
}
