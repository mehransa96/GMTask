# Architecture decisions (ADR log)

Short records; newest decisions keep their number. Status: **Accepted** unless noted.

## ADR-001 — Keep the manual `AppContainer` (no Hilt migration now)
**Context.** One process-level container builds the database, repository, schedulers, sync and
preferences; ViewModels take dependencies through constructor defaults.
**Decision.** Keep it. Hilt would add annotation processing (KSP/kapt), a Gradle plugin and
generated code for a single-module app whose graph has ~12 nodes. Testability is already met: the
repository takes `TaskChangeEffects`, clock and "today" as parameters, and pure logic is tested on
the JVM. Revisit if the app becomes multi-module or needs scoped graphs per account.

## ADR-002 — One write path: `TaskRepository`
All task/note mutations go through it so every write stamps `updatedAt`/dirty, records tombstones
and triggers reminders, sync and widget refresh. Updates keep the stored identity (`TaskIdentity`):
a caller cannot replace a task's `syncId` or `createdAt`. Tasks and notes share the repository
because they share the sync/tombstone machinery; splitting is cosmetic until notes gain logic.

## ADR-003 — Dates stay as canonical Jalali strings `YYYY/MM/DD` (ASCII digits)
Zero-padded ASCII Jalali strings sort chronologically, are what the UI and recurrence engine use,
and are what existing databases, backups and cloud documents hold. Migrating to epoch days would
touch every table, backup format and cloud document for no correctness gain today. Invariant
enforced at the boundaries: parsers normalise Persian/Arabic digits and padding
(`JalaliDate.parse`, `TaskBackupManager`, `TaskTimeInput`); date math is only done on `JalaliDate`.
Times are `HH:mm` ASCII; reminder instants are computed in the device zone (`ReminderTime`).

## ADR-004 — Recurrence stays in its persisted columns, computed by `RecurringTaskHelper`
Typed enum + interval + weekday list + end date/count, with monthly anchoring to the series'
original day and catch-up for overdue completions. Backward compatible with every stored row.

## ADR-005 — Sync conflict rule: LWW on client `updatedAt`, deterministic ties
Newer `updatedAt` wins; tombstones compete on the same clock; at an exact tie a deletion wins,
otherwise the larger content fingerprint wins (SHA-256 of user-visible fields), so two devices
always converge. Server revisions were considered: they would need a server-side counter
(Cloud Function or transaction per write) and a migration of every document. Not justified for a
single-user, multi-device app; the clock-skew risk is documented in `UPGRADE_PROGRESS.md`.

## ADR-006 — Firestore rules as an allowlist
Per-user subtree only; root user document read-only; task/note documents limited to the fields
`SyncMapper` writes, with types; `serverUpdatedAt` must equal `request.time`; no hard deletes.
Rules are tested against the emulator (`firestore-tests/`) in CI.

## ADR-007 — AI: user-supplied keys, provider catalogue in `AiModels`
The app ships no production AI key (the Gemini build key is injected only into debug builds).
Users bring their own key; it is encrypted with Android Keystore (`SecretCipher`) and excluded from
backups. Endpoints must be HTTPS (`AiEndpoint`). A backend proxy is only needed if the product
decides to offer AI without the user's own key — that is a product/billing decision, not taken here.
Local parsing (`LocalTaskParser`) keeps task entry working offline; AI output is sanitised before use.

## ADR-008 — No fake features
Controls that cannot work are removed or relabelled truthfully (Google sign-in removed until
implemented; "Live" voice replaced by recognizer → provider → TTS voice chat).

## ADR-009 — Daily notes: many notes per date
The notes screen creates titled, tagged notes on any date, several per day. A per-date uniqueness
constraint would contradict that product behaviour, so none is added; `saveDailyNote` (calendar
quick note) updates the newest note of that date instead of inserting duplicates.

## ADR-011 — AI code split by responsibility
Network orchestration (`GeminiAiAssistant`, `UniversalAiClient`) is separate from the offline
logic (`LocalSecretary`, `DayPlanner`, `LocalTaskParser`), which is pure and takes the date/hour as
parameters so it is deterministic in tests. Callers use the unit they need; no facade.

