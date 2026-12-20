# GMTask

مدیریت کارها، یادداشت‌ها، یادآورها و تقویم شمسی برای اندروید و ویندوز. در حالت مهمان می‌توانید بدون اینترنت کار کنید. در تنظیمات، بخش «داده‌ها»، امکان پشتیبان‌گیری، بررسی دستی نسخه و مشاهدهٔ مجوزها وجود دارد.

[دریافت نسخهٔ پایدار](https://github.com/mehransa96/GMTask/releases/latest) · [آمادگی نسخهٔ ۲](docs/RELEASE_AUDIT.md) · [حریم خصوصی](site/privacy/index.html)

نسخهٔ ۲ در مرحلهٔ آزمون است. برای ارتقا از نسخه‌های قدیمی اندروید، برنامه را حذف نکنید. ابتدا [راهنمای امضا و حفظ داده‌ها](docs/RELEASE_SIGNING.md) را بخوانید. اتصال اختیاری Google Tasks محدود به فهرست پیش‌فرض و کارهای مرتبط است. با انتخاب تقویم اصلی گوگل می‌توانید رویدادها را ببینید، رویداد تازه بسازید و عنوان رویدادهای شخصی را تغییر دهید. انتقال Keep از راه فایل Takeout، اشتراک‌گذاری و کپی انجام می‌شود.

## English

GMTask is a Persian-first offline task manager, notebook and Jalali calendar for Android and Windows. Open Settings → Data for backup, third-party notices and an optional GitHub update check. Version 2.0 is under validation. The stable 1.13.0 release is for Windows. Read the [signing guide](docs/RELEASE_SIGNING.md) before planning an Android upgrade.

[Google Tasks](docs/GOOGLE_SYNC_SETUP.md) is optional and requires registered clients and consent. Android schedules background checks. Windows checks while running. The default task list and linked edits are supported. Opt in to the primary Google calendar to view events, create all-day or one-hour events and edit eligible titles. Keep transfers use Takeout JSON, sharing or copy and paste.

## Theme previews / نمونهٔ پوسته‌ها

![Android and Windows QA theme previews](docs/store/themes.jpg)

## Build

Requirements: JDK 17+, Android SDK (compile SDK 35).

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest          # JVM unit tests
./gradlew :app:connectedDebugAndroidTest  # instrumented tests (emulator/device)
```

Optional configuration:

* `app/google-services.json` — enables Firebase Auth + Firestore sync. Without it the app runs
  in guest mode with Firebase sync unavailable. Google Tasks is configured separately.
* `.env` with `GEMINI_API_KEY=...` — compiled into **debug** builds only, for development.
  Release builds never embed an API key; users enter their own key in AI settings (stored
  encrypted with the Android Keystore).

## Firestore rules

`firestore.rules` restricts every user to `users/{uid}/…`. Deploy with
`firebase deploy --only firestore:rules`.

## Architecture & roadmap

See [docs/ENGINEERING_AUDIT.md](docs/ENGINEERING_AUDIT.md).
