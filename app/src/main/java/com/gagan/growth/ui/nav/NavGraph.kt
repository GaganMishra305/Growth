package com.gagan.growth.ui.nav

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gagan.growth.data.db.entity.ActionEntryEntity
import com.gagan.growth.ui.GrowthUiState
import com.gagan.growth.ui.GrowthViewModel
import com.gagan.growth.ui.analytics.AnalyticsScreen
import com.gagan.growth.ui.growth.DimensionDetailScreen
import com.gagan.growth.ui.growth.GoalDetailScreen
import com.gagan.growth.ui.growth.GrowthScreen
import com.gagan.growth.ui.history.HistoryScreen
import com.gagan.growth.ui.settings.SettingsScreen
import com.gagan.growth.ui.track.TrackScreen

@Composable
fun GrowthNavGraph(
    navController: NavHostController,
    paddingValues: PaddingValues,
    uiState: GrowthUiState,
    viewModel: GrowthViewModel,
    onOpenQuickLog: (goalId: Long?, dateEpochDay: Long?) -> Unit,
    onEditAction: (ActionEntryEntity) -> Unit,
    onDeleteActionWithUndo: (ActionEntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Growth,
        modifier = modifier.padding(paddingValues)
    ) {
        composable<Screen.Growth> {
            GrowthScreen(
                uiState = uiState,
                viewModel = viewModel,
                onNavigateToDimension = { id ->
                    navController.navigate(Screen.DimensionDetail(id))
                }
            )
        }
        composable<Screen.DimensionDetail> { entry ->
            val route = entry.toRoute<Screen.DimensionDetail>()
            DimensionDetailScreen(
                dimensionId = route.dimensionId,
                uiState = uiState,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToGoal = { goalId ->
                    navController.navigate(Screen.GoalDetail(goalId))
                }
            )
        }
        composable<Screen.GoalDetail> { entry ->
            val route = entry.toRoute<Screen.GoalDetail>()
            GoalDetailScreen(
                goalId = route.goalId,
                uiState = uiState,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOpenQuickLog = { goalId -> onOpenQuickLog(goalId, uiState.todayEpochDay) },
                onEditAction = onEditAction,
                onDeleteAction = onDeleteActionWithUndo
            )
        }
        composable<Screen.Track> {
            TrackScreen(
                uiState = uiState,
                onOpenQuickLog = { dateEpochDay -> onOpenQuickLog(null, dateEpochDay) },
                onEditAction = onEditAction,
                onDeleteAction = onDeleteActionWithUndo
            )
        }
        composable<Screen.Analytics> {
            AnalyticsScreen(uiState = uiState)
        }
        composable<Screen.History> {
            HistoryScreen(
                uiState = uiState,
                viewModel = viewModel,
                onNavigateToGoal = { goalId ->
                    navController.navigate(Screen.GoalDetail(goalId))
                }
            )
        }
        composable<Screen.Settings> {
            SettingsScreen(
                uiState = uiState,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
