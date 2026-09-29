# GMTask — Engineering Audit & Modernization Roadmap

This document records the repository audit, the prioritized roadmap derived from it, what has
been implemented, and what remains. It is meant to be kept up to date as items are completed.

## 1. Snapshot of the codebase (before this work)

| Area | Finding |
|---|---|
| Build | AGP 8.8.2, Kotlin 2.0.21, compile/target SDK 35, min SDK 26, Compose BOM 2025.02, Room 2.6.1 (KSP). Release build not minified. `google-services` plugin applied unconditionally (build fails without `google-services.json`). |
| DI | Hilt modules existed but Hilt was never wired (no plugin, no `@HiltAndroidApp`); every ViewModel/worker/receiver built its own DAO + repository. |
| Database | v5, `exportSchema = false`, **`fallbackToDestructiveMigration()`** (any missing migration silently wiped all tasks/notes) and **`allowMainThreadQueries()`**. |
| Sync | Firestore `sync_spaces/{6-char code}`; **rules `allow read, write: if true` on every path**. Documents keyed by local auto-increment id. |
| Security | Biometric lock **hard-coded off** (`isLocked = false`, `FLAG_SECURE` force-cleared). API keys in plaintext DataStore, included in cloud backup. Gemini key compiled into every APK via `BuildConfig`. Widget toggle action on an **exported** receiver. Unused `CryptoManager` with a constant GCM IV. |
| Privacy | Developer's name + e-mail shipped as every user's AI "profile" and inside prompts. Every task toggle sent task titles to Gemini (Daily Pulse). |
| Reminders | `hasAlarm` was stored but **no reminder was ever scheduled**; `NotificationWorker` was never enqueued; POST_NOTIFICATIONS never requested. |
| Calendar | 33-year arithmetic approximation, `java.util.Calendar` day math, no date validation, Persian digits not parsed. |
| Tests | One JVM test class; no DB, migration, sync or instrumented tests. |

## 2. Findings by severity and status

Legend: ✅ fixed in this change · 🟡 partially addressed · ⏳ open

### P0 — Critical

| # | Problem | Root cause | Resolution | Status |
|---|---|---|---|---|
| P0-1 | Anyone could read/modify/wipe any user's cloud data | Firestore rules `if true`; 6-char codes (~10⁹) are guessable | Owner-only rules on `users/{uid}/…`, schema checks, hard deletes forbidden, everything else denied (`firestore.rules`) | ✅ |
| P0-2 | Cross-device data loss / overwrite | Cloud docs keyed by local auto-increment ids; two devices both create id 5 → overwrite | Device-independent `syncId` (UUID) on tasks & notes (schema v6) | ✅ |
| P0-3 | Sync pull clobbered local edits; deletions resurrected | Full upload with `updatedAt = now` + blind `REPLACE` on pull; deletions only sent opportunistically | Outbox (dirty flag with compare-and-set clear), transactional tombstones, last-write-wins merge (`SyncConflictResolver`), incremental server-time cursor, WorkManager retries | ✅ |
| P0-4 | Note title / color erased by every sync | Sync mapping omitted `title`, `tagColorHex` | Complete, tested wire mapping (`SyncMapper`) | ✅ |
| P0-5 | Schema change could wipe user data | `fallbackToDestructiveMigration()` | Explicit migrations 3→4→5→6; destructive only from never-exported v1/v2 | ✅ |
| P0-6 | Biometric lock / secure screen did nothing | Hard-coded for an emulator preview | Lock enforced at cold start and after the auto-lock timeout, auto-prompts, no content flash; `FLAG_SECURE` honours the setting and is always on while locked | ✅ |
| P0-7 | Any app could toggle tasks | Custom actions handled by the exported widget provider | Actions moved to a non-exported `TaskActionReceiver` | ✅ |
| P0-8 | Developer PII shipped to all users and sent to AI providers | Hard-coded strings | Neutral defaults, removed from prompts and greetings | ✅ |

### P1 — High

