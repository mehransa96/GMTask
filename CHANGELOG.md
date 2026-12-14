# Changelog

## Unreleased

- Add optional primary-calendar synchronization, offline drafts, conditional title edits and explicit conflict handling.
- Preview individual Keep Takeout JSON notes and checklists before saving. Send a copy on Android or open Keep with clipboard text on desktop.
- Measure optimized Android launches, memory and Windows packaged startup in CI.

## 2.0.0 — in validation, unpublished

- Update Guava, Protobuf Lite, Ktor and JSON-java after OSV review.
- Accept the system screen lock through AndroidX on Android 8–10 and retain strong biometric or device credential authentication on newer releases.
- Include offline library and model notices and preserve original-resolution Android screenshots for store review.
- Preserve legacy taskyar_db data during compatible schema 1 and 2 upgrades. Unsupported shapes roll back.
- Check for platform-specific stable releases from Settings on request. No automatic download or installation.
- Exercise silent MSI installation and removal alongside packaged Windows startup in CI.

## 1.13.0 — 2026-12-14

- Added 12 built-in themes across Neumorphism, Glassmorphism, Claymorphism and Spatial UI, with previews and light, dark and system modes.
- Grouped settings into appearance, accounts and data on both platforms.
- Added opt-in Google Tasks synchronization for the default list. Unrelated local tasks remain local. Android schedules checks in the background and Windows checks while GMTask is running. Google OAuth configuration and consent are required.
- Published the Windows installers and portable app. Public Android packages require a safe signing and upgrade path.

- Fixed launcher widget inflation and header overlap, increased widget actions to 48 dp and named completion actions for screen readers.
- Added conditional synchronization of existing Google Tasks links with transactional local updates, conflict handling and incomplete-page rejection. Synchronization keeps conflicting edits for review.
- Redacted session and OAuth objects in diagnostics. Ambiguous or malformed OAuth callbacks now return a failure.
- CI saves desktop screenshots and XML reports. Explicit native speech checks now fail if the model cannot be downloaded or its checksum differs.

- Android releases require externally supplied signing material. CI checks the final APK against the configured certificate and rejects the previously exposed certificate. Local release builds without a key are unsigned.
- Windows secret writes stop if encryption fails. Legacy Base64 sessions are resealed on successful migration. Copying a note now uses the current editor draft.
- Added «اقیانوس مشکی», «یشم مشکی» and «یاس مشکی» on Android and desktop. Directional Android icons follow RTL. Expanded desktop theme rendering checks.
- Android settings can export up to 32 local session event codes and build information. Reports exclude user content, account data and exception text.
- Added a shared Calendar v3 client and mocked pagination, expiry and conflict tests. Automatic Calendar synchronization is pending. Settings explain manual Keep transfer.
- Manual CI runs exercise API 26, 30, 34 and 35. Routine pull requests retain the API 34 smoke test.

## 1.12.1 — 2026-12-09

Updates now install over the previous version.

- **Android:** release APKs are signed with one fixed project key (`app/signing/`) instead of a
  new temporary CI key on every release, so each new APK installs over the old one and keeps
  its data. Moving from 1.12.0 or older needs **one last uninstall** (back up first or turn on
  cloud sync), because those builds were signed with temporary keys. Repository secrets
  (`GMTASK_KEYSTORE_*`) still override the project key. See `docs/RELEASE_SIGNING.md`.
- **Release notes:** the APK signing-certificate fingerprints (SHA-1 / SHA-256) are now printed
  correctly; they showed placeholder text before.
- Windows installers already upgrade in place (the same upgrade id since the first Windows
  release); close GMTask, including its tray icon, before running the new installer.

## 1.12.0 — 2026-12-09

«دستیار» stage 2 on Windows: offline Persian voice typing and the Explorer right-click menu
(Windows only; the phone app is unchanged).

