package com.gagan.growth.ui.growth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gagan.growth.data.db.entity.ActionEntryEntity
import com.gagan.growth.data.db.entity.DimensionEntity
import com.gagan.growth.data.db.entity.GoalEntity
import com.gagan.growth.domain.model.DimensionEmojis
import com.gagan.growth.domain.model.GoalStatus
import com.gagan.growth.domain.model.GoalType
import com.gagan.growth.domain.model.HeatmapMetric
import com.gagan.growth.domain.model.WeekStartDay
import com.gagan.growth.domain.stats.BalanceCalculator
import com.gagan.growth.domain.stats.HeatLevelCalculator
import com.gagan.growth.domain.stats.StreakCalculator
import com.gagan.growth.ui.GrowthUiState
import com.gagan.growth.ui.GrowthViewModel
import com.gagan.growth.ui.common.DateFormatters
import com.gagan.growth.ui.common.DimensionChipLabel
import com.gagan.growth.ui.common.DimensionEditorDialog
import com.gagan.growth.ui.common.EmptyStateCard
import com.gagan.growth.ui.common.GoalEditorDialog
import com.gagan.growth.ui.common.HeatmapGrid
import com.gagan.growth.ui.common.MarkAchievedDialog
import com.gagan.growth.ui.theme.AccentPrimary
import com.gagan.growth.ui.theme.DarkBackground
import com.gagan.growth.ui.theme.DarkSurface
import com.gagan.growth.ui.theme.DarkSurfaceVariant
import com.gagan.growth.ui.theme.DarkTextPrimary
import com.gagan.growth.ui.theme.DarkTextSecondary
import com.gagan.growth.ui.theme.ErrorRed
import com.gagan.growth.ui.theme.HeatmapColors
import com.gagan.growth.ui.theme.SuccessGreen