| # | Problem | Resolution | Status |
|---|---|---|---|
| P1-1 | Reminders never fired | `ReminderScheduler` (unique WorkManager job per task), fire-time re-check, "done" action, lock-screen-private notification, time-zone/clock change rescheduling, POST_NOTIFICATIONS request | ✅ |
| P1-2 | API keys in plaintext + in backups | Keystore AES-GCM (`SecretCipher`), separate DataStore, excluded from backup/device transfer, migration of old plaintext keys | ✅ |
| P1-3 | Gemini key extractable from release APK | Key compiled into debug builds only | ✅ (production AI should go through a backend proxy — see P2-6) |
| P1-4 | Task titles sent to Gemini on every change | Daily Pulse computed on-device; AI only on explicit refresh, with the user's provider | ✅ |
| P1-5 | AI task parsing always called Gemini even with OpenAI/Claude configured | Routed through `UniversalAiClient`; model output validated (`AiOutputSanitizer`); localized errors (`AiErrors`) | ✅ |
| P1-6 | Several write paths (two ViewModels, widget, worker) — some skipped sync/recurrence | `TaskRepository` is the single write path, shared via `AppContainer` | ✅ |
| P1-7 | Jalali math approximate, unvalidated | Borkowski/jalaali algorithm, epoch-day arithmetic, validation, Persian/Arabic digit parsing; 30-year day-by-day round-trip test | ✅ |
| P1-8 | Recurrence: string date compares, monthly day drift, overdue series spawning overdue tasks | Date-typed comparisons, anchor day, catch-up to today, series dedupe per date in a transaction | ✅ |
| P1-9 | "Today" frozen at app start | `today` flow refreshed on resume and at midnight | ✅ |
| P1-10 | Persian search missed ي/ك, digits, نیم‌فاصله | `PersianText.matchesSearch` used by task, CRUD and notes search | ✅ |
| P1-11 | Daily note saved as a new row each time | Update-in-place | ✅ |
| P1-12 | Backup import duplicated tasks and broke recurring links | v3 format with `syncId`; import de-duplicates and remaps parent ids; malformed entries skipped | ✅ |
| P1-13 | Build fails without `google-services.json`; app crashes paths assume Firebase | Plugin applied conditionally; sync reports "not configured" | ✅ |
| P1-14 | Release not shrunk/obfuscated | R8 + resource shrinking with keep rules | 🟡 needs a release smoke test on device |

### P2 — Medium (open unless noted)

| # | Item | Notes |
|---|---|---|
| P2-1 | `TaskViewModel` (~1.2k lines) mixed settings, lock, tasks, notes, calendar, AI chat, sync | ✅ Split into `AppViewModel`, `TaskViewModel`, `SettingsViewModel`, `NotesViewModel`, `CalendarViewModel`, `AssistantViewModel`; shared `UserPreferencesRepository`, `TodayClock`, `AppLockController`. |
| P2-2 | Oversized composables | ✅ `TaskListView` 1.4k→330 (list logic moved to tested `TaskListStateBuilder`), `AiPlannerView` 1.9k→600, `SettingsView` 900→290, `CalendarView` 890→230, `NotesView` 1k→550, `ProductivityHeatmap` 1k→180 (+ tested `HeatmapCalculator` in `components/heatmap/`), `VoiceToTaskDialog` 1.1k→250 (+ `VoiceSession`, tested `VoiceTaskDraft` in `components/voice/`); sections live in `screens/{tasks,assistant,settings,calendar,notes}/`. |
| P2-3 | Navigation via booleans in `MainActivity` | ✅ Navigation-Compose graph in `ui/navigation/` (`AppNavHost`, `AppRoute`, `MainBottomBar`); tabs share one back stack with saved/restored state, settings and task manager are real destinations, the open task and add sheet are saveable, and notification/widget intents become a one-shot `LaunchAction` (also via `onNewIntent`, `singleTop`). |
| P2-4 | Design system | Partly done: `ui/theme/StatusColors.kt` adds semantic success/holiday colours with light and dark values (`AppTheme.status`), replacing hard-coded literals in the sync card, account card, email dialog, top bar and calendars (36 → 14 literals outside the theme, including the advice-card pastels). Fixed a dark-mode bug: advice cards painted fixed pastel backgrounds under `onSurface` (near-white) text. The remaining 14 are brand/illustration colours (Gemini gradient, heatmap scale, chart gradients); spacing/elevation tokens are still open. |
| P2-5 | Dates stored as `YYYY/MM/DD` strings | Works (zero-padded ASCII, now validated at every entry point); a future schema could store epoch days. |
| P2-6 | Client-held AI keys | For a shipped product, route AI calls through a backend (e.g. Cloud Functions / Firebase AI Logic with App Check). |
| P2-7 | Account switch | ✅ Local data is not bulk-uploaded to a *different* account, and sign-out now confirms and offers to clear this account's tasks, notes, AI chat/memories and recent voice commands from the device (`LocalAccountDataCleaner`). The wipe bypasses the repository so no tombstones are queued (the cloud copy is untouched), runs under the sync lock, cancels reminders, resets the sync cursors, and warns when unsynced changes would be lost. Device settings and AI keys are kept. |
| P2-8 | `firestore_database_id` resource is unused | The app uses the `(default)` Firestore database; confirm which database the rules are deployed to. |

