package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.DomainType
import com.example.data.EntryStatus
import com.example.data.ThemeMode

@Immutable
data class DomainColorSpec(
    val bg: Color,
    val fg: Color,
    val bar: Color
)

@Immutable
data class HeadingBandSpec(
    val bg: Color,
    val stripe: Color,
    val fg: Color
)

@Immutable
data class SanctuaryColorPalette(
    val themeMode: ThemeMode,
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceFloating: Color,
    val surfaceGlass: Color,
    val surfaceSoft: Color,
    val zebra: Color,
    val border: Color,
    val borderStrong: Color,
    val glassEdgeTop: Color,
    val glassEdgeBottom: Color,
    val text: Color,
    val muted: Color,
    val ctaBg: Color,
    val ctaText: Color,
    val navActiveBg: Color,
    val navActiveFg: Color,
    val pillDark: Color,
    val pillDarkText: Color,
    val accent: Color,
    val mediaBg: Color,
    val mediaFg: Color,
    val verseBg: Color,
    val verseText: Color,
    val verseBorder: Color,
    val personBg: Color,
    val personText: Color,
    val personBorder: Color,
    val symbolBg: Color,
    val symbolText: Color,
    val star: Color,
    val danger: Color,
    val dangerBg: Color,
    val success: Color,
    val successBg: Color,
    val highlightBg: Color,
    val codeBg: Color,
    val codeFg: Color,
    val quoteBg: Color,
    val headingBands: List<HeadingBandSpec>,
    val meshAmber: Color,
    val meshBlue: Color,
    val meshViolet: Color
) {
    val isSepia: Boolean get() = themeMode == ThemeMode.SEPIA

    /**
     * Retro-Paperism (Editorial Stationery) domain palette:
     * Pale desaturated pastel tiles paired with muted-dark foreground tones
     * from the same color family.
     */
    fun domainColors(domain: DomainType): DomainColorSpec = when (domain) {
        DomainType.BIBELNOTIZ -> when (themeMode) {
            ThemeMode.DARK -> DomainColorSpec(Color(0xFF212B26), Color(0xFF84BE9F), Color(0xFF84BE9F))
            ThemeMode.SEPIA -> DomainColorSpec(Color(0xFFE3EAE0), Color(0xFF214737), Color(0xFF214737))
            ThemeMode.LIGHT -> DomainColorSpec(Color(0xFFE9F0EC), Color(0xFF214235), Color(0xFF214235))
        }
        DomainType.PREDIGT -> when (themeMode) {
            ThemeMode.DARK -> DomainColorSpec(Color(0xFF202730), Color(0xFF88B2D6), Color(0xFF88B2D6))
            ThemeMode.SEPIA -> DomainColorSpec(Color(0xFFE1E6EC), Color(0xFF2B5275), Color(0xFF2B5275))
            ThemeMode.LIGHT -> DomainColorSpec(Color(0xFFE8EFF5), Color(0xFF2D557A), Color(0xFF2D557A))
        }
        DomainType.TRAUM -> when (themeMode) {
            ThemeMode.DARK -> DomainColorSpec(Color(0xFF272230), Color(0xFFB4A3D9), Color(0xFFB4A3D9))
            ThemeMode.SEPIA -> DomainColorSpec(Color(0xFFE7E1EC), Color(0xFF53407A), Color(0xFF53407A))
            ThemeMode.LIGHT -> DomainColorSpec(Color(0xFFEFEBF5), Color(0xFF56427E), Color(0xFF56427E))
        }
        DomainType.GESICHT -> when (themeMode) {
            ThemeMode.DARK -> DomainColorSpec(Color(0xFF302320), Color(0xFFD99586), Color(0xFFD99586))
            ThemeMode.SEPIA -> DomainColorSpec(Color(0xFFEDE0DB), Color(0xFF8B4333), Color(0xFF8B4333))
            ThemeMode.LIGHT -> DomainColorSpec(Color(0xFFF6EBE8), Color(0xFF914636), Color(0xFF914636))
        }
        DomainType.EINDRUCK -> when (themeMode) {
            ThemeMode.DARK -> DomainColorSpec(Color(0xFF1F2A2B), Color(0xFF84B9BC), Color(0xFF84B9BC))
            ThemeMode.SEPIA -> DomainColorSpec(Color(0xFFE1E7E6), Color(0xFF2C5657), Color(0xFF2C5657))
            ThemeMode.LIGHT -> DomainColorSpec(Color(0xFFE8F1F1), Color(0xFF2D5A5B), Color(0xFF2D5A5B))
        }
        DomainType.JOURNAL -> when (themeMode) {
            ThemeMode.DARK -> DomainColorSpec(Color(0xFF2D271E), Color(0xFFD6B074), Color(0xFFD6B074))
            ThemeMode.SEPIA -> DomainColorSpec(Color(0xFFECE2CE), Color(0xFF7A5520), Color(0xFF7A5520))
            ThemeMode.LIGHT -> DomainColorSpec(Color(0xFFF5EFE3), Color(0xFF825B24), Color(0xFF825B24))
        }
        DomainType.EBOOK -> when (themeMode) {
            ThemeMode.DARK -> DomainColorSpec(Color(0xFF2F2126), Color(0xFFD694A4), Color(0xFFD694A4))
            ThemeMode.SEPIA -> DomainColorSpec(Color(0xFFECDEE2), Color(0xFF7B3748), Color(0xFF7B3748))
            ThemeMode.LIGHT -> DomainColorSpec(Color(0xFFF5E9EC), Color(0xFF823A4C), Color(0xFF823A4C))
        }
    }

    fun statusColors(status: EntryStatus): Pair<Color, Color> = when (status) {
        EntryStatus.GEHALTEN, EntryStatus.BESTAETIGT -> when (themeMode) {
            ThemeMode.DARK -> Color(0xFF212B26) to Color(0xFF84BE9F)
            ThemeMode.SEPIA -> Color(0xFFE3EAE0) to Color(0xFF214737)
            ThemeMode.LIGHT -> Color(0xFFE9F0EC) to Color(0xFF214235)
        }
        EntryStatus.BEREIT -> when (themeMode) {
            ThemeMode.DARK -> Color(0xFF202730) to Color(0xFF88B2D6)
            ThemeMode.SEPIA -> Color(0xFFE1E6EC) to Color(0xFF2B5275)
            ThemeMode.LIGHT -> Color(0xFFE8EFF5) to Color(0xFF2D557A)
        }
        EntryStatus.ENTWURF, EntryStatus.OFFEN -> when (themeMode) {
            ThemeMode.DARK -> Color(0xFF2D271E) to Color(0xFFD6B074)
            ThemeMode.SEPIA -> Color(0xFFECE2CE) to Color(0xFF7A5520)
            ThemeMode.LIGHT -> Color(0xFFF5EFE3) to Color(0xFF825B24)
        }
        EntryStatus.ARCHIVIERT -> surfaceFloating to muted
        EntryStatus.AKTIV -> surfaceFloating to text
    }

    fun headingBandSpec(level: Int): HeadingBandSpec =
        headingBands[(level - 1).coerceIn(0, headingBands.lastIndex)]

    fun headingBand(level: Int): Color = headingBandSpec(level).bg

    /**
     * Alternating editorial zebra-stripe row background calibrated for Light, Sepia, and Dark themes.
     */
    fun zebraRowBackground(index: Int, insideCard: Boolean = false): Color {
        val isOdd = index % 2 != 0
        return if (insideCard) {
            if (isDark) {
                if (isOdd) surfaceFloating else surface
            } else {
                if (isOdd) zebra else bg
            }
        } else {
            if (isOdd) zebra else bg
        }
    }
}