## ADR-012 — Theme presets as tested token sets
Presets are plain ARGB token sets (`ThemePalettes`, no Compose types) built from fixed tone
steps of one hue family per role, so every preset has the same hierarchy and contrast is a JVM
unit test rather than a visual judgement. The original blue is the default, with contrast fixes
only. Screens use Material roles (`primary`/`secondary`/`tertiary`, surfaces); fixed colours are
reserved for meaning (priority, category, done, holiday, provider branding). Preferences store the
preset id and mode as strings; unknown ids fall back to the default, so removing a preset never
breaks a stored setting.

## ADR-013 — Windows app: Compose Desktop sharing the Android domain code
The Windows app (`desktop/`) is a separate Gradle build with Compose Multiplatform Desktop, so
the Android build and its dependencies are untouched. It compiles the platform-free Android
sources directly (entities, Jalali calendar and holidays, recurrence, sync wire format and
conflict resolver, theme palettes) instead of copying them, so both apps keep one set of rules;
shared files must stay free of `android.*` imports (the desktop compile enforces it). Room
annotations resolve to no-op stubs on desktop; storage is plain SQLite with the same columns.
Packaging uses jpackage via the Compose plugin (MSI, EXE, portable folder) with a bundled JRE,
built on a Windows runner.

## ADR-014 — Desktop cloud sync over Firebase REST, same protocol as Android
There is no official Firebase SDK for desktop JVM, so the Windows app uses the public REST APIs
(Identity Toolkit e-mail/password sign-in, Secure Token refresh, Firestore `commit`/`runQuery`)
with the same data layout, dirty flags, tombstones, cursor overlap and last-write-wins resolver
as `FirebaseSyncManager`. Writes set `serverUpdatedAt` with a server `REQUEST_TIME` transform so
the unchanged `firestore.rules` accept them; this is tested against the real Auth and Firestore
emulators (`EmulatorSyncTest`). Sync runs only when the user presses Sync (or F5/Ctrl+R), as
requested. The Firebase web API key is a public project identifier, not a secret; it is
injected at build time from the `GOOGLE_SERVICES_JSON` secret or imported by the user, never
committed. The refresh token is stored in the user's own profile folder (`%APPDATA%\GMTask`).

## ADR-015 — Local data belongs to the account that last synced
A device's rows are bound to the last account that synced on it (`AccountSwitch`, shared by both
apps). Signing in to a different account removes the previous account's local copy, which stays
in its own cloud space, instead of keeping it. Kept rows would upload their pending changes, and
any later edit, into the other account. Both apps show unsynced changes before sign-out and say
what happens before an account switch. Android runs the removal and the rebinding under the sync
lock, so no round sees old rows or old cursors with the new account.

## ADR-016 — Editors apply edits to the current row
Editors hand the repository a function over the fields they show; the repository applies it to
the row as stored at save time. Saving a snapshot would silently revert anything changed while
the editor was open (a tick in the list, a synced edit) and, being newer, would win on every
device.

## ADR-017 — Tags are a comma-separated text column
Tasks gain `tags TEXT NOT NULL DEFAULT ''` (Room v7, additive migration; desktop adds the column on
open). Tags are stored as a clean comma-separated list produced by the shared `Tags` object, which
also parses user input (`,` `،` `;` new lines, optional `#`) and compares by the Persian search
key, so «#پروژه» and «پروژه » are the same tag. A join table was not worth it for a personal list
of at most a few thousand tasks, and a single string keeps the sync document, the backup format
and the Firestore rule (`tags is string`) simple. Untagged tasks keep their old sync fingerprint.

## ADR-018 — One assistant surface
All AI features sit in the assistant tab as a single chat with two modes (talk / create a task).
The task list is for tasks only. Removing the extra assistant tabs cut five screens whose
functions either duplicated the chat (advisor, dictation, voice chat) or were rarely useful.