Bugs found and fixed during the P2 refactor: undo-after-delete never restored the task; "clear
recent commands" never cleared; the assistant greeting always said nothing was planned; the app
lock could be enabled on devices without any screen lock (silently doing nothing); screenshot
protection was only reachable with the lock on; backup files were read/written on the main
thread; the calendar's "today", visible month and note draft did not survive midnight, rotation
or a sync update respectively.

Found and fixed while splitting the heatmap and voice dialog:

* **Heatmap:** with fewer than 8 tasks it mixed an invented "baseline" pattern into the counts;
  a task without a time was counted in all seven slots of its day; the productivity score was
  clamped to 40–98% (82% with no data) and the peak day defaulted to Monday. It now shows only
  real, placed tasks, reports how many tasks have no time, and shows an empty state instead of
  numbers when there is no data.
* **Voice dialog:** stopping the recording analysed the partial text and the late final result
  analysed it again, so two requests raced; launching the system recognizer crashed on devices
  without one (`ActivityNotFoundException`); the calendar's selected day was ignored for
  sentences without a date; "quick save" always created a HIGH-priority task with a 10:00
  reminder.
* **Local parser** (`LocalTaskParser`, used when no AI key is set and by the voice quick save):
  Persian digits and number words were not recognised ("ساعت ۴", "ساعت چهار" — Java's `\d` is
  ASCII-only), any number was taken as an hour ("خرید ۲ کیلو نان" → 02:00), keywords matched
  inside other words ("شب" in "شبکه"), and "پس فردا" left "پس" in the title. Tasks without a
  spoken time no longer get an invented 10:00 alarm.
* Times were formatted with the device locale, producing Persian digits in the stored `dueTime`
  on Persian-locale phones; they are now formatted with `Locale.ROOT`.

Found and fixed while moving to Navigation-Compose: launch extras were read on every
`onCreate`, so after opening the app from a reminder or the widget each rotation reopened the
task dialog or the add sheet; a notification tap recreated the activity (`CLEAR_TOP` in standard
launch mode), discarding the current screen; the open screen, the task being edited and the add
sheet were plain `remember` state and reset on rotation.

### P3 — Polish (in progress)

* ✅ **Reduced motion:** `rememberReducedMotion()` reads the system animator scale ("Remove
  animations"). Celebrations respect it: the confetti burst is skipped (the haptic still confirms
  the completion) and the "all done" card fades in with a static trophy frame.
  Looping decorative animations are gated too: `floatingMotion` stays in place, `pulseGlow`
  holds a steady glow, `shimmerLoading` becomes a plain placeholder, and the pulses on the lock
  screen, focus banner, daily pulse, live voice tab and voice dialog (mic ripple, equalizer) rest
  at a fixed value. Sync/refresh spinners keep turning: they report progress.
* ✅ **Content descriptions:** every icon-only button and clickable icon has a label (audited by
  script); the bottom bar no longer reads each tab name twice.
* ✅ **Touch targets:** seven `IconButton`s shrunk to 24–36 dp (close, clear, delete, expand) now
  keep Material's 48 dp minimum; the icons keep their visual size.
* ✅ **Large font scale (first pass):** 18 buttons had a fixed `height` (28–52 dp), so their
  labels were clipped at large font sizes; they now use `heightIn(min = …)` and grow with the
  text while looking the same at the default size.
* ✅ **Calendar grids:** the month view (fixed 240 dp) and the date picker (fixed 220 dp) were
  scrolling `LazyVerticalGrid`s too short for months that span six weeks, so the last week was
  cut off even at the default font size. Both are now plain week rows sized by their content
  (`MonthLayout.weeks`, unit tested), and day cells grow with the font. Date-picker days now use
  Persian digits like the rest of the calendar.
