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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResetPasswordViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeAuthRepository: FakeAuthRepository
    private lateinit var viewModel: ResetPasswordViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeAuthRepository = FakeAuthRepository()
        viewModel = ResetPasswordViewModel(fakeAuthRepository, "arvian@jelajahkota.id")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `password shorter than 8 chars fails minLength validation`() {
        viewModel.onNewPasswordChange("Ab1!")
        assertFalse(viewModel.uiState.value.validation.hasMinLength)
        assertFalse(viewModel.uiState.value.validation.isValid)
    }

    @Test
    fun `password without number or symbol fails numberOrSymbol validation`() {
        viewModel.onNewPasswordChange("Abcdefgh")
        assertTrue(viewModel.uiState.value.validation.hasMinLength)
        assertTrue(viewModel.uiState.value.validation.hasUpperAndLowerCase)
        assertFalse(viewModel.uiState.value.validation.hasNumberOrSymbol)
        assertFalse(viewModel.uiState.value.validation.isValid)
        assertFalse(viewModel.uiState.value.canSubmit)
    }

    @Test
    fun `password satisfying all criteria is valid and succeeds`() = runTest {
        viewModel.onNewPasswordChange("Password123!")
        viewModel.onConfirmPasswordChange("Password123!")

        val state = viewModel.uiState.value
        assertTrue(state.validation.hasMinLength)
        assertTrue(state.validation.hasUpperAndLowerCase)
        assertTrue(state.validation.hasNumberOrSymbol)
        assertTrue(state.isMatching)
        assertTrue(state.validation.isValid)
        assertTrue(state.canSubmit)

        viewModel.submitReset()
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isSuccess)
    }

    @Test
    fun `cancelAndSignOut ends temporary recovery session before invoking callback`() = runTest {
        var cancelledCalled = false
        viewModel.cancelAndSignOut { cancelledCalled = true }
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(fakeAuthRepository.signOutCalled)
        assertTrue(cancelledCalled)
    }

    private class FakeAuthRepository : AuthRepository {
        var signOutCalled = false

        override suspend fun signIn(email: String, password: String): Result<User> =
            Result.success(User(id = "1", fullName = "Arvian", email = email))

        override suspend fun signUp(fullName: String, email: String, password: String): Result<SignUpOutcome> =
            Result.success(SignUpOutcome.SignedIn(User(id = "1", fullName = fullName, email = email)))

        override suspend fun resendVerificationEmail(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun sendPasswordResetEmail(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun verifyOtp(email: String, otp: String): Result<Unit> = Result.success(Unit)
        override suspend fun resetPassword(email: String, newPassword: String): Result<Unit> = Result.success(Unit)
        override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> = Result.success(Unit)
        override suspend fun deleteAccount(): Result<Unit> = Result.success(Unit)
        override fun getCurrentUser(): Flow<User?> = flowOf(null)
        override suspend fun signOut(): Result<Unit> {
            signOutCalled = true
            return Result.success(Unit)
        }
    }
}
