package com.arvian.jelajahkota.feature.auth

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.validation.AuthValidator
import com.arvian.jelajahkota.core.domain.validation.PasswordValidation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ResetPasswordUiState(
    val email: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val validation: PasswordValidation = PasswordValidation(),
    val isMatching: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isSuccess: Boolean = false
) {
    val canSubmit: Boolean
        get() = validation.isValid && isMatching
}

class ResetPasswordViewModel(
    private val authRepository: AuthRepository,
    email: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(ResetPasswordUiState(email = email))
    val uiState: StateFlow<ResetPasswordUiState> = _uiState.asStateFlow()

    fun onNewPasswordChange(password: String) {
        val confirm = _uiState.value.confirmPassword
        val validation = AuthValidator.evaluatePassword(password)
        val isMatching = password.isNotEmpty() && password == confirm
        _uiState.update {
            it.copy(
                newPassword = password,
                validation = validation,
                isMatching = isMatching,
                errorMessage = null
            )
        }
    }

    fun onConfirmPasswordChange(confirm: String) {
        val password = _uiState.value.newPassword
        val isMatching = password.isNotEmpty() && password == confirm
        _uiState.update {
            it.copy(
                confirmPassword = confirm,
                isMatching = isMatching,
                errorMessage = null
            )
        }
    }

    fun submitReset() {
        val state = _uiState.value
        if (state.isLoading) return
        if (!state.canSubmit) {
            _uiState.update {
                it.copy(
                    errorMessage = state.validation.firstErrorMessage
                        ?: "Pastikan konfirmasi kata sandi cocok."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = authRepository.resetPassword(state.email, state.newPassword)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isLoading = false, isSuccess = true) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = error.message ?: "Gagal mereset kata sandi.")
                    }
                }
            )
        }
    }

    /**
     * Ends the temporary recovery session if the user cancels password reset before saving,
     * preventing an accidental silently-authenticated session.
     */
    fun cancelAndSignOut(onCancelled: () -> Unit) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            runCatching { authRepository.signOut() }
            _uiState.update { it.copy(isLoading = false) }
            onCancelled()
        }
    }

    fun consumeSuccess() {
        _uiState.update { it.copy(isSuccess = false) }
    }

    class Factory(
        private val authRepository: AuthRepository,
        private val email: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ResetPasswordViewModel(authRepository, email) as T
        }
    }
}
