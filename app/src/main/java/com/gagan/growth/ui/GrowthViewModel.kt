package com.gagan.growth.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gagan.growth.data.backup.BackupManager
import com.gagan.growth.data.backup.BackupPreview
import com.gagan.growth.data.backup.ImportMode
import com.gagan.growth.data.backup.ImportResult
import com.gagan.growth.data.db.entity.ActionEntryEntity
import com.gagan.growth.data.db.entity.DimensionEntity
import com.gagan.growth.data.db.entity.GoalEntity
import com.gagan.growth.data.prefs.PreferencesRepository
import com.gagan.growth.data.prefs.UserPreferences
import com.gagan.growth.data.repo.GrowthRepository
import com.gagan.growth.domain.model.DimensionEmojis
import com.gagan.growth.domain.model.GoalStatus
import com.gagan.growth.domain.model.GoalType
import com.gagan.growth.domain.model.HeatmapMetric
import com.gagan.growth.domain.model.WeekStartDay
import com.gagan.growth.domain.stats.StreakCalculator
import com.gagan.growth.domain.stats.StreakResult
import com.gagan.growth.widget.WidgetUpdater
import com.gagan.growth.work.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class GrowthUiState(
    val dimensions: List<DimensionEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    val actions: List<ActionEntryEntity> = emptyList(),
    val streak: StreakResult = StreakResult(0, 0),
    val todayEpochDay: Long = LocalDate.now().toEpochDay(),
    val preferences: UserPreferences = UserPreferences(),
    val isLoaded: Boolean = false
) {
    val activeDimensions: List<DimensionEntity>
        get() = dimensions.filter { !it.isArchived }

    val activeGoals: List<GoalEntity>
        get() = goals.filter { it.status == GoalStatus.ACTIVE }

    val historyGoals: List<GoalEntity>
        get() = goals.filter { it.status != GoalStatus.ACTIVE }
            .sortedByDescending { it.achievedAt ?: it.createdAt }

    val dimensionsById: Map<Long, DimensionEntity>
        get() = dimensions.associateBy { it.id }

    val goalsById: Map<Long, GoalEntity>
        get() = goals.associateBy { it.id }
}

