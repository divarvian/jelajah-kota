package com.arvian.jelajahkota.navigation

import androidx.compose.runtime.State
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.arvian.jelajahkota.di.AppContainer
import com.arvian.jelajahkota.feature.onboarding.OnboardingRoute
import com.arvian.jelajahkota.feature.onboarding.OnboardingViewModel
import com.arvian.jelajahkota.feature.onboarding.SplashScreen

internal fun NavGraphBuilder.onboardingNavGraph(
    navController: NavController,
    container: AppContainer,
    splashReadyState: State<Boolean>,
    onSplashFinishedState: State<() -> Unit>
) {
    composable<SplashDestination> {
        SplashScreen(
            isReadyToProceed = splashReadyState.value,
            onSplashFinished = { onSplashFinishedState.value() }
        )
    }

    composable<OnboardingDestination> {
        val onboardingViewModel: OnboardingViewModel = viewModel(
            factory = OnboardingViewModel.Factory(container.preferencesRepository)
        )
        OnboardingRoute(
            viewModel = onboardingViewModel,
            onNavigateToMain = {
                container.mainShellCoordinator.resetToHome()
                navController.safeNavigate(MainShellDestination) {
                    popUpTo(OnboardingDestination) { inclusive = true }
                }
            },
            onNavigateToSignIn = {
                // Pop Onboarding from backstack so SignIn never navigates back to Onboarding.
                // Onboarding remains incomplete until user authenticates or continues as Guest.
                navController.safeNavigate(SignInDestination()) {
                    popUpTo(OnboardingDestination) { inclusive = true }
                }
            },
            onNavigateToSignUp = {
                navController.safeNavigate(SignUpDestination) {
                    popUpTo(OnboardingDestination) { inclusive = true }
                }
            }
        )
    }
}