@Composable
fun GrowthScreen(
    uiState: GrowthUiState,
    viewModel: GrowthViewModel,
    onNavigateToDimension: (Long) -> Unit
) {
    var showCreateDimension by remember { mutableStateOf(false) }
    var showArchivedDimensions by remember { mutableStateOf(false) }

    val thirtyDaysAgo = uiState.todayEpochDay - 29L
    val goalsById = uiState.goalsById
    val metric = uiState.preferences.defaultMetric

    val activity30dByDim = remember(uiState.actions, goalsById, thirtyDaysAgo) {
        val counts = mutableMapOf<Long, Double>()
        uiState.actions.forEach { action ->
            if (action.date >= thirtyDaysAgo) {
                val dimId = goalsById[action.goalId]?.dimensionId ?: return@forEach
                counts[dimId] = (counts[dimId] ?: 0.0) + 1.0
            }
        }
        BalanceCalculator.calculateShares(counts)
    }

    val lastActiveByDim = remember(uiState.actions, goalsById) {
        val map = mutableMapOf<Long, Long>()
        uiState.actions.forEach { action ->
            val dimId = goalsById[action.goalId]?.dimensionId ?: return@forEach
            val prev = map[dimId]
            if (prev == null || action.date > prev) map[dimId] = action.date
        }
        map
    }

    val heatmapLevelsByDim = remember(uiState.actions, goalsById, metric) {
        val byDim = mutableMapOf<Long, MutableList<ActionEntryEntity>>()
        uiState.actions.forEach { action ->
            val dimId = goalsById[action.goalId]?.dimensionId ?: return@forEach
            byDim.getOrPut(dimId) { mutableListOf() }.add(action)
        }
        byDim.mapValues { (_, list) ->
            list.groupBy { it.date }.mapValues { (_, dayList) ->
                val value = when (metric) {
                    HeatmapMetric.ACTION_COUNT -> dayList.size
                    HeatmapMetric.MINUTES -> dayList.sumOf { it.durationMinutes ?: 0 }
                }
                HeatLevelCalculator.calculate(value, metric)
            }
        }
    }

    val activeGoalCountByDim = remember(uiState.goals) {
        uiState.goals.filter { it.status == GoalStatus.ACTIVE }.groupingBy { it.dimensionId }.eachCount()
    }

    val activeDims = uiState.activeDimensions
    val archivedDims = remember(uiState.dimensions) { uiState.dimensions.filter { it.isArchived } }
    val todayActionsCount = remember(uiState.actions, uiState.todayEpochDay) {
        uiState.actions.count { it.date == uiState.todayEpochDay }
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatColumn(
                            value = uiState.streak.currentStreak.toString(),
                            label = "Day streak",
                            emphasize = true
                        )
                        StatColumn(
                            value = uiState.streak.longestStreak.toString(),
                            label = "Best streak"
                        )
                        StatColumn(
                            value = todayActionsCount.toString(),
                            label = "Today"
                        )
                        StatColumn(
                            value = uiState.actions.size.toString(),
                            label = "Total"
                        )
                    }
                    if (todayActionsCount == 0 && uiState.streak.currentStreak > 0) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "${uiState.streak.currentStreak}-day streak alive — log something today to keep it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkTextSecondary
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Dimensions",
                    style = MaterialTheme.typography.headlineSmall,
                    color = DarkTextPrimary
                )
                TextButton(onClick = { showCreateDimension = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        if (activeDims.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No dimensions yet",
                    subtitle = "Create life areas like Learning, Health, or Creative work to organize your goals.",
                    actionLabel = "Create dimension",
                    onAction = { showCreateDimension = true }
                )
            }
        } else {
            items(activeDims, key = { it.id }) { dim ->
                DimensionCard(
                    dimension = dim,
                    activeGoalsCount = activeGoalCountByDim[dim.id] ?: 0,
                    lastActiveEpochDay = lastActiveByDim[dim.id],
                    todayEpochDay = uiState.todayEpochDay,
                    share30d = activity30dByDim[dim.id] ?: 0f,
                    heatmapLevels = heatmapLevelsByDim[dim.id].orEmpty(),
                    weekStartDay = uiState.preferences.weekStartDay,
                    onClick = { onNavigateToDimension(dim.id) }
                )
            }
        }

        if (archivedDims.isNotEmpty()) {
            item {
                TextButton(onClick = { showArchivedDimensions = !showArchivedDimensions }) {
                    Text(
                        text = if (showArchivedDimensions) {
                            "Hide archived dimensions (${archivedDims.size})"
                        } else {
                            "Show archived dimensions (${archivedDims.size})"
                        },
                        color = DarkTextSecondary
                    )
                }
            }
            if (showArchivedDimensions) {
                items(archivedDims, key = { it.id }) { dim ->
                    DimensionCard(
                        dimension = dim,
                        activeGoalsCount = activeGoalCountByDim[dim.id] ?: 0,
                        lastActiveEpochDay = lastActiveByDim[dim.id],
                        todayEpochDay = uiState.todayEpochDay,
                        share30d = activity30dByDim[dim.id] ?: 0f,
                        heatmapLevels = heatmapLevelsByDim[dim.id].orEmpty(),
                        weekStartDay = uiState.preferences.weekStartDay,
                        onClick = { onNavigateToDimension(dim.id) }
                    )
                }
            }
        }
    }

    if (showCreateDimension) {
        DimensionEditorDialog(
            onDismiss = { showCreateDimension = false },
            onSave = { name, emoji, colorHex, onError ->
                viewModel.saveDimension(
                    existingId = 0L,
                    name = name,
                    emoji = emoji,
                    colorHex = colorHex,
                    onError = onError,
                    onSuccess = { showCreateDimension = false }
                )
            }
        )
    }
}

@Composable
private fun StatColumn(
    value: String,
    label: String,
    emphasize: Boolean = false
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = if (emphasize) 26.sp else 20.sp,
            fontWeight = FontWeight.Bold,
            color = if (emphasize) AccentPrimary else DarkTextPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = DarkTextSecondary
        )
    }
}

