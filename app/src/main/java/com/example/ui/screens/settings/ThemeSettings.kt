package com.example.ui.screens.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePalettes
import com.example.ui.theme.ThemePreset
import com.example.ui.theme.colorSchemeFor
import com.example.ui.theme.glassBackdrop
import com.example.ui.theme.glassStyleFor
import com.example.ui.theme.supportsDynamicColor

/** Display name of a preset. */
@Composable
internal fun ThemePreset.label(): String = stringResource(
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
    }
)

/**
 * Theme picker: light/dark/system mode, the colour presets as live previews (each drawn with its
 * own scheme in the current mode), Liquid Glass presets in their own group. Opaque presets are
 * pure black in dark mode; glass presets are dark through their deep backdrop.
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

        // Liquid Glass presets first (the default is one of them), then the opaque ones. Both
        // groups are one radio group: exactly one preset is selected across them.
        val classic = remember { if (supportsDynamicColor) listOf(ThemePreset.DYNAMIC) + ThemePalettes.classic else ThemePalettes.classic }
        Column(modifier = Modifier.selectableGroup()) {
            Spacer(Modifier.height(20.dp))
            Text(
                stringResource(R.string.theme_glass_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(R.string.theme_glass_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            PresetGrid(ThemePalettes.glass, preset, isDark, onPresetChange)

            Spacer(Modifier.height(20.dp))
            Text(
                stringResource(R.string.theme_preset_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            PresetGrid(classic, preset, isDark, onPresetChange)
        }
    }
}

@Composable
private fun PresetGrid(
    presets: List<ThemePreset>,
    preset: ThemePreset,
    isDark: Boolean,
    onPresetChange: (ThemePreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        presets.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { p ->
                    PresetCard(
                        preset = p,
                        selected = p == preset,
                        dark = isDark,
                        onSelect = { onPresetChange(p) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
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

@Composable
private fun PresetCard(
    preset: ThemePreset,
    selected: Boolean,
    dark: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scheme = remember(preset, dark) { colorSchemeFor(preset, dark, context) }
    val glass = remember(preset, dark) { glassStyleFor(preset, dark) }
    val border by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        label = "presetBorder"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(if (selected) 2.dp else 1.dp, border, RoundedCornerShape(16.dp))
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect()
                }
            )
            .padding(8.dp)
    ) {
        Box {
            MiniScreen(scheme, glass)
            if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .size(20.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            preset.label(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * A tiny drawing of an app screen in [scheme]: top bar, a card, a primary button and accents.
 * Liquid Glass presets draw their backdrop under translucent bars and a rim-lit card.
 */
@Composable
private fun MiniScreen(scheme: ColorScheme, glass: com.example.ui.theme.GlassStyle) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .glassBackdrop(glass)
            .background(scheme.background)
            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(scheme.surfaceContainerHigh, RoundedCornerShape(4.dp))
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.surfaceContainerLow, RoundedCornerShape(6.dp))
                .then(glass.rim?.let { Modifier.border(it, RoundedCornerShape(6.dp)) } ?: Modifier)
                .padding(5.dp)
        ) {
            Box(Modifier.size(8.dp).background(scheme.primary, CircleShape))
            Spacer(Modifier.width(4.dp))
            Box(Modifier.weight(1f).height(4.dp).background(scheme.onSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(2.dp)))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(26.dp).height(12.dp).background(scheme.primary, RoundedCornerShape(6.dp)))
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(9.dp).background(scheme.secondary, CircleShape))
            Spacer(Modifier.width(3.dp))
            Box(Modifier.size(9.dp).background(scheme.tertiary, CircleShape))
        }
    }
}
