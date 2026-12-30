package com.gagan.growth.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.History
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

sealed interface Screen {
    @Serializable
    data object Growth : Screen

    @Serializable
    data object Track : Screen

    @Serializable
    data object Analytics : Screen

    @Serializable
    data object History : Screen

    @Serializable
    data object Settings : Screen

    @Serializable
    data class DimensionDetail(val dimensionId: Long) : Screen

    @Serializable
    data class GoalDetail(val goalId: Long) : Screen
}

enum class TopLevelDestination(
    val route: Screen,
    val label: String,
    val icon: ImageVector
) {
    GROWTH(Screen.Growth, "Growth", Icons.AutoMirrored.Filled.TrendingUp),
    TRACK(Screen.Track, "Track", Icons.AutoMirrored.Filled.List),
    ANALYTICS(Screen.Analytics, "Analytics", Icons.Default.BarChart),
    HISTORY(Screen.History, "History", Icons.Default.History)
}
