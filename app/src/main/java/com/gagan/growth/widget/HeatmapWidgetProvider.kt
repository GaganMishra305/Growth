package com.gagan.growth.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.room.Room
import com.gagan.growth.MainActivity
import com.gagan.growth.R
import com.gagan.growth.data.db.GrowthDatabase
import com.gagan.growth.data.prefs.PreferenceKeys
import com.gagan.growth.data.prefs.growthDataStore
import com.gagan.growth.domain.model.HeatmapMetric
import com.gagan.growth.domain.model.WeekStartDay
import com.gagan.growth.domain.stats.HeatLevelCalculator
import com.gagan.growth.domain.stats.StreakCalculator
import com.gagan.growth.ui.theme.HeatmapColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class HeatmapWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                updateWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                updateWidgets(context, appWidgetManager, intArrayOf(appWidgetId))
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, HeatmapWidgetProvider::class.java))
                if (ids.isNotEmpty()) {
                    val pendingResult = goAsync()
                    scope.launch {
                        try {
                            updateWidgets(context, manager, ids)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.gagan.growth.widget.REFRESH"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        suspend fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val today = LocalDate.now().toEpochDay()

            val prefs = runCatching { context.growthDataStore.data.first() }.getOrNull()
            val weekStartDay = prefs?.get(PreferenceKeys.WEEK_START_DAY)?.let {
                runCatching { WeekStartDay.valueOf(it) }.getOrNull()
            } ?: WeekStartDay.MONDAY
            val metric = prefs?.get(PreferenceKeys.DEFAULT_METRIC)?.let {
                runCatching { HeatmapMetric.valueOf(it) }.getOrNull()
            } ?: HeatmapMetric.ACTION_COUNT
            val focusDimensionId = prefs?.get(PreferenceKeys.WIDGET_DIMENSION_ID)?.takeIf { it > 0L }

            val db = Room.databaseBuilder(
                context,
                GrowthDatabase::class.java,
                GrowthDatabase.DATABASE_NAME
            ).build()

            var levelColors = HeatmapColors.LevelIntColors
            val (levelsByDay, currentStreak) = try {
                val actions = db.actionEntryDao().getAllSync()
                val goals = db.goalDao().getAllSync()
                val dims = db.dimensionDao().getAllSync()

                val focusDim = focusDimensionId?.let { id -> dims.firstOrNull { it.id == id } }
                val filteredActions = if (focusDim != null) {
                    val goalIds = goals.filter { it.dimensionId == focusDim.id }.map { it.id }.toSet()
                    levelColors = HeatmapColors.scaleIntColorsForHex(focusDim.colorHex)
                    actions.filter { it.goalId in goalIds }
                } else {
                    actions
                }

                val activeDays = filteredActions.map { it.date }.toSet()
                val levels = filteredActions.groupBy { it.date }.mapValues { (_, list) ->
                    val value = when (metric) {
                        HeatmapMetric.ACTION_COUNT -> list.size
                        HeatmapMetric.MINUTES -> list.sumOf { it.durationMinutes ?: 0 }
                    }
                    HeatLevelCalculator.calculate(value, metric)
                }
                val streak = StreakCalculator.calculateFromEpochDays(activeDays, today).currentStreak
                levels to streak
            } catch (_: Exception) {
                emptyMap<Long, Int>() to 0
            } finally {
                db.close()
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                2001,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val density = context.resources.displayMetrics.density
            // Render crisp high-DPI cells without double borders or nested background padding.
            val theme = HeatmapRenderTheme(
                backgroundColor = 0x00000000,
                borderColor = 0x00000000,
                levelColors = levelColors,
                todayOutlineColor = 0xFFF0EFEC.toInt(),
                drawCardFrame = false,
                paddingPx = 0f,
                cellGapPx = (2.5f * density).coerceIn(3f, 8f)
            )

            for (widgetId in appWidgetIds) {
                val options = manager.getAppWidgetOptions(widgetId)
                val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
                val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64)

                // Match widget_heatmap.xml paddings (12dp start + 14dp end + 10dp gap + 66dp streak column).
                val gridWidthDp = (minWidthDp - 102).coerceAtLeast(140)
                val gridHeightDp = (minHeightDp - 20).coerceAtLeast(44)

                // Scale slightly for crispness while staying well inside RemoteViews bitmap limits.
                val scale = density.coerceAtMost(2.0f)
                val widthPx = (gridWidthDp * scale).toInt().coerceIn(180, HeatmapBitmapRenderer.MAX_WIDTH_PX)
                val heightPx = (gridHeightDp * scale).toInt().coerceIn(64, HeatmapBitmapRenderer.MAX_HEIGHT_PX)

                val bitmap = HeatmapBitmapRenderer.render(
                    data = levelsByDay,
                    widthPx = widthPx,
                    heightPx = heightPx,
                    todayEpochDay = today,
                    weekStartDay = weekStartDay,
                    theme = theme
                )

                val streakText = currentStreak.toString()
                val streakSp = when {
                    streakText.length <= 2 -> 38f
                    streakText.length == 3 -> 30f
                    else -> 24f
                }

                val views = RemoteViews(context.packageName, R.layout.widget_heatmap).apply {
                    setImageViewBitmap(R.id.widget_heatmap, bitmap)
                    setTextViewText(R.id.widget_streak, streakText)
                    setTextViewTextSize(R.id.widget_streak, TypedValue.COMPLEX_UNIT_SP, streakSp)
                    setTextViewText(R.id.widget_streak_label, "day streak")
                    setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                }

                manager.updateAppWidget(widgetId, views)
            }
        }
    }
}
