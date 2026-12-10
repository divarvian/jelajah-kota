package com.arvian.jelajahkota.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.arvian.jelajahkota.di.AppContainer
import com.arvian.jelajahkota.feature.gallery.PlaceGalleryRoute
import com.arvian.jelajahkota.feature.gallery.PlaceGalleryViewModel

internal fun NavGraphBuilder.galleryNavGraph(
    navController: NavController,
    container: AppContainer,
    showMessage: (String) -> Unit,
    showSnackbar: (AppSnackbarRequest) -> Unit = { showMessage(it.message) }
) {
    composable<PlaceGalleryDestination> { backStackEntry ->
        val destination: PlaceGalleryDestination = backStackEntry.toRoute()
        val galleryViewModel: PlaceGalleryViewModel = viewModel(
            factory = PlaceGalleryViewModel.Factory(
                galleryRepository = container.galleryRepository,
                placesRepository = container.placesRepository,
                authRepository = container.authRepository,
                placeId = destination.placeId
            )
        )
        val pendingAction by container.mainShellCoordinator.pendingPostAuthAction
            .collectAsStateWithLifecycle()

        PlaceGalleryRoute(
            viewModel = galleryViewModel,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToSignIn = { navController.safeNavigate(SignInDestination()) },
            pendingPostAuthAction = pendingAction,
            onSetPendingPostAuthAction = container.mainShellCoordinator::setPendingPostAuthAction,
            onConsumePendingPostAuthAction = container.mainShellCoordinator::consumePendingPostAuthAction,
            onShowMessage = showMessage,
            onShowSnackbar = showSnackbar
        )
    }

    composable<CommunityGalleryDestination> { backStackEntry ->
        val destination: CommunityGalleryDestination = backStackEntry.toRoute()
        val galleryViewModel: PlaceGalleryViewModel = viewModel(
            factory = PlaceGalleryViewModel.Factory(
                galleryRepository = container.galleryRepository,
                placesRepository = container.placesRepository,
                authRepository = container.authRepository,
                placeId = "",
                initialShowMineOnly = destination.showMineOnly
            )
        )
        val pendingAction by container.mainShellCoordinator.pendingPostAuthAction
            .collectAsStateWithLifecycle()

        PlaceGalleryRoute(
            viewModel = galleryViewModel,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToPlaceDetail = { placeId ->
                navController.safeNavigate(PlaceDetailDestination(placeId = placeId))
            },
            onNavigateToSignIn = { navController.safeNavigate(SignInDestination()) },
            pendingPostAuthAction = pendingAction,
            onSetPendingPostAuthAction = container.mainShellCoordinator::setPendingPostAuthAction,
            onConsumePendingPostAuthAction = container.mainShellCoordinator::consumePendingPostAuthAction,
            onShowMessage = showMessage,
            onShowSnackbar = showSnackbar
        )
    }
}
