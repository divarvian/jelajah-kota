package com.arvian.jelajahkota.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.arvian.jelajahkota.di.AppContainer
import com.arvian.jelajahkota.feature.places.PlaceDetailRoute
import com.arvian.jelajahkota.feature.places.PlaceDetailViewModel

internal fun NavGraphBuilder.placesNavGraph(
    navController: NavController,
    container: AppContainer,
    showMessage: (String) -> Unit = {},
    showSnackbar: (AppSnackbarRequest) -> Unit = { showMessage(it.message) }
) {
    composable<PlaceDetailDestination> { backStackEntry ->
        val destination: PlaceDetailDestination = backStackEntry.toRoute()
        val detailViewModel: PlaceDetailViewModel = viewModel(
            factory = PlaceDetailViewModel.Factory(
                placesRepository = container.placesRepository,
                favoritesRepository = container.favoritesRepository,
                reviewsRepository = container.reviewsRepository,
                authRepository = container.authRepository,
                placeId = destination.placeId,
                locationProvider = container.locationProvider,
                preferencesRepository = container.preferencesRepository,
                galleryRepository = container.galleryRepository
            )
        )
        val pendingAction by container.mainShellCoordinator.pendingPostAuthAction
            .collectAsStateWithLifecycle()

        PlaceDetailRoute(
            viewModel = detailViewModel,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToSchedule = {
                navController.safeNavigate(DatePickerDestination(placeId = destination.placeId))
            },
            onNavigateToReviews = { id ->
                navController.safeNavigate(ReviewsDestination(placeId = id))
            },
            onNavigateToGallery = { id ->
                navController.safeNavigate(PlaceGalleryDestination(placeId = id))
            },
            onNavigateToSignIn = {
                navController.safeNavigate(SignInDestination())
            },
            pendingPostAuthAction = pendingAction,
            onSetPendingPostAuthAction = container.mainShellCoordinator::setPendingPostAuthAction,
            onConsumePendingPostAuthAction = container.mainShellCoordinator::consumePendingPostAuthAction,
            onShowMessage = showMessage,
            onShowSnackbar = showSnackbar
        )
    }
}
