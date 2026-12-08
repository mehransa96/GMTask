package com.example.googlesync

import com.example.data.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskFieldMergeTest {
    private val base = SyncedTaskFields("خرید", "شیر", "1405/07/08", completed = false)

    @Test
    fun editsToDifferentFieldsOnBothSidesAreBothKept() {
        val local = base.copy(title = "خرید نان")
        val remote = base.copy(completed = true)
        val r = TaskFieldMerge.merge(base, local, remote, localUpdatedAt = 100, remoteUpdatedAt = 200)
        assertEquals(SyncedTaskFields("خرید نان", "شیر", "1405/07/08", true), r.merged)
        assertTrue(r.updateLocal)
        assertTrue(r.updateRemote)
        assertTrue(r.conflicts.isEmpty())
    }

    @Test
    fun sameFieldChangedOnBothSidesGoesToTheNewerEdit() {
        val local = base.copy(title = "محلی")
        val remote = base.copy(title = "گوگل")
        val remoteWins = TaskFieldMerge.merge(base, local, remote, localUpdatedAt = 100, remoteUpdatedAt = 200)
        assertEquals("گوگل", remoteWins.merged.title)
        assertEquals(setOf(TaskFieldMerge.TITLE), remoteWins.conflicts)
        assertFalse(remoteWins.updateRemote)

        val localWins = TaskFieldMerge.merge(base, local, remote, localUpdatedAt = 300, remoteUpdatedAt = 200)
        assertEquals("محلی", localWins.merged.title)
        assertFalse(localWins.updateLocal)
        assertTrue(localWins.updateRemote)
    }

    @Test
    fun tieGoesToLocal() {
        val r = TaskFieldMerge.merge(null, base.copy(notes = "a"), base.copy(notes = "b"), 5, 5)
        assertEquals("a", r.merged.notes)
    }

    @Test
    fun nothingChangedMeansNoWrites() {
        val r = TaskFieldMerge.merge(base, base, base, 1, 2)
        assertFalse(r.updateLocal)
        assertFalse(r.updateRemote)
    }

    @Test
    fun withoutBaseEqualFieldsAreNotConflicts() {
        val r = TaskFieldMerge.merge(null, base, base.copy(completed = true), 1, 2)
        assertEquals(setOf(TaskFieldMerge.COMPLETED), r.conflicts)
        assertTrue(r.merged.completed)
    }

    @Test
    fun locallyAssignedDateIsNotPushedToAnUndatedGoogleTask() {
        val snapshot = SyncedTaskFields("x", "", null, false, localDue = "1405/07/08")
        val task = TaskEntity(title = "x", dueDateJalali = "1405/07/08")
        assertNull(SyncedTaskFields.fromLocal(task, snapshot).dueDateJalali)
        // Once the user picks another date, it is a real change and goes to Google.
        val moved = task.copy(dueDateJalali = "1405/07/10")
        assertEquals("1405/07/10", SyncedTaskFields.fromLocal(moved, snapshot).dueDateJalali)
    }

    @Test
    fun snapshotJsonRoundTrips() {
        val s = SyncedTaskFields("t", "n", null, true, localDue = "1405/01/01")
        assertEquals(s, SyncedTaskFields.fromJson(s.toJson()))
        assertNull(SyncedTaskFields.fromJson("not json"))
        assertNull(SyncedTaskFields.fromJson(null))
    }

    @Test
    fun remoteFieldsUseJalaliDates() {
        val g = GoogleTask(id = "1", title = "t", dueDate = "2024-09-22", completed = true)
        assertEquals(SyncedTaskFields("t", "", "1403/07/01", true), SyncedTaskFields.fromRemote(g))
    }
}
