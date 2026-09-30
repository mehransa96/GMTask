package com.example.ui.components

import androidx.compose.ui.res.stringResource
import com.example.R

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.JalaliCalendar
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.ui.theme.*
import java.util.Calendar

enum class AdviceCategory(
    val titleFa: String,
    /** Fixed semantic colour, or null to follow the theme (see [primaryColor]). */
    private val fixedColor: Color?,
    val icon: ImageVector
) {
    PEAK_FOCUS(
        "تمرکز عمیق (Deep Work)",
        null,
        Icons.Default.Bolt
    ),
    EAT_THE_FROG(
        "قورباغه را قورت بده",
        UrgentRed,
        Icons.Default.Psychology
    ),
    QUICK_MOMENTUM(
        "شتاب سریع (قانون ۲ دقیقه)",
        LowEmerald,
        Icons.Default.Speed
    ),
    RECOVERY_BALANCE(
        "ریکاوری و تعادل ذهنی",
        null,
        Icons.Default.Spa
    ),
    RISK_MITIGATION(
        "مدیریت ریسک و وظایف معوقه",
        HighOrange,
        Icons.Default.WarningAmber
    ),
    MASTERY_CELEBRATION(
        "تثبیت موفقیت روزانه",
        MediumAmber,
        Icons.Default.EmojiEvents
    );

    /** Accent of this category: semantic colours stay fixed, the others follow the theme. */
    val primaryColor: Color
        @Composable @ReadOnlyComposable
        get() = fixedColor ?: when (this) {
            RECOVERY_BALANCE -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.primary
        }
}

data class ContextualAdvice(
    val id: String,
    val category: AdviceCategory,
    val headline: String,
    val body: String,
    val actionableStep: String,
    val targetTask: TaskEntity? = null,
    val actionButtonText: String? = null,
    val actionType: AdviceActionType = AdviceActionType.NONE
)

enum class AdviceActionType {
    NONE,
    START_FOCUS,
    AI_BREAKDOWN,
    VIEW_EISENHOWER,
    SCHEDULE_POMODORO
}

/**
 * Dynamic Advice Engine that computes context-aware tips based on historical tasks & current time.
 */
object DynamicAdviceEngine {

