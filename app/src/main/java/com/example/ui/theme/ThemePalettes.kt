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
    // Liquid Glass presets (see [GlassSpec]): translucent, rim-lit surfaces over a soft mesh
    // gradient, after Apple's Liquid Glass as implemented for the web by Glisse (MIT).
    /** Ocean blue on a sky / lavender / aqua mesh; the default. */
    GLASS_SKY("glass_sky"),
    GLASS_AURORA("glass_aurora"),
    GLASS_LAGOON("glass_lagoon"),
    GLASS_CORAL("glass_coral"),
    GLASS_MIST("glass_mist"),

    /** GMTask blue; the default before Liquid Glass (1.10.0). */
    SAPPHIRE("sapphire"),
    TURQUOISE("turquoise"),
    EMERALD("emerald"),
    AMETHYST("amethyst"),
    SUNSET("sunset"),
    ROSE("rose"),
    DESERT("desert"),
    GRAPHITE("graphite"),
    AMOLED_OCEAN("amoled_ocean"),
    AMOLED_SAGE("amoled_sage"),
    AMOLED_LAVENDER("amoled_lavender"),
    /** Android 12+ wallpaper colours (Material You); falls back to [SAPPHIRE] elsewhere. */
    DYNAMIC("dynamic");

    /** Drawn as Liquid Glass: translucent surfaces over [GlassSpec]'s backdrop. */
    val isGlass: Boolean get() = id.startsWith("glass_")

    companion object {
        val DEFAULT = GLASS_SKY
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
    /**
     * Dark scheme on true black (every dark theme uses it): the page is black, cards and sheets
     * are near-black steps so they still separate from it without borders or shadows.
     */
    fun pureBlack(): SchemeTokens = copy(
        background = 0xFF000000, surface = 0xFF000000, surfaceDim = 0xFF000000,
        surfaceContainerLowest = 0xFF000000,
        surfaceContainerLow = ColorMath.mix(0xFF000000, surfaceContainerLow, 0.75),
        surfaceContainer = ColorMath.mix(0xFF000000, surfaceContainer, 0.85)
    )
}

data class ThemePalette(val light: SchemeTokens, val dark: SchemeTokens)

/**
 * A Liquid Glass preset's backdrop (a base colour under four soft colour blobs) and the tint of
 * its glass. Values follow Glisse 1.0.2's material: light glass is near-white at about 60%
 * (`--lg-glass: rgb(255 255 255 / 0.6)`), dark glass near-black at about 62%, and sheets, menus
 * and dialogs are frosted almost solid (`--lg-surface: … / 0.86`) so text behind them never
 * shows through enough to be read.
 */
data class GlassSpec(
    val lightBase: Long, val lightBlobs: List<Long>,
    val darkBase: Long, val darkBlobs: List<Long>,
    val lightTint: Long, val darkTint: Long
) {
    fun base(dark: Boolean): Long = if (dark) darkBase else lightBase
    fun blobs(dark: Boolean): List<Long> = if (dark) darkBlobs else lightBlobs
    fun tint(dark: Boolean): Long = if (dark) darkTint else lightTint

    /** Every colour the backdrop can show behind glass (the blobs fade into the base). */
    fun backdropStops(dark: Boolean): List<Long> = blobs(dark) + base(dark)
}

/**
 * How opaque each surface role is on Liquid Glass, and how bright icons and rims are. Cards and
 * bars (the low containers) are the clearest; menus, dialogs and text fields, which open over
 * other content, are frosted the most.
 */
object GlassLevels {
    data class Levels(
        val surfaceContainerLowest: Double, val surfaceContainerLow: Double, val surface: Double,
        val surfaceVariant: Double, val surfaceContainer: Double, val surfaceContainerHigh: Double,
        val surfaceContainerHighest: Double, val surfaceDim: Double, val surfaceBright: Double
    ) {
        fun all(): List<Double> = listOf(
            surfaceContainerLowest, surfaceContainerLow, surface, surfaceVariant, surfaceContainer,
            surfaceContainerHigh, surfaceContainerHighest, surfaceDim, surfaceBright
        )
    }

