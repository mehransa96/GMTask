package com.example.ui.theme

/**
 * Preset colour themes. Pure Kotlin (ARGB longs, no Compose types) so contrast is unit tested on
 * the JVM (`ThemePalettesTest`): every text/background pair meets WCAG AA (4.5:1) and component
 * outlines meet 3:1, in light and dark.
 *
 * Accent roles use one hue family per role with fixed tone steps (light: 700 on white, 100
 * container with 900 text; dark: 300 on near-black with 950 text, 900 container with 100 text), so
 * every preset has the same hierarchy and only the character changes. Neutral surfaces are tinted
 * slightly toward the preset's hue so screens feel coherent rather than grey.
 */
enum class ThemePreset(val id: String) {
    /** The original GMTask blue; the default, so existing users see no change. */
    SAPPHIRE("sapphire"),
    TURQUOISE("turquoise"),
    EMERALD("emerald"),
    AMETHYST("amethyst"),
    SUNSET("sunset"),
    ROSE("rose"),
    DESERT("desert"),
    GRAPHITE("graphite"),
    /** Android 12+ wallpaper colours (Material You); falls back to [SAPPHIRE] elsewhere. */
    DYNAMIC("dynamic");

    companion object {
        val DEFAULT = SAPPHIRE
        fun fromId(id: String?): ThemePreset = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** How light/dark is chosen. */
enum class ThemeMode(val id: String) {
    SYSTEM("system"), LIGHT("light"), DARK("dark");

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        fun fromId(id: String?): ThemeMode? = entries.firstOrNull { it.id == id }

        /**
         * Mode for a stored preference. Before theme modes existed there was only a dark switch:
         * users who set it keep their choice; everyone else follows the system.
         */
        fun resolve(storedMode: String?, legacyDarkSwitch: Boolean?): ThemeMode =
            fromId(storedMode) ?: when (legacyDarkSwitch) {
                true -> DARK
                false -> LIGHT
                null -> SYSTEM
            }
    }
}

/** One Material colour scheme as ARGB values. */
data class SchemeTokens(
    val primary: Long, val onPrimary: Long, val primaryContainer: Long, val onPrimaryContainer: Long,
    val secondary: Long, val onSecondary: Long, val secondaryContainer: Long, val onSecondaryContainer: Long,
    val tertiary: Long, val onTertiary: Long, val tertiaryContainer: Long, val onTertiaryContainer: Long,
    val background: Long, val onBackground: Long,
    val surface: Long, val onSurface: Long, val surfaceVariant: Long, val onSurfaceVariant: Long,
    val surfaceDim: Long, val surfaceBright: Long,
    val surfaceContainerLowest: Long, val surfaceContainerLow: Long, val surfaceContainer: Long,
    val surfaceContainerHigh: Long, val surfaceContainerHighest: Long,
    val outline: Long, val outlineVariant: Long,
    val inverseSurface: Long, val inverseOnSurface: Long, val inversePrimary: Long,
    val error: Long, val onError: Long, val errorContainer: Long, val onErrorContainer: Long
) {
    /** Dark scheme with true-black backgrounds for OLED screens; containers keep their steps. */
    fun pureBlack(): SchemeTokens = copy(
        background = 0xFF000000, surface = 0xFF000000, surfaceDim = 0xFF000000,
        surfaceContainerLowest = 0xFF000000,
        surfaceContainerLow = ColorMath.mix(0xFF000000, surfaceContainerLow, 0.5),
        surfaceContainer = ColorMath.mix(0xFF000000, surfaceContainer, 0.7)
    )
}

data class ThemePalette(val light: SchemeTokens, val dark: SchemeTokens)

/** Hue family at the tone steps the palettes use. */
private data class Hue(
    val t100: Long, val t300: Long, val t700: Long, val t800: Long, val t900: Long, val t950: Long
)

private object Hues {
    val blue = Hue(0xFFDBEAFE, 0xFF93C5FD, 0xFF1D4ED8, 0xFF1E40AF, 0xFF1E3A8A, 0xFF172554)
    val sky = Hue(0xFFE0F2FE, 0xFF7DD3FC, 0xFF0369A1, 0xFF075985, 0xFF0C4A6E, 0xFF082F49)
    val cyan = Hue(0xFFCFFAFE, 0xFF67E8F9, 0xFF0E7490, 0xFF155E75, 0xFF164E63, 0xFF083344)
    val teal = Hue(0xFFCCFBF1, 0xFF5EEAD4, 0xFF0F766E, 0xFF115E59, 0xFF134E4A, 0xFF042F2E)
    val emerald = Hue(0xFFD1FAE5, 0xFF6EE7B7, 0xFF047857, 0xFF065F46, 0xFF064E3B, 0xFF022C22)
    val amber = Hue(0xFFFEF3C7, 0xFFFCD34D, 0xFFB45309, 0xFF92400E, 0xFF78350F, 0xFF451A03)
    val orange = Hue(0xFFFFEDD5, 0xFFFDBA74, 0xFFC2410C, 0xFF9A3412, 0xFF7C2D12, 0xFF431407)
    val rose = Hue(0xFFFFE4E6, 0xFFFDA4AF, 0xFFBE123C, 0xFF9F1239, 0xFF881337, 0xFF4C0519)
    val pink = Hue(0xFFFCE7F3, 0xFFF9A8D4, 0xFFBE185D, 0xFF9D174D, 0xFF831843, 0xFF500724)
    val fuchsia = Hue(0xFFFAE8FF, 0xFFF0ABFC, 0xFFA21CAF, 0xFF86198F, 0xFF701A75, 0xFF4A044E)
    val violet = Hue(0xFFEDE9FE, 0xFFC4B5FD, 0xFF6D28D9, 0xFF5B21B6, 0xFF4C1D95, 0xFF2E1065)
    val indigo = Hue(0xFFE0E7FF, 0xFFA5B4FC, 0xFF4338CA, 0xFF3730A3, 0xFF312E81, 0xFF1E1B4B)
    val stone = Hue(0xFFF5F5F4, 0xFFD6D3D1, 0xFF44403C, 0xFF292524, 0xFF1C1917, 0xFF0C0A09)
    val slate = Hue(0xFFF1F5F9, 0xFFCBD5E1, 0xFF334155, 0xFF1E293B, 0xFF0F172A, 0xFF020617)
}

object ThemePalettes {

