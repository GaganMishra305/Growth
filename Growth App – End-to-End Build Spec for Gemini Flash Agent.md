# Growth App – End-to-End Build Spec

*For: Gemini Flash development agent · Owner: Gagan · Platform: Android (native) · Status: v1.0 spec*

---

## 0. How to Use This Document (Read First)

You are an autonomous engineering agent. Your job is to **build, test, and deliver** an Android app called **Growth**, plus a **4x1 home-screen heatmap widget**. This document is the single source of truth.

**Operating rules (non-negotiable):**

1. Work **phase by phase** (Section 11). Do not start a phase until the previous phase's *gate* passes.
2. After every phase, run the commands listed in its gate and **paste the real output** into `/docs/build-log.md`. Never claim something works without command output proving it.
3. No placeholders. No `TODO`, no `// implement later`, no fake data in production code paths, no stubbed screens. Every screen listed must be fully functional.
4. Prefer **boring, standard, well-known** libraries. Do not invent APIs. If unsure an API exists, check the official Android docs or compile a tiny sample first.
5. If a build or test fails: read the full error, fix the root cause, re-run. After **3 failed attempts** on the same error, write the error and what you tried to `/docs/blockers.md`, try a simpler alternative, and continue.
6. Keep files small (target < 300 lines each). One responsibility per file.
7. Where this spec says **MUST** it is required; **SHOULD** is strongly preferred; **MAY** is optional (do last).
8. If the spec is ambiguous, choose the simplest option consistent with the product intent in Section 1, record the decision in `/docs/decisions.md`, and move on. Do not stop to ask.

---

## 1. Product Overview

**Growth** is a personal growth tracker for someone who loves tracking progress (like a GitHub contribution graph) but wants it across **all areas of life**, not just coding.

**Core idea:** Life is split into **Dimensions** (e.g., Education, Animation, D3, Fitness). Each Dimension has multiple **Goals** (e.g., Education → "Agent course", "Rust course"). Every day the user logs **Actions** (things they did), each attached to exactly one Goal. All visuals, streaks, and the home-screen widget derive from those Actions.

**Why it exists:** The user's job consumes most time; they need visibility into which life dimensions are being neglected, and a motivating daily-streak system that is **forgiving** (past days can be backfilled).

