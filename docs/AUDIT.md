# GMTask 1.12.1 baseline · 0373f34

Source review and local JVM checks only. This is an initial release gate, not full device certification.

Android Compose screens use manual AppContainer injection, TaskRepository and Room v9. WorkManager handles scheduled work. Desktop Compose uses DesktopStore (SQLite) and compiles selected Android Kotlin sources via sharedFromAndroid. GoogleTasksApi is blocking and needs an IO dispatcher. Existing Google data models and merge policies alone do not schedule sync. Guest use must not depend on OAuth or Firebase.

|Priority|Evidence and action|Estimate|
|---|---|---|
|P0|app/build.gradle.kts falls back to tracked signing credentials and then debug. Remove both fallbacks and require secrets in release.yml. Owner must address key exposure in both repositories and their history before publication.|1 day plus owner review|
|P0|AppDatabase allows destructive migration from 1 and 2. Recover historical schemas and test upgrades with populated fixtures before claiming lossless migration.|2–4 days|
|P1|DesktopSyncEngine already uses SecretStore. Failed DPAPI writes silently fall back to Base64 and previous plain envelopes stay unprotected. Reject failed writes and reseal readable legacy values.|1 day|
|P1|Google Tasks REST support lacks a complete account-to-local synchronization lifecycle. Validate account isolation, tombstones and offline retries before enabling it.|multiple weeks|
|P2|Verify RTL, font scaling, glass contrast and keyboard focus on device and Windows. Capture screenshots for each theme.|3 days|

AGP 8.8.2, Kotlin 2.0.21, Gradle 8.14.3. Release R8 and resource shrinking already enabled. Dependency advisories, MASVS review, Dastyar shell/file handling, DST, Doze, IPC, hotkeys, screen inventory and performance still require validation. See RELEASE_AUDIT.md for executed checks.