    fun of(preset: ThemePreset): ThemePalette = when (preset) {
        ThemePreset.SAPPHIRE, ThemePreset.DYNAMIC -> sapphire
        ThemePreset.TURQUOISE -> turquoise
        ThemePreset.EMERALD -> emerald
        ThemePreset.AMETHYST -> amethyst
        ThemePreset.SUNSET -> sunset
        ThemePreset.ROSE -> rose
        ThemePreset.DESERT -> desert
        ThemePreset.GRAPHITE -> graphite
    }

    /** Presets offered on every device (DYNAMIC is added by the UI on Android 12+). */
    val fixed: List<ThemePreset> = ThemePreset.entries.filter { it != ThemePreset.DYNAMIC }

    // The original theme (Color.kt) with four contrast fixes found by ThemePalettesTest:
    // secondary teal 600 -> 700 (white text was 3.7:1), outline slate 300 -> 500 (unchecked
    // checkboxes and field borders were 1.5:1 in light, 1.6:1 in dark), error red 600 -> 700 in
    // light and 400 -> 300 in dark, and the highest light container slate 300 -> #D9E1EA (error
    // text on the darker containers was below 4.5:1), and primary container #EFF6FF -> blue 100
    // (selected states were almost invisible on the background).
    private val sapphire = ThemePalette(
        light = SchemeTokens(
            primary = 0xFF1E40AF, onPrimary = 0xFFFFFFFF, primaryContainer = 0xFFDBEAFE, onPrimaryContainer = 0xFF1E3A8A,
            secondary = 0xFF0F766E, onSecondary = 0xFFFFFFFF, secondaryContainer = 0xFFCCFBF1, onSecondaryContainer = 0xFF115E59,
            tertiary = 0xFF7C3AED, onTertiary = 0xFFFFFFFF, tertiaryContainer = 0xFFF3E8FF, onTertiaryContainer = 0xFF581C87,
            background = 0xFFF8FAFC, onBackground = 0xFF0F172A,
            surface = 0xFFFFFFFF, onSurface = 0xFF0F172A, surfaceVariant = 0xFFF1F5F9, onSurfaceVariant = 0xFF475569,
            surfaceDim = 0xFFE2E8F0, surfaceBright = 0xFFFFFFFF,
            surfaceContainerLowest = 0xFFFFFFFF, surfaceContainerLow = 0xFFF8FAFC, surfaceContainer = 0xFFF1F5F9,
            surfaceContainerHigh = 0xFFE2E8F0, surfaceContainerHighest = 0xFFD9E1EA,
            outline = 0xFF64748B, outlineVariant = 0xFFE2E8F0,
            inverseSurface = 0xFF1E293B, inverseOnSurface = 0xFFF8FAFC, inversePrimary = 0xFF60A5FA,
            error = 0xFFB91C1C, onError = 0xFFFFFFFF, errorContainer = 0xFFFEF2F2, onErrorContainer = 0xFF991B1B
        ),
        dark = SchemeTokens(
            primary = 0xFF60A5FA, onPrimary = 0xFF0F172A, primaryContainer = 0xFF1E3A8A, onPrimaryContainer = 0xFFDBEAFE,
            secondary = 0xFF2DD4BF, onSecondary = 0xFF042F2E, secondaryContainer = 0xFF134E4A, onSecondaryContainer = 0xFF99F6E4,
            tertiary = 0xFFA78BFA, onTertiary = 0xFF2E1065, tertiaryContainer = 0xFF4C1D95, onTertiaryContainer = 0xFFEDE9FE,
            background = 0xFF0B0F19, onBackground = 0xFFF8FAFC,
            surface = 0xFF131D31, onSurface = 0xFFF8FAFC, surfaceVariant = 0xFF1E293B, onSurfaceVariant = 0xFF94A3B8,
            surfaceDim = 0xFF070A12, surfaceBright = 0xFF1E293B,
            surfaceContainerLowest = 0xFF070A10, surfaceContainerLow = 0xFF0D1424, surfaceContainer = 0xFF131D31,
            surfaceContainerHigh = 0xFF1E293B, surfaceContainerHighest = 0xFF28354A,
            outline = 0xFF64748B, outlineVariant = 0xFF1E293B,
            inverseSurface = 0xFFF1F5F9, inverseOnSurface = 0xFF0F172A, inversePrimary = 0xFF1E40AF,
            error = 0xFFFCA5A5, onError = 0xFF450A0A, errorContainer = 0xFF7F1D1D, onErrorContainer = 0xFFFEE2E2
        )
    )