val SanctuaryLightPalette = SanctuaryColorPalette(
    themeMode = ThemeMode.LIGHT,
    isDark = false,
    bg = Color(0xFFFFFFFF),             // Primary Canvas – reines Weiß
    surface = Color(0xFFF7F7F5),        // Secondary Subtle Surface – warmes Off-White
    surfaceFloating = Color(0xFFF7F7F5),
    surfaceGlass = Color(0xFFF7F7F5),
    surfaceSoft = Color(0xFFF7F7F5),
    zebra = Color(0xFFF7F7F5),
    border = Color(0xFFEBEBEA),         // 1dp Hairline
    borderStrong = Color(0xFFDEDEDC),
    glassEdgeTop = Color.Transparent,
    glassEdgeBottom = Color.Transparent,
    text = Color(0xFF2F2E2B),           // Warm Charcoal
    muted = Color(0xFF787774),          // Muted Warm Gray
    ctaBg = Color(0xFFD95D39),          // Terracotta-Coral
    ctaText = Color(0xFFFFFFFF),
    navActiveBg = Color(0xFFFDF3F0),    // Soft Pill Highlight
    navActiveFg = Color(0xFFD95D39),
    pillDark = Color(0xFF2F2E2B),
    pillDarkText = Color(0xFFFFFFFF),
    accent = Color(0xFFD95D39),
    mediaBg = Color(0xFFF7F7F5),
    mediaFg = Color(0xFF787774),
    verseBg = Color(0xFFFDF3F0),
    verseText = Color(0xFFD95D39),
    verseBorder = Color.Transparent,
    personBg = Color(0xFFF7F7F5),
    personText = Color(0xFF2F2E2B),
    personBorder = Color.Transparent,
    symbolBg = Color(0xFFF7F7F5),
    symbolText = Color(0xFFA15C43),
    star = Color(0xFFD95D39),
    danger = Color(0xFFC84B31),
    dangerBg = Color(0xFFFBEDEA),
    success = Color(0xFF4F7A5B),
    successBg = Color(0xFFEFF4EF),
    highlightBg = Color(0x55EED484),
    codeBg = Color(0xFFF7F7F5),
    codeFg = Color(0xFF2F2E2B),
    quoteBg = Color(0xFFF7F7F5),
    headingBands = listOf(
        HeadingBandSpec(Color(0xFFF7F7F5), Color.Transparent, Color(0xFF2F2E2B)),
        HeadingBandSpec(Color(0xFFF7F7F5), Color.Transparent, Color(0xFF2F2E2B)),
        HeadingBandSpec(Color(0xFFF7F7F5), Color.Transparent, Color(0xFF2F2E2B)),
        HeadingBandSpec(Color(0xFFF7F7F5), Color.Transparent, Color(0xFF2F2E2B)),
        HeadingBandSpec(Color(0xFFF7F7F5), Color.Transparent, Color(0xFF2F2E2B)),
        HeadingBandSpec(Color(0xFFF7F7F5), Color.Transparent, Color(0xFF2F2E2B))
    ),
    meshAmber = Color.Transparent,
    meshBlue = Color.Transparent,
    meshViolet = Color.Transparent
)

