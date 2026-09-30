# Product QA audit — Android 1.2.0 and Windows 1.2.0

Scope: every Windows app screen and flow (tasks, calendar, notes, reports, settings, sync,
backup, packaging), plus the parts of the Android app that sync with it. Earlier audits of the
Android app are in `ENGINEERING_AUDIT.md`. Each finding below was reproduced from the code path and
fixed in 1.3.0 with a regression test, except where marked.

| # | Severity | Platform | Finding | Fix | Test |
|---|---|---|---|---|---|
| 1 | High (privacy) | Both | After signing out **without** wiping and signing in with **another** account, the previous account's rows stayed local. Their pending changes, and any later edit of them, were uploaded into the new account's cloud space. | Shared `AccountSwitch` rule. On a switch, the previous account's local copy is removed (its cloud copy is untouched) and the new account starts from a full download. Android does this under the sync lock, together with rebinding the account. Both apps say so before it happens. | `AccountSwitchTest`, `switchingAccountsNeverUploadsThePreviousAccountsData` |
| 2 | High (data) | Windows | The task editor saved the snapshot taken when it opened. Ticking the task done in the list, or a sync that brought a newer edit, was silently undone by pressing Save. | The editor applies only its own fields to the row as stored at save time (`saveEdits`). A task deleted meanwhile is restored. Notes work the same way. | `editorChangesApplyToTheCurrentRowNotTheSnapshot`, `editingATaskDeletedMeanwhileRestoresItWithoutItsTombstone` |
| 3 | High (bug) | Windows | Deleting a task from the calendar's editor dereferenced `editing!!` in a background write after the UI had already cleared it. The write crashed and the task was not deleted. | The task is captured before the write. | code review; covered by the repository delete tests |
| 4 | Medium | Windows | The token service's error shape (`message: INVALID_REFRESH_TOKEN`, `status: INVALID_ARGUMENT`) was read as `INVALID_ARGUMENT`, and API-key problems as a generic code, so users saw "error (INVALID_ARGUMENT)". | `FirebaseErrors.code` reads the precise code from the message, then from the ErrorInfo reason, then from the status. Persian guidance was added for every setup mistake. | `errorCodesAreReadFromEveryFirebaseErrorShape` |
| 5 | Medium | Windows | A revoked session (password changed elsewhere, account disabled) failed every round and never returned to the sign-in form. | Session-ending codes sign out while keeping local data. | `revokedSessionSignsOutButKeepsLocalData` |
| 6 | Medium | Windows | Sign-out gave no warning about changes not yet uploaded (Android did). | A confirmation dialog shows the unsynced count and offers "sync first". | `unsyncedChangesAreCountedForTheSignOutWarning` |
| 7 | Medium | Windows | Custom categories created on the phone were missing from the sidebar and the editor, so their tasks could not be filtered by category. | Built-in categories are followed by every other category in use, with the task's own colour. | `customCategoriesFromThePhoneAreListedAfterTheBuiltInOnes` |
| 8 | Medium (gap) | Windows | No backup or restore. | Export and import in the Android backup format (merge or replace, series re-linked, tombstones for replaced items), with a confirmation before replacing. | `backupRoundTripsInTheAndroidFormatAndMergesBySyncId`, `replacingFromBackupDeletesTheRestWithTombstones`, `invalidBackupIsRejectedWithAPersianMessage` |
| 9 | Medium | Windows | Two copies of the app could run on the same database, show diverging data, and sync over each other. | OS file lock in the data folder. A second launch shows a message and exits. | `onlyOneRunningCopyPerDataFolder` |
| 10 | Low (privacy) | Windows | The password stayed in the form state after a successful sign-in. | Cleared on success. | code review |
| 11 | High (release) | Android | Without the `GMTASK_KEYSTORE_*` secrets, every release is signed with a different temporary CI key, so an update cannot be installed over the previous version. | **Owner action** (secrets cannot be set from CI). Step-by-step guide in `RELEASE_SIGNING.md`. The release notes already state which key signed the APK. | — |
| 12 | Medium (release) | Both | v1.2.0 was built without `GOOGLE_SERVICES_JSON`, so its APK has no cloud sync. | **Owner action**: `FIREBASE_SETUP.md`, rewritten step by step for the current console. | — |

Checked and found correct: sync protocol parity (shared `SyncMapper` / `SyncConflictResolver`,
server-time cursor with overlap, merge writes with the `REQUEST_TIME` transform accepted by the
rules on the real emulators), recurrence on both platforms (shared `RecurringTaskHelper`),
tombstones for every deletion path, bounded backup reads, no secrets in logs or in error messages.

Known limitations (documented, not defects): the Windows app has no AI assistant, voice input or
heatmap; Windows reminders fire only while the app runs (tray); installers are not Authenticode-signed.
