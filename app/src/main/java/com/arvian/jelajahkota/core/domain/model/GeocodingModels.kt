package com.arvian.jelajahkota.core.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class GeocodingSuggestion(
    val id: String,
    val shortTitle: String,
    val addressLine: String,
    val district: String,
    val city: String,
    val displayName: String,
    val latitude: Double,
    val longitude: Double
)

@Immutable
data class ReverseGeocodingResult(
    val addressLine: String,
    val district: String,
    val city: String,
    val displayName: String
)
