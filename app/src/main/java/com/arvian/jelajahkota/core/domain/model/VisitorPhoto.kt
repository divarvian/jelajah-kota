package com.arvian.jelajahkota.core.domain.model

import androidx.annotation.DrawableRes

data class VisitorPhoto(
    val id: String,
    val placeId: String,
    val placeName: String = "",
    val userId: String,
    val uploaderName: String,
    val uploaderAvatarUrl: String? = null,
    val storagePath: String = "",
    val imageUrl: String? = null,
    @param:DrawableRes val fallbackResId: Int = 0,
    val caption: String = "",
    val createdAtLabel: String = "",
    val isEdited: Boolean = false
) {
    companion object {
        const val MAX_CAPTION_LENGTH = 300
    }
}
