package com.arvian.jelajahkota.core.domain.validation

import com.arvian.jelajahkota.core.domain.model.Review

/**
 * Shared validation & verbal rating labels for review creation/editing across
 * ReviewsScreen, ReviewsViewModel, MyReviewsScreen, and MyReviewsViewModel.
 */
object ReviewValidator {

    fun validate(rating: Int, content: String): String? {
        val trimmed = content.trim()
        return when {
            rating !in 1..5 -> "Pilih rating bintang terlebih dahulu."
            trimmed.length < Review.MIN_CONTENT_LENGTH ->
                "Ulasan minimal ${Review.MIN_CONTENT_LENGTH} karakter."
            trimmed.length > Review.MAX_CONTENT_LENGTH ->
                "Ulasan maksimal ${Review.MAX_CONTENT_LENGTH} karakter."
            else -> null
        }
    }

    fun ratingLabel(rating: Int): String = when (rating) {
        1 -> "Sangat Buruk"
        2 -> "Kurang Memuaskan"
        3 -> "Cukup Baik"
        4 -> "Bagus"
        5 -> "Sangat Bagus"
        else -> "Ketuk bintang untuk memberi penilaian"
    }
}