@HiltViewModel
class GrowthViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: GrowthRepository,
    private val preferencesRepository: PreferencesRepository,
    private val backupManager: BackupManager,
    private val clock: Clock
) : ViewModel() {

    val uiState: StateFlow<GrowthUiState> = combine(
        repository.getAllDimensions(),
        repository.getAllGoals(),
        repository.getAllActions(),
        preferencesRepository.preferencesFlow
    ) { dimensions, goals, actions, prefs ->
        val today = LocalDate.now(clock).toEpochDay()
        val activeDays = actions.map { it.date }.toSet()
        val streak = StreakCalculator.calculateFromEpochDays(activeDays, today)
        GrowthUiState(
            dimensions = dimensions,
            goals = goals,
            actions = actions,
            streak = streak,
            todayEpochDay = today,
            preferences = prefs,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GrowthUiState(todayEpochDay = LocalDate.now(clock).toEpochDay())
    )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    private val _pendingBackupPreview = MutableStateFlow<BackupPreview?>(null)
    val pendingBackupPreview: StateFlow<BackupPreview?> = _pendingBackupPreview

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun dismissBackupPreview() {
        _pendingBackupPreview.value = null
    }

    private fun refreshWidget() {
        WidgetUpdater.refresh(context)
    }

    // --- Dimensions ---
    fun saveDimension(
        existingId: Long,
        name: String,
        emoji: String,
        colorHex: String,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            onError("Enter a dimension name.")
            return
        }
        viewModelScope.launch {
            try {
                val cleanEmoji = emoji.trim().ifEmpty { DimensionEmojis.DefaultEmoji }
                if (existingId == 0L) {
                    val nextOrder = (uiState.value.dimensions.maxOfOrNull { it.sortOrder } ?: -1) + 1
                    repository.insertDimension(
                        DimensionEntity(
                            name = cleanName,
                            colorHex = colorHex,
                            iconKey = cleanEmoji,
                            sortOrder = nextOrder
                        )
                    )
                } else {
                    val existing = repository.getDimensionById(existingId) ?: return@launch
                    repository.updateDimension(
                        existing.copy(
                            name = cleanName,
                            colorHex = colorHex,
                            iconKey = cleanEmoji
                        )
                    )
                }
                refreshWidget()
                onSuccess()
            } catch (e: Exception) {
                onError("A dimension with that name already exists.")
            }
        }
    }

    fun setDimensionArchived(id: Long, archived: Boolean) {
        viewModelScope.launch {
            repository.setDimensionArchived(id, archived)
            refreshWidget()
            _statusMessage.value = if (archived) "Dimension archived." else "Dimension restored."
        }
    }

    fun deleteDimension(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteDimension(id)
            refreshWidget()
            _statusMessage.value = "Dimension deleted."
            onDeleted()
        }
    }

    // --- Goals ---
    fun saveGoal(
        existingId: Long,
        dimensionId: Long,
        title: String,
        description: String,
        type: GoalType,
        targetCount: Int?,
        deadlineDate: Long?,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            onError("Enter a goal title.")
            return
        }
        viewModelScope.launch {
            val cleanDesc = description.trim().ifEmpty { null }
            val safeTarget = if (type == GoalType.COUNT_TARGET) targetCount?.takeIf { it > 0 } else null
            val safeDeadline = if (type == GoalType.DEADLINE) deadlineDate else null
            if (existingId == 0L) {
                repository.insertGoal(
                    GoalEntity(
                        dimensionId = dimensionId,
                        title = cleanTitle,
                        description = cleanDesc,
                        type = type,
                        targetCount = safeTarget,
                        deadlineDate = safeDeadline,
                        status = GoalStatus.ACTIVE
                    )
                )
            } else {
                val existing = repository.getGoalById(existingId) ?: return@launch
                repository.updateGoal(
                    existing.copy(
                        dimensionId = dimensionId,
                        title = cleanTitle,
                        description = cleanDesc,
                        type = type,
                        targetCount = safeTarget,
                        deadlineDate = safeDeadline
                    )
                )
            }
            refreshWidget()
            onSuccess()
        }
    }

    fun markGoalAchieved(id: Long, note: String?) {
        viewModelScope.launch {
            repository.markGoalAchieved(id, note?.trim()?.ifEmpty { null })
            refreshWidget()
            _statusMessage.value = "Goal moved to History."
        }
    }

    fun setGoalArchived(id: Long, archived: Boolean) {
        viewModelScope.launch {
            repository.setGoalArchived(id, archived)
            refreshWidget()
            _statusMessage.value = if (archived) "Goal archived." else "Goal restored to active."
        }
    }

    fun reopenGoal(id: Long) {
        viewModelScope.launch {
            repository.reopenGoal(id)
            refreshWidget()
            _statusMessage.value = "Goal reopened."
        }
    }

    fun deleteGoal(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteGoal(id)
            refreshWidget()
            _statusMessage.value = "Goal deleted."
            onDeleted()
        }
    }

    // --- Actions ---
    fun logAction(
        existingId: Long = 0L,
        goalId: Long,
        dateEpochDay: Long,
        title: String,
        durationMinutes: Int?,
        notes: String?,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            onError("Enter what you did.")
            return
        }
        val today = LocalDate.now(clock).toEpochDay()
        if (dateEpochDay > today) {
            onError("Cannot log actions in the future.")
            return
        }
        viewModelScope.launch {
            val cleanNotes = notes?.trim()?.ifEmpty { null }
            val cleanDuration = durationMinutes?.takeIf { it > 0 }?.coerceAtMost(1440)
            if (existingId == 0L) {
                repository.insertAction(
                    ActionEntryEntity(
                        goalId = goalId,
                        date = dateEpochDay,
                        title = cleanTitle,
                        notes = cleanNotes,
                        durationMinutes = cleanDuration,
                        units = 1,
                        isBackfilled = dateEpochDay < today
                    )
                )
            } else {
                val existing = repository.getActionById(existingId) ?: return@launch
                repository.updateAction(
                    existing.copy(
                        goalId = goalId,
                        date = dateEpochDay,
                        title = cleanTitle,
                        notes = cleanNotes,
                        durationMinutes = cleanDuration,
                        isBackfilled = existing.isBackfilled || dateEpochDay < today
                    )
                )
            }
            refreshWidget()
            _statusMessage.value = if (existingId == 0L) "Logged" else "Action updated"
            onSuccess()
        }
    }

    fun deleteAction(action: ActionEntryEntity, onUndoAvailable: (ActionEntryEntity) -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteAction(action.id)
            refreshWidget()
            onUndoAvailable(action)
        }
    }

    fun restoreAction(action: ActionEntryEntity) {
        viewModelScope.launch {
            repository.insertAction(action)
            refreshWidget()
        }
    }

    // --- Preferences ---
    fun setWeekStartDay(day: WeekStartDay) {
        viewModelScope.launch {
            preferencesRepository.setWeekStartDay(day)
            refreshWidget()
        }
    }

    fun setDefaultMetric(metric: HeatmapMetric) {
        viewModelScope.launch {
            preferencesRepository.setDefaultMetric(metric)
            refreshWidget()
        }
    }

    fun setNeglectThresholdDays(days: Int) {
        viewModelScope.launch {
            preferencesRepository.setNeglectThresholdDays(days)
        }
    }

    fun setWidgetDimensionId(dimensionId: Long?) {
        viewModelScope.launch {
            preferencesRepository.setWidgetDimensionId(dimensionId)
            refreshWidget()
            _statusMessage.value = if (dimensionId == null) {
                "Widget now shows all dimensions."
            } else {
                val name = uiState.value.dimensionsById[dimensionId]?.name ?: "dimension"
                "Widget now shows $name."
            }
        }
    }

    fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            preferencesRepository.setReminder(enabled, hour, minute)
            if (enabled) {
                ReminderScheduler.scheduleDaily(context, hour, minute)
                _statusMessage.value = "Daily reminder scheduled for %02d:%02d.".format(hour, minute)
            } else {
                ReminderScheduler.cancel(context)
                _statusMessage.value = "Daily reminder turned off."
            }
        }
    }

    // --- Backup & Restore ---
    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    backupManager.exportToJson(stream)
                } ?: error("Could not open destination file.")
                _statusMessage.value = "Backup exported."
            } catch (e: Exception) {
                _statusMessage.value = "Export failed: ${e.message}"
            }
        }
    }

    fun inspectBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val result = context.contentResolver.openInputStream(uri)?.use { stream ->
                    backupManager.inspectBackup(stream)
                } ?: Result.failure(IllegalArgumentException("Could not open selected file."))

                result.onSuccess { preview ->
                    _pendingBackupPreview.value = preview
                }.onFailure { err ->
                    _statusMessage.value = "Could not read backup: ${err.message}"
                }
            } catch (e: Exception) {
                _statusMessage.value = "Could not read backup: ${e.message}"
            }
        }
    }

    fun confirmRestoreBackup() {
        val preview = _pendingBackupPreview.value ?: return
        _pendingBackupPreview.value = null
        viewModelScope.launch {
            when (val result = backupManager.importFromJsonString(preview.rawJson, ImportMode.REPLACE)) {
                is ImportResult.Success -> {
                    refreshWidget()
                    _statusMessage.value = "Restored ${result.dimensionsCount} dimensions, ${result.goalsCount} goals, ${result.actionsCount} actions."
                }
                is ImportResult.Error -> _statusMessage.value = "Restore failed: ${result.message}"
                is ImportResult.InvalidVersion -> _statusMessage.value = "Unsupported backup version: ${result.version}"
                ImportResult.Oversized -> _statusMessage.value = "Backup file is too large (max 20 MB)."
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            refreshWidget()
            _statusMessage.value = "All data cleared."
        }
    }
}
