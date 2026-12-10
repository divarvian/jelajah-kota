package com.arvian.jelajahkota.core.data.supabase.repository

import com.arvian.jelajahkota.core.common.dispatcher.DefaultDispatcherProvider
import com.arvian.jelajahkota.core.common.dispatcher.DispatcherProvider
import com.arvian.jelajahkota.core.data.supabase.SupabaseErrorMapper
import com.arvian.jelajahkota.core.data.supabase.dto.ProfileDto
import com.arvian.jelajahkota.core.data.supabase.dto.SupabaseMappers.toDomain
import com.arvian.jelajahkota.core.data.supabase.dto.UserRoleDto
import com.arvian.jelajahkota.core.domain.model.SignUpOutcome
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.validation.AuthValidator
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class SupabaseAuthRepositoryImpl(
    private val client: SupabaseClient,
    dispatchers: DispatcherProvider = DefaultDispatcherProvider(),
    private val onAccountDeleted: (suspend (String) -> Unit)? = null
) : AuthRepository {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val _currentUser = MutableStateFlow<User?>(null)
    private val _isAuthInitialized = MutableStateFlow(false)
    val currentUserState: Flow<User?> = _currentUser.asStateFlow()

    init {
        scope.launch {
            client.auth.sessionStatus.collect { status ->
                when (status) {
                    is SessionStatus.Authenticated -> {
                        val authUser = status.session.user ?: client.auth.currentUserOrNull()
                        _currentUser.value = authUser?.let { loadOrBuildUser(it) }
                        _isAuthInitialized.value = true
                    }
                    is SessionStatus.NotAuthenticated -> {
                        _currentUser.value = null
                        _isAuthInitialized.value = true
                    }
                    is SessionStatus.RefreshFailure -> {
                        _isAuthInitialized.value = true
                    }
                    else -> Unit
                }
            }
        }
    }

    internal fun updateCachedUser(user: User?) {
        _currentUser.value = user
    }

    internal fun currentUserIdOrNull(): String? =
        client.auth.currentUserOrNull()?.id ?: _currentUser.value?.id

    internal fun currentUserOrNull(): User? = _currentUser.value

    private suspend fun loadOrBuildUser(authUser: UserInfo): User {
        val fallback = userFromAuthInfo(authUser)
        val isAdmin = runCatching {
            client.from("user_roles")
                .select {
                    filter {
                        eq("user_id", authUser.id)
                        eq("role", "admin")
                    }
                }
                .decodeSingleOrNull<UserRoleDto>() != null
        }.getOrDefault(false)
        return try {
            val remote = client.from("profiles")
                .select {
                    filter { eq("id", authUser.id) }
                }
                .decodeSingleOrNull<ProfileDto>()
            remote?.toDomain(isAdmin = isAdmin) ?: fallback.copy(isAdmin = isAdmin)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            fallback.copy(isAdmin = isAdmin)
        }
    }

    private fun userFromAuthInfo(authUser: UserInfo): User {
        val email = authUser.email.orEmpty()
        val metaName = authUser.userMetadata?.get("full_name")?.jsonPrimitive?.contentOrNull
        val fallbackName = email.substringBefore("@").ifBlank { "Penjelajah" }
        return User(
            id = authUser.id,
            fullName = metaName?.takeIf { it.isNotBlank() } ?: fallbackName,
            email = email,
            city = "",
            avatarResId = 0
        )
    }

    override suspend fun signIn(email: String, password: String): Result<User> {
        val trimmedEmail = email.trim()
        return try {
            client.auth.signInWith(Email) {
                this.email = trimmedEmail
                this.password = password
            }
            val authUser = client.auth.currentUserOrNull()
                ?: return Result.failure(IllegalStateException("Sesi akun tidak ditemukan setelah masuk."))
            val user = loadOrBuildUser(authUser)
            _currentUser.value = user
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal masuk. Periksa kembali email dan kata sandimu.")
                )
            )
        }
    }

    override suspend fun signUp(
        fullName: String,
        email: String,
        password: String
    ): Result<SignUpOutcome> {
        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim()
        return try {
            client.auth.signUpWith(Email) {
                this.email = trimmedEmail
                this.password = password
                data = buildJsonObject {
                    put("full_name", trimmedName)
                }
            }
            val session = client.auth.currentSessionOrNull()
            val authUser = session?.user ?: client.auth.currentUserOrNull()
            if (session != null && authUser != null) {
                val user = loadOrBuildUser(authUser).copy(fullName = trimmedName.ifBlank { "Penjelajah" })
                _currentUser.value = user
                Result.success(SignUpOutcome.SignedIn(user))
            } else {
                // Email confirmation enabled on server: return positive outcome (not failure)
                Result.success(SignUpOutcome.EmailConfirmationRequired(trimmedEmail))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(SupabaseErrorMapper.toUserMessage(e, "Gagal membuat akun baru."))
            )
        }
    }

    override suspend fun resendVerificationEmail(email: String): Result<Unit> {
        val trimmed = email.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Alamat email tidak boleh kosong."))
        }
        return try {
            client.auth.resendEmail(OtpType.Email.SIGNUP, trimmed)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal mengirim ulang email verifikasi.")
                )
            )
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            client.auth.resetPasswordForEmail(email.trim())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal mengirim kode reset kata sandi.")
                )
            )
        }
    }

    override suspend fun verifyOtp(email: String, otp: String): Result<Unit> {
        if (otp.length != 6 || !otp.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Kode OTP harus terdiri dari 6 digit angka."))
        }
        return try {
            client.auth.verifyEmailOtp(
                type = OtpType.Email.RECOVERY,
                email = email.trim(),
                token = otp
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Kode OTP salah atau telah kedaluwarsa.")
                )
            )
        }
    }

    override suspend fun resetPassword(email: String, newPassword: String): Result<Unit> {
        val passwordCheck = AuthValidator.evaluatePassword(newPassword)
        if (!passwordCheck.isValid) {
            return Result.failure(
                IllegalArgumentException(passwordCheck.firstErrorMessage ?: "Kata sandi tidak memenuhi syarat.")
            )
        }
        return try {
            client.auth.updateUser {
                password = newPassword
            }
            // Sign out recovery session so user explicitly signs in with their new password
            runCatching { client.auth.signOut() }
            _currentUser.value = null
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memperbarui kata sandi.")
                )
            )
        }
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        val activeUser = _currentUser.value
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        if (currentPassword.isBlank()) {
            return Result.failure(IllegalArgumentException("Kata sandi saat ini wajib diisi."))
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

        return try {
            // Re-authenticate first to verify current password ownership
            client.auth.signInWith(Email) {
                this.email = activeUser.email
                this.password = currentPassword
            }
            client.auth.updateUser {
                password = newPassword
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val raw = e.message.orEmpty().lowercase()
            val message = if (raw.contains("invalid login credentials") || raw.contains("invalid_credentials")) {
                "Kata sandi saat ini salah. Silakan periksa kembali."
            } else {
                SupabaseErrorMapper.toUserMessage(e, "Gagal mengubah kata sandi.")
            }
            Result.failure(IllegalStateException(message))
        }
    }

    override suspend fun deleteAccount(): Result<Unit> {
        val session = client.auth.currentSessionOrNull()
        val deletedUserId = currentUserIdOrNull()
        if (session == null || deletedUserId == null) {
            return Result.failure(IllegalStateException("Sesi login kamu telah berakhir. Silakan masuk kembali."))
        }

        return try {
            val response = client.functions.invoke(function = "delete-account")
            if (!response.status.isSuccess()) {
                return Result.failure(
                    IllegalStateException("Gagal menghapus akun. Coba lagi beberapa saat lagi.")
                )
            }
            runCatching { client.auth.signOut() }
            _currentUser.value = null
            runCatching { onAccountDeleted?.invoke(deletedUserId) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(
                        e,
                        "Gagal menghapus akun. Pastikan koneksi internet stabil dan coba lagi."
                    )
                )
            )
        }
    }

    override fun getCurrentUser(): Flow<User?> = _currentUser.asStateFlow()

    override fun currentUserSnapshot(): User? = _currentUser.value

    override fun isAuthInitialized(): Flow<Boolean> = _isAuthInitialized.asStateFlow()

    override suspend fun signOut(): Result<Unit> {
        return try {
            client.auth.signOut()
            _currentUser.value = null
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            _currentUser.value = null
            Result.failure(
                IllegalStateException(SupabaseErrorMapper.toUserMessage(e, "Gagal keluar dari akun."))
            )
        }
    }
}
