**Historical checkpoints.** Use [the 2.0 release audit](RELEASE_AUDIT.md) for current status.

# Release readiness

Classification: **Verified** (evidence exists) · **Limitation** (known, non-blocking) ·
**Env-blocked** (needs a device/credential not available to the agent) · **Open** (remaining work).

| Item | Status | Evidence / note |
|---|---|---|
| App starts and every screen opens | Verified | `AppSmokeTest` on an API 34 emulator in CI (found and fixed a launch crash present in 0.0.2) |
| Debug build | Verified | CI `assembleDebug` on every PR |
| Release build + R8 | Verified | `release.yml` produced v0.0.1 / v0.0.2 APKs |
| Release signing | Owner action | Supply all four Actions secrets in RELEASE_SIGNING.md. Local release builds without a key remain unsigned. |
| Room migrations | Verified | `MigrationChainTest` (3→6, SQLite + Room schema equality) and `MigrationTest` on the emulator |
| Backup / restore | Verified (format, notes, bounded read, no secrets in backup) | `TaskBackupManagerTest` |
| Firestore rules | Verified | emulator suite, CI job. 1.4.0 adds `tags` and 1.5.0 `isPinned`: the owner must re-publish `firestore.rules`, or syncing a tagged task or a pinned note is refused |
| Official holidays | Verified 1402–1406; 1407–1408 forecast (marked in the app) | `PersianHolidaysTest`; update yearly from the published calendar (ADR-019) |
| Account isolation on sign-out | Verified | `LocalAccountDataCleanerTest` on the emulator |
| Sync conflicts | Verified (unit) | `SyncMergeTest` |
| Reminders | Verified | scheduling and worker `ReminderInstrumentedTest`; zone/clock/boot rescheduling `TimeChangeInstrumentedTest` (emulator); time logic `ReminderTimeTest` |
| Widget content | Verified | `WidgetFactoryInstrumentedTest` on the emulator |
| Offline behaviour | Verified by design | Room is the source of truth; AI falls back to `LocalTaskParser` |
| AI provider failures | Verified (unit) | `AiErrors` mapping, `AiEndpoint`, `ChatTurns`, model-id upgrade |
| Fake features | Verified | Google sign-in and "Live" voice removed/replaced |
| Sensitive logging | Verified in review | no titles, notes, keys, e-mails or uids in logs; `Log.d/v` stripped by R8 |
| Secret handling | Verified in review | no production AI key in release; user keys Keystore-encrypted |
| App lock (cold start, background, rotation) | Verified | `AppLockInstrumentedTest` on the emulator; policy `AutoLockPolicyTest` |
| Accessibility | Limitation | TalkBack actions on task cards; full audit needs a device |
| Localization to resources | Open | system surfaces, ~610 screen texts and the task/settings ViewModel messages in `strings.xml`; ~410 Persian literals remain in UI code (data lists such as categories and advice cards, assistant replies built in `AssistantViewModel`, AI prompts) |
| Design tokens | Limitation | colours are tokenised in the theme; 13 feature literals remain (heatmap scale, brand gradient) |
| Google sign-in | Open (blocked on web client id) | removed from UI until implemented |
| Creator attribution | Owner decision | "Created by Mehran Sabzali" kept as branding (ADR-010) |
| Versioning | Verified | versionCode 8 / 1.3.0, `CHANGELOG.md`; Windows package from the tag |
| Product QA audit (both apps) | Done | `docs/QA_AUDIT_1.3.md`: 10 defects fixed with tests, 2 owner actions (signing key, Firebase config) |
| Stable Android signing | Publication blocked | CI requires an approved SHA-256 fingerprint and rejects the exposed 1.12.1 certificate. Verify the replacement signing and data migration path. |
| Windows app | Verified (CI) | desktop tests + headless screenshots of every screen; MSI/EXE/portable built on `windows-2022` |
| Android ↔ Windows sync | Verified (emulators) | `EmulatorSyncTest` with the real rules; live use needs the owner's Firebase project (`docs/FIREBASE_SETUP.md`) |
| Windows installer signing | Limitation | installers are unsigned, so SmartScreen shows «Windows protected your PC» → More info → Run anyway |
