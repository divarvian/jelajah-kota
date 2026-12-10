package com.arvian.jelajahkota.core.data.supabase.repository

import com.arvian.jelajahkota.core.data.supabase.ImageUploadValidator
import com.arvian.jelajahkota.core.data.supabase.SupabaseErrorMapper
import com.arvian.jelajahkota.core.data.supabase.dto.ProfileAvatarUpdateDto
import com.arvian.jelajahkota.core.data.supabase.dto.ProfileDto
import com.arvian.jelajahkota.core.data.supabase.dto.ProfileUpdateDto
import com.arvian.jelajahkota.core.data.supabase.dto.SupabaseMappers
import com.arvian.jelajahkota.core.data.supabase.dto.SupabaseMappers.toDomain
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.repository.ProfileRepository
import com.arvian.jelajahkota.core.domain.validation.ProfileValidator
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Column-safe Supabase [ProfileRepository]:
 * - Uses explicit UPDATE DTOs (never writes protected `email` column)
 * - Deletes previous avatar objects from Storage after replacement or removal (zero storage leak)
 * - Rolls back newly uploaded avatar object if DB update fails
 * - Notifies [onProfileUpdated] so live author caches across reviews & gallery refresh immediately
 */
class SupabaseProfileRepositoryImpl(
    private val client: SupabaseClient,
    private val authRepository: SupabaseAuthRepositoryImpl,
    private val onProfileUpdated: (suspend (User) -> Unit)? = null
) : ProfileRepository {

    override fun getProfile(): Flow<User?> = authRepository.getCurrentUser()

    override suspend fun updateProfile(
        fullName: String,
        phone: String,
        city: String,
        bio: String,
        birthDate: String,
        gender: String
    ): Result<User> {
        val (validated, errors) = ProfileValidator.validate(
            fullName = fullName,
            phone = phone,
            city = city,
            bio = bio,
            birthDate = birthDate,
            gender = gender
        )
        if (validated == null) {
            return Result.failure(IllegalArgumentException(errors.firstErrorMessage ?: "Data profil tidak valid."))
        }
        val activeUser = authRepository.currentUserOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu untuk mengubah profil."))

        val payload = ProfileUpdateDto(
            fullName = validated.fullName,
            phone = validated.phone,
            city = validated.city,
            bio = validated.bio,
            birthDate = validated.birthDateIso,
            gender = validated.genderCode
        )

        return try {
            val saved = client.from("profiles")
                .update(payload) {
                    select()
                    filter { eq("id", activeUser.id) }
                }
                .decodeSingle<ProfileDto>()
                .toDomain(isAdmin = activeUser.isAdmin)
            authRepository.updateCachedUser(saved)
            runCatching { onProfileUpdated?.invoke(saved) }
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(SupabaseErrorMapper.toUserMessage(e, "Gagal menyimpan profil."))
            )
        }
    }

    override suspend fun updateAvatar(avatarUri: String): Result<User> {
        val activeUser = authRepository.currentUserOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        val extractedPath = SupabaseMappers.extractStoragePathFromPublicUrl(avatarUri, AVATARS_BUCKET)
        return persistAvatar(activeUser, newUrl = avatarUri, newStoragePath = extractedPath)
    }

    override suspend fun uploadAvatar(bytes: ByteArray, declaredMimeType: String?): Result<User> {
        val activeUser = authRepository.currentUserOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu untuk mengganti foto profil."))

        val validated = ImageUploadValidator.validate(
            bytes = bytes,
            declaredMimeType = declaredMimeType,
            maxBytes = ImageUploadValidator.MAX_AVATAR_BYTES
        ).getOrElse { return Result.failure(it) }

        val newStoragePath = "${activeUser.id}/avatar_${System.currentTimeMillis()}.${validated.extension}"
        val bucket = client.storage.from(AVATARS_BUCKET)
        var uploaded = false

        return try {
            bucket.upload(path = newStoragePath, data = validated.bytes) {
                upsert = true
                contentType = ContentType.parse(validated.mimeType)
            }
            uploaded = true
            val publicUrl = bucket.publicUrl(newStoragePath)
            val result = persistAvatar(
                activeUser = activeUser,
                newUrl = publicUrl,
                newStoragePath = newStoragePath
            )
            if (result.isFailure) {
                withContext(NonCancellable) {
                    runCatching { bucket.delete(newStoragePath) }
                }
            } else {
                withContext(NonCancellable) {
                    deletePreviousAvatarIfDifferent(activeUser, keepPath = newStoragePath)
                }
            }
            result
        } catch (e: CancellationException) {
            if (uploaded) {
                withContext(NonCancellable) {
                    runCatching { bucket.delete(newStoragePath) }
                }
            }
            throw e
        } catch (e: Throwable) {
            if (uploaded) {
                withContext(NonCancellable) {
                    runCatching { bucket.delete(newStoragePath) }
                }
            }
            Result.failure(
                IllegalStateException(SupabaseErrorMapper.toUserMessage(e, "Gagal mengunggah foto profil."))
            )
        }
    }

    override suspend fun removeAvatar(): Result<User> {
        val activeUser = authRepository.currentUserOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))

        val result = persistAvatar(activeUser = activeUser, newUrl = null, newStoragePath = null)
        if (result.isSuccess) {
            deletePreviousAvatarIfDifferent(activeUser, keepPath = null)
        }
        return result
    }

    private suspend fun persistAvatar(
        activeUser: User,
        newUrl: String?,
        newStoragePath: String?
    ): Result<User> {
        return try {
            val saved = client.from("profiles")
                .update(
                    ProfileAvatarUpdateDto(
                        avatarUrl = newUrl,
                        avatarStoragePath = newStoragePath
                    )
                ) {
                    select()
                    filter { eq("id", activeUser.id) }
                }
                .decodeSingle<ProfileDto>()
                .toDomain(isAdmin = activeUser.isAdmin)
            authRepository.updateCachedUser(saved)
            runCatching { onProfileUpdated?.invoke(saved) }
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(SupabaseErrorMapper.toUserMessage(e, "Gagal memperbarui foto profil."))
            )
        }
    }

    private suspend fun deletePreviousAvatarIfDifferent(activeUser: User, keepPath: String?) {
        val oldPath = activeUser.avatarStoragePath?.takeIf { it.isNotBlank() }
            ?: SupabaseMappers.extractStoragePathFromPublicUrl(activeUser.avatarUrl, AVATARS_BUCKET)
            ?: return
        if (oldPath == keepPath) return
        if (!oldPath.startsWith("${activeUser.id}/")) return
        runCatching {
            client.storage.from(AVATARS_BUCKET).delete(oldPath)
        }
    }

    companion object {
        private const val AVATARS_BUCKET = "avatars"
    }
}