    private val turquoise = build(Hues.cyan, Hues.sky, Hues.orange, tint = 0xFF0E7490, primaryLightTone = Hues.cyan.t800)
    private val emerald = build(Hues.emerald, Hues.teal, Hues.amber, tint = 0xFF047857, primaryLightTone = Hues.emerald.t800)
    private val amethyst = build(Hues.violet, Hues.indigo, Hues.pink, tint = 0xFF6D28D9)
    private val sunset = build(Hues.orange, Hues.rose, Hues.violet, tint = 0xFFC2410C, primaryLightTone = Hues.orange.t800)
    private val rose = build(Hues.rose, Hues.fuchsia, Hues.teal, tint = 0xFFBE123C, primaryLightTone = Hues.rose.t800)
    private val desert = build(Hues.amber, Hues.orange, Hues.cyan, tint = 0xFF92400E, secondaryLightTone = Hues.orange.t800, primaryLightTone = Hues.amber.t800)
    private val graphite = build(Hues.slate, Hues.blue, Hues.amber, tint = 0xFF334155, neutralTint = 0.0, primaryContainerLight = Hues.slate.t300)

    private const val WHITE = 0xFFFFFFFFL
    private const val INK = 0xFF0F1115L

    private fun build(
        primary: Hue, secondary: Hue, tertiary: Hue, tint: Long,
        neutralTint: Double = 1.0,
        secondaryLightTone: Long = secondary.t700,
        // Lighter hues (cyan, emerald, orange, rose, amber) need their 800 tone for primary text
        // to stay above 4.5:1 on the grey containers of the light scheme.
        primaryLightTone: Long = primary.t700,
        primaryContainerLight: Long = primary.t100
    ): ThemePalette {
        fun n(base: Long, amount: Double) = ColorMath.mix(base, tint, amount * neutralTint)
        val light = SchemeTokens(
            primary = primaryLightTone, onPrimary = WHITE, primaryContainer = primaryContainerLight, onPrimaryContainer = primary.t900,
            secondary = secondaryLightTone, onSecondary = WHITE, secondaryContainer = secondary.t100, onSecondaryContainer = secondary.t900,
            tertiary = tertiary.t700, onTertiary = WHITE, tertiaryContainer = tertiary.t100, onTertiaryContainer = tertiary.t900,
            background = n(0xFFFAFAFB, 0.035), onBackground = n(0xFF111318, 0.12),
            surface = n(0xFFFFFFFF, 0.015), onSurface = n(0xFF111318, 0.12),
            surfaceVariant = n(0xFFF1F2F4, 0.06), onSurfaceVariant = n(0xFF4A4F59, 0.15),
            surfaceDim = n(0xFFE2E4E8, 0.07), surfaceBright = WHITE,
            surfaceContainerLowest = WHITE, surfaceContainerLow = n(0xFFF7F8F9, 0.03),
            surfaceContainer = n(0xFFF1F2F4, 0.05), surfaceContainerHigh = n(0xFFEAECEF, 0.06),
            surfaceContainerHighest = n(0xFFE2E4E8, 0.07),
            outline = n(0xFF6E7380, 0.12), outlineVariant = n(0xFFDDE0E5, 0.06),
            inverseSurface = n(0xFF22252B, 0.12), inverseOnSurface = n(0xFFF3F4F6, 0.04), inversePrimary = primary.t300,
            error = 0xFFB91C1C, onError = WHITE, errorContainer = 0xFFFEE2E2, onErrorContainer = 0xFF7F1D1D
        )
        val dark = SchemeTokens(
            primary = primary.t300, onPrimary = primary.t950, primaryContainer = primary.t900, onPrimaryContainer = primary.t100,
            secondary = secondary.t300, onSecondary = secondary.t950, secondaryContainer = secondary.t900, onSecondaryContainer = secondary.t100,
            tertiary = tertiary.t300, onTertiary = tertiary.t950, tertiaryContainer = tertiary.t900, onTertiaryContainer = tertiary.t100,
            background = n(INK, 0.05), onBackground = n(0xFFE8EAEE, 0.05),
            surface = n(0xFF15171C, 0.06), onSurface = n(0xFFE8EAEE, 0.05),
            surfaceVariant = n(0xFF262A31, 0.08), onSurfaceVariant = n(0xFFB9BEC8, 0.06),
            surfaceDim = n(0xFF0B0C0F, 0.04), surfaceBright = n(0xFF30343C, 0.08),
            surfaceContainerLowest = n(0xFF0B0C0F, 0.04), surfaceContainerLow = n(0xFF15171C, 0.06),
            surfaceContainer = n(0xFF1B1E24, 0.07), surfaceContainerHigh = n(0xFF22262D, 0.08),
            surfaceContainerHighest = n(0xFF2B2F37, 0.09),
            outline = n(0xFF8A909B, 0.08), outlineVariant = n(0xFF353A43, 0.08),
            inverseSurface = n(0xFFE8EAEE, 0.05), inverseOnSurface = n(0xFF1B1E24, 0.07), inversePrimary = primaryLightTone,
            error = 0xFFFCA5A5, onError = 0xFF450A0A, errorContainer = 0xFF7F1D1D, onErrorContainer = 0xFFFEE2E2
        )
        return ThemePalette(light, dark)
    }
}

/** sRGB helpers shared by the palettes and their contrast test. */
object ColorMath {
    private fun ch(c: Long, shift: Int) = ((c shr shift) and 0xFF).toInt()

