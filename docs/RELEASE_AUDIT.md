# GMTask 2.0.0 public release review

**Publication hold.** The previous public Windows release remains [1.13.0](https://github.com/mehransa96/GMTask/releases/tag/v1.13.0).
The candidate uses Android version code 20, the same application ID, Room schema 9 and the existing Windows upgrade UUID.
[PR 44](https://github.com/mehransa96/GMTask/pull/44) tracks validation. Check the [candidate checks](https://github.com/mehransa96/GMTask/pull/44/checks) before tagging. A workflow dispatch includes API 26, 30, 34 and 35. Public release PRs from qa/public-* run this same matrix. Other PRs cover API 34.

| Area | Evidence and limits |
|---|---|
| Local checks | 254 Android unit tests passed. Lint reported 0 errors and 158 warnings, including 84 unused resources, 22 typography findings, five notification image descriptions, four RTL padding findings and three context lifetime warnings. Desktop JVM on Linux passed 124 tests and skipped four environment-dependent cases. See Windows and Firebase jobs for platform-specific results. |
| Data retention | The old destructive fallback was replaced by additive upgrades for compatible taskyar_db databases. Schema 1 is reconstructed from 87ec10f. Schema 2 is a partial-note fixture. The separate taskyar_database from 7ebf7e5 is untouched and has no automatic importer. Unsupported shapes can fail to open. Retain backups. |
| App lock | The initial API 26 test found PIN authentication unavailable. AndroidX now uses the device credential with the supported biometric class on each OS. On Android 8–10, tap Unlock to open the system credential activity so the lock UI remains visible on launch and recreation. Validate actual authentication, cancellation and relocking with a physical device. |
| Updates | Settings → Data checks the public GitHub API only when tapped. Tests cover platform assets, draft releases, malformed tags, ordering and incomplete uploads. No download or installation occurs. |
| Dependencies | On 2026-12-14 OSV matched four Maven coordinates. Updated Guava, protobuf-javalite, Ktor and JSON-java. The revised inventory returned zero matches across 306 coordinates via `python3 tools/check-advisories.py`. The tool submits public package coordinates only. Review runtime classpaths on upgrades and refresh both license inventories. Native DLLs, optional model downloads and external tools need separate review. |
| Distribution | The Windows runner tests the portable UI and database and silently installs and removes the MSI. Validate interactive EXE installation, upgrade, Explorer integration, microphone and Narrator separately. [Store assets and Data safety review](STORE_LISTING.md) include a bilingual draft and original-size screenshot collection in API 34/35 CI artifacts. |

## Owner and engineering gates

1. Follow [signing and migration](RELEASE_SIGNING.md). Validate existing installs with backups before selecting a replacement identity. Do not distribute any QA-signed or unsigned artifact.
2. Confirm the Google project, clients, consent, OAuth verification and [manual device tests](QA_TEST_PLAN.md). Tasks is opt-in for the default list. Calendar still lacks the end-to-end sync flow. Consumer Keep uses sharing or copy.
3. Confirm the applicable Play target SDK, privacy policy deployment, deletion and retention flows and Data safety answers for the exact build. Check the notices against the final dependency graph.
4. Complete accessibility, real-device timing, reminder and Windows upgrade checks. Shared coverage, detekt and ktlint targets remain unverified. Review lint warnings. Run the full matrix on any changed application code before signing.

---

# GMTask pre-release checkpoint · 2026-12-13

## QA branch update

The QA branch `qa/gmtask-android-windows` contains the opt-in Google Tasks integration and the
reorganized Persian settings screens. The application code tested on both platforms is at
`b7febb0`. [The GitHub Actions run](https://github.com/mehransa96/GMTask/actions/runs/49154754961)
contains build artifacts and platform reports.

| Check | Result |
|---|---|
| Android JVM and lint | 252 unit tests passed. Android Lint reported zero errors and 218 warnings. |
| Android API 34 | 45 tests passed, including light and dark screenshots, primary flows, Room, and widgets. |
| Android API 28 | The debug app launched on a local AOSP emulator. Settings and the Google Tasks tab were inspected. The missing Play services path displayed an error and the app remained open. |
| Android optimized build | R8 and resource shrinking passed with no release key. A copy signed with the QA key was installed over the debug app on the same emulator. It launched, retained the four sample tasks, and displayed Google Tasks settings. |
| Windows | 126 tests passed and two emulator-dependent tests were skipped in the Windows job. Windows DPAPI and native speech decoding passed. Portable GMTask launched on the Windows runner, created an isolated database and laid out its Compose UI. MSI, EXE and portable ZIP artifacts were produced. |
| Firebase | The Firestore rules and desktop integration passed against local Auth and Firestore emulators. |
| Visual evidence | Compose captured 53 Windows and 46 Android screenshots after the settings work. The comparison archive includes views from the earlier QA branch, both themes and the local Android emulator. |

### Remaining release gates

- Google Tasks sync covers the default list, imports, and linked task edits. Android defers work
  to WorkManager. The Windows timer runs while the app process is open. Unrelated local tasks
  and deletions stay local. Conflicting edits remain available for review.
- A registered OAuth client for each platform, a consenting test account, and a physical phone
  are required to verify real consent, reconnect, and device scheduling. See
  [Google sync setup](GOOGLE_SYNC_SETUP.md). Calendar has no active sync flow. Consumer Keep
  uses the existing sharing flow.
- Installation and upgrade with a public release key, MSI and EXE installer execution,
  microphone input, Explorer menus, Narrator and battery-managed Android reminders remain
  open for manual testing.
- The previous signing material was checked into public history. It was removed from the
  current QA tree and retained in the local workspace. Treat the key and credentials as
  exposed. Before public release, establish a replacement signing path compatible with
  existing installations. See [Release signing](RELEASE_SIGNING.md).

## Earlier checkpoint

The following records the baseline before the QA branch and its emulator and Windows runs.

Development baseline 1.12.1 (18). Public 2.0 is blocked. This report covers local source changes in mehransa96/GMTask. No deployment, release tag or external PR was created.

|Check|Result|
|---|---|
|Android JVM on Temurin 17, SDK 35|252 passed, 0 failed, 0 skipped. Includes palette distinctness and contrast, true-black backgrounds and bounded diagnostic reports.|
|Android debug|assembleDebug and compileDebugAndroidTestKotlin passed. apksigner verified debug signature. No emulator or device test executed.|
|Android release|assembleRelease passed with R8, resource shrinking and lintVitalRelease using a 5 GiB Gradle heap. Verified unsigned APK archive integrity and absence of signing. No installation or launch test.|
|Release signing guard|Gradle reported Config null with no credentials. The restore step rejected missing secrets. Signed publication and an upgrade from a previous install remain untested.|
|Android lint|lintDebug completed with zero errors and 228 warnings. Fixed remote view inflation, invalid audio constants and literal byte order marks. Widget touch targets and dynamic accessibility labels still need device testing.|
|Desktop JVM on Linux|125 passed, 0 failed, 1 skipped. Only Windows DPAPI was skipped. The run included two real Firebase emulator tests, native sherpa-onnx decoding with the SHA-256 verified Persian model, mocked Tasks and Calendar responses, and SQLite conflict handling. No microphone test.|
|Desktop rendering|49 nonblank JPEGs from Compose, including the six main screens in light and dark, tool tabs and task palettes. Sampled the settings, tasks, notes and calendar images visually. No before/after baseline or physical Windows validation.|
|Firestore|26 rules checks passed using Firestore emulator 1.22.0 verified against the Firebase CLI SHA-256. The desktop suite also verified convergence and long-note behavior with local Auth and Firestore. No production data used.|
|Site|Validated matching HTML tags and internal page paths for the homepage, privacy and terms pages. Local draft only.|
|CI|Parsed workflow YAML locally. Manual emulator matrix and Windows jobs have not run.|

## Reproduction

Run the Android targets from the repository root with JDK 17 and Android SDK 35. Use Java 21 for the Firebase CLI. Point JAVA_HOME at the JDK used by the Gradle wrapper when the CLI starts desktop tests. The combined desktop command requires both emulator ports free, a verified model cache or access to the model provider, and a Unix shell.

```sh
./gradlew --max-workers=3 -Dorg.gradle.jvmargs=-Xmx5g :app:testDebugUnitTest :app:assembleDebug :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleRelease
cd firestore-tests
npm ci --no-audit --no-fund
npm test
GMTASK_ASR_TEST=1 node_modules/.bin/firebase emulators:exec --only auth,firestore --project demo-gmtask --config ../firebase.desktop.json 'cd .. && GMTASK_EMULATOR_HOST=127.0.0.1 ./gradlew --max-workers=2 -p desktop test'
```

## Remaining release gates

- Keep both repository histories private until the owner resolves previously committed signing credentials. Public builds must never use a fallback key.
- Obtain migration fixtures for old databases. The schema v9 export is a baseline, not proof of lossless upgrades from v1/v2.
- Complete real OAuth, per-account local database reconciliation, disconnect, background scheduling and retry tests. Keep is manual. See GOOGLE_SYNC_ARCHITECTURE.md.
- Validate guest workflows, RTL at large font scales, accessibility, notification recovery, voice typing, Windows installers and upgrade behavior using QA_TEST_PLAN.md.
- Lint warning triage, additional static analysis, dependency and license checks, shared coverage metrics, real-device benchmarks, UX redesign and store assets remain open.
