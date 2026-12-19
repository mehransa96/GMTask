package com.example

import android.Manifest
import android.graphics.Bitmap
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.example.calendar.JalaliCalendar
import com.example.data.NoteEntity
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.ui.MainTab
import com.example.ui.theme.ThemeFamily
import com.example.ui.theme.ThemePalettes
import com.example.ui.theme.ThemePreset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/**
 * Renders every primary screen (and settings) on the device and stores downscaled JPEGs under
 * [DIR] for visual review; CI prints them after the run (`.github/scripts/dump-screens.sh`).
 * It also asserts each screen renders non-empty content, so it doubles as a smoke test of every
 * screen in light and dark mode.
 */
@RunWith(AndroidJUnit4::class)
class UiScreenshotTest {

    @get:Rule(order = 0)
    val permissions: GrantPermissionRule =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
        else GrantPermissionRule.grant()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val container = AppContainer.from(instrumentation.targetContext)
    private val seededTasks = mutableListOf<TaskEntity>()
    private var seededNoteId: Long? = null

    @Before
    fun seed() = runBlocking {
        val today = JalaliCalendar.now().formatNumeric(false)
        val samples = listOf(
            Triple("جلسه هماهنگی تیم محصول", TaskPriority.URGENT, "09:30"),
            Triple("ارسال گزارش ماهانه به مدیر", TaskPriority.HIGH, "11:00"),
            Triple("تمرین ورزشی عصر", TaskPriority.MEDIUM, "18:00"),
            Triple("خرید میوه و نان", TaskPriority.LOW, null)
        )
        for ((title, priority, time) in samples) {
            val id = container.taskRepository.insertTask(
                TaskEntity(title = title, priority = priority, dueDateJalali = today, dueTime = time, category = "کاری")
            )
            container.taskRepository.getTaskById(id)?.let(seededTasks::add)
        }
        seededNoteId = container.taskRepository.saveNote(
            NoteEntity(dateJalali = today, title = "ایده‌های سفر", content = "فهرست جاهای دیدنی و بودجه سفر تابستان")
        )
    }

    @After
    fun cleanUp() = runBlocking {
        seededTasks.forEach { container.taskRepository.getTaskById(it.id)?.let { t -> container.taskRepository.deleteTask(t) } }
        seededNoteId?.let { container.taskRepository.deleteNoteById(it) }
        container.preferences.setDarkTheme(false)
        container.preferences.setThemePreset(ThemePreset.DEFAULT)
    }

    private val timeoutMs = 15_000L

    private fun tab(tab: MainTab) =
        hasText(tab.title) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun passWelcomeIfShown() {
        compose.waitForIdle()
        if (compose.onAllNodesWithTag("auth_welcome_dialog").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("btn_guest_mode").performClick()
            compose.waitUntil(timeoutMs) { compose.onAllNodesWithTag("auth_welcome_dialog").fetchSemanticsNodes().isEmpty() }
        }
    }

    private fun settle() {
        compose.waitForIdle()
        Thread.sleep(700) // let enter animations and async content finish
        compose.waitForIdle()
    }