val SanctuarySepiaPalette = SanctuaryColorPalette(
    themeMode = ThemeMode.SEPIA,
    isDark = false,
    bg = Color(0xFFF4EFE6),             // Warm Aged Book Paper
    surface = Color(0xFFEAE3D5),        // Warm Sand Tint
    surfaceFloating = Color(0xFFEAE3D5),
    surfaceGlass = Color(0xFFEAE3D5),
    surfaceSoft = Color(0xFFEAE3D5),
    zebra = Color(0xFFEFE9DC),
    border = Color(0xFFDDD4C3),         // Warm Parchment Line
    borderStrong = Color(0xFFCFC4AF),
    glassEdgeTop = Color.Transparent,
    glassEdgeBottom = Color.Transparent,
    text = Color(0xFF3B3127),           // Deep Espresso Ink
    muted = Color(0xFF7A6E61),          // Muted Sepia Umber
    ctaBg = Color(0xFFC85230),          // Rich Terracotta-Sienna
    ctaText = Color(0xFFF4EFE6),
    navActiveBg = Color(0xFFE6D5C3),
    navActiveFg = Color(0xFFC85230),
    pillDark = Color(0xFF3B3127),
    pillDarkText = Color(0xFFF4EFE6),
    accent = Color(0xFFC85230),
    mediaBg = Color(0xFFEAE3D5),
    mediaFg = Color(0xFF7A6E61),
    verseBg = Color(0xFFE6D5C3),
    verseText = Color(0xFFC85230),
    verseBorder = Color.Transparent,
    personBg = Color(0xFFEAE3D5),
    personText = Color(0xFF3B3127),
    personBorder = Color.Transparent,
    symbolBg = Color(0xFFEAE3D5),
    symbolText = Color(0xFF9A5536),
    star = Color(0xFFC85230),
    danger = Color(0xFFB84228),
    dangerBg = Color(0xFFF0DDD5),
    success = Color(0xFF3F6B52),
    successBg = Color(0xFFE4EADD),
    highlightBg = Color(0x55DEC06B),
    codeBg = Color(0xFFEAE3D5),
    codeFg = Color(0xFF3B3127),
    quoteBg = Color(0xFFEAE3D5),
    headingBands = listOf(
        HeadingBandSpec(Color(0xFFEFE9DC), Color.Transparent, Color(0xFF3B3127)),
        HeadingBandSpec(Color(0xFFEFE9DC), Color.Transparent, Color(0xFF3B3127)),
        HeadingBandSpec(Color(0xFFEFE9DC), Color.Transparent, Color(0xFF3B3127)),
        HeadingBandSpec(Color(0xFFEFE9DC), Color.Transparent, Color(0xFF3B3127)),
        HeadingBandSpec(Color(0xFFEFE9DC), Color.Transparent, Color(0xFF3B3127)),
        HeadingBandSpec(Color(0xFFEFE9DC), Color.Transparent, Color(0xFF3B3127))
    ),
    meshAmber = Color.Transparent,
    meshBlue = Color.Transparent,
    meshViolet = Color.Transparent
)

