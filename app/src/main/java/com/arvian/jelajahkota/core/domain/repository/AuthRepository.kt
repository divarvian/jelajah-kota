package com.arvian.jelajahkota.core.domain.repository

import com.arvian.jelajahkota.core.domain.model.SignUpOutcome
import com.arvian.jelajahkota.core.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface AuthRepository {
    suspend fun signIn(email: String, password: String): Result<User>
    suspend fun signUp(fullName: String, email: String, password: String): Result<SignUpOutcome>
    suspend fun resendVerificationEmail(email: String): Result<Unit>
    suspend fun sendPasswordResetEmail(email: String): Result<Unit>
    suspend fun verifyOtp(email: String, otp: String): Result<Unit>
    suspend fun resetPassword(email: String, newPassword: String): Result<Unit>
    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit>
    suspend fun deleteAccount(): Result<Unit>
    fun getCurrentUser(): Flow<User?>
    fun currentUserSnapshot(): User? = null
    fun isAuthInitialized(): Flow<Boolean> = flowOf(true)
    suspend fun signOut(): Result<Unit>
}
