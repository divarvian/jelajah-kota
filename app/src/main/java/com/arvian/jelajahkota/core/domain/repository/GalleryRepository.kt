package com.arvian.jelajahkota.core.domain.repository

import com.arvian.jelajahkota.core.domain.model.VisitorPhoto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface GalleryRepository {
    fun getPhotosForPlace(placeId: String): Flow<List<VisitorPhoto>>
    fun hasMorePhotosForPlace(placeId: String): Flow<Boolean> = flowOf(false)
    fun hasLoadedPhotosForPlace(placeId: String): Flow<Boolean> = flowOf(true)
    suspend fun refreshPhotosForPlace(placeId: String): Result<Unit> = Result.success(Unit)
    suspend fun loadMorePhotosForPlace(placeId: String): Result<Unit> = Result.success(Unit)
    suspend fun syncUploaderProfile(userId: String, fullName: String, avatarUrl: String?) = Unit
    suspend fun purgeCachedUserPhotos(userId: String) = Unit
    suspend fun uploadPhoto(
        placeId: String,
        bytes: ByteArray,
        declaredMimeType: String?,
        caption: String
    ): Result<VisitorPhoto>
    suspend fun updatePhotoCaption(photoId: String, caption: String): Result<VisitorPhoto>
    suspend fun deletePhoto(photo: VisitorPhoto): Result<Unit>
}