val SanctuaryDarkPalette = SanctuaryColorPalette(
    themeMode = ThemeMode.DARK,
    isDark = true,
    bg = Color(0xFF121211),             // Deep Warm Charcoal-Obsidian
    surface = Color(0xFF1C1B1A),        // Elevated Warm Slate
    surfaceFloating = Color(0xFF1C1B1A),
    surfaceGlass = Color(0xFF1C1B1A),
    surfaceSoft = Color(0xFF1C1B1A),
    zebra = Color(0xFF171614),
    border = Color(0xFF262523),         // 1dp Hairline
    borderStrong = Color(0xFF343230),
    glassEdgeTop = Color.Transparent,
    glassEdgeBottom = Color.Transparent,
    text = Color(0xFFF3F2EE),           // Soft Warm Off-White
    muted = Color(0xFF96948E),          // Muted Warm Gray
    ctaBg = Color(0xFFE06A47),          // Luminous Terracotta-Coral
    ctaText = Color(0xFFFFFFFF),
    navActiveBg = Color(0xFF2D1C17),
    navActiveFg = Color(0xFFE06A47),
    pillDark = Color(0xFF2A2826),
    pillDarkText = Color(0xFFF3F2EE),
    accent = Color(0xFFE06A47),
    mediaBg = Color(0xFF1C1B1A),
    mediaFg = Color(0xFF96948E),
    verseBg = Color(0xFF2D1C17),
    verseText = Color(0xFFE06A47),
    verseBorder = Color.Transparent,
    personBg = Color(0xFF1C1B1A),
    personText = Color(0xFFF3F2EE),
    personBorder = Color.Transparent,
    symbolBg = Color(0xFF1C1B1A),
    symbolText = Color(0xFFD98B6A),
    star = Color(0xFFE06A47),
    danger = Color(0xFFE05A47),
    dangerBg = Color(0xFF2E1A17),
    success = Color(0xFF7FB08F),
    successBg = Color(0xFF1B2620),
    highlightBg = Color(0x448F6224),
    codeBg = Color(0xFF1C1B1A),
    codeFg = Color(0xFFF3F2EE),
    quoteBg = Color(0xFF1C1B1A),
    headingBands = listOf(
        HeadingBandSpec(Color(0xFF1C1B1A), Color.Transparent, Color(0xFFF3F2EE)),
        HeadingBandSpec(Color(0xFF1C1B1A), Color.Transparent, Color(0xFFF3F2EE)),
        HeadingBandSpec(Color(0xFF1C1B1A), Color.Transparent, Color(0xFFF3F2EE)),
        HeadingBandSpec(Color(0xFF1C1B1A), Color.Transparent, Color(0xFFF3F2EE)),
        HeadingBandSpec(Color(0xFF1C1B1A), Color.Transparent, Color(0xFFF3F2EE)),
        HeadingBandSpec(Color(0xFF1C1B1A), Color.Transparent, Color(0xFFF3F2EE))
    ),
    meshAmber = Color.Transparent,
    meshBlue = Color.Transparent,
    meshViolet = Color.Transparent
)

val LocalSanctuaryColors = staticCompositionLocalOf { SanctuaryLightPalette }

val CollectionColorSwatches = listOf(
    "#d97706",
    "#2563eb",
    "#059669",
    "#7c3aed",
    "#dc2626",
    "#0891b2",
    "#db2777",
    "#334155"
)

val HighlightColorSwatches = listOf(
    "#FDE68A" to "Gelb",
    "#BBF7D0" to "Grün",
    "#BFDBFE" to "Blau",
    "#FECACA" to "Rosa",
    "#E9D5FF" to "Violett"
)

fun parseHexColor(hex: String?, fallback: Color = Color(0xFF2563EB)): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        Color(android.graphics.Color.parseColor(hex.trim()))
    }.getOrDefault(fallback)
}
