package com.arvian.jelajahkota.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.arvian.jelajahkota.di.AppContainer
import com.arvian.jelajahkota.feature.places.ManagePlacesRoute
import com.arvian.jelajahkota.feature.places.ManagePlacesViewModel
import com.arvian.jelajahkota.feature.places.PlaceDetailRoute
import com.arvian.jelajahkota.feature.places.PlaceDetailViewModel
import com.arvian.jelajahkota.feature.places.PlaceFormRoute
import com.arvian.jelajahkota.feature.places.PlaceFormViewModel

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
            onNavigateToEditPlace = { id ->
                navController.safeNavigate(PlaceFormDestination(placeId = id))
            },
            onPlaceDeleted = { navController.safePopBackStack() },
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

    composable<ManagePlacesDestination> {
        val manageViewModel: ManagePlacesViewModel = viewModel(
            factory = ManagePlacesViewModel.Factory(
                placesRepository = container.placesRepository,
                authRepository = container.authRepository
            )
        )
        ManagePlacesRoute(
            viewModel = manageViewModel,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToPlaceDetail = { placeId ->
                navController.safeNavigate(PlaceDetailDestination(placeId = placeId))
            },
            onNavigateToCreatePlace = {
                navController.safeNavigate(PlaceFormDestination(placeId = null))
            },
            onNavigateToEditPlace = { placeId ->
                navController.safeNavigate(PlaceFormDestination(placeId = placeId))
            },
            onShowMessage = showMessage,
            onShowSnackbar = showSnackbar
        )
    }

    composable<PlaceFormDestination> { backStackEntry ->
        val destination: PlaceFormDestination = backStackEntry.toRoute()
        val formViewModel: PlaceFormViewModel = viewModel(
            factory = PlaceFormViewModel.Factory(
                placesRepository = container.placesRepository,
                authRepository = container.authRepository,
                placeId = destination.placeId,
                geocodingRepository = container.geocodingRepository,
                locationProvider = container.locationProvider
            )
        )
        PlaceFormRoute(
            viewModel = formViewModel,
            onNavigateBack = { navController.safePopBackStack() },
            onSaved = { msg ->
                showMessage(msg)
                navController.safePopBackStack()
            },
            onDeleted = { msg ->
                showMessage(msg)
                val poppedToDetail = navController.previousBackStackEntry?.destination?.let {
                    it.route?.contains("PlaceDetailDestination") == true
                } == true
                navController.safePopBackStack()
                if (poppedToDetail) {
                    navController.safePopBackStack()
                }
            },
            onShowMessage = showMessage
        )
    }
}