- **«تایپ با گفتار»** (new tab in «دستیار»): put the cursor in any program, press
  **Ctrl+Alt+Space** and speak Persian; the words are typed right there, and the same shortcut
  stops. Recognition runs fully offline on the PC (sherpa-onnx, Apache-2.0).
  - Three «شنوا» models (Apache-2.0) to choose from and download once: «شنوا ریزه‌پیزه» (fast,
    33 MB), «شنوا ریزه» (balanced, recommended, 117 MB) and «شنوا کوچیک» (most accurate, 459 MB).
    Each download is checked against its SHA-256; a folder with your own model also works.
  - Words are typed while you speak, once the recogniser stops changing them (nothing is ever
    erased with Backspace); the rest follows at each pause.
  - Spoken commands: «نقطه»، «ویرگول»، «علامت سوال»، «علامت تعجب»، «دو نقطه»، «نقطه ویرگول»،
    «خط جدید»، «پرانتز باز/بسته»، «خط تیره». Spoken numbers become digits («بیست و پنج» → ۲۵).
  - If you switch to another window while speaking, typing waits until you come back. A small
    «در حال شنیدن» strip shows the level and what is being heard, without taking the focus.
  - Settings: microphone, typing while speaking or only at pauses, punctuation commands, Persian
    digits, word stability, update interval and CPU threads; «آزمایش» tries it inside GMTask.
- **Speech to text for files** in «فایل‌باز»: audio or video to «متن گفتار (TXT)», or to an SRT
  subtitle plus a time-stamped text (uses FFmpeg and the chosen model).
- **Explorer right-click menu** (installed app only; «میان‌برها و تنظیمات» → «منوی کلیک‌راست
  ویندوز»): «ارسال به فایل‌باز GMTask» on any file. Several selected files arrive together in
  «فایل‌باز» of the GMTask that is already running. Turn it off there before uninstalling, since
  the installer does not remove it.
- Opening GMTask a second time now brings the running window to the front instead of showing a
  message.

## 1.11.0 — 2026-12-08

«دستیار» on Windows: the tools of Dastyar Farsi, built into GMTask (Windows only; the phone
app is unchanged). Also ships the groundwork for Google sync (database version 9, no setup yet).