## ADR-019 — Holiday data: published years plus a marked forecast
Religious holidays depend on moon sighting in Iran and are published a year ahead, so they are
data, not computation. Years with a published calendar are entered from it and covered by tests
(1405 matches all 26 official holidays). Later years are forecast as the Umm al-Qura date plus one
day — the offset that reproduced 1405 and 1406 — and each such holiday carries a note that the
official announcement may move it by a day. Outside the table only fixed solar holidays show.
To add a year: copy the published list into `PersianHolidays.religiousHolidays` and move
`FIRST_PROVISIONAL_YEAR`.

## ADR-020 — The task list is grouped by day, then paged
Sections (overdue, today, tomorrow, next 7 days, later, done in the past) are computed in
`TaskListStateBuilder` and the page limit is applied to the section-ordered list, so the first
page always starts with what needs attention. Rescheduling changes only the date of the row as
stored at that moment (`TaskRepository.rescheduleTasks`).

## ADR-021 — Note pins and checklists
`isPinned` is a column (Room v8, additive) and a synced field, because pinning is a deliberate
choice the user expects on every device. Checklists are not a schema: `- [ ]` / `- [x]` lines in
the note text (parsed by the shared `NoteChecklist`), so they sync, back up and show on older
app versions as readable text.

## ADR-022 — One accent per theme, pure black in dark
Each preset is built from a single hue: secondary is that hue pulled toward grey and tertiary a
deeper step of it, so no screen mixes accent families. UI colours that used to be fixed
(priority, category, success, chart and note colours) are `@Composable` aliases of the scheme
(`ui/theme/Color.kt`, `statusColorsFor`): urgent/overdue and holidays use `error`, high and done
use `primary`, medium uses `secondary`, low uses `outline`; categories and notes use `primary`.
Stored category and note colours stay in the data (sync and backups are unchanged) but are not
painted. Dark mode is always pure black (`SchemeTokens.pureBlack()`): the page is black and cards
sit on near-black container steps without borders or shadows; the separate setting was removed
on both apps (the old preference key is simply no longer read). `ThemePalettesTest` keeps every
pair at WCAG AA in light, dark and black.

## ADR-023 — Display digits, the Vazirmatn family, note size and motion
**Digits.** Every screen formats numbers through `PersianText.toPersianDigits`, which now means
"display digits": Latin by default, Persian when `PersianText.usePersianDigits` is set (preference
`pref_persian_digits` on Android, `ui.persianDigits` on Windows; the app re-composes on change,
and the process-wide value also covers notifications and widgets). `persianDigitsAlways` exists
for the setting's own preview. Literal Persian digits in UI strings were changed to Latin and
routed through the function. User text (note and task content, exports) is never converted.
**Font.** The old `vazirmatn.ttf` was a Latin-only subset; the five-weight Vazirmatn family
(v33.0.3, OFL) replaces it on both apps.
**Note size.** Notes are capped at 400,000 characters (`NoteTools.MAX_CONTENT_CHARS`), applied in
the editors and on save/import: Android's `CursorWindow` cannot read a row over 2 MB, and the
cap keeps Persian text under Firestore's 1 MiB document limit. Uploads are batched by bytes
(`SyncLimits`, 8 MB per request) as well as count; an item over 1,000,000 bytes is not sent and
stays dirty on the device, so the rest of the sync proceeds. The rules' `size() < 64 * 1024`
clause was removed — the emulator showed it accepted a 252 KB note, so it never limited bytes.
**Motion.** `ui/util/MotionUtils.kt` (Android) and `desktop/ui/Motion.kt` hold the specs: fade
through for top-level switches, shared axis Z for full screens, RTL-aware shared axis X for
months, critically damped item placement; durations 90/210/300 ms with Material 3 emphasized
easing. Android's "remove animations" setting still turns them off.

## ADR-010 — Creator attribution stays (owner's decision pending)
"Created by Mehran Sabzali" is deliberate, visible branding by the app's author, not leaked
personal data (no e-mail or contact). Kept; flagged in `RELEASE_READINESS.md` for the owner to confirm.
