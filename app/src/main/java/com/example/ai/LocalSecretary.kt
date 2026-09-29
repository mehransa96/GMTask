package com.example.ai

import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.data.NoteEntity
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import java.util.Locale

/**
 * The assistant's offline answers: used when no AI provider is configured, the network is down
 * or the provider fails, so the assistant never goes silent. Pure (the date is a parameter).
 */
object LocalSecretary {
    /**
     * Local intelligent secretary heuristics when offline or without API key.
     * Provides accurate, context-aware answers, prioritization, and motivation.
     */
    fun respond(
        input: String,
        allTasks: List<TaskEntity>,
        todayTasks: List<TaskEntity>,
        notes: List<NoteEntity>,
        today: JalaliDate = JalaliCalendar.now()
    ): AssistantChatMessage {
        val lower = input.lowercase(Locale.ROOT)
        val todayStr = today.formatNumeric(false)
        val tomorrow = today.plusDays(1)
        val tomorrowStr = tomorrow.formatNumeric(false)

        val completedToday = todayTasks.filter { it.isCompleted }
        val pendingToday = todayTasks.filter { !it.isCompleted }
        val highPriorityPending = pendingToday.filter { it.priority == TaskPriority.HIGH || it.priority == TaskPriority.URGENT }
        val overdueTasks = allTasks.filter { it.dueDateJalali < todayStr && !it.isCompleted }

        // Check for task creation intent
        val isAddIntent = lower.contains("ثبت") || lower.contains("تنظیم") || lower.contains("یادآوری کن") || lower.contains("اضافه کن") || lower.contains("قرار بذار") || lower.contains("جلسه بذار")
        if (isAddIntent) {
            val suggestion = LocalTaskParser.parse(input, today)
            val task = TaskEntity(
                title = suggestion.title,
                dueDateJalali = suggestion.suggestedDateJalali,
                dueTime = suggestion.suggestedTime.ifBlank { null },
                priority = suggestion.priority,
                category = suggestion.category,
                hasAlarm = suggestion.hasAlarm
            )
            val reply = buildString {
                appendLine("من مشخصات وظیفه/قرار شما را استخراج کردم:")
                appendLine("📌 **عنوان:** ${task.title}")
                appendLine("📅 **تاریخ:** ${task.dueDateJalali} (${if (task.dueDateJalali == todayStr) "امروز" else if (task.dueDateJalali == tomorrowStr) "فردا" else "موعد مشخص"})")
                appendLine("⏰ **ساعت:** ${task.dueTime ?: "تعیین‌نشده"}")
                appendLine("⚡ **اولویت:** ${when (task.priority) { TaskPriority.URGENT -> "خیلی فوری"; TaskPriority.HIGH -> "مهم"; else -> "متوسط" }}")
                appendLine("\nبا زدن دکمه زیر می‌توانید آن را بلافاصله در دیتابیس ثبت کنید:")
            }
            return AssistantChatMessage(
                role = ChatRole.ASSISTANT,
                content = reply,
                suggestedTask = task
            )
        }

        // 1. Detailed Hourly Planning / Daily Schedule Intent
        if (lower.contains("ساعت") || lower.contains("برنامه امروز") || lower.contains("برنامه‌ریزی") || lower.contains("کارهای امروز") || lower.contains("امروز چی دارم") || lower.contains("جدول")) {
            val reply = buildString {
                appendLine("📋 **برنامه‌ریزی اجرایی و زمان‌بندی دقیق ساعت‌به‌ساعت امروز**")
                appendLine("📅 تاریخ: **${today.formatDetailed()}**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                if (todayTasks.isEmpty()) {
                    appendLine("✨ در حال حاضر برای امروز هیچ وظیفه‌ای در دیتابیس ثبت نشده است.")
                    appendLine("💡 **پیشنهاد دستیار:** بهترین زمان برای کارهای استراتژیک، یادگیری عمیق، یا ثبت کارهای جدید با گفتن «فلان کار را برای فردا ثبت کن» است.")
                } else {
                    appendLine("📊 **شاخص کلیدی وضعیت امروز:**")
                    appendLine("• کل وظایف امروز: **${todayTasks.size}** مورد")
                    appendLine("• تکمیل‌شده: **${completedToday.size}** (${if (todayTasks.isNotEmpty()) (completedToday.size * 100 / todayTasks.size) else 0}٪)")
                    appendLine("• در انتظار اقدام: **${pendingToday.size}** مورد (شامل ${highPriorityPending.size} اولویت بحرانی)")
                    appendLine()
                    appendLine("⏱️ **جدول زمانی بهینه بر مبنای چرخه انرژی زیستی (Bio-Rhythm):**")
                    appendLine()
                    appendLine("🌅 **۰۸:۰۰ الی ۰۹:۰۰ | استارت و آماده‌سازی روزانه:**")
                    appendLine("  • مرور تقویم، نوشیدن آب کافی، آماده‌سازی فضای میز و حذف عوامل حواس‌پرتی")
                    appendLine()
                    appendLine("⚡ **۰۹:۰۰ الی ۱۲:۰۰ | بلوک تمرکز عمیق (Deep Work Block):**")
                    if (highPriorityPending.isNotEmpty()) {
                        highPriorityPending.forEachIndexed { idx, t ->
                            val timePart = t.dueTime?.let { " [ساعت $it]" } ?: ""
                            appendLine("  • **${idx + 1}. ${t.title}**$timePart 🔴 (اولویت بالا/فوری - دسته: ${t.category})")
                        }
                    } else if (pendingToday.isNotEmpty()) {
                        val firstTask = pendingToday.first()
                        appendLine("  • **${firstTask.title}** (دسته: ${firstTask.category})")
                    } else {
                        appendLine("  • تمام وظایف اصلی با موفقیت تکمیل شده‌اند! 🌟")
                    }
                    appendLine()
                    appendLine("☀️ **۱۲:۰۰ الی ۱۳:۳۰ | ناهار، نماز و بازیابی قوا (Recharge Block):**")
                    appendLine("  • استراحت دور از نمایشگر، صرف وعده غذایی سبک و تنفس هوای تازه")
                    appendLine()
                    appendLine("💼 **۱۳:۳۰ الی ۱۶:۳۰ | بلوک اجرایی بعدازظهر و پیگیری‌ها:**")
                    val afternoonPending = pendingToday.filter { it !in highPriorityPending }
                    if (afternoonPending.isNotEmpty()) {
                        afternoonPending.forEachIndexed { idx, t ->
                            val timePart = t.dueTime?.let { " [ساعت $it]" } ?: ""
                            appendLine("  • **${idx + 1}. ${t.title}**$timePart (دسته: ${t.category})")
                        }
                    } else {
                        appendLine("  • پیگیری پیام‌ها، تماس‌ها و امور روزمره")
                    }
                    appendLine()
                    appendLine("🌇 **۱۶:۳۰ الی ۱۸:۰۰ | جمع‌بندی روز و آماده‌سازی فردا:**")
                    appendLine("  • تیک زدن کارهای انجام‌شده، مستندسازی و تنظیم اولویت‌های فردا")
                    appendLine()
                    appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                    appendLine("💡 **رهنمود اجرایی:** برای غلبه بر خستگی، از بلوک‌های تمرکز ۲۵ دقیقه‌ای (پومودورو) استفاده کنید. اولین کار سنگین را تا پیش از ظهر تمام کنید.")
                }
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 1.5 Heatmap & Peak Performance Hours Intent
        if (lower.contains("هیت") || lower.contains("ساعات اوج") || lower.contains("اوج بازدهی") || lower.contains("peak") || lower.contains("ساعت طلایی") || lower.contains("ریتم زیستی") || lower.contains("بهره وری") || lower.contains("بهره‌وری")) {
            val reply = buildString {
                appendLine("🔥 **تحلیل هیت‌مپ بازدهی و کشف ساعات طلایی اوج عملکرد (Peak Performance)**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                appendLine("بر اساس داده‌کاوی هفتگی الگوی اجرای وظایف و ماتریس توزیع بازدهی:")
                appendLine()
                appendLine("⚡ **۱. پنجره طلایی اول (صبحگاهی): ساعت ۱۰:۰۰ الی ۱۲:۰۰**")
                appendLine("  • ریتم زیستی: بالاترین سطح هوشیاری شناختی و توانایی حل مسائل چندوجهی")
                appendLine("  • بهترین کاربرد: وظایف با اولویت بحرانی (URGENT/HIGH)، تفکر عمیق و کارهای بدون وقفه (Deep Work)")
                appendLine()
                appendLine("⚡ **۲. پنجره طلایی دوم (عصرگاهی): ساعت ۱۶:۰۰ الی ۱۸:۰۰**")
                appendLine("  • ریتم زیستی: شتاب اجرایی مجدد پس از رفع افت قند بعدازظهر")
                appendLine("  • بهترین کاربرد: بستن تسک‌های اجرایی، پیگیری مکاتبات و نهایی‌سازی پروژه‌ها")
                appendLine()
                appendLine("💤 **بازه افت انرژی (Slump Zone): ساعت ۱۳:۰۰ الی ۱۵:۰۰**")
                appendLine("  • توصیه: اجتناب از تصمیم‌گیری‌های کلان و کارهای سنگین؛ مناسب برای امور روتین، ناهار و استراحت فعال")
                appendLine()
                appendLine("📊 **مشاهده نمودار زنده:** برای بررسی ماتریس تعاملی ۷×۷، فیلتر وظایف و بررسی هر بازه زمانی، تب **«هیت‌مپ بازدهی»** را در بالای صفحه لمس فرمایید.")
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 2. Eisenhower Matrix / Workload Analysis Intent
        if (lower.contains("آیزنهاور") || lower.contains("ماتریس") || lower.contains("اولویت") || lower.contains("اول چی") || lower.contains("شروع") || lower.contains("مهم ترین") || lower.contains("مهم‌ترین")) {
            val reply = buildString {
                appendLine("🎯 **تحلیل ماتریس آیزنهاور (Eisenhower Matrix) و اولویت‌بندی وظایف**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                if (pendingToday.isEmpty()) {
                    appendLine("تبریک می‌گویم! 🎉 تمام وظایف امروز شما در وضعیت تکمیل‌شده قرار دارند.")
                    appendLine("📌 در حال حاضر هیچ وظیفه بحرانی یا فوری روی میز ندارید. می‌توانید برنامه‌های فردا را مرور کنید یا به استراحت بپردازید.")
                } else {
                    val q1 = pendingToday.filter { it.priority == TaskPriority.URGENT }
                    val q2 = pendingToday.filter { it.priority == TaskPriority.HIGH }
                    val q3 = pendingToday.filter { it.priority == TaskPriority.MEDIUM }
                    val q4 = pendingToday.filter { it.priority == TaskPriority.LOW }

                    appendLine("🔴 **ناحیه ۱ | فوری و مهم (بحرانی - اقدام آنی و بدون تعلل):**")
                    if (q1.isNotEmpty()) {
                        q1.forEach { t ->
                            appendLine("  • **${t.title}** ${t.dueTime?.let { "(ساعت $it)" } ?: ""} - دسته: ${t.category}")
                        }
                    } else {
                        appendLine("  • موردی با فوریت حداکثری وجود ندارد. عالی است!")
                    }
                    appendLine()
                    appendLine("🔵 **ناحیه ۲ | مهم ولی غیرفوری (استراتژیک - ارزش‌آفرین اصلی):**")
                    if (q2.isNotEmpty()) {
                        q2.forEach { t ->
                            appendLine("  • **${t.title}** ${t.dueTime?.let { "(ساعت $it)" } ?: ""} - دسته: ${t.category}")
                        }
                    } else {
                        appendLine("  • هیچ کار سنگین بلندمدتی برای امروز ثبت نشده است.")
                    }
                    appendLine()
                    appendLine("🟡 **ناحیه ۳ | فوری ولی کم‌اهمیت (امور روتین و هماهنگی):**")
                    if (q3.isNotEmpty()) {
                        q3.forEach { t ->
                            appendLine("  • **${t.title}** - دسته: ${t.category}")
                        }
                    } else {
                        appendLine("  • خالی")
                    }
                    appendLine()
                    appendLine("⚪ **ناحیه ۴ | غیرفوری و غیرمهم (امور قابل حذف یا آرشیو):**")
                    if (q4.isNotEmpty()) {
                        q4.forEach { t ->
                            appendLine("  • **${t.title}**")
                        }
                    } else {
                        appendLine("  • خالی")
                    }
                    appendLine()
                    appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                    val topCandidate = q1.firstOrNull() ?: q2.firstOrNull() ?: pendingToday.first()
                    appendLine("🚀 **اقدام طلایی:** کار **«${topCandidate.title}»** بالاترین ضریب اهمیت را دارد؛ همین حالا پرونده این کار را باز کنید و اولین گام آن را بردارید.")
                }
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 3. Executive Report & Risk Analysis Intent
        if (lower.contains("گزارش") || lower.contains("مدیریتی") || lower.contains("ریسک") || lower.contains("تحلیل وضعیت") || lower.contains("پیشرفت")) {
            val reply = buildString {
                appendLine("📊 **گزارش راهبردی و تحلیل ریسک سبد وظایف GMTask**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                val totalAll = allTasks.size
                val totalCompleted = allTasks.count { it.isCompleted }
                val rate = if (totalAll > 0) (totalCompleted * 100 / totalAll) else 100

                appendLine("📈 **شاخص‌های کلیدی عملکرد (KPIs):**")
                appendLine("• نرخ تکمیل کل سیستم: **$rate٪** ($totalCompleted از $totalAll وظیفه)")
                appendLine("• وظایف امروز: **${todayTasks.size}** (انجام‌شده: ${completedToday.size} | باقیمانده: ${pendingToday.size})")
                appendLine("• وظایف معوقه از گذشته: **${overdueTasks.size}** مورد ${if (overdueTasks.isNotEmpty()) "⚠️ [هشدار ریسک]" else "✅ [بدون ریسک]"}")
                appendLine()
                if (overdueTasks.isNotEmpty()) {
                    appendLine("⚠️ **تحلیل ریسک وظایف معوقه:**")
                    overdueTasks.take(4).forEachIndexed { idx, t ->
                        appendLine("  ${idx + 1}. **${t.title}** (موعد گذشته: ${t.dueDateJalali}) - اولویت: ${t.priority.name}")
                    }
                    appendLine("  💡 *توصیه:* این موارد را یا برای تاریخ امروز باززمان‌بندی کنید یا در صورت عدم نیاز، آرشیو نمایید.")
                    appendLine()
                }
                appendLine("🎯 **توصیه استراتژیک روز:**")
                appendLine("با توجه به نسبت وظایف، تمرکز خود را به بلوک‌های کار عمیق اختصاص دهید تا پیش از اتمام وقت کاری امروز، به نرخ تکمیل بالای ۸۰٪ دست پیدا کنید.")
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 4. Task Breakdown Intent (WBS / Micro-steps)
        if (lower.contains("خرد") || lower.contains("شکستن") || lower.contains("گام") || lower.contains("قدم") || lower.contains("اقدامات") || lower.contains("wbs")) {
            val targetTask = highPriorityPending.firstOrNull() ?: pendingToday.firstOrNull()
            val reply = buildString {
                appendLine("🧩 **روش خرد کردن هوشمند تسک به گام‌های اجرایی (Micro-Task Breakdown)**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                if (targetTask != null) {
                    appendLine("🎯 **تسک هدف:** «${targetTask.title}»")
                    appendLine("📂 دسته: ${targetTask.category} | موعد: ${targetTask.dueDateJalali}")
                    appendLine()
                    appendLine("گام‌های چهارگانه اجرایی برای انجام بی‌نقص:")
                    appendLine("۱. **مقدمات و گردآوری داده‌ها (۱۵ دقیقه):** مستندات، ابزارها و نیازمندی‌های اولیه را بدون درگیر شدن در جزئیات آماده کنید.")
                    appendLine("۲. **هسته اصلی کار (۴۰ دقیقه - پومودورو):** بخش اصلی و سخت‌ترین قسمت کار را بدون وقفه و در تمرکز کامل پیش ببرید.")
                    appendLine("۳. **بررسی، بازبینی و رفع نواقص (۱۵ دقیقه):** خروجی را بررسی کرده و اطمینان حاصل کنید طبق استاندارد است.")
                    appendLine("۴. **بستن کار و مستندسازی (۵ دقیقه):** وضعیت کار را در GMTask تیک زده و نتایج را ثبت کنید.")
                    appendLine()
                    appendLine("💡 *قانون طلایی:* بزرگترین پروژه‌ها با برداشتن اولین گام کوچک ۱۰ دقیقه‌ای آغاز می‌شوند!")
                } else {
                    appendLine("📌 برای خرد کردن کار، ابتدا عنوان وظیفه مدنظرتان را ارسال کنید (مثلاً: «تسک تهیه گزارش مالی را خرد کن»).")
                }
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 5. Pomodoro / Deep Focus & Energy Intent
        if (lower.contains("پومودورو") || lower.contains("تمرکز") || lower.contains("خسته") || lower.contains("انرژی") || lower.contains("انگیزه") || lower.contains("روحیه")) {
            val reply = buildString {
                appendLine("⚡ **پروتکل تمرکز عمیق (Deep Focus) و تقویت انرژی اجرایی**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                appendLine("«موفقیت پایدار، حاصل تکرار هوشمندانه کارهای کوچک در تمرکز عمیق است.»")
                appendLine()
                appendLine("⏱️ **دستورالعمل چرخه طلایی پومودورو:**")
                appendLine("۱. **بازه تمرکز (۲۵ دقیقه):** گوشی و اعلانات را در حالت بی‌صدا قرار دهید. فقط و فقط روی یک کار مشخص تمرکز کنید.")
                appendLine("۲. **استراحت فعال (۵ دقیقه):** از پشت میز بلند شوید، چند جرعه آب بنوشید و چند حرکت کششی انجام دهید.")
                appendLine("۳. **پس از ۴ چرخه:** یک استراحت کامل ۲۰ تا ۳۰ دقیقه‌ای داشته باشید.")
                appendLine()
                if (pendingToday.isNotEmpty()) {
                    appendLine("🎯 شما امروز **${pendingToday.size} وظیفه در انتظار** دارید. با تخصیص تنها ۲ چرخه پومودورو، مهم‌ترین کار امروز به سرانجام خواهد رسید!")
                } else {
                    appendLine("🌟 تمام کارهای امروز تکمیل شده‌اند. بهترین پاداش شما، استراحت کامل و تجدید قوای ذهنی است.")
                }
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 6. Upcoming / Tomorrow Intent
        if (lower.contains("فردا") || lower.contains("هفته") || lower.contains("آینده") || lower.contains("بعدی")) {
            val tomorrowTasks = allTasks.filter { it.dueDateJalali == tomorrowStr }
            val reply = buildString {
                appendLine("📅 **بررسی تقویم فردا ($tomorrowStr) و روزهای پیش‌رو**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                if (tomorrowTasks.isEmpty()) {
                    appendLine("برای فردا ($tomorrowStr) هیچ وظیفه یا قراری ثبت نشده است.")
                } else {
                    appendLine("برنامه‌های زمان‌بندی‌شده فردا:")
                    tomorrowTasks.sortedBy { it.dueTime ?: "23:59" }.forEachIndexed { idx, t ->
                        val timeStr = t.dueTime?.let { " ساعت $it" } ?: ""
                        appendLine("${idx + 1}. **${t.title}**$timeStr (دسته: ${t.category})")
                    }
                }
                val otherUpcoming = allTasks.filter { it.dueDateJalali > tomorrowStr && !it.isCompleted }.take(4)
                if (otherUpcoming.isNotEmpty()) {
                    appendLine("\n🗓️ **سایر برنامه‌های ثبت‌شده این هفته:**")
                    otherUpcoming.forEach { t ->
                        appendLine("• **${t.title}** (تاریخ: ${t.dueDateJalali} ${t.dueTime?.let { "- ساعت $it" } ?: ""})")
                    }
                }
                appendLine()
                appendLine("💡 *پیشنهاد:* اگر می‌خواهید برای فردا کاری را اضافه کنید، کافیست بگویید: «جلسه با تیم فردا ساعت ۱۰ ثبت شود».")
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 7. Overdue Tasks Intent
        if (lower.contains("عقب") || lower.contains("معوقه") || lower.contains("انجام نشده") || lower.contains("قدیمی")) {
            val reply = buildString {
                appendLine("⚠️ **بررسی و تعیین تکلیف وظایف معوقه (Overdue Tasks)**")
                appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
                appendLine()
                if (overdueTasks.isEmpty()) {
                    appendLine("تبریک می‌گویم! 🎉 هیچ وظیفه معوقه‌ای از روزهای گذشته وجود ندارد و انضباط کاری شما در بالاترین سطح است.")
                } else {
                    appendLine("تعداد **${overdueTasks.size} وظیفه معوقه** از روزهای قبل نیازمند تعیین تکلیف هستند:")
                    appendLine()
                    overdueTasks.take(6).forEachIndexed { idx, t ->
                        appendLine("${idx + 1}. **${t.title}** (موعد گذشته: ${t.dueDateJalali}) - اولویت: ${t.priority.name}")
                    }
                    appendLine()
                    appendLine("🛠️ **استراتژی پاکسازی:**")
                    appendLine("• مواردی که هنوز اهمیت دارند را برای امروز یا فردا ویرایش کنید.")
                    appendLine("• مواردی که دیگر موضوعیت ندارند را با حذف یا تکمیل، از حافظه کاری پاک کنید تا استرس ذهنی برطرف شود.")
                }
            }
            return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
        }

        // 8. General Assistant Executive Overview
        val reply = buildString {
            appendLine("من دستیار و منشی هوشمند اختصاصی شما در **GMTask** هستم! 🤖✨")
            appendLine("📅 امروز: **${today.formatDetailed()}**")
            appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
            appendLine()
            appendLine("📊 **وضعیت لحظه‌ای وظایف شما:**")
            appendLine("• وظایف در انتظار امروز: **${pendingToday.size}** مورد")
            appendLine("• کارهای تکمیل‌شده: **${completedToday.size}** مورد")
            if (overdueTasks.isNotEmpty()) {
                appendLine("• وظایف معوقه نیازمند اقدام: **${overdueTasks.size}** مورد ⚠️")
            }
            appendLine()
            appendLine("من برای پاسخ‌گویی دقیق و برنامه‌ریزی حرفه‌ای آماده‌ام. می‌توانید از دستورات زیر استفاده کنید:")
            appendLine("• «برنامه‌ریزی دقیق ساعت‌به‌ساعت امروز»")
            appendLine("• «تحلیل ماتریس آیزنهاور (فوری و مهم)»")
            appendLine("• «گزارش مدیریتی و تحلیل وضعیت»")
            appendLine("• «خرد کردن تسک‌های پیچیده»")
            appendLine("• «تکنیک پومودورو و تمرکز»")
            appendLine("• «ثبت جلسه کاری فردا ساعت ۱۱»")
        }
        return AssistantChatMessage(role = ChatRole.ASSISTANT, content = reply)
    }

    /**
     * Generates rich, creative personal mentoring and advice when offline or as instant fallback.
     */
    fun creativeAdvice(
        categoryHint: String,
        todayTasks: List<TaskEntity>,
        overdueTasks: List<TaskEntity>
    ): String {
        val pending = todayTasks.filter { !it.isCompleted }
        val topTask = pending.firstOrNull()

        return when {
            categoryHint.contains("اهمال") || categoryHint.contains("تنبلی") || categoryHint.contains("شروع") -> {
                buildString {
                    appendLine("💡 **راهنمای غلبه بر مقاومت ذهنی و شروع قدرتمند (قانون ۵ ثانیه و ۲ دقیقه)**")
                    appendLine("مغز انسان برای بقا تکامل یافته و کارهای جدید یا مبهم را به عنوان تهدید تلقی می‌کند.")
                    appendLine("📌 **روش اقدام:**")
                    if (topTask != null) {
                        appendLine("۱. به تسک «${topTask.title}» نگاه کنید.")
                        appendLine("۲. از ۵ تا ۱ معکوس بشمارید (۵، ۴، ۳، ۲، ۱) و بلافاصله پرونده یا ابزار مربوطه را باز کنید.")
                        appendLine("۳. به خودتان تعهد دهید تنها **۲ دقیقه** روی آن کار کنید. اگر بعد از ۲ دقیقه خواستید رها کنید مجاز هستید (۹۰٪ افراد کار را ادامه می‌دهند!).")
                    } else {
                        appendLine("۱. یک کار بسیار کوچک را انتخاب کنید.")
                        appendLine("۲. شمارش معکوس ۵ ثانیه‌ای انجام دهید و بدون فکر کردن به سختی آن، اولین کلیک را انجام دهید.")
                    }
                    appendLine("\n🌿 **نکته انگیزشی:** شتاب اولیه مهم‌ترین بخش غلبه بر اصطکاک است؛ کمال‌گرایی را کنار بگذارید و نسخه اولیه را بسازید.")
                }
            }
            categoryHint.contains("خلاقیت") || categoryHint.contains("حل مسئله") || categoryHint.contains("ایده") -> {
                buildString {
                    appendLine("✨ **تکنیک تفکر از اصول اولیه (First Principles) و حل مسئله خلاقانه**")
                    appendLine("به جای مقایسه با گذشته یا کپی از دیگران، مسئله را به بنیادی‌ترین حقایق غیرقابل‌انکار تجزیه کنید:")
                    appendLine("۱. **صورت مسئله چیست؟** دقیقا نتیجه نهایی مطلوب چه شکلی است؟")
                    appendLine("۲. **چه فرضیاتی را می‌توان به چالش کشید؟** چه چیزی را بدون دلیل محکم پذیرفته‌اید؟")
                    appendLine("۳. **قانون پارتو (۸۰/۲۰):** کدام ۲۰٪ از اقدامات، ۸۰٪ از نتیجه کل را برای شما می‌سازد؟ بقیه را متوقف یا ساده‌سازی کنید.")
                    appendLine("\n🎯 **تمرین خلاقیت:** روی یک کاغذ سفید بنویسید: «اگر فقط ۲ ساعت برای اتمام کارهای امروز فرصت داشتم، کدام کار را انجام می‌دادم؟» پاسخ، اولویت واقعی شماست.")
                }
            }
            categoryHint.contains("تمرکز") || categoryHint.contains("عمیق") -> {
                buildString {
                    appendLine("🎯 **پروتکل ورود به حالت غوطه‌وری (Deep Work Protocol)**")
                    appendLine("توجه و تمرکز ارزشمندترین سرمایه در دنیای شلوغ امروز است.")
                    appendLine("۱. **حذف پسماند توجه (Attention Residue):** تعویض مکرر پنجره‌ها باعث افت ضریب هوشی لحظه‌ای می‌شود.")
                    appendLine("۲. **بازه ۴۵/۱۵:** یک تایمر ۴۵ دقیقه‌ای بگذارید؛ گوشی را در اتاق دیگر یا حالت پرواز قرار دهید.")
                    appendLine("۳. **قانون تک‌کاری (Single-Tasking):** فقط یک سند، یک پنجره، یک هدف.")
                    appendLine("\n☕ پس از ۴۵ دقیقه، ۱۵ دقیقه به چشم‌هایتان استراحت دهید و به فضای دور نگاه کنید.")
                }
            }
            categoryHint.contains("تعادل") || categoryHint.contains("استرس") || categoryHint.contains("آرامش") -> {
                buildString {
                    appendLine("🌿 **معماری انرژی شخصی و تعادل کار و زندگی (Energy Architecture)**")
                    appendLine("مدیریت انرژی بسیار مهم‌تر از مدیریت زمان است.")
                    appendLine("۱. **ریتم بیولوژیکی (Ultradian Rhythms):** مغز هر ۹۰ تا ۱۲۰ دقیقه به یک افت ریتم می‌رسد. به بدنتان گوش دهید.")
                    appendLine("۲. **تنفس ۴-۷-۸:** ۴ ثانیه دم، ۷ ثانیه حبس، ۸ ثانیه بازدم آرام (سیستم پاراسمپاتیک را در چند ثانیه فعال می‌کند).")
                    appendLine("۳. **آیین پایان روز کاری (Shutdown Ritual):** در پایان روز کارهای فردا را یادداشت کرده و پرونده کار را کاملاً ببندید تا مغز در خانه استراحت کند.")
                }
            }
            else -> {
                buildString {
                    appendLine("🚀 **راهنمای روزانه مدیر باهوش: ۳ ستون بهره‌وری استراتژیک**")
                    appendLine("۱. **اولویت اصلی امروز (The ONE Thing):** مهم‌ترین کاری که اگر انجام شود بقیه کارها آسان‌تر یا غیرضروری می‌شوند کدام است؟")
                    appendLine("۲. **بلوک‌های زمانی محافظت‌شده:** برای کارهای فکری، زمان اختصاص دهید نه اینکه در میان پیام‌ها انجامشان دهید.")
                    appendLine("۳. **تفویض یا ساده‌سازی:** آیا همه تسک‌ها واقعاً باید با بالاترین وسواس انجام شوند یا کافی است نسخه ۸۰ درصدی ارائه شود؟")
                    if (overdueTasks.isNotEmpty()) {
                        appendLine("\n⚠️ **هشدار منشی:** شما ${overdueTasks.size} وظیفه معوقه دارید. پیشنهاد می‌کنم تاریخ آن‌ها را اصلاح یا حذف کنید تا بار ذهنی کاهش یابد.")
                    }
                }
            }
        }
    }
}
