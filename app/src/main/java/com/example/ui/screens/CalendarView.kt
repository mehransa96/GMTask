package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendar.CalendarOccasion
import com.example.calendar.JalaliCalendar
import com.example.calendar.JalaliDate
import com.example.calendar.OccasionType
import com.example.calendar.PersianOccasionsRepository
import com.example.ui.util.rememberAppHaptic

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun CalendarView(
    persianDigits: Boolean = false,
    initialDate: JalaliDate = JalaliCalendar.now()
) {
    val haptic = rememberAppHaptic()
    val today = remember { JalaliCalendar.now() }
    var selectedDate by remember { mutableStateOf(initialDate) }
    var viewYear by remember { mutableStateOf(initialDate.year) }
    var viewMonth by remember { mutableStateOf(initialDate.month) }

    LaunchedEffect(Unit) {
        haptic.onOpenCalendar()
    }

    // Number of days in this Jalali month
    val daysInMonth = remember(viewYear, viewMonth) {
        JalaliCalendar.getDaysInJalaliMonth(viewYear, viewMonth)
    }

    // First day of month weekday index (0 = شنبه, ..., 6 = جمعه)
    val firstDayWeekdayIndex = remember(viewYear, viewMonth) {
        JalaliCalendar.getDayOfWeekIndex(JalaliDate(viewYear, viewMonth, 1))
    }

    // Day details for the currently selected date
    val dayDetails = remember(selectedDate) {
        PersianOccasionsRepository.getDayDetails(selectedDate)
    }

    // All occasions for the current month view
    val monthOccasions = remember(viewMonth) {
        PersianOccasionsRepository.getAllOccasionsForMonth(viewMonth)
    }

    val isLeapYear = remember(viewYear) {
        JalaliCalendar.isLeapJalaliYear(viewYear)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("persian_calendar_screen")
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Month Navigation Header Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calendar_month_header"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                haptic.onLightTick()
                                if (viewMonth == 12) {
                                    viewMonth = 1
                                    viewYear++
                                } else {
                                    viewMonth++
                                }
                            },
                            modifier = Modifier.testTag("calendar_btn_next_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "ماه بعد",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${JalaliCalendar.MONTH_NAMES[viewMonth - 1]} ${if (persianDigits) JalaliCalendar.toPersianDigits(viewYear.toString()) else viewYear}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = dayDetails.season,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "•",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${dayDetails.zodiacSymbol} ${dayDetails.zodiacSign}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                haptic.onLightTick()
                                if (viewMonth == 1) {
                                    viewMonth = 12
                                    viewYear--
                                } else {
                                    viewMonth--
                                }
                            },
                            modifier = Modifier.testTag("calendar_btn_prev_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "ماه قبل",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.padding(2.dp)
                        ) {
                            Text(
                                text = if (isLeapYear) "سال کبیسه (۳۶۶ روز)" else "سال عادی (۳۶۵ روز)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                haptic.onLightTick()
                                viewYear = today.year
                                viewMonth = today.month
                                selectedDate = today
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                            modifier = Modifier.testTag("calendar_btn_today")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Today,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "امروز",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // 2. Month Grid Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calendar_grid_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // Weekday headers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        JalaliCalendar.SHORT_WEEKDAY_NAMES.forEachIndexed { index, name ->
                            val isFriday = index == 6
                            Text(
                                text = name,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isFriday) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    Spacer(modifier = Modifier.height(10.dp))

                    // Calendar Days Grid
                    val totalCells = firstDayWeekdayIndex + daysInMonth
                    val rows = (totalCells + 6) / 7

                    for (row in 0 until rows) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            for (col in 0 until 7) {
                                val cellIndex = row * 7 + col
                                val dayNumber = cellIndex - firstDayWeekdayIndex + 1

                                if (dayNumber in 1..daysInMonth) {
                                    val cellDate = JalaliDate(viewYear, viewMonth, dayNumber)
                                    val isSelected = cellDate == selectedDate
                                    val isCurrentDay = cellDate == today
                                    val isFriday = col == 6
                                    val dayOccasions = remember(viewMonth, dayNumber) {
                                        PersianOccasionsRepository.getOccasionsForDate(viewMonth, dayNumber)
                                    }
                                    val isHoliday = isFriday || dayOccasions.any { it.isHoliday }
                                    val hasOccasion = dayOccasions.isNotEmpty()

                                    val cellBorder = when {
                                        isSelected && isHoliday -> BorderStroke(2.dp, Color(0xFFFCA5A5))
                                        isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primaryContainer)
                                        isHoliday -> BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f))
                                        isCurrentDay -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                        else -> null
                                    }

                                    val cellBackground = when {
                                        isSelected && isHoliday -> Color(0xFFDC2626)
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        isHoliday -> Color(0xFFEF4444).copy(alpha = 0.18f)
                                        isCurrentDay -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                        else -> Color.Transparent
                                    }

                                    val textColor = when {
                                        isSelected -> Color.White
                                        isHoliday -> Color(0xFFDC2626)
                                        isCurrentDay -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .then(
                                                if (cellBorder != null) Modifier.border(cellBorder, RoundedCornerShape(12.dp)) else Modifier
                                            )
                                            .background(cellBackground)
                                            .combinedClickable(
                                                onClick = {
                                                    haptic.onLightTick()
                                                    selectedDate = cellDate
                                                },
                                                onLongClick = {
                                                    haptic.onLongPress()
                                                    selectedDate = cellDate
                                                }
                                            )
                                            .testTag("cal_day_${dayNumber}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = if (persianDigits) JalaliCalendar.toPersianDigits(dayNumber.toString()) else dayNumber.toString(),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected || isCurrentDay || isHoliday) FontWeight.Bold else FontWeight.Normal,
                                                color = textColor
                                            )

                                            // Occasion indicator dots
                                            if (hasOccasion) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when {
                                                                isSelected -> Color.White
                                                                isHoliday -> Color(0xFFDC2626)
                                                                else -> MaterialTheme.colorScheme.tertiary
                                                            }
                                                        )
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    Spacer(modifier = Modifier.height(8.dp))

                    // Calendar Color Legend (راهنمای رنگ‌های تقویم)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Holiday Legend (Red)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFFEF4444).copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.6f)),
                                modifier = Modifier.size(13.dp)
                            ) {}
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "تعطیل رسمی / جمعه",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                                color = Color(0xFFEF4444)
                            )
                        }

                        // Selected Legend
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            ) {}
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "روز انتخابی",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        // Today Legend
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier.size(13.dp)
                            ) {}
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "امروز",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 3. Comprehensive Selected Day Details Card (کارت جامع اطلاعات و مشخصات روز انتخاب شده)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("day_details_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    // Header with Date & Holiday badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${dayDetails.dayOfWeek} ${dayDetails.jalaliDate.formatHuman(persianDigits)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "شناسنامه و مشخصات نجومی و تقویمی",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (dayDetails.isOfficialHoliday) Color(0xFFEF4444).copy(alpha = 0.15f) else Color(0xFF10B981).copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, if (dayDetails.isOfficialHoliday) Color(0xFFEF4444).copy(alpha = 0.4f) else Color(0xFF10B981).copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = if (dayDetails.isOfficialHoliday) "تعطیل رسمی" else "روز کاری / عادی",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (dayDetails.isOfficialHoliday) Color(0xFFEF4444) else Color(0xFF10B981),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    Spacer(modifier = Modifier.height(14.dp))

                    // Triple Date Equivalence (تبدیل تاریخ سه‌گانه)
                    Text(
                        text = "تبدیل تاریخ سه‌گانه:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DateBox(
                            label = "خورشیدی",
                            value = dayDetails.jalaliDate.formatNumeric(persianDigits),
                            modifier = Modifier.weight(1f)
                        )
                        DateBox(
                            label = "میلادی",
                            value = dayDetails.gregorianDateStr,
                            modifier = Modifier.weight(1f)
                        )
                        DateBox(
                            label = "قمری",
                            value = dayDetails.hijriDateStr,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Annual & Seasonal Progress Metrics
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricBadge(
                            title = "روز در سال",
                            value = "روز ${if (persianDigits) JalaliCalendar.toPersianDigits(dayDetails.dayOfYear.toString()) else dayDetails.dayOfYear}",
                            icon = Icons.Default.Event,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBadge(
                            title = "تا پایان سال",
                            value = "${if (persianDigits) JalaliCalendar.toPersianDigits(dayDetails.daysRemaining.toString()) else dayDetails.daysRemaining} روز",
                            icon = Icons.Default.Celebration,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 4. Occasions on Selected Day (مناسبت‌ها و رویدادهای روز انتخابی)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("selected_day_occasions_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Celebration,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "مناسبت‌ها و رویدادهای ${dayDetails.jalaliDate.formatHuman(persianDigits)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (dayDetails.occasions.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "برای این روز مناسبت یا رویداد رسمی خاصی ثبت نشده است.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            dayDetails.occasions.forEach { occasion ->
                                OccasionItemRow(occasion = occasion)
                            }
                        }
                    }
                }
            }
        }

        // 5. Month-at-a-glance: All Occasions for Current Month (رویدادها و مناسبت‌های ماه جاری)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("month_occasions_overview_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Event,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "همه مناسبت‌های ماه ${JalaliCalendar.MONTH_NAMES[viewMonth - 1]}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "${if (persianDigits) JalaliCalendar.toPersianDigits(monthOccasions.size.toString()) else monthOccasions.size} رویداد",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (monthOccasions.isEmpty()) {
                        Text(
                            text = "مناسبتی در این ماه ثبت نشده است.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            monthOccasions.forEach { (day, occasions) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                        .clickable {
                                            selectedDate = JalaliDate(viewYear, viewMonth, day)
                                        }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Day Badge
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (occasions.any { it.isHoliday }) Color(0xFFEF4444).copy(alpha = 0.15f) else MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = if (persianDigits) JalaliCalendar.toPersianDigits(day.toString()) else day.toString(),
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (occasions.any { it.isHoliday }) Color(0xFFEF4444) else MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        occasions.forEach { occ ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "• ${occ.title}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (occ.isHoliday) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (occ.isHoliday) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurface
                                                )
                                                if (occ.isHoliday) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = Color(0xFFEF4444).copy(alpha = 0.15f)
                                                    ) {
                                                        Text(
                                                            text = "تعطیل",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color(0xFFEF4444),
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom space
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
fun DateBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun MetricBadge(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun OccasionItemRow(occasion: CalendarOccasion) {
    val icon = when (occasion.type) {
        OccasionType.OFFICIAL_HOLIDAY -> Icons.Default.EventBusy
        OccasionType.NATIONAL -> Icons.Default.Flag
        OccasionType.RELIGIOUS -> Icons.Default.Celebration
        OccasionType.INTERNATIONAL -> Icons.Default.Public
        OccasionType.HISTORIC -> Icons.Default.HistoryEdu
    }

    val typeLabel = when (occasion.type) {
        OccasionType.OFFICIAL_HOLIDAY -> "تعطیل رسمی"
        OccasionType.NATIONAL -> "ملی و باستانی"
        OccasionType.RELIGIOUS -> "مذهبی"
        OccasionType.INTERNATIONAL -> "بین‌المللی"
        OccasionType.HISTORIC -> "فرهنگی و تاریخی"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (occasion.isHoliday) Color(0xFFEF4444).copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, if (occasion.isHoliday) Color(0xFFEF4444).copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (occasion.isHoliday) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = occasion.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (occasion.isHoliday) FontWeight.Bold else FontWeight.Medium,
                    color = if (occasion.isHoliday) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = typeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
