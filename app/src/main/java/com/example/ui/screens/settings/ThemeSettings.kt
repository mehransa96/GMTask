package com.example.ui.screens.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.designsystem.ThemePicker
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePreset
import com.example.ui.theme.colorSchemeFor
import com.example.ui.theme.supportsDynamicColor

/** Display name of a preset. */
@Composable
internal fun ThemePreset.label(): String = title ?: stringResource(
    when (this) {
        ThemePreset.SAPPHIRE -> R.string.theme_preset_sapphire
        ThemePreset.TURQUOISE -> R.string.theme_preset_turquoise
        ThemePreset.EMERALD -> R.string.theme_preset_emerald
        ThemePreset.AMETHYST -> R.string.theme_preset_amethyst
        ThemePreset.SUNSET -> R.string.theme_preset_sunset
        ThemePreset.ROSE -> R.string.theme_preset_rose
        ThemePreset.DESERT -> R.string.theme_preset_desert
        ThemePreset.AMOLED_OCEAN -> R.string.theme_ocean_black
        ThemePreset.AMOLED_SAGE -> R.string.theme_sage_black
        ThemePreset.AMOLED_LAVENDER -> R.string.theme_lavender_black
        ThemePreset.GRAPHITE -> R.string.theme_preset_graphite
        ThemePreset.DYNAMIC -> R.string.theme_preset_dynamic
        ThemePreset.GLASS_SKY -> R.string.theme_preset_glass_sky
        ThemePreset.GLASS_AURORA -> R.string.theme_preset_glass_aurora
        ThemePreset.GLASS_LAGOON -> R.string.theme_preset_glass_lagoon
        ThemePreset.GLASS_CORAL -> R.string.theme_preset_glass_coral
        ThemePreset.GLASS_MIST -> R.string.theme_preset_glass_mist
        else -> R.string.theme_preset_title
    }
)

/**
 * Light, dark and system modes with the shared family and preset picker.
 */
@Composable
internal fun ThemeSettingsSection(
    mode: ThemeMode,
    preset: ThemePreset,
    isDark: Boolean,
    onModeChange: (ThemeMode) -> Unit,
    onPresetChange: (ThemePreset) -> Unit
) {
    SettingsSection(title = stringResource(R.string.theme_section_title)) {
        Text(
            stringResource(R.string.theme_mode_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        ThemeModeSelector(mode, onModeChange)

        Spacer(Modifier.height(16.dp))
        val context = LocalContext.current
        val haptic = LocalHapticFeedback.current
        val dynamicScheme = if (supportsDynamicColor) remember(context, isDark) {
            colorSchemeFor(ThemePreset.DYNAMIC, isDark, context)
        } else null
        ThemePicker(
            preset = preset,
            dark = isDark,
            label = { it.label() },
            dynamicScheme = dynamicScheme,
            onSelect = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPresetChange(it)
            }
        )
    }
}

@Composable
private fun ThemeModeSelector(mode: ThemeMode, onModeChange: (ThemeMode) -> Unit) {
    val options = listOf(
        Triple(ThemeMode.SYSTEM, R.string.theme_mode_system, Icons.Outlined.BrightnessAuto),
        Triple(ThemeMode.LIGHT, R.string.theme_mode_light, Icons.Outlined.LightMode),
        Triple(ThemeMode.DARK, R.string.theme_mode_dark, Icons.Outlined.DarkMode)
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (m, label, icon) ->
            SegmentedButton(
                selected = m == mode,
                onClick = { onModeChange(m) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                icon = { SegmentedButtonDefaults.Icon(active = m == mode) { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) } },
                label = { Text(stringResource(label), maxLines = 1) }
            )
        }
    }
}