    fun generateAdviceList(
        allTasks: List<TaskEntity>,
        todayTasks: List<TaskEntity>
    ): List<ContextualAdvice> {
        val list = mutableListOf<ContextualAdvice>()
        val cal = Calendar.getInstance()
        val currentHour = cal.get(Calendar.HOUR_OF_DAY)

        val pendingToday = todayTasks.filter { !it.isCompleted }
        val completedToday = todayTasks.filter { it.isCompleted }
        val totalAll = allTasks.size
        val totalCompletedAll = allTasks.count { it.isCompleted }
        val urgentPending = pendingToday.filter { it.priority == TaskPriority.URGENT }
        val highPending = pendingToday.filter { it.priority == TaskPriority.HIGH }

        val todayDateStr = JalaliCalendar.now().formatNumeric(false)
        val overdueTasks = allTasks.filter { !it.isCompleted && it.dueDateJalali < todayDateStr }

        // 1. Peak Window Strategy (10-12 or 16-18)
        if (currentHour in 9..12) {
            val topTask = urgentPending.firstOrNull() ?: highPending.firstOrNull() ?: pendingToday.firstOrNull()
            list.add(
                ContextualAdvice(
                    id = "peak_morning",
                    category = AdviceCategory.PEAK_FOCUS,
                    headline = "اکنون در اوج پنجره طلایی روز قرار دارید (ساعت ۱۰ الی ۱۲)",
                    body = "قشر پیش‌پیشانی مغز در حال حاضر بالاترین ظرفیت تمرکز و حل مسائل پیچیده را دارد. گوشی را سایلنت کنید و وارد بلوک ۴۵ دقیقه‌ای شوید.",
                    actionableStep = topTask?.let { "شروع فوری تسک «${it.title}» بدون چک کردن پیام‌ها" } ?: "یک کار استراتژیک برای این بازه انتخاب و اجرا کنید.",
                    targetTask = topTask,
                    actionButtonText = "شروع تمرکز عمیق",
                    actionType = AdviceActionType.START_FOCUS
                )
            )
        } else if (currentHour in 16..18) {
            val topTask = pendingToday.firstOrNull()
            list.add(
                ContextualAdvice(
                    id = "peak_afternoon",
                    category = AdviceCategory.PEAK_FOCUS,
                    headline = "شتاب عصرگاهی برای بستن پرونده‌های امروز",
                    body = "پنجره پربازده دوم روز آغاز شده است. بهترین زمان برای بستن پروژه‌های نیمه‌تمام و تحویل نتایج نهایی است.",
                    actionableStep = topTask?.let { "تکمیل کار «${it.title}» تا پیش از ساعت ۱۸" } ?: "بررسی لیست و بستن نهایی تسک‌های روز",
                    targetTask = topTask,
                    actionButtonText = "زمان‌بندی پومودورو",
                    actionType = AdviceActionType.SCHEDULE_POMODORO
                )
            )
        }

        // 2. Urgent / High Priority "Eat the Frog"
        if (urgentPending.isNotEmpty()) {
            val frog = urgentPending.first()
            list.add(
                ContextualAdvice(
                    id = "eat_frog",
                    category = AdviceCategory.EAT_THE_FROG,
                    headline = "تکنیک قورباغه را قورت بده: کار بحرانی روز",
                    body = "به تعویق انداختن کارهای سخت انرژی ذهنی را تخلیه می‌کند. همین حالا پرونده این کار مهم را باز کنید.",
                    actionableStep = "تنها ۲۰ دقیقه روی «${frog.title}» کار کنید؛ مقاومت ذهنی بعد از ۵ دقیقه اول از بین می‌رود.",
                    targetTask = frog,
                    actionButtonText = "خرد کردن تسک با AI",
                    actionType = AdviceActionType.AI_BREAKDOWN
                )
            )
        }

        // 3. Overdue tasks risk mitigation
        if (overdueTasks.isNotEmpty()) {
            val oldest = overdueTasks.first()
            list.add(
                ContextualAdvice(
                    id = "overdue_mitigation",
                    category = AdviceCategory.RISK_MITIGATION,
                    headline = "${overdueTasks.size} وظیفه معوقه نیازمند تعیین تکلیف",
                    body = "وظایف گذشته باعث بار شناختی ناخودآگاه می‌شوند. تصمیم بگیرید: یا تاریخ امروز را برای آن ثبت کنید، یا به فرد دیگری تفویض نمایید و یا حذف کنید.",
                    actionableStep = "تعیین تکلیف مورد «${oldest.title}» (موعد: ${oldest.dueDateJalali})",
                    targetTask = oldest,
                    actionButtonText = "تحلیل ماتریس آیزنهاور",
                    actionType = AdviceActionType.VIEW_EISENHOWER
                )
            )
        }

        // 4. Momentum Builder (Quick 2-minute rule)
        val lowPriorityPending = pendingToday.filter { it.priority == TaskPriority.LOW || it.priority == TaskPriority.MEDIUM }
        if (lowPriorityPending.isNotEmpty() && completedToday.isEmpty()) {
            val quickie = lowPriorityPending.first()
            list.add(
                ContextualAdvice(
                    id = "momentum_2min",
                    category = AdviceCategory.QUICK_MOMENTUM,
                    headline = "شتاب اولیه با قانون ۲ دقیقه‌ای دیوید آلن",
                    body = "برای راه‌اندازی چرخه ترشح دوپامین و شکستن مقاومت شروع، یکی از کارهای کوچک را در کمتر از چند دقیقه تمام کنید.",
                    actionableStep = "تیک زدن سریع تسک «${quickie.title}»",
                    targetTask = quickie,
                    actionButtonText = "شروع اقدام سریع",
                    actionType = AdviceActionType.START_FOCUS
                )
            )
        }

        // 5. Celebration of Daily Progress
        if (completedToday.size >= 3 || (todayTasks.isNotEmpty() && completedToday.size.toFloat() / todayTasks.size >= 0.7f)) {
            list.add(
                ContextualAdvice(
                    id = "celebration_streak",
                    category = AdviceCategory.MASTERY_CELEBRATION,
                    headline = "عملکرد درخشان امروز! (${completedToday.size} وظیفه تکمیل شد)",
                    body = "شما به نرخ بهره‌وری بالایی دست یافته‌اید. مغز برای یادگیری الگوهای موفق نیاز به ثبت پیروزی دارد. یک چای گرم یا پاداش کوچک به خود اختصاص دهید.",
                    actionableStep = "مرور دستاوردهای امروز و ثبت ۳ تسک کلیدی برای فردا",
                    actionButtonText = null,
                    actionType = AdviceActionType.NONE
                )
            )
        }

        // 6. Slump recovery advice (13-15)
        if (currentHour in 13..15) {
            list.add(
                ContextualAdvice(
                    id = "slump_recovery",
                    category = AdviceCategory.RECOVERY_BALANCE,
                    headline = "پنجره افت طبیعی ریتم شبانه‌روزی (Post-Lunch Dip)",
                    body = "در این بازه دمای مرکزی بدن افت می‌کند و تمرکز تحلیلی کاهش می‌یابد. از جلسات پرچالش پرهیز کنید.",
                    actionableStep = "پیاده‌روی کوتاه ۵ دقیقه‌ای، نوشیدن آب، و پاسخگویی به پیام‌های سبک",
                    actionButtonText = null,
                    actionType = AdviceActionType.NONE
                )
            )
        }

        // Default fallback if empty
        if (list.isEmpty()) {
            list.add(
                ContextualAdvice(
                    id = "default_planner",
                    category = AdviceCategory.PEAK_FOCUS,
                    headline = "مدیریت آگاهانه زمان با متد تایم‌باکسینگ (Timeboxing)",
                    body = "کارهایی که زمان مشخصی برای انجام ندارند معمولاً بر اساس قانون پارکینسون کش می‌آیند. برای هر تسک یک بازه ۳۰ دقیقه‌ای معین کنید.",
                    actionableStep = "تنظیم ساعت انجام برای وظایف امروز در بخش برنامه‌ریزی",
                    actionButtonText = "تنظیم زمان‌بندی",
                    actionType = AdviceActionType.START_FOCUS
                )
            )
        }

        return list
    }
}

