package com.gagan.growth.ui.track

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.gagan.growth.data.db.entity.ActionEntryEntity
import com.gagan.growth.domain.model.DimensionEmojis
import com.gagan.growth.ui.GrowthUiState
import com.gagan.growth.ui.common.DateFormatters
import com.gagan.growth.ui.common.DimensionChipLabel
import com.gagan.growth.ui.common.EmptyStateCard
import com.gagan.growth.ui.theme.AccentPrimary
import com.gagan.growth.ui.theme.DarkBackground
import com.gagan.growth.ui.theme.DarkOutline
import com.gagan.growth.ui.theme.DarkSurface
import com.gagan.growth.ui.theme.DarkTextPrimary
import com.gagan.growth.ui.theme.DarkTextSecondary

private sealed interface TimelineRow {
    data class DayHeader(val epochDay: Long, val count: Int, val minutes: Int) : TimelineRow
    data class ActionRow(val action: ActionEntryEntity) : TimelineRow
    data class GapRow(val fromDay: Long, val toDay: Long) : TimelineRow
}

@Composable
fun TrackScreen(
    uiState: GrowthUiState,
    onOpenQuickLog: (dateEpochDay: Long) -> Unit,
    onEditAction: (ActionEntryEntity) -> Unit,
    onDeleteAction: (ActionEntryEntity) -> Unit
) {
    var selectedDimensionId by remember { mutableStateOf<Long?>(null) }
    var selectedGoalId by remember { mutableStateOf<Long?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val goalsById = uiState.goalsById
    val dimensionsById = uiState.dimensionsById

    val todayActions = remember(uiState.actions, uiState.todayEpochDay) {
        uiState.actions.filter { it.date == uiState.todayEpochDay }
    }
    val todayMinutes = remember(todayActions) { todayActions.sumOf { it.durationMinutes ?: 0 } }
    val yesterdayEpochDay = uiState.todayEpochDay - 1L
    val yesterdayEmpty = remember(uiState.actions, yesterdayEpochDay) {
        uiState.actions.none { it.date == yesterdayEpochDay }
    }

    val goalsForSelectedDim = remember(uiState.goals, selectedDimensionId) {
        if (selectedDimensionId == null) emptyList()
        else uiState.goals.filter { it.dimensionId == selectedDimensionId }
    }

    val filteredActions = remember(uiState.actions, selectedDimensionId, selectedGoalId, searchQuery, goalsById) {
        val q = searchQuery.trim().lowercase()
        uiState.actions.filter { action ->
            val goal = goalsById[action.goalId]
            val matchesDim = selectedDimensionId == null || goal?.dimensionId == selectedDimensionId
            val matchesGoal = selectedGoalId == null || action.goalId == selectedGoalId
            val matchesSearch = q.isEmpty() ||
                action.title.lowercase().contains(q) ||
                action.notes.orEmpty().lowercase().contains(q) ||
                goal?.title.orEmpty().lowercase().contains(q)
            matchesDim && matchesGoal && matchesSearch
        }.sortedWith(
            compareByDescending<ActionEntryEntity> { it.date }.thenByDescending { it.createdAt }
        )
    }

    val showGapRows = selectedDimensionId == null && selectedGoalId == null && searchQuery.isBlank()
    val timelineRows = remember(filteredActions, showGapRows) {
        val rows = mutableListOf<TimelineRow>()
        val grouped = filteredActions.groupBy { it.date }.entries.toList()
        grouped.forEachIndexed { idx, (epochDay, dayActions) ->
            rows.add(
                TimelineRow.DayHeader(
                    epochDay = epochDay,
                    count = dayActions.size,
                    minutes = dayActions.sumOf { it.durationMinutes ?: 0 }
                )
            )
            dayActions.forEach { rows.add(TimelineRow.ActionRow(it)) }
            if (showGapRows && idx + 1 < grouped.size) {
                val nextOlderDay = grouped[idx + 1].key
                val gapLength = epochDay - nextOlderDay - 1L
                if (gapLength in 1..14) {
                    rows.add(TimelineRow.GapRow(fromDay = nextOlderDay + 1L, toDay = epochDay - 1L))
                }
            }
        }
        rows
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSurface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = DateFormatters.formatEpochDay(uiState.todayEpochDay, includeYear = true),
                                style = MaterialTheme.typography.titleLarge,
                                color = DarkTextPrimary
                            )
                            Text(
                                text = if (todayActions.isEmpty()) {
                                    "Nothing logged yet today — even one small action counts."
                                } else {
                                    "${todayActions.size} logged" +
                                        (if (todayMinutes > 0) " · ${DateFormatters.formatMinutes(todayMinutes)}" else "") +
                                        " · ${uiState.streak.currentStreak}-day streak"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkTextSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onOpenQuickLog(uiState.todayEpochDay) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Log")
                        }
                    }

                    if (yesterdayEmpty && uiState.actions.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { onOpenQuickLog(yesterdayEpochDay) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Backfill yesterday (${DateFormatters.formatEpochDay(yesterdayEpochDay)})")
                        }
                    }
                }
            }
        }

        // Search input
        if (uiState.actions.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search actions, notes, or goals") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = DarkTextSecondary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = DarkTextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Dimension filters
        if (uiState.dimensions.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedDimensionId == null,
                        onClick = {
                            selectedDimensionId = null
                            selectedGoalId = null
                        },
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentPrimary.copy(alpha = 0.22f),
                            selectedLabelColor = DarkTextPrimary
                        )
                    )
                    uiState.dimensions.forEach { dim ->
                        val emoji = DimensionEmojis.resolve(dim.iconKey)
                        FilterChip(
                            selected = selectedDimensionId == dim.id,
                            onClick = {
                                selectedDimensionId = if (selectedDimensionId == dim.id) null else dim.id
                                selectedGoalId = null
                            },
                            label = { Text("$emoji ${dim.name}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentPrimary.copy(alpha = 0.22f),
                                selectedLabelColor = DarkTextPrimary
                            )
                        )
                    }
                }
            }
        }

        // Goal filter row when a dimension is selected
        if (goalsForSelectedDim.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedGoalId == null,
                        onClick = { selectedGoalId = null },
                        label = { Text("All goals") }
                    )
                    goalsForSelectedDim.forEach { goal ->
                        FilterChip(
                            selected = selectedGoalId == goal.id,
                            onClick = {
                                selectedGoalId = if (selectedGoalId == goal.id) null else goal.id
                            },
                            label = {
                                Text(goal.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        )
                    }
                }
            }
        }

        if (timelineRows.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (searchQuery.isNotBlank()) "No matching actions" else "No actions logged",
                    subtitle = if (searchQuery.isNotBlank()) {
                        "Try clearing your search or switching filters."
                    } else {
                        "Log today's progress or backfill a previous day to build your streak."
                    },
                    actionLabel = if (searchQuery.isNotBlank()) null else "Log action",
                    onAction = if (searchQuery.isNotBlank()) null else { -> onOpenQuickLog(uiState.todayEpochDay) }
                )
            }
        } else {
            items(
                items = timelineRows,
                key = { row ->
                    when (row) {
                        is TimelineRow.DayHeader -> "h_${row.epochDay}"
                        is TimelineRow.ActionRow -> "a_${row.action.id}"
                        is TimelineRow.GapRow -> "g_${row.fromDay}_${row.toDay}"
                    }
                }
            ) { row ->
                when (row) {
                    is TimelineRow.DayHeader -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DateFormatters.formatDayHeader(row.epochDay, uiState.todayEpochDay),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = DarkTextPrimary
                            )
                            Text(
                                text = "${row.count}" +
                                    (if (row.minutes > 0) " · ${DateFormatters.formatMinutes(row.minutes)}" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkTextSecondary
                            )
                        }
                    }

                    is TimelineRow.GapRow -> {
                        val gapDays = row.toDay - row.fromDay + 1L
                        val label = if (gapDays == 1L) {
                            "Missed ${DateFormatters.formatEpochDay(row.toDay)} — tap to backfill"
                        } else {
                            "$gapDays missed days (${DateFormatters.formatEpochDay(row.fromDay)}–${DateFormatters.formatEpochDay(row.toDay)}) — tap to backfill"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, DarkOutline, RoundedCornerShape(10.dp))
                                .clickable { onOpenQuickLog(row.toDay) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkTextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Backfill",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = AccentPrimary
                            )
                        }
                    }

                    is TimelineRow.ActionRow -> {
                        val action = row.action
                        val goal = goalsById[action.goalId]
                        val dim = goal?.let { dimensionsById[it.dimensionId] }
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
                                    Text(
                                        text = action.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = DarkTextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        DimensionChipLabel(dimension = dim, showName = false)
                                        if (goal != null) {
                                            Text(
                                                text = goal.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = DarkTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                        }
                                        if (action.durationMinutes != null && action.durationMinutes > 0) {
                                            Text(
                                                text = DateFormatters.formatMinutes(action.durationMinutes),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = DarkTextSecondary
                                            )
                                        }
                                        if (action.isBackfilled) {
                                            Text(
                                                text = "Backfilled",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AccentPrimary
                                            )
                                        }
                                    }
                                    if (!action.notes.isNullOrBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = action.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = DarkTextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteAction(action) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = DarkTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
