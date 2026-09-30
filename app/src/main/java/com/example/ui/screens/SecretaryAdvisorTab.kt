package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TaskEntity
import com.example.ui.components.ContextAwareAdviceSection
import com.example.ui.components.ContextualAdvice
import com.example.ui.theme.*
import androidx.compose.ui.res.stringResource
import com.example.R

data class MentalFramework(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val color: Color,
    val coreIdea: String,
    val actionSteps: List<String>
)

/**
 * Dedicated tab for Personal Mentor & Creative Advisor.
 * Provides context-aware recommendations, creative problem-solving techniques,
 * and direct AI-powered mentoring tailored to the user's live tasks.
 *
 * Created by Mehran Sabzali - GMTask
 */
@Composable
fun SecretaryAdvisorTab(
    allTasks: List<TaskEntity>,
    todayTasks: List<TaskEntity>,
    onAdviceAction: (ContextualAdvice) -> Unit,
    onRequestAiAdvice: (String, (String) -> Unit) -> Unit,
    onSendToChat: (String) -> Unit,
    isAiThinking: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var selectedCategory by remember { mutableStateOf("ضد اهمال‌کاری و شروع سریع") }
    var aiAdviceResult by remember { mutableStateOf<String?>(null) }
    var expandedFrameworkTitle by remember { mutableStateOf<String?>(null) }

    val categories = listOf(
        "ضد اهمال‌کاری و شروع سریع",
        "تمرکز عمیق (Deep Work)",
        "ایده‌پردازی و حل مسئله خلاقانه",
        "تعادل کار و زندگی و ریکاوری"
    )

    val frameworks = listOf(
        MentalFramework(
            title = stringResource(R.string.secretary_advisor_tab_10),
            subtitle = stringResource(R.string.secretary_advisor_tab_11),
            icon = Icons.Default.Speed,
            color = LowEmerald,
            coreIdea = "اگر کاری کمتر از ۲ دقیقه طول می‌کشد، برنامه‌ریزی‌اش نکنید؛ همین حالا انجامش دهید. برای کارهای بزرگ، فقط ۲ دقیقه اول را متعهد شوید.",
            actionSteps = listOf(
                "یک کار کوچک یا مقدمه یک کار بزرگ را انتخاب کنید.",
                "بدون فکر به سختی مسیر، تایمر ۲ دقیقه‌ای بگیرید و کار را آغاز کنید.",
                "پس از ۲ دقیقه، ترشح دوپامین انگیزه لازم برای ادامه را تامین می‌کند."
            )
        ),
        MentalFramework(
            title = stringResource(R.string.secretary_advisor_tab_12),
            subtitle = stringResource(R.string.secretary_advisor_tab_13),
            icon = Icons.Default.Lightbulb,
            color = MaterialTheme.colorScheme.primary,
            coreIdea = "مسائل را به بنیادی‌ترین حقایق غیرقابل‌انکار تجزیه کنید و از نو راهکار بسازید، به جای اینکه از روش‌های مرسوم و ناکارآمد بقیه کپی کنید.",
            actionSteps = listOf(
                "صورت مسئله را روی کاغذ شفاف کنید: هدف نهایی دقیقاً چیست؟",
                "تمام فرضیات قدیمی را زیر سوال ببرید: چرا باید حتماً به این شکل انجام شود؟",
                "ساده‌ترین و کوتاه‌ترین مسیر ممکن برای رسیدن به خروجی را بازطراحی کنید."
            )
        ),
        MentalFramework(
            title = stringResource(R.string.secretary_advisor_tab_14),
            subtitle = stringResource(R.string.secretary_advisor_tab_15),
            icon = Icons.Default.FilterList,
            color = MediumAmber,
            coreIdea = "۸۰ درصد نتایج کلیدی شما از ۲۰ درصد مهم‌ترین وظایفتان حاصل می‌شود. بقیه ۸۰ درصد وظایف تنها ۲۰ درصد ارزش ایجاد می‌کنند.",
            actionSteps = listOf(
                "لیست امروز را بررسی کنید و ۱ یا ۲ کاری که بیشترین تغییر مثبت را رقم می‌زنند مشخص نمایید.",
                "ابتدا آن ۲ کار را به پایان برسانید، سپس سراغ کارهای اداری و کم‌اهمیت بروید.",
                "کارهایی که تاثیر پایینی دارند را بدون عذاب وجدان واگذار، ساده یا حذف کنید."
            )
        ),
        MentalFramework(
            title = stringResource(R.string.secretary_advisor_tab_16),
            subtitle = stringResource(R.string.secretary_advisor_tab_17),
            icon = Icons.Default.Spa,
            color = MaterialTheme.colorScheme.tertiary,
            coreIdea = "مغز انسان نمی‌تواند بیشتر از ۹۰ الی ۱۲۰ دقیقه تمرکز عمیق پیوسته داشته باشد. پس از هر بازه کار عمیق، یک ریکاوری واقعی ضروری است.",
            actionSteps = listOf(
                "بلوک‌های کاری ۴۵ تا ۹۰ دقیقه‌ای تنظیم کنید.",
                "در زمان استراحت، به نمایشگرها نگاه نکنید؛ چند قدم راه بروید و آب بنوشید.",
                "در پایان روز، آیین پایان کار (Shutdown Ritual) را برای استراحت شبانه اجرا کنید."
            )
        )
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // --- 1. Dynamic Context-Aware Advice Carousel ---
        item {
            Text(
                text = stringResource(R.string.secretary_advisor_tab_01),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            ContextAwareAdviceSection(
                allTasks = allTasks,
                todayTasks = todayTasks,
                onActionClick = onAdviceAction
            )
        }

        // --- 2. Interactive AI Creative Advisor Card ---
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_ai_creative_mentor")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Psychology,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.secretary_advisor_tab_02),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.secretary_advisor_tab_03),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.secretary_advisor_tab_04),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Category Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.take(2).forEach { cat ->
                            val isSelected = selectedCategory == cat
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat, fontSize = 11.sp) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                } else null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.drop(2).forEach { cat ->
                            val isSelected = selectedCategory == cat
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat, fontSize = 11.sp) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                } else null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Request Advice Button
                    Button(
                        onClick = {
                            onRequestAiAdvice(selectedCategory) { result ->
                                aiAdviceResult = result
                            }
                        },
                        enabled = !isAiThinking,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_request_creative_advice")
                    ) {
                        if (isAiThinking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.secretary_advisor_tab_05), fontSize = 12.sp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.secretary_advisor_tab_06), fontWeight = FontWeight.Bold)
                        }
                    }

                    // Render AI Advice Output Card
                    AnimatedVisibility(
                        visible = aiAdviceResult != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        aiAdviceResult?.let { adviceText ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 14.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Assistant,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.secretary_advisor_tab_07),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(
                                                onClick = {
                                                    clipboardManager.setText(AnnotatedString(adviceText))
                                                    Toast.makeText(context, "متن توصیه در کلیپ‌بورد کپی شد", Toast.LENGTH_SHORT).show()
                                                },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.ContentCopy,
                                                    contentDescription = stringResource(R.string.secretary_advisor_tab_18),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    onSendToChat("توصیه مشاور: $adviceText")
                                                    Toast.makeText(context, "به گفتگوی منشی اضافه شد", Toast.LENGTH_SHORT).show()
                                                },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Forum,
                                                    contentDescription = stringResource(R.string.secretary_advisor_tab_19),
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = adviceText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 22.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 3. Global Productivity Mental Frameworks ---
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AccountTree,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.secretary_advisor_tab_08),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        items(frameworks) { fw ->
            val isExpanded = expandedFrameworkTitle == fw.title
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        expandedFrameworkTitle = if (isExpanded) null else fw.title
                    }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = fw.color.copy(alpha = 0.15f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = fw.icon,
                                        contentDescription = null,
                                        tint = fw.color,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Column {
                                Text(
                                    text = fw.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = fw.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                expandedFrameworkTitle = if (isExpanded) null else fw.title
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = fw.coreIdea,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 20.sp,
                        fontSize = 12.sp
                    )

                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                            Text(
                                text = stringResource(R.string.secretary_advisor_tab_09),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = fw.color
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            fw.actionSteps.forEachIndexed { idx, step ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = fw.color.copy(alpha = 0.2f),
                                        modifier = Modifier.size(18.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = fw.color
                                            )
                                        }
                                    }
                                    Text(
                                        text = step,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        lineHeight = 18.sp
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