@Composable
private fun DimensionCard(
    dimension: DimensionEntity,
    activeGoalsCount: Int,
    lastActiveEpochDay: Long?,
    todayEpochDay: Long,
    share30d: Float,
    heatmapLevels: Map<Long, Int>,
    weekStartDay: WeekStartDay,
    onClick: () -> Unit
) {
    val accent = HeatmapColors.parseColor(dimension.colorHex)
    val scale = remember(dimension.colorHex) { HeatmapColors.scaleForHex(dimension.colorHex) }
    val emoji = DimensionEmojis.resolve(dimension.iconKey)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = DarkSurface
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = emoji, fontSize = 20.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = dimension.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = DarkTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (dimension.isArchived) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Archived",
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkTextSecondary
                            )
                        }
                    }
                    Text(
                        text = DateFormatters.formatRelativeDays(lastActiveEpochDay, todayEpochDay),
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkTextSecondary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$activeGoalsCount",
                        style = MaterialTheme.typography.titleLarge,
                        color = DarkTextPrimary
                    )
                    Text(
                        text = if (activeGoalsCount == 1) "goal" else "goals",
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkTextSecondary
                    )
                }
            }

            // Per-dimension mini contribution heatmap (24 weeks tinted in dimension color).
            Spacer(Modifier.height(12.dp))
            HeatmapGrid(
                levelsByEpochDay = heatmapLevels,
                todayEpochDay = todayEpochDay,
                weekStartDay = weekStartDay,
                weeks = 24,
                levelColors = scale,
                cellDp = 9.dp,
                gapDp = 2.5.dp
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LinearProgressIndicator(
                    progress = { share30d.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = accent,
                    trackColor = DarkSurfaceVariant,
                    strokeCap = StrokeCap.Round
                )
                Text(
                    text = "${(share30d * 100).toInt()}% (30d)",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkTextSecondary
                )
            }
        }
    }
}

