package com.arvian.jelajahkota.core.data.repository

import com.arvian.jelajahkota.core.domain.model.SignUpOutcome
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.validation.AuthValidator
import kotlinx.coroutines.flow.Flow

class AuthRepositoryImpl(
    private val sessionStore: UserSessionStore = UserSessionStore(),
    private val onAccountDeleted: (suspend (String) -> Unit)? = null
) : AuthRepository {

    private var localPassword: String? = null

    override suspend fun signIn(email: String, password: String): Result<User> {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Email dan kata sandi wajib diisi."))
        }
        if (!AuthValidator.isValidEmail(trimmedEmail)) {
            return Result.failure(IllegalArgumentException("Format alamat email tidak valid."))
        }

        val existing = sessionStore.currentUser.value
        val user = if (existing != null && existing.email.equals(trimmedEmail, ignoreCase = true)) {
            existing
        } else {
            val derivedName = trimmedEmail
                .substringBefore("@")
                .replace(Regex("[._-]+"), " ")
                .split(" ")
                .filter { it.isNotBlank() }
                .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
                .ifBlank { "Penjelajah" }

            User(
                id = "user_${trimmedEmail.lowercase().hashCode()}",
                fullName = derivedName,
                email = trimmedEmail,
                phone = "",
                city = "",
                bio = "",
                avatarResId = 0
            )
        }
        localPassword = password
        sessionStore.setUser(user)
        return Result.success(user)
    }

    override suspend fun signUp(
        fullName: String,
        email: String,
        password: String
    ): Result<SignUpOutcome> {
        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim()
        if (trimmedName.isBlank() || trimmedEmail.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Seluruh data pendaftaran wajib diisi."))
        }
        if (!AuthValidator.isValidEmail(trimmedEmail)) {
            return Result.failure(IllegalArgumentException("Format alamat email tidak valid."))
        }
        val passwordCheck = AuthValidator.evaluatePassword(password)
        if (!passwordCheck.isValid) {
            return Result.failure(
                IllegalArgumentException(passwordCheck.firstErrorMessage ?: "Kata sandi tidak memenuhi syarat.")
            )
        }

        val user = User(
            id = "user_${trimmedEmail.lowercase().hashCode()}",
            fullName = trimmedName,
            email = trimmedEmail,
            phone = "",
            city = "",
            bio = "",
            avatarResId = 0
        )
        localPassword = password
        sessionStore.setUser(user)
        return Result.success(SignUpOutcome.SignedIn(user))
    }

    override suspend fun resendVerificationEmail(email: String): Result<Unit> {
        val trimmed = email.trim()
        if (!AuthValidator.isValidEmail(trimmed)) {
            return Result.failure(IllegalArgumentException("Masukkan alamat email yang valid."))
        }
        return Result.success(Unit)
    }

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        val trimmedEmail = email.trim()
        if (!AuthValidator.isValidEmail(trimmedEmail)) {
            return Result.failure(IllegalArgumentException("Masukkan alamat email yang valid."))
        }
        return Result.success(Unit)
    }

    override suspend fun verifyOtp(email: String, otp: String): Result<Unit> {
        if (otp.length != 6 || !otp.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Kode OTP harus terdiri dari 6 digit angka."))
        }
        return Result.success(Unit)
    }

    override suspend fun resetPassword(email: String, newPassword: String): Result<Unit> {
        val passwordCheck = AuthValidator.evaluatePassword(newPassword)
        if (!passwordCheck.isValid) {
            return Result.failure(
                IllegalArgumentException(passwordCheck.firstErrorMessage ?: "Kata sandi tidak memenuhi syarat.")
            )
        }
        localPassword = newPassword
        sessionStore.setUser(null)
        return Result.success(Unit)
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        if (sessionStore.currentUser.value == null) {
            return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        }
        if (currentPassword.isBlank()) {
            return Result.failure(IllegalArgumentException("Kata sandi saat ini wajib diisi."))
        }
        if (localPassword != null && currentPassword != localPassword) {
            return Result.failure(IllegalArgumentException("Kata sandi saat ini salah."))
        }
        val passwordCheck = AuthValidator.evaluatePassword(newPassword)
        if (!passwordCheck.isValid) {
            return Result.failure(
                IllegalArgumentException(passwordCheck.firstErrorMessage ?: "Kata sandi baru tidak memenuhi syarat.")
            )
        }
        if (currentPassword == newPassword) {
            return Result.failure(IllegalArgumentException("Kata sandi baru harus berbeda dari kata sandi saat ini."))
        }
        localPassword = newPassword
        return Result.success(Unit)
    }

    override suspend fun deleteAccount(): Result<Unit> {
        val deletedUserId = sessionStore.currentUser.value?.id
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        localPassword = null
        sessionStore.setUser(null)
        runCatching { onAccountDeleted?.invoke(deletedUserId) }
        return Result.success(Unit)
    }

    override fun getCurrentUser(): Flow<User?> = sessionStore.currentUser

    override fun currentUserSnapshot(): User? = sessionStore.currentUser.value

    override suspend fun signOut(): Result<Unit> {
        sessionStore.setUser(null)
        return Result.success(Unit)
    }
}
