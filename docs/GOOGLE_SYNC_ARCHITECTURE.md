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

GoogleCalendarApi implements a blocking REST client shared by Android and desktop. It handles pagination, cancelled records, expired cursors, insert and conditional patch/delete. It returns raw event fields so all-day exclusive ends, time zones and recurrence exceptions survive. GoogleTasksApi and field merge helpers predate this change. The Android worker and Windows timer use a separate complete rolling window, expanding instances on Google with singleEvents. A complete page sequence replaces the account-specific snapshot in google_sync_state with a compare-and-set guard. It is excluded from task backups and Firebase. The range is 30 days back through 180 days ahead in the device zone, capped at 3000 entries and 850000 encoded bytes. A failed read leaves the previous snapshot intact. New all-day or one-hour events use stable UUID-derived IDs for replay. A linked edit patches only summary with If-Match and is restricted to owned, ordinary, non-recurring events without guests. No implicit deletes or uploads of guest tasks. Conflicts retain the draft. Disconnect hides the cache. The default Tasks round runs before Calendar, so a Tasks failure defers Calendar too. Verify against a consenting account before production.

LinkedTaskSync handles an existing Tasks link. A single 412 triggers a new GET and a fresh three-way merge. Same-field conflicts, oversized writes and remote tombstones are returned for review. It never retries an ambiguous transport failure. The caller must use an account-bound API, authenticated subject and matching link. TaskSyncCommit checks the original link and complete task row inside Room or desktop SQLite before applying the new snapshot. On a stale result discard it and re-read both sides. The storage methods do not schedule reminders or refresh views.

### Google Tasks trial

The account card connects independently of Firebase. Android uses Google Play services
AuthorizationClient and a unique, network-constrained WorkManager job. Windows uses the system
browser, PKCE and state on a loopback-only listener. DPAPI protects the offline token in local
SQLite. The Windows scheduler runs at startup and every 30 minutes while GMTask is running.

A round verifies the account subject, then enumerates the default list. Existing linked tasks
are reconciled field by field. The round imports visible tasks with deterministic IDs scoped
to the account. Unlinked local tasks, deletions, recurrence and alarms are excluded. It retains
links on disconnect so reconnecting the same account can resume without duplicating rows. A
remote or local edit that fails safe reconciliation stays intact and is counted for review.
The current UI does not resolve field conflicts. All requests use Google APIs directly.

The app does not yet synchronize Calendar events. Personal Keep accounts can use the existing
sharing or copy flow. Supporting Google Tasks outside the default list, choosing conflicts
in the UI, and testing consent and offline scheduling on registered devices remain open.

## Owner checks

Follow GOOGLE_SYNC_SETUP.md for domain ownership and OAuth clients. Confirm current API quotas and consent scopes, verify the signing fingerprint, register testers and test revocation. Review privacy disclosures, demo video and consent verification before external rollout. Keep the OAuth consent audience in Testing until account switching, offline edits and real-device tests pass.
