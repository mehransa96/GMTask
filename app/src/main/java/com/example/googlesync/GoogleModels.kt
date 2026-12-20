package com.example.googlesync

/** A Google Tasks task list (`tasks/v1` TaskList resource), reduced to what sync needs. */
data class GoogleTaskList(
    val id: String,
    val title: String,
    /** Last modification time of the list or any task in it (epoch millis). */
    val updatedAt: Long,
    val etag: String = ""
)

/**
 * A Google Tasks task (`tasks/v1` Task resource), reduced to what sync needs.
 *
 * Google Tasks keeps only the *date* of [dueDate] (the time part is always midnight UTC and is
 * ignored), has no recurrence and no custom fields; GMTask keeps the time, recurrence, priority
 * and tags on its own side.
 */
data class GoogleTask(
    val id: String,
    val title: String,
    val notes: String = "",
    /** ISO date `yyyy-MM-dd`, or null for a task without a date. */
    val dueDate: String? = null,
    val completed: Boolean = false,
    /** When the task was completed (epoch millis), if it is. */
    val completedAt: Long? = null,
    /** Last modification time (epoch millis). */
    val updatedAt: Long = 0L,
    val etag: String = "",
    /** True for a task deleted in Google (listed only with `showDeleted=true`). */
    val deleted: Boolean = false,
    /** True for a completed task the user cleared from the list. */
    val hidden: Boolean = false,
    /** Parent task id for a subtask. */
    val parent: String? = null
)

/** OAuth scopes GMTask asks for, one feature at a time (incremental authorization). */
object GoogleScopes {
    const val OPENID = "openid"
    const val EMAIL = "email"
    const val TASKS = "https://www.googleapis.com/auth/tasks"
    /** Events on calendars the user owns, including the primary calendar. */
    const val CALENDAR_EVENTS_OWNED = "https://www.googleapis.com/auth/calendar.events.owned"
    /** The list of the user's calendars, so they can choose which ones to sync. */
    const val CALENDAR_LIST_READONLY = "https://www.googleapis.com/auth/calendar.calendarlist.readonly"

    val forTasks = listOf(OPENID, EMAIL, TASKS)
    fun allows(scopes: Collection<String>, calendar: Boolean) =
        TASKS in scopes && (!calendar || CALENDAR_EVENTS_OWNED in scopes)
    fun sync(calendar: Boolean) = if (calendar) forTasks + CALENDAR_EVENTS_OWNED else forTasks
    val forCalendar = listOf(OPENID, EMAIL, CALENDAR_EVENTS_OWNED, CALENDAR_LIST_READONLY)
}
