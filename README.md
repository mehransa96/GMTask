# GMTask

Persian-first task manager, notes, Jalali calendar and AI assistant for Android
(Kotlin, Jetpack Compose, Room, WorkManager, Firebase).

## Build

Requirements: JDK 17+, Android SDK (compile SDK 35).

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest          # JVM unit tests
./gradlew :app:connectedDebugAndroidTest  # instrumented tests (emulator/device)
```

Optional configuration:

* `app/google-services.json` — enables Firebase Auth + Firestore sync. Without it the app runs
  fully offline and the sync card reports cloud sync as unavailable.
* `.env` with `GEMINI_API_KEY=...` — compiled into **debug** builds only, for development.
  Release builds never embed an API key; users enter their own key in AI settings (stored
  encrypted with the Android Keystore).

## Firestore rules

`firestore.rules` restricts every user to `users/{uid}/…`. Deploy with
`firebase deploy --only firestore:rules`.

## Architecture & roadmap

See [docs/ENGINEERING_AUDIT.md](docs/ENGINEERING_AUDIT.md).
