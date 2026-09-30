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

## ADR-010 — Creator attribution stays (owner's decision pending)
"Created by Mehran Sabzali" is deliberate, visible branding by the app's author, not leaked
personal data (no e-mail or contact). Kept; flagged in `RELEASE_READINESS.md` for the owner to confirm.
