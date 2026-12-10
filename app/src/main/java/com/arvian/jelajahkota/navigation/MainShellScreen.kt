package com.arvian.jelajahkota.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaBottomNavBar
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTab
import com.arvian.jelajahkota.di.AppContainer
import com.arvian.jelajahkota.feature.favorites.FavoritesRoute
import com.arvian.jelajahkota.feature.favorites.FavoritesViewModel
import com.arvian.jelajahkota.feature.places.ExploreRoute
import com.arvian.jelajahkota.feature.places.ExploreViewModel
import com.arvian.jelajahkota.feature.places.HomeRoute
import com.arvian.jelajahkota.feature.places.HomeViewModel
import com.arvian.jelajahkota.feature.plans.PlansListRoute
import com.arvian.jelajahkota.feature.plans.PlansViewModel
import com.arvian.jelajahkota.feature.profile.ProfileRoute
import com.arvian.jelajahkota.feature.profile.ProfileViewModel

/**
 * Unified top-level shell hosting the 5 bottom navigation tabs inside a single Material 3
 * [Scaffold]. Keeping the [JelajahKotaBottomNavBar] physically attached to this destination
 * guarantees seamless Android 16 Predictive Back transitions when returning from fullscreen
 * detail routes, preserves ViewModel & scroll state across all 5 tabs with zero loading-spinner
 * flicker, and eliminates NavHost popUpTo/saveState tab-trapping bugs.
 */
