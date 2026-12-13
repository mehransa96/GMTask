package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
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
 * The existing style also carries the depth and shape choices of the newer materials.
 * Classic presets use [GlassStyle.None].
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
    val rim: BorderStroke?,
    val family: ThemeFamily = ThemeFamily.CLASSIC,
    val accent: Color = Color.Unspecified
) {
    /** [color] at this theme's inactive-icon opacity (unchanged on opaque presets). */
    fun inactiveIcon(color: Color): Color = if (enabled) color.copy(alpha = color.alpha * iconInactiveAlpha) else color

    fun panelShape(radius: Dp = 16.dp): RoundedCornerShape = RoundedCornerShape(
        when (family) {
            ThemeFamily.CLAYMORPHISM -> radius * 1.55f
            ThemeFamily.GLASSMORPHISM -> radius * 1.25f
            ThemeFamily.SPATIAL -> radius * 0.84f
            else -> radius
        }
    )

    fun shapes(defaults: Shapes): Shapes = if (family.hasDepth) Shapes(
        extraSmall = panelShape(5.dp),
        small = panelShape(8.dp),
        medium = panelShape(12.dp),
        large = panelShape(16.dp),
        extraLarge = panelShape(24.dp)
    ) else defaults

    companion object {
        val None = GlassStyle(
            enabled = false, dark = false, base = Color.Unspecified, blobs = emptyList(),
            iconInactiveAlpha = 1f, rim = null
        )
    }
}

val LocalGlassStyle = staticCompositionLocalOf { GlassStyle.None }

