# Release readiness

Classification: **Verified** (evidence exists) · **Limitation** (known, non-blocking) ·
**Env-blocked** (needs a device/credential not available to the agent) · **Open** (remaining work).

| Item | Status | Evidence / note |
|---|---|---|
| App starts and every screen opens | Verified | `AppSmokeTest` on an API 34 emulator in CI (found and fixed a launch crash present in 0.0.2) |
| Debug build | Verified | CI `assembleDebug` on every PR |
| Release build + R8 | Verified | `release.yml` produced v0.0.1 / v0.0.2 APKs |
| Release signing | Env-blocked | Add `GMTASK_KEYSTORE_*` secrets; otherwise APKs use the debug key and updates need a reinstall |
| Room migrations | Verified | `MigrationChainTest` (3→6, SQLite + Room schema equality) and `MigrationTest` on the emulator |
| Backup / restore | Verified (format, notes, bounded read, no secrets in backup) | `TaskBackupManagerTest` |
| Firestore rules | Verified | emulator suite, CI job |
| Account isolation on sign-out | Verified | `LocalAccountDataCleanerTest` on the emulator |
| Sync conflicts | Verified (unit) | `SyncMergeTest` |
| Reminders after reboot / timezone change | Env-blocked | logic unit-tested (`ReminderTimeTest`); delivery needs a device |
| Widget freshness | Env-blocked | refresh wired from repository effects and sync listener |
| Offline behaviour | Verified by design | Room is the source of truth; AI falls back to `LocalTaskParser` |
| AI provider failures | Verified (unit) | `AiErrors` mapping, `AiEndpoint`, `ChatTurns`, model-id upgrade |
| Fake features | Verified | Google sign-in and "Live" voice removed/replaced |
| Sensitive logging | Verified in review | no titles, notes, keys, e-mails or uids in logs; `Log.d/v` stripped by R8 |
| Secret handling | Verified in review | no production AI key in release; user keys Keystore-encrypted |
| App lock (cold start, background, rotation) | Env-blocked | policy unit-tested (`AutoLockPolicyTest`) |
| Accessibility | Limitation | TalkBack actions on task cards; full audit needs a device |
| Localization to resources | Open | system surfaces (notifications, channels, widget) in `strings.xml`; in-app copy still in Kotlin |
| Design tokens | Limitation | colours are tokenised in the theme; 13 feature literals remain (heatmap scale, brand gradient) |
| Google sign-in | Open (blocked on web client id) | removed from UI until implemented |
| Creator attribution | Owner decision | "Created by Mehran Sabzali" kept as branding (ADR-010) |
| Versioning | Verified | versionCode 4 / 1.0.0, `CHANGELOG.md` |
