package com.gagan.growth.ui.analytics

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gagan.growth.domain.model.DimensionEmojis
import com.gagan.growth.domain.model.HeatmapMetric
import com.gagan.growth.domain.stats.BalanceCalculator
import com.gagan.growth.domain.stats.HeatLevelCalculator
import com.gagan.growth.domain.stats.NeglectDetector
import com.gagan.growth.domain.stats.StreakCalculator
import com.gagan.growth.ui.GrowthUiState
import com.gagan.growth.ui.common.ActivityBarChart
import com.gagan.growth.ui.common.DateFormatters
import com.gagan.growth.ui.common.GrowthCurveChart
import com.gagan.growth.ui.common.HeatmapGrid
import com.gagan.growth.ui.theme.AccentPrimary
import com.gagan.growth.ui.theme.DarkBackground
import com.gagan.growth.ui.theme.DarkSurface
import com.gagan.growth.ui.theme.DarkSurfaceVariant
import com.gagan.growth.ui.theme.DarkTextPrimary
import com.gagan.growth.ui.theme.DarkTextSecondary
import com.gagan.growth.ui.theme.HeatmapColors
import com.gagan.growth.ui.theme.WarningYellow
import java.time.Clock
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private enum class AnalyticsRange(val days: Int?, val label: String) {
    W4(28, "4w"),
    M3(90, "3m"),
    M6(180, "6m"),
    Y1(365, "1y"),
    ALL(null, "All")
}

