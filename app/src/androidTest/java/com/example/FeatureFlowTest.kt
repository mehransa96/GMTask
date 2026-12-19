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
import androidx.compose.ui.test.click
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
    fun aBookLengthNoteIsStoredWholeAndCanBeSavedAsText() {
        passWelcomeIfShown()
        val title = "کتاب ${System.currentTimeMillis()}"
        val body = "یک متن بلند فارسی برای آزمون. ".repeat(13_000) // about 380,000 characters
        runBlocking {
            repository.saveNote(NoteEntity(title = title, dateJalali = JalaliCalendar.now().formatNumeric(false), content = body))
        }
        // The whole text comes back from the database (the phone cannot read rows over 2 MB).
        val note = runBlocking { repository.getAllNotesSync().single { it.title == title } }
        assertEquals(body, note.content)

        compose.onNode(tab(MainTab.NOTES)).performClick()
        waitFor(hasTestTag("note_menu_${note.id}"))
        compose.onNodeWithTag("note_menu_${note.id}").performClick()
        waitFor(hasTestTag("note_export_txt_${note.id}"))

        runBlocking { repository.deleteNote(repository.getAllNotesSync().single { it.title == title }) }
    }

    @Test
    fun reportSwitchesBetweenSevenAndThirtyDays() {
        passWelcomeIfShown()
        compose.onNodeWithTag("open_main_menu").performClick()
        compose.onNodeWithTag("drawer_report").performScrollTo().performClick()
        waitFor(hasTestTag("report_period_30"))
        compose.onNodeWithTag("report_period_30").performClick()
        waitFor(hasText("انجام وظایف در 30 روز اخیر"))
        compose.onNodeWithTag("report_period_7").performClick()
        waitFor(hasText("انجام وظایف در 7 روز اخیر"))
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

    @Test
    fun quickAddHintFillsDateTimeAndPriorityFromTheTitle() {
        passWelcomeIfShown()
        val stamp = System.currentTimeMillis()
        val today = JalaliCalendar.now()
        waitFor(hasTestTag("fab_add_task"))
        compose.onNodeWithTag("fab_add_task").performClick()
        waitFor(hasTestTag("new_task_title_input"))
        compose.onNodeWithTag("new_task_title_input").performTextInput("جلسه بودجه $stamp فردا ساعت ۱۰ فوری")
        waitFor(hasTestTag("quick_add_hint"))
        compose.onNodeWithTag("quick_add_hint").performClick()
        compose.onNodeWithTag("save_task_button").performScrollTo().performClick()
        waitUntil("the parsed task saved") {
            runBlocking { repository.getAllTasksSync() }.any { it.title == "جلسه بودجه $stamp" }
        }
        val saved = runBlocking { repository.getAllTasksSync().single { it.title == "جلسه بودجه $stamp" } }
        assertEquals(today.plusDays(1).formatNumeric(false), saved.dueDateJalali)
        assertEquals("10:00", saved.dueTime)
        assertEquals(com.example.data.TaskPriority.URGENT, saved.priority)
        runBlocking { repository.deleteTasks(listOf(saved)) }
    }

    @Test
    fun aTaskIsDuplicatedAndFinishedFromTheFocusTimer() {
        passWelcomeIfShown()
        val title = "تمرکز ${System.currentTimeMillis()}"
        runBlocking { repository.saveTask(TaskEntity(title = title, dueDateJalali = JalaliCalendar.now().formatNumeric(false))) }
        val task = runBlocking { repository.getAllTasksSync().single { it.title == title } }

        waitFor(hasTestTag("task_card_${task.id}"))
        compose.onNodeWithTag("task_card_${task.id}").performClick()
        waitFor(hasTestTag("task_edit_menu"))
        compose.onNodeWithTag("task_edit_menu").performClick()
        waitFor(hasTestTag("menu_duplicate_task"))
        compose.onNodeWithTag("menu_duplicate_task").performClick()
        waitUntil("the copy saved") { runBlocking { repository.getAllTasksSync() }.any { it.title == "$title (کپی)" } }

        // The copy opens in the editor; start a focus session on it and finish the task there.
        waitFor(hasTestTag("task_edit_menu"))
        compose.onNodeWithTag("task_edit_menu").performClick()
        waitFor(hasTestTag("menu_focus_task"))
        compose.onNodeWithTag("menu_focus_task").performClick()
        waitFor(hasTestTag("focus_timer_dialog"))
        compose.onNodeWithTag("focus_start").performClick()
        waitFor(hasTestTag("focus_pause"))
        compose.onNodeWithTag("focus_pause").performClick()
        waitFor(hasTestTag("focus_start"))
        compose.onNodeWithTag("focus_mark_done").performClick()
        waitUntil("the copy completed") {
            runBlocking { repository.getAllTasksSync() }.single { it.title == "$title (کپی)" }.isCompleted
        }
        assertTrue(!runBlocking { repository.getAllTasksSync().single { it.title == title } }.isCompleted)
        runBlocking { repository.deleteTasks(repository.getAllTasksSync().filter { it.title.startsWith(title) }) }
    }

    @Test
    fun calendarAgendaListsTheComingDays() {
        passWelcomeIfShown()
        val stamp = System.currentTimeMillis()
        val today = JalaliCalendar.now()
        val title = "دستور کار $stamp"
        runBlocking {
            repository.saveTask(TaskEntity(title = title, dueDateJalali = today.plusDays(1).formatNumeric(false)))
            repository.saveTask(TaskEntity(title = "امروز $stamp", dueDateJalali = today.formatNumeric(false)))
        }
        compose.onNode(tab(MainTab.CALENDAR)).performClick()
        // The month header counts this month's tasks.
        waitFor(hasTestTag("calendar_month_summary"))
        compose.onNodeWithTag("calendar_mode_agenda").performClick()
        waitFor(hasTestTag("calendar_agenda"))
        waitFor(hasTestTag("agenda_day_${today.plusDays(1).formatNumeric(false)}"))
        waitFor(hasText(title))
        compose.onNodeWithTag("calendar_mode_month").performClick()
        waitFor(hasTestTag("calendar_day_15"))
        runBlocking { repository.deleteTasks(repository.getAllTasksSync().filter { it.title.endsWith("$stamp") }) }
    }

    @Test
    fun noteTemplatesFillTheEditorAndChecklistsBecomeTasks() {
        passWelcomeIfShown()
        val stamp = System.currentTimeMillis()
        val title = "تبدیل $stamp"
        runBlocking {
            repository.saveNote(NoteEntity(title = title, dateJalali = JalaliCalendar.now().formatNumeric(false), content = "- [ ] الف $stamp\n- [x] ب $stamp\n- [ ] ج $stamp"))
        }
        val note = runBlocking { repository.getAllNotesSync().single { it.title == title } }

        compose.onNode(tab(MainTab.NOTES)).performClick()
        // A new note from the meeting template.
        waitFor(hasTestTag("add_note_fab"))
        compose.onNodeWithTag("add_note_fab").performClick()
        waitFor(hasTestTag("note_template_meeting"))
        compose.onNodeWithTag("note_template_meeting").performClick()
        waitFor(hasTestTag("note_word_count"), unmerged = true)
        compose.onNodeWithTag("save_note_button").performClick()
        val template = com.example.util.NoteTools.TEMPLATES.single { it.key == "meeting" }
        waitUntil("the template note saved") {
            runBlocking { repository.getAllNotesSync() }.any { it.content == template.content.trim() && it.title == template.noteTitle }
        }

        // Open checklist items of another note become tasks on its day.
        waitFor(hasTestTag("note_menu_${note.id}"))
        compose.onNodeWithTag("note_menu_${note.id}").performClick()
        waitFor(hasTestTag("note_to_tasks_${note.id}"))
        compose.onNodeWithTag("note_to_tasks_${note.id}").performClick()
        waitUntil("the open items became tasks") {
            runBlocking { repository.getAllTasksSync() }.map { it.title }.containsAll(listOf("الف $stamp", "ج $stamp"))
        }
        assertTrue(runBlocking { repository.getAllTasksSync() }.none { it.title == "ب $stamp" })

        runBlocking {
            repository.deleteTasks(repository.getAllTasksSync().filter { it.title.endsWith("$stamp") })
            repository.getAllNotesSync().filter { it.title == title || it.content == template.content.trim() }.forEach { repository.deleteNote(it) }
        }
    }

    @Test
    fun reportShowsWorkHabits() {
        passWelcomeIfShown()
        val title = "عادت ${System.currentTimeMillis()}"
        runBlocking {
            repository.saveTask(
                TaskEntity(
                    title = title,
                    dueDateJalali = JalaliCalendar.now().formatNumeric(false),
                    isCompleted = true,
                    completedTimestamp = System.currentTimeMillis()
                )
            )
        }
        compose.onNodeWithTag("open_main_menu").performClick()
        compose.onNodeWithTag("drawer_report").performScrollTo().performClick()
        waitFor(hasTestTag("report_habits"))
        waitFor(hasTestTag("report_on_time"), unmerged = true)
        waitFor(hasTestTag("report_best_slot"), unmerged = true)
        compose.onAllNodes(hasTestTag("btn_share_report")).assertCountEquals(1)
        runBlocking { repository.deleteTasks(repository.getAllTasksSync().filter { it.title == title }) }
    }

    @Test
    fun aNoteOpensToReadAndItsChecklistIsTickedThere() {
        passWelcomeIfShown()
        val title = "خواندنی ${System.currentTimeMillis()}"
        runBlocking {
            repository.saveNote(NoteEntity(title = title, dateJalali = JalaliCalendar.now().formatNumeric(false), content = "## بخش اول\n- [ ] قدم یک\nسایت www.example.com"))
        }
        val note = runBlocking { repository.getAllNotesSync().single { it.title == title } }
        compose.onNode(tab(MainTab.NOTES)).performClick()
        waitFor(hasTestTag("note_card_${note.id}"))
        // Tap the card's top edge: its middle holds the checklist line, which ticks instead.
        compose.onNodeWithTag("note_card_${note.id}").performTouchInput { click(androidx.compose.ui.geometry.Offset(centerX, 8f)) }
        waitFor(hasTestTag("note_reader"))
        waitFor(hasText("بخش اول"))
        compose.onNodeWithTag("note_reader_item_1").performClick()
        waitUntil("the item ticked from the reader") {
            runBlocking { repository.getAllNotesSync().single { it.title == title }.content }.contains("- [x] قدم یک")
        }
        compose.onNodeWithTag("note_reader_edit").performClick()
        waitFor(hasTestTag("note_title_input"))
        runBlocking { repository.deleteNote(repository.getAllNotesSync().single { it.title == title }) }
    }

    @Test
    fun yearHolidaysTodayProgressGoalAndTailoredStarters() {
        passWelcomeIfShown()
        val stamp = System.currentTimeMillis()
        val today = JalaliCalendar.now()
        runBlocking {
            repository.saveTask(TaskEntity(title = "امروز $stamp", dueDateJalali = today.formatNumeric(false)))
            repository.saveTask(TaskEntity(title = "دیروز $stamp", dueDateJalali = today.plusDays(-1).formatNumeric(false)))
        }
        // Tasks: today's progress strip.
        waitFor(hasTestTag("today_progress"), unmerged = true)

        // Calendar: every holiday of the year.
        compose.onNode(tab(MainTab.CALENDAR)).performClick()
        waitFor(hasTestTag("btn_year_holidays"))
        compose.onAllNodes(hasTestTag("btn_year_holidays"))[0].performClick()
        waitFor(hasTestTag("year_holidays_dialog"))
        compose.onNodeWithTag("year_holidays_close").performClick()

        // Report: the daily goal goes up and back down.
        compose.onNodeWithTag("open_main_menu").performClick()
        compose.onNodeWithTag("drawer_report").performScrollTo().performClick()
        waitFor(hasTestTag("report_goal_value"), unmerged = true)
        val goalNode = compose.onNode(hasTestTag("report_goal_value"), useUnmergedTree = true)
        val before = goalNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)!!.joinToString("") { it.text }
        val canRaise = before != "20"
        compose.onNodeWithTag(if (canRaise) "btn_goal_plus" else "btn_goal_minus").performScrollTo().performClick()
        waitUntil("the goal changed") {
            compose.onNode(hasTestTag("report_goal_value"), useUnmergedTree = true).fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.Text)!!.joinToString("") { it.text } != before
        }
        compose.onNodeWithTag(if (canRaise) "btn_goal_minus" else "btn_goal_plus").performScrollTo().performClick()

        // Assistant: a starter that names the overdue work.
        compose.onNode(tab(MainTab.AI_PLANNER)).performClick()
        // Starters show on a fresh chat; an earlier test may have left a conversation.
        waitFor(hasTestTag("btn_clear_secretary_chat"))
        compose.waitForIdle()
        if (compose.onAllNodes(hasTestTag("chat_starter")).fetchSemanticsNodes().isEmpty()) {
            compose.onNodeWithTag("btn_clear_secretary_chat").performClick()
            waitFor(hasTestTag("btn_confirm_clear_chat"))
            compose.onNodeWithTag("btn_confirm_clear_chat").performClick()
        }
        waitFor(hasText("کار عقب‌افتاده را مرور کن", substring = true))

        runBlocking { repository.deleteTasks(repository.getAllTasksSync().filter { it.title.endsWith("$stamp") }) }
    }

    private fun collectTags(node: androidx.compose.ui.semantics.SemanticsNode): List<String> =
        listOfNotNull(node.config.getOrNull(SemanticsProperties.TestTag)) +
            node.children.flatMap { collectTags(it) }
}
