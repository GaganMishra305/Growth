# Growth

Offline-first personal growth tracker for Android with a GitHub-dark aesthetic, blue activity heatmap, life dimensions, goals, milestones, analytics, and a 4x1 home-screen heatmap widget.

## Screenshots

| Analytics & Heatmap | History | Home Widget |
| --- | --- | --- |
| ![Analytics](Screenshot_20261226_120747_Growth.jpg) | ![History](Screenshot_20261226_120741_Growth.jpg) | ![Widget](Screenshot_20261226_120728_One%20UI%20Home.jpg) |

## Features

- **Dimensions & Goals**: Organize life into custom Dimensions (emoji, accent color, ordering) and Goals (`OPEN`, `COUNT_TARGET`, `DEADLINE`) with optional milestones.
- **Forgiving Daily Logging**: Quick-log actions via the center `+ Log` button, attach optional duration and notes, and backfill past dates (never future dates).
- **Blue Contribution Heatmap & Analytics**: Inspect 7d / 30d / 90d / 1y / All activity heatmaps by action count or minutes, current and longest streaks, dimension balance bars, and neglect detection for quiet dimensions.
- **History**: Browse achieved and archived goals, reopen goals, and review completion stats.
- **4x1 Home-Screen Widget**: Glance-backed heatmap widget rendering recent weeks of activity and your current streak directly on the home screen.
- **Offline-First & JSON Backup**: Zero network permissions; export and restore full app data as JSON via `kotlinx.serialization`, plus optional WorkManager daily reminders.

## Tech Stack

- **Language**: Kotlin 2.0.21
- **UI**: Jetpack Compose + Material 3 (dark theme)
- **DI**: Hilt (KSP)
- **Database**: Room (SQLite with exported schemas)
- **Charts**: Custom Compose Canvas & Bitmap renderer
- **Widget & Background**: Jetpack Glance, WorkManager, DataStore Preferences
- **Testing**: JUnit4, Turbine, MockK, Room Testing, Robolectric
- **Min / Target SDK**: 26 / 35

## Build & Test

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

> Release signing expects `signing/keystore.properties` (excluded from git).
