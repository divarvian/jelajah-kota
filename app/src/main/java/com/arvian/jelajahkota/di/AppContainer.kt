package com.arvian.jelajahkota.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.arvian.jelajahkota.core.common.dispatcher.DefaultDispatcherProvider
import com.arvian.jelajahkota.core.common.dispatcher.DispatcherProvider
import com.arvian.jelajahkota.core.common.location.AndroidLocationProvider
import com.arvian.jelajahkota.core.common.location.LocationProvider
import com.arvian.jelajahkota.core.common.notification.PlanReminderScheduler
import com.arvian.jelajahkota.core.common.notification.WorkManagerPlanReminderScheduler
import com.arvian.jelajahkota.core.data.preferences.UserPreferencesRepositoryImpl
import com.arvian.jelajahkota.core.data.repository.AuthRepositoryImpl
import com.arvian.jelajahkota.core.data.repository.FavoritesRepositoryImpl
import com.arvian.jelajahkota.core.data.repository.GalleryRepositoryImpl
import com.arvian.jelajahkota.core.data.repository.PlacesRepositoryImpl
import com.arvian.jelajahkota.core.data.repository.PlansRepositoryImpl
import com.arvian.jelajahkota.core.data.repository.ProfileRepositoryImpl
import com.arvian.jelajahkota.core.data.repository.ReviewsRepositoryImpl
import com.arvian.jelajahkota.core.data.repository.UserSessionStore
import com.arvian.jelajahkota.core.data.supabase.SupabaseClientProvider
import com.arvian.jelajahkota.core.data.supabase.SupabaseConfig
import com.arvian.jelajahkota.core.data.supabase.repository.SupabaseAuthRepositoryImpl
import com.arvian.jelajahkota.core.data.supabase.repository.SupabaseFavoritesRepositoryImpl
import com.arvian.jelajahkota.core.data.supabase.repository.SupabaseGalleryRepositoryImpl
import com.arvian.jelajahkota.core.data.supabase.repository.SupabasePlacesRepositoryImpl
import com.arvian.jelajahkota.core.data.supabase.repository.SupabasePlansRepositoryImpl
import com.arvian.jelajahkota.core.data.supabase.repository.SupabaseProfileRepositoryImpl
import com.arvian.jelajahkota.core.data.supabase.repository.SupabaseReviewsRepositoryImpl
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.repository.AuthRepository
import com.arvian.jelajahkota.core.domain.repository.FavoritesRepository
import com.arvian.jelajahkota.core.domain.repository.GalleryRepository
import com.arvian.jelajahkota.core.domain.repository.PlacesRepository
import com.arvian.jelajahkota.core.domain.repository.PlansRepository
import com.arvian.jelajahkota.core.domain.repository.ProfileRepository
import com.arvian.jelajahkota.core.domain.repository.ReviewsRepository
import com.arvian.jelajahkota.core.domain.repository.UserPreferencesRepository
import com.arvian.jelajahkota.navigation.MainShellCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

private val Context.userDataStore: DataStore<Preferences> by preferencesDataStore(name = "jelajahkota_preferences")

/**
 * Centralized manual Dependency Injection container for JelajahKota.
 * Automatically activates Supabase-backed repositories when `SUPABASE_URL` and
 * `SUPABASE_PUBLISHABLE_KEY` are configured in `.env` / `local.properties`,
 * falling back cleanly to local demo repositories otherwise.
 */
interface AppContainer {
    val dispatchers: DispatcherProvider
    val isSupabaseEnabled: Boolean
    val mainShellCoordinator: MainShellCoordinator
    val locationProvider: LocationProvider
    val geocodingRepository: com.arvian.jelajahkota.core.domain.repository.GeocodingRepository
    val planReminderScheduler: PlanReminderScheduler
    val preferencesRepository: UserPreferencesRepository
    val placesRepository: PlacesRepository
    val authRepository: AuthRepository
    val plansRepository: PlansRepository
    val favoritesRepository: FavoritesRepository
    val reviewsRepository: ReviewsRepository
    val profileRepository: ProfileRepository
    val galleryRepository: GalleryRepository
}

class DefaultAppContainer(context: Context) : AppContainer {

    private val appContext = context.applicationContext
    private val supabaseConfig = SupabaseConfig.fromBuildConfig()
    private val supabaseProvider = SupabaseClientProvider(supabaseConfig)
    private val localSessionStore = UserSessionStore()

    override val dispatchers: DispatcherProvider = DefaultDispatcherProvider()
    private val appScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    override val isSupabaseEnabled: Boolean = supabaseProvider.isConfigured

    override val mainShellCoordinator: MainShellCoordinator = MainShellCoordinator()

