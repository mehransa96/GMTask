package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.calendar.JalaliCalendar

class TodayHighPriorityWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        const val EXTRA_OPEN_ADD_TASK = "extra_open_add_task"

        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            try {
                val views = RemoteViews(context.packageName, R.layout.widget_today_tasks)

                val today = JalaliCalendar.now()
                val todayStrFa = com.example.calendar.PersianText.toPersianDigits("${today.day} ${today.getMonthName()} ${today.year}")
                views.setTextViewText(R.id.widget_subtitle, todayStrFa)

                // Setup ListView Service intent
                val serviceIntent = Intent(context, TodayHighPriorityWidgetService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                }
                views.setRemoteAdapter(R.id.widget_tasks_list, serviceIntent)
                views.setEmptyView(R.id.widget_tasks_list, R.id.widget_empty_view)

                // Refresh button
                val refreshIntent = Intent(context, TaskActionReceiver::class.java).apply {
                    action = TaskActionReceiver.ACTION_REFRESH
                }
                val refreshPendingIntent = PendingIntent.getBroadcast(
                    context,
                    101,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_widget_refresh, refreshPendingIntent)

                // Add Task button
                val addTaskIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_OPEN_ADD_TASK, true)
                }
                val addTaskPendingIntent = PendingIntent.getActivity(
                    context,
                    102,
                    addTaskIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_widget_add_task, addTaskPendingIntent)

                // Item click template; each row fills in the toggle action and task id.
                // Targets the non-exported TaskActionReceiver so other apps cannot trigger it.
                val itemClickIntent = Intent(context, TaskActionReceiver::class.java)
                val itemClickPendingIntent = PendingIntent.getBroadcast(
                    context,
                    103,
                    itemClickIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                views.setPendingIntentTemplate(R.id.widget_tasks_list, itemClickPendingIntent)

                appWidgetManager.updateAppWidget(appWidgetId, views)
                appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_tasks_list)
            } catch (e: Throwable) {
                android.util.Log.w("WidgetProvider", "Failed to update widget $appWidgetId: ${e.message}")
            }
        }

        fun updateAllWidgets(context: Context) {
            try {
                val appContext = context.applicationContext ?: context
                val appWidgetManager = AppWidgetManager.getInstance(appContext) ?: return
                val thisWidget = ComponentName(appContext, TodayHighPriorityWidgetProvider::class.java)
                val allWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget) ?: return
                for (id in allWidgetIds) {
                    updateAppWidget(appContext, appWidgetManager, id)
                }
                if (allWidgetIds.isNotEmpty()) {
                    appWidgetManager.notifyAppWidgetViewDataChanged(allWidgetIds, R.id.widget_tasks_list)
                }
            } catch (e: Throwable) {
                android.util.Log.w("WidgetProvider", "Failed to update all widgets: ${e.message}")
            }
        }
    }
}
