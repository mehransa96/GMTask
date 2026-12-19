package com.example

import android.Manifest
import android.os.Build
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.example.ui.MainTab
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end smoke test on a real device/emulator: the app starts, every primary screen and
 * every assistant tab opens without crashing, and the core create flows work through the UI.
 * Runs in CI on an emulator (job `instrumented`).
 */
@RunWith(AndroidJUnit4::class)
class AppSmokeTest {

    // The app asks for notification permission at start (Android 13+); a system dialog on top
    // would block the UI under test.
    @get:Rule(order = 0)
    val permissions: GrantPermissionRule =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
        else GrantPermissionRule.grant()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val timeoutMs = 15_000L

    private fun waitFor(matcher: SemanticsMatcher) =
        compose.waitUntil(timeoutMs) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    /** First launch shows the welcome dialog; continue as a guest (works without Firebase). */
    private fun passWelcomeIfShown() {
        compose.waitForIdle()
        if (compose.onAllNodesWithTag("auth_welcome_dialog").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("btn_guest_mode").performClick()
            compose.waitUntil(timeoutMs) {
                compose.onAllNodesWithTag("auth_welcome_dialog").fetchSemanticsNodes().isEmpty()
            }
        }
    }

    private fun tab(tab: MainTab) =
        hasText(tab.title) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    @Test
    fun everyPrimaryScreenOpens() {
        passWelcomeIfShown()
        for (t in MainTab.entries.filterNot { it == MainTab.WEEKLY_REPORT }) {
            waitFor(tab(t))
            compose.onNode(tab(t)).performClick()
            compose.waitForIdle()
        }
        compose.onNodeWithTag("open_main_menu").performClick()
        compose.onNodeWithTag("drawer_report").performScrollTo().performClick()
        waitFor(hasTestTag("btn_share_report"))
        // Back to the task list, which must still be intact.
        compose.onNode(tab(MainTab.TASKS)).performClick()
        waitFor(hasTestTag("fab_add_task"))
    }

    @Test
    fun assistantIsASingleChatWithTaskMode() {
        passWelcomeIfShown()
        compose.onNode(tab(MainTab.AI_PLANNER)).performClick()
        waitFor(hasTestTag("input_secretary_chat"))
        // The greeting is live (built from today's tasks), not a stale stored message.
        waitFor(hasTestTag("chat_greeting"))
        waitFor(hasTestTag("chat_starter"))
        compose.onNodeWithTag("chat_mode_task").performClick()
        compose.onNodeWithTag("chat_mode_chat").performClick()
        // Provider settings open from the header and close again.
        compose.onNodeWithTag("btn_ai_settings_dialog").performClick()
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor(hasTestTag("input_secretary_chat"))
    }

    @Test
    fun taskListHasNoAssistantWidgets() {
        passWelcomeIfShown()
        waitFor(hasTestTag("fab_add_task"))
        compose.onAllNodes(hasTestTag("fab_voice_task")).assertCountEquals(0)
        compose.onAllNodes(hasTestTag("search_mic_btn")).assertCountEquals(0)
    }

    @Test
    fun calendarConvertsDatesBothWays() {
        passWelcomeIfShown()
        compose.onNode(tab(MainTab.CALENDAR)).performClick()
        waitFor(hasTestTag("btn_open_date_converter"))
        compose.onNodeWithTag("calendar_gregorian_span").assertExists()
        // One way to add a task on the calendar: the day header's button (no FAB over the list).
        compose.onAllNodes(hasTestTag("fab_add_task_calendar")).assertCountEquals(0)
        compose.onNodeWithTag("btn_open_date_converter").performClick()
        waitFor(hasTestTag("converter_year"))
        // Jalali 1405/1/1 is 21 March 2026.
        compose.onNodeWithTag("converter_year").performTextReplacement("1405")
        compose.onNodeWithTag("converter_month").performTextReplacement("1")
        compose.onNodeWithTag("converter_day").performTextReplacement("1")
        waitFor(hasText("21 مارس 2026"))
        // Switching direction keeps the day: the fields now hold 2026/3/21.
        compose.onNodeWithTag("converter_mode_g2j").performClick()
        waitFor(hasText("1405/01/01", substring = true))
        compose.onNodeWithTag("btn_converter_show").performClick()
        compose.waitUntil(timeoutMs) { compose.onAllNodesWithTag("date_converter_dialog").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun createTaskThroughTheAddSheet() {
        passWelcomeIfShown()
        val title = "آزمون دود ${System.currentTimeMillis()}"
        waitFor(hasTestTag("fab_add_task"))
        compose.onNodeWithTag("fab_add_task").performClick()
        waitFor(hasTestTag("new_task_title_input"))
        compose.onNodeWithTag("new_task_title_input").performTextInput(title)
        compose.onNodeWithTag("save_task_button").performScrollTo().performClick()
        // The new task appears in today's list (saved through the repository and read back from Room).
        waitFor(hasText(title, substring = true))
    }

    @Test
    fun createNoteThroughTheEditor() {
        passWelcomeIfShown()
        val content = "یادداشت آزمون ${System.currentTimeMillis()}"
        compose.onNode(tab(MainTab.NOTES)).performClick()
        waitFor(hasTestTag("add_note_fab"))
        compose.onNodeWithTag("add_note_fab").performClick()
        waitFor(hasTestTag("note_content_input"))
        compose.onNodeWithTag("note_content_input").performTextInput(content)
        compose.onNodeWithTag("save_note_button").performClick()
        waitFor(hasText(content, substring = true))
    }
}
