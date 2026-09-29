package com.example.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LaunchActionTest {
    @Test
    fun noExtrasMeansNoAction() {
        assertNull(LaunchAction.from(openAddTask = false, openTaskId = 0L))
        assertNull(LaunchAction.from(openAddTask = false, openTaskId = -5L))
    }

    @Test
    fun widgetOpensTheAddSheet() {
        assertEquals(LaunchAction.AddTask, LaunchAction.from(openAddTask = true, openTaskId = 0L))
    }

    @Test
    fun notificationOpensItsTaskAndWinsOverAdd() {
        assertEquals(LaunchAction.OpenTask(42L), LaunchAction.from(openAddTask = false, openTaskId = 42L))
        assertEquals(LaunchAction.OpenTask(7L), LaunchAction.from(openAddTask = true, openTaskId = 7L))
    }
}