@Composable
fun DimensionDetailScreen(
    dimensionId: Long,
    uiState: GrowthUiState,
    viewModel: GrowthViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToGoal: (Long) -> Unit
) {
    val dimension = uiState.dimensionsById[dimensionId]
    var showEditDim by remember { mutableStateOf(false) }
    var showNewGoal by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showInactiveGoals by remember { mutableStateOf(false) }
    var selectedDay by remember { mutableStateOf<Long?>(null) }

    if (dimension == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .padding(16.dp)
        ) {
            TextButton(onClick = onNavigateBack) { Text("Back") }
            Text("Dimension not found.", color = DarkTextSecondary)
        }
        return
    }

    val dimGoals = remember(uiState.goals, dimensionId) {
        uiState.goals.filter { it.dimensionId == dimensionId }
    }
    val dimGoalIds = remember(dimGoals) { dimGoals.map { it.id }.toSet() }
    val dimActions = remember(uiState.actions, dimGoalIds) {
        uiState.actions.filter { it.goalId in dimGoalIds }
    }
    val activeGoals = remember(dimGoals) { dimGoals.filter { it.status == GoalStatus.ACTIVE } }
    val inactiveGoals = remember(dimGoals) { dimGoals.filter { it.status != GoalStatus.ACTIVE } }
    val actionsByGoal = remember(dimActions) { dimActions.groupBy { it.goalId } }

    val totalDimActions = dimActions.size
    val totalDimMinutes = remember(dimActions) { dimActions.sumOf { it.durationMinutes ?: 0 } }
    val activeDays = remember(dimActions) { dimActions.map { it.date }.toSet() }
    val dimStreak = remember(activeDays, uiState.todayEpochDay) {
        StreakCalculator.calculateFromEpochDays(activeDays, uiState.todayEpochDay)
    }

    val metric = uiState.preferences.defaultMetric
    val heatmapLevels = remember(dimActions, metric) {
        dimActions.groupBy { it.date }.mapValues { (_, list) ->
            val value = when (metric) {
                HeatmapMetric.ACTION_COUNT -> list.size
                HeatmapMetric.MINUTES -> list.sumOf { it.durationMinutes ?: 0 }
            }
            HeatLevelCalculator.calculate(value, metric)
        }
    }

    val accent = HeatmapColors.parseColor(dimension.colorHex)
    val scale = remember(dimension.colorHex) { HeatmapColors.scaleForHex(dimension.colorHex) }
    val emoji = DimensionEmojis.resolve(dimension.iconKey)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DarkTextPrimary)
                }
                Text(text = emoji, fontSize = 24.sp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = dimension.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = DarkTextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = { showEditDim = true }) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit dimension", tint = DarkTextSecondary)
                }
                IconButton(onClick = { viewModel.setDimensionArchived(dimension.id, !dimension.isArchived) }) {
                    Icon(
                        if (dimension.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                        contentDescription = if (dimension.isArchived) "Unarchive" else "Archive",
                        tint = DarkTextSecondary
                    )
                }
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete dimension", tint = ErrorRed)
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = DarkSurface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatColumn(value = "$totalDimActions", label = "Actions")
                    StatColumn(value = "${activeDays.size}", label = "Days")
                    StatColumn(value = DateFormatters.formatMinutes(totalDimMinutes), label = "Time")
                    StatColumn(value = "${dimStreak.currentStreak}", label = "Streak", emphasize = true)
                }
            }
        }

        // Full 26-week interactive per-dimension heatmap!
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = DarkSurface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Activity heatmap", style = MaterialTheme.typography.titleMedium, color = DarkTextPrimary)
                        Text("${activeDays.size} active days", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                    }
                    Spacer(Modifier.height(10.dp))
                    HeatmapGrid(
                        levelsByEpochDay = heatmapLevels,
                        todayEpochDay = uiState.todayEpochDay,
                        weekStartDay = uiState.preferences.weekStartDay,
                        weeks = 26,
                        levelColors = scale,
                        selectedEpochDay = selectedDay,
                        onDayClick = { d -> selectedDay = if (selectedDay == d) null else d }
                    )
                    Spacer(Modifier.height(8.dp))
                    val caption = selectedDay?.let { day ->
                        val dayList = dimActions.filter { it.date == day }
                        val mins = dayList.sumOf { it.durationMinutes ?: 0 }
                        "${DateFormatters.formatEpochDay(day, includeYear = true)}: ${dayList.size} actions" +
                            if (mins > 0) " (${DateFormatters.formatMinutes(mins)})" else ""
                    } ?: "Tap a square to inspect that day."
                    Text(caption, style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Active goals (${activeGoals.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = DarkTextPrimary
                )
                TextButton(onClick = { showNewGoal = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add goal")
                }
            }
        }

        if (activeGoals.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No active goals",
                    subtitle = "Add a goal in ${dimension.name} to start logging actions.",
                    actionLabel = "Add goal",
                    onAction = { showNewGoal = true }
                )
            }
        } else {
            items(activeGoals, key = { it.id }) { goal ->
                val goalActions = actionsByGoal[goal.id].orEmpty()
                GoalSummaryCard(
                    goal = goal,
                    accent = accent,
                    actionCount = goalActions.size,
                    totalMinutes = goalActions.sumOf { it.durationMinutes ?: 0 },
                    lastActiveDay = goalActions.maxOfOrNull { it.date },
                    todayEpochDay = uiState.todayEpochDay,
                    onClick = { onNavigateToGoal(goal.id) }
                )
            }
        }

        if (inactiveGoals.isNotEmpty()) {
            item {
                TextButton(onClick = { showInactiveGoals = !showInactiveGoals }) {
                    Text(
                        text = if (showInactiveGoals) {
                            "Hide achieved & archived (${inactiveGoals.size})"
                        } else {
                            "Show achieved & archived (${inactiveGoals.size})"
                        },
                        color = DarkTextSecondary
                    )
                }
            }
            if (showInactiveGoals) {
                items(inactiveGoals, key = { it.id }) { goal ->
                    val goalActions = actionsByGoal[goal.id].orEmpty()
                    GoalSummaryCard(
                        goal = goal,
                        accent = if (goal.status == GoalStatus.ACHIEVED) SuccessGreen else DarkTextSecondary,
                        actionCount = goalActions.size,
                        totalMinutes = goalActions.sumOf { it.durationMinutes ?: 0 },
                        lastActiveDay = goalActions.maxOfOrNull { it.date },
                        todayEpochDay = uiState.todayEpochDay,
                        onClick = { onNavigateToGoal(goal.id) }
                    )
                }
            }
        }
    }

    if (showEditDim) {
        DimensionEditorDialog(
            existing = dimension,
            onDismiss = { showEditDim = false },
            onSave = { name, newEmoji, colorHex, onError ->
                viewModel.saveDimension(
                    existingId = dimension.id,
                    name = name,
                    emoji = newEmoji,
                    colorHex = colorHex,
                    onError = onError,
                    onSuccess = { showEditDim = false }
                )
            }
        )
    }

    if (showNewGoal) {
        GoalEditorDialog(
            todayEpochDay = uiState.todayEpochDay,
            onDismiss = { showNewGoal = false },
            onSave = { title, desc, type, target, deadline, onError ->
                viewModel.saveGoal(
                    existingId = 0L,
                    dimensionId = dimension.id,
                    title = title,
                    description = desc,
                    type = type,
                    targetCount = target,
                    deadlineDate = deadline,
                    onError = onError,
                    onSuccess = { showNewGoal = false }
                )
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = DarkSurface,
            title = { Text("Delete ${dimension.name}?") },
            text = {
                Text(
                    "This deletes ${dimGoals.size} goals and $totalDimActions logged actions. Archive it instead to keep your history.",
                    color = DarkTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteDimension(dimension.id, onDeleted = onNavigateBack)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) { Text("Delete") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showDeleteConfirm = false
                        viewModel.setDimensionArchived(dimension.id, true)
                    }) { Text("Archive") }
                    TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
                }
            }
        )
    }
}

