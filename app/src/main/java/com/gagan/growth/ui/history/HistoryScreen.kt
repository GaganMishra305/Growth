package com.gagan.growth.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gagan.growth.data.db.entity.GoalEntity
import com.gagan.growth.domain.model.DimensionEmojis
import com.gagan.growth.domain.model.GoalStatus
import com.gagan.growth.ui.GrowthUiState
import com.gagan.growth.ui.GrowthViewModel
import com.gagan.growth.ui.common.DateFormatters
import com.gagan.growth.ui.common.DimensionChipLabel
import com.gagan.growth.ui.common.EmptyStateCard
import com.gagan.growth.ui.theme.AccentPrimary
import com.gagan.growth.ui.theme.DarkBackground
import com.gagan.growth.ui.theme.DarkSurface
import com.gagan.growth.ui.theme.DarkTextPrimary
import com.gagan.growth.ui.theme.DarkTextSecondary
import com.gagan.growth.ui.theme.SuccessGreen

private enum class HistoryStatusFilter(val label: String) {
    ALL("All"),
    ACHIEVED("Achieved"),
    ARCHIVED("Archived")
}

private enum class HistorySort(val label: String) {
    NEWEST("Newest"),
    MOST_EFFORT("Most effort")
}

/**
 * Replaces the gamified Achievements/Milestones shelf with a clean record
 * of achieved and archived goals.
 */
@Composable
fun HistoryScreen(
    uiState: GrowthUiState,
    viewModel: GrowthViewModel,
    onNavigateToGoal: (Long) -> Unit
) {
    var statusFilter by remember { mutableStateOf(HistoryStatusFilter.ALL) }
    var selectedDimId by remember { mutableStateOf<Long?>(null) }
    var sortBy by remember { mutableStateOf(HistorySort.NEWEST) }

    val actionsByGoal = remember(uiState.actions) { uiState.actions.groupBy { it.goalId } }
    val allHistory = uiState.historyGoals
    val achievedCount = remember(allHistory) { allHistory.count { it.status == GoalStatus.ACHIEVED } }
    val archivedCount = remember(allHistory) { allHistory.count { it.status == GoalStatus.ARCHIVED } }

    val filtered = remember(allHistory, statusFilter, selectedDimId, sortBy, actionsByGoal) {
        val list = allHistory.filter { goal ->
            val matchesStatus = when (statusFilter) {
                HistoryStatusFilter.ALL -> true
                HistoryStatusFilter.ACHIEVED -> goal.status == GoalStatus.ACHIEVED
                HistoryStatusFilter.ARCHIVED -> goal.status == GoalStatus.ARCHIVED
            }
            val matchesDim = selectedDimId == null || goal.dimensionId == selectedDimId
            matchesStatus && matchesDim
        }
        when (sortBy) {
            HistorySort.NEWEST -> list.sortedByDescending { it.achievedAt ?: it.createdAt }
            HistorySort.MOST_EFFORT -> list.sortedByDescending { actionsByGoal[it.id]?.size ?: 0 }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSurface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$achievedCount",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen
                        )
                        Text("Achieved", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$archivedCount",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkTextPrimary
                        )
                        Text("Archived", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val loggedOnHistory = allHistory.sumOf { actionsByGoal[it.id]?.size ?: 0 }
                        Text(
                            text = "$loggedOnHistory",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkTextPrimary
                        )
                        Text("Actions", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HistoryStatusFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = statusFilter == filter,
                            onClick = { statusFilter = filter },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentPrimary.copy(alpha = 0.22f),
                                selectedLabelColor = DarkTextPrimary
                            )
                        )
                    }
                }
                TextButton(
                    onClick = {
                        sortBy = if (sortBy == HistorySort.NEWEST) HistorySort.MOST_EFFORT else HistorySort.NEWEST
                    }
                ) {
                    Text(sortBy.label, style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                }
            }
        }

        if (uiState.dimensions.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedDimId == null,
                        onClick = { selectedDimId = null },
                        label = { Text("All dimensions") }
                    )
                    uiState.dimensions.forEach { dim ->
                        val emoji = DimensionEmojis.resolve(dim.iconKey)
                        FilterChip(
                            selected = selectedDimId == dim.id,
                            onClick = { selectedDimId = if (selectedDimId == dim.id) null else dim.id },
                            label = { Text("$emoji ${dim.name}") }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No goals here yet",
                    subtitle = "Achieved and archived goals are saved here as a record of your progress."
                )
            }
        } else {
            items(filtered, key = { it.id }) { goal ->
                val dim = uiState.dimensionsById[goal.dimensionId]
                val goalActions = actionsByGoal[goal.id].orEmpty()
                HistoryGoalCard(
                    goal = goal,
                    dimensionName = dim?.let { "${DimensionEmojis.resolve(it.iconKey)} ${it.name}" },
                    dimension = dim,
                    actionCount = goalActions.size,
                    totalMinutes = goalActions.sumOf { it.durationMinutes ?: 0 },
                    onClick = { onNavigateToGoal(goal.id) },
                    onReopen = { viewModel.reopenGoal(goal.id) }
                )
            }
        }
    }
}

@Composable
private fun HistoryGoalCard(
    goal: GoalEntity,
    dimensionName: String?,
    dimension: com.gagan.growth.data.db.entity.DimensionEntity?,
    actionCount: Int,
    totalMinutes: Int,
    onClick: () -> Unit,
    onReopen: () -> Unit
) {
    val isAchieved = goal.status == GoalStatus.ACHIEVED
    val dateLabel = goal.achievedAt?.let {
        DateFormatters.formatEpochDay(DateFormatters.epochMillisToEpochDay(it), includeYear = true)
    }
    val durationLabel = goal.achievedAt?.let {
        DateFormatters.formatDurationBetween(goal.createdAt, it)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = DarkSurface
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = goal.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = DarkTextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isAchieved) "Achieved" else "Archived",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = if (isAchieved) SuccessGreen else DarkTextSecondary
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DimensionChipLabel(dimension = dimension)
                if (dateLabel != null) {
                    Text(dateLabel, style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = buildString {
                    append("$actionCount actions")
                    if (totalMinutes > 0) append(" · ${DateFormatters.formatMinutes(totalMinutes)}")
                    if (durationLabel != null) append(" · $durationLabel")
                },
                style = MaterialTheme.typography.bodySmall,
                color = DarkTextSecondary
            )

            if (!goal.achievementNote.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = goal.achievementNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = DarkTextPrimary
                )
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onReopen) {
                    Icon(Icons.Default.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isAchieved) "Reopen" else "Unarchive")
                }
            }
        }
    }
}
