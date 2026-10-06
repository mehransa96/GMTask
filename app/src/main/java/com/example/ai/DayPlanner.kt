package com.example.ai

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.util.TaskTimeInput

/** Local day planning: briefing, time blocks and time suggestions. Pure; no network. */
object DayPlanner {
    /**
     * Generates a warm executive daily briefing summarizing the current day's workload and morale.
     */
    fun executiveBriefing(
        allTasks: List<TaskEntity>,
        todayTasks: List<TaskEntity>,
        today: JalaliDate = JalaliCalendar.now(),
        hour: Int = java.time.LocalTime.now().hour
    ): ExecutiveBriefing {
        val todayStr = today.formatNumeric(false)

        val greeting = when (hour) {
            in 5..11 -> "صبح بخیر! روز پرانرژی و موفقی پیش رو داشته باشید ☀️"
            in 12..16 -> "ظهر و عصر بخیر! پیگیری کارها با توان بالا ادامه دارد 🌤️"
            in 17..21 -> "عصر بخیر! زمان مرور دستاوردها و کارهای پایانی 🌇"
            else -> "شب بخیر! آرامش و جمع‌بندی برنامه‌های روزانه 🌙"
        }

        val completedCount = todayTasks.count { it.isCompleted }
        val pendingCount = todayTasks.count { !it.isCompleted }
        val highPriorityCount = todayTasks.count { !it.isCompleted && (it.priority == TaskPriority.HIGH || it.priority == TaskPriority.URGENT) }
        val overdueCount = allTasks.count { it.dueDateJalali < todayStr && !it.isCompleted }

        val productivityScore = if (todayTasks.isNotEmpty()) {
            ((completedCount.toFloat() / todayTasks.size) * 100).toInt()
        } else 100

        val scoreText = if (todayTasks.isEmpty()) {
            "روز آزاد"
        } else {
            "$productivityScore٪ تکمیل‌شده"
        }

        val motivationalQuote = when {
            todayTasks.isEmpty() -> "«هر روز یک صفحه سفید است، اهداف زیبایت را روی آن بنویس.»"
            pendingCount == 0 -> "«عالی درخشیدید! تمام وظایف امروز کامل شدند. به خودتان افتخار کنید!» 🎉"
            productivityScore >= 60 -> "«پیشرفت فوق‌العاده‌ای داشتید! بیش از نیمی از مسیر را پیموده‌اید.» 🚀"
            highPriorityCount > 0 -> "«تمرکز روی تسک‌های کلیدی امروز، تفاوت بین خوب و عالی بودن است.» 🎯"
            else -> "«قدم‌های منظم و پیوسته به نتایج شگفت‌انگیز ختم می‌شوند.» ✨"
        }

        val focusAdvice = when {
            todayTasks.isEmpty() -> "برای بهره‌وری بهتر، کارهای فردا را از همین الان دسته‌بندی کنید."
            pendingCount == 0 -> "وقت استراحت، تجدید قوا و سپری کردن زمان با علایق شخصی است."
            highPriorityCount > 0 -> "تمرکز اصلی شما روی $highPriorityCount وظیفه فوری باشد؛ سایر موارد در رده بعدی قرار دارند."
            overdueCount > 0 -> "بررسی $overdueCount وظیفه معوقه به شما احساس سبکی و تسلط بیشتری می‌دهد."
            else -> com.example.calendar.PersianText.toPersianDigits("با تکنیک 25 دقیقه کار و 5 دقیقه استراحت، مابقی $pendingCount وظیفه را به پایان برسانید.")
        }

        return ExecutiveBriefing(
            greeting = greeting,
            dateSummary = today.formatDetailed(),
            motivationalQuote = motivationalQuote,
            focusAdvice = focusAdvice,
            productivityScoreText = scoreText,
            pendingCount = pendingCount,
            highPriorityCount = highPriorityCount,
            completedCount = completedCount,
            overdueCount = overdueCount
        )
    }

