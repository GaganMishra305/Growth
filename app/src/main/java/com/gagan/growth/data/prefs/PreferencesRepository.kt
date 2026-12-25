package com.gagan.growth.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gagan.growth.domain.model.HeatmapMetric
import com.gagan.growth.domain.model.WeekStartDay
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.growthDataStore: DataStore<Preferences> by preferencesDataStore(name = "growth_prefs")

data class UserPreferences(
    val weekStartDay: WeekStartDay = WeekStartDay.MONDAY,
    val defaultMetric: HeatmapMetric = HeatmapMetric.ACTION_COUNT,
    val neglectThresholdDays: Int = 7,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 21,
    val reminderMinute: Int = 0,
    val widgetDimensionId: Long? = null
)

object PreferenceKeys {
    val WEEK_START_DAY = stringPreferencesKey("week_start_day")
    val DEFAULT_METRIC = stringPreferencesKey("default_metric")
    val NEGLECT_THRESHOLD_DAYS = intPreferencesKey("neglect_threshold_days")
    val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
    val REMINDER_HOUR = intPreferencesKey("reminder_hour")
    val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
    val WIDGET_DIMENSION_ID = longPreferencesKey("widget_dimension_id")
}

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val preferencesFlow: Flow<UserPreferences> = context.growthDataStore.data.map { prefs ->
        val weekStart = prefs[PreferenceKeys.WEEK_START_DAY]?.let {
            runCatching { WeekStartDay.valueOf(it) }.getOrNull()
        } ?: WeekStartDay.MONDAY

        val metric = prefs[PreferenceKeys.DEFAULT_METRIC]?.let {
            runCatching { HeatmapMetric.valueOf(it) }.getOrNull()
        } ?: HeatmapMetric.ACTION_COUNT

        val widgetDim = prefs[PreferenceKeys.WIDGET_DIMENSION_ID]?.takeIf { it > 0L }

        UserPreferences(
            weekStartDay = weekStart,
            defaultMetric = metric,
            neglectThresholdDays = (prefs[PreferenceKeys.NEGLECT_THRESHOLD_DAYS] ?: 7).coerceIn(3, 60),
            reminderEnabled = prefs[PreferenceKeys.REMINDER_ENABLED] ?: false,
            reminderHour = (prefs[PreferenceKeys.REMINDER_HOUR] ?: 21).coerceIn(0, 23),
            reminderMinute = (prefs[PreferenceKeys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
            widgetDimensionId = widgetDim
        )
    }

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun setWeekStartDay(day: WeekStartDay) {
        context.growthDataStore.edit { it[PreferenceKeys.WEEK_START_DAY] = day.name }
    }

    suspend fun setDefaultMetric(metric: HeatmapMetric) {
        context.growthDataStore.edit { it[PreferenceKeys.DEFAULT_METRIC] = metric.name }
    }

    suspend fun setNeglectThresholdDays(days: Int) {
        context.growthDataStore.edit { it[PreferenceKeys.NEGLECT_THRESHOLD_DAYS] = days.coerceIn(3, 60) }
    }

    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.growthDataStore.edit {
            it[PreferenceKeys.REMINDER_ENABLED] = enabled
            it[PreferenceKeys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[PreferenceKeys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setWidgetDimensionId(dimensionId: Long?) {
        context.growthDataStore.edit {
            if (dimensionId == null || dimensionId <= 0L) {
                it.remove(PreferenceKeys.WIDGET_DIMENSION_ID)
            } else {
                it[PreferenceKeys.WIDGET_DIMENSION_ID] = dimensionId
            }
        }
    }
}
