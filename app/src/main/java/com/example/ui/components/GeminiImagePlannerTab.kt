package com.example.ui.components

import com.example.ai.AiErrors
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.UniversalAiClient
import com.example.util.ImageSampling
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import com.example.R

private const val MAX_INPUT_IMAGE_DIMENSION = 2048

@Composable
fun GeminiImagePlannerTab(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var promptInput by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var selectedInputImage by remember { mutableStateOf<Bitmap?>(null) }
    var generatedImage by remember { mutableStateOf<Bitmap?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) coroutineScope.launch {
            // Decoded off the main thread and downsampled: full-size camera photos could exhaust
            // memory, and the model does not need more than a couple of thousand pixels.
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = context.contentResolver
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = ImageSampling.sampleSize(bounds.outWidth, bounds.outHeight, MAX_INPUT_IMAGE_DIMENSION)
                    }
                    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                }.getOrNull()
            }
            if (bitmap != null) {
                selectedInputImage = bitmap
                statusMessage = "تصویر پایه برای ویرایش انتخاب شد."
            } else {
                statusMessage = "بارگذاری تصویر ممکن نشد. تصویر دیگری را امتحان کنید."
            }
        }
    }

    val presetPrompts = listOf(
        "یک پوستر دیواری انگیزشی و مدرن برای برنامه‌ریزی روزانه با تم آبی و زمردی",
        "نقشه ذهنی چارت زمان‌بندی پروژه تولید نرم‌افزار در ۴ مرحله با آیکون‌های مینیمال",
        "تصویرسازی مفهومی هدف‌گذاری شغلی و تمرکز عمیق روی صفحه لپ‌تاپ در فضای آرام",
        "اینفوگرافیک زیبا برای عادات مفید روزانه مانند ورزش، مطالعه و کار عمیق"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.gemini_image_planner_tab_01),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.gemini_image_planner_tab_02),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Image Selection Row for Editing
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.gemini_image_planner_tab_03),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )

            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 34.dp).testTag("select_base_image_button")
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (selectedInputImage != null) stringResource(R.string.gemini_image_planner_tab_12) else stringResource(R.string.gemini_image_planner_tab_13), fontSize = 11.5.sp)
            }
        }

        selectedInputImage?.let { inputBmp ->
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Image(
                    bitmap = inputBmp.asImageBitmap(),
                    contentDescription = stringResource(R.string.gemini_image_planner_tab_09),
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Text(stringResource(R.string.gemini_image_planner_tab_04), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                IconButton(onClick = { selectedInputImage = null }) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.gemini_image_planner_tab_10), tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.gemini_image_planner_tab_05),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(presetPrompts) { preset ->
                FilterChip(
                    selected = promptInput == preset,
                    onClick = { promptInput = preset },
                    label = { Text(preset.take(30) + "...", fontSize = 11.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = promptInput,
            onValueChange = { promptInput = it },
            label = { Text(if (selectedInputImage != null) stringResource(R.string.gemini_image_planner_tab_14) else stringResource(R.string.gemini_image_planner_tab_15)) },
            placeholder = { Text(stringResource(R.string.gemini_image_planner_tab_06)) },
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .testTag("gemini_image_prompt_input"),
            maxLines = 4
        )

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                if (promptInput.isNotBlank()) {
                    isGenerating = true
                    statusMessage = "در حال ساخت تصویر با ${com.example.ai.AiModels.GEMINI_IMAGE}…"
                    coroutineScope.launch {
                        val result = UniversalAiClient.generateOrEditImageWithGemini(
                            prompt = promptInput.trim(),
                            inputImage = selectedInputImage
                        )
                        isGenerating = false
                        result.fold(
                            onSuccess = { bitmap ->
                                generatedImage = bitmap
                                statusMessage = "تصویر با موفقیت خلق/ویرایش شد!"
                            },
                            onFailure = { err ->
                                statusMessage = AiErrors.userMessage(err)
                            }
                        )
                    }
                }
            },
            enabled = !isGenerating && promptInput.isNotBlank(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("generate_image_button")
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.gemini_image_planner_tab_07))
            } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (selectedInputImage != null) stringResource(R.string.gemini_image_planner_tab_16) else stringResource(R.string.gemini_image_planner_tab_17))
            }
        }

        statusMessage?.let { msg ->
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = if (msg.startsWith("خطا")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        generatedImage?.let { bitmap ->
            Card(
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generated_image_card")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = stringResource(R.string.gemini_image_planner_tab_08),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.gemini_image_planner_tab_11),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
        }
    }
}

