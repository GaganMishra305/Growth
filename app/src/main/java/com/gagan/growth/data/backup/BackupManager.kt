package com.gagan.growth.data.backup

import androidx.room.withTransaction
import com.gagan.growth.data.db.GrowthDatabase
import com.gagan.growth.data.db.entity.ActionEntryEntity
import com.gagan.growth.data.db.entity.DimensionEntity
import com.gagan.growth.data.db.entity.GoalEntity
import com.gagan.growth.domain.model.DimensionEmojis
import com.gagan.growth.domain.model.GoalStatus
import com.gagan.growth.domain.model.GoalType
import com.gagan.growth.ui.theme.HeatmapColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupManager @Inject constructor(
    private val database: GrowthDatabase
) {
    companion object {
        const val CURRENT_VERSION = 1
        const val MAX_BACKUP_SIZE_BYTES = 20 * 1024 * 1024 // 20 MB
    }

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
        isLenient = true
    }

    suspend fun createBackup(): GrowthBackup = withContext(Dispatchers.IO) {
        GrowthBackup(
            version = CURRENT_VERSION,
            exportedAt = System.currentTimeMillis(),
            dimensions = database.dimensionDao().getAllSync(),
            goals = database.goalDao().getAllSync(),
            actions = database.actionEntryDao().getAllSync(),
            milestones = database.milestoneDao().getAllSync()
        )
    }

    suspend fun exportToJson(outputStream: OutputStream): Unit = withContext(Dispatchers.IO) {
        val backup = createBackup()
        val jsonString = json.encodeToString(GrowthBackup.serializer(), backup)
        outputStream.bufferedWriter().use { writer ->
            writer.write(jsonString)
        }
    }

    suspend fun inspectBackup(inputStream: InputStream): Result<BackupPreview> = withContext(Dispatchers.IO) {
        try {
            val bytes = inputStream.readNBytes(MAX_BACKUP_SIZE_BYTES + 1)
            if (bytes.size > MAX_BACKUP_SIZE_BYTES) {
                return@withContext Result.failure(IllegalArgumentException("Backup file exceeds 20 MB limit."))
            }
            val raw = String(bytes, Charsets.UTF_8)
            when (val parsed = parseBackupString(raw)) {
                is ParsedBackup.Success -> Result.success(
                    BackupPreview(
                        format = parsed.format,
                        version = parsed.backup.version,
                        dimensionsCount = parsed.backup.dimensions.size,
                        goalsCount = parsed.backup.goals.size,
                        actionsCount = parsed.backup.actions.size,
                        milestonesCount = parsed.backup.milestones.size,
                        rawJson = raw
                    )
                )
                is ParsedBackup.Error -> Result.failure(IllegalArgumentException(parsed.result.let {
                    when (it) {
                        is ImportResult.Error -> it.message
                        is ImportResult.InvalidVersion -> "Unsupported backup version: ${it.version}"
                        ImportResult.Oversized -> "Backup file exceeds 20 MB limit."
                        is ImportResult.Success -> ""
                    }
                }))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importFromJsonString(
        jsonString: String,
        mode: ImportMode = ImportMode.REPLACE
    ): ImportResult = withContext(Dispatchers.IO) {
        applyParsedBackup(parseBackupString(jsonString), mode)
    }

    suspend fun importFromJson(
        inputStream: InputStream,
        mode: ImportMode = ImportMode.REPLACE
    ): ImportResult = withContext(Dispatchers.IO) {
        val bytes = inputStream.readNBytes(MAX_BACKUP_SIZE_BYTES + 1)
        if (bytes.size > MAX_BACKUP_SIZE_BYTES) {
            return@withContext ImportResult.Oversized
        }
        val jsonString = String(bytes, Charsets.UTF_8)
        applyParsedBackup(parseBackupString(jsonString), mode)
    }

    private sealed interface ParsedBackup {
        data class Success(val backup: GrowthBackup, val format: BackupFormat) : ParsedBackup
        data class Error(val result: ImportResult) : ParsedBackup
    }

    private fun parseBackupString(jsonString: String): ParsedBackup {
        val root = try {
            json.parseToJsonElement(jsonString) as? JsonObject
                ?: return ParsedBackup.Error(ImportResult.Error("This file isn't a valid Growth backup JSON object."))
        } catch (e: Exception) {
            return ParsedBackup.Error(ImportResult.Error("Failed to parse backup JSON: ${e.message}"))
        }

        val appTag = root["app"]?.jsonPrimitive?.content
        val hasLegacyEntries = root.containsKey("entries") && !root.containsKey("actions")

        return if (appTag == "growth" || hasLegacyEntries) {
            parseLegacyBackup(jsonString)
        } else {
            parseNativeBackup(jsonString)
        }
    }

    private fun parseLegacyBackup(jsonString: String): ParsedBackup {
        val legacy = try {
            json.decodeFromString(LegacyGrowthBackup.serializer(), jsonString)
        } catch (e: Exception) {
            return ParsedBackup.Error(ImportResult.Error("Failed to parse Growth v1.0.0 backup: ${e.message}"))
        }

        if (legacy.app != "growth") {
            return ParsedBackup.Error(ImportResult.Error("This file isn't a Growth backup."))
        }
        if (legacy.version > CURRENT_VERSION || legacy.version < 1) {
            return ParsedBackup.Error(ImportResult.InvalidVersion(legacy.version))
        }

        // Preserve unique dimension names (Room has a unique index on dimensions.name).
        val seenNames = mutableSetOf<String>()
        val dimensions = legacy.dimensions.map { dim ->
            val baseName = dim.name.trim().ifEmpty { "Dimension ${dim.id}" }
            var uniqueName = baseName
            var suffix = 2
            while (!seenNames.add(uniqueName.lowercase())) {
                uniqueName = "$baseName ($suffix)"
                suffix++
            }
            val colorIndex = dim.colorIndex.mod(HeatmapColors.DimensionPalette.size)
            val emoji = dim.emoji.trim().ifEmpty { DimensionEmojis.DefaultEmoji }
            DimensionEntity(
                id = dim.id,
                name = uniqueName,
                colorHex = HeatmapColors.DimensionPalette[colorIndex],
                iconKey = emoji,
                sortOrder = dim.sortOrder,
                isArchived = dim.archived,
                createdAt = if (dim.createdAt > 0L) dim.createdAt else System.currentTimeMillis()
            )
        }

        val validDimIds = dimensions.map { it.id }.toSet()
        val goals = legacy.goals
            .filter { it.dimensionId in validDimIds }
            .map { goal ->
                val type = when {
                    goal.targetCount != null && goal.targetCount > 0 -> GoalType.COUNT_TARGET
                    goal.targetEpochDay != null -> GoalType.DEADLINE
                    else -> GoalType.OPEN
                }
                val status = when (goal.status) {
                    LegacyGoalStatus.ACTIVE -> GoalStatus.ACTIVE
                    LegacyGoalStatus.COMPLETED -> GoalStatus.ACHIEVED
                    LegacyGoalStatus.ARCHIVED -> GoalStatus.ARCHIVED
                }
                val achievedAtMillis = goal.completedEpochDay?.let { epochDay ->
                    LocalDate.ofEpochDay(epochDay).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                }
                val createdAtMillis = when {
                    goal.createdAt > 0L -> goal.createdAt
                    goal.startEpochDay > 0L -> LocalDate.ofEpochDay(goal.startEpochDay)
                        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    else -> System.currentTimeMillis()
                }
                GoalEntity(
                    id = goal.id,
                    dimensionId = goal.dimensionId,
                    title = goal.title.trim().ifEmpty { "Goal ${goal.id}" },
                    description = goal.description.trim().ifEmpty { null },
                    type = type,
                    targetCount = goal.targetCount,
                    deadlineDate = goal.targetEpochDay,
                    status = status,
                    createdAt = createdAtMillis,
                    achievedAt = achievedAtMillis,
                    achievementNote = goal.reflection.trim().ifEmpty { null }
                )
            }

        val validGoalIds = goals.map { it.id }.toSet()
        val actions = legacy.entries
            .filter { it.goalId in validGoalIds }
            .map { entry ->
                ActionEntryEntity(
                    id = entry.id,
                    goalId = entry.goalId,
                    date = entry.epochDay,
                    title = entry.title.trim().ifEmpty { "Logged action" },
                    notes = entry.note.trim().ifEmpty { null },
                    durationMinutes = entry.minutes.takeIf { it > 0 },
                    units = 1,
                    createdAt = if (entry.createdAt > 0L) entry.createdAt else System.currentTimeMillis(),
                    isBackfilled = false
                )
            }

        return ParsedBackup.Success(
            backup = GrowthBackup(
                version = legacy.version,
                exportedAt = System.currentTimeMillis(),
                dimensions = dimensions,
                goals = goals,
                actions = actions,
                milestones = emptyList()
            ),
            format = BackupFormat.LEGACY_V1
        )
    }

    private fun parseNativeBackup(jsonString: String): ParsedBackup {
        val backup = try {
            json.decodeFromString(GrowthBackup.serializer(), jsonString)
        } catch (e: Exception) {
            return ParsedBackup.Error(ImportResult.Error("Failed to parse backup JSON: ${e.message}"))
        }

        if (backup.version > CURRENT_VERSION || backup.version < 1) {
            return ParsedBackup.Error(ImportResult.InvalidVersion(backup.version))
        }

        for (dim in backup.dimensions) {
            if (dim.name.isBlank() || dim.name.length > 30) {
                return ParsedBackup.Error(
                    ImportResult.Error("Invalid dimension name: '${dim.name}' exceeds 30 characters or is blank")
                )
            }
        }
        for (goal in backup.goals) {
            if (goal.title.isBlank() || goal.title.length > 60) {
                return ParsedBackup.Error(
                    ImportResult.Error("Invalid goal title: '${goal.title}' exceeds 60 characters or is blank")
                )
            }
        }
        for (action in backup.actions) {
            if (action.title.isBlank() || action.title.length > 100) {
                return ParsedBackup.Error(
                    ImportResult.Error("Invalid action title: exceeds 100 characters or is blank")
                )
            }
            val dur = action.durationMinutes
            if (dur != null && (dur < 0 || dur > 1440)) {
                return ParsedBackup.Error(
                    ImportResult.Error("Invalid durationMinutes: $dur must be between 0 and 1440")
                )
            }
        }

        return ParsedBackup.Success(backup, BackupFormat.NATIVE)
    }

    private suspend fun applyParsedBackup(parsed: ParsedBackup, mode: ImportMode): ImportResult {
        if (parsed is ParsedBackup.Error) return parsed.result
        val success = parsed as ParsedBackup.Success
        val backup = success.backup

        database.withTransaction {
            if (mode == ImportMode.REPLACE) {
                database.clearAllTables()
                database.dimensionDao().insertAll(backup.dimensions)
                database.goalDao().insertAll(backup.goals)
                database.actionEntryDao().insertAll(backup.actions)
                database.milestoneDao().insertAll(backup.milestones)
            } else {
                val existingNames = database.dimensionDao().getAllSync().map { it.name.lowercase() }.toMutableSet()
                val dimIdMap = mutableMapOf<Long, Long>()
                for (dim in backup.dimensions) {
                    var candidateName = dim.name
                    if (!existingNames.add(candidateName.lowercase())) {
                        candidateName = "${dim.name} (Imported)"
                        var n = 2
                        while (!existingNames.add(candidateName.lowercase())) {
                            candidateName = "${dim.name} (Imported $n)"
                            n++
                        }
                    }
                    val newId = database.dimensionDao().insert(dim.copy(id = 0, name = candidateName))
                    dimIdMap[dim.id] = newId
                }

                val goalIdMap = mutableMapOf<Long, Long>()
                for (goal in backup.goals) {
                    val newDimId = dimIdMap[goal.dimensionId] ?: continue
                    val newGoalId = database.goalDao().insert(goal.copy(id = 0, dimensionId = newDimId))
                    goalIdMap[goal.id] = newGoalId
                }

                for (action in backup.actions) {
                    val newGoalId = goalIdMap[action.goalId] ?: continue
                    database.actionEntryDao().insert(action.copy(id = 0, goalId = newGoalId))
                }

                for (milestone in backup.milestones) {
                    val newGoalId = goalIdMap[milestone.goalId] ?: continue
                    database.milestoneDao().insert(milestone.copy(id = 0, goalId = newGoalId))
                }
            }
        }

        return ImportResult.Success(
            dimensionsCount = backup.dimensions.size,
            goalsCount = backup.goals.size,
            actionsCount = backup.actions.size,
            milestonesCount = backup.milestones.size,
            format = success.format
        )
    }
}
