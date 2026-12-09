package com.arvian.jelajahkota.feature.auth

import com.arvian.jelajahkota.core.domain.model.SignUpOutcome
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OtpVerificationViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeAuthRepository: FakeAuthRepository
    private lateinit var viewModel: OtpVerificationViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeAuthRepository = FakeAuthRepository()
        viewModel = OtpVerificationViewModel(fakeAuthRepository, "penjelajah@jelajahkota.id")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `onDigitChange filters non digits`() {
        viewModel.onDigitChange(0, "a")
        assertEquals("", viewModel.uiState.value.otpValues[0])

        viewModel.onDigitChange(0, "7")
        assertEquals("7", viewModel.uiState.value.otpValues[0])
    }

    @Test
    fun `verifyCode fails when incomplete under 6 digits`() {
        viewModel.onDigitChange(0, "1")
        viewModel.onDigitChange(1, "2")
        viewModel.onDigitChange(2, "3")
        viewModel.onDigitChange(3, "4")
        viewModel.verifyCode()

        assertEquals("Silakan masukkan 6 digit kode OTP.", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isVerified)
    }

    @Test
    fun `verifyCode succeeds with 6 digits`() = runTest {
        listOf("1", "2", "3", "4", "5", "6").forEachIndexed { idx, digit ->
            viewModel.onDigitChange(idx, digit)
        }

        viewModel.verifyCode()
        testDispatcher.scheduler.runCurrent()

        assertTrue(viewModel.uiState.value.isVerified)
    }

    @Test
    fun `resendCode preserves retryability on failure and restarts timer on success`() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canResend)

        fakeAuthRepository.failResend = true
        viewModel.resendCode()
        testDispatcher.scheduler.runCurrent()

        assertTrue(viewModel.uiState.value.canResend)
        assertEquals("Gagal kirim ulang", viewModel.uiState.value.errorMessage)

        fakeAuthRepository.failResend = false
        viewModel.resendCode()
        testDispatcher.scheduler.runCurrent()

        assertFalse(viewModel.uiState.value.canResend)
        assertTrue(viewModel.uiState.value.infoMessage?.contains("penjelajah@jelajahkota.id") == true)
        assertEquals(120, viewModel.uiState.value.timerSeconds)
    }

    private class FakeAuthRepository : AuthRepository {
        var failResend = false

        override suspend fun signIn(email: String, password: String): Result<User> =
            Result.success(User(id = "1", fullName = "User", email = email))

        override suspend fun signUp(fullName: String, email: String, password: String): Result<SignUpOutcome> =
            Result.success(SignUpOutcome.SignedIn(User(id = "1", fullName = fullName, email = email)))

        override suspend fun resendVerificationEmail(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun sendPasswordResetEmail(email: String): Result<Unit> =
            if (failResend) Result.failure(IllegalStateException("Gagal kirim ulang"))
            else Result.success(Unit)
        override suspend fun verifyOtp(email: String, otp: String): Result<Unit> = Result.success(Unit)
        override suspend fun resetPassword(email: String, newPassword: String): Result<Unit> = Result.success(Unit)
        override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> = Result.success(Unit)
        override suspend fun deleteAccount(): Result<Unit> = Result.success(Unit)
        override fun getCurrentUser(): Flow<User?> = flowOf(null)
        override suspend fun signOut(): Result<Unit> = Result.success(Unit)
    }
}