@Composable
internal fun MainShellScreen(
    container: AppContainer,
    navController: NavController,
    showMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    showSnackbar: (AppSnackbarRequest) -> Unit = { showMessage(it.message) }
) {
    val coordinator = container.mainShellCoordinator
    val selectedTab by coordinator.selectedTab.collectAsStateWithLifecycle()
    val pendingExploreFilter by coordinator.pendingExploreFilter.collectAsStateWithLifecycle()
    val saveableStateHolder = rememberSaveableStateHolder()

    val homeFactory = remember(container) {
        HomeViewModel.Factory(
            placesRepository = container.placesRepository,
            profileRepository = container.profileRepository,
            locationProvider = container.locationProvider,
            preferencesRepository = container.preferencesRepository,
            plansRepository = container.plansRepository,
            planReminderScheduler = container.planReminderScheduler,
            galleryRepository = container.galleryRepository
        )
    }
    val exploreFactory = remember(container) {
        ExploreViewModel.Factory(
            placesRepository = container.placesRepository,
            locationProvider = container.locationProvider,
            preferencesRepository = container.preferencesRepository,
            authRepository = container.authRepository
        )
    }
    val plansFactory = remember(container) {
        PlansViewModel.Factory(
            plansRepository = container.plansRepository,
            placesRepository = container.placesRepository,
            authRepository = container.authRepository
        )
    }
    val favoritesFactory = remember(container) {
        FavoritesViewModel.Factory(
            favoritesRepository = container.favoritesRepository,
            authRepository = container.authRepository
        )
    }
    val profileFactory = remember(container) { createProfileFactory(container) }

    val homeViewModel: HomeViewModel = viewModel(factory = homeFactory)
    val exploreViewModel: ExploreViewModel = viewModel(factory = exploreFactory)
    val plansListViewModel: PlansViewModel = viewModel(factory = plansFactory)
    val favoritesViewModel: FavoritesViewModel = viewModel(factory = favoritesFactory)
    val profileViewModel: ProfileViewModel = viewModel(factory = profileFactory)

    LaunchedEffect(pendingExploreFilter) {
        val request = pendingExploreFilter ?: return@LaunchedEffect
        exploreViewModel.applyExternalFilter(
            query = request.query,
            city = request.city,
            category = request.category,
            sortOptionName = request.sortOptionName,
            autoFocusSearch = request.autoFocusSearch
        )
        coordinator.consumeExploreFilter(request.requestId)
    }

    MainShellBackHandler(
        selectedTab = selectedTab,
        onReturnToHome = { coordinator.selectTab(JelajahKotaTab.BERANDA) }
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            JelajahKotaBottomNavBar(
                selectedTab = selectedTab,
                onTabSelected = coordinator::selectTab
            )
        }
    ) { innerPadding ->
        val bottomBarPadding = innerPadding.calculateBottomPadding()

        AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                (fadeIn(
                    animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
                ) togetherWith fadeOut(
                    animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing)
                )).using(null)
            },
            label = "MainShellTabTransition"
        ) { tab ->
            saveableStateHolder.SaveableStateProvider(key = tab) {
                when (tab) {
                    JelajahKotaTab.BERANDA -> HomeRoute(
                        viewModel = homeViewModel,
                        bottomContentPadding = bottomBarPadding,
                        reselectEvents = coordinator.reselectEvents,
                        onNavigateToPlaceDetail = { placeId ->
                            navController.safeNavigate(PlaceDetailDestination(placeId = placeId))
                        },
                        onNavigateToCommunityGallery = {
                            navController.safeNavigate(CommunityGalleryDestination())
                        },
                        onNavigateToPlans = {
                            coordinator.selectTab(JelajahKotaTab.JADWALKAN)
                        },
                        onNavigateToSettings = {
                            navController.safeNavigate(SettingsDestination)
                        },
                        onNavigateToSignIn = {
                            navController.safeNavigate(SignInDestination())
                        },
                        onNavigateToProfile = {
                            coordinator.selectTab(JelajahKotaTab.PROFILE)
                        },
                        onShowSnackbar = showSnackbar,
                        onNavigateToExplore = { query, city, category, sortOptionName, autoFocusSearch ->
                            exploreViewModel.applyExternalFilter(
                                query = query,
                                city = city,
                                category = category,
                                sortOptionName = sortOptionName,
                                autoFocusSearch = autoFocusSearch
                            )
                            coordinator.selectTab(JelajahKotaTab.EKSPLORASI)
                        }
                    )

                    JelajahKotaTab.EKSPLORASI -> ExploreRoute(
                        viewModel = exploreViewModel,
                        bottomContentPadding = bottomBarPadding,
                        reselectEvents = coordinator.reselectEvents,
                        onShowMessage = showMessage,
                        onShowSnackbar = showSnackbar,
                        onAddPlaceClick = {
                            navController.safeNavigate(PlaceFormDestination(placeId = null))
                        },
                        onNavigateToPlaceDetail = { placeId ->
                            navController.safeNavigate(PlaceDetailDestination(placeId = placeId))
                        }
                    )

                    JelajahKotaTab.JADWALKAN -> PlansListRoute(
                        viewModel = plansListViewModel,
                        bottomContentPadding = bottomBarPadding,
                        reselectEvents = coordinator.reselectEvents,
                        onNavigateToPlaceDetail = { placeId ->
                            navController.safeNavigate(PlaceDetailDestination(placeId = placeId))
                        },
                        onNavigateToPlanDetail = { planId ->
                            navController.safeNavigate(VisitPlanDetailDestination(planId = planId))
                        },
                        onNavigateToSchedulePlace = { placeId ->
                            navController.safeNavigate(DatePickerDestination(placeId = placeId))
                        },
                        onNavigateToExplore = {
                            exploreViewModel.applyExternalFilter()
                            coordinator.selectTab(JelajahKotaTab.EKSPLORASI)
                        },
                        onNavigateToSignIn = {
                            navController.safeNavigate(SignInDestination())
                        },
                        onShowMessage = showMessage,
                        onShowSnackbar = showSnackbar
                    )

                    JelajahKotaTab.FAVORIT -> FavoritesRoute(
                        viewModel = favoritesViewModel,
                        bottomContentPadding = bottomBarPadding,
                        reselectEvents = coordinator.reselectEvents,
                        onNavigateToPlaceDetail = { placeId ->
                            navController.safeNavigate(PlaceDetailDestination(placeId = placeId))
                        },
                        onNavigateToExplore = {
                            exploreViewModel.applyExternalFilter()
                            coordinator.selectTab(JelajahKotaTab.EKSPLORASI)
                        },
                        onNavigateToSignIn = {
                            navController.safeNavigate(SignInDestination())
                        },
                        onShowMessage = showMessage,
                        onShowSnackbar = showSnackbar
                    )

                    JelajahKotaTab.PROFILE -> ProfileRoute(
                        viewModel = profileViewModel,
                        bottomContentPadding = bottomBarPadding,
                        reselectEvents = coordinator.reselectEvents,
                        onNavigateToSignIn = {
                            navController.safeNavigate(SignInDestination())
                        },
                        onNavigateToEditProfile = {
                            navController.safeNavigate(EditProfileDestination)
                        },
                        onNavigateToAvatarUpload = {
                            navController.safeNavigate(AvatarUploadDestination)
                        },
                        onNavigateToSettings = {
                            navController.safeNavigate(SettingsDestination)
                        },
                        onNavigateToFavorites = {
                            coordinator.selectTab(JelajahKotaTab.FAVORIT)
                        },
                        onNavigateToPlans = {
                            coordinator.selectTab(JelajahKotaTab.JADWALKAN)
                        },
                        onNavigateToMyReviews = {
                            navController.safeNavigate(MyReviewsDestination)
                        },
                        onNavigateToCommunityGallery = {
                            navController.safeNavigate(CommunityGalleryDestination())
                        },
                        onNavigateToManagePlaces = {
                            navController.safeNavigate(ManagePlacesDestination)
                        },
                        onShowMessage = showMessage,
                        onShowSnackbar = showSnackbar,
                        onSignedOut = {
                            showMessage("Berhasil keluar dari akun.")
                            coordinator.resetToHome()
                            navController.safeNavigate(SignInDestination()) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainShellBackHandler(
    selectedTab: JelajahKotaTab,
    onReturnToHome: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    BackHandler(
        enabled = lifecycleState.isAtLeast(Lifecycle.State.RESUMED) &&
            selectedTab != JelajahKotaTab.BERANDA,
        onBack = onReturnToHome
    )
}
