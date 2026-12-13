package com.example.desktop.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.example.calendar.JalaliCalendar
import com.example.data.NoteEntity
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.desktop.AppState
import com.example.desktop.Screen
import com.example.desktop.data.DesktopRepository
import com.example.desktop.data.DesktopStore
import com.example.desktop.sync.DesktopSyncEngine
import com.example.ui.designsystem.SettingsPage
import com.example.ui.theme.ThemeFamily
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePalettes
import com.example.ui.theme.ThemePreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam

/**
 * Renders every desktop screen headlessly in the default preset (Liquid Glass «آسمان») light and
 * dark, and the tasks screen in other presets
 * with sample data and writes JPEGs to $GMTASK_SCREENSHOTS for review; CI prints them. Also a
 * smoke test: every screen must compose without throwing and draw real content.
 */
class DesktopScreenshotTest {
    private val outDir: String? = System.getenv("GMTASK_SCREENSHOTS")

    private fun state(): AppState {
        val dir = Files.createTempDirectory("gmtask-shots").toFile()
        val store = DesktopStore(File(dir, "s.db"))
        val repo = DesktopRepository(store)
        val today = JalaliCalendar.now()
        fun d(n: Int) = today.plusDays(n).formatNumeric(false)
        listOf(
            TaskEntity(title = "جلسه هماهنگی تیم محصول", dueDateJalali = d(0), dueTime = "09:30", priority = TaskPriority.URGENT, hasAlarm = true, description = "مرور برنامه اسپرینت"),
            TaskEntity(title = "ارسال گزارش ماهانه به مدیر", dueDateJalali = d(0), dueTime = "11:00", priority = TaskPriority.HIGH),
            TaskEntity(title = "تمرین ورزشی عصر", dueDateJalali = d(0), dueTime = "18:00", category = "سلامت", recurrence = TaskRecurrence.DAILY),
            TaskEntity(title = "پرداخت قبض اینترنت", dueDateJalali = d(-2), category = "مالی", priority = TaskPriority.HIGH),
            TaskEntity(title = "خرید میوه و نان", dueDateJalali = d(1), category = "خرید", priority = TaskPriority.LOW),
            TaskEntity(title = "مطالعه فصل سوم کتاب", dueDateJalali = d(3), category = "مطالعه"),
            TaskEntity(title = "تماس با پشتیبانی بانک", dueDateJalali = d(-1), isCompleted = true, completedTimestamp = System.currentTimeMillis(), category = "شخصی")
        ).forEach { repo.saveTask(it) }
        repo.saveNote(NoteEntity(title = "ایده‌های سفر", dateJalali = d(0), content = "فهرست جاهای دیدنی، بودجه و زمان‌بندی سفر تابستان", tags = "سفر, ایده"))
        repo.saveNote(NoteEntity(title = "صورت‌جلسه", dateJalali = d(-1), content = "تصمیم‌ها: انتشار نسخه ویندوز و همگام‌سازی ابری با گوشی", tags = "کاری", tagColorHex = "#10B981"))
        return AppState(store, repo, DesktopSyncEngine(store, repo), CoroutineScope(Dispatchers.Unconfined))
    }

    private fun render(state: AppState, name: String) {
        val scene = ImageComposeScene(width = 1440, height = 900, density = Density(1f)) {
            androidx.compose.runtime.key(state.persianDigits) {
                com.example.calendar.PersianText.usePersianDigits = state.persianDigits
                DesktopTheme(state.themePreset, state.themeMode) { AppShell(state) }
            }
        }
        scene.render(0)
        val image = scene.render(1_000_000_000L)
        val png = image.encodeToData(EncodedImageFormat.PNG)!!.bytes
        scene.close()
        val buffered = ImageIO.read(ByteArrayInputStream(png))
        // A blank or failed render has one or two colours; any drawn text alone yields dozens of
        // anti-aliased shades. Sample densely: a coarse grid missed the text on sparse screens
        // (light_notes on Windows hit only 10 grid colours while rendering correctly).
        val distinct = HashSet<Int>().apply {
            for (x in 0 until buffered.width step 2) for (y in 0 until buffered.height step 2) add(buffered.getRGB(x, y))
        }
        // Written before the check so a blank render can be inspected in the CI log.
        if (outDir != null) writeJpeg(buffered, name)
        assertTrue("$name rendered blank (${distinct.size} distinct sampled colours)", distinct.size > 12)
    }

