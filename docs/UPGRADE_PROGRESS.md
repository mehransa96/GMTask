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

## Active milestone

M5 (UI/UX system): design tokens and string resources — not started in code.

## Known blockers (environment / external)

- **Google sign-in**: needs the Firebase project's web OAuth client id (from `google-services.json`) and a Credential Manager flow; the id is not in the repository.
- **Device verification**: no emulator here — app-lock lifecycle, reminders after reboot/timezone change, widget refresh and Compose UI flows are compiled but not executed. Instrumented tests compile in CI only.
- **Release signing secrets**: `GMTASK_KEYSTORE_*` must be added in GitHub → Settings → Secrets (the Actions secrets API is blocked for the agent). Until then release APKs use the debug key.

## Known risks

- LWW relies on device clocks; a device with a far-future clock wins edits until corrected (ADR-005).
- User-supplied AI keys live on the device (encrypted with Android Keystore); a production shared key would need a backend proxy (ADR-007).
- 103 literal `Color(0x…)` values and most Persian copy still embedded in Kotlin (M5).

## Next logical work items

1. Design tokens (spacing/elevation/semantic colours) and move user-visible strings to `strings.xml` screen by screen.
2. Split `GeminiAiAssistant` (1,163 lines) into planner / secretary / pulse units behind typed contracts.
3. Keyset paging for the task list if profiling shows `LIMIT/OFFSET` cost (current lists are in-memory filtered; no evidence yet).
4. Google sign-in once the web client id is provided.