@Composable
private fun GoalSummaryCard(
    goal: GoalEntity,
    accent: androidx.compose.ui.graphics.Color,
    actionCount: Int,
    totalMinutes: Int,
    lastActiveDay: Long?,
    todayEpochDay: Long,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = DarkSurface
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = goal.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = DarkTextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (goal.status != GoalStatus.ACTIVE) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (goal.status == GoalStatus.ACHIEVED) "Achieved" else "Archived",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (goal.status == GoalStatus.ACHIEVED) SuccessGreen else DarkTextSecondary
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "$actionCount actions" +
                    (if (totalMinutes > 0) " · ${DateFormatters.formatMinutes(totalMinutes)}" else "") +
                    " · ${DateFormatters.formatRelativeDays(lastActiveDay, todayEpochDay)}",
                style = MaterialTheme.typography.bodySmall,
                color = DarkTextSecondary
            )
            if (goal.type == GoalType.COUNT_TARGET && goal.targetCount != null && goal.targetCount > 0) {
                Spacer(Modifier.height(10.dp))
                val ratio = (actionCount.toFloat() / goal.targetCount.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = accent,
                    trackColor = DarkSurfaceVariant,
                    strokeCap = StrokeCap.Round
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (actionCount >= goal.targetCount) {
                        "$actionCount / ${goal.targetCount} — target reached"
                    } else {
                        "$actionCount / ${goal.targetCount}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (actionCount >= goal.targetCount) SuccessGreen else DarkTextSecondary
                )
            } else if (goal.type == GoalType.DEADLINE && goal.deadlineDate != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Deadline: ${DateFormatters.formatEpochDay(goal.deadlineDate, includeYear = true)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkTextSecondary
                )
            }
        }
    }
}