    val light = Levels(
        surfaceContainerLowest = 0.50, surfaceContainerLow = 0.58, surface = 0.62, surfaceVariant = 0.70,
        surfaceContainer = 0.86, surfaceContainerHigh = 0.90, surfaceContainerHighest = 0.92,
        surfaceDim = 0.45, surfaceBright = 0.80
    )
    val dark = Levels(
        surfaceContainerLowest = 0.50, surfaceContainerLow = 0.56, surface = 0.60, surfaceVariant = 0.66,
        surfaceContainer = 0.86, surfaceContainerHigh = 0.90, surfaceContainerHighest = 0.92,
        surfaceDim = 0.45, surfaceBright = 0.80
    )
    fun of(dark: Boolean): Levels = if (dark) this.dark else light

    /**
     * Opacity of inactive icons (unselected tabs, secondary actions) on glass. Selected icons are
     * fully opaque. Measured on every glass preset, the lowest opacity that still keeps an icon at
     * WCAG's 3:1 against the glass over the brightest part of the backdrop is about 66% in light
     * and 54% in dark; Apple's vibrant icons (Glisse `--lg-vibrant-icon`) are 75% and 65%. These
     * sit a step above both, because 24 dp icons on a colourful backdrop need the margin.
     */
    const val ICON_INACTIVE_LIGHT = 0.76
    const val ICON_INACTIVE_DARK = 0.70

    /** Disabled icons and controls: Material's 38%, the same on every theme. */
    const val ICON_DISABLED = 0.38

    fun iconInactive(dark: Boolean): Double = if (dark) ICON_INACTIVE_DARK else ICON_INACTIVE_LIGHT

    /** Brightness of the light along the top of the rim (Glisse `--lg-rim-shine`: 0.3 / 0.13). */
    const val RIM_SHINE_LIGHT = 0.30
    const val RIM_SHINE_DARK = 0.13
}

/**
 * The scheme drawn as Liquid Glass: every surface role becomes the preset's glass tint at its
 * [GlassLevels] opacity, and the page itself is clear (the backdrop shows through). The page keeps
 * its colour channels with zero alpha, so code that reads its brightness still sees light or dark.
 */
