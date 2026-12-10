package com.arvian.jelajahkota.core.domain.repository

import com.arvian.jelajahkota.core.domain.model.GeocodingSuggestion
import com.arvian.jelajahkota.core.domain.model.ReverseGeocodingResult

interface GeocodingRepository {
    suspend fun searchPlaces(
        query: String,
        biasLatitude: Double? = null,
        biasLongitude: Double? = null
    ): Result<List<GeocodingSuggestion>>

    suspend fun reverseGeocode(
        latitude: Double,
        longitude: Double
    ): Result<ReverseGeocodingResult?>
}

object NoOpGeocodingRepository : GeocodingRepository {
    override suspend fun searchPlaces(
        query: String,
        biasLatitude: Double?,
        biasLongitude: Double?
    ): Result<List<GeocodingSuggestion>> = Result.success(emptyList())

    override suspend fun reverseGeocode(
        latitude: Double,
        longitude: Double
    ): Result<ReverseGeocodingResult?> = Result.success(null)
}
