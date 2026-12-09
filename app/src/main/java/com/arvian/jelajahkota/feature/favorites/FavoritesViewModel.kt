package com.arvian.jelajahkota.feature.favorites

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.repository.FavoritesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class FavoritesUiState(
    val favoritePlaces: List<Place> = emptyList(),
    val searchQuery: String = "",
    val isLoggedIn: Boolean = true,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val recentlyRemovedPlace: Place? = null,
    val errorMessage: String? = null
) {
    val filteredPlaces: List<Place>
        get() = if (searchQuery.isBlank()) {
            favoritePlaces
        } else {
            val q = searchQuery.trim().lowercase()
            favoritePlaces.filter {
                it.name.lowercase().contains(q) ||
                    it.location.lowercase().contains(q) ||
                    it.city.lowercase().contains(q) ||
                    it.category.lowercase().contains(q)
            }
        }
}

class FavoritesViewModel(
    private val favoritesRepository: FavoritesRepository,
    private val authRepository: AuthRepository? = null
) : ViewModel() {

    private val initialLoggedIn = authRepository?.let { it.currentUserSnapshot() != null } ?: true

    private val _uiState = MutableStateFlow(
        FavoritesUiState(isLoggedIn = initialLoggedIn)
    )
    val uiState: StateFlow<FavoritesUiState> = _uiState.asStateFlow()

    init {
        loadFavorites()
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            try {
                val result = favoritesRepository.refresh()
                result.onFailure { error ->
                    _uiState.update {
                        it.copy(
                            errorMessage = error.message
                                ?: "Gagal memperbarui daftar favorit. Periksa koneksi internet Anda."
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun toggleFavorite(placeId: String) {
        val removedPlace = _uiState.value.favoritePlaces.firstOrNull { it.id == placeId }
        viewModelScope.launch {
            val result = favoritesRepository.toggleFavorite(placeId)
            result.fold(
                onSuccess = { isNowFavorite ->
                    if (!isNowFavorite && removedPlace != null) {
                        _uiState.update { it.copy(recentlyRemovedPlace = removedPlace) }
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(errorMessage = error.message ?: "Gagal memperbarui daftar favorit.")
                    }
                }
            )
        }
    }

    fun restoreFavorite(placeId: String) {
        if (_uiState.value.favoritePlaces.any { it.id == placeId }) return
        viewModelScope.launch {
            val result = favoritesRepository.toggleFavorite(placeId)
            result.onFailure { error ->
                _uiState.update {
                    it.copy(errorMessage = error.message ?: "Gagal mengembalikan ke favorit.")
                }
            }
        }
    }

    fun consumeRecentlyRemoved() {
        _uiState.update { it.copy(recentlyRemovedPlace = null) }
    }

    fun consumeErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun loadFavorites() {
        viewModelScope.launch {
            val authFlow = authRepository?.getCurrentUser()
            if (authFlow != null) {
                combine(
                    favoritesRepository.getFavoritePlaces(),
                    authFlow
                ) { list, user ->
                    Pair(if (user != null) list else emptyList(), user != null)
                }.collect { (list, loggedIn) ->
                    _uiState.update {
                        it.copy(favoritePlaces = list, isLoggedIn = loggedIn, isLoading = false)
                    }
                }
            } else {
                favoritesRepository.getFavoritePlaces().collect { list ->
                    _uiState.update {
                        it.copy(favoritePlaces = list, isLoggedIn = true, isLoading = false)
                    }
                }
            }
        }
    }

    class Factory(
        private val favoritesRepository: FavoritesRepository,
        private val authRepository: AuthRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FavoritesViewModel(favoritesRepository, authRepository) as T
        }
    }
}