fun SchemeTokens.asGlass(spec: GlassSpec, dark: Boolean): SchemeTokens {
    val tint = spec.tint(dark)
    val l = GlassLevels.of(dark)
    fun g(alpha: Double) = ColorMath.withAlpha(tint, alpha)
    return copy(
        background = ColorMath.withAlpha(spec.base(dark), 0.0),
        surface = g(l.surface), surfaceVariant = g(l.surfaceVariant),
        surfaceDim = g(l.surfaceDim), surfaceBright = g(l.surfaceBright),
        surfaceContainerLowest = g(l.surfaceContainerLowest), surfaceContainerLow = g(l.surfaceContainerLow),
        surfaceContainer = g(l.surfaceContainer), surfaceContainerHigh = g(l.surfaceContainerHigh),
        surfaceContainerHighest = g(l.surfaceContainerHighest)
    )
}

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
        ThemePreset.AMOLED_OCEAN -> oceanBlack
        ThemePreset.AMOLED_SAGE -> sageBlack
        ThemePreset.AMOLED_LAVENDER -> lavenderBlack
        ThemePreset.GLASS_SKY -> glassSky
        ThemePreset.GLASS_AURORA -> glassAurora
        ThemePreset.GLASS_LAGOON -> glassLagoon
        ThemePreset.GLASS_CORAL -> glassCoral
        ThemePreset.GLASS_MIST -> glassMist
    }

    /** Presets offered on every device (DYNAMIC is added by the UI on Android 12+). */
    val fixed: List<ThemePreset> = ThemePreset.entries.filter { it != ThemePreset.DYNAMIC }

    /** The Liquid Glass presets, shown as their own group in the theme pickers. */
    val glass: List<ThemePreset> = fixed.filter { it.isGlass }

    /** Opaque presets (the themes before 1.10.0). */
    val classic: List<ThemePreset> = fixed.filter { !it.isGlass }

    /** Backdrop and glass tints of a Liquid Glass preset; null for opaque presets. */
    fun glassSpecOf(preset: ThemePreset): GlassSpec? = when (preset) {
        ThemePreset.GLASS_SKY -> GlassSpec(
            lightBase = 0xFFEEF3FB, lightBlobs = listOf(0xFFBFD9FF, 0xFFD9CCFF, 0xFFB8F0EE, 0xFFFFD6E5),
            darkBase = 0xFF03050B, darkBlobs = listOf(0xFF0B2459, 0xFF2A1A66, 0xFF06404D, 0xFF3D1240),
            lightTint = ColorMath.mix(0xFFFFFFFF, Hues.sky.t100, 0.35), darkTint = ColorMath.mix(0xFF16181F, Hues.sky.t900, 0.30)
        )
        ThemePreset.GLASS_AURORA -> GlassSpec(
            lightBase = 0xFFF1EEFA, lightBlobs = listOf(0xFFCDBDFF, 0xFFA8EFD9, 0xFFFFC9E8, 0xFFB8D4FF),
            darkBase = 0xFF05030C, darkBlobs = listOf(0xFF2B1470, 0xFF07473F, 0xFF4A1042, 0xFF0D2A66),
            lightTint = ColorMath.mix(0xFFFFFFFF, Hues.violet.t100, 0.35), darkTint = ColorMath.mix(0xFF16181F, Hues.violet.t900, 0.30)
        )
        ThemePreset.GLASS_LAGOON -> GlassSpec(
            lightBase = 0xFFEDF7F5, lightBlobs = listOf(0xFFA6EBE0, 0xFFC3E8FF, 0xFFD8F5C4, 0xFFFFE7C2),
            darkBase = 0xFF020807, darkBlobs = listOf(0xFF04463F, 0xFF0B3358, 0xFF1E3D0F, 0xFF3D2A08),
            lightTint = ColorMath.mix(0xFFFFFFFF, Hues.teal.t100, 0.35), darkTint = ColorMath.mix(0xFF16181F, Hues.teal.t900, 0.30)
        )
        ThemePreset.GLASS_CORAL -> GlassSpec(
            lightBase = 0xFFFBF0EF, lightBlobs = listOf(0xFFFFC2C9, 0xFFFFD9B8, 0xFFE5C8FF, 0xFFFFE9A8),
            darkBase = 0xFF0B0304, darkBlobs = listOf(0xFF55101F, 0xFF4D2408, 0xFF35145A, 0xFF453505),
            lightTint = ColorMath.mix(0xFFFFFFFF, Hues.rose.t100, 0.35), darkTint = ColorMath.mix(0xFF16181F, Hues.rose.t900, 0.30)
        )
        ThemePreset.GLASS_MIST -> GlassSpec(
            lightBase = 0xFFEEF0F3, lightBlobs = listOf(0xFFD3DBE6, 0xFFD9DFEA, 0xFFC0CCDE, 0xFFE2D6EC),
            darkBase = 0xFF050608, darkBlobs = listOf(0xFF1C2433, 0xFF262A36, 0xFF112038, 0xFF2E2438),
            lightTint = ColorMath.mix(0xFFFFFFFF, Hues.slate.t100, 0.35), darkTint = ColorMath.mix(0xFF16181F, Hues.slate.t900, 0.30)
        )
        else -> null
    }

    // One hue per preset: secondary and tertiary are muted / deeper steps of the primary hue, so a
    // screen never mixes accent families (earlier presets paired e.g. blue with teal and violet,
    // which put three accent colours on one screen). Error red stays for destructive states.
    private val sapphire = build(Hues.blue, tint = 0xFF1D4ED8, primaryLightTone = Hues.blue.t800)
    private val turquoise = build(Hues.cyan, tint = 0xFF0E7490, primaryLightTone = Hues.cyan.t800)
    private val emerald = build(Hues.emerald, tint = 0xFF047857, primaryLightTone = Hues.emerald.t800)
    private val amethyst = build(Hues.violet, tint = 0xFF6D28D9)
    private val sunset = build(Hues.orange, tint = 0xFFC2410C, primaryLightTone = Hues.orange.t800)
    private val rose = build(Hues.rose, tint = 0xFFBE123C, primaryLightTone = Hues.rose.t800)
    private val desert = build(Hues.amber, tint = 0xFF92400E, primaryLightTone = Hues.amber.t800)
    // Keep raised surfaces distinguishable while the base canvas is unlit in dark mode.
    private fun ThemePalette.amoled() = copy(dark = dark.copy(
        background = 0xFF000000, surface = 0xFF000000, surfaceDim = 0xFF000000,
        surfaceContainerLowest = 0xFF000000, surfaceContainerLow = 0xFF0C0C0C,
        surfaceContainer = 0xFF141414
    ))

    private val oceanBlack = build(Hues.sky, tint = 0xFF00567C, primaryLightTone = 0xFF00567C, primaryContainerLight = 0xFFBAE6FD).amoled()
    private val sageBlack = build(Hues.emerald, tint = 0xFF245D49, primaryLightTone = 0xFF245D49).amoled()
    private val lavenderBlack = build(Hues.violet, tint = 0xFF593781, primaryLightTone = 0xFF593781).amoled()
    private val graphite = build(Hues.slate, tint = 0xFF334155, neutralTint = 0.0, primaryContainerLight = Hues.slate.t300)

    // Liquid Glass accents: one tone deeper than the opaque presets (800 in light), because
    // labels and links sit on translucent glass and directly on the coloured backdrop, both
    // lighter and more colourful than a grey card. Coral blends rose into orange so it is its own
    // colour rather than a copy of «گل سرخ».
    private val coral = Hue(
        t100 = 0xFFFFE6E1, t300 = 0xFFFDA99A,
        t700 = ColorMath.mix(Hues.rose.t700, Hues.orange.t700, 0.4), t800 = ColorMath.mix(Hues.rose.t800, Hues.orange.t800, 0.4),
        t900 = ColorMath.mix(Hues.rose.t900, Hues.orange.t900, 0.4), t950 = ColorMath.mix(Hues.rose.t950, Hues.orange.t950, 0.4)
    )
    // Sky's 100 tone is almost white, so selected chips would vanish on the bluish page: glass
    // «آسمان» uses sky-200 (0xFFBAE6FD) for its containers.
    private val glassSky = build(Hues.sky, tint = 0xFF0369A1, primaryLightTone = Hues.sky.t800, primaryContainerLight = 0xFFBAE6FD)
    private val glassAurora = build(Hues.violet, tint = 0xFF6D28D9, primaryLightTone = Hues.violet.t800)
    private val glassLagoon = build(Hues.teal, tint = 0xFF0F766E, primaryLightTone = Hues.teal.t800)
    private val glassCoral = build(coral, tint = coral.t700, primaryLightTone = coral.t800)
    private val glassMist = build(Hues.slate, tint = 0xFF334155, neutralTint = 0.0, primaryLightTone = Hues.slate.t800, primaryContainerLight = Hues.slate.t300)

    private const val WHITE = 0xFFFFFFFFL
    private const val INK = 0xFF0F1115L

    private fun build(
        primary: Hue, tint: Long,
        neutralTint: Double = 1.0,
        // Lighter hues (cyan, emerald, orange, rose, amber) need their 800 tone for primary text
        // to stay above 4.5:1 on the grey containers of the light scheme.
        primaryLightTone: Long = primary.t700,
        primaryContainerLight: Long = primary.t100
    ): ThemePalette {
        fun n(base: Long, amount: Double) = ColorMath.mix(base, tint, amount * neutralTint)
        // Muted accent: the hue pulled toward grey, for secondary emphasis (medium priority,
        // selected navigation, quiet chips).
        val mutedLight = ColorMath.mix(primaryLightTone, 0xFF3F444D, 0.45)
        val mutedDark = ColorMath.mix(primary.t300, 0xFFC4C8D0, 0.45)
        val light = SchemeTokens(
            primary = primaryLightTone, onPrimary = WHITE, primaryContainer = primaryContainerLight, onPrimaryContainer = primary.t900,
            secondary = mutedLight, onSecondary = WHITE,
            secondaryContainer = ColorMath.mix(primaryContainerLight, 0xFFE6E8EC, 0.05), onSecondaryContainer = primary.t900,
            tertiary = primary.t900, onTertiary = WHITE, tertiaryContainer = primaryContainerLight, onTertiaryContainer = primary.t900,
            background = n(0xFFFAFAFB, 0.035), onBackground = n(0xFF111318, 0.12),
            surface = n(0xFFFFFFFF, 0.015), onSurface = n(0xFF111318, 0.12),
            surfaceVariant = n(0xFFF1F2F4, 0.06), onSurfaceVariant = n(0xFF4A4F59, 0.15),
            surfaceDim = n(0xFFE2E4E8, 0.07), surfaceBright = WHITE,
            surfaceContainerLowest = WHITE, surfaceContainerLow = n(0xFFF0F1F4, 0.04),
            surfaceContainer = n(0xFFEBEDF0, 0.05), surfaceContainerHigh = n(0xFFE6E8EC, 0.06),
            surfaceContainerHighest = n(0xFFE2E4E8, 0.07),
            outline = n(0xFF6E7380, 0.12), outlineVariant = n(0xFFE3E5E9, 0.06),
            inverseSurface = n(0xFF22252B, 0.12), inverseOnSurface = n(0xFFF3F4F6, 0.04), inversePrimary = primary.t300,
            error = 0xFFB91C1C, onError = WHITE, errorContainer = 0xFFFEE2E2, onErrorContainer = 0xFF7F1D1D
        )
        val dark = SchemeTokens(
            primary = primary.t300, onPrimary = primary.t950, primaryContainer = primary.t900, onPrimaryContainer = primary.t100,
            secondary = mutedDark, onSecondary = primary.t950,
            secondaryContainer = ColorMath.mix(primary.t900, 0xFF2B2F37, 0.45), onSecondaryContainer = primary.t100,
            tertiary = ColorMath.mix(primary.t300, WHITE, 0.3), onTertiary = primary.t950,
            tertiaryContainer = primary.t900, onTertiaryContainer = primary.t100,
            background = n(INK, 0.05), onBackground = n(0xFFE6E8EC, 0.05),
            surface = n(0xFF15171C, 0.06), onSurface = n(0xFFE6E8EC, 0.05),
            surfaceVariant = n(0xFF23262C, 0.08), onSurfaceVariant = n(0xFFB4B9C3, 0.06),
            surfaceDim = n(0xFF0B0C0F, 0.04), surfaceBright = n(0xFF30343C, 0.08),
            surfaceContainerLowest = n(0xFF0B0C0F, 0.04), surfaceContainerLow = n(0xFF15171C, 0.06),
            surfaceContainer = n(0xFF1B1E24, 0.07), surfaceContainerHigh = n(0xFF22262D, 0.08),
            surfaceContainerHighest = n(0xFF2B2F37, 0.09),
            outline = n(0xFF8A909B, 0.08), outlineVariant = n(0xFF2E323A, 0.08),
            inverseSurface = n(0xFFE6E8EC, 0.05), inverseOnSurface = n(0xFF1B1E24, 0.07), inversePrimary = primaryLightTone,
            error = 0xFFFCA5A5, onError = 0xFF450A0A, errorContainer = 0xFF7F1D1D, onErrorContainer = 0xFFFEE2E2
        )
        return ThemePalette(light, dark)
    }
}

/** sRGB helpers shared by the palettes and their contrast test. */
object ColorMath {
    private fun ch(c: Long, shift: Int) = ((c shr shift) and 0xFF).toInt()

    /** Alpha of an ARGB value, 0..1. */
    fun alpha(c: Long): Double = ch(c, 24) / 255.0

    /** [c]'s colour with [alpha] (0..1). */
    fun withAlpha(c: Long, alpha: Double): Long =
        (Math.round(alpha.coerceIn(0.0, 1.0) * 255).toLong() shl 24) or (c and 0xFFFFFF)

    /** What a translucent [fg] looks like drawn over an opaque [bg]. */
    fun over(fg: Long, bg: Long): Long = mix(bg, fg, alpha(fg))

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
