package com.example.googlesync

import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

/**
 * The Google Tasks REST API (`tasks/v1`), the calls Google sync needs. Blocking; call it off the
 * main thread. [accessToken] returns a currently valid OAuth access token.
 *
 * Google Tasks has no sync token: changes are read with `updatedMin` plus `showDeleted` and
 * `showHidden`, so deletions and cleared completed tasks are seen too. Only the fields sync uses
 * are requested (`fields=`), which keeps answers small.
 */
class GoogleTasksApi(
    private val http: GoogleHttp,
    private val accessToken: () -> String,
    private val baseUrl: String = "https://tasks.googleapis.com/tasks/v1"
) {
    fun listTaskLists(): List<GoogleTaskList> = paged { pageToken ->
        get("$baseUrl/users/@me/lists?maxResults=100&fields=${enc(LIST_PAGE_FIELDS)}${pageParam(pageToken)}")
    }.map(::parseList)

    fun insertTaskList(title: String): GoogleTaskList =
        parseList(JSONObject(call("POST", "$baseUrl/users/@me/lists", JSONObject().put("title", title).toString())))

    /**
     * Tasks of [listId] changed at or after [updatedMinMillis] (all tasks when null), including
     * deleted, hidden and completed ones.
     */
    fun listTasks(listId: String, updatedMinMillis: Long? = null): List<GoogleTask> = paged { pageToken ->
        val since = updatedMinMillis?.let { "&updatedMin=${enc(GoogleDates.formatRfc3339(it))}" }.orEmpty()
        get(
            "$baseUrl/lists/${enc(listId)}/tasks?maxResults=100&showDeleted=true&showHidden=true&showCompleted=true" +
                "&fields=${enc(TASK_PAGE_FIELDS)}$since${pageParam(pageToken)}"
        )
    }.map(::parseTask)

    fun getTask(listId: String, taskId: String): GoogleTask {
        val url = "$baseUrl/lists/${enc(listId)}/tasks/${enc(taskId)}"
        return parseTask(get("$url?fields=${enc(TASK_FIELDS)}"))
    }

    fun insertTask(listId: String, task: GoogleTask): GoogleTask =
        parseTask(JSONObject(call("POST", "$baseUrl/lists/${enc(listId)}/tasks", taskBody(task).toString())))

    /**
     * Updates the shared fields of a task. With [etag], Google rejects the change with 412 if the
     * task was modified since it was read ([GoogleApiException.isConflict]).
     */
    fun patchTask(listId: String, task: GoogleTask, etag: String? = null): GoogleTask {
        val headers = if (etag.isNullOrBlank()) emptyMap() else mapOf("If-Match" to etag)
        val url = "$baseUrl/lists/${enc(listId)}/tasks/${enc(task.id)}"
        return parseTask(JSONObject(call("PATCH", url, taskBody(task).toString(), headers)))
    }

    /** Deletes a task; one that is already gone counts as deleted. */
    fun deleteTask(listId: String, taskId: String) {
        try {
            call("DELETE", "$baseUrl/lists/${enc(listId)}/tasks/${enc(taskId)}")
        } catch (e: GoogleApiException) {
            if (e.status != 404 && e.status != 410) throw e
        }
    }

    // ---------------------------------------------------------------------------------------------

    private fun get(url: String): JSONObject = JSONObject(call("GET", url))

    private fun call(method: String, url: String, body: String? = null, headers: Map<String, String> = emptyMap()): String {
        val response = http.send(method, url, accessToken(), body, headers)
        if (response.status !in 200..299) throw GoogleApiException.from(response)
        return response.body
    }

    private fun paged(fetch: (String?) -> JSONObject): List<JSONObject> {
        val items = mutableListOf<JSONObject>()
        var token: String? = null
        val seen = mutableSetOf<String>()
        do {
            val page = fetch(token)
            if (page.has("items")) page.getJSONArray("items").let { arr -> for (i in 0 until arr.length()) items += arr.getJSONObject(i) }
            token = page.nextPage()
            if (token != null && (!seen.add(token) || seen.size >= MAX_PAGES)) {
                throw IOException("Incomplete Tasks pagination")
            }
        } while (token != null)
        return items
    }

    private fun pageParam(token: String?) = token?.let { "&pageToken=${enc(it)}" }.orEmpty()

    companion object {
        /** Safety stop for a runaway pagination loop (100 pages × 100 items). */
        private const val MAX_PAGES = 100
        /** Google's limits: title 1024 characters, notes 8192. */
        const val MAX_TITLE = 1024
        const val MAX_NOTES = 8192

        private const val TASK_FIELDS = "id,etag,title,notes,status,due,completed,updated,deleted,hidden,parent"
        private const val TASK_PAGE_FIELDS = "nextPageToken,items($TASK_FIELDS)"
        private const val LIST_PAGE_FIELDS = "nextPageToken,items(id,etag,title,updated)"

        private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

        fun taskBody(task: GoogleTask): JSONObject = JSONObject()
            .put("title", task.title.take(MAX_TITLE))
            .put("notes", task.notes.take(MAX_NOTES))
            .put("status", if (task.completed) "completed" else "needsAction")
            .put("due", task.dueDate?.let(GoogleDates::taskDueValue) ?: JSONObject.NULL)
            .apply { if (!task.completed) put("completed", JSONObject.NULL) }

        fun parseTask(o: JSONObject): GoogleTask = GoogleTask(
            id = o.getString("id"),
            title = o.optString("title"),
            notes = o.optString("notes"),
            dueDate = GoogleDates.parseIsoDate(o.optString("due"))?.toString(),
            completed = o.optString("status") == "completed",
            completedAt = GoogleDates.parseRfc3339(o.optString("completed")).takeIf { it > 0 },
            updatedAt = GoogleDates.parseRfc3339(o.optString("updated")),
            etag = o.optString("etag"),
            deleted = o.optBoolean("deleted"),
            hidden = o.optBoolean("hidden"),
            parent = o.optString("parent").takeIf { it.isNotBlank() }
        )

        fun parseList(o: JSONObject): GoogleTaskList = GoogleTaskList(
            id = o.getString("id"),
            title = o.optString("title"),
            updatedAt = GoogleDates.parseRfc3339(o.optString("updated")),
            etag = o.optString("etag")
        )
    }
}