@Composable
fun AnalyticsScreen(uiState: GrowthUiState) {
    var selectedRange by remember { mutableStateOf(AnalyticsRange.M3) }
    var metric by remember(uiState.preferences.defaultMetric) {
        mutableStateOf(uiState.preferences.defaultMetric)
    }
    var focusedDimensionId by remember { mutableStateOf<Long?>(null) }
    var selectedDay by remember { mutableStateOf<Long?>(null) }

    val goalsById = uiState.goalsById
    val dimensionsById = uiState.dimensionsById
    val focusedDim = focusedDimensionId?.let { dimensionsById[it] }
    val activeAccent = focusedDim?.let { HeatmapColors.parseColor(it.colorHex) } ?: AccentPrimary
    val activeScale = focusedDim?.let { HeatmapColors.scaleForHex(it.colorHex) } ?: HeatmapColors.Levels

    val startDay = remember(selectedRange, uiState.todayEpochDay) {
        selectedRange.days?.let { uiState.todayEpochDay - (it - 1) }
    }

    val dimensionScopedActions = remember(uiState.actions, focusedDimensionId, goalsById) {
        if (focusedDimensionId == null) uiState.actions
        else uiState.actions.filter { goalsById[it.goalId]?.dimensionId == focusedDimensionId }
    }

    val filteredActions = remember(dimensionScopedActions, startDay) {
        if (startDay == null) dimensionScopedActions else dimensionScopedActions.filter { it.date >= startDay }
    }

    val rangeAllDimActions = remember(uiState.actions, startDay) {
        if (startDay == null) uiState.actions else uiState.actions.filter { it.date >= startDay }
    }

    val effectiveStartDay = remember(startDay, filteredActions, uiState.todayEpochDay) {
        startDay ?: (filteredActions.minOfOrNull { it.date } ?: (uiState.todayEpochDay - 27L))
    }

    val heatmapLevels = remember(dimensionScopedActions, metric) {
        dimensionScopedActions.groupBy { it.date }.mapValues { (_, list) ->
            val value = when (metric) {
                HeatmapMetric.ACTION_COUNT -> list.size
                HeatmapMetric.MINUTES -> list.sumOf { it.durationMinutes ?: 0 }
            }
            HeatLevelCalculator.calculate(value, metric)
        }
    }

    val scopedStreak = remember(dimensionScopedActions, uiState.todayEpochDay) {
        val activeDays = dimensionScopedActions.map { it.date }.toSet()
        StreakCalculator.calculateFromEpochDays(activeDays, uiState.todayEpochDay)
    }

    val valueByDay = remember(filteredActions, metric) {
        filteredActions.groupBy { it.date }.mapValues { (_, list) ->
            when (metric) {
                HeatmapMetric.ACTION_COUNT -> list.size.toFloat()
                HeatmapMetric.MINUTES -> list.sumOf { it.durationMinutes ?: 0 }.toFloat()
            }
        }
    }

    val activeDaysInRange = valueByDay.count { it.value > 0f }
    val totalDaysInRange = (uiState.todayEpochDay - effectiveStartDay + 1L).toInt().coerceAtLeast(1)
    val consistencyPct = (activeDaysInRange.toFloat() / totalDaysInRange * 100f).toInt().coerceIn(0, 100)
    val totalValue = valueByDay.values.sum()
    val avgPerActiveDay = if (activeDaysInRange > 0) totalValue / activeDaysInRange else 0f
    val bestDayEntry = remember(valueByDay) { valueByDay.maxByOrNull { it.value } }

    // Growth curve (cumulative running total across ~28 evenly spaced points)
    val growthCurvePoints = remember(valueByDay, effectiveStartDay, uiState.todayEpochDay) {
        val totalDays = (uiState.todayEpochDay - effectiveStartDay + 1L).toInt().coerceAtLeast(1)
        val running = mutableListOf<Float>()
        var sum = 0f
        for (i in 0 until totalDays) {
            sum += valueByDay[effectiveStartDay + i] ?: 0f
            running.add(sum)
        }
        if (running.size <= 40) running
        else {
            val step = (running.size - 1).toFloat() / 39f
            List(40) { idx -> running[(idx * step).toInt().coerceAtMost(running.lastIndex)] }
        }
    }

    // Activity over time buckets (auto-scales by range)
    val timeBuckets = remember(valueByDay, effectiveStartDay, uiState.todayEpochDay) {
        val totalDays = (uiState.todayEpochDay - effectiveStartDay + 1L).toInt().coerceAtLeast(1)
        val bucketSize = when {
            totalDays <= 35 -> 1
            totalDays <= 110 -> 7
            totalDays <= 210 -> 14
            else -> 30
        }
        val labels = mutableListOf<String>()
        val values = mutableListOf<Float>()
        var cursor = effectiveStartDay
        while (cursor <= uiState.todayEpochDay) {
            val end = (cursor + bucketSize - 1L).coerceAtMost(uiState.todayEpochDay)
            var sum = 0f
            for (d in cursor..end) sum += valueByDay[d] ?: 0f
            labels.add(DateFormatters.formatEpochDay(cursor))
            values.add(sum)
            cursor = end + 1L
        }
        labels to values
    }

    // Weekly rhythm (Mon-Sun)
    val weeklyRhythm = remember(filteredActions, metric) {
        val sums = FloatArray(7)
        filteredActions.forEach { action ->
            val dowIdx = LocalDate.ofEpochDay(action.date).dayOfWeek.value - 1 // Mon=0..Sun=6
            val v = when (metric) {
                HeatmapMetric.ACTION_COUNT -> 1f
                HeatmapMetric.MINUTES -> (action.durationMinutes ?: 0).toFloat()
            }
            sums[dowIdx] += v
        }
        val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val maxIdx = sums.indices.maxByOrNull { sums[it] }?.takeIf { sums[it] > 0f }
        val peakDayName = maxIdx?.let {
            java.time.DayOfWeek.of(it + 1).getDisplayName(TextStyle.FULL, Locale.getDefault())
        }
        Triple(dayLabels, sums.toList(), maxIdx to peakDayName)
    }

    // Share by dimension (always across all dims so user can tap any bar to focus!)
    val balanceByDim = remember(rangeAllDimActions, goalsById, metric) {
        val map = mutableMapOf<Long, Double>()
        rangeAllDimActions.forEach { action ->
            val dimId = goalsById[action.goalId]?.dimensionId ?: return@forEach
            val weight = when (metric) {
                HeatmapMetric.ACTION_COUNT -> 1.0
                HeatmapMetric.MINUTES -> (action.durationMinutes ?: 0).toDouble()
            }
            map[dimId] = (map[dimId] ?: 0.0) + weight
        }
        BalanceCalculator.calculateShares(map)
            .entries
            .sortedByDescending { it.value }
            .map { Triple(it.key, map[it.key] ?: 0.0, it.value) }
    }

    val topGoals = remember(filteredActions, goalsById, metric) {
        filteredActions.groupBy { it.goalId }
            .mapNotNull { (goalId, list) ->
                val goal = goalsById[goalId] ?: return@mapNotNull null
                val score = when (metric) {
                    HeatmapMetric.ACTION_COUNT -> list.size
                    HeatmapMetric.MINUTES -> list.sumOf { it.durationMinutes ?: 0 }
                }
                goal to score
            }
            .sortedByDescending { it.second }
            .take(6)
    }

    val neglected = remember(uiState.activeDimensions, uiState.actions, goalsById, uiState.preferences.neglectThresholdDays) {
        val lastActiveByDim = mutableMapOf<Long, LocalDate?>()
        uiState.actions.forEach { action ->
            val dimId = goalsById[action.goalId]?.dimensionId ?: return@forEach
            val d = LocalDate.ofEpochDay(action.date)
            val prev = lastActiveByDim[dimId]
            if (prev == null || d.isAfter(prev)) lastActiveByDim[dimId] = d
        }
        NeglectDetector.findNeglected(
            activeDimensions = uiState.activeDimensions.map { it.id to it.name },
            lastActionDates = lastActiveByDim,
            thresholdDays = uiState.preferences.neglectThresholdDays,
            clock = Clock.systemDefaultZone()
        )
    }

    fun formatMetric(v: Float): String = when (metric) {
        HeatmapMetric.ACTION_COUNT -> if (v % 1f == 0f) "${v.toInt()}" else String.format(Locale.getDefault(), "%.1f", v)
        HeatmapMetric.MINUTES -> DateFormatters.formatMinutes(v.toInt())
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Range chips + metric toggle
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticsRange.entries.forEach { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { selectedRange = range },
                        label = { Text(range.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = activeAccent.copy(alpha = 0.22f),
                            selectedLabelColor = DarkTextPrimary
                        )
                    )
                }
                Spacer(Modifier.width(4.dp))
                FilterChip(
                    selected = metric == HeatmapMetric.ACTION_COUNT,
                    onClick = { metric = HeatmapMetric.ACTION_COUNT },
                    label = { Text("Actions") }
                )
                FilterChip(
                    selected = metric == HeatmapMetric.MINUTES,
                    onClick = { metric = HeatmapMetric.MINUTES },
                    label = { Text("Time") }
                )
            }
        }

        // Per-dimension focus chips!
        if (uiState.dimensions.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = focusedDimensionId == null,
                        onClick = { focusedDimensionId = null },
                        label = { Text("All dimensions") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentPrimary.copy(alpha = 0.22f),
                            selectedLabelColor = DarkTextPrimary
                        )
                    )
                    uiState.dimensions.forEach { dim ->
                        val emoji = DimensionEmojis.resolve(dim.iconKey)
                        val color = HeatmapColors.parseColor(dim.colorHex)
                        FilterChip(
                            selected = focusedDimensionId == dim.id,
                            onClick = {
                                focusedDimensionId = if (focusedDimensionId == dim.id) null else dim.id
                            },
                            label = { Text("$emoji ${dim.name}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = color.copy(alpha = 0.24f),
                                selectedLabelColor = DarkTextPrimary
                            )
                        )
                    }
                }
            }
        }

        // Activity heatmap (tinted in focused dimension color!)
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
                        Text(
                            text = focusedDim?.let { "${DimensionEmojis.resolve(it.iconKey)} ${it.name}" }
                                ?: "Activity heatmap",
                            style = MaterialTheme.typography.titleLarge,
                            color = DarkTextPrimary
                        )
                        Text(
                            text = "$activeDaysInRange active days",
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkTextSecondary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    HeatmapGrid(
                        levelsByEpochDay = heatmapLevels,
                        todayEpochDay = uiState.todayEpochDay,
                        weekStartDay = uiState.preferences.weekStartDay,
                        weeks = if (selectedRange == AnalyticsRange.Y1 || selectedRange == AnalyticsRange.ALL) 52 else 26,
                        levelColors = activeScale,
                        selectedEpochDay = selectedDay,
                        onDayClick = { day -> selectedDay = if (selectedDay == day) null else day }
                    )
                    Spacer(Modifier.height(10.dp))
                    val detailText = selectedDay?.let { day ->
                        val dayActions = dimensionScopedActions.filter { it.date == day }
                        val mins = dayActions.sumOf { it.durationMinutes ?: 0 }
                        "${DateFormatters.formatEpochDay(day, includeYear = true)}: ${dayActions.size} actions" +
                            if (mins > 0) " (${DateFormatters.formatMinutes(mins)})" else ""
                    } ?: "$activeDaysInRange active days — tap a day"
                    Text(detailText, style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                }
            }
        }

        // KPI summary card (matches v1.0.0)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSurface
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AnalyticsStat("${scopedStreak.currentStreak}", "Current", highlightColor = activeAccent)
                        AnalyticsStat("${scopedStreak.longestStreak}", "Best streak")
                        AnalyticsStat("$activeDaysInRange", "Active days")
                        AnalyticsStat("$consistencyPct%", "Consistency")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Avg per active day", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                            Text(formatMetric(avgPerActiveDay), style = MaterialTheme.typography.titleMedium, color = DarkTextPrimary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Best day", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                            Text(
                                text = bestDayEntry?.let {
                                    "${DateFormatters.formatEpochDay(it.key)} · ${formatMetric(it.value)}"
                                } ?: "—",
                                style = MaterialTheme.typography.titleMedium,
                                color = DarkTextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Growth curve (cumulative running total)
        if (growthCurvePoints.size >= 2) {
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
                            Text("Growth curve", style = MaterialTheme.typography.titleLarge, color = DarkTextPrimary)
                            Text(
                                text = "${formatMetric(totalValue)} total",
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkTextSecondary
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text("Running total across the range", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                        Spacer(Modifier.height(10.dp))
                        GrowthCurveChart(
                            points = growthCurvePoints,
                            accentColor = activeAccent,
                            startLabel = DateFormatters.formatEpochDay(effectiveStartDay),
                            endLabel = DateFormatters.formatEpochDay(uiState.todayEpochDay)
                        )
                    }
                }
            }
        }

        // Activity over time bar chart
        if (timeBuckets.second.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = DarkSurface
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Activity over time", style = MaterialTheme.typography.titleLarge, color = DarkTextPrimary)
                        Spacer(Modifier.height(12.dp))
                        ActivityBarChart(
                            labels = timeBuckets.first,
                            values = timeBuckets.second,
                            accentColor = activeAccent,
                            showAllLabels = false
                        )
                    }
                }
            }
        }

        // Weekly rhythm (Mon-Sun)
        item {
            val (dayLabels, dayValues, peakPair) = weeklyRhythm
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSurface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Weekly rhythm", style = MaterialTheme.typography.titleLarge, color = DarkTextPrimary)
                    if (peakPair.second != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "You show up most on ${peakPair.second}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkTextSecondary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    ActivityBarChart(
                        labels = dayLabels,
                        values = dayValues,
                        accentColor = activeAccent,
                        highlightIndex = peakPair.first,
                        showAllLabels = true
                    )
                }
            }
        }

        // Share by dimension — tap to focus!
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = DarkSurface
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Share by dimension", style = MaterialTheme.typography.titleLarge, color = DarkTextPrimary)
                        if (focusedDimensionId != null) {
                            TextButton(onClick = { focusedDimensionId = null }) {
                                Text("Clear focus")
                            }
                        }
                    }
                    Text("Tap a dimension to focus all charts above.", style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                    if (balanceByDim.isEmpty()) {
                        Text("No activity in this range yet.", style = MaterialTheme.typography.bodyMedium, color = DarkTextSecondary)
                    } else {
                        balanceByDim.forEach { (dimId, rawVal, share) ->
                            val dim = dimensionsById[dimId] ?: return@forEach
                            val emoji = DimensionEmojis.resolve(dim.iconKey)
                            val color = HeatmapColors.parseColor(dim.colorHex)
                            val isFocused = focusedDimensionId == dimId
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        focusedDimensionId = if (isFocused) null else dimId
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(emoji, fontSize = 14.sp)
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = dim.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal,
                                            color = DarkTextPrimary
                                        )
                                    }
                                    Text(
                                        "${formatMetric(rawVal.toFloat())} · ${(share * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DarkTextSecondary
                                    )
                                }
                                Spacer(Modifier.height(5.dp))
                                LinearProgressIndicator(
                                    progress = { share.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = if (focusedDimensionId == null || isFocused) color else color.copy(alpha = 0.35f),
                                    trackColor = DarkSurfaceVariant,
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top goals
        if (topGoals.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = DarkSurface
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Top goals", style = MaterialTheme.typography.titleLarge, color = DarkTextPrimary)
                        topGoals.forEach { (goal, score) ->
                            val dim = dimensionsById[goal.dimensionId]
                            val emoji = dim?.let { DimensionEmojis.resolve(it.iconKey) } ?: ""
                            val label = when (metric) {
                                HeatmapMetric.ACTION_COUNT -> "$score actions"
                                HeatmapMetric.MINUTES -> DateFormatters.formatMinutes(score)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$emoji ${goal.title}".trim(),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = DarkTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(label, style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Neglected dimensions
        if (neglected.isNotEmpty() && focusedDimensionId == null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = DarkSurface
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Quiet for ${uiState.preferences.neglectThresholdDays}+ days",
                            style = MaterialTheme.typography.titleLarge,
                            color = WarningYellow
                        )
                        neglected.forEach { item ->
                            val dim = dimensionsById[item.dimensionId]
                            val emoji = dim?.let { DimensionEmojis.resolve(it.iconKey) } ?: ""
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("$emoji ${item.dimensionName}".trim(), color = DarkTextPrimary)
                                Text(
                                    if (item.daysInactive == Long.MAX_VALUE) "Never logged" else "${item.daysInactive}d ago",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsStat(
    value: String,
    label: String,
    highlightColor: androidx.compose.ui.graphics.Color? = null
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = highlightColor ?: DarkTextPrimary
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
    }
}