@Composable
fun GoalDetailScreen(
    goalId: Long,
    uiState: GrowthUiState,
    viewModel: GrowthViewModel,
    onNavigateBack: () -> Unit,
    onOpenQuickLog: (Long) -> Unit,
    onEditAction: (ActionEntryEntity) -> Unit,
    onDeleteAction: (ActionEntryEntity) -> Unit
) {
    val goal = uiState.goalsById[goalId]
    var showEditGoal by remember { mutableStateOf(false) }
    var showMarkAchieved by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var selectedDay by remember { mutableStateOf<Long?>(null) }

    if (goal == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .padding(16.dp)
        ) {
            TextButton(onClick = onNavigateBack) { Text("Back") }
            Text("Goal not found.", color = DarkTextSecondary)
        }
        return
    }

    val dimension = uiState.dimensionsById[goal.dimensionId]
    val scale = remember(dimension?.colorHex) {
        dimension?.colorHex?.let { HeatmapColors.scaleForHex(it) } ?: HeatmapColors.Levels
    }
    val accent = remember(dimension?.colorHex) {
        dimension?.colorHex?.let { HeatmapColors.parseColor(it) } ?: AccentPrimary
    }
    val goalActions = remember(uiState.actions, goalId) {
        uiState.actions.filter { it.goalId == goalId }.sortedWith(
            compareByDescending<ActionEntryEntity> { it.date }.thenByDescending { it.createdAt }
        )
    }
    val totalMinutes = remember(goalActions) { goalActions.sumOf { it.durationMinutes ?: 0 } }
    val activeDays = remember(goalActions) { goalActions.map { it.date }.toSet() }
    val goalStreak = remember(activeDays, uiState.todayEpochDay) {
        StreakCalculator.calculateFromEpochDays(activeDays, uiState.todayEpochDay)
    }
    val metric = uiState.preferences.defaultMetric
    val heatmapLevels = remember(goalActions, metric) {
        goalActions.groupBy { it.date }.mapValues { (_, list) ->
            val value = when (metric) {
                HeatmapMetric.ACTION_COUNT -> list.size
                HeatmapMetric.MINUTES -> list.sumOf { it.durationMinutes ?: 0 }
            }
            HeatLevelCalculator.calculate(value, metric)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DarkTextPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = DarkTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DimensionChipLabel(dimension)
                        if (goal.status != GoalStatus.ACTIVE) {
                            Text(
                                text = if (goal.status == GoalStatus.ACHIEVED) "Achieved" else "Archived",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (goal.status == GoalStatus.ACHIEVED) SuccessGreen else DarkTextSecondary
                            )
                        }
                    }
                }
                IconButton(onClick = { showEditGoal = true }) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit goal", tint = DarkTextSecondary)
                }
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete goal", tint = ErrorRed)
                }
            }
        }

        if (!goal.description.isNullOrBlank()) {
            item {
                Text(
                    text = goal.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = DarkTextSecondary
                )
            }
        }

        if (goal.type == GoalType.COUNT_TARGET && goal.targetCount != null && goal.targetCount > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DarkSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        val reached = goalActions.size >= goal.targetCount
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Target progress", style = MaterialTheme.typography.titleSmall, color = DarkTextSecondary)
                            Text(
                                "${goalActions.size} / ${goal.targetCount}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (reached) SuccessGreen else DarkTextPrimary
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (goalActions.size.toFloat() / goal.targetCount.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (reached) SuccessGreen else accent,
                            trackColor = DarkSurfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                        if (reached && goal.status == GoalStatus.ACTIVE) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Target reached. Ready to mark this goal achieved?",
                                style = MaterialTheme.typography.bodySmall,
                                color = SuccessGreen
                            )
                        }
                    }
                }
            }
        }

        if (!goal.achievementNote.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DarkSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Note", style = MaterialTheme.typography.titleSmall, color = DarkTextSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(goal.achievementNote, style = MaterialTheme.typography.bodyMedium, color = DarkTextPrimary)
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = DarkSurface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatColumn(value = "${goalActions.size}", label = "Actions")
                    StatColumn(value = "${activeDays.size}", label = "Days")
                    StatColumn(value = DateFormatters.formatMinutes(totalMinutes), label = "Time")
                    StatColumn(value = "${goalStreak.currentStreak}", label = "Streak", emphasize = true)
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = DarkSurface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Last 26 weeks", style = MaterialTheme.typography.titleSmall, color = DarkTextSecondary)
                    Spacer(Modifier.height(10.dp))
                    HeatmapGrid(
                        levelsByEpochDay = heatmapLevels,
                        todayEpochDay = uiState.todayEpochDay,
                        weekStartDay = uiState.preferences.weekStartDay,
                        weeks = 26,
                        levelColors = scale,
                        selectedEpochDay = selectedDay,
                        onDayClick = { d -> selectedDay = if (selectedDay == d) null else d }
                    )
                    Spacer(Modifier.height(8.dp))
                    val caption = selectedDay?.let { day ->
                        val dayList = goalActions.filter { it.date == day }
                        val mins = dayList.sumOf { it.durationMinutes ?: 0 }
                        "${DateFormatters.formatEpochDay(day, includeYear = true)}: ${dayList.size} actions" +
                            if (mins > 0) " (${DateFormatters.formatMinutes(mins)})" else ""
                    } ?: "Tap a square to inspect that day."
                    Text(caption, style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (goal.status == GoalStatus.ACTIVE) {
                    Button(
                        onClick = { onOpenQuickLog(goal.id) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)
                    ) {
                        Text("Log action")
                    }
                    OutlinedButton(
                        onClick = { showMarkAchieved = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Achieved")
                    }
                    IconButton(onClick = { viewModel.setGoalArchived(goal.id, true) }) {
                        Icon(Icons.Default.Archive, contentDescription = "Archive goal", tint = DarkTextSecondary)
                    }
                } else {
                    OutlinedButton(
                        onClick = { viewModel.reopenGoal(goal.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Move back to active")
                    }
                }
            }
        }

        item {
            Text(
                text = "Recent actions (${goalActions.size})",
                style = MaterialTheme.typography.titleLarge,
                color = DarkTextPrimary
            )
        }

        if (goalActions.isEmpty()) {
            item {
                Text("No actions logged for this goal yet.", color = DarkTextSecondary)
            }
        } else {
            items(goalActions.take(40), key = { it.id }) { action ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditAction(action) },
                    shape = RoundedCornerShape(12.dp),
                    color = DarkSurface
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(action.title, style = MaterialTheme.typography.titleMedium, color = DarkTextPrimary)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = DateFormatters.formatDayHeader(action.date, uiState.todayEpochDay) +
                                    (action.durationMinutes?.let { " · ${DateFormatters.formatMinutes(it)}" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkTextSecondary
                            )
                            if (!action.notes.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(action.notes, style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                            }
                        }
                        IconButton(onClick = { onDeleteAction(action) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DarkTextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showEditGoal) {
        GoalEditorDialog(
            existing = goal,
            todayEpochDay = uiState.todayEpochDay,
            onDismiss = { showEditGoal = false },
            onSave = { title, desc, type, target, deadline, onError ->
                viewModel.saveGoal(
                    existingId = goal.id,
                    dimensionId = goal.dimensionId,
                    title = title,
                    description = desc,
                    type = type,
                    targetCount = target,
                    deadlineDate = deadline,
                    onError = onError,
                    onSuccess = { showEditGoal = false }
                )
            }
        )
    }

    if (showMarkAchieved) {
        MarkAchievedDialog(
            goalTitle = goal.title,
            onDismiss = { showMarkAchieved = false },
            onConfirm = { note ->
                showMarkAchieved = false
                viewModel.markGoalAchieved(goal.id, note)
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = DarkSurface,
            title = { Text("Delete goal?") },
            text = {
                Text(
                    "This deletes \"${goal.title}\" and its ${goalActions.size} logged actions. Archive it instead to keep your history.",
                    color = DarkTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteGoal(goal.id, onDeleted = onNavigateBack)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) { Text("Delete") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showDeleteConfirm = false
                        viewModel.setGoalArchived(goal.id, true)
                    }) { Text("Archive") }
                    TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
                }
            }
        )
    }
}
