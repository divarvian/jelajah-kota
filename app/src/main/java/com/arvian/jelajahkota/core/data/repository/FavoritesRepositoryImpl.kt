package com.arvian.jelajahkota.core.data.repository

import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.repository.FavoritesRepository
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FavoritesRepositoryImpl(
    private val placesRepository: PlacesRepository,
    private val sessionStore: UserSessionStore? = null
) : FavoritesRepository {

    private val favoritesByUser = MutableStateFlow(
        mapOf(DEFAULT_SCOPE to setOf("place_jodipan", "place_kayutangan", "place_malioboro"))
    )

    private fun currentScopeKey(): String? = when {
        sessionStore == null -> DEFAULT_SCOPE
        else -> sessionStore.currentUser.value?.id
    }

    override fun getFavoritePlaceIds(): Flow<Set<String>> =
        if (sessionStore == null) {
            favoritesByUser.map { it[DEFAULT_SCOPE].orEmpty() }
        } else {
            combine(sessionStore.currentUser, favoritesByUser) { user, byUser ->
                if (user == null) {
                    emptySet()
                } else {
                    byUser[user.id] ?: byUser[DEFAULT_SCOPE].orEmpty()
                }
            }
        }

    override fun getFavoritePlaces(): Flow<List<Place>> =
        combine(placesRepository.getPlaces(), getFavoritePlaceIds()) { places, ids ->
            places.filter { ids.contains(it.id) }
        }

    override fun isFavorite(placeId: String): Flow<Boolean> =
        getFavoritePlaceIds().map { ids -> ids.contains(placeId) }

    override suspend fun toggleFavorite(placeId: String): Result<Boolean> {
        val scopeKey = currentScopeKey()
            ?: return Result.failure(IllegalStateException("Silakan masuk terlebih dahulu untuk menyimpan favorit."))
        var isNowFavorite = false
        favoritesByUser.update { byUser ->
            val current = byUser[scopeKey] ?: if (scopeKey != DEFAULT_SCOPE) {
                byUser[DEFAULT_SCOPE].orEmpty()
            } else {
                emptySet()
            }
            val updated = if (current.contains(placeId)) {
                isNowFavorite = false
                current - placeId
            } else {
                isNowFavorite = true
                current + placeId
            }
            byUser + (scopeKey to updated)
        }
        return Result.success(isNowFavorite)
    }

    private companion object {
        const val DEFAULT_SCOPE = "_local_default"
    }
}