    override val locationProvider: LocationProvider by lazy {
        AndroidLocationProvider(appContext)
    }

    override val geocodingRepository: com.arvian.jelajahkota.core.domain.repository.GeocodingRepository by lazy {
        com.arvian.jelajahkota.core.data.location.NominatimGeocodingRepositoryImpl(dispatchers)
    }

    override val planReminderScheduler: PlanReminderScheduler by lazy {
        WorkManagerPlanReminderScheduler(appContext)
    }

    private suspend fun handleAccountDeleted(deletedUserId: String) {
        reviewsRepository.purgeCachedUserContent(deletedUserId)
        galleryRepository.purgeCachedUserPhotos(deletedUserId)
        placesRepository.refresh()
    }

    private val supabaseAuthRepo: SupabaseAuthRepositoryImpl by lazy {
        SupabaseAuthRepositoryImpl(
            client = supabaseProvider.client,
            dispatchers = dispatchers,
            onAccountDeleted = ::handleAccountDeleted
        )
    }

    override val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepositoryImpl(appContext.userDataStore)
    }

    override val placesRepository: PlacesRepository by lazy {
        if (isSupabaseEnabled) {
            SupabasePlacesRepositoryImpl(
                client = supabaseProvider.client,
                authRepository = supabaseAuthRepo,
                dispatchers = dispatchers
            )
        } else {
            PlacesRepositoryImpl()
        }
    }

    override val authRepository: AuthRepository by lazy {
        if (isSupabaseEnabled) {
            supabaseAuthRepo
        } else {
            AuthRepositoryImpl(
                sessionStore = localSessionStore,
                onAccountDeleted = ::handleAccountDeleted
            )
        }
    }

    override val plansRepository: PlansRepository by lazy {
        if (isSupabaseEnabled) {
            SupabasePlansRepositoryImpl(supabaseProvider.client, supabaseAuthRepo, dispatchers)
        } else {
            PlansRepositoryImpl(localSessionStore)
        }
    }

    override val favoritesRepository: FavoritesRepository by lazy {
        if (isSupabaseEnabled) {
            SupabaseFavoritesRepositoryImpl(
                supabaseProvider.client,
                placesRepository,
                supabaseAuthRepo,
                dispatchers
            )
        } else {
            FavoritesRepositoryImpl(placesRepository, localSessionStore)
        }
    }

    override val reviewsRepository: ReviewsRepository by lazy {
        if (isSupabaseEnabled) {
            SupabaseReviewsRepositoryImpl(
                client = supabaseProvider.client,
                authRepository = supabaseAuthRepo,
                onReviewsMutated = { placesRepository.refresh() },
                dispatchers = dispatchers
            )
        } else {
            ReviewsRepositoryImpl(localSessionStore)
        }
    }

    private suspend fun propagateLiveAuthorProfile(saved: User) {
        reviewsRepository.syncAuthorProfile(saved.id, saved.fullName, saved.avatarUrl)
        galleryRepository.syncUploaderProfile(saved.id, saved.fullName, saved.avatarUrl)
    }

    override val profileRepository: ProfileRepository by lazy {
        if (isSupabaseEnabled) {
            SupabaseProfileRepositoryImpl(
                client = supabaseProvider.client,
                authRepository = supabaseAuthRepo,
                onProfileUpdated = ::propagateLiveAuthorProfile
            )
        } else {
            ProfileRepositoryImpl(
                sessionStore = localSessionStore,
                context = appContext,
                onProfileUpdated = ::propagateLiveAuthorProfile
            )
        }
    }

    override val galleryRepository: GalleryRepository by lazy {
        if (isSupabaseEnabled) {
            SupabaseGalleryRepositoryImpl(supabaseProvider.client, supabaseAuthRepo)
        } else {
            GalleryRepositoryImpl(localSessionStore, appContext)
        }
    }

    init {
        // Keep WorkManager local H-1 & Hari-H plan reminders synchronized automatically
        appScope.launch {
            combine(
                plansRepository.getPlans(),
                authRepository.getCurrentUser(),
                preferencesRepository.observeAppSettings()
            ) { plans, user, settings ->
                val activePlans = if (user != null) {
                    plans.filter { it.status == com.arvian.jelajahkota.core.domain.model.VisitPlanStatus.PLANNED }
                } else {
                    emptyList()
                }
                val shouldSchedule = user != null &&
                    settings.planRemindersEnabled &&
                    planReminderScheduler.hasNotificationPermission()
                Pair(activePlans, shouldSchedule)
            }.collect { (activePlans, shouldSchedule) ->
                planReminderScheduler.syncReminders(activePlans, enabled = shouldSchedule)
            }
        }
    }
}
