package com.arvian.jelajahkota.feature.auth

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class OtpVerificationUiState(
    val email: String = "",
    val otpValues: List<String> = List(OTP_LENGTH) { "" },
    val timerSeconds: Int = 120,
    val canResend: Boolean = false,
    val isLoading: Boolean = false,
    val isResending: Boolean = false,
    val infoMessage: String? = null,
    val errorMessage: String? = null,
    val isVerified: Boolean = false
) {
    val timerFormatted: String
        get() {
            val minutes = timerSeconds / 60
            val seconds = timerSeconds % 60
            return "%d:%02d menit".format(minutes, seconds)
        }

    val isComplete: Boolean
        get() = otpValues.size == OTP_LENGTH && otpValues.all { it.isNotBlank() }

    companion object {
        const val OTP_LENGTH = 6
    }
}

class OtpVerificationViewModel(
    private val authRepository: AuthRepository,
    email: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(OtpVerificationUiState(email = email))
    val uiState: StateFlow<OtpVerificationUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null

    init {
        startTimer()
    }

    private fun startTimer() {
        timerJob?.cancel()
        _uiState.update { it.copy(timerSeconds = 120, canResend = false) }
        timerJob = viewModelScope.launch {
            while (_uiState.value.timerSeconds > 0) {
                delay(1000L)
                _uiState.update {
                    it.copy(timerSeconds = (it.timerSeconds - 1).coerceAtLeast(0))
                }
            }
            _uiState.update { it.copy(canResend = true) }
        }
    }

    fun onDigitChange(index: Int, value: String) {
        val digit = value.filter { it.isDigit() }.take(1)
        _uiState.update { current ->
            if (index !in current.otpValues.indices) return@update current
            val updated = current.otpValues.toMutableList()
            updated[index] = digit
            current.copy(otpValues = updated, errorMessage = null, infoMessage = null)
        }
    }

    fun resendCode() {
        val state = _uiState.value
        if (!state.canResend || state.isResending || state.isLoading) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isResending = true, errorMessage = null, infoMessage = null)
            }
            val result = authRepository.sendPasswordResetEmail(state.email)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isResending = false,
                            infoMessage = "Kode OTP baru telah dikirim ke ${state.email}."
                        )
                    }
                    startTimer()
                },
                onFailure = { error ->
                    // Keep canResend = true so the user can retry immediately after transient failures.
                    _uiState.update {
                        it.copy(
                            isResending = false,
                            canResend = true,
                            errorMessage = error.message ?: "Gagal mengirim ulang kode OTP."
                        )
                    }
                }
            )
        }
    }

    fun verifyCode() {
        val state = _uiState.value
        if (state.isLoading) return
        val fullCode = state.otpValues.joinToString("")
        if (fullCode.length < OtpVerificationUiState.OTP_LENGTH) {
            _uiState.update {
                it.copy(errorMessage = "Silakan masukkan ${OtpVerificationUiState.OTP_LENGTH} digit kode OTP.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val result = authRepository.verifyOtp(state.email, fullCode)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isLoading = false, isVerified = true) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = error.message ?: "Kode verifikasi salah.")
                    }
                }
            )
        }
    }

    fun consumeVerified() {
        _uiState.update { it.copy(isVerified = false) }
    }

    class Factory(
        private val authRepository: AuthRepository,
        private val email: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OtpVerificationViewModel(authRepository, email) as T
        }
    }
}