* ✅ **Error messages:** raw library/exception text (English, often technical) reached users in
  the auth dialogs, account card, backup/restore, cloud backup, task manager, AI connection
  tests, image planner and biometric prompt. `UserMessages.of(error, fallback)` now shows an
  error's message only when it is one of the app's own Persian messages; AI failures use the
  existing `AiErrors.userMessage`.
* ✅ **Fake Google sign-in removed:** `signInWithGoogleAccount` marked a hard-coded
  "user@gmail.com" as signed in without authenticating, so the UI would claim a Google account
  while nothing synced. (Its dialog is currently unreachable.) It now fails with an honest
  message; real Google sign-in needs Credential Manager and the Firebase web client id.
* Open: haptics consistency, empty-state consistency.

### Full-app audit (v0.0.3 cycle) — fixed

A second, line-by-line pass over every layer. Each item is fixed and covered by a test that
fails on the old behaviour where one can run without a device.

| Severity | Area | Finding | Fix / test |
|---|---|---|---|
| High | Task editor | Saving an edit built a brand-new `TaskEntity`: new `syncId` and `createdAt` on every edit. The cloud document under the old id was never deleted and synced back as a duplicate; the reminder keyed by the old id was never cancelled. | `TaskForm.build` starts from the original task; `TaskRepository.updateTask(s)` also keeps the stored identity (`TaskIdentity`). `TaskFormTest`, `TaskIdentityTest`, instrumented `TaskRepositoryTest` |
| High | DAO ordering | `ORDER BY priority DESC` sorted enum *names*: URGENT, MEDIUM, LOW, **HIGH**. HIGH tasks were listed below LOW ones. | `TaskSql.PRIORITY_RANK` (CASE on the level). `TaskSqlTest` runs it on real SQLite (sqlite-jdbc) |
| Medium | Task editor | The time field saved any text ("abc", "25:99", Persian digits), breaking time sorting and silently moving reminders to 09:00. | `TaskTimeInput` normalises/rejects; inline error. `TaskTimeInputTest` |
| Medium | Task editor | A recurrence end date before the due date was accepted and ended the series immediately. | `TaskFormError.END_BEFORE_DUE`. `TaskFormTest` |
| Medium | AI chat | Stored history could already contain the message being sent (sent twice), start with an assistant greeting, or hold consecutive user turns; Anthropic-style APIs reject these. | `ChatTurns.normalize` applied for every provider. `ChatTurnsTest` |
| Low | Reports | Category breakdown counted six hard-coded names; custom and AI categories were missing. | `ReportStats.byCategory`. `ReportStatsTest` |
| Low | Persian UI | Latin digits in animated counters, report lines, widget date/time and AI feedback. | Persian digits everywhere they are shown |
| Low | Errors | Live-voice tab showed raw exception text. | `AiErrors.userMessage` |
| Low | Logs | Auth failures logged exception messages and the anonymous uid. | Exception class only |
| Low | Widget | "Strikethrough if completed" only changed colour; unused legacy widget layout/info resources. | Paint flags set; dead resources removed |

| Medium | Backup | JSON backups contained only tasks: every note was silently left behind. | Backup format v4 adds `notes` (import upserts by sync id; v2/v3 files never touch local notes). `TaskBackupManagerTest`, instrumented `TaskRepositoryTest` |
| Medium | Backup | Importing read the whole picked file into memory; choosing a large unrelated file crashed the app. | `BoundedRead` caps reads at 20 MB with a clear message |
| Medium | AI image | Picked photos were decoded at full resolution on the main thread (jank, possible OOM). | Bounds pass + `ImageSampling` downsampling on IO. Tested |

| Medium | Task card | The "N minutes left / overdue" chip was computed once with `remember` and never updated, so "25 minutes left" could show for hours after the deadline passed. | `DeadlineUrgency.of` recomputed on every minute boundary. `DeadlineUrgencyTest` |
| Medium | Task card | Swipe-to-delete dismissed the card before the delete happened; for a recurring task the series dialog could be cancelled, leaving a blank row. | The card snaps back and the list removes the row when the task is really gone |
| Medium | AI settings | Any base URL was accepted, including `http://` (the key would travel unencrypted; the platform blocks it with an obscure error) and malformed addresses. | `AiEndpoint.baseUrlError`: HTTPS only, inline error, save/test disabled. `AiEndpointTest` |
| Low | Accessibility | Swipe complete/delete was unreachable with TalkBack; card clicks had no action labels. | Custom accessibility actions and click labels |
| Low | Persian UI | Latin digits in task time chips. | Persian digits |

