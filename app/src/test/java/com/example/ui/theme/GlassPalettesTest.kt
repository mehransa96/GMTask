package com.example.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Liquid Glass presets, checked the way they are drawn: each translucent surface composited over
 * every colour of its backdrop (the blobs and the base), in light and dark. Text keeps WCAG AA
 * (4.5:1) everywhere, inactive icons at their reduced opacity keep 3:1 (WCAG 1.4.11), and
 * overlays (menus, dialogs, fields) are frosted enough that what is behind them cannot be read.
 */
class GlassPalettesTest {

    private data class Case(
        val name: String,
        val tokens: SchemeTokens,
        val stops: List<Long>,
        val dark: Boolean,
        val family: ThemeFamily
    )

    private fun cases(): List<Case> = ThemePalettes.fixed.flatMap { preset ->
        val spec = ThemePalettes.backdropOf(preset) ?: return@flatMap emptyList()
        listOf(false, true).map { dark ->
            val tokens = ThemePalettes.scheme(preset, dark)
            val stops = spec.backdropStops(dark).let { backdrop ->
                if (preset.family != ThemeFamily.SPATIAL) backdrop else backdrop + backdrop.map {
                    ColorMath.over(ColorMath.withAlpha(tokens.primary, if (dark) 0.17 else 0.10), it)
                }
            }
            Case("$preset dark=$dark", tokens, stops, dark, preset.family)
        }
    }

    @Test
    fun glassPresetsAreTheGlassGroupAndHaveSpecs() {
        assertEquals(5, ThemePalettes.glass.size)
        for (p in ThemePreset.entries) assertEquals(p.toString(), p.isGlass, ThemePalettes.glassSpecOf(p) != null)
        assertTrue(ThemePalettes.glass.all { it.isGlass })
        assertTrue(ThemePalettes.classic.none { it.isGlass })
        val familyCounts = ThemePalettes.fixed.groupingBy { it.family }.eachCount()
        assertEquals(ThemePreset.entries.size - 1, familyCounts.values.sum())
        for (family in ThemeFamily.entries.filter { it.hasDepth }) assertEquals(3, familyCounts[family])
        assertEquals(ThemePalettes.fixed.size, ThemePalettes.fixed.map { it.id }.toSet().size)
        assertTrue(ThemePreset.DEFAULT.isGlass)
    }

    @Test
    fun surfacesAreTranslucentAndThePageIsClear() {
        for (c in cases()) {
            val t = c.tokens
            assertEquals("${c.name} background alpha", 0.0, ColorMath.alpha(t.background), 0.0)
            // The page keeps its colour channels so brightness checks still see light or dark.
            assertEquals("${c.name} background luminance side", c.dark, ColorMath.luminance(t.background or 0xFF000000) < 0.2)
            assertTrue("${c.name} cards are glass", ColorMath.alpha(t.surfaceContainerLow) < 0.8)
            // Menus, dialogs and text fields open over content: frosted at least as much as Glisse's sheets (86%).
            for ((what, v) in listOf("container" to t.surfaceContainer, "containerHigh" to t.surfaceContainerHigh, "containerHighest" to t.surfaceContainerHighest)) {
                assertTrue("${c.name} $what alpha ${ColorMath.alpha(v)}", ColorMath.alpha(v) >= 0.85)
            }
            // Accents and text stay opaque.
            for (v in listOf(t.primary, t.onSurface, t.onSurfaceVariant, t.onPrimary, t.inverseSurface)) {
                assertEquals(1.0, ColorMath.alpha(v), 0.0)
            }
        }
    }

    @Test
    fun textAndIconsMeetWcagOnGlassOverEveryBackdropColour() {
        val out = mutableListOf<String>()
        for (c in cases()) {
            val t = c.tokens
            val surfaces = mapOf(
                "surface" to t.surface, "surfaceVariant" to t.surfaceVariant,
                "containerLowest" to t.surfaceContainerLowest, "containerLow" to t.surfaceContainerLow,
                "container" to t.surfaceContainer, "containerHigh" to t.surfaceContainerHigh,
                "containerHighest" to t.surfaceContainerHighest, "dim" to t.surfaceDim, "bright" to t.surfaceBright
            )
            val iconAlpha = if (c.family == ThemeFamily.LIQUID_GLASS) GlassLevels.iconInactive(c.dark) else 1.0
            for (stop in c.stops) {
                // Text drawn straight on the page (section titles, empty states).
                fun need(what: String, fg: Long, bg: Long, min: Double) {
                    val r = ColorMath.contrast(fg, bg)
                    if (r < min) out += "${c.name} over %08X: $what %.2f < %.1f".format(stop, r, min)
                }
                need("onBackground on page", t.onBackground, stop, 4.5)
                need("onSurfaceVariant on page", t.onSurfaceVariant, stop, 4.5)
                need("primary on page", t.primary, stop, 4.5)
                for ((sn, glass) in surfaces) {
                    val seen = ColorMath.over(glass, stop)
                    need("onSurface on $sn", t.onSurface, seen, 4.5)
                    need("onSurfaceVariant on $sn", t.onSurfaceVariant, seen, 4.5)
                    need("primary on $sn", t.primary, seen, 4.5)
                    need("error on $sn", t.error, seen, 4.5)
                    need("outline on $sn", t.outline, seen, 3.0)
                    // Inactive icons: onSurfaceVariant at the reduced opacity, over the glass.
                    val icon = ColorMath.over(ColorMath.withAlpha(t.onSurfaceVariant, iconAlpha), seen)
                    need("inactive icon (${(iconAlpha * 100).toInt()}%) on $sn", icon, seen, 3.0)
                }
            }
        }
        assertTrue(out.joinToString("\n"), out.isEmpty())
    }

    @Test
    fun inactiveIconsAreVisiblyQuieterThanActiveOnes() {
        // Low enough to read as secondary next to a 100% selected icon, high enough to stay vivid.
        for (dark in listOf(false, true)) {
            val a = GlassLevels.iconInactive(dark)
            assertTrue("icon alpha $a", a in 0.65..0.85)
        }
        assertTrue(GlassLevels.ICON_INACTIVE_LIGHT > GlassLevels.ICON_INACTIVE_DARK)
    }

    @Test
    fun backdropsAreColourfulEnoughForGlassToShow() {
        // Glass over a flat page reads as an outline (Glisse's first rule). Every backdrop has blobs
        // that clearly differ from its base, and the blobs differ from each other.
        for (p in ThemePalettes.fixed) {
            val spec = ThemePalettes.backdropOf(p) ?: continue
            for (dark in listOf(false, true)) {
                val blobs = spec.blobs(dark)
                assertEquals(4, blobs.size)
                assertTrue("$p dark=$dark blob vs base", blobs.all { ColorMath.deltaE(it, spec.base(dark)) > 5.0 })
                val spread = blobs.flatMap { a -> blobs.map { b -> ColorMath.deltaE(a, b) } }.max()
                assertTrue("$p dark=$dark blob spread $spread", spread > 8.0)
            }
        }
    }

    @Test
    fun compositingMatchesSrcOver() {
        assertEquals(0xFF808080L, ColorMath.over(ColorMath.withAlpha(0xFFFFFFFF, 128 / 255.0), 0xFF000000) and 0xFFFFFFFFL)
        assertEquals(0xFF123456L, ColorMath.over(0xFF123456, 0xFFABCDEF))
        assertEquals(0xFFABCDEFL, ColorMath.over(ColorMath.withAlpha(0xFF123456, 0.0), 0xFFABCDEF))
    }
}
