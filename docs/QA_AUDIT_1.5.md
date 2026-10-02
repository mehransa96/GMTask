# Product QA audit — Android 1.4.0 and Windows 1.4.0

Method: every screen of both apps was checked in the screenshots produced by CI (Android
emulator `UiScreenshotTest`, light/dark and all presets; Windows `DesktopScreenshotTest`), then
each flow was traced through the code (tasks, calendar, notes, assistant, reports, settings,
sync). Every finding below was fixed in 1.5.0; the test column names the regression test.

| # | Severity | Platform | Finding | Fix | Test |
|---|---|---|---|---|---|
| 1 | High (UX) | Android | Assistant replies showed raw Markdown (`**…**`, `#`, `*`), which is what AI providers return; long answers were hard to read. Copying copied the asterisks too. | Replies are rendered: headings, bullet and numbered lists, bold, italic, `code`. Copy gives plain text. | `ChatMarkdownTest` |
| 2 | High (bug) | Android | The assistant's greeting was stored as the first chat message once and never updated. It kept the date and counts of the day the chat was first opened; the screenshot showed "no plan today" while 4 tasks were due. | Live greeting built from today's tasks, never stored; old stored greetings are removed. | `SecretaryGreetingTest`, `AppSmokeTest.assistantIsASingleChatWithTaskMode` |
| 3 | High (data) | Android | Deleting a task from the calendar was immediate with no undo (the task list had undo). | Same «بازگردانی» snackbar as the task list. | code path shared with the task list |
| 4 | High (data) | Windows | Deleting tasks (list, calendar, editor) and notes had no undo. | Snackbar with «بازگردانی»; restored rows keep their sync ids and their deletion tombstones are cancelled. | `undoingADeletionRestoresTheRowsAndCancelsTheirTombstones` |
| 5 | Medium | Android | On the calendar the "new task" button floated over the task list (covering the delete buttons) and created the task for today instead of the selected day; the day header already had an add button. | Floating button removed; the day header's + adds on the selected day. | `AppSmokeTest.calendarConvertsDatesBothWays` |
| 6 | Medium | Android | Latin digits inside Persian text: task list date ("8 مهر 1405"), add-task sheet, note cards, assistant replies, daily summary, chat times. | `formatDetailed` returns Persian digits; note dates, the summary and replies are shown with Persian digits (not inside `code`). | `SecretaryGreetingTest`, `ChatMarkdownTest` |
| 7 | Medium | Android | The build without cloud (or a signed-out user) showed a red "sync error" cloud on the task list at all times. | Neutral grey cloud that opens settings; red only for a real sync failure. | code review |
| 8 | Medium | Android | Weekly chart: empty tracks were invisible and only completed tasks were drawn, so a day with 4 open tasks looked like an empty day. | Each day shows planned (light) and done (solid) with a legend; today is highlighted; empty days show "–". | screenshot |
| 9 | Medium | Windows | Notes had no tag filter (Android does), and tags were split only on commas. | Tag chips with counts above the notes; tags parsed and saved with the shared `Tags` rules. | `TagsTest` (shared) |
| 10 | Medium | Both | Holidays of forecast years (1407–1408) did not show that they are a forecast. | The note appears under the holiday on the selected day (Android) and in the day panel (Windows). | `PersianHolidaysTest` |
| 11 | Low | Windows | Task rows did not show tags; calendar cells showed a holiday only as a red tint. | Tags on task rows; the holiday's name in the cell. | screenshot |
| 12 | Low | Android | An untitled note showed its date as the title and again as a badge. Note tags were split only on commas, so «سفر، ایده» was one tag and did not match the filter. | Untitled notes show a muted «بدون عنوان»; tags use the shared rules and are saved normalised. | `TagsTest` |
| 13 | Low | Android | Settings: the top bar was white above a grey page. | Top bar uses the page colour. | screenshot |
| 14 | Low | Android | Assistant bubbles repeated "دستیار هوشمند GMTask" with a divider in every reply. | Removed; the avatar identifies the assistant, copy sits next to the time. | screenshot |

## Second round: per-tab review

| # | Severity | Platform | Finding | Fix | Test |
|---|---|---|---|---|---|
| 15 | High (UX) | Android | Overdue tasks were mixed into "other tasks" in priority order, and paging could hide a low-priority overdue task behind tasks due next month. | Day sections (overdue → past done); paging follows section order; one-tap "move all to today" with undo. | `TaskListStateBuilderTest` (3 new), `FeatureFlowTest.overdueTasksMoveToTodayAndCanBePutBack` |
| 16 | Medium (clutter) | Android | Three parallel task screens (list, "minimal mode", a demo task manager) and two selection bars with the same buttons. | One list; selection actions only in the top bar. | `AppSmokeTest` |
| 17 | Medium (gap) | Both | Notes could not be pinned or sorted; checklists had to be edited as text. | Pin (Room v8, sync, backup, rules), three sort orders, tappable checklists. | `NoteListTest`, `NoteChecklistTest`, `MigrationChainTest`, rules suite, `notesKeepTheirPinAndAnOldDatabaseGainsTheColumn`, `FeatureFlowTest` |
| 18 | Medium (data) | Android | Deleting a note asked for confirmation but could not be undone. | No dialog; undo restores the note and cancels its tombstone. | code path shared with tasks |
| 19 | Medium | Both | The report covered only the last 7 days, with a generic advice text; a second title repeated the first. | 7/30 days, rate change, streak, busiest weekday, overdue; facts instead of advice. | `PeriodReportTest`, `DesktopLogicTest`, `FeatureFlowTest` |
| 20 | Medium (bug) | Windows | The report's category breakdown listed only the built-in categories; tasks in custom categories were missing. | All categories in use. | screenshot |
| 21 | Low | Android | Calendar: an empty "no holidays this month" card took space every month; changing month needed the arrows; adding a task needed two taps. | Card only when there are holidays; swipe; long-press a day. | `FeatureFlowTest.longPressingACalendarDayAddsATaskOnThatDay` |
| 22 | Low | Android | 190 string resources were left over from removed screens. | Removed; every referenced string checked to exist. | script in the PR |

Checked and found correct: task create/edit/complete/undo, recurring series, tag filters on the
phone, date converter, holiday data, backup/restore, account switch isolation, reminders
scheduling, both apps' themes in light and dark.

Owner actions still open (not code): the `GMTASK_KEYSTORE_*` secrets for a stable signing key,
and `GOOGLE_SERVICES_JSON` plus the published `firestore.rules` for cloud sync.
