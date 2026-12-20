package com.example.desktop.data

import com.example.data.GoogleLink
import com.example.desktop.sync.GOOGLE_TASK_SESSION
import com.example.googlesync.TaskSyncCommit
import com.example.data.NoteEntity
import com.example.data.SyncTombstone
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Types

/**
 * SQLite storage for the desktop app: the same rows the Android app keeps in Room (tasks, notes,
 * sync tombstones) plus a small key/value table for settings and sync cursors. All access goes
 * through one connection, serialised by [lock]; callers run it off the UI thread.
 */
class DesktopStore(dbFile: File) : AutoCloseable {
    private val connection: Connection
    private val lock = Any()

    init {
        dbFile.parentFile?.mkdirs()
        connection = DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}")
        connection.createStatement().use { st ->
            st.execute("PRAGMA journal_mode=WAL")
            st.execute("PRAGMA foreign_keys=ON")
            SCHEMA.forEach { st.execute(it) }
            // Databases created by 1.2/1.3 predate task tags (additive upgrade, like Room v7).
            fun columns(table: String) = st.executeQuery("PRAGMA table_info($table)").use { rs -> generateSequence { if (rs.next()) rs.getString("name") else null }.toList() }
            if ("tags" !in columns("tasks")) st.execute("ALTER TABLE tasks ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
            // 1.4 and older have no pinned notes (like Room v8).
            if ("isPinned" !in columns("notes")) st.execute("ALTER TABLE notes ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
        }
    }

    fun <T> transaction(block: DesktopStore.() -> T): T = synchronized(lock) {
        connection.autoCommit = false
        try {
            block().also { connection.commit() }
        } catch (e: Throwable) {
            connection.rollback()
            throw e
        } finally {
            connection.autoCommit = true
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Tasks
    // ---------------------------------------------------------------------------------------------

    fun calendarSnapshot(key: String): String? =
        query("SELECT stateValue FROM google_sync_state WHERE stateKey=?", key) { it.getString(1) }.singleOrNull()

    fun saveCalendarSnapshot(key: String, raw: String) {
        execute("INSERT OR REPLACE INTO google_sync_state(stateKey, stateValue) VALUES(?,?)", key, raw)
    }

    fun googleTaskLink(syncId: String): GoogleLink? = query(
        "SELECT * FROM google_links WHERE service = ? AND localSyncId = ?", GoogleLink.SERVICE_TASKS, syncId
    ) { row ->
        GoogleLink(
            row.getString("service"), row.getString("localSyncId"), row.getString("remoteId"),
            row.getString("remoteParentId"), row.getString("etag"), row.getLong("remoteUpdatedAt"),
            row.getString("baseJson")
        )
    }.singleOrNull()

    /** Never replace another task's link on a uniqueness conflict. */
    fun insertGoogleTaskLink(link: GoogleLink) = transaction {
        writeGoogleTaskLink(link)
    }

    private fun writeGoogleTaskLink(link: GoogleLink) {
        require(link.service == GoogleLink.SERVICE_TASKS && taskBySyncId(link.localSyncId) != null)
        execute(
            """INSERT INTO google_links
                (service,localSyncId,remoteId,remoteParentId,etag,remoteUpdatedAt,baseJson)
                VALUES (?,?,?,?,?,?,?)""",
            link.service, link.localSyncId, link.remoteId, link.remoteParentId,
            link.etag, link.remoteUpdatedAt, link.baseJson
        )
    }

    fun importGoogleTask(task: TaskEntity, link: GoogleLink, session: String): Boolean = transaction {
        check(getSetting(GOOGLE_TASK_SESSION) == session)
        if (taskBySyncId(task.syncId) != null ||
            query("SELECT 1 FROM google_links WHERE service = ? AND remoteId = ?", link.service, link.remoteId) { true }.any() ||
            query("SELECT 1 FROM sync_tombstones WHERE syncId = ?", task.syncId) { true }.any()
        ) return@transaction false
        upsertTask(task)
        writeGoogleTaskLink(link)
        true
    }

    fun commitGoogleTask(change: TaskSyncCommit, session: String? = null): Boolean = transaction {
        if (session != null) check(getSetting(GOOGLE_TASK_SESSION) == session)
        val id = change.before.syncId
        if (googleTaskLink(id) != change.link || taskBySyncId(id) != change.before) return@transaction false
        if (change.before != change.nextTask) upsertTask(change.nextTask)
        val next = change.nextLink
        check(execute(
            "UPDATE google_links SET etag=?, remoteUpdatedAt=?, baseJson=? WHERE service=? AND localSyncId=?",
            next.etag, next.remoteUpdatedAt, next.baseJson, next.service, id
        ) == 1)
        true
    }

    fun allTasks(): List<TaskEntity> = query("SELECT * FROM tasks") { it.toTask() }
    fun taskById(id: Long): TaskEntity? = query("SELECT * FROM tasks WHERE id = ?", id) { it.toTask() }.firstOrNull()
    fun taskBySyncId(syncId: String): TaskEntity? = query("SELECT * FROM tasks WHERE syncId = ?", syncId) { it.toTask() }.firstOrNull()
    fun dirtyTasks(): List<TaskEntity> = query("SELECT * FROM tasks WHERE isDirty = 1") { it.toTask() }
    fun occurrenceOn(rootId: Long, date: String): TaskEntity? =
        query("SELECT * FROM tasks WHERE (parentRecurringTaskId = ? OR id = ?) AND dueDateJalali = ?", rootId, rootId, date) { it.toTask() }
            .firstOrNull()

    /** Inserts (id == 0) or replaces the row with the same id. Returns the row id. */
    fun upsertTask(t: TaskEntity): Long = synchronized(lock) {
        val sql = if (t.id == 0L) "INSERT INTO tasks ($TASK_COLUMNS) VALUES ($TASK_PARAMS)"
        else "INSERT OR REPLACE INTO tasks (id, $TASK_COLUMNS) VALUES (?, $TASK_PARAMS)"
        connection.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS).use { ps ->
            var i = 1
            if (t.id != 0L) ps.setLong(i++, t.id)
            ps.setString(i++, t.title); ps.setString(i++, t.description); ps.setString(i++, t.category)
            ps.setNullableString(i++, t.categoryColor); ps.setString(i++, t.priority.name); ps.setString(i++, t.dueDateJalali)
            ps.setNullableString(i++, t.dueTime); ps.setInt(i++, if (t.isCompleted) 1 else 0); ps.setNullableLong(i++, t.completedTimestamp)
            ps.setInt(i++, if (t.hasAlarm) 1 else 0); ps.setString(i++, t.recurrence.name); ps.setInt(i++, t.recurrenceInterval)
            ps.setNullableString(i++, t.recurrenceDaysOfWeek); ps.setNullableString(i++, t.recurrenceEndDateJalali)
            ps.setNullableLong(i++, t.recurrenceCount?.toLong()); ps.setInt(i++, t.recurrenceCurrentIndex)
            ps.setNullableLong(i++, t.parentRecurringTaskId); ps.setLong(i++, t.createdAt); ps.setString(i++, t.syncId)
            ps.setLong(i++, t.updatedAt); ps.setInt(i++, if (t.isDirty) 1 else 0); ps.setString(i, t.tags)
            ps.executeUpdate()
            if (t.id != 0L) t.id else ps.generatedKeys.use { k -> k.next(); k.getLong(1) }
        }
    }

    fun deleteTaskRow(id: Long) = execute("DELETE FROM tasks WHERE id = ?", id)

    /** Clears the dirty flag only if the row was not edited again while it was uploading. */
    fun markTaskClean(syncId: String, updatedAt: Long) =
        execute("UPDATE tasks SET isDirty = 0 WHERE syncId = ? AND updatedAt = ?", syncId, updatedAt)

    fun markAllDirty() = transaction {
        execute("UPDATE tasks SET isDirty = 1")
        execute("UPDATE notes SET isDirty = 1")
    }

    // ---------------------------------------------------------------------------------------------
    // Notes
    // ---------------------------------------------------------------------------------------------

    fun allNotes(): List<NoteEntity> = query("SELECT * FROM notes") { it.toNote() }
    fun noteById(id: Long): NoteEntity? = query("SELECT * FROM notes WHERE id = ?", id) { it.toNote() }.firstOrNull()
    fun noteBySyncId(syncId: String): NoteEntity? = query("SELECT * FROM notes WHERE syncId = ?", syncId) { it.toNote() }.firstOrNull()
    fun dirtyNotes(): List<NoteEntity> = query("SELECT * FROM notes WHERE isDirty = 1") { it.toNote() }

    fun upsertNote(n: NoteEntity): Long = synchronized(lock) {
        val sql = if (n.id == 0L) "INSERT INTO notes ($NOTE_COLUMNS) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)"
        else "INSERT OR REPLACE INTO notes (id, $NOTE_COLUMNS) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
        connection.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS).use { ps ->
            var i = 1
            if (n.id != 0L) ps.setLong(i++, n.id)
            ps.setString(i++, n.title); ps.setString(i++, n.dateJalali); ps.setString(i++, n.content)
            ps.setString(i++, n.tags); ps.setString(i++, n.tagColorHex); ps.setLong(i++, n.updatedAt)
            ps.setString(i++, n.syncId); ps.setInt(i++, if (n.isDirty) 1 else 0); ps.setInt(i, if (n.isPinned) 1 else 0)
            ps.executeUpdate()
            if (n.id != 0L) n.id else ps.generatedKeys.use { k -> k.next(); k.getLong(1) }
        }
    }

    fun deleteNoteRow(id: Long) = execute("DELETE FROM notes WHERE id = ?", id)
    fun markNoteClean(syncId: String, updatedAt: Long) =
        execute("UPDATE notes SET isDirty = 0 WHERE syncId = ? AND updatedAt = ?", syncId, updatedAt)

    // ---------------------------------------------------------------------------------------------
    // Tombstones and settings
    // ---------------------------------------------------------------------------------------------

    fun tombstones(): List<SyncTombstone> =
        query("SELECT * FROM sync_tombstones") { SyncTombstone(it.getString("syncId"), it.getString("entityType"), it.getLong("deletedAt")) }

    fun addTombstone(t: SyncTombstone) =
        execute("INSERT OR REPLACE INTO sync_tombstones (syncId, entityType, deletedAt) VALUES (?, ?, ?)", t.syncId, t.entityType, t.deletedAt)

    fun removeTombstone(syncId: String) = execute("DELETE FROM sync_tombstones WHERE syncId = ?", syncId)

    fun getSetting(key: String): String? = query("SELECT value FROM settings WHERE key = ?", key) { it.getString(1) }.firstOrNull()
    fun setSetting(key: String, value: String?) {
        if (value == null) execute("DELETE FROM settings WHERE key = ?", key)
        else execute("INSERT OR REPLACE INTO settings (key, value) VALUES (?, ?)", key, value)
    }

    /** Removes every task, note and tombstone (sign-out with "remove local data"). */
    /** Local edits and deletions that have not reached the cloud yet. */
    fun unsyncedChangeCount(): Int =
        query("SELECT (SELECT COUNT(*) FROM tasks WHERE isDirty = 1) + (SELECT COUNT(*) FROM notes WHERE isDirty = 1) + (SELECT COUNT(*) FROM sync_tombstones) AS n") { it.getInt("n") }.first()

    fun wipeData() = transaction {
        execute("DELETE FROM tasks"); execute("DELETE FROM notes"); execute("DELETE FROM sync_tombstones")
        // Google links must go with the data they point at: a stale link would make the next
        // Google sync treat the (now missing) local rows as deleted and remove them from Google.
        execute("DELETE FROM google_links"); execute("DELETE FROM google_sync_state")
        setSetting(GOOGLE_TASK_SESSION, null)
    }

    override fun close() = synchronized(lock) { connection.close() }

    // ---------------------------------------------------------------------------------------------

    private fun bind(ps: PreparedStatement, args: Array<out Any?>) {
        args.forEachIndexed { i, a ->
            when (a) {
                null -> ps.setNull(i + 1, Types.NULL)
                is Long -> ps.setLong(i + 1, a)
                is Int -> ps.setInt(i + 1, a)
                is String -> ps.setString(i + 1, a)
                else -> error("Unsupported parameter ${a::class}")
            }
        }
    }

    private fun <T> query(sql: String, vararg args: Any?, map: (ResultSet) -> T): List<T> = synchronized(lock) {
        connection.prepareStatement(sql).use { ps ->
            bind(ps, args)
            ps.executeQuery().use { rs -> buildList { while (rs.next()) add(map(rs)) } }
        }
    }

    private fun execute(sql: String, vararg args: Any?): Int = synchronized(lock) {
        connection.prepareStatement(sql).use { ps -> bind(ps, args); ps.executeUpdate() }
    }

    private fun PreparedStatement.setNullableString(i: Int, v: String?) = if (v == null) setNull(i, Types.VARCHAR) else setString(i, v)
    private fun PreparedStatement.setNullableLong(i: Int, v: Long?) = if (v == null) setNull(i, Types.INTEGER) else setLong(i, v)
    private fun ResultSet.nullableLong(c: String): Long? = getLong(c).let { if (wasNull()) null else it }

    private fun ResultSet.toTask() = TaskEntity(
        id = getLong("id"), title = getString("title"), description = getString("description"),
        category = getString("category"), categoryColor = getString("categoryColor"),
        priority = TaskPriority.entries.firstOrNull { it.name == getString("priority") } ?: TaskPriority.MEDIUM,
        dueDateJalali = getString("dueDateJalali"), dueTime = getString("dueTime"),
        isCompleted = getInt("isCompleted") == 1, completedTimestamp = nullableLong("completedTimestamp"),
        hasAlarm = getInt("hasAlarm") == 1,
        recurrence = TaskRecurrence.entries.firstOrNull { it.name == getString("recurrence") } ?: TaskRecurrence.NONE,
        recurrenceInterval = getInt("recurrenceInterval"), recurrenceDaysOfWeek = getString("recurrenceDaysOfWeek"),
        recurrenceEndDateJalali = getString("recurrenceEndDateJalali"), recurrenceCount = nullableLong("recurrenceCount")?.toInt(),
        recurrenceCurrentIndex = getInt("recurrenceCurrentIndex"), parentRecurringTaskId = nullableLong("parentRecurringTaskId"),
        createdAt = getLong("createdAt"), syncId = getString("syncId"), updatedAt = getLong("updatedAt"),
        isDirty = getInt("isDirty") == 1, tags = getString("tags").orEmpty()
    )

    private fun ResultSet.toNote() = NoteEntity(
        id = getLong("id"), title = getString("title"), dateJalali = getString("dateJalali"), content = getString("content"),
        tags = getString("tags"), tagColorHex = getString("tagColorHex"), updatedAt = getLong("updatedAt"),
        syncId = getString("syncId"), isDirty = getInt("isDirty") == 1, isPinned = getInt("isPinned") == 1
    )

    private companion object {
        const val TASK_COLUMNS = "title, description, category, categoryColor, priority, dueDateJalali, dueTime, " +
            "isCompleted, completedTimestamp, hasAlarm, recurrence, recurrenceInterval, recurrenceDaysOfWeek, " +
            "recurrenceEndDateJalali, recurrenceCount, recurrenceCurrentIndex, parentRecurringTaskId, createdAt, " +
            "syncId, updatedAt, isDirty, tags"
        const val TASK_PARAMS = "?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?"
        const val NOTE_COLUMNS = "title, dateJalali, content, tags, tagColorHex, updatedAt, syncId, isDirty, isPinned"

        // Same columns as the Android Room schema (v9), so rows map one-to-one.
        val SCHEMA = listOf(
            """CREATE TABLE IF NOT EXISTS tasks (
                id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, description TEXT NOT NULL,
                category TEXT NOT NULL, categoryColor TEXT, priority TEXT NOT NULL, dueDateJalali TEXT NOT NULL,
                dueTime TEXT, isCompleted INTEGER NOT NULL, completedTimestamp INTEGER, hasAlarm INTEGER NOT NULL,
                recurrence TEXT NOT NULL, recurrenceInterval INTEGER NOT NULL, recurrenceDaysOfWeek TEXT,
                recurrenceEndDateJalali TEXT, recurrenceCount INTEGER, recurrenceCurrentIndex INTEGER NOT NULL,
                parentRecurringTaskId INTEGER, createdAt INTEGER NOT NULL, syncId TEXT NOT NULL,
                updatedAt INTEGER NOT NULL, isDirty INTEGER NOT NULL, tags TEXT NOT NULL DEFAULT '')""",
            "CREATE UNIQUE INDEX IF NOT EXISTS index_tasks_syncId ON tasks(syncId)",
            "CREATE INDEX IF NOT EXISTS index_tasks_dueDateJalali ON tasks(dueDateJalali)",
            """CREATE TABLE IF NOT EXISTS notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, dateJalali TEXT NOT NULL,
                content TEXT NOT NULL, tags TEXT NOT NULL, tagColorHex TEXT NOT NULL, updatedAt INTEGER NOT NULL,
                syncId TEXT NOT NULL, isDirty INTEGER NOT NULL, isPinned INTEGER NOT NULL DEFAULT 0)""",
            "CREATE UNIQUE INDEX IF NOT EXISTS index_notes_syncId ON notes(syncId)",
            "CREATE TABLE IF NOT EXISTS sync_tombstones (syncId TEXT PRIMARY KEY NOT NULL, entityType TEXT NOT NULL, deletedAt INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS settings (key TEXT PRIMARY KEY NOT NULL, value TEXT)",
            // Google Tasks / Calendar links (per device, never synced through Firebase).
            """CREATE TABLE IF NOT EXISTS google_links (
                service TEXT NOT NULL, localSyncId TEXT NOT NULL, remoteId TEXT NOT NULL,
                remoteParentId TEXT NOT NULL, etag TEXT NOT NULL, remoteUpdatedAt INTEGER NOT NULL,
                baseJson TEXT NOT NULL, PRIMARY KEY(service, localSyncId))""",
            "CREATE UNIQUE INDEX IF NOT EXISTS index_google_links_service_remoteId ON google_links(service, remoteId)",
            "CREATE TABLE IF NOT EXISTS google_sync_state (stateKey TEXT PRIMARY KEY NOT NULL, stateValue TEXT NOT NULL)"
        )
    }
}
