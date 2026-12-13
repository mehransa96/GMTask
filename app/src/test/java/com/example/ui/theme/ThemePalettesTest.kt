package com.example.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every preset, light and dark (and dark on pure black), meets WCAG AA: 4.5:1 for text on its
 * background, 3:1 for accent icons and component outlines against the surfaces they sit on.
 */
class ThemePalettesTest {

    private fun schemes(): List<Pair<String, SchemeTokens>> = ThemePalettes.fixed.flatMap { p ->
        val palette = ThemePalettes.of(p)
        listOf("$p light" to palette.light, "$p dark" to palette.dark, "$p black" to palette.dark.pureBlack())
    }

    private fun failures(): List<String> {
        val out = mutableListOf<String>()
        fun need(scheme: String, what: String, fg: Long, bg: Long, min: Double) {
            val c = ColorMath.contrast(fg, bg)
            if (c < min) out += "$scheme: $what %.2f < %.2f".format(c, min)
        }
        for ((name, s) in schemes()) {
            val text = 4.5
            need(name, "onPrimary/primary", s.onPrimary, s.primary, text)
            need(name, "onPrimaryContainer", s.onPrimaryContainer, s.primaryContainer, text)
            need(name, "onSecondary/secondary", s.onSecondary, s.secondary, text)
            need(name, "onSecondaryContainer", s.onSecondaryContainer, s.secondaryContainer, text)
            need(name, "onTertiary/tertiary", s.onTertiary, s.tertiary, text)
            need(name, "onTertiaryContainer", s.onTertiaryContainer, s.tertiaryContainer, text)
            need(name, "onError/error", s.onError, s.error, text)
            need(name, "onErrorContainer", s.onErrorContainer, s.errorContainer, text)
            need(name, "onBackground", s.onBackground, s.background, text)
            need(name, "inverseOnSurface", s.inverseOnSurface, s.inverseSurface, text)
            val surfaces = mapOf(
                "surface" to s.surface, "surfaceVariant" to s.surfaceVariant,
                "containerLowest" to s.surfaceContainerLowest, "containerLow" to s.surfaceContainerLow,
                "container" to s.surfaceContainer, "containerHigh" to s.surfaceContainerHigh,
                "containerHighest" to s.surfaceContainerHighest, "background" to s.background
            )
            for ((sn, bg) in surfaces) {
                need(name, "onSurface on $sn", s.onSurface, bg, text)
                need(name, "onSurfaceVariant on $sn", s.onSurfaceVariant, bg, text)
                // Text buttons, links and selected labels are drawn in primary on surfaces.
                need(name, "primary text on $sn", s.primary, bg, text)
                need(name, "secondary accent on $sn", s.secondary, bg, 3.0)
                need(name, "tertiary accent on $sn", s.tertiary, bg, 3.0)
                need(name, "error on $sn", s.error, bg, text)
            }
            // Selected chips and segments are drawn on these containers: they must visibly differ
            // from the page by colour (Lab difference > 7, about 3x the just-noticeable 2.3), since
            // pastel tints barely change luminance.
            fun distinct(what: String, a: Long, bg: Long) {
                val d = ColorMath.deltaE(a, bg)
                if (d < 7.0) out += "$name: $what deltaE %.1f < 7".format(d)
            }
            distinct("primaryContainer vs background", s.primaryContainer, s.background)
            distinct("primaryContainer vs surface", s.primaryContainer, s.surface)
            distinct("secondaryContainer vs background", s.secondaryContainer, s.background)
            distinct("secondaryContainer vs surface", s.secondaryContainer, s.surface)
            need(name, "outline on surface", s.outline, s.surface, 3.0)
            need(name, "outline on background", s.outline, s.background, 3.0)
        }
        return out
    }

    @Test
    fun amoledUsesTrueBlackOnlyInDarkMode() {
        for (preset in listOf(ThemePreset.AMOLED_OCEAN, ThemePreset.AMOLED_SAGE, ThemePreset.AMOLED_LAVENDER)) {
            val palette = ThemePalettes.of(preset)
            assertEquals(0xFF000000L, palette.dark.background)
            assertEquals(0xFF000000L, palette.dark.surface)
            assertTrue(palette.light.background != palette.dark.background)
        }
    }

    @Test
    fun everyPresetMeetsWcagAa() {
        val failed = failures()
        assertTrue(failed.joinToString("\n"), failed.isEmpty())
    }

    @Test
    fun presetIdsRoundTripAndUnknownFallsBackToDefault() {
        for (p in ThemePreset.entries) assertEquals(p, ThemePreset.fromId(p.id))
        // The default is Liquid Glass «آسمان»; a stored choice (e.g. "sapphire") is kept.
        assertEquals(ThemePreset.GLASS_SKY, ThemePreset.DEFAULT)
        assertEquals(ThemePreset.GLASS_SKY, ThemePreset.fromId("nope"))
        assertEquals(ThemePreset.GLASS_SKY, ThemePreset.fromId(null))
        assertEquals(ThemePreset.SAPPHIRE, ThemePreset.fromId("sapphire"))
    }

    @Test
    fun legacyDarkSwitchIsHonouredAndNewInstallsFollowTheSystem() {
        assertEquals(ThemeMode.DARK, ThemeMode.resolve(null, true))
        assertEquals(ThemeMode.LIGHT, ThemeMode.resolve(null, false))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.resolve(null, null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.resolve("system", true))
        assertTrue(ThemeMode.SYSTEM.isDark(systemDark = true))
        assertTrue(!ThemeMode.LIGHT.isDark(systemDark = true))
    }

    @Test
    fun presetsAreDistinct() {
        val primaries = ThemePalettes.fixed.map { ThemePalettes.of(it).light.primary }
        assertEquals(primaries.size, primaries.toSet().size)
    }
}
