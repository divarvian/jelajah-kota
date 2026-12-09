package com.arvian.jelajahkota.feature.auth

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.domain.model.SignUpOutcome
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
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
    val agreeToTerms: Boolean = false,
    val isLoading: Boolean = false,
    val isResendingVerification: Boolean = false,
    val pendingVerificationEmail: String? = null,
    val verificationResentMessage: String? = null,
    val errorMessage: String? = null,
    val isSuccess: Boolean = false
)

class SignUpViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val emailPattern = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    private val _uiState = MutableStateFlow(SignUpUiState())
    val uiState: StateFlow<SignUpUiState> = _uiState.asStateFlow()

    fun onFullNameChange(name: String) {
        _uiState.update { it.copy(fullName = name, errorMessage = null) }
    }

    fun onEmailChange(email: String) {
        _uiState.update { it.copy(email = email, errorMessage = null) }
    }

    fun onPasswordChange(password: String) {
        _uiState.update { it.copy(password = password, errorMessage = null) }
    }

    fun onConfirmPasswordChange(confirmPassword: String) {
        _uiState.update { it.copy(confirmPassword = confirmPassword, errorMessage = null) }
    }

    fun onAgreeToTermsChange(agreed: Boolean) {
        _uiState.update { it.copy(agreeToTerms = agreed, errorMessage = null) }
    }

    fun signUp() {
        val state = _uiState.value
        val trimmedName = state.fullName.trim()
        val trimmedEmail = state.email.trim()
        if (trimmedName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Nama lengkap wajib diisi.") }
            return
        }
        if (trimmedEmail.isBlank() || !emailPattern.matches(trimmedEmail)) {
            _uiState.update { it.copy(errorMessage = "Masukkan alamat email yang valid.") }
            return
        }
        if (state.password.length < 8) {
            _uiState.update { it.copy(errorMessage = "Kata sandi minimal 8 karakter.") }
            return
        }
        if (state.password != state.confirmPassword) {
            _uiState.update { it.copy(errorMessage = "Konfirmasi kata sandi tidak cocok.") }
            return
        }
        if (!state.agreeToTerms) {
            _uiState.update {
                it.copy(errorMessage = "Anda harus menyetujui Syarat Layanan dan Kebijakan Privasi.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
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
        val email = _uiState.value.pendingVerificationEmail ?: return
        if (_uiState.value.isResendingVerification) return
        viewModelScope.launch {
            _uiState.update { it.copy(isResendingVerification = true, verificationResentMessage = null) }
            val result = authRepository.resendVerificationEmail(email)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isResendingVerification = false,
                            verificationResentMessage = "Email verifikasi berhasil dikirim ulang ke $email."
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isResendingVerification = false,
                            verificationResentMessage = error.message ?: "Gagal mengirim ulang email verifikasi."
                        )
                    }
                }
            )
        }
    }

    fun dismissVerificationDialog() {
        _uiState.update { it.copy(pendingVerificationEmail = null, verificationResentMessage = null) }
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
}