Reviewed without findings: recurrence/catch-up, backup import remapping, tombstones, reminder
scheduling and time-change handling, notification privacy (public version), non-exported
receivers, API keys (headers not URLs, cleartext blocked by the platform default), release log
stripping, notes editing (already uses `copy`).

## 3. Architecture after this change

```
UI (Compose) ──events──▶ ViewModels ──▶ TaskRepository ──▶ Room (source of truth)
                                          │  (stamps updatedAt/isDirty, tombstones in txn)
                                          ├─▶ ReminderScheduler ─▶ WorkManager ─▶ NotificationWorker
                                          └─▶ FirebaseSyncManager.requestSync ─▶ SyncScheduler ─▶ SyncWorker
Widget / notification actions ─▶ TaskActionReceiver (not exported) ─▶ TaskRepository
Firestore users/{uid}/{tasks,notes}/{syncId} ◀─▶ FirebaseSyncManager (push dirty + tombstones, pull by cursor, LWW merge)
```

`AppContainer` builds this graph once per process; every entry point (activity, workers,
receivers, widget) uses the same instances.

### Sync protocol

* Push: tombstones → dirty tasks → dirty notes, in batches ≤ 400; dirty flag cleared only if
  `updatedAt` is unchanged (edits made during upload are not lost).
* Pull: documents with `serverUpdatedAt > cursor − 60 s`, paged; merged per document with
  last-write-wins on client `updatedAt`; local tombstones block resurrection by older remote data.
* Every step is idempotent, so interrupted rounds are completed by the next one. WorkManager
  provides network constraints, exponential backoff, de-duplication and survival across restarts.
* Known limitation: LWW relies on roughly correct device clocks.

### Migration from the old sync

Existing rows receive deterministic ids (`LegacySyncIds`) derived from local id + content, so
copies that were previously synced through a code converge, while unrelated rows that share an id
stay separate (a duplicate is preferred over a silent overwrite). Old `sync_spaces` data is not
read anymore; every device keeps its full local copy and uploads it on first sign-in.

## 4. Testing

* **JVM unit tests** (`app/src/test`): Jalali conversion (reference Nowruz dates, leap years,
  30-year round trip), Persian text normalization, recurrence (month/year/Nowruz boundaries, weekly
  day sets, anchor day, count and end limits, catch-up), sync mapping + conflict resolution,
  legacy sync ids, backup parsing (v2/v3, malformed input), reminder times (Tehran zone), AI output
  sanitization and error mapping, the local Persian task parser, heatmap aggregation and the
  voice task draft rules.
* **Instrumented tests** (`app/src/androidTest`): v5 → v6 migration against the real v5 schema with
  Room schema validation; repository behaviour (dirty stamping, tombstones + undo, recurring
  completion idempotency, compare-and-set clean, import remapping, daily note).
* Room schemas are now exported to `app/schemas/` on build — commit them with every schema change.

## 5. Validation status of this change

The environment used for this change could not reach Google's Maven repository, so AGP,
AndroidX and Firebase could not be resolved and **no Android build could be run**. Validation was:

* All pure-Kotlin domain code and its unit tests compiled and passed on the JVM (89 tests).
* The whole of `app/src/main` typechecks with the Kotlin + Compose compiler against desktop
  Compose Multiplatform (same `androidx.compose.*` API), the real `android.jar`, and small stubs
  for the Google-Maven-only libraries (Room, WorkManager, DataStore, Firebase, Lottie,
  biometric, activity). Annotation processing (Room/KSP) and resources are not covered by this.
* The **Release APK** workflow (`.github/workflows/release.yml`) runs `testDebugUnitTest` and
  `assembleRelease` with the real Android toolchain on GitHub's runners. Its first run caught a
  DataStore `Preferences.Pair` destructuring error and unused library layouts that broke
  release resource linking; both are fixed.

Before merging, run on a machine with the Android SDK:

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
./gradlew :app:connectedDebugAndroidTest   # emulator/device
firebase deploy --only firestore:rules      # after reviewing firestore.rules
```
