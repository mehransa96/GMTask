# Google integration decision and delivery status

## Evidence

Inspected Google's published discovery documents in [google-api-python-client](https://github.com/googleapis/google-api-python-client/tree/main/googleapiclient/discovery_cache/documents) on 2026-12-13. Calendar v3 revision 20261030 defines paginated event deltas, 410 expiry and event writes. Tasks v1 revision 20261201 defines list, insert, patch, delete, move and updatedMin. Keep v1 revision 20250318 describes enterprise use and lists create, delete, get and list for notes. It exposes no update method. The official guides became accessible on 2026-12-13. No live user account was used.

- [Google Tasks limits](https://developers.google.com/workspace/tasks/limits) specify a courtesy quota of 50,000 queries per day. [List requests](https://developers.google.com/workspace/tasks/reference/rest/v1/tasks/list) must include completed, hidden and deleted items for reconciliation.
- [Calendar limits](https://developers.google.com/workspace/calendar/api/guides/quota) list 10,000 REST requests per minute per project and 600 per minute per user per project. Keep the project on the free Standard Tier. Do not opt into Scaled Tier. Quotas are shared across devices, so verify effective limits in the owner console and throttle requests. The MCP quota is separate from REST.
- [Calendar incremental synchronization](https://developers.google.com/workspace/calendar/api/guides/sync) requires a consistent query across pages. A 410 invalidates the remote cursor. Preserve local data and re-fetch a full snapshot.
- [Google Keep](https://developers.google.com/workspace/keep/api) is an enterprise API. The official API does not provide the consumer note editing flow needed for two-way sync.
- [OAuth verification](https://developers.google.com/identity/protocols/oauth2/production-readiness/sensitive-scope-verification) can require consent review for sensitive scopes. Confirm classification and production eligibility with the actual OAuth project before rollout.

## Choice

Use opt-in direct REST from each client. Webhook channels need a public HTTPS receiver and renewals. A hosted broker also creates a credential and operating burden. File export is suitable for Keep but cannot reconcile changes automatically. Do not request Keep scopes or emulate a consumer login. Share text on Android or copy to Keep on desktop. Edits do not propagate.

For Tasks request tasks access only on connection. For Calendar use calendar.events.owned and request calendar.calendarlist.readonly only for the picker. Use Android platform account authorization and Windows system browser authorization with PKCE and a loopback callback. Store refresh material behind Android Keystore or Windows DPAPI. Partition cursors and links by stable account subject, service and remote collection. Keep guest changes local unless the user selects them for upload.

## Implementation boundary

GoogleCalendarApi implements a blocking REST client shared by Android and desktop. It handles pagination, cancelled records, expired cursors, insert and conditional patch/delete. It returns raw event fields so all-day exclusive ends, time zones and recurrence exceptions survive. GoogleTasksApi and field merge helpers predate this change. No background worker or account UI currently invokes the Calendar client.

LinkedTaskSync handles an existing Tasks link. A single 412 triggers a new GET and a fresh three-way merge. Same-field conflicts, oversized writes and remote tombstones are returned for review. It never retries an ambiguous transport failure. The caller must use an account-bound API, authenticated subject and matching link. TaskSyncCommit checks the original link and complete task row inside Room or desktop SQLite before applying the new snapshot. On a stale result discard it and re-read both sides. The storage methods do not schedule reminders or refresh views.

Still required: account selection and validation, link creation for new or imported tasks, a queue, user-facing resolution, reminder rescheduling and a worker invoking these operations. Stage remote changes off the UI thread. Commit changes, link metadata and the final cursor atomically. Never delete local rows on 410. For Tasks use an overlapping updatedMin window with showDeleted and showHidden, deduplicating by id and etag. Keep time-of-day local because Tasks due is date-only. Resolve 412 with a fresh read and three-way field merge, preserving conflicting edits for user choice. Do not replay uncertain inserts without identity reconciliation. Use unique WorkManager work and a desktop single-flight job with jittered backoff on throttling and 5xx. On 401 pause for reconnection. Disconnect must cancel jobs, remove credentials and leave local data intact.

## Owner checks

Follow GOOGLE_SYNC_SETUP.md for domain ownership and OAuth clients. Confirm current API quotas and consent scopes, verify the signing fingerprint, register testers and test revocation. Review privacy disclosures, demo video and consent verification before external rollout. Do not enable automatic sync until multi-account, crash recovery, offline edits and real-device tests pass.
