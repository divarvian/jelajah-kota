package com.arvian.jelajahkota.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTab
import com.arvian.jelajahkota.di.AppContainer
import com.arvian.jelajahkota.feature.plans.DatePickerRoute
import com.arvian.jelajahkota.feature.plans.PlanConfirmationRoute
import com.arvian.jelajahkota.feature.plans.PlansViewModel
import com.arvian.jelajahkota.feature.plans.VisitPlanDetailRoute

private const val KEY_DRAFT_VISITORS = "plan_draft_visitors"
private const val KEY_DRAFT_NOTES = "plan_draft_notes"

internal fun NavGraphBuilder.plansNavGraph(
    navController: NavController,
    container: AppContainer,
    showMessage: (String) -> Unit
) {
    composable<DatePickerDestination> { backStackEntry ->
        val destination: DatePickerDestination = backStackEntry.toRoute()
        val plansViewModel: PlansViewModel = viewModel(
            factory = PlansViewModel.Factory(
                plansRepository = container.plansRepository,
                placesRepository = container.placesRepository,
                placeId = destination.placeId,
                initialStartEpochDay = destination.initialStartEpochDay,
                initialEndEpochDay = destination.initialEndEpochDay,
                initialVisitorCount = destination.initialVisitorCount,
                initialNotes = destination.initialNotes,
                authRepository = container.authRepository
            )
        )
        DatePickerRoute(
            viewModel = plansViewModel,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToConfirmation = { startEpochDay, endEpochDay ->
                val savedVisitors = backStackEntry.savedStateHandle.get<Int>(KEY_DRAFT_VISITORS)
                    ?: destination.initialVisitorCount
                val savedNotes = backStackEntry.savedStateHandle.get<String>(KEY_DRAFT_NOTES)
                    ?: destination.initialNotes
                navController.safeNavigate(
                    PlanConfirmationDestination(
                        placeId = destination.placeId,
                        startEpochDay = startEpochDay,
                        endEpochDay = endEpochDay,
                        initialVisitorCount = savedVisitors,
                        initialNotes = savedNotes
                    )
                )
            }
        )
    }

    composable<PlanConfirmationDestination> { backStackEntry ->
        val destination: PlanConfirmationDestination = backStackEntry.toRoute()
        val plansViewModel: PlansViewModel = viewModel(
            factory = PlansViewModel.Factory(
                plansRepository = container.plansRepository,
                placesRepository = container.placesRepository,
                placeId = destination.placeId,
                initialStartEpochDay = destination.startEpochDay,
                initialEndEpochDay = destination.endEpochDay,
                initialVisitorCount = destination.initialVisitorCount,
                initialNotes = destination.initialNotes,
                authRepository = container.authRepository
            )
        )
        PlanConfirmationRoute(
            viewModel = plansViewModel,
            onNavigateBack = { visitorCount, notes ->
                // Persist visitor count & notes back to DatePicker so user never loses typed text.
                navController.previousBackStackEntry?.savedStateHandle?.set(KEY_DRAFT_VISITORS, visitorCount)
                navController.previousBackStackEntry?.savedStateHandle?.set(KEY_DRAFT_NOTES, notes)
                navController.safePopBackStack()
            },
            onPlanConfirmed = {
                showMessage("Rencana kunjungan berhasil dijadwalkan!")
                navController.navigateToMainTab(
                    coordinator = container.mainShellCoordinator,
                    tab = JelajahKotaTab.JADWALKAN
                )
            }
        )
    }

    composable<VisitPlanDetailDestination> { backStackEntry ->
        val destination: VisitPlanDetailDestination = backStackEntry.toRoute()
        val plansViewModel: PlansViewModel = viewModel(
            factory = PlansViewModel.Factory(
                plansRepository = container.plansRepository,
                placesRepository = container.placesRepository,
                authRepository = container.authRepository
            )
        )
        VisitPlanDetailRoute(
            planId = destination.planId,
            viewModel = plansViewModel,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToPlaceDetail = { placeId ->
                navController.safeNavigate(PlaceDetailDestination(placeId = placeId))
            },
            onShowMessage = showMessage
        )
    }
}
