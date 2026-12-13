package com.example.ui.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

enum class SettingsPage(val title: String) {
    APPEARANCE("ظاهر"),
    ACCOUNTS("حساب‌ها"),
    DATA("داده‌ها")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTabs(page: SettingsPage, onPage: (SettingsPage) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        SettingsPage.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == page,
                onClick = { onPage(option) },
                shape = SegmentedButtonDefaults.itemShape(index, SettingsPage.entries.size)
            ) {
                Text(option.title)
            }
        }
    }
}
