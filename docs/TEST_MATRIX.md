# Test matrix

Where each concern is tested and how. **Runs** = executed with results (JVM here and in CI, the
Firestore emulator, or the Android emulator in the CI job `instrumented`, API 34).

| Area | Tests | Level | Status |
|---|---|---|---|
| Jalali calendar, month layout, holidays | `JalaliCalendarTest`, `MonthLayoutTest`, `GMTaskAppAuditTest` | JVM | Runs |
| Persian text / digits / search | `PersianTextTest`, `UserMessagesTest` | JVM | Runs |
| Recurrence | `RecurringTaskHelperTest` | JVM | Runs |
| Priority ordering (SQL) | `TaskSqlTest` (real SQLite) | JVM | Runs |
| Task identity on update | `TaskIdentityTest`; `TaskRepositoryTest.updateNeverReplacesTheSyncIdentity` | JVM / Android emulator | Runs |
| Task form validation, time input | `TaskFormTest`, `TaskTimeInputTest` | JVM | Runs |
| Deadline urgency | `DeadlineUrgencyTest` | JVM | Runs |
| Room migrations 3→4→5→6 | `MigrationChainTest` (real SQLite, data preservation, unique index; schema equality with Room's export in CI) | JVM | Runs |
| Room migration 5→6 with Room validation | `MigrationTest` | Android emulator | Runs |
| Repository write path, tombstones, notes import | `TaskRepositoryTest` | Android emulator | Runs |
| Sign-out local wipe | `LocalAccountDataCleanerTest` | Android emulator | Runs |
| Sync merge / conflict / convergence | `SyncMergeTest` | JVM | Runs |
| Legacy sync ids | `LegacySyncIdsTest` | JVM | Runs |
| Firestore security rules | `firestore-tests/rules.test.mjs` (18 cases) | Emulator | Runs (CI job `firestore-rules`) |
| Backup / restore format, bounded reads | `TaskBackupManagerTest` | JVM | Runs |
| AI parsing, sanitising, chat turns, endpoints, models | `LocalTaskParserTest`, `AiOutputSanitizerTest`, `ChatTurnsTest`, `AiEndpointTest`, `AiModelsTest` | JVM | Runs |
| Offline assistant, day planning | `LocalSecretaryTest`, `DayPlannerTest` | JVM | Runs |
| Voice task draft | `VoiceTaskDraftTest`, `RecentVoiceCommandsTest` | JVM | Runs |
| Reminder time computation | `ReminderTimeTest` | JVM | Runs |
| App lock policy | `AutoLockPolicyTest` | JVM | Runs |
| Navigation launch actions | `LaunchActionTest` | JVM | Runs |
| Task list state / reports / heatmap | `TaskListStateBuilderTest`, `ReportStatsTest`, `HeatmapCalculatorTest` | JVM | Runs |
| App start, every screen and assistant tab, create task, create note | `AppSmokeTest` | Android emulator | Runs |
| ViewModel construction by the default factory | `ViewModelFactoryTest` | JVM | Runs |
| Reminder scheduling (schedule, cancel on complete/delete, reschedule on reopen, alarm toggle, past reminders) and notification worker | `ReminderInstrumentedTest` (real WorkManager) | Android emulator | Runs |
| Widget content (today's high-priority tasks follow edits and account wipe) | `WidgetFactoryInstrumentedTest` | Android emulator | Runs |
| App lock (locked shell composes no content, survives recreation, relocks after background; never locks out a device without credentials) | `AppLockInstrumentedTest` (temporary device PIN) | Android emulator | Runs |
| Other Compose flows (edit/complete/undo, recurrence, reminders UI, backup UI) | — | Device | **Gap** — not automated yet |
| Accessibility (semantics, touch targets, font scale) | — | Device | **Gap** — manual review + custom actions added |
| Reminder rescheduling on time-zone / clock / date change and boot (receiver registration, wall-clock shift, lost job restored) | `TimeChangeInstrumentedTest` | Android emulator | Runs |
| Delivery of the real system broadcasts (protected; only the OS can send them), biometric prompt itself | — | Device | **Gap** |
| Theme presets: contrast (text, accents, outlines) and distinct selected containers, light/dark/black | `ThemePalettesTest` | JVM | Runs |
| Every screen renders (light, dark, every preset) + screenshots for review | `UiScreenshotTest` | Android emulator (Pixel 6) | Runs |
| Desktop storage and write path (stamps, tombstones, recurring next occurrence, notes) | `DesktopRepositoryTest` | JVM | Runs |
| Desktop sync (push/pull, deletions, conflicts, paging, account switch, errors) against an in-memory Firebase | `DesktopSyncEngineTest` | JVM | Runs |
| Desktop sync against the real Auth + Firestore emulators with `firestore.rules`; two installs converge | `EmulatorSyncTest` | Emulator | Runs (CI job `firestore-rules`) |
| Desktop smart lists, search, grouping, reports, reminders | `DesktopLogicTest` | JVM | Runs |
| Every desktop screen renders (light, dark, presets) + screenshots | `DesktopScreenshotTest` | JVM (headless) | Runs (CI job `desktop`) |
| Account switch never uploads the previous account's data; unsynced-change count; revoked session; Firebase error shapes | `DesktopSyncEngineTest`, `AccountSwitchTest` (JVM, both apps) | JVM | Runs |
| Desktop editor applies edits to the current row; backup export/import in the Android format; custom categories; single running instance | `DesktopRepositoryTest`, `DesktopLogicTest` | JVM | Runs |
| Tags: parsing, whole-tag match, counts; task list tag filter and search; migration 6→7; sync and backup round trip; rules accept string tags only | `TagsTest`, `TaskListStateBuilderTest`, `MigrationChainTest`, `rules.test.mjs`, `DesktopRepositoryTest`, `DesktopLogicTest` | JVM / Emulator | Runs |
| Jalali ⇄ Gregorian converter (known dates, Persian digits, 11-year round trip, Persian errors); official holidays 1405/1406 match the published calendar, forecast years marked | `DateConverterTest`, `PersianHolidaysTest` | JVM | Runs |
| Calendar converter and assistant chat on a device; task list has no AI widgets | `AppSmokeTest` | Emulator | Runs (CI job `instrumented`) |
| Assistant reply formatting (Markdown subset, Persian digits outside code, plain-text copy); live greeting counts | `ChatMarkdownTest`, `SecretaryGreetingTest` | JVM | Runs |
| Windows undo of task/note deletion (sync ids kept, tombstones cancelled, no duplicates) | `DesktopRepositoryTest` | JVM | Runs |
| Task sections by day, section-ordered paging, overdue list follows filters | `TaskListStateBuilderTest` | JVM | Runs |
| Notes: pinned first and three sort orders; checklist parsing/toggling; pin survives sync rules, backup and the v7→v8 migration | `NoteListTest`, `NoteChecklistTest`, `MigrationChainTest`, `rules.test.mjs`, `DesktopRepositoryTest` | JVM / Emulator | Runs |
| Report for 7/30 days: rate, change, streak, overdue, busiest weekday | `PeriodReportTest`, `DesktopLogicTest` | JVM | Runs |
| On a device with data entered first: overdue → today and undo; note checklist tick and pin; report period switch; long-press a calendar day to add a task | `FeatureFlowTest` | Emulator | Runs (CI job `instrumented`) |
| Next official holiday after a day (strict, across the new year, bounded window); period filter of the report | `PersianHolidaysTest`, `PeriodReportTest` | JVM | Runs |
| Windows reschedule keeps the current row's other fields and can be undone | `DesktopRepositoryTest` | JVM | Runs |
| On a device: subtasks ticked from the card; status filter menu hides and shows tasks | `FeatureFlowTest` | Emulator | Runs (CI job `instrumented`) |
| Smart quick-add (date, time, priority, category from the title; nothing when only the form's date is named); task duplicate and share text; focus timer on wall-clock time | `QuickAddDetectorTest`, `TaskActionsTest`, `FocusTimerTest` | JVM | Runs |
| Agenda (today always, busy days and holidays only, order within a day); month totals | `AgendaTest` | JVM | Runs |
| Note templates, word count, open checklist items → tasks, duplicate, share text, assistant reply → note | `NoteToolsTest`, `DesktopRepositoryTest` | JVM | Runs |
| On-time rate and productive parts of the day (zone-aware); report text for sharing | `ProductivityInsightsTest` | JVM | Runs |
| On a device: quick-add hint fills the form; duplicate a task and finish the copy from the focus timer; calendar agenda; note template and note → tasks; report habits | `FeatureFlowTest` | Emulator | Runs (CI job `instrumented`) |
| One-hue presets (secondary/tertiary from the primary hue) keep WCAG AA text and 3:1 accents in light, dark and pure black | `ThemePalettesTest` | JVM | Runs |
| Tappable links (URL, e-mail first, Persian-digit phones), daily goal (streak, clamping, completion day), tailored assistant starters answered by the local secretary, conversation export, year holiday list, notes export | `LinkifyTest`, `DailyGoalTest`, `ChatStartersTest`, `AgendaTest`, `NoteToolsTest`, `DesktopRepositoryTest` | JVM | Runs |
| On a device: note reading view (tick, edit), today progress, year holidays, daily goal up/down, tailored starter | `FeatureFlowTest` | Emulator | Runs (CI job `instrumented`) |
| Display digits Latin by default and Persian by setting (every formatter); export keeps the user's own digits; safe dated `.txt` file names; 400,000-character notes kept whole; size-aware sync batches skip only over-limit items | `PersianTextTest`, `DateConverterTest`, `HeatmapCalculatorTest`, `DeadlineUrgencyTest`, `FocusTimerTest`, `ProductivityInsightsTest`, `TaskActionsTest`, `ChatMarkdownTest`, `NoteToolsTest`, `SyncLimitsTest` | JVM | Runs |
| Rules accept a 252 KB note and a long task description; Firestore rejects a note over 1 MiB | `rules.test.mjs` | Emulator | Runs |
| Windows sync of 15 notes of ~760 KB (over one 10 MiB request) through the real rules; an over-limit note stays local and does not fail the sync | `EmulatorSyncTest` | Emulator | Runs |
| On a device: a ~380,000-character note round-trips through Room; the card menu offers «ذخیره به‌صورت فایل متنی» | `FeatureFlowTest` | Emulator | Runs (CI job `instrumented`) |
| Windows installers (MSI, EXE, portable) | `windows-package` / release `windows` job | Windows runner | Runs |
| Android ↔ Windows sync on real devices with a real Firebase project | — | Devices | **Gap** — needs the owner's Firebase project |
| Release build / R8 | `release.yml` (`assembleRelease`) | CI | Runs on release dispatch |

Commands: `./gradlew :app:testDebugUnitTest`; `./gradlew :app:connectedDebugAndroidTest` (device);
`cd firestore-tests && npm ci && npm test` (Java 11+);
`./gradlew -p desktop test` (Windows app); `cd firestore-tests && npm run test:desktop` (desktop sync on the emulators).
