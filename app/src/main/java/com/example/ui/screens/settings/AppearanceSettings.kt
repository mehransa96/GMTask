package com.example.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.calendar.PersianText
import androidx.compose.ui.res.stringResource
import com.example.R

@Composable
internal fun AppearanceSettingsSection(
    isDarkTheme: Boolean,
    isTwoColumn: Boolean,
    fontScale: Float,
    onDarkThemeChange: (Boolean) -> Unit,
    onTwoColumnChange: (Boolean) -> Unit,
    onFontScaleChange: (Float) -> Unit
) {
    SettingsSection(title = stringResource(R.string.appearance_settings_02)) {
        SettingsSwitchRow(
            title = stringResource(R.string.appearance_settings_03),
            description = stringResource(R.string.appearance_settings_04),
            checked = isDarkTheme,
            onCheckedChange = onDarkThemeChange
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        SettingsSwitchRow(
            title = stringResource(R.string.appearance_settings_05),
            description = stringResource(R.string.appearance_settings_06),
            checked = isTwoColumn,
            onCheckedChange = onTwoColumnChange
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        val percent = PersianText.toPersianDigits("${(fontScale * 100).toInt()}") + "٪"
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(R.string.appearance_settings_01), fontWeight = FontWeight.SemiBold)
            Text(percent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = fontScale,
            onValueChange = onFontScaleChange,
            valueRange = 0.85f..1.25f,
            steps = 3,
            modifier = Modifier.semantics { contentDescription = "اندازه قلم $percent" }
        )
    }
}

@Composable
internal fun SoundSettingsSection(isSoundEnabled: Boolean, onSoundChange: (Boolean) -> Unit) {
    SettingsSection(title = "صدا و بازخورد حسی") {
        SettingsSwitchRow(
            title = "صدای ملایم تکمیل وظیفه",
            description = "پخش صدای کوتاه هنگام تیک زدن و اتمام هر کار",
            checked = isSoundEnabled,
            onCheckedChange = onSoundChange
        )
    }
}
