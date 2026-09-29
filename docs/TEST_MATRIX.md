# Test matrix

Where each concern is tested and how. **Runs** = executed with results (JVM here and in CI, or
Firestore emulator); **Compiles** = instrumented tests compiled in CI, executed only on a device.

| Area | Tests | Level | Status |
|---|---|---|---|
| Jalali calendar, month layout, holidays | `JalaliCalendarTest`, `MonthLayoutTest`, `GMTaskAppAuditTest` | JVM | Runs |
| Persian text / digits / search | `PersianTextTest`, `UserMessagesTest` | JVM | Runs |
| Recurrence | `RecurringTaskHelperTest` | JVM | Runs |
| Priority ordering (SQL) | `TaskSqlTest` (real SQLite) | JVM | Runs |
| Task identity on update | `TaskIdentityTest`; `TaskRepositoryTest.updateNeverReplacesTheSyncIdentity` | JVM / device | Runs / Compiles |
| Task form validation, time input | `TaskFormTest`, `TaskTimeInputTest` | JVM | Runs |
| Deadline urgency | `DeadlineUrgencyTest` | JVM | Runs |
| Room migrations 3→4→5→6 | `MigrationChainTest` (real SQLite, data preservation, unique index; schema equality with Room's export in CI) | JVM | Runs |
| Room migration 5→6 with Room validation | `MigrationTest` | Device | Compiles |
| Repository write path, tombstones, notes import | `TaskRepositoryTest` | Device | Compiles |
| Sign-out local wipe | `LocalAccountDataCleanerTest` | Device | Compiles |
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
| Compose UI flows (create/edit/complete/undo, notes, calendar, auth, backup UI) | — | Device | **Gap** — no emulator; whole-app Compose typecheck only |
| Accessibility (semantics, touch targets, font scale) | — | Device | **Gap** — manual review + custom actions added |
| Reminder delivery after reboot / timezone change, widget refresh | — | Device | **Gap** |
| Release build / R8 | `release.yml` (`assembleRelease`) | CI | Runs on release dispatch |

Commands: `./gradlew :app:testDebugUnitTest`; `./gradlew :app:connectedDebugAndroidTest` (device);
`cd firestore-tests && npm ci && npm test` (Java 11+).
