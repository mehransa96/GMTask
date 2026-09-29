package com.example.data

import java.security.MessageDigest

/**
 * Deterministic sync ids for rows created before schema v6.
 *
 * The old sync implementation keyed cloud documents by the local auto-increment id, so two
 * devices that had synced through a shared code hold copies of the same task with the same
 * local id and content. Deriving the new id from (id, content) lets those copies converge to
 * one cloud document, while unrelated rows that merely share an id get different sync ids.
 * When in doubt the scheme produces a duplicate rather than merging two different items:
 * a duplicate is recoverable, a silent overwrite is data loss.
 */
object LegacySyncIds {
    fun forTask(id: Long, title: String, dueDateJalali: String): String =
        "legacy-task-$id-" + shortHash("$title|$dueDateJalali")

    fun forNote(id: Long, dateJalali: String, content: String): String =
        "legacy-note-$id-" + shortHash("$dateJalali|$content")

    private fun shortHash(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
