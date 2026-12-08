package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Platform-independent (no Android types): shared by the Android app and the desktop app.

/**
 * Liquid Glass for Compose, after Glisse (Apple's Liquid Glass for the web; MIT,
 * licenses/Glisse-MIT.txt): the page is a soft mesh of colour, and surfaces are translucent
 * glass over it with a lit rim. Glisse's
 * refraction needs a WebGL shader over the page; here the backdrop is a smooth gradient, so the
 * frost is the translucency itself (blurring a smooth gradient changes nothing) and the rim light
 * carries the material.
 *
 * Opaque presets get [GlassStyle.None]: no backdrop, no rim, icons as before.
 */
@Immutable
data class GlassStyle(
    val enabled: Boolean,
    val dark: Boolean,
    val base: Color,
    val blobs: List<Color>,
    /** Opacity of unselected tab icons and secondary action icons. */
    val iconInactiveAlpha: Float,
    /** Light along the glass's rim, top to bottom; null on opaque presets. */
    val rim: BorderStroke?
) {
    /** [color] at this theme's inactive-icon opacity (unchanged on opaque presets). */
    fun inactiveIcon(color: Color): Color = if (enabled) color.copy(alpha = color.alpha * iconInactiveAlpha) else color

    companion object {
        val None = GlassStyle(
            enabled = false, dark = false, base = Color.Unspecified, blobs = emptyList(),
            iconInactiveAlpha = 1f, rim = null
        )
    }
}

val LocalGlassStyle = staticCompositionLocalOf { GlassStyle.None }

/** The glass style of [preset] in light or dark; [GlassStyle.None] for opaque presets. */
fun glassStyleFor(preset: ThemePreset, dark: Boolean): GlassStyle {
    val spec = ThemePalettes.glassSpecOf(preset) ?: return GlassStyle.None
    val shine = (if (dark) GlassLevels.RIM_SHINE_DARK else GlassLevels.RIM_SHINE_LIGHT).toFloat()
    // Light falls on the top edge and fades down the sides; the bottom edge is a faint shade in
    // light mode (glass catching the page beneath) and a faint highlight in dark mode.
    val rimBrush = if (dark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.10f + shine), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.04f))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.60f + shine), Color.White.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.06f))
        )
    }
    return GlassStyle(
        enabled = true,
        dark = dark,
        base = Color(spec.base(dark)),
        blobs = spec.blobs(dark).map { Color(it) },
        iconInactiveAlpha = GlassLevels.iconInactive(dark).toFloat(),
        rim = BorderStroke(1.dp, rimBrush)
    )
}

/** Where each colour blob sits, as a share of the width and height, and its radius as a share of the longer side. */
private val blobPlacement = listOf(
    Triple(Offset(0.08f, 0.04f), 0.78f, 0),
    Triple(Offset(0.96f, 0.30f), 0.66f, 1),
    Triple(Offset(0.04f, 0.72f), 0.62f, 2),
    Triple(Offset(0.88f, 0.98f), 0.72f, 3)
)

/**
 * Paints [style]'s backdrop behind this element: the base colour, the four blobs fading into it,
 * and in light mode a soft sheen from the top. Nothing on opaque presets.
 */
fun Modifier.glassBackdrop(style: GlassStyle): Modifier =
    if (!style.enabled) this else drawWithCache {
        val longSide = maxOf(size.width, size.height)
        val brushes = blobPlacement.mapNotNull { (at, radiusShare, index) ->
            val color = style.blobs.getOrNull(index) ?: return@mapNotNull null
            val center = Offset(size.width * at.x, size.height * at.y)
            val radius = longSide * radiusShare
            Triple(
                Brush.radialGradient(
                    0f to color,
                    0.45f to color.copy(alpha = 0.55f),
                    1f to color.copy(alpha = 0f),
                    center = center, radius = radius
                ),
                center, radius
            )
        }
        val sheen = if (style.dark) null else Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.35f), 0.35f to Color.White.copy(alpha = 0f)
        )
        onDrawBehind {
            drawRect(style.base)
            brushes.forEach { (brush, center, radius) -> drawCircle(brush, radius, center) }
            sheen?.let { drawRect(it) }
        }
    }

/** A box filling its space with the theme's glass backdrop (see [glassBackdrop]). */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier, style: GlassStyle = LocalGlassStyle.current, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.glassBackdrop(style), content = content)
}
