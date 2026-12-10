package com.arvian.jelajahkota.core.data.supabase.repository

import com.arvian.jelajahkota.core.data.supabase.ImageUploadValidator
import com.arvian.jelajahkota.core.data.supabase.SupabaseErrorMapper
import com.arvian.jelajahkota.core.data.supabase.dto.SupabaseMappers.toDomain
import com.arvian.jelajahkota.core.data.supabase.dto.VisitorPhotoCaptionUpdateDto
import com.arvian.jelajahkota.core.data.supabase.dto.VisitorPhotoDto
import com.arvian.jelajahkota.core.data.supabase.dto.VisitorPhotoInsertDto
import com.arvian.jelajahkota.core.domain.model.VisitorPhoto
import com.arvian.jelajahkota.core.domain.repository.GalleryRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

/**
 * Full 3NF Supabase [GalleryRepository]:
 * - Joins live `author:public_profiles(full_name, avatar_url)`
 * - Supports explicit refresh & offset pagination ([PAGE_SIZE])
 * - Rolls back uploaded Storage objects if DB insert fails (zero orphan files)
 * - Supports owner-only caption editing (`GRANT UPDATE (caption)`)
 */
class SupabaseGalleryRepositoryImpl(
    private val client: SupabaseClient,
    private val authRepository: SupabaseAuthRepositoryImpl
) : GalleryRepository {

    private val allPhotos = MutableStateFlow<List<VisitorPhoto>>(emptyList())
    private val hasMoreAll = MutableStateFlow(true)
    private val loadedAll = MutableStateFlow(false)
    private val photosByPlace = MutableStateFlow<Map<String, List<VisitorPhoto>>>(emptyMap())
    private val hasMoreByPlace = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val loadedPlaces = MutableStateFlow<Set<String>>(emptySet())
    private val lastPartialDeleteWarning = AtomicReference<String?>(null)

    override fun getAllPhotos(): Flow<List<VisitorPhoto>> = allPhotos.asStateFlow()

    override fun hasMoreAllPhotos(): Flow<Boolean> = hasMoreAll.asStateFlow()

    override fun hasLoadedAllPhotos(): Flow<Boolean> = loadedAll.asStateFlow()

    override suspend fun refreshAllPhotos(): Result<Unit> {
        return try {
            val rows = client.from("visitor_photos")
                .select(columns = PHOTO_SELECT_COLUMNS) {
                    order("created_at", Order.DESCENDING)
                    range(0L, PAGE_SIZE.toLong()) // +1 sentinel
                }
                .decodeList<VisitorPhotoDto>()
            val hasMore = rows.size > PAGE_SIZE
            val items = rows.take(PAGE_SIZE).map { it.toDomain() }
            allPhotos.value = items
            hasMoreAll.value = hasMore
            loadedAll.value = true
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            loadedAll.value = true
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memuat galeri foto pengunjung.")
                )
            )
        }
    }

    override suspend fun loadMoreAllPhotos(): Result<Unit> {
        val existing = allPhotos.value
        if (!hasMoreAll.value) return Result.success(Unit)
        return try {
            val from = existing.size.toLong()
            val to = from + PAGE_SIZE.toLong()
            val rows = client.from("visitor_photos")
                .select(columns = PHOTO_SELECT_COLUMNS) {
                    order("created_at", Order.DESCENDING)
                    range(from, to)
                }
                .decodeList<VisitorPhotoDto>()
            val hasMore = rows.size > PAGE_SIZE
            allPhotos.value = (existing + rows.take(PAGE_SIZE).map { it.toDomain() }).distinctBy { it.id }
            hasMoreAll.value = hasMore
            loadedAll.value = true
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memuat foto lainnya.")
                )
            )
        }
    }

    override fun consumePartialDeleteWarning(): String? = lastPartialDeleteWarning.getAndSet(null)

    override fun getPhotosForPlace(placeId: String): Flow<List<VisitorPhoto>> =
        photosByPlace.map { it[placeId].orEmpty() }

    override fun hasMorePhotosForPlace(placeId: String): Flow<Boolean> =
        hasMoreByPlace.map { it[placeId] == true }

    override fun hasLoadedPhotosForPlace(placeId: String): Flow<Boolean> =
        loadedPlaces.map { placeId in it }

    override suspend fun refreshPhotosForPlace(placeId: String): Result<Unit> {
        if (placeId.isBlank()) return Result.success(Unit)
        return try {
            val rows = client.from("visitor_photos")
                .select(columns = PHOTO_SELECT_COLUMNS) {
                    filter { eq("place_id", placeId) }
                    order("created_at", Order.DESCENDING)
                    range(0L, PAGE_SIZE.toLong()) // +1 sentinel
                }
                .decodeList<VisitorPhotoDto>()
            val hasMore = rows.size > PAGE_SIZE
            val items = rows.take(PAGE_SIZE).map { it.toDomain() }
            photosByPlace.update { current -> current + (placeId to items) }
            hasMoreByPlace.update { current -> current + (placeId to hasMore) }
            loadedPlaces.update { it + placeId }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            loadedPlaces.update { it + placeId }
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memuat galeri foto pengunjung.")
                )
            )
        }
    }

    override suspend fun loadMorePhotosForPlace(placeId: String): Result<Unit> {
        if (placeId.isBlank()) return Result.success(Unit)
        val existing = photosByPlace.value[placeId].orEmpty()
        if (hasMoreByPlace.value[placeId] == false) return Result.success(Unit)
        return try {
            val from = existing.size.toLong()
            val to = from + PAGE_SIZE.toLong()
            val rows = client.from("visitor_photos")
                .select(columns = PHOTO_SELECT_COLUMNS) {
                    filter { eq("place_id", placeId) }
                    order("created_at", Order.DESCENDING)
                    range(from, to)
                }
                .decodeList<VisitorPhotoDto>()
            val hasMore = rows.size > PAGE_SIZE
            val merged = (existing + rows.take(PAGE_SIZE).map { it.toDomain() }).distinctBy { it.id }
            photosByPlace.update { current -> current + (placeId to merged) }
            hasMoreByPlace.update { current -> current + (placeId to hasMore) }
            loadedPlaces.update { it + placeId }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memuat foto lainnya.")
                )
            )
        }
    }

    override suspend fun purgeCachedUserPhotos(userId: String) {
        if (userId.isBlank()) return
        allPhotos.update { list -> list.filterNot { it.userId == userId } }
        photosByPlace.update { current ->
            current.mapValues { (_, list) -> list.filterNot { it.userId == userId } }
        }
    }

    override suspend fun syncUploaderProfile(userId: String, fullName: String, avatarUrl: String?) {
        if (userId.isBlank()) return
        val cleanName = fullName.ifBlank { "Penjelajah" }
        val cleanAvatar = avatarUrl?.takeIf { it.isNotBlank() }
        allPhotos.update { list ->
            list.map { photo ->
                if (photo.userId == userId) {
                    photo.copy(uploaderName = cleanName, uploaderAvatarUrl = cleanAvatar)
                } else {
                    photo
                }
            }
        }
        photosByPlace.update { current ->
            current.mapValues { (_, list) ->
                list.map { photo ->
                    if (photo.userId == userId) {
                        photo.copy(uploaderName = cleanName, uploaderAvatarUrl = cleanAvatar)
                    } else {
                        photo
                    }
                }
            }
        }
    }

    override suspend fun uploadPhoto(
        placeId: String,
        bytes: ByteArray,
        declaredMimeType: String?,
        caption: String
    ): Result<VisitorPhoto> {
        val activeUser = authRepository.currentUserOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu untuk mengunggah foto."))

        val validated = ImageUploadValidator.validate(
            bytes = bytes,
            declaredMimeType = declaredMimeType,
            maxBytes = ImageUploadValidator.MAX_GALLERY_BYTES
        ).getOrElse { return Result.failure(it) }

        val storagePath = "${activeUser.id}/$placeId/${UUID.randomUUID()}.${validated.extension}"
        val bucket = client.storage.from(GALLERY_BUCKET)
        var uploaded = false

        return try {
            bucket.upload(path = storagePath, data = validated.bytes) {
                upsert = false
                contentType = ContentType.parse(validated.mimeType)
            }
            uploaded = true
            val publicUrl = bucket.publicUrl(storagePath)

            val insertPayload = VisitorPhotoInsertDto(
                placeId = placeId,
                userId = activeUser.id,
                storagePath = storagePath,
                imageUrl = publicUrl,
                caption = caption.trim().take(VisitorPhoto.MAX_CAPTION_LENGTH),
                mimeType = validated.mimeType,
                fileSizeBytes = validated.bytes.size
            )

            val saved = client.from("visitor_photos")
                .insert(insertPayload) { select(columns = PHOTO_SELECT_COLUMNS) }
                .decodeSingle<VisitorPhotoDto>()
                .toDomain()
                .let { mapped ->
                    if (mapped.uploaderName == "Penjelajah" && activeUser.fullName.isNotBlank()) {
                        mapped.copy(
                            uploaderName = activeUser.fullName,
                            uploaderAvatarUrl = activeUser.avatarUrl
                        )
                    } else {
                        mapped
                    }
                }

            allPhotos.update { current ->
                listOf(saved) + current.filterNot { it.id == saved.id }
            }
            photosByPlace.update { current ->
                val updatedList = listOf(saved) + current[placeId].orEmpty().filterNot { it.id == saved.id }
                current + (placeId to updatedList)
            }
            loadedPlaces.update { it + placeId }
            Result.success(saved)
        } catch (e: CancellationException) {
            if (uploaded) {
                withContext(NonCancellable) {
                    runCatching { bucket.delete(storagePath) }
                }
            }
            throw e
        } catch (e: Throwable) {
            if (uploaded) {
                // Compensating rollback so failed DB inserts never leave orphan Storage files
                withContext(NonCancellable) {
                    runCatching { bucket.delete(storagePath) }
                }
            }
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal mengunggah foto ke galeri.")
                )
            )
        }
    }

    override suspend fun updatePhotoCaption(photoId: String, caption: String): Result<VisitorPhoto> {
        val userId = authRepository.currentUserIdOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        val trimmed = caption.trim().take(VisitorPhoto.MAX_CAPTION_LENGTH)

        return try {
            val saved = client.from("visitor_photos")
                .update(VisitorPhotoCaptionUpdateDto(caption = trimmed)) {
                    select(columns = PHOTO_SELECT_COLUMNS)
                    filter {
                        eq("id", photoId)
                        eq("user_id", userId)
                    }
                }
                .decodeSingle<VisitorPhotoDto>()
                .toDomain()

            allPhotos.update { list ->
                list.map { existing -> if (existing.id == photoId) saved else existing }
            }
            photosByPlace.update { current ->
                current.mapValues { (_, list) ->
                    list.map { existing ->
                        if (existing.id == photoId) saved else existing
                    }
                }
            }
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(e, "Gagal memperbarui keterangan foto.")
                )
            )
        }
    }

    override suspend fun deletePhoto(photo: VisitorPhoto): Result<Unit> {
        val userId = authRepository.currentUserIdOrNull()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu."))
        if (photo.userId != userId) {
            return Result.failure(IllegalAccessException("Kamu hanya dapat menghapus foto milik sendiri."))
        }
        return try {
            client.from("visitor_photos").delete {
                filter {
                    eq("id", photo.id)
                    eq("user_id", userId)
                }
            }
            lastPartialDeleteWarning.set(null)
            if (photo.storagePath.isNotBlank()) {
                val storageResult = runCatching {
                    client.storage.from(GALLERY_BUCKET).delete(photo.storagePath)
                }
                if (storageResult.isFailure) {
                    val cause = storageResult.exceptionOrNull()
                    if (cause is CancellationException) throw cause
                    lastPartialDeleteWarning.set(
                        "Foto dihapus dari galeri, tetapi berkas lama di penyimpanan gagal dibersihkan."
                    )
                }
            }
            allPhotos.update { list -> list.filterNot { it.id == photo.id } }
            photosByPlace.update { current ->
                val updated = current[photo.placeId].orEmpty().filterNot { it.id == photo.id }
                current + (photo.placeId to updated)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(
                IllegalStateException(SupabaseErrorMapper.toUserMessage(e, "Gagal menghapus foto."))
            )
        }
    }

    companion object {
        const val PAGE_SIZE = 18
        private const val GALLERY_BUCKET = "visitor-photos"

        internal val PHOTO_SELECT_COLUMNS = Columns.raw(
            "id, place_id, user_id, storage_path, image_url, caption, mime_type, file_size_bytes, " +
                "created_at, updated_at, author:public_profiles(full_name, avatar_url), place:places(name)"
        )
    }
}
