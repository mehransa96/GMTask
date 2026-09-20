package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.calendar.JalaliCalendar
import com.example.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TaskWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateWidget(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, TaskWidgetProvider::class.java)
            val allWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            val intent = Intent(context, TaskWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, allWidgetIds)
            }
            context.sendBroadcast(intent)
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                val db = AppDatabase.getDatabase(context)
                val pendingCount = db.taskDao().getPendingTasksCount()
                val topTasks = db.taskDao().getTopPendingTasks(1)

                val todayJalali = JalaliCalendar.now()
                val dayOfWeek = JalaliCalendar.getDayOfWeekName(todayJalali)
                val dateStr = "$dayOfWeek ${todayJalali.day} ${todayJalali.monthName}"
                val datePersian = JalaliCalendar.toPersianDigits(dateStr)

                val countStr = if (pendingCount == 0) {
                    "همه کارها انجام شده 🎉"
                } else {
                    "${JalaliCalendar.toPersianDigits(pendingCount.toString())} کار باقی‌مانده"
                }

                val nextTaskStr = if (topTasks.isNotEmpty()) {
                    val task = topTasks[0]
                    "وظیفه بعدی: ${task.title} (${task.priority.label})"
                } else {
                    "امروز هیچ کار معوقه‌ای ندارید."
                }

                val views = RemoteViews(context.packageName, R.layout.task_widget_layout).apply {
                    setTextViewText(R.id.widget_app_title, "تسک‌یار")
                    setTextViewText(R.id.widget_date, datePersian)
                    setTextViewText(R.id.widget_pending_count, countStr)
                    setTextViewText(R.id.widget_next_task, nextTaskStr)

                    // Open app when tapped
                    val intent = Intent(context, MainActivity::class.java)
                    val pendingIntent = PendingIntent.getActivity(
                        context,
                        0,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    setOnClickPendingIntent(R.id.widget_container, pendingIntent)
                    setOnClickPendingIntent(R.id.widget_open_btn, pendingIntent)
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
