# GMTask pre-release checkpoint · 2026-12-13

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
