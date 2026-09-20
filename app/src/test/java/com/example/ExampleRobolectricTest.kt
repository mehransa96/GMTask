package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("تسک‌یار", appName)
  }

  @Test
  fun `verify Jalali calendar conversion and Persian digits`() {
    val jalali = JalaliCalendar.gregorianToJalali(2026, 3, 21)
    assertEquals(1405, jalali.year)
    assertEquals(1, jalali.month)
    assertEquals(1, jalali.day)

    val persianNum = JalaliCalendar.toPersianDigits("1405/01/01")
    assertEquals("۱۴۰۵/۰۱/۰۱", persianNum)
  }

  @Test
  fun `verify PersianDateConverter Gregorian and Jalali conversion`() {
    val converter = com.example.calendar.PersianDateConverter.fromGregorian(2026, 3, 21)
    assertEquals(1405, converter.jalaliYear)
    assertEquals(1, converter.jalaliMonth)
    assertEquals(1, converter.jalaliDay)
    assertEquals("فروردین", converter.monthName)

    val (gy, gm, gd) = converter.toGregorian()
    assertEquals(2026, gy)
    assertEquals(3, gm)
    assertEquals(21, gd)

    val parsed = com.example.calendar.PersianDateConverter.parse("۱۴۰۵/۰۱/۰۱")
    org.junit.Assert.assertNotNull(parsed)
    assertEquals(1405, parsed?.jalaliYear)
    assertEquals(1, parsed?.jalaliMonth)
    assertEquals(1, parsed?.jalaliDay)
  }

  @Test
  fun `verify Room entities creation and defaults`() {
    val task = com.example.data.TaskEntity(
      id = 1L,
      title = "کار جدید",
      description = "توضیحات تست",
      category = "کاری"
    )
    assertEquals("کار جدید", task.title)
    assertEquals("کاری", task.category)

    val category = com.example.data.CategoryEntity(
      id = 1L,
      name = "پروژه دانشگاه",
      colorHex = "#3B82F6",
      iconName = "School"
    )
    assertEquals("پروژه دانشگاه", category.name)
    assertEquals("#3B82F6", category.colorHex)

    val pref = com.example.data.UserPreferenceEntity(
      key = "theme_mode",
      value = "DARK"
    )
    assertEquals("theme_mode", pref.key)
    assertEquals("DARK", pref.value)
  }

  @Test
  fun `verify AlarmScheduler and WorkManager setup without crash`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.alarm.AlarmNotificationHelper.createChannels(context)
    com.example.alarm.AlarmScheduler.setupSmartRemindersWorkManager(context)
    com.example.alarm.AlarmScheduler.cancelAlarm(context, 123L)
    com.example.sync.FirestoreSyncWorker.setupPeriodicSync(context)
    com.example.sync.FirestoreSyncWorker.enqueueImmediateSync(context)
  }

  @Test
  fun `verify WeeklyReportManager calculates weekly stats accurately`() {
    val sampleTasks = listOf(
      com.example.data.TaskEntity(
        id = 1L,
        title = "تسک اول",
        isCompleted = true,
        completedAtTimestamp = System.currentTimeMillis()
      ),
      com.example.data.TaskEntity(
        id = 2L,
        title = "تسک دوم",
        isCompleted = false
      )
    )
    val stats = com.example.analytics.WeeklyReportManager.calculateWeeklyStats(sampleTasks)
    assertEquals(7, stats.days.size)
    org.junit.Assert.assertTrue(stats.days.any { it.isToday })
  }

  @Test
  fun `verify TaskCategoryRegistry resolves colors and icons correctly`() {
    val workConfig = com.example.ui.theme.TaskCategoryRegistry.getConfigForCategory("کاری")
    assertEquals("کاری", workConfig.name)
    assertEquals(androidx.compose.ui.graphics.Color(0xFF3B82F6), workConfig.color)

    val personalConfig = com.example.ui.theme.TaskCategoryRegistry.getConfigForCategory("شخصی")
    assertEquals("شخصی", personalConfig.name)
    assertEquals(androidx.compose.ui.graphics.Color(0xFF8B5CF6), personalConfig.color)

    val customConfig = com.example.ui.theme.TaskCategoryRegistry.getConfigForCategory("دلبخواه")
    assertEquals("دلبخواه", customConfig.name)
    org.junit.Assert.assertNotNull(customConfig.color)
    org.junit.Assert.assertNotNull(customConfig.icon)
  }
}