    /** Captures the main window, checks it is not blank, and stores it for review. */
    private fun capture(name: String, width: Int = 432) {
        settle()
        val bitmap = compose.onAllNodes(isRoot())[0].captureToImage().asAndroidBitmap()
        assertTrue("$name rendered a blank screen", distinctColours(bitmap) > 8)
        if (width == 432 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val full = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, full)
            store("store_$name.png", full.toByteArray())
        }
        val scaled = Bitmap.createScaledBitmap(bitmap, width, bitmap.height * width / bitmap.width, true)
        val bytes = ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.JPEG, 72, it) }.toByteArray()
        store("$name.jpg", bytes)
    }

    private fun distinctColours(bitmap: Bitmap): Int {
        val seen = HashSet<Int>()
        val stepX = maxOf(1, bitmap.width / 24)
        val stepY = maxOf(1, bitmap.height / 48)
        for (x in 0 until bitmap.width step stepX) for (y in 0 until bitmap.height step stepY) seen += bitmap.getPixel(x, y)
        return seen.size
    }

    /** Writes through the shell user so the files outlive the app's uninstall after the run. */
    private fun store(fileName: String, bytes: ByteArray) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val automation = instrumentation.uiAutomation
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("mkdir -p $DIR")).use { it.readBytes() }
        // The command is split on spaces without a shell (no quotes or redirection), so `dd`
        // writes stdin to the file. [stdout, stdin]: closing stdin ends dd, reading stdout waits.
        val path = "$DIR/$fileName"
        val fds = automation.executeShellCommandRw("dd of=$path")
        ParcelFileDescriptor.AutoCloseOutputStream(fds[1]).use { it.write(bytes) }
        ParcelFileDescriptor.AutoCloseInputStream(fds[0]).use { it.readBytes() }
        val written = ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("stat -c %s $path"))
            .use { it.readBytes().decodeToString().trim() }
        assertEquals("screenshot $fileName not stored", bytes.size.toString(), written)
    }

    private fun captureAllScreens(mode: String) {
        for (t in MainTab.entries.filterNot { it == MainTab.WEEKLY_REPORT }) {
            compose.waitUntil(timeoutMs) { compose.onAllNodes(tab(t)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(tab(t)).performClick()
            capture("${mode}_${t.name.lowercase()}")
        }
        compose.onNode(tab(MainTab.TASKS)).performClick()
        compose.onNodeWithTag("open_main_menu").performClick()
        capture("${mode}_drawer")
        compose.onNodeWithTag("drawer_report").performScrollTo().performClick()
        capture("${mode}_weekly_report")
        compose.onNodeWithTag("open_main_menu").performClick()
        compose.onNodeWithTag("btn_open_settings").performScrollTo().performClick()
        capture("${mode}_settings")
        compose.onNodeWithText("حساب‌ها").performClick()
        compose.onNodeWithText("اتصال حساب گوگل").performScrollTo().assertExists()
        capture("${mode}_settings_google_tasks")
        compose.onNodeWithText("داده‌ها").performClick()
        compose.onNodeWithText("مجوزهای نرم‌افزار").performScrollTo().performClick()
        compose.waitUntil(timeoutMs) { compose.onAllNodes(hasText("Runtime dependency inventory", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("بستن مجوزها").performScrollTo().performClick()
        instrumentation.runOnMainSync { compose.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
    }

    @Test
    fun everyScreenInLightAndDark() {
        passWelcomeIfShown()
        runBlocking { container.preferences.setDarkTheme(false) }
        captureAllScreens("light")
        runBlocking { container.preferences.setDarkTheme(true) }
        captureAllScreens("dark")
    }

    @Test
    fun everyThemePresetInLightAndDark() {
        passWelcomeIfShown()
        compose.waitUntil(timeoutMs) { compose.onAllNodes(tab(MainTab.TASKS)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(tab(MainTab.TASKS)).performClick()
        for (preset in ThemePalettes.fixed) {
            for (dark in listOf(false, true)) {
                runBlocking {
                    container.preferences.setThemePreset(preset)
                    container.preferences.setDarkTheme(dark)
                }
                capture("theme_${preset.id}_${if (dark) "dark" else "light"}", width = 300)
            }
        }
    }

    @Test
    fun selectsEachNewFamilyFromSettings() {
        passWelcomeIfShown()
        compose.onNode(tab(MainTab.TASKS)).performClick()
        compose.onNodeWithTag("open_main_menu").performClick()
        compose.onNodeWithTag("btn_open_settings").performScrollTo().performClick()
        for (family in ThemeFamily.entries.filter { it.hasDepth }) {
            val preset = ThemePalettes.fixed.first { it.family == family }
            compose.onNodeWithTag("theme_family_${family.name}").performScrollTo().performClick()
            val tile = compose.onNodeWithTag("theme_preset_${preset.id}")
            tile.performScrollTo().performClick()
            compose.waitUntil(timeoutMs) { runBlocking { container.preferences.themePreset.first() } == preset }
            tile.assertIsSelected()
        }
    }

    private companion object {
        const val DIR = "/data/local/tmp/gmtask-screens"
    }
}
