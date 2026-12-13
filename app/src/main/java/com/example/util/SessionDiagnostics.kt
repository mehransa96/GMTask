package com.example.util

/** Bounded, in-memory only. Never accept free text, exceptions, URIs, account or device IDs. */
class SessionDiagnostics {
    enum class Event { START, CLOUD_UNCONFIGURED, CLOUD_INIT_FAILED, KEY_MIGRATION_DEFERRED, BACKUP_WRITE_FAILED, BACKUP_READ_FAILED }

    private val events = ArrayDeque<Event>()

    @Synchronized
    fun record(event: Event) {
        if (events.size == 32) events.removeFirst()
        events.addLast(event)
    }

    @Synchronized
    fun report(versionCode: Int, apiLevel: Int): String = buildString {
        appendLine("GMTask build=$versionCode Android API=$apiLevel")
        events.forEach { appendLine(it.name) }
    }

    companion object {
        val current = SessionDiagnostics()
    }
}
