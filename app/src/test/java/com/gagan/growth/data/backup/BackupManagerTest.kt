package com.gagan.growth.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gagan.growth.data.db.GrowthDatabase
import com.gagan.growth.data.db.entity.ActionEntryEntity
import com.gagan.growth.data.db.entity.DimensionEntity
import com.gagan.growth.data.db.entity.GoalEntity
import com.gagan.growth.data.db.entity.MilestoneEntity
import com.gagan.growth.domain.model.GoalStatus
import com.gagan.growth.domain.model.GoalType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
class BackupManagerTest {

    private lateinit var db: GrowthDatabase
    private lateinit var backupManager: BackupManager

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GrowthDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        backupManager = BackupManager(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun testBackupExportWipeImportRoundTrip() = runBlocking {
        // Seed initial data
        val dimId = db.dimensionDao().insert(
            DimensionEntity(name = "Education", colorHex = "#2F81F7", iconKey = "school", sortOrder = 0)
        )
        val goalId = db.goalDao().insert(
            GoalEntity(
                dimensionId = dimId,
                title = "Android Architecture",
                type = GoalType.COUNT_TARGET,
                targetCount = 10,
                status = GoalStatus.ACTIVE
            )
        )
        val actionId = db.actionEntryDao().insert(
            ActionEntryEntity(
                goalId = goalId,
                date = 20700L,
                title = "Lesson 1: MVI and Compose",
                durationMinutes = 60,
                units = 1
            )
        )
        val milestoneId = db.milestoneDao().insert(
            MilestoneEntity(goalId = goalId, title = "Setup Room", isDone = true)
        )

        // 1. Export
        val outputStream = ByteArrayOutputStream()
        backupManager.exportToJson(outputStream)
        val jsonBytes = outputStream.toByteArray()
        assertTrue(jsonBytes.isNotEmpty())

        // 2. Wipe DB
        db.clearAllTables()
        assertEquals(0, db.dimensionDao().getAllSync().size)
        assertEquals(0, db.goalDao().getAll().let { db.actionEntryDao().getTotalCount() })

        // 3. Import
        val inputStream = ByteArrayInputStream(jsonBytes)
        val result = backupManager.importFromJson(inputStream, ImportMode.REPLACE)
        assertTrue(result is ImportResult.Success)

        // 4. Verify restored equality
        val restoredDim = db.dimensionDao().getById(dimId)
        val restoredGoal = db.goalDao().getById(goalId)
        val restoredAction = db.actionEntryDao().getById(actionId)
        val restoredMilestone = db.milestoneDao().getById(milestoneId)

        assertEquals("Education", restoredDim?.name)
        assertEquals("Android Architecture", restoredGoal?.title)
        assertEquals("Lesson 1: MVI and Compose", restoredAction?.title)
        assertEquals(60, restoredAction?.durationMinutes)
        assertEquals("Setup Room", restoredMilestone?.title)
        assertEquals(true, restoredMilestone?.isDone)
    }

    @Test
    fun testCorruptedJsonRejected() = runBlocking {
        val corruptedJson = "{ invalid json content ... "
        val result = backupManager.importFromJson(ByteArrayInputStream(corruptedJson.toByteArray()))
        assertTrue(result is ImportResult.Error)
    }

    @Test
    fun testInvalidVersionRejected() = runBlocking {
        val invalidVersionJson = """
            {
               "version": 999,
               "exportedAt": 1234567,
               "dimensions": [],
               "goals": [],
               "actions": [],
               "milestones": []
            }
        """.trimIndent()
        val result = backupManager.importFromJson(ByteArrayInputStream(invalidVersionJson.toByteArray()))
        assertTrue(result is ImportResult.InvalidVersion)
    }

    @Test
    fun testOversizedFieldRejected() = runBlocking {
        val oversizedDimName = "A".repeat(35) // Limit is 30
        val oversizedJson = """
            {
               "version": 1,
               "exportedAt": 1234567,
               "dimensions": [
                   {"id": 1, "name": "$oversizedDimName", "colorHex": "#FFFFFF", "iconKey": "star", "sortOrder": 0, "isArchived": false, "createdAt": 100}
               ],
               "goals": [],
               "actions": [],
               "milestones": []
            }
        """.trimIndent()
        val result = backupManager.importFromJson(ByteArrayInputStream(oversizedJson.toByteArray()))
        assertTrue(result is ImportResult.Error)
    }

    @Test
    fun testLegacyV1BackupImportRoundTrip() = runBlocking {
        val legacyJson = """
            {
                "app": "growth",
                "version": 1,
                "exportedAt": "2026-12-26T11:00:00Z",
                "dimensions": [
                    {
                        "id": 1,
                        "name": "Engineering",
                        "emoji": "💻",
                        "colorIndex": 0,
                        "description": "Core software craft",
                        "sortOrder": 0,
                        "archived": false,
                        "createdAt": 1700000000000
                    },
                    {
                        "id": 2,
                        "name": "Fitness",
                        "emoji": "🏃",
                        "colorIndex": 6,
                        "description": "",
                        "sortOrder": 1,
                        "archived": true,
                        "createdAt": 1700000000000
                    }
                ],
                "goals": [
                    {
                        "id": 10,
                        "dimensionId": 1,
                        "title": "Finish Rust book",
                        "description": "Chapters 1 to 20",
                        "status": "COMPLETED",
                        "targetCount": 20,
                        "targetEpochDay": null,
                        "startEpochDay": 20000,
                        "completedEpochDay": 20050,
                        "reflection": "Learned ownership thoroughly",
                        "sortOrder": 0,
                        "createdAt": 1700000000000
                    },
                    {
                        "id": 11,
                        "dimensionId": 2,
                        "title": "Morning runs",
                        "description": "",
                        "status": "ARCHIVED",
                        "targetCount": null,
                        "targetEpochDay": null,
                        "startEpochDay": 20010,
                        "completedEpochDay": null,
                        "reflection": "",
                        "sortOrder": 1,
                        "createdAt": 1700000000000
                    }
                ],
                "entries": [
                    {
                        "id": 100,
                        "goalId": 10,
                        "epochDay": 20049,
                        "title": "Chapter 19 macros",
                        "note": "Tough but rewarding",
                        "minutes": 45,
                        "createdAt": 1700001000000
                    }
                ]
            }
        """.trimIndent()

        val result = backupManager.importFromJson(
            ByteArrayInputStream(legacyJson.toByteArray(Charsets.UTF_8)),
            ImportMode.REPLACE
        )
        assertTrue(result is ImportResult.Success)
        val success = result as ImportResult.Success
        assertEquals(BackupFormat.LEGACY_V1, success.format)
        assertEquals(2, success.dimensionsCount)
        assertEquals(2, success.goalsCount)
        assertEquals(1, success.actionsCount)

        val dim1 = db.dimensionDao().getById(1)
        assertEquals("Engineering", dim1?.name)
        assertEquals("💻", dim1?.iconKey)
        assertEquals(false, dim1?.isArchived)

        val dim2 = db.dimensionDao().getById(2)
        assertEquals("🏃", dim2?.iconKey)
        assertEquals(true, dim2?.isArchived)

        val goal10 = db.goalDao().getById(10)
        assertEquals(GoalStatus.ACHIEVED, goal10?.status)
        assertEquals(GoalType.COUNT_TARGET, goal10?.type)
        assertEquals(20, goal10?.targetCount)
        assertEquals("Learned ownership thoroughly", goal10?.achievementNote)

        val goal11 = db.goalDao().getById(11)
        assertEquals(GoalStatus.ARCHIVED, goal11?.status)

        val action100 = db.actionEntryDao().getById(100)
        assertEquals(20049L, action100?.date)
        assertEquals(45, action100?.durationMinutes)
        assertEquals("Tough but rewarding", action100?.notes)
    }
}
