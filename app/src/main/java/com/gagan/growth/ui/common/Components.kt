package com.gagan.growth.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gagan.growth.data.db.entity.ActionEntryEntity
import com.gagan.growth.data.db.entity.DimensionEntity
import com.gagan.growth.data.db.entity.GoalEntity
import com.gagan.growth.domain.model.DimensionEmojis
import com.gagan.growth.domain.model.GoalType
import com.gagan.growth.domain.model.WeekStartDay
import com.gagan.growth.ui.theme.AccentPrimary
import com.gagan.growth.ui.theme.DarkBackground
import com.gagan.growth.ui.theme.DarkOutline
import com.gagan.growth.ui.theme.DarkSurface
import com.gagan.growth.ui.theme.DarkSurfaceVariant
import com.gagan.growth.ui.theme.DarkTextPrimary
import com.gagan.growth.ui.theme.DarkTextSecondary
import com.gagan.growth.ui.theme.HeatmapColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object DateFormatters {
    private val shortDate = DateTimeFormatter.ofPattern("MMM d")
    private val fullDate = DateTimeFormatter.ofPattern("MMM d, yyyy")
    private val dayHeader = DateTimeFormatter.ofPattern("EEE, MMM d")

    fun formatEpochDay(epochDay: Long, includeYear: Boolean = false): String {
        val date = LocalDate.ofEpochDay(epochDay)
        return date.format(if (includeYear) fullDate else shortDate)
    }

    fun formatDayHeader(epochDay: Long, todayEpochDay: Long): String {
        return when (epochDay) {
            todayEpochDay -> "Today"
            todayEpochDay - 1 -> "Yesterday"
            else -> {
                val date = LocalDate.ofEpochDay(epochDay)
                val today = LocalDate.ofEpochDay(todayEpochDay)
                if (date.year == today.year) date.format(dayHeader) else date.format(fullDate)
            }
        }
    }

    fun formatRelativeDays(lastActiveEpochDay: Long?, todayEpochDay: Long): String {
        if (lastActiveEpochDay == null) return "No activity yet"
        val diff = todayEpochDay - lastActiveEpochDay
        return when {
            diff <= 0 -> "Active today"
            diff == 1L -> "Last active yesterday"
            diff < 30 -> "Last active $diff days ago"
            else -> "Last active ${formatEpochDay(lastActiveEpochDay, includeYear = diff > 300)}"
        }
    }

    fun formatMinutes(minutes: Int): String {
        if (minutes <= 0) return "0m"
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatDurationBetween(startMillis: Long, endMillis: Long): String {
        val startDay = Instant.ofEpochMilli(startMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val endDay = Instant.ofEpochMilli(endMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val days = ChronoUnit.DAYS.between(startDay, endDay).coerceAtLeast(0)
        return when {
            days == 0L -> "Same day"
            days == 1L -> "1 day"
            days < 60 -> "$days days"
            else -> "${days / 30} mo"
        }
    }

    fun epochMillisToEpochDay(millis: Long): Long {
        return Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
    }

    fun epochDayToMillis(epochDay: Long): Long {
        return LocalDate.ofEpochDay(epochDay).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
}

@Composable
fun DimensionChipLabel(
    dimension: DimensionEntity?,
    showName: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (dimension == null) return
    val color = HeatmapColors.parseColor(dimension.colorHex)
    val emoji = DimensionEmojis.resolve(dimension.iconKey)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = emoji, fontSize = 12.sp)
        if (showName) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = dimension.name,
                style = MaterialTheme.typography.bodySmall,
                color = DarkTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = DarkSurface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = DarkTextPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = DarkTextSecondary
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun HeatmapGrid(
    levelsByEpochDay: Map<Long, Int>,
    todayEpochDay: Long,
    weekStartDay: WeekStartDay = WeekStartDay.MONDAY,
    weeks: Int = 26,
    levelColors: List<Color> = HeatmapColors.Levels,
    cellDp: Dp = 12.dp,
    gapDp: Dp = 3.dp,
    selectedEpochDay: Long? = null,
    onDayClick: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState(Int.MAX_VALUE)

    val today = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay) }
    val todayRow = remember(today, weekStartDay) {
        when (weekStartDay) {
            WeekStartDay.MONDAY -> today.dayOfWeek.value - 1
            WeekStartDay.SUNDAY -> if (today.dayOfWeek == DayOfWeek.SUNDAY) 0 else today.dayOfWeek.value
        }
    }
    val currentWeekStart = remember(today, todayRow) { today.minusDays(todayRow.toLong()) }
    val firstWeekStart = remember(currentWeekStart, weeks) {
        currentWeekStart.minusWeeks((weeks - 1).toLong())
    }

    val totalWidth = (cellDp * weeks) + (gapDp * (weeks - 1))
    val totalHeight = (cellDp * 7) + (gapDp * 6)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
    ) {
        Canvas(
            modifier = Modifier
                .width(totalWidth)
                .height(totalHeight)
                .pointerInput(levelsByEpochDay, todayEpochDay, weekStartDay, weeks, onDayClick) {
                    if (onDayClick != null) {
                        detectTapGestures { offset ->
                            val cellPx = cellDp.toPx()
                            val gapPx = gapDp.toPx()
                            val stepPx = cellPx + gapPx
                            val col = (offset.x / stepPx).toInt()
                            val row = (offset.y / stepPx).toInt()
                            if (col in 0 until weeks && row in 0..6) {
                                val tappedDate = firstWeekStart.plusWeeks(col.toLong()).plusDays(row.toLong())
                                if (!tappedDate.isAfter(today)) {
                                    onDayClick(tappedDate.toEpochDay())
                                }
                            }
                        }
                    }
                }
        ) {
            val cellPx = cellDp.toPx()
            val gapPx = gapDp.toPx()
            val stepPx = cellPx + gapPx
            val corner = CornerRadius(cellPx * 0.22f, cellPx * 0.22f)

            for (col in 0 until weeks) {
                val weekStart = firstWeekStart.plusWeeks(col.toLong())
                val x = col * stepPx
                for (row in 0 until 7) {
                    val date = weekStart.plusDays(row.toLong())
                    val y = row * stepPx
                    if (date.isAfter(today)) {
                        drawRoundRect(
                            color = HeatmapColors.Level0.copy(alpha = 0.35f),
                            topLeft = Offset(x, y),
                            size = Size(cellPx, cellPx),
                            cornerRadius = corner
                        )
                    } else {
                        val epochDay = date.toEpochDay()
                        val level = (levelsByEpochDay[epochDay] ?: 0).coerceIn(0, 4)
                        val cellColor = levelColors.getOrElse(level) { HeatmapColors.colorForLevel(level) }
                        drawRoundRect(
                            color = cellColor,
                            topLeft = Offset(x, y),
                            size = Size(cellPx, cellPx),
                            cornerRadius = corner
                        )
                        if (epochDay == selectedEpochDay) {
                            drawRoundRect(
                                color = DarkTextPrimary,
                                topLeft = Offset(x, y),
                                size = Size(cellPx, cellPx),
                                cornerRadius = corner,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        } else if (epochDay == todayEpochDay) {
                            drawRoundRect(
                                color = DarkTextPrimary.copy(alpha = 0.7f),
                                topLeft = Offset(x, y),
                                size = Size(cellPx, cellPx),
                                cornerRadius = corner,
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickLogSheet(
    activeGoals: List<GoalEntity>,
    dimensionsById: Map<Long, DimensionEntity>,
    todayEpochDay: Long,
    initialGoalId: Long? = null,
    initialDateEpochDay: Long = todayEpochDay,
    editingAction: ActionEntryEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long,
        goalId: Long,
        dateEpochDay: Long,
        title: String,
        durationMinutes: Int?,
        notes: String?,
        onError: (String) -> Unit
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedGoalId by remember(editingAction, initialGoalId, activeGoals) {
        mutableLongStateOf(
            editingAction?.goalId
                ?: initialGoalId?.takeIf { id -> activeGoals.any { it.id == id } }
                ?: activeGoals.firstOrNull()?.id
                ?: 0L
        )
    }
    var selectedDate by remember(editingAction, initialDateEpochDay) {
        mutableLongStateOf(editingAction?.date ?: initialDateEpochDay)
    }
    var title by remember(editingAction) { mutableStateOf(editingAction?.title ?: "") }
    var durationText by remember(editingAction) {
        mutableStateOf(editingAction?.durationMinutes?.toString() ?: "")
    }
    var notes by remember(editingAction) { mutableStateOf(editingAction?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DarkSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = if (editingAction == null) "Log action" else "Edit action",
                style = MaterialTheme.typography.headlineSmall,
                color = DarkTextPrimary
            )
            Spacer(Modifier.height(14.dp))

            if (activeGoals.isEmpty() && editingAction == null) {
                Text(
                    text = "Create a dimension and goal in Growth first before logging actions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DarkTextSecondary
                )
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Close")
                }
            } else {
                Text(
                    text = "Goal",
                    style = MaterialTheme.typography.titleSmall,
                    color = DarkTextSecondary
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val goalList = if (editingAction != null && activeGoals.none { it.id == editingAction.goalId }) {
                        activeGoals
                    } else activeGoals
                    goalList.forEach { goal ->
                        val dim = dimensionsById[goal.dimensionId]
                        val emoji = dim?.let { DimensionEmojis.resolve(it.iconKey) } ?: ""
                        val selected = selectedGoalId == goal.id
                        FilterChip(
                            selected = selected,
                            onClick = { selectedGoalId = goal.id },
                            label = {
                                Text(
                                    text = if (emoji.isNotEmpty()) "$emoji ${goal.title}" else goal.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentPrimary.copy(alpha = 0.22f),
                                selectedLabelColor = DarkTextPrimary
                            )
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorText = null },
                    label = { Text("What did you do?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { txt -> durationText = txt.filter { it.isDigit() } },
                        label = { Text("Minutes (optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.height(56.dp),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = "Date",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(DateFormatters.formatDayHeader(selectedDate, todayEpochDay))
                    }
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorText != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                editingAction?.id ?: 0L,
                                selectedGoalId,
                                selectedDate,
                                title,
                                durationText.toIntOrNull(),
                                notes
                            ) { msg -> errorText = msg }
                        },
                        enabled = selectedGoalId != 0L,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)
                    ) {
                        Text(if (editingAction == null) "Save" else "Update")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val todayMillis = DateFormatters.epochDayToMillis(todayEpochDay)
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateFormatters.epochDayToMillis(selectedDate),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis <= todayMillis
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            selectedDate = DateFormatters.epochMillisToEpochDay(millis)
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DimensionEditorDialog(
    existing: DimensionEntity? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, emoji: String, colorHex: String, onError: (String) -> Unit) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var emoji by remember(existing) {
        mutableStateOf(
            existing?.let { DimensionEmojis.resolve(it.iconKey) } ?: DimensionEmojis.DefaultEmoji
        )
    }
    var colorHex by remember(existing) {
        mutableStateOf(existing?.colorHex ?: HeatmapColors.DimensionPalette.first())
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = {
            Text(if (existing == null) "New dimension" else "Edit dimension")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 30) name = it; errorText = null },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Emoji",
                    style = MaterialTheme.typography.titleSmall,
                    color = DarkTextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DimensionEmojis.Presets.forEach { preset ->
                        val selected = emoji == preset
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selected) AccentPrimary.copy(alpha = 0.25f) else DarkSurfaceVariant
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 0.dp,
                                    color = if (selected) AccentPrimary else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { emoji = preset },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = preset, fontSize = 19.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = emoji,
                    onValueChange = { if (it.length <= 8) emoji = it },
                    label = { Text("Or type any emoji") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Color",
                    style = MaterialTheme.typography.titleSmall,
                    color = DarkTextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeatmapColors.DimensionPalette.forEach { hex ->
                        val selected = colorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(HeatmapColors.parseColor(hex))
                                .border(
                                    width = if (selected) 2.5.dp else 0.dp,
                                    color = if (selected) DarkTextPrimary else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, emoji, colorHex) { errorText = it } },
                colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalEditorDialog(
    existing: GoalEntity? = null,
    todayEpochDay: Long,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        type: GoalType,
        targetCount: Int?,
        deadlineDate: Long?,
        onError: (String) -> Unit
    ) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var type by remember(existing) { mutableStateOf(existing?.type ?: GoalType.OPEN) }
    var targetText by remember(existing) { mutableStateOf(existing?.targetCount?.toString() ?: "") }
    var deadlineDate by remember(existing) { mutableStateOf(existing?.deadlineDate) }
    var showDeadlinePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = {
            Text(if (existing == null) "New goal" else "Edit goal")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 60) title = it; errorText = null },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Type",
                    style = MaterialTheme.typography.titleSmall,
                    color = DarkTextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        GoalType.OPEN to "Open",
                        GoalType.COUNT_TARGET to "Target",
                        GoalType.DEADLINE to "Deadline"
                    ).forEach { (gType, label) ->
                        FilterChip(
                            selected = type == gType,
                            onClick = { type = gType },
                            label = { Text(label) }
                        )
                    }
                }

                if (type == GoalType.COUNT_TARGET) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { txt -> targetText = txt.filter { it.isDigit() } },
                        label = { Text("Target action count") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (type == GoalType.DEADLINE) {
                    OutlinedButton(
                        onClick = { showDeadlinePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            deadlineDate?.let { DateFormatters.formatEpochDay(it, includeYear = true) }
                                ?: "Pick deadline date"
                        )
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, description, type, targetText.toIntOrNull(), deadlineDate) {
                        errorText = it
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDeadlinePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateFormatters.epochDayToMillis(deadlineDate ?: todayEpochDay + 30)
        )
        DatePickerDialog(
            onDismissRequest = { showDeadlinePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            deadlineDate = DateFormatters.epochMillisToEpochDay(it)
                        }
                        showDeadlinePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDeadlinePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
fun MarkAchievedDialog(
    goalTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (note: String?) -> Unit
) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        title = { Text("Mark as achieved") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "\"$goalTitle\" will be saved in History.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DarkTextSecondary
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Reflection note (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(note.trim().ifEmpty { null }) },
                colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)
            ) {
                Text("Mark achieved")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
