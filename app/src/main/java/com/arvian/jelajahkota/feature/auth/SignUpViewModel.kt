package com.arvian.jelajahkota.feature.auth

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.domain.model.SignUpOutcome
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.validation.AuthValidator
import com.arvian.jelajahkota.core.domain.validation.PasswordValidation
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class SignUpUiState(
    val fullName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val passwordValidation: PasswordValidation = PasswordValidation(),
    val agreeToTerms: Boolean = false,
    val isLoading: Boolean = false,
    val isResendingVerification: Boolean = false,
    val resendCooldownSeconds: Int = 0,
    val pendingVerificationEmail: String? = null,
    val verificationResentMessage: String? = null,
    val verificationResentError: String? = null,
    val fullNameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val errorMessage: String? = null,
    val isSuccess: Boolean = false
)

class SignUpViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SignUpUiState())
    val uiState: StateFlow<SignUpUiState> = _uiState.asStateFlow()

    private var resendCooldownJob: Job? = null

    fun onFullNameChange(name: String) {
        _uiState.update { it.copy(fullName = name, fullNameError = null, errorMessage = null) }
    }

    fun onEmailChange(email: String) {
        _uiState.update { it.copy(email = email, emailError = null, errorMessage = null) }
    }

    fun onPasswordChange(password: String) {
        val validation = AuthValidator.evaluatePassword(password)
        _uiState.update {
            it.copy(
                password = password,
                passwordValidation = validation,
                passwordError = null,
                errorMessage = null
            )
        }
    }

    fun onConfirmPasswordChange(confirmPassword: String) {
        _uiState.update {
            it.copy(
                confirmPassword = confirmPassword,
                confirmPasswordError = null,
                errorMessage = null
            )
        }
    }

    fun onAgreeToTermsChange(agreed: Boolean) {
        _uiState.update { it.copy(agreeToTerms = agreed, errorMessage = null) }
    }

    fun signUp() {
        val state = _uiState.value
        if (state.isLoading) return

        val trimmedName = state.fullName.trim()
        val trimmedEmail = state.email.trim()
        val passwordValidation = AuthValidator.evaluatePassword(state.password)

        if (trimmedName.isBlank()) {
            _uiState.update { it.copy(fullNameError = "Nama lengkap wajib diisi.", errorMessage = null) }
            return
        }
        if (!AuthValidator.isValidEmail(trimmedEmail)) {
            _uiState.update { it.copy(emailError = "Masukkan alamat email yang valid.", errorMessage = null) }
            return
        }
        if (!passwordValidation.isValid) {
            _uiState.update {
                it.copy(
                    passwordValidation = passwordValidation,
                    passwordError = passwordValidation.firstErrorMessage
                        ?: "Pastikan seluruh kriteria kata sandi terpenuhi.",
                    errorMessage = null
                )
            }
            return
        }
        if (state.password != state.confirmPassword) {
            _uiState.update {
                it.copy(confirmPasswordError = "Konfirmasi kata sandi tidak cocok.", errorMessage = null)
            }
            return
        }
        if (!state.agreeToTerms) {
            _uiState.update {
                it.copy(errorMessage = "Setujui Syarat Layanan dan Kebijakan Privasi terlebih dahulu.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    fullNameError = null,
                    emailError = null,
                    passwordError = null,
                    confirmPasswordError = null,
                    errorMessage = null
                )
            }
            val result = authRepository.signUp(trimmedName, trimmedEmail, state.password)
            result.fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        is SignUpOutcome.SignedIn -> {
                            _uiState.update { it.copy(isLoading = false, isSuccess = true) }
                        }
                        is SignUpOutcome.EmailConfirmationRequired -> {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    pendingVerificationEmail = outcome.email,
                                    verificationResentMessage = null,
                                    verificationResentError = null,
                                    errorMessage = null
                                )
                            }
                        }
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = error.message ?: "Gagal mendaftar.")
                    }
                }
            )
        }
    }

    fun resendVerificationEmail() {
        val state = _uiState.value
        val email = state.pendingVerificationEmail ?: return
        if (state.isResendingVerification || state.resendCooldownSeconds > 0) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isResendingVerification = true,
                    verificationResentMessage = null,
                    verificationResentError = null
                )
            }
            val result = authRepository.resendVerificationEmail(email)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isResendingVerification = false,
                            verificationResentMessage = "Email verifikasi berhasil dikirim ulang ke $email."
                        )
                    }
                    startResendCooldown()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isResendingVerification = false,
                            verificationResentError = error.message ?: "Gagal mengirim ulang email verifikasi."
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

    fun dismissVerificationDialog() {
        resendCooldownJob?.cancel()
        _uiState.update {
            it.copy(
                pendingVerificationEmail = null,
                verificationResentMessage = null,
                verificationResentError = null,
                resendCooldownSeconds = 0
            )
        }
    }

    fun consumeSuccess() {
        _uiState.update { it.copy(isSuccess = false) }
    }

    class Factory(private val authRepository: AuthRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SignUpViewModel(authRepository) as T
        }
    }

    private companion object {
        const val RESEND_COOLDOWN_SECONDS = 60
    }
}
