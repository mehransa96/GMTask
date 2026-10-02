package com.example

import android.Manifest
import android.os.Build
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.example.calendar.JalaliCalendar
import com.example.data.NoteEntity
import com.example.data.TaskEntity
import com.example.ui.MainTab
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The 1.5 features end to end on a device, with data entered first: overdue tasks moved to
 * today, a note checklist ticked and pinned, the report period switched, a task added by long
 * pressing a calendar day. Each test checks the stored data, not only the screen.
 */
@RunWith(AndroidJUnit4::class)
class FeatureFlowTest {

    @get:Rule(order = 0)
    val permissions: GrantPermissionRule =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
        else GrantPermissionRule.grant()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val timeoutMs = 15_000L
    private val repository get() = AppContainer.from(compose.activity.applicationContext).taskRepository

    /** Waits for a node; on timeout the failure names it and the screen's tree is logged. */
    private fun waitFor(matcher: SemanticsMatcher, unmerged: Boolean = false) = waitUntil("node ${matcher.description}") {
        compose.onAllNodes(matcher, useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitUntil(what: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(timeoutMs, condition)
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            // Every window's test tags go into the failure message itself (dialogs and sheets are
            // separate roots, and logcat is not part of the CI output).
            val tags = compose.onAllNodes(androidx.compose.ui.test.isRoot(), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .joinToString(" | ") { root -> collectTags(root).joinToString(",") }
            throw AssertionError("Timed out waiting for $what. Tags on screen: $tags", e)
        }
    }

    private fun passWelcomeIfShown() {
        compose.waitForIdle()
        if (compose.onAllNodesWithTag("auth_welcome_dialog").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("btn_guest_mode").performClick()
            waitUntil("the welcome dialog closed") { compose.onAllNodesWithTag("auth_welcome_dialog").fetchSemanticsNodes().isEmpty() }
        }
    }

    private fun tab(tab: MainTab) = hasText(tab.title) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    @Test
    fun overdueTasksMoveToTodayAndCanBePutBack() {
        passWelcomeIfShown()
        val stamp = System.currentTimeMillis()
        val today = JalaliCalendar.now()
        val lateDate = today.plusDays(-3).formatNumeric(false)
        val title = "عقب‌افتاده $stamp"
        runBlocking { repository.saveTask(TaskEntity(title = title, dueDateJalali = lateDate)) }

        waitFor(hasTestTag("btn_overdue_to_today"))
        compose.onNodeWithTag("btn_overdue_to_today").performClick()
        waitUntil("the overdue task moved to today") {
            runBlocking { repository.getAllTasksSync().single { it.title == title }.dueDateJalali } == today.formatNumeric(false)
        }
        // «بازگردانی» on the snackbar puts it back on its old day.
        waitFor(hasText("بازگردانی"))
        compose.onNode(hasText("بازگردانی")).performClick()
        waitUntil("the task back on its old day") {
            runBlocking { repository.getAllTasksSync().single { it.title == title }.dueDateJalali } == lateDate
        }
        runBlocking { repository.deleteTasks(repository.getAllTasksSync().filter { it.title == title }) }
    }

    @Test
    fun noteChecklistIsTickedAndTheNoteIsPinned() {
        passWelcomeIfShown()
        val title = "خرید ${System.currentTimeMillis()}"
        runBlocking {
            repository.saveNote(NoteEntity(title = title, dateJalali = JalaliCalendar.now().formatNumeric(false), content = "- [ ] نان\n- [ ] شیر"))
        }
        val note = runBlocking { repository.getAllNotesSync().single { it.title == title } }

        compose.onNode(tab(MainTab.NOTES)).performClick()
        waitFor(hasTestTag("note_check_${note.id}_0"))
        compose.onNodeWithTag("note_check_${note.id}_0").performClick()
        waitUntil("the checklist item ticked") {
            runBlocking { repository.getAllNotesSync().single { it.title == title }.content } == "- [x] نان\n- [ ] شیر"
        }

        compose.onNodeWithTag("note_menu_${note.id}").performClick()
        waitFor(hasTestTag("note_pin_${note.id}"))
        compose.onNodeWithTag("note_pin_${note.id}").performClick()
        // The pin icon is merged into the card's node; look for it in the unmerged tree.
        waitFor(hasTestTag("note_pinned_${note.id}"), unmerged = true)
        assertTrue(runBlocking { repository.getAllNotesSync().single { it.title == title }.isPinned })

        runBlocking { repository.deleteNote(repository.getAllNotesSync().single { it.title == title }) }
    }

    @Test
    fun reportSwitchesBetweenSevenAndThirtyDays() {
        passWelcomeIfShown()
        compose.onNode(tab(MainTab.WEEKLY_REPORT)).performClick()
        waitFor(hasTestTag("report_period_30"))
        compose.onNodeWithTag("report_period_30").performClick()
        waitFor(hasText("انجام وظایف در ۳۰ روز اخیر"))
        compose.onNodeWithTag("report_period_7").performClick()
        waitFor(hasText("انجام وظایف در ۷ روز اخیر"))
        compose.onAllNodes(hasTestTag("report_kpi_streak")).assertCountEquals(1)
    }

    @Test
    fun longPressingACalendarDayAddsATaskOnThatDay() {
        passWelcomeIfShown()
        compose.onNode(tab(MainTab.CALENDAR)).performClick()
        // A day that exists in every month.
        waitFor(hasTestTag("calendar_day_15"))
        compose.onNodeWithTag("calendar_day_15").performTouchInput { longClick() }
        waitFor(hasTestTag("new_task_title_input"))
        val title = "روز پانزدهم ${System.currentTimeMillis()}"
        compose.onNodeWithTag("new_task_title_input").performTextInput(title)
        waitFor(hasText(title, substring = true))
        // The sheet is taller than the screen with the keyboard open: bring the button in view.
        compose.onNodeWithTag("save_task_button").performScrollTo().performClick()
        waitUntil("the task saved") { runBlocking { repository.getAllTasksSync().any { it.title == title } } }
        val saved = runBlocking { repository.getAllTasksSync().single { it.title == title } }
        assertEquals(15, com.example.calendar.JalaliDate.parse(saved.dueDateJalali)!!.day)
        runBlocking { repository.deleteTask(saved) }
    }

    @Test
    fun subtasksAreTickedFromTheCardAndTheFilterBarFilters() {
        passWelcomeIfShown()
        val title = "سفر ${System.currentTimeMillis()}"
        runBlocking {
            repository.saveTask(
                TaskEntity(
                    title = title,
                    dueDateJalali = JalaliCalendar.now().formatNumeric(false),
                    description = "فهرست\n- [ ] بلیت\n- [ ] هتل",
                    category = "شخصی"
                )
            )
        }
        val task = runBlocking { repository.getAllTasksSync().single { it.title == title } }

        waitFor(hasTestTag("subtasks_${task.id}"))
        compose.onNodeWithTag("subtasks_${task.id}").performClick()
        waitFor(hasTestTag("subtask_${task.id}_1"))
        compose.onNodeWithTag("subtask_${task.id}_1").performClick()
        waitUntil("the first subtask ticked") {
            runBlocking { repository.getAllTasksSync().single { it.title == title }.description } == "فهرست\n- [x] بلیت\n- [ ] هتل"
        }

        // Status menu: «انجام‌شده» hides the open task, «همه» brings it back.
        compose.onNodeWithTag("chip_status_filter").performClick()
        waitFor(hasTestTag("status_option_completed"))
        compose.onNodeWithTag("status_option_completed").performClick()
        compose.waitUntil(timeoutMs) { compose.onAllNodes(hasTestTag("subtasks_${task.id}")).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("chip_status_filter").performClick()
        waitFor(hasTestTag("status_option_all"))
        compose.onNodeWithTag("status_option_all").performClick()
        waitFor(hasTestTag("subtasks_${task.id}"))

        runBlocking { repository.deleteTask(repository.getAllTasksSync().single { it.title == title }) }
    }

    private fun collectTags(node: androidx.compose.ui.semantics.SemanticsNode): List<String> =
        listOfNotNull(node.config.getOrNull(SemanticsProperties.TestTag)) +
            node.children.flatMap { collectTags(it) }
}
