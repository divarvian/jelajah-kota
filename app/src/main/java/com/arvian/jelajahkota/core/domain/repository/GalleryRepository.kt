package com.arvian.jelajahkota.core.domain.repository

import com.arvian.jelajahkota.core.domain.model.VisitorPhoto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface GalleryRepository {
    fun getPhotosForPlace(placeId: String): Flow<List<VisitorPhoto>>
    fun hasMorePhotosForPlace(placeId: String): Flow<Boolean> = flowOf(false)
    suspend fun refreshPhotosForPlace(placeId: String) = Unit
    suspend fun loadMorePhotosForPlace(placeId: String) = Unit
    suspend fun syncUploaderProfile(userId: String, fullName: String, avatarUrl: String?) = Unit
    suspend fun uploadPhoto(
        placeId: String,
        bytes: ByteArray,
        declaredMimeType: String?,
        caption: String
    ): Result<VisitorPhoto>
    suspend fun updatePhotoCaption(photoId: String, caption: String): Result<VisitorPhoto>
    suspend fun deletePhoto(photo: VisitorPhoto): Result<Unit>
}
