# GMTask upgrade — progress record

Operational log for the master upgrade (brief: *GMTask Master Engineering & Product Upgrade Prompt*).
Evidence first: an item is "done" only with the check that proved it. Detailed findings from earlier
rounds are in `ENGINEERING_AUDIT.md`; decisions in `ARCHITECTURE_DECISIONS.md`; coverage in
`TEST_MATRIX.md`; release status in `RELEASE_READINESS.md`.

## Baseline (2026-09-29, main @ ef2befd + PR #17)

| Area | Observed |
|---|---|
| Size | 147 production Kotlin files (~30.8k lines), 30 test files (unit + instrumented) |
| Stack | Kotlin 2.0.21, AGP 8.8.2, Compose BOM 2025.02, Room 2.6.1 (KSP, schema v6, exported), WorkManager, DataStore, Firebase Auth/Firestore (optional google-services) |
| Architecture | `Compose UI → focused ViewModels → TaskRepository (single write path) → Room`; side effects (reminders, sync, widget) behind `TaskChangeEffects`; manual DI in `AppContainer` |
| Sync | Offline-first, per-user Firestore subtree, dirty flags + tombstones + server-time cursors, LWW |
| CI | `ci.yml`: unit tests, debug build, instrumented-test compile; `release.yml`: signed/unsigned release APK |
| Environment | No Android SDK/emulator in the agent container. Verification = JVM harness (pure code), whole-app Compose typecheck, Firestore emulator, and the real AGP build + unit tests in GitHub Actions |

## Completed in this upgrade (milestone M0–M4, first slice)