    fun mix(a: Long, b: Long, t: Double): Long {
        fun m(shift: Int) = Math.round(ch(a, shift) + (ch(b, shift) - ch(a, shift)) * t).toLong()
        return (0xFFL shl 24) or (m(16) shl 16) or (m(8) shl 8) or m(0)
    }

    fun luminance(c: Long): Double {
        fun lin(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.04045) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * lin(ch(c, 16)) + 0.7152 * lin(ch(c, 8)) + 0.0722 * lin(ch(c, 0))
    }

    /** CIE76 colour difference in Lab; about 2.3 is barely noticeable, above 10 clearly distinct. */
    fun deltaE(a: Long, b: Long): Double {
        fun lab(c: Long): DoubleArray {
            fun lin(v: Int): Double {
                val s = v / 255.0
                return if (s <= 0.04045) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
            }
            val r = lin(ch(c, 16)); val g = lin(ch(c, 8)); val bl = lin(ch(c, 0))
            val x = (0.4124 * r + 0.3576 * g + 0.1805 * bl) / 0.95047
            val y = 0.2126 * r + 0.7152 * g + 0.0722 * bl
            val z = (0.0193 * r + 0.1192 * g + 0.9505 * bl) / 1.08883
            fun f(t: Double) = if (t > 216.0 / 24389) Math.cbrt(t) else (24389.0 / 27 * t + 16) / 116
            return doubleArrayOf(116 * f(y) - 16, 500 * (f(x) - f(y)), 200 * (f(y) - f(z)))
        }
        val p = lab(a); val q = lab(b)
        return Math.sqrt((p[0] - q[0]) * (p[0] - q[0]) + (p[1] - q[1]) * (p[1] - q[1]) + (p[2] - q[2]) * (p[2] - q[2]))
    }

    fun contrast(a: Long, b: Long): Double {
        val la = luminance(a); val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }
}
