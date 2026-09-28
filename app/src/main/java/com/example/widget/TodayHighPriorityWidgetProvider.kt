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
import com.example.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TodayHighPriorityWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        when (intent.action) {
            ACTION_TOGGLE_TASK -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                if (taskId != -1L) {
                    CoroutineScope(Dispatchers.IO).launch {
                        val db = AppDatabase.getDatabase(context)
                        val task = db.taskDao().getTaskByIdSync(taskId)
                        if (task != null) {
                            val updated = task.copy(
                                isCompleted = !task.isCompleted,
                                completedTimestamp = if (!task.isCompleted) System.currentTimeMillis() else null
                            )
                            db.taskDao().updateTask(updated)
                            updateAllWidgets(context)
                        }
                    }
                }
            }
            ACTION_REFRESH -> {
                updateAllWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_TASK = "com.example.widget.ACTION_TOGGLE_TASK"
        const val ACTION_REFRESH = "com.example.widget.ACTION_REFRESH"
        const val ACTION_OPEN_APP = "com.example.widget.ACTION_OPEN_APP"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_OPEN_ADD_TASK = "extra_open_add_task"

        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            try {
                val views = RemoteViews(context.packageName, R.layout.widget_today_tasks)

                val today = JalaliCalendar.now()
                val todayStrFa = "${today.day} ${today.getMonthName()} ${today.year}"
                views.setTextViewText(R.id.widget_subtitle, todayStrFa)

                // Setup ListView Service intent
                val serviceIntent = Intent(context, TodayHighPriorityWidgetService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                }
                views.setRemoteAdapter(R.id.widget_tasks_list, serviceIntent)
                views.setEmptyView(R.id.widget_tasks_list, R.id.widget_empty_view)

                // Refresh button
                val refreshIntent = Intent(context, TodayHighPriorityWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH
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

                // Item click template for toggling/opening
                val itemClickIntent = Intent(context, TodayHighPriorityWidgetProvider::class.java)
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