    private fun writeJpeg(buffered: BufferedImage, name: String) {
        val out = File(outDir!!).apply { mkdirs() }
        // 960 px wide JPEGs keep the CI log small while staying readable.
        val scaled = BufferedImage(960, 600, BufferedImage.TYPE_INT_RGB)
        scaled.createGraphics().apply {
            setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            drawImage(buffered, 0, 0, 960, 600, null); dispose()
        }
        val writer = ImageIO.getImageWritersByFormatName("jpg").next()
        File(out, "$name.jpg").outputStream().use { os ->
            ImageIO.createImageOutputStream(os).use { ios ->
                writer.output = ios
                val param = writer.defaultWriteParam.apply { compressionMode = ImageWriteParam.MODE_EXPLICIT; compressionQuality = 0.8f }
                writer.write(null, IIOImage(scaled, null, null), param)
            }
        }
    }

    @Test
    fun everyScreenRendersInLightAndDark() {
        assumeTrue("needs the full Compose runtime (CI)", System.getProperty("gmtask.noGoogleMaven") == null)
        val state = state()
        for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            state.chooseMode(mode)
            for (s in Screen.entries) {
                state.screen = s
                render(state, "${mode.id}_${s.name.lowercase()}")
                if (s == Screen.SETTINGS) {
                    state.settingsPage = SettingsPage.ACCOUNTS
                    render(state, "${mode.id}_settings_accounts")
                    state.settingsPage = SettingsPage.DATA
                    render(state, "${mode.id}_settings_data")
                    state.settingsPage = SettingsPage.APPEARANCE
                }
            }
        }
        // Every «دستیار» tab (the TEXT tab was rendered above).
        state.screen = Screen.DASTYAR
        state.chooseMode(ThemeMode.LIGHT)
        for (t in com.example.desktop.dastyar.DastyarTab.entries.drop(1)) {
            state.dastyar.tab = t
            render(state, "light_dastyar_${t.name.lowercase()}")
        }
        state.screen = Screen.TASKS
        state.chooseMode(ThemeMode.LIGHT); state.choosePreset(ThemePreset.EMERALD); render(state, "preset_emerald_light")
        state.chooseMode(ThemeMode.DARK); state.choosePreset(ThemePreset.SUNSET); render(state, "preset_sunset_dark")
        // The default is Liquid Glass (GLASS_SKY, rendered above); the other glass presets and the
        // former default, opaque Sapphire, on the tasks screen.
        state.chooseMode(ThemeMode.LIGHT); state.choosePreset(ThemePreset.SAPPHIRE); render(state, "preset_sapphire_light")
        state.chooseMode(ThemeMode.DARK); render(state, "preset_sapphire_dark")
        for (p in ThemePalettes.fixed - setOf(ThemePreset.GLASS_SKY, ThemePreset.SAPPHIRE)) {
            state.choosePreset(p)
            state.chooseMode(ThemeMode.LIGHT); render(state, "${p.id}_light")
            state.chooseMode(ThemeMode.DARK); render(state, "${p.id}_dark")
        }
        for (family in ThemeFamily.entries.filter { it.hasDepth }) {
            state.choosePreset(ThemePalettes.fixed.first { it.family == family })
            for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
                state.chooseMode(mode)
                for (screen in listOf(Screen.REPORTS, Screen.SETTINGS)) {
                    state.screen = screen
                    render(state, "${family.name.lowercase()}_${screen.name.lowercase()}_${mode.id}")
                }
            }
        }
        state.store.close()
    }
}
