package com.gagan.growth.domain.model

enum class GoalType {
    OPEN,
    COUNT_TARGET,
    DEADLINE
}

enum class GoalStatus {
    ACTIVE,
    ACHIEVED,
    ARCHIVED
}

enum class HeatmapMetric {
    ACTION_COUNT,
    MINUTES
}

enum class WeekStartDay {
    MONDAY,
    SUNDAY
}

enum class TimeRange(val days: Int?, val label: String) {
    LAST_7_DAYS(7, "7d"),
    LAST_30_DAYS(30, "30d"),
    LAST_90_DAYS(90, "90d"),
    LAST_1_YEAR(365, "1y"),
    ALL_TIME(null, "All"),
    CUSTOM(null, "Custom")
}