- **New section «دستیار»** (side rail, Ctrl+6) with five tabs:
  - «ابزار متن»: «اصلاح زبان متن» turns text typed in the wrong layout back
    («sghl» → «سلام», and the other way round), with the standard Persian layout or the old
    Windows one; Persian/Latin digits; QR code of any text (copy as image or save PNG).
  - «هوش‌یار متن»: fix the writing, make it formal, summarise, translate or draft a reply with
    Claude, using your own Anthropic API key (stored encrypted with Windows DPAPI, never in plain
    text). «جایگزینی در برنامه مبدأ» puts the result back where the text came from.
  - «فایل‌باز»: drop files (or click to choose) and convert in batches: images to WebP / JPG /
    PNG / ICO, three web sizes or a chosen width, images to one PDF; video to small MP4, WebM or
    GIF; audio (or a video's sound) to MP3 / WAV / M4A / FLAC; Excel (XLSX/XLSM) or CSV to CSV or
    to an offline, searchable HTML table; PDF merge, split, compress and pages to PNG; ZIP create
    and extract (archives that try to write outside their folder are refused). «ارسال به گوشی با
    QR» serves the selected files on the local Wi‑Fi for a phone to download (a random link that
    stops when you press «توقف ارسال» or close GMTask).
  - «تصویرباز»: one click turns images into web-ready WebP in several widths (never enlarged)
    or a full icon set (ICO 16–256 + PNG 512); also for the image on the clipboard.
  - «میان‌برها و تنظیمات»: change or turn off the global shortcuts, choose where results go and
    whether file names get a time stamp.
- **Global shortcuts** that work in every Windows program while GMTask runs (also from the tray):
  Ctrl+Alt+L fixes the selected text's layout in place, Ctrl+Alt+Q shows a QR of the selection,
  Ctrl+Alt+J sends the selection to «هوش‌یار متن», Ctrl+Alt+V processes the copied image and
  Ctrl+Alt+F opens the files copied in Explorer in «فایل‌باز». A shortcut another program already
  owns is reported in red instead of failing silently.
- **FFmpeg** (for video, audio and WebP) is downloaded once on request into GMTask's data folder
  («نصب FFmpeg»); everything else works without it.
- Not yet: offline Persian voice typing and the Explorer right-click menu (next release); old
  `.xls` files (save as `.xlsx`); Excel dates appear as numbers.
- **Google sync groundwork:** the database moves to version 9 (tables for linked Google items;
  existing data is kept) and Windows sign-in sessions are now stored encrypted with DPAPI. There is
  nothing to turn on yet.

## 1.10.0 — 2026-12-08

Liquid Glass themes (phone and Windows); no database change.

- **Five Liquid Glass presets** in Settings → Appearance, in their own group «شیشه مایع»:
  «آسمان» (ocean blue), «شفق» (violet), «تالاب» (teal), «مرجان» (coral) and «مه» (graphite).
  Each paints a soft mesh of four colours behind the app, and cards, the tab bar, settings
  sections and report cards become translucent glass over it, with light along the rim. The
  material follows Glisse (Apple's Liquid Glass for the web, MIT): light glass at about 60%
  white, dark glass at about 60% near-black, and menus, dialogs, sheets and text fields frosted
  to 86–92% so what is behind them cannot be read.
- **New default: «آسمان».** New installs, and anyone who never picked a preset, start on it. A
  preset you chose earlier (e.g. «یاقوت کبود») is kept.
- **Floating tab bar:** on glass presets the bottom navigation is a capsule of glass floating
  above the page instead of a full-width strip (Windows: the side rail and cards are glass).
- **Icon opacity:** on glass, unselected tab icons and secondary icons are drawn at **76%** in
  light and **70%** in dark; selected icons stay at 100% and disabled ones at 38%. Measured over
  every backdrop colour, 66% (light) and 54% (dark) is the least that keeps icons at WCAG's 3:1;
  Apple uses 75% / 65%; these values sit a step above both for small icons on colour.
- **Readability is tested:** every glass preset is checked with its surfaces composited over every
  colour of its backdrop: text keeps 4.5:1 and icons 3:1 in light and dark (`GlassPalettesTest`).
- The eight opaque presets and wallpaper colours are unchanged under «رنگ‌بندی آماده».

## 1.9.0 — 2026-10-05

Notes as text files, long notes, the full Vazirmatn font, Latin digits and calmer motion
(phone and Windows); no database change.

- **Notes → text file:** «ذخیره به‌صورت فایل متنی» saves one note (card menu and reading view;
  Windows: the save button in the editor) or every note (sort menu) as a UTF-8 `.txt` file
  wherever you choose (phone storage, Downloads, Drive; Windows: a save dialog). The text is
  kept exactly as written. Sharing still works; a very long text is offered as a file instead,
  because the share sheet cannot carry it.
- **Long notes:** a note can hold up to 400,000 characters (about 70,000 words, a 250-page
  book); the editor shows the count near the end. That ceiling keeps every note readable by the
  phone's database (it cannot read a row over 2 MB) and inside one cloud document. Sync now
  splits uploads by size as well as count, so many long notes go up together; a note over
  Firestore's 1 MB document limit (only possible with 3-byte scripts) stays on the device with a
  notice in the editor. The Firestore rule that claimed a 64 KB cap (it did not measure bytes)
  was removed; Firestore's own 1 MiB limit applies.
- **Font:** the bundled «Vazir» file only had Latin letters, so Persian text was drawn with the
  system font. The app now ships the full **Vazirmatn** family (Regular, Medium, SemiBold, Bold,
  ExtraBold; OFL, `licenses/Vazirmatn-OFL.txt`) on both apps.
- **Digits:** numbers show in English digits (123) everywhere by default — calendar, times,
  counts, reports, notifications and widgets. «ارقام فارسی» in Settings → Appearance (Windows:
  Settings → «ارقام») switches every screen to ۱۲۳. Persian digits typed by the user are still
  understood (search, quick-add, times) and kept as typed in notes and exports.
- **Motion:** one motion system on every tab: tabs fade through (Material 3's motion for
  top-level destinations), settings opens and closes on a shared Z axis, months slide on the
  right axis for right-to-left, list items fade in and glide to new places, and the bouncy
  springs are gone (counters no longer overshoot to numbers that are not true). Windows switches
  sections and moves list items the same way.

## 1.8.0 — 2026-10-05

A second round of tools for every tab (phone and Windows), on top of 1.7.0's tools and redesign.

- **Tasks:** «امروز ۲ از ۵» with a thin progress bar under the search field; web links, e-mail
  addresses and phone numbers in a task's description can be tapped (Iranian numbers with
  Persian digits too). Windows shows today's progress in the list header.
- **Calendar:** «تعطیلات سال»: every official holiday of the year with its weekday and days left
  (past ones muted, forecast years marked), year by year, tap to open the day; days are tinted
  by how many open tasks they hold. Same on Windows.
- **Notes:** a note now opens in a full-screen reading view — headings, bullets and checklists
  drawn properly, links tappable, items ticked in place, pin / share / to-tasks / edit in the
  bar; «خروجی همه یادداشت‌ها» shares every note as one text (Windows: copy all).
- **Reports:** **daily goal** (1–20 tasks, − / +): today's progress, the goal streak and how
  many days of the period met it; a **90-day** period (weekly bars). Same on Windows.
- **Design polish:** the remaining dialogs, sheets and settings cards (add/edit task, date
  picker, voice, sign-in, sync, AI settings, memory, focus banner, celebration) lose shadows,
  tinted elevation and hairline borders and use the same flat container tone as the tabs, so
  every screen follows the one-accent, pure-black design of 1.7.0.
- **Assistant:** starter suggestions follow your tasks («۲ کار عقب‌افتاده را مرور کن»,
  «برنامه ۳ کار امروز…», «فردا ۴ کار داری…»); share the whole conversation.

## 1.7.0 — 2026-10-05

Professional tools in every tab (phone and Windows); no database change.

- **Tasks:** typing «جلسه با تیم فردا ساعت ۱۰ فوری» in the add form offers «تشخیص هوشمند:
  فردا · ۱۰:۰۰ · فوری و حیاتی · کاری»; one tap fills the date, time, priority and category and
  cleans the title (on-device, nothing leaves the phone). The edit form shows the date in words
  with «امروز / فردا / پس‌فردا / هفته بعد» chips and a ⋮ menu: **focus timer** (15/25/50-minute
  Pomodoro on wall-clock time that keeps the screen on, pause/resume, «انجام شد» ticks the
  task), **duplicate** (an open copy that opens for editing) and **share** as readable text.
  Windows: copy as text, duplicate, «هفته بعد» in the date field.
- **Calendar:** «ماه | برنامه» switch: the agenda lists today and every day of the next 30
  that has a task or an official holiday, tasks open first by time, with add per day. The month
  header counts the month's tasks, done and open. Same on Windows.
- **Notes:** templates for an empty note (صورت‌جلسه، روزنوشت، ایده، فهرست خرید، برنامه هفته);
  word and character count; card menu: **turn into tasks** (each open checklist item, or the
  note itself, becomes a task on the note's day), **share**, **duplicate**. Windows: the same in
  the note editor (copy as text).
- **Reports:** «عادت‌های کاری»: on-time rate (done by the due day vs late) and the most
  productive part of the day (morning / noon / evening / night bars); share the report as text
  (Windows: copy the summary).
- **Assistant:** share a reply, or save it to the notes (titled by its first line, tagged
  «دستیار»).
- **Design:** every tab redrawn minimal. Each theme now uses one colour family (its accent, a
  muted step of it, and red only for urgent, overdue and holidays) instead of red/orange/amber/
  green/teal/violet pills; task cards are flat with one quiet line of details (time, priority
  only when high or urgent, category, repeat, reminder, tags); note cards, report figures,
  charts, the heatmap, the assistant and the calendar use the same tones; borders and shadows
  are gone; the completion check is drawn in the theme colour. **Dark mode is always pure black**
  (easier on the eyes and OLED batteries) and the «مشکی خالص» setting was removed, on the phone
  and on Windows. The per-note colour picker was removed (stored colours are kept for sync).
- **CI:** artifact uploads no longer fail a build when the account's artifact storage is full
  (they keep 3 days).

## 1.6.0 — 2026-10-02

- **Tasks:** one filter row instead of three — status and sort open small menus (all four sort
  orders: default, category, time, priority), followed by only the categories your tasks use
  and your tags. **Subtasks:** «افزودن زیرکار» in the add and edit forms adds `- [ ]` lines to
  the description; the card shows «زیرکارها ۲ از ۵» and unfolds them to tick in place.
- **Calendar:** months without holidays show the next official holiday with its distance;
  tap it to open that day. Windows shows it under the month title.
- **Reports:** the category breakdown follows the chosen 7/30-day period.
- **Windows:** «انتقال عقب‌افتاده‌ها به امروز» (with undo) in Today and Overdue; subtask
  progress on task rows and «افزودن زیرکار» in the editor.

## 1.5.0 — 2026-09-30

Every tab reworked for daily use, plus a product QA pass of both apps (`docs/QA_AUDIT_1.5.md`).

- **Tasks:** the list is grouped by day — overdue, today, tomorrow, next 7 days, later, done in
  the past — with counts; «انتقال همه به امروز» moves every overdue task in one tap, and selected
  tasks can be moved to today, tomorrow or next week (all with undo). Overdue tasks are never
  pushed off the first page. Removed: the demo task-manager screen, "minimal mode", the
  duplicate bottom selection bar, the menu, and the red bin on every card (swipe or select to
  delete).
- **Notes:** pin notes to the top; sort by last edit, note date or title; checklists inside
  notes (`- [ ]` lines, a button in the editor) ticked straight from the card; delete with
  undo; one menu per card instead of separate icons; simpler header. Same on Windows. **Owner
  action:** re-publish `firestore.rules` (a new `isPinned` note field).
- **Calendar:** swipe the month left/right; long-press a day to add a task on it; the holiday
  list only appears in months that have holidays; the voice button moved out (voice input lives
  in the assistant).
- **Reports:** 7- or 30-day period; done of planned, completion rate with the change against
  the previous period, streak of active days, overdue count and the busiest weekday; one
  title instead of two. Windows shows the same figures and now lists custom categories too.
- **Assistant:** the keyboard's send key sends.

- **Assistant:** replies are formatted (headings, lists, bold, code) instead of showing raw
  Markdown; the greeting always reflects today's tasks; cleaner bubbles; Persian digits.
- **Undo everywhere:** deleting a task from the phone's calendar, or a task or note on Windows,
  can be undone.
- **Calendar (phone):** no floating button over the task list; adding from the day header uses
  the selected day. Forecast holidays say so on both apps; Windows shows holiday names in cells.
- **Reports (phone):** the weekly chart shows planned and done tasks per day with a legend.
- **Notes:** tag filter on Windows; consistent tag rules on both apps; untitled notes no longer
  repeat the date.
- **Details:** Persian digits in dates and summaries; a neutral cloud icon when sync is not set
  up; tags on Windows task rows; settings top bar matches the page.

## 1.4.0 — 2026-09-30

- **Assistant tab:** every AI feature now lives here, as one minimal chat with the secretary:
  conversation, a «ساخت وظیفه» mode that turns a sentence into a task, voice input and today's
  summary with suggested starters. The model, memory and provider settings are in the header.
  The extra tabs (advisor, time blocks, dictation, image planner, voice chat) were removed.
- **Tasks tab:** no AI widgets any more (smart input bar, daily pulse, voice button); the
  productivity heatmap moved to the weekly report.
- **Tags:** tasks have tags (`#پروژه`), set in the add and edit forms with suggestions; the
  task list and the notes screen filter by tag, and search finds tags. Tags sync between
  Android and Windows, and go into backups. **Owner action:** re-publish `firestore.rules`
  (a new `tags` field is allowed).
- **Calendar:** a two-way Jalali ⇄ Gregorian converter (weekday, holiday, days from today,
  "show in calendar"); every day shows its Gregorian date and its open-task count; the month
  title shows the Gregorian months it spans. Official holidays were checked against the
  published calendars: four 1405 dates corrected (Imam Sadegh 25 Farvardin, Imam Reza 22 Mordad,
  Imam Hassan Askari 30 Mordad, the Prophet's birthday 8 Shahrivar), 1406 rebuilt from the
  published calendar, 1407–1408 forecast and marked as such; days with two occasions show both;
  30 Esfand of leap years is no longer shown as a holiday.
- **Windows:** tags (editor, sidebar filter, search), the date converter and Gregorian dates on
  the calendar.

## 1.3.0 — 2026-09-30

Quality release after a full product QA pass of both apps (`docs/QA_AUDIT_1.3.md`).

- **Privacy:** signing in to a different account on the same phone or PC no longer mixes the
  previous account's tasks into it; that account's local copy is removed (its cloud copy stays).
- **Windows:** backup and restore in the same file format as the phone; tasks and custom
  categories created on the phone are listed and editable; the editor no longer undoes a tick or a
  synced change made while it was open; deleting from the calendar works; a sign-out warning shows
  unsynced changes; clear Persian messages for every Firebase setup problem; a revoked login
  returns to the sign-in form; only one copy of the app runs at a time.
- **Docs:** step-by-step Firebase setup for the current console (`docs/FIREBASE_SETUP.md`) and a
  guide for the permanent Android signing key (`docs/RELEASE_SIGNING.md`).

## 1.2.0 — 2026-09-30

- **Windows app** (`.msi` / `.exe` installer and a portable `.zip`): tasks with smart lists
  (today, upcoming, overdue, all, done), categories, search, recurring tasks and reminders;
  Jalali calendar with holidays; notes; weekly reports; the same eight themes in light and
  dark. Designed for desktop: a navigation rail, three-pane task view with an inline editor,
  hover actions, a menu bar, tray notifications and keyboard shortcuts (Ctrl+N, Ctrl+F, Ctrl+S,
  F5, Ctrl+1…5).
- **Sync between phone and Windows**: sign in with the same e-mail account on both and press
  «همگام‌سازی»; tasks, notes and deletions merge both ways using the same rules as the Android
  app. Setup guide: `docs/FIREBASE_SETUP.md`.
- Android: no behaviour change (shared code made platform-neutral).

## 1.1.0 — 2026-09-30

- Eight professional colour themes, each with light and dark versions, plus wallpaper colours on
  Android 12+; display mode system/light/dark; pure black for OLED screens. Pick them in
  Settings → پوسته و رنگ‌بندی with live previews.
- Better readability: unchecked checkboxes and field borders, white text on accents and error
  text now meet contrast standards (the old light theme drew some borders at 1.5:1).
- Mobile layout: no empty band above screen headers, a tidy task header (layout options moved
  to a ⋮ menu), lists no longer hidden behind the add buttons, Persian digits in all counters.

## 1.0.1 — 2026-09-30

Maintenance release: broader device testing and translation groundwork; no data or
behaviour changes.

- Device tests for reminders (scheduling and notification worker), the home-screen widget and
  the app lock now run on an Android emulator in CI; time-zone, clock and boot rescheduling
  of reminders too (26 instrumented tests).
- About 610 on-screen texts, labels, accessibility descriptions and task/settings messages
  moved from code to `strings.xml` (groundwork for translations).
- The voice-chat intro is one sentence instead of two pieces joined in code.

## 1.0.0 — 2026-09-29

First stable release. Everything below is verified by automated tests (JVM, Firestore emulator
and, since this release, an Android emulator in CI); details in `docs/`.

### Critical fix
- **The app no longer crashes on launch.** The task-manager ViewModel could not be created by
  Android's default factory (a Kotlin default constructor parameter hid the `(Application)`
  constructor). In 0.0.1 this crashed the app when the task-manager screen was opened; since the
  0.0.2 navigation rework created it at start-up, 0.0.2 crashed on every launch. Found by the new
  emulator test run; guarded by `ViewModelFactoryTest` and `AppSmokeTest`.

### Data safety
- Editing a task no longer replaces its sync identity (edits used to reappear as duplicates after
  cloud sync and leave the old reminder behind).
- Task lists order priorities by importance (HIGH used to sort below LOW).
- Backups include notes (format v4; older backups still import and never wipe local notes).
- Every database migration (v3 → v6) is tested on real SQLite and against Room's own schema.
- Deterministic cloud-sync convergence when two devices save at the same instant.

### Security & privacy
- Firestore rules restrict every document to the fields and types the app writes; no writes to
  the account root; rules tested in the Firestore emulator on every change.
- AI endpoints must use HTTPS; API keys stay encrypted on the device and out of backups.
- No task titles, notes, e-mails, uids or keys in logs.

### Honest features
- Removed the Google sign-in button that could never work (needs server configuration).
- The "Live" voice tab became a real voice chat: speech recognition → your AI provider → spoken
  reply when a Persian voice is installed.
- AI model ids verified against the providers' current documentation; retired ids saved by
  older versions are upgraded automatically.

### Everyday use
- Deadline chips ("25 minutes left", "overdue") update live.
- Swipe-to-delete can be cancelled safely; TalkBack users get complete/delete actions.
- Time input accepts Persian digits and rejects invalid times; recurrence end dates are checked.
- "Auto-schedule today" no longer double-books times.
- Persian digits across counters, reports, widget, notifications and chips.
- Picked photos are downsampled; oversized backup files are refused instead of crashing the app.

### Known limitations
- Google sign-in is not available yet (needs the Firebase web client id).
- Most in-app text still lives in code rather than `strings.xml`; an English translation is not
  offered yet.
- Release APKs are signed with the debug key until the signing secrets are added to the
  repository; installing over a differently signed version requires uninstalling it first.
