package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class TaskIdentityTest {
    private val stored = TaskEntity(id = 1, title = "a", dueDateJalali = "1403/07/01", syncId = "s", createdAt = 5L)

    @Test
    fun unchangedIdentityPassesThrough() {
        val update = stored.copy(title = "b")
        assertSame(update, TaskIdentity.keep(stored, update))
    }

    @Test
    fun rebuiltEntityGetsStoredIdentityBackButKeepsItsContent() {
        val rebuilt = TaskEntity(id = 1, title = "b", dueDateJalali = "1403/07/02", priority = TaskPriority.URGENT)
        val kept = TaskIdentity.keep(stored, rebuilt)
        assertEquals("s", kept.syncId)
        assertEquals(5L, kept.createdAt)
        assertEquals(rebuilt.copy(syncId = "s", createdAt = 5L), kept)
    }
}
