package com.gagan.growth

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gagan.growth.data.db.entity.ActionEntryEntity
import com.gagan.growth.ui.GrowthViewModel
import com.gagan.growth.ui.common.QuickLogSheet
import com.gagan.growth.ui.nav.GrowthNavGraph
import com.gagan.growth.ui.nav.Screen
import com.gagan.growth.ui.nav.TopLevelDestination
import com.gagan.growth.ui.theme.DarkBackground
import com.gagan.growth.ui.theme.DarkSurface
import com.gagan.growth.ui.theme.DarkTextPrimary
import com.gagan.growth.ui.theme.DarkTextSecondary
import com.gagan.growth.ui.theme.GrowthTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var pendingQuickLog by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingQuickLog = intent?.getBooleanExtra("open_quick_log", false) ?: false

        setContent {
            GrowthTheme {
                MainAppScreen(
                    initialOpenQuickLog = pendingQuickLog,
                    onConsumeQuickLog = { pendingQuickLog = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("open_quick_log", false)) {
            pendingQuickLog = true
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    initialOpenQuickLog: Boolean = false,
    onConsumeQuickLog: () -> Unit = {},
    viewModel: GrowthViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val uiState by viewModel.uiState.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showQuickLogSheet by remember { mutableStateOf(false) }
    var quickLogGoalId by remember { mutableStateOf<Long?>(null) }
    var quickLogDate by remember { mutableStateOf<Long?>(null) }
    var editingAction by remember { mutableStateOf<ActionEntryEntity?>(null) }

    LaunchedEffect(initialOpenQuickLog) {
        if (initialOpenQuickLog) {
            quickLogGoalId = null
            quickLogDate = uiState.todayEpochDay
            editingAction = null
            showQuickLogSheet = true
            onConsumeQuickLog()
        }
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        viewModel.clearStatusMessage()
    }

    val currentTopTab = when {
        currentDestination?.hierarchy?.any { it.hasRoute<Screen.Growth>() || it.hasRoute<Screen.DimensionDetail>() || it.hasRoute<Screen.GoalDetail>() } == true -> TopLevelDestination.GROWTH
        currentDestination?.hierarchy?.any { it.hasRoute<Screen.Track>() } == true -> TopLevelDestination.TRACK
        currentDestination?.hierarchy?.any { it.hasRoute<Screen.Analytics>() } == true -> TopLevelDestination.ANALYTICS
        currentDestination?.hierarchy?.any { it.hasRoute<Screen.History>() } == true -> TopLevelDestination.HISTORY
        else -> null
    }

    val isMainTab = currentDestination?.hierarchy?.any {
        it.hasRoute<Screen.Growth>() ||
            it.hasRoute<Screen.Track>() ||
            it.hasRoute<Screen.Analytics>() ||
            it.hasRoute<Screen.History>()
    } == true

    val showFab = currentDestination?.hierarchy?.any {
        it.hasRoute<Screen.Growth>() ||
            it.hasRoute<Screen.Track>() ||
            it.hasRoute<Screen.Analytics>()
    } == true

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DarkBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (isMainTab) {
                TopAppBar(
                    title = {
                        Text(
                            text = if (currentTopTab == TopLevelDestination.GROWTH || currentTopTab == null) {
                                stringResource(R.string.app_name)
                            } else {
                                currentTopTab.label
                            },
                            style = MaterialTheme.typography.headlineSmall
                        )
                    },
                    actions = {
                        IconButton(onClick = { navController.navigate(Screen.Settings) }) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.settings),
                                tint = DarkTextSecondary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DarkBackground,
                        titleContentColor = DarkTextPrimary
                    )
                )
            }
        },
        bottomBar = {
            if (isMainTab) {
                NavigationBar(
                    containerColor = DarkSurface,
                    contentColor = DarkTextPrimary
                ) {
                    TopLevelDestination.entries.forEach { destination ->
                        val selected = currentTopTab == destination

                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = destination.label
                                )
                            },
                            label = { Text(destination.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = DarkBackground,
                                unselectedIconColor = DarkTextSecondary,
                                unselectedTextColor = DarkTextSecondary
                            )
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showFab) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingAction = null
                        quickLogGoalId = null
                        quickLogDate = uiState.todayEpochDay
                        showQuickLogSheet = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.log_action)) }
                )
            }
        }
    ) { innerPadding ->
        GrowthNavGraph(
            navController = navController,
            paddingValues = innerPadding,
            uiState = uiState,
            viewModel = viewModel,
            onOpenQuickLog = { goalId, date ->
                editingAction = null
                quickLogGoalId = goalId
                quickLogDate = date ?: uiState.todayEpochDay
                showQuickLogSheet = true
            },
            onEditAction = { action ->
                editingAction = action
                quickLogGoalId = action.goalId
                quickLogDate = action.date
                showQuickLogSheet = true
            },
            onDeleteActionWithUndo = { action ->
                viewModel.deleteAction(action) { deleted ->
                    scope.launch {
                        val res = snackbarHostState.showSnackbar(
                            message = "Action deleted",
                            actionLabel = "Undo",
                            duration = SnackbarDuration.Short
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            viewModel.restoreAction(deleted)
                        }
                    }
                }
            }
        )
    }

    if (showQuickLogSheet) {
        QuickLogSheet(
            activeGoals = uiState.activeGoals,
            dimensionsById = uiState.dimensionsById,
            todayEpochDay = uiState.todayEpochDay,
            initialGoalId = quickLogGoalId,
            initialDateEpochDay = quickLogDate ?: uiState.todayEpochDay,
            editingAction = editingAction,
            onDismiss = {
                showQuickLogSheet = false
                editingAction = null
            },
            onSave = { existingId, goalId, dateEpochDay, title, durationMinutes, notes, onError ->
                viewModel.logAction(
                    existingId = existingId,
                    goalId = goalId,
                    dateEpochDay = dateEpochDay,
                    title = title,
                    durationMinutes = durationMinutes,
                    notes = notes,
                    onError = onError,
                    onSuccess = {
                        showQuickLogSheet = false
                        editingAction = null
                    }
                )
            }
        )
    }
}