/** Resolves the material for [preset] in the active mode. */
fun glassStyleFor(preset: ThemePreset, dark: Boolean): GlassStyle {
    val family = preset.family
    val spec = ThemePalettes.backdropOf(preset)
    if (spec == null && !family.hasDepth) return GlassStyle.None
    val palette = ThemePalettes.of(preset)
    val tokens = if (dark) palette.dark else palette.light
    val accent = Color(tokens.primary)
    val shine = (if (dark) GlassLevels.RIM_SHINE_DARK else GlassLevels.RIM_SHINE_LIGHT).toFloat()
    // Light falls on the top edge and fades down the sides; the bottom edge is a faint shade in
    // light mode (glass catching the page beneath) and a faint highlight in dark mode.
    val rimBrush = when (family) {
        ThemeFamily.NEUMORPHISM -> Brush.verticalGradient(
            listOf(Color.White.copy(alpha = if (dark) 0.15f else 0.76f), Color.Transparent, Color.Black.copy(alpha = 0.12f))
        )
        ThemeFamily.CLAYMORPHISM -> Brush.verticalGradient(
            listOf(Color.White.copy(alpha = if (dark) 0.22f else 0.92f),
                accent.copy(alpha = 0.10f), accent.copy(alpha = 0.22f))
        )
        ThemeFamily.SPATIAL -> Brush.linearGradient(
            listOf(accent.copy(alpha = if (dark) 0.72f else 0.53f),
                accent.copy(alpha = 0.12f), accent.copy(alpha = 0.33f))
        )
        ThemeFamily.GLASSMORPHISM -> Brush.verticalGradient(
            listOf(Color.White.copy(alpha = if (dark) 0.40f else 0.97f),
                Color.White.copy(alpha = if (dark) 0.12f else 0.62f), accent.copy(alpha = 0.18f))
        )
        else -> if (dark) {
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.10f + shine), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.04f))
            )
        } else {
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.60f + shine), Color.White.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.06f))
            )
        }
    }
    return GlassStyle(
        enabled = spec != null,
        dark = dark,
        base = Color(spec?.base(dark) ?: tokens.background),
        blobs = spec?.blobs(dark)?.map { Color(it) }.orEmpty(),
        iconInactiveAlpha = if (family == ThemeFamily.LIQUID_GLASS) GlassLevels.iconInactive(dark).toFloat() else 1f,
        rim = BorderStroke(if (family == ThemeFamily.CLAYMORPHISM) 1.5.dp else 1.dp, rimBrush),
        family = family,
        accent = accent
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
        val longSide = maxOf(size.width, size.height).coerceAtLeast(1f)
        val shortSide = minOf(size.width, size.height).coerceAtLeast(1f)
        val placement = if (style.family == ThemeFamily.GLASSMORPHISM) frostPlacement else blobPlacement
        val brushes = placement.mapNotNull { (at, radiusShare, index) ->
            val color = style.blobs.getOrNull(index) ?: return@mapNotNull null
            val center = Offset(size.width * at.x, size.height * at.y)
            val radius = if (style.family == ThemeFamily.GLASSMORPHISM) shortSide * radiusShare else longSide * radiusShare
            val middle = if (style.family == ThemeFamily.GLASSMORPHISM) 0.34f else 0.45f
            Triple(
                Brush.radialGradient(
                    0f to color,
                    middle to color.copy(alpha = if (style.family == ThemeFamily.GLASSMORPHISM) 0.74f else 0.55f),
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
            if (style.family == ThemeFamily.SPATIAL) {
                val unit = 36.dp.toPx()
                val ink = style.accent.copy(alpha = if (style.dark) 0.10f else 0.075f)
                for (column in 1..(size.width / unit).toInt()) {
                    val x = column * unit
                    drawLine(ink, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                }
                for (row in 1..(size.height / unit).toInt()) {
                    val y = row * unit
                    drawLine(ink, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
                val orbit = Size(shortSide * 1.15f, shortSide * 0.61f)
                drawOval(
                    style.accent.copy(alpha = if (style.dark) 0.17f else 0.10f),
                    topLeft = Offset(size.width - orbit.width * 0.83f, size.height - orbit.height * 0.75f),
                    size = orbit, style = Stroke(1.dp.toPx())
                )
            }
        }
    }

private val frostPlacement = listOf(
    Triple(Offset(0.02f, 0.26f), 0.57f, 0),
    Triple(Offset(0.94f, 0.16f), 0.53f, 1),
    Triple(Offset(0.80f, 0.83f), 0.62f, 2),
    Triple(Offset(0.11f, 0.92f), 0.47f, 3)
)

/** Shadows are drawn outside the surface. Call before clipping the control to its shape. */
fun Modifier.surfaceDepth(style: GlassStyle, shape: Shape, emphasized: Boolean = false): Modifier {
    val family = style.family
    if (!family.hasDepth) return this
    val tinted = family == ThemeFamily.CLAYMORPHISM || family == ThemeFamily.SPATIAL
    val elevation = when (family) {
        ThemeFamily.NEUMORPHISM -> 5.dp
        ThemeFamily.GLASSMORPHISM -> 3.dp
        ThemeFamily.CLAYMORPHISM -> 8.dp
        ThemeFamily.SPATIAL -> if (emphasized) 12.dp else 5.dp
        else -> 0.dp
    }
    val shade = if (tinted) style.accent else Color.Black
    return shadow(elevation, shape, clip = false, ambientColor = shade, spotColor = shade)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val step = 1.dp.toPx()
            val highlight = Color.White.copy(alpha = if (style.dark) 0.05f else 0.24f)
            val drop = (if (style.dark) Color.Black else style.accent).copy(alpha = if (style.dark) 0.19f else 0.075f)
            onDrawBehind {
                when (family) {
                    ThemeFamily.NEUMORPHISM, ThemeFamily.CLAYMORPHISM -> {
                        translate(-step, -step) {
                            drawOutline(outline, highlight, style = Stroke(step * 3))
                            drawOutline(outline, highlight.copy(alpha = highlight.alpha * 0.35f), style = Stroke(step * 6))
                        }
                        translate(step * 2, step * 2) {
                            drawOutline(outline, drop, style = Stroke(step * 5))
                        }
                    }
                    ThemeFamily.SPATIAL -> {
                        val alpha = if (emphasized) 0.17f else 0.075f
                        drawOutline(outline, style.accent.copy(alpha = alpha), style = Stroke(step * 7))
                        drawOutline(outline, style.accent.copy(alpha = alpha * 0.35f), style = Stroke(step * 12))
                    }
                    else -> Unit
                }
            }
        }
}

/** A box filling its space with the theme's glass backdrop (see [glassBackdrop]). */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier, style: GlassStyle = LocalGlassStyle.current, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.glassBackdrop(style), content = content)
}