    /**
     * Organizes today's tasks into morning, afternoon, and evening time blocks.
     */
    fun scheduleDay(todayTasks: List<TaskEntity>): List<DayScheduleTimeBlock> {
        val morningTasks = mutableListOf<TaskEntity>()
        val afternoonTasks = mutableListOf<TaskEntity>()
        val eveningTasks = mutableListOf<TaskEntity>()

        todayTasks.forEach { task ->
            val time = task.dueTime
            if (time != null) {
                // Parsed like the editor does, so Persian digits from older versions still count.
                val hour = (TaskTimeInput.parse(time) as? TaskTimeInput.Result.Valid)?.hhmm?.take(2)?.toInt() ?: 12
                when {
                    hour < 12 -> morningTasks.add(task)
                    hour < 17 -> afternoonTasks.add(task)
                    else -> eveningTasks.add(task)
                }
            } else {
                // If no time, place high priority in morning, others in afternoon/evening
                if (task.priority == TaskPriority.URGENT || task.priority == TaskPriority.HIGH) {
                    morningTasks.add(task)
                } else {
                    afternoonTasks.add(task)
                }
            }
        }

        return listOf(
            DayScheduleTimeBlock(
                title = "بازه صبحگاهی (تمرکز عمیق)",
                timeSlot = com.example.calendar.PersianText.toPersianDigits("08:00 - 12:00"),
                description = "بالاترین سطح انرژی مغز؛ مناسب برای تصمیم‌گیری‌ها، جلسات استراتژیک و کارهای دشوار.",
                tasks = morningTasks,
                energyTip = "قبل از شروع چک کردن پیام‌ها، مهم‌ترین وظیفه را شروع کنید."
            ),
            DayScheduleTimeBlock(
                title = "بازه بعدازظهر (پیگیری و اجرا)",
                timeSlot = com.example.calendar.PersianText.toPersianDigits("12:00 - 17:00"),
                description = "مناسب برای کارهای تیمی، پاسخ به نامه‌ها، جلسات کاری و خریدهای روزمره.",
                tasks = afternoonTasks,
                energyTip = com.example.calendar.PersianText.toPersianDigits("بعد از ناهار یک تنفس کوتاه یا پیاده‌روی 5 دقیقه‌ای به شادابی ذهن کمک می‌کند.")
            ),
            DayScheduleTimeBlock(
                title = "بازه عصر و شب (جمع‌بندی و کارهای شخصی)",
                timeSlot = com.example.calendar.PersianText.toPersianDigits("17:00 - 22:00"),
                description = "برنامه‌های سلامت، خانواده، مطالعه شخصی و تیک زدن کارهای پایان روز.",
                tasks = eveningTasks,
                energyTip = "با ثبت پیشرفت امروز، خوابی آرام و با فراغ بال خواهید داشت."
            )
        )
    }

    /**
     * Suggests times for today's open tasks that have none: most important first, into the
     * earliest free slot. Slots already used by timed tasks are skipped, completed tasks are left
     * alone, and when the slots run out the remaining tasks stay without a time rather than being
     * double-booked. Returns every input task, in input order.
     */
    fun assignOptimalTimes(tasks: List<TaskEntity>): List<TaskEntity> {
        val taken = tasks.mapNotNull { (TaskTimeInput.parse(it.dueTime) as? TaskTimeInput.Result.Valid)?.hhmm }.toSet()
        val free = ArrayDeque(SLOTS.filterNot { it in taken })
        val assigned = tasks
            .filter { !it.isCompleted && it.dueTime.isNullOrBlank() }
            .sortedWith(compareByDescending<TaskEntity> { it.priority.level }.thenBy { it.createdAt })
            .mapNotNull { task -> free.removeFirstOrNull()?.let { task.id to it } }
            .toMap()
        return tasks.map { task -> assigned[task.id]?.let { task.copy(dueTime = it) } ?: task }
    }

    private val SLOTS = listOf("09:00", "10:30", "11:45", "14:00", "15:30", "17:00", "18:30", "20:00")
}