| Item | Evidence |
|---|---|
| Fake Google sign-in button removed (it always failed; real flow needs the Firebase web client id, not in the repo) | typecheck; no remaining callers |
| "Live" voice tab replaced by a truthful voice chat: system speech recognizer → configured AI provider → system TTS when a Persian voice exists; nothing stored | typecheck; manifest `<queries>` for TTS/recognizer (Android 11+) |
| AI model ids centralised in `AiModels`, verified against official model pages (Google, Anthropic, OpenAI, OpenRouter) on 2026-09-29; retired ids saved by older versions are upgraded on read | `AiModelsTest` |
| Deterministic sync convergence on exact `updatedAt` ties (content fingerprint tie-break; delete still wins ties) | `SyncMergeTest` (3 new) |
| Firestore rules: root document read-only, field allowlist + types for tasks/notes | 18 emulator tests in `firestore-tests/` (4 fail on the old rules, all pass on the new); CI job `firestore-rules` |
| Earlier rounds in this session (PR #15–#17): edit identity loss, priority ordering, time validation, note backups, bounded reads, image downsampling, live deadline chips, HTTPS-only AI endpoints, TalkBack actions | see `ENGINEERING_AUDIT.md` |

### Slice 2 (M4 AI structure, M5 start)

| Item | Evidence |
|---|---|
| `GeminiAiAssistant` (1,163 lines) split: `AssistantModels`, `LocalSecretary` (offline answers), `DayPlanner` (briefing, time blocks, time suggestions); network code stays in `GeminiAiAssistant` (556 lines). Local parts take date/hour as parameters | `LocalSecretaryTest`, `DayPlannerTest` |
| Bug: "auto-schedule today" double-booked times already used by other tasks and re-saved every task; now fills only free slots, skips completed tasks, saves only changed tasks and reports the real count | `DayPlannerTest.neverDoubleBooksAnExistingTime` (fails on the old logic) |
| Time blocks understood only ASCII times; Persian-digit times from older versions fell into the afternoon block | `DayPlannerTest.scheduleDayUnderstandsPersianDigitTimes` |
| Notification, channel and widget copy moved to `strings.xml` (system surfaces must come from resources) | typecheck with R stub generated from `strings.xml` |
| Correction: of 103 literal colours, 90 are the theme's own token definitions (`Color.kt`, `StatusColors.kt`, `Theme.kt`); 13 remain in features (heatmap scale, brand gradient, one fallback) | grep |

### Slice 3 (M7 verification, M8 release)

| Item | Evidence |
|---|---|
| CI job `instrumented`: API 34 emulator runs all instrumented tests (previously compile-only) | 17 tests on the emulator |
| **P0 found and fixed: app crashed on launch** — `TaskCrudViewModel` lacked the `(Application)` constructor the default factory reflects for (Kotlin default parameter); 0.0.1 crashed on the task-manager screen, 0.0.2 on every start | `AppSmokeTest` (device), `ViewModelFactoryTest` (JVM guard) |
| `TaskRepositoryTest` expectation corrected: `updatedAt = max(clock, previous + 1)`; the test now states both halves of that contract | emulator run |
| Emulator job needs disk: runner toolchains removed, 4 GB AVD data partition | CI log (`Not enough space to create userdata partition`) |
| Version 1.0.0 (versionCode 4), `CHANGELOG.md` | — |

### Slice 4 (M7 device coverage, M5 strings)

| Item | Evidence |
|---|---|
| Reminder scheduling verified on a device: schedule, cancel on complete/delete, reschedule on reopen, alarm toggle, no past reminders, notification worker posts only for live tasks | `ReminderInstrumentedTest` (emulator) |
| Widget list follows priority edits and the account wipe | `WidgetFactoryInstrumentedTest` (emulator) |
| App lock verified: no content composed while locked, survives recreation, relocks after background with a 0-minute timeout; without a device credential the app is not locked out | `AppLockInstrumentedTest` (emulator, temporary PIN) |
| 294 static `Text("…")` strings from 51 screens moved to `strings.xml` | typecheck + emulator smoke test (23/23) |
| Time-zone / clock / boot rescheduling verified: receiver registration, exact wall-clock shift on zone change, lost job restored | `TimeChangeInstrumentedTest` (emulator, 26/26) |
| Strings batch 3: ~140 display branches and appended copy; snackbars/errors of `TaskCrudViewModel`, `TaskViewModel`, `SettingsViewModel` via `getString`. Data values (categories, filter keys) intentionally stay in code | Compose-compiler typecheck; placeholder/argument check; emulator suite |
| Strings batch 2: 176 more sites (content descriptions, labels, templated texts as format strings); sites in non-composable code left for a context-aware pass | Compose-compiler typecheck; placeholder/argument check |

### Slice 5 (M5 UI/UX: themes and mobile layout)

| Item | Evidence |
|---|---|
| Eight colour presets (sapphire, turquoise, emerald, amethyst, sunset, rose, desert, graphite) plus wallpaper colours on Android 12+, each light and dark; theme mode system/light/dark (old dark switch honoured); pure black for OLED | `ThemePalettesTest` (WCAG AA text 4.5:1, accents/outlines 3:1, selected containers Lab ΔE > 7, every preset × light/dark/black) |
| Contrast bugs in the existing theme: white on teal secondary 3.7:1, unchecked checkbox/field outline 1.5:1 (light) and 1.6:1 (dark), error text on dark containers, selected container invisible on the background | same test (failed before the fix) |
| Feature screens use theme roles instead of fixed blue/teal/violet; heatmap is a single-hue primary scale | typecheck; screenshots |
| Double status-bar inset on every screen with its own top bar; task top bar wrapped and cut off the date; add buttons covered the last calendar/notes items; model label pushed the provider link off screen; Latin digits in chips, headers, chart and assistant summary | `UiScreenshotTest` screenshots on a Pixel 6 emulator, before and after |
| Screenshot pipeline: every tab and settings in light/dark plus the task screen in every preset, printed from CI for review | `UiScreenshotTest`, `.github/scripts/dump-screens.sh` |

| Windows app (Compose Desktop) with all core features, desktop layout and shortcuts; MSI/EXE/portable built in CI | `desktop/`, ADR-013, `windows-package` job |
| Android ↔ Windows cloud sync via a Sync button, same protocol and rules as Android | `DesktopSyncEngine`, ADR-014, `EmulatorSyncTest` |

| Product QA audit of both apps; 10 defects fixed (account isolation on switch, stale editor saves, calendar delete, Firebase error handling, desktop backup, custom categories, single instance) | `docs/QA_AUDIT_1.3.md`, ADR-015/016 |

| 1.4.0: AI moved into a single minimal assistant chat; tags with filters for tasks and notes (Android + Windows, synced); calendar converter, Gregorian dates, per-day task counts and re-verified official holidays | ADR-017/018/019, `TagsTest`, `DateConverterTest`, `PersianHolidaysTest` |

| 1.5.0: every tab reworked (task day sections and rescheduling, note pins/sort/checklists, calendar swipe and long-press add, 7/30-day report with streak and trend) and clutter removed; product QA pass of both apps; 14 findings fixed (assistant formatting and live greeting, undo on calendar and Windows, calendar FAB, Persian digits, weekly chart, Windows note tags, forecast-holiday note, neutral sync icon) | `docs/QA_AUDIT_1.5.md` |

| 1.6.0: single task filter row with all sort orders, subtasks in tasks (phone and Windows), next-holiday line, period-based category report, Windows overdue → today | `FeatureFlowTest`, `PersianHolidaysTest`, `PeriodReportTest`, `DesktopRepositoryTest` |
| 1.9.0: notes saved as `.txt` files (one or all; Android storage picker, Windows save dialog); notes up to 400,000 characters with size-aware sync batches; full Vazirmatn family (the old file had no Persian glyphs); Latin digits by default with a Persian-digits setting on both apps; one motion system (fade through, shared axis, calm item motion) on both apps | `NoteToolsTest`, `SyncLimitsTest`, `PersianTextTest`, `rules.test.mjs`, `EmulatorSyncTest`, `FeatureFlowTest`, ADR-023 |
| 1.8.0: today's progress and tappable links (tasks); year holiday list and workload tint (calendar); reading view and export (notes); daily goal and 90-day period (reports); tailored starters and conversation sharing (assistant); Windows parity. Shared: `Linkify`, `DailyGoal`, `ChatStarters` | `LinkifyTest`, `DailyGoalTest`, `ChatStartersTest`, `FeatureFlowTest`, `DesktopRepositoryTest` |
| 1.7.0: per-tab professional tools — smart quick-add, focus timer, duplicate/share and postpone chips (tasks); month/agenda switch and month totals (calendar); templates, note → tasks, share, duplicate, word count (notes); on-time rate, productive hours and shareable summary (reports); share and save-to-notes for assistant replies; Windows parity except the focus timer and quick-add. Shared pure logic: `QuickAddDetector`, `TaskActions`, `FocusTimer`, `Agenda`, `NoteTools`, `ProductivityInsights` | `QuickAddDetectorTest`, `TaskActionsTest`, `FocusTimerTest`, `AgendaTest`, `NoteToolsTest`, `ProductivityInsightsTest`, `FeatureFlowTest`, `DesktopRepositoryTest` |

## Active milestone

M5 (UI/UX system): remaining strings in non-composable code (ViewModel messages, snackbars, data lists; AI prompts stay in code); heatmap scale into theme tokens.

## Known blockers (environment / external)

- **Cloud sync needs the owner's Firebase project**: create it, enable e-mail/password sign-in, deploy `firestore.rules`, and add `GOOGLE_SERVICES_JSON` as a repository secret (`docs/FIREBASE_SETUP.md`). Until then both apps work offline.
- **Windows app gaps**: AI assistant and voice input (Android-only clients) and the heatmap are not in the desktop app; reminders fire only while the app is open (tray).

- **Google sign-in**: needs the Firebase project's web OAuth client id (from `google-services.json`) and a Credential Manager flow; the id is not in the repository.
- **Device verification**: 26 instrumented tests run on an emulator in CI (smoke, reminders, zone/boot rescheduling, widget, app lock); real system broadcasts and the biometric prompt UI are still not automated.
- **Room schema file in the repo**: CI exports and verifies it (`MigrationChainTest`), but downloading the artifact is blocked by the agent network policy, so it is not committed yet.
- **Release signing secrets**: `GMTASK_KEYSTORE_*` must be added in GitHub → Settings → Secrets (the Actions secrets API is blocked for the agent). Until then release APKs use the debug key.

## Known risks

- LWW relies on device clocks; a device with a far-future clock wins edits until corrected (ADR-005).
- User-supplied AI keys live on the device (encrypted with Android Keystore); a production shared key would need a backend proxy (ADR-007).
- Most in-app Persian copy is still embedded in Compose code (M5); 13 feature-level colour literals remain.

## Next logical work items

1. Move in-app strings to `strings.xml` screen by screen (tasks → notes → calendar → settings → AI), then add an English `values-en` once coverage is complete (a partial English locale would mix languages).
2. Extract the Daily Pulse builder from `GeminiAiAssistant` behind a typed contract.
3. Keyset paging for the task list if profiling shows `LIMIT/OFFSET` cost (current lists are in-memory filtered; no evidence yet).
4. Google sign-in once the web client id is provided.
