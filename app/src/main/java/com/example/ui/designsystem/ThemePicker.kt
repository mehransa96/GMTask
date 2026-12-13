package com.example.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassStyle
import com.example.ui.theme.ThemeFamily
import com.example.ui.theme.ThemePalettes
import com.example.ui.theme.ThemePreset
import com.example.ui.theme.glassBackdrop
import com.example.ui.theme.glassStyleFor
import com.example.ui.theme.surfaceDepth
import com.example.ui.theme.toColorScheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemePicker(
    preset: ThemePreset,
    dark: Boolean,
    onSelect: (ThemePreset) -> Unit,
    label: @Composable (ThemePreset) -> String,
    dynamicScheme: ColorScheme? = null
) {
    var family by rememberSaveable(preset.family) { mutableStateOf(preset.family) }
    val presets = remember(family, dynamicScheme != null) {
        val fixed = ThemePalettes.fixed.filter { it.family == family }
        if (dynamicScheme != null && family == ThemeFamily.CLASSIC) listOf(ThemePreset.DYNAMIC) + fixed else fixed
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup()
        ) {
            ThemeFamily.entries.forEach { option ->
                FilterChip(
                    selected = option == family,
                    onClick = { family = option },
                    label = { Text(option.title) },
                    modifier = Modifier.testTag("theme_family_${option.name}")
                )
            }
        }
        if (family.description.isNotEmpty()) {
            Text(
                family.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = when {
                maxWidth < 300.dp -> 2
                maxWidth > 700.dp && !family.hasDepth -> 4
                else -> 3
            }
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                presets.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { option ->
                            val scheme = if (option == ThemePreset.DYNAMIC && dynamicScheme != null) dynamicScheme else
                                remember(option, dark) { ThemePalettes.scheme(option, dark).toColorScheme(dark) }
                            val style = remember(option, dark) { glassStyleFor(option, dark) }
                            PresetTile(
                                label = label(option),
                                selected = option == preset,
                                scheme = scheme,
                                style = style,
                                onClick = { onSelect(option) },
                                modifier = Modifier.weight(1f).testTag("theme_preset_${option.id}")
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetTile(
    label: String,
    selected: Boolean,
    scheme: ColorScheme,
    style: GlassStyle,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.primary.copy(alpha = 0.08f) else colors.surfaceContainer)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            ThemeSample(scheme, style)
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp)
                        .background(colors.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(13.dp))
                }
            }
        }
        Text(
            label,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) colors.primary else colors.onSurface,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ThemeSample(scheme: ColorScheme, style: GlassStyle) {
    val preview = RoundedCornerShape(10.dp)
    val panel = style.panelShape(7.dp)
    Column(
        modifier = Modifier.fillMaxWidth().height(78.dp).clip(preview)
            .glassBackdrop(style).background(scheme.background).padding(7.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(Modifier.fillMaxWidth(0.44f).height(5.dp).background(scheme.onBackground.copy(alpha = 0.52f), CircleShape))
        Row(
            Modifier.fillMaxWidth().height(29.dp)
                .surfaceDepth(style, panel, emphasized = true)
                .background(scheme.surfaceContainerLow, panel)
                .then(style.rim?.let { Modifier.border(it, panel) } ?: Modifier)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(8.dp).border(1.5.dp, scheme.primary, CircleShape))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.fillMaxWidth().height(4.dp).background(scheme.onSurfaceVariant.copy(alpha = 0.56f), CircleShape))
                Box(Modifier.fillMaxWidth(0.62f).height(3.dp).background(scheme.onSurfaceVariant.copy(alpha = 0.32f), CircleShape))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(21.dp).height(10.dp).background(scheme.primary, CircleShape))
            Box(Modifier.size(8.dp).background(scheme.primaryContainer, CircleShape))
            Box(Modifier.size(8.dp).background(scheme.secondary, CircleShape))
        }
    }
}