**Design identity:** Dark theme only, GitHub-dark inspired, with a **blue** contribution heatmap (the user already has GitHub's green one).

---

## 2. Technical Stack (Fixed – Do Not Substitute)

| Concern | Choice |
| --- | --- |
| Language | Kotlin (2.0.x) |
| UI | Jetpack Compose + Material 3 (custom dark color scheme, **no dynamic color**) |
| Architecture | MVVM + Repository, unidirectional data flow (StateFlow) |
| DI | Hilt (KSP) |
| Database | Room (SQLite), with exported schemas and migration tests |
| Async | Kotlin Coroutines + Flow |
| Navigation | Navigation-Compose, type-safe routes |
| Widget | Jetpack Glance (`androidx.glance:glance-appwidget`) |
| Background | WorkManager (reminders, widget refresh) |
| Settings | DataStore (Preferences) |
| Charts | **Custom Compose Canvas** composables (no chart library, avoids dependency breakage) |
| Serialization | kotlinx.serialization (JSON backup/export) |
| Build | Gradle Kotlin DSL + version catalog (`libs.versions.toml`) |
| SDK | minSdk 26, targetSdk/compileSdk 35 |
| Testing | JUnit4, Turbine, MockK, Room testing, Compose UI test, Robolectric (for widget bitmap) |

**Known-good starting versions** (bump only if a build error requires it; log the change): AGP 8.7.x, Kotlin 2.0.21, KSP matching Kotlin, Compose BOM 2024.10.01, Room 2.6.1, Hilt 2.52, Glance 1.1.1, WorkManager 2.9.1, Navigation-Compose 2.8.x, DataStore 1.1.1.

**Package:** `com.gagan.growth`  ·  **App name:** `Growth`  ·  **Offline-first, no network permission** (no INTERNET permission in the manifest at all).

---

## 3. Domain Model & Data Layer

All dates are `LocalDate` stored as epoch-day `Long` (timezone-safe). Timestamps are epoch millis `Long`. IDs are auto-generated `Long`.

### 3.1 Entities

**Dimension**

- `id`, `name` (unique, non-blank, ≤ 30 chars), `colorHex` (from preset palette of 12), `iconKey` (string from a fixed icon set of \~20 Material icons), `sortOrder`, `isArchived`, `createdAt`

**Goal**

- `id`, `dimensionId` (FK → Dimension, cascade delete), `title` (≤ 60), `description` (nullable), `type` (`OPEN` | `COUNT_TARGET` | `DEADLINE`), `targetCount` (nullable, for COUNT\_TARGET: e.g., 30 lessons), `deadlineDate` (nullable), `status` (`ACTIVE` | `ACHIEVED` | `ARCHIVED`), `createdAt`, `achievedAt` (nullable), `achievementNote` (nullable)

**ActionEntry**

- `id`, `goalId` (FK → Goal, cascade delete), `date` (epoch day), `title` (≤ 100), `notes` (nullable), `durationMinutes` (nullable, 0–1440), `units` (default 1; used for COUNT\_TARGET progress), `createdAt`, `isBackfilled` (true if `date` < date of creation)

**Milestone** (optional sub-steps of a Goal)

- `id`, `goalId` (FK, cascade), `title`, `isDone`, `doneAt`, `sortOrder`

### 3.2 Rules

- Indices on `ActionEntry(date)`, `ActionEntry(goalId, date)`, `Goal(dimensionId, status)`.
- An Action **MUST** belong to an `ACTIVE` goal when created. Editing history of achieved goals is allowed (backfill after achievement is allowed but warns).
- Dates **MUST NOT** be in the future. Past dates are unrestricted (no cutoff).
- Deleting a Dimension or Goal **MUST** show a confirm dialog stating how many actions will be removed, and offer **Archive** as the safer alternative.
- Deleting an Action shows an **Undo** snackbar (soft delete window of 5 seconds, implemented via delayed commit).
- DB exports schema JSON to `/app/schemas`. Version starts at 1; every future change needs a tested migration.

### 3.3 Derived Metrics (pure Kotlin functions in `domain/`, fully unit-tested)

- **Daily activity value** for a date = per user setting: `ACTION_COUNT` (default) or `MINUTES`.
- **Heat level (0–4)**: level 0 = no activity. For ACTION\_COUNT: 1 action → L1, 2 → L2, 3–4 → L3, 5+ → L4. For MINUTES: 1–29 → L1, 30–59 → L2, 60–119 → L3, 120+ → L4. Thresholds are constants in one file.
- **Current streak**: consecutive days ending today (or yesterday if today has no activity yet) with ≥ 1 action. **Longest streak**: max consecutive run in all history. Both recompute automatically after backfilling.
- **Goal progress**: COUNT\_TARGET → `sum(units)/targetCount`; others → milestone completion ratio if milestones exist, else null (shows total actions & days active).
- **Dimension balance score**: share of total activity per dimension over a chosen window (7/30/90 days).
- **Neglect detection**: a non-archived dimension with zero actions in the last N days (default 7, configurable).

---

## 4. Feature Specification

Bottom navigation with **4 tabs**: **Growth · Track · Analytics · Achievements**, plus a global **center FAB "+ Log"** on Growth/Track/Analytics that opens the Quick Log sheet. Settings is reached from a gear icon in the top bar.

### 4.1 Growth Section (Dimensions & Goals) — MUST

- Home shows a list of **Dimension cards** (color accent, icon, name, number of active goals, streak/last-active text such as "Last active 3 days ago", and a thin balance bar showing share of last 30 days).
- Tap a card → **Dimension Detail**: list of its goals (active first), each with progress indicator, last action date, total actions. Archived and achieved goals under a collapsible section.
- **Create/Edit Dimension** (name, color from palette, icon). Reorder via long-press drag (SHOULD) or up/down buttons (MUST fallback).
- **Create/Edit Goal**: title, description, type, target count or deadline, milestones list (add/remove/reorder).
- **Goal Detail**: header stats (total actions, days active, total minutes, current/longest goal-streak), mini heatmap for this goal (last 26 weeks, blue), milestones checklist, recent actions, buttons: **Log action**, **Mark achieved**, **Archive**, **Edit**.
- **Mark achieved**: dialog with optional note; sets status `ACHIEVED`, `achievedAt = now`; plays a short celebratory animation (subtle confetti on Canvas, ≤ 1.5 s, respects "reduce motion" setting).
- Empty states with a clear call to action ("Create your first dimension").
- Seed suggestions on first launch: offer (skippable) preset dimensions (Education, Fitness, Creativity, Health, Social, Finance) — user taps to add.

### 4.2 Tracking Section — MUST

- **Today panel** at top: today's date, today's heat level chip, current streak, quick "Log action" button.
- **Timeline**: scrollable `LazyColumn` of days (newest first), each day a sticky header (e.g., "Sat, 17 Oct 2026 · 3 actions · 95 min") followed by its actions. Each action row: goal title, dimension color dot, action title, duration, notes preview.
- **Missing days are shown** as muted empty rows ("No activity – add one") within the last 60 days to make potholes visible; tapping opens Quick Log pre-set to that date.
- **Filters** (chips + bottom sheet): by Dimension (multi), by Goal (multi), date range. Filters persist while the app is open. A "Clear filters" chip appears when active.
- **Search** by action title/notes (SHOULD).
- **Quick Log sheet** (used everywhere): fields = Goal picker (grouped by dimension, recent goals first), Title (autofocus), Date (default today; **date picker allows any past date**, future disabled), Duration (optional, quick chips 15/30/60/90 + custom), Units (only shown for COUNT\_TARGET goals), Notes (optional). Buttons: **Save** and **Save & add another**. A backfilled save shows a subtle "Backfilled" tag on the row.
- Edit/Delete action via row tap → detail sheet. Swipe-to-delete with Undo.
- **Duplicate action** ("Log again today") from any row (SHOULD).
- Pagination: Room `PagingSource` or windowed queries; the timeline **MUST** stay smooth with 10,000 actions.

### 4.3 Analytics Section — MUST (core segment)

A scrollable dashboard with a **global filter bar** at the top: Dimension (all/one/multiple), Goal (within chosen dimensions), Range (7d / 30d / 90d / 1y / All / Custom), Metric (Actions / Minutes). Every chart respects these filters.

Charts (all custom Canvas, animated on first show, with tap-to-inspect tooltips):

1. **Contribution Heatmap** (blue, GitHub-style, 7 rows × weeks, horizontally scrollable, month labels, weekday labels Mon/Wed/Fri, legend "Less ▢▢▢▢▢ More"). Tap a cell → bottom sheet listing that day's actions with an **Add action to this day** button.
2. **Streak card**: current, longest, total active days, active-day % in range.
3. **Balance Radar** (spider chart): one axis per dimension, value = share of activity in range. This is the key chart for spotting neglected life areas.
4. **Stacked bar chart**: activity per week (or per day for ≤ 30d), stacked by dimension color.
5. **Line chart**: cumulative activity or trend over time, one line per selected dimension/goal.
6. **Donut chart**: time/action share by dimension; drill-down to goals within a dimension on tap.
7. **Day-of-week bar chart** and **Hour-of-day** (hour-of-day only uses `createdAt`; label it "when you log").
8. **Goal progress list**: horizontal bars for each active goal (progress % or days-active).
9. **Dimension comparison table**: rows = dimensions; columns = actions, minutes, active days, last active.
10. **Insights strip** (rule-based, no AI/network): e.g., "You haven't logged Animation for 9 days", "Best day of week: Sunday", "Education is up 40% vs previous period".

Export: share any chart as a PNG (SHOULD) via Android share sheet using a `FileProvider`.

### 4.4 Past Achievements — MUST

- Grid/list of achieved goals, newest first, each card shows: title, dimension chip, achieved date, time taken (created → achieved), total actions, total minutes, achievement note.
- Filter chips by Dimension; sort by date achieved / duration taken / total effort.
- Summary header: total goals achieved, achieved this year/month, "most achieved dimension".
- Tap → read-only Goal Detail with its full history and a **Reopen goal** action.
- Empty state with motivational copy.

### 4.5 Settings — MUST

- Heatmap metric (Actions / Minutes), week start day (Mon/Sun)
- Daily reminder: on/off + time (default 21:00), and a **"Streak at risk"** reminder at a second configurable time only if nothing logged today
- Neglect alert threshold (days) and toggle
- Reduce motion toggle
- **Backup & restore**: export all data to JSON via `ACTION_CREATE_DOCUMENT`, import via `ACTION_OPEN_DOCUMENT` (with validation and a confirm step: *merge* or *replace*); CSV export of actions (SHOULD)
- Optional **biometric/app lock** (MAY)
- About screen with app version, build number
- "Delete all data" with a double confirmation

---

## 5. Home-Screen Widget (4×1, Blue Heatmap) — MUST

**Reference:** the GitHub Mobile Android widget: a single rounded card containing a contribution grid, tap opens the app.

**Spec:**

- Built with **Glance**; `AppWidgetProviderInfo`: `targetCellWidth=4`, `targetCellHeight=1`, `minWidth=250dp`, `minHeight=40dp`, `resizeMode=horizontal|vertical`, `updatePeriodMillis=0` (we self-refresh), `widgetCategory=home_screen`, preview layout/image provided.
- Content: **7 rows (Mon–Sun per week-start setting) × as many weeks as fit the widget width**, ending with the current week; the most recent week is rightmost. Today's cell has a thin lighter outline.
- **Rendering approach (important for reliability):** draw the grid to a `Bitmap` with `android.graphics.Canvas` inside a pure function `HeatmapBitmapRenderer.render(data, widthPx, heightPx, theme): Bitmap`, then display via Glance `Image(provider = ImageProvider(bitmap))`. Cap the bitmap at ≤ 600×240 px (RemoteViews memory limit). Do not use hundreds of Glance `Box` elements.
- Cell size is computed from available size using `LocalSize`; cells are rounded squares with \~15% corner radius and 2px gaps. Use `SizeMode.Exact`.
- Card: rounded corners 16dp, background `#0D1117` with 1px border `#30363D`. Optional tiny footer text is **not** shown at 4×1 (keep it clean like GitHub's).
- **Tap action:** opens `MainActivity` on the Track tab with Quick Log opened for today (deep link extra `open_quick_log=true`).
- **Refresh triggers:** after any Action insert/update/delete (repository calls `GrowthWidget().updateAll(context)`), on `ACTION_DATE_CHANGED`/`TIME_SET`/`TIMEZONE_CHANGED` broadcasts, on boot, and a unique periodic WorkManager job every 1 hour. Midnight rollover **MUST** correctly shift the grid.
- Widget respects the heatmap metric setting.
- **MAY (stretch):** widget configuration activity letting the user pick "All dimensions" or a specific dimension, stored per `appWidgetId`.
- Widget **MUST NOT** crash when the DB is empty (renders an all-empty grid) or during first-install before the app has been opened.

---

## 6. Visual Design System (Dark, Blue Heatmap)

**Colors (MUST use exactly):**

| Token | Hex |
| --- | --- |
| background | `#0D1117` |
| surface | `#161B22` |
| surfaceVariant | `#21262D` |
| outline/border | `#30363D` |
| textPrimary | `#E6EDF3` |
| textSecondary | `#8B949E` |
| accent (primary) | `#2F81F7` |
| success | `#3FB950` (used only for "achieved" check marks, not heatmap) |
| warning | `#D29922` · error `#F85149` |

**Heatmap blue scale (5 levels):** L0 `#161B22` · L1 `#0C2D6B` · L2 `#1158C7` · L3 `#388BFD` · L4 `#79C0FF`. Same scale is used in the app heatmap, goal mini-heatmaps, and the widget (single shared constants file).

**Dimension palette (12):** `#2F81F7 #A371F7 #F778BA #FF7B72 #FFA657 #D29922 #3FB950 #56D364 #39C5CF #79C0FF #DB61A2 #8B949E`.

**Typography:** system sans (Roboto) for UI; monospace for numbers/stat chips (GitHub vibe). **Shape:** 12dp cards, 8dp chips, 16dp sheets. **Motion:** 150–300 ms, ease-out; honor Reduce Motion.

App is **dark only** (set `android:forceDarkAllowed=false`, use a custom `darkColorScheme`; status/nav bars dark with light icons, edge-to-edge).

---

## 7. Additional Functional Features (Beyond the Brief)

Implement all **MUST/SHOULD** items; **MAY** items last.

- **Streak forgiveness via backfill** (MUST, already in 4.2) plus a **"Fix my streak" prompt**: when a single missing day sits between two active days, show a gentle nudge in Track to add it.
- **Neglect alerts / balance nudges** (MUST): notification + dashboard banner for dimensions idle beyond the threshold.
- **Weekly review card** (SHOULD): every Sunday evening, a notification and an in-app summary (actions, minutes, best dimension, most neglected dimension, goals progressed).
- **Goal templates** (SHOULD): quick-start templates (e.g., "Complete a course" with milestones Start / 25% / 50% / 75% / Finish).
- **Milestones** (MUST for goals, see 4.1) with auto-achieve suggestion when all are done.
- **Daily intention** (MAY): choose up to 3 goals to focus on today; shown on Today panel.
- **Tags** on actions (MAY).
- **Quick-log via launcher shortcut** (SHOULD): static app shortcut "Log action".
- **Undo everywhere destructive** (MUST).
- **Calendar-style month view** in Track (MAY).
- **Data safety:** Auto-backup rules (`android:allowBackup` with explicit `dataExtractionRules`) (SHOULD); periodic local JSON auto-export to app-specific storage (MAY).

---

## 8. Non-Functional Requirements

| Area | Requirement |
| --- | --- |
| Performance | Cold start < 1.5 s on a mid-range emulator; timeline and heatmap stay at 60 fps with 10,000 actions / 5 years of data; all DB access off main thread; heatmap data from a single aggregated SQL `GROUP BY date` query |
| Reliability | No crashes on rotation, process death (use `rememberSaveable`/`SavedStateHandle`), empty DB, huge text, timezone/DST change, or system clock change |
| Offline & Privacy | 100% local; **no INTERNET permission**, no analytics SDKs, no ads |
| Accessibility | Content descriptions on all icons/charts (charts expose a text summary), 48dp touch targets, contrast ≥ 4.5:1 for text, supports font scale up to 200% without clipping, heatmap cells have textual alternative ("Oct 12: 3 actions") |
| Localization | All strings in `strings.xml`; date formatting via `java.time` + locale |
| Maintainability | Layered packages (`data`, `domain`, `ui`, `widget`, `work`, `di`); ktlint/detekt clean (SHOULD); KDoc on public domain functions |
| Testability | Domain logic is pure and injectable with a `Clock`; no `LocalDate.now()` calls outside a `Clock` provider |
| Security | Backup import is validated (schema version, size cap 20 MB, field limits); no `exported=true` components except launcher activity and widget receiver |
| Compatibility | Works on API 26–35; adaptive icon (monochrome layer for themed icons); handles phones (primary) and tablets/landscape gracefully |
| Build | Reproducible: `./gradlew clean assembleDebug` works from a fresh clone with no manual steps |

---

## 9. Project Structure (Target)

```
growth/
├─ app/src/main/java/com/gagan/growth/
│  ├─ GrowthApp.kt, MainActivity.kt
│  ├─ di/            (Hilt modules, ClockModule)
│  ├─ data/          (db/, dao/, entity/, repo/, backup/, prefs/)
│  ├─ domain/        (model/, usecase/, stats/: StreakCalculator, HeatLevel, BalanceCalculator)
│  ├─ ui/
│  │   ├─ theme/     (Color.kt, Theme.kt, Type.kt, HeatmapColors.kt)
│  │   ├─ nav/       (NavGraph.kt, Routes.kt)
│  │   ├─ growth/    track/    analytics/    achievements/    settings/    common/ (QuickLogSheet, DatePicker, EmptyState)
│  │   └─ charts/    (HeatmapChart, RadarChart, StackedBarChart, LineChart, DonutChart, ...)
│  ├─ widget/        (GrowthWidget.kt, GrowthWidgetReceiver.kt, HeatmapBitmapRenderer.kt, WidgetUpdater.kt)
│  └─ work/          (ReminderWorker, WidgetRefreshWorker, WeeklyReviewWorker)
├─ app/src/test/            (unit + Robolectric)
├─ app/src/androidTest/     (Room, Compose UI, widget)
├─ app/schemas/
├─ docs/  (build-log.md, decisions.md, blockers.md, verification-report.md)
├─ README.md
└─ gradle/libs.versions.toml
```

---

## 10. Seed & Debug Tooling (needed for verification)

- Add a **debug-only** `DebugDataSeeder` (in `src/debug/`) invoked from Settings → "Developer" (visible only in debug builds) that generates: 6 dimensions, \~25 goals, \~1,500 actions across 400 days with realistic gaps (some dimensions deliberately neglected), some achieved goals, some backfilled actions. Also a "Clear all" button.
- The seeder is **deterministic** (fixed random seed) so screenshots and tests are repeatable.
- Release builds **MUST NOT** contain the seeder.

---

## 11. Build Plan (Phases & Gates)

Each phase ends with a **gate**. Log outputs in `/docs/build-log.md`.

**Phase 1 – Scaffold & Theme.** Create the Gradle project, version catalog, Hilt app class, theme (colors in Section 6), empty 4-tab navigation shell, edge-to-edge dark UI. *Gate:* `./gradlew assembleDebug` succeeds; app installs and shows 4 tabs on an emulator; screenshot saved.

**Phase 2 – Data & Domain.** Entities, DAOs, database, repositories, `Clock` provider, domain calculators (heat level, streaks, balance, neglect). *Gate:* `./gradlew testDebugUnitTest` and Room instrumented tests pass (see Section 12 list T1–T12).

**Phase 3 – Growth Section.** Dimension and Goal CRUD, goal detail, milestones, mark achieved/reopen/archive, presets, empty states. *Gate:* UI tests for create/edit/delete/archive/achieve pass; manual emulator walk-through screenshots.

**Phase 4 – Tracking Section.** Quick Log sheet, timeline with sticky headers, missing-day rows, filters, backfill, edit/delete with Undo, paging. *Gate:* UI tests for log today, backfill past day (streak updates), filter by dimension/goal, undo delete pass; performance check with seeded 1,500 actions.

**Phase 5 – Analytics.** Filter bar and all 10 chart items in 4.3, heatmap day sheet, insights. *Gate:* Charts render with seeded data and with empty DB (no crash); screenshot of each chart; chart unit tests for geometry/scale helpers.

**Phase 6 – Achievements & Settings.** Achievements screen, settings, reminders, backup/restore round trip. *Gate:* export → clear → import yields identical data (test T11); reminder worker test passes.

**Phase 7 – Widget.** Renderer, Glance widget, receiver, update triggers, tap deep link, preview. *Gate:* renderer unit tests pass; widget added on an emulator launcher shows correct blue grid; adding an action updates it within 5 s; date-change broadcast shifts the grid; screenshot saved.

**Phase 8 – Hardening & Polish.** Accessibility pass, rotation/process-death checks, lint, release build, app icon, shortcuts, README. *Gate:* Section 13 checklist 100% passed.

---

## 12. Test Plan

**Unit (JVM):**

- T1 HeatLevel thresholds for both metrics (boundary values 0,1,2,3,4,5; 29/30/59/60/119/120).
- T2 StreakCalculator: empty, single day, gaps, today-empty-but-yesterday-active, backfill closes a gap, longest vs current, DST and year boundaries.
- T3 BalanceCalculator shares sum to 1.0; zero-activity handling.
- T4 Neglect detection with a fixed `Clock`.
- T5 Goal progress for each goal type.
- T6 Date validation: future dates rejected, past accepted.
- T7 Chart helpers: scale/tick generation, radar point geometry, stacked-bar totals.
- T8 `HeatmapBitmapRenderer`: correct dimensions, week/column count for several widths, today cell position, correct pixel colors per level (Robolectric).

**Instrumented / Room:**

- T9 DAO CRUD, cascade deletes (dimension → goals → actions), unique dimension name.
- T10 Aggregation query returns per-day totals correct vs brute-force on seeded data.
- T11 Backup export → wipe → import equality; corrupted/oversized JSON rejected gracefully.
- T12 Room migration test scaffold (v1 schema validated).

**Compose UI tests:** create dimension + goal; quick log today; backfill yesterday and observe streak increase; filters in Track; analytics filter changes chart summary text; mark achieved appears in Achievements; reopen goal; undo delete.

**End-to-end manual (emulator, scripted with `adb`):** install, grant notification permission, seed, navigate every screen, take screenshots (`adb exec-out screencap`), add widget (via launcher or `adb` instrumentation), rotate, kill process and relaunch.

---

## 13. Final Verification Checklist (All Must Pass)

The agent writes `/docs/verification-report.md` with **PASS/FAIL + evidence (command output or screenshot path)** for every line:

- [ ] `./gradlew clean assembleDebug assembleRelease` succeed with zero errors
- [ ] `./gradlew testDebugUnitTest` all green (report summary pasted)
- [ ] `./gradlew connectedDebugAndroidTest` all green on an API 34 emulator
- [ ] `./gradlew lintDebug` has no errors (warnings listed with justification)
- [ ] Manifest has **no** INTERNET permission; only launcher activity + widget receiver exported
- [ ] All 4 sections fully functional (each bullet in Section 4 verified)
- [ ] Backfilling a past day changes streak and heatmap immediately
- [ ] Dark theme only; heatmap uses blue scale in app **and** widget
- [ ] Widget: 4×1 placement works, resizes, updates on data change, survives reboot/date change, tap opens Quick Log
- [ ] Empty DB: every screen and the widget render with no crash
- [ ] 10,000-action stress seed: timeline scroll and analytics load without ANR
- [ ] Rotation and process death preserve in-progress Quick Log input
- [ ] Backup → restore round trip verified
- [ ] Release build does not include the debug seeder
- [ ] Screenshots captured for: each tab, Quick Log, goal detail, each analytics chart, achievements, settings, widget on home screen

---

## 14. Deliverables

Place in `/deliverables/`:

1. `Growth-debug.apk` and `Growth-release.apk` (release signed with a generated keystore; keystore file and password noted in `/docs/signing.md`)
2. Complete source (zipped project) that builds from clean
3. `README.md`: features, architecture overview, how to build/run/test, how to add the widget, how to restore a backup
4. `/docs/verification-report.md` (Section 13) with evidence
5. `/docs/build-log.md`, `/docs/decisions.md`, `/docs/blockers.md` (even if empty)
6. `/screenshots/` folder with all required screenshots
7. `CHANGELOG.md` (v1.0.0) and a short **Known Limitations** list (honest, not empty)

**Do not report completion** until every checklist item is PASS or has a documented, justified FAIL with a workaround.

---

## 15. Out of Scope for v1

Cloud sync, accounts, social/sharing feeds, iOS, Wear OS, AI-generated insights, gamification currencies, and Play Store listing assets. Design the data layer (UUID-friendly IDs may be reconsidered later) so cloud sync can be added in v2 without rewriting the UI.

---

## 16. Priority Cheat-Sheet (If Time Runs Short)

**Cut order (last to first):** keep Growth CRUD → Quick Log with backfill → Timeline → Widget → Heatmap → Balance Radar → Stacked bar → Achievements → Backup/Restore → Reminders. Drop **MAY** items first, then **SHOULD**. Never drop tests for streak, heat level, backfill, and backup.
