# Android listing draft

## فارسی

**GMTask | کارها و تقویم شمسی**

کارها، یادداشت‌ها و یادآورهای روزانه را با تاریخ شمسی مدیریت کنید.

از فهرست امروز شروع کنید. برای هر کار یک زمان و اولویت بگذارید، کارهای تکراری را برنامه‌ریزی کنید و روی صفحهٔ اصلی گوشی کارهای مهم امروز را ببینید.

- یادداشت بسازید، چک‌لیست اضافه کنید و یادداشت‌های پرکاربرد را سنجاق کنید.
- با تقویم شمسی بین روزها جابه‌جا شوید و گزارش کارها را ببینید.
- از میان پوسته‌های روشن و تیره انتخاب کنید یا ظاهر برنامه را با تنظیمات دستگاه هماهنگ کنید.

برای مدیریت کارها و یادداشت‌ها نیازی به اینترنت یا ثبت‌نام ندارید. دستیار هوشمند اختیاری است و به اینترنت و کلید شخصی نیاز دارد. ارائه‌دهنده ممکن است هزینه دریافت کند.

## English

**GMTask | Persian Calendar**

Plan tasks, notes and reminders offline with a Persian calendar.

Set priorities, schedule recurring tasks and see today's important items on your home screen. Add checklists to notes, pin frequently used notes and review your progress by date. Choose a light or dark theme or follow your device settings.

The interface is primarily in Persian. Tasks and notes work without an account. Optional AI assistance uses an internet connection and your own provider key. Provider charges may apply.

## Owner review before submission

- Confirm the release variant, target API required by Play, supported devices, signing identity and account deletion URL. Use actual Android screenshots from that build.
- Assess the final APK and enabled SDKs against the current Play Data safety questions. Review email and account identifiers for Firebase Authentication, task and note content for Firestore, AI prompts and related data sent to providers, microphone use and Android backup. Verify deletion, retention, transport encryption and optionality for each enabled flow.
- Do not infer Play declarations from permissions alone. Test guest mode and inspect the final merged manifest. Recheck privacy copy if provider configuration changes.
- Do not promise automatic Google synchronization. Mention Firebase only when enabled in the distributed build.

## Review package for 2.0

[Feature graphic](store/feature.png) · [Editable SVG](store/feature.svg) · [Theme gallery from 1.13 QA](store/themes.jpg)

Use the original store_*.png images in the API 34 or 35 CI artifact after verifying that the screens match the final signed build. The theme collage illustrates customization and is separate from the phone screenshots.

| Play disclosure topic | Candidate response to confirm against the actual distribution |
|---|---|
| Offline tasks, notes, calendar and local diagnostics | Local processing. No automatic report upload. The user chooses the export destination. |
| Optional Google Tasks | Account email and ID, task titles, descriptions, dates and completion travel to Google for app functionality. Disconnect stops future sync. Imported rows remain local. |
| Optional Firebase | When configured, email, identifiers, tasks and notes including imported tasks may be stored in Auth and Firestore. Confirm cloud deletion and retention separately. |
| Assistant and voice | User-selected AI providers receive submitted prompts and context. System speech recognition may send audio to its provider. Review provider processing and retention. |
| Update lookup | User initiated HTTPS connection to GitHub. Network metadata including IP address reaches GitHub. No local content or account identifier is included. |
| Advertising | No advertising integration intended. Reconcile third-party SDK disclosures and the merged manifest before declaring collection, sharing or tracking. |

Verify the applicable target SDK, account deletion URL, Data safety answers and OAuth verification in the owner consoles. Do not submit the unsigned AAB or use a QA key for production.
