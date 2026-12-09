package com.arvian.jelajahkota.core.domain.repository

import com.arvian.jelajahkota.core.domain.model.AppSettings
import kotlinx.coroutines.flow.Flow

interface UserPreferencesRepository {
    fun isOnboardingCompleted(): Flow<Boolean>
    suspend fun setOnboardingCompleted(completed: Boolean)
    fun observeAppSettings(): Flow<AppSettings>
    fun cachedAppSettings(): AppSettings? = null
    suspend fun setLocationEnabled(enabled: Boolean)
    suspend fun setDarkModeEnabled(enabled: Boolean)
    suspend fun setPlanRemindersEnabled(enabled: Boolean)
    fun getRememberedEmail(): Flow<String?>
    suspend fun setRememberedEmail(email: String?)
}