/**
 * Dynamic Context-Aware Advice Cards Carousel / List
 */
@Composable
fun ContextAwareAdviceSection(
    allTasks: List<TaskEntity>,
    todayTasks: List<TaskEntity>,
    onActionClick: (ContextualAdvice) -> Unit,
    modifier: Modifier = Modifier
) {
    val adviceList = remember(allTasks, todayTasks) {
        DynamicAdviceEngine.generateAdviceList(allTasks, todayTasks)
    }

    var activeIndex by remember { mutableStateOf(0) }
    val currentAdvice = adviceList.getOrNull(activeIndex.coerceIn(0, adviceList.size - 1)) ?: return

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            // Tinted from the accent over the theme surface; the old fixed pastels left the
            // onSurface text nearly white-on-white in dark mode.
            containerColor = currentAdvice.category.primaryColor.copy(alpha = 0.10f).compositeOver(MaterialTheme.colorScheme.surface)
        ),
        border = BorderStroke(1.dp, currentAdvice.category.primaryColor.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row: Category Badge + Navigation arrows
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = currentAdvice.category.primaryColor.copy(alpha = 0.15f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = currentAdvice.category.icon,
                            contentDescription = null,
                            tint = currentAdvice.category.primaryColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = currentAdvice.category.titleFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = currentAdvice.category.primaryColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }

                // Carousel indicator & next button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.context_aware_advice_cards_01, activeIndex + 1, adviceList.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp
                    )

                    IconButton(
                        onClick = {
                            activeIndex = (activeIndex + 1) % adviceList.size
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NavigateNext,
                            contentDescription = stringResource(R.string.context_aware_advice_cards_02),
                            tint = currentAdvice.category.primaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Headline
            Text(
                text = currentAdvice.headline,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 22.sp
            )

            // Body text
            Text(
                text = currentAdvice.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 20.sp,
                fontSize = 12.sp
            )

            // Actionable step box
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DirectionsRun,
                        contentDescription = null,
                        tint = currentAdvice.category.primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.context_aware_advice_cards_03, currentAdvice.actionableStep),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 11.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            // Action Button (if available)
            currentAdvice.actionButtonText?.let { btnText ->
                Button(
                    onClick = { onActionClick(currentAdvice) },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = currentAdvice.category.primaryColor
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = btnText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
