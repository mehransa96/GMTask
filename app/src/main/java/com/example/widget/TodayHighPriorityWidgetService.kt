package com.example.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.R
import com.example.calendar.JalaliCalendar
import com.example.calendar.PersianText
import com.example.data.AppDatabase
import com.example.data.TaskEntity
import com.example.data.TaskPriority

class TodayHighPriorityWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return TodayHighPriorityRemoteViewsFactory(applicationContext)
    }
}

class TodayHighPriorityRemoteViewsFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    private var taskList: List<TaskEntity> = emptyList()

    override fun onCreate() {
        fetchData()
    }

    override fun onDataSetChanged() {
        fetchData()
    }

    private fun fetchData() {
        val todayStr = JalaliCalendar.now().formatNumeric(persianDigits = false)
        val db = AppDatabase.getDatabase(context)
        taskList = db.taskDao().getHighPriorityTasksForDateBlocking(todayStr)
    }

    override fun onDestroy() {
        taskList = emptyList()
    }

    override fun getCount(): Int = taskList.size

    override fun getViewAt(position: Int): RemoteViews? {
        if (position < 0 || position >= taskList.size) return null

        val task = taskList[position]
        val views = RemoteViews(context.packageName, R.layout.widget_task_item)

        views.setTextViewText(R.id.txt_widget_task_title, task.title)
        views.setTextViewText(R.id.txt_widget_task_category, task.category)
        views.setTextViewText(R.id.txt_widget_task_time, task.dueTime?.let(PersianText::toPersianDigits) ?: context.getString(R.string.widget_time_all_day))

        // Priority badge styling
        val priorityText = context.getString(if (task.priority == TaskPriority.URGENT) R.string.widget_priority_urgent else R.string.widget_priority_high)
        views.setTextViewText(R.id.txt_widget_priority_badge, priorityText)

        // Strikethrough if completed
        // Rows are recycled, so both states set the flags explicitly.
        if (task.isCompleted) {
            views.setTextColor(R.id.txt_widget_task_title, Color.parseColor("#475569"))
            views.setInt(R.id.txt_widget_task_title, "setPaintFlags", Paint.STRIKE_THRU_TEXT_FLAG or Paint.ANTI_ALIAS_FLAG)
        } else {
            views.setTextColor(R.id.txt_widget_task_title, Color.parseColor("#0F172A"))
            views.setInt(R.id.txt_widget_task_title, "setPaintFlags", Paint.ANTI_ALIAS_FLAG)
        }

        val actionLabel = if (task.isCompleted) R.string.widget_reopen_named else R.string.widget_mark_done_named
        views.setContentDescription(R.id.btn_widget_toggle_task, context.getString(actionLabel, task.title))

        // Setup fillInIntent for quick toggle
        val fillInIntent = Intent().apply {
            action = TaskActionReceiver.ACTION_TOGGLE
            putExtra(TaskActionReceiver.EXTRA_TASK_ID, task.id)
        }
        views.setOnClickFillInIntent(R.id.btn_widget_toggle_task, fillInIntent)
        views.setOnClickFillInIntent(R.id.widget_item_container, fillInIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long {
        return if (position in taskList.indices) taskList[position].id else position.toLong()
    }

    override fun hasStableIds(): Boolean = true
}
