package com.example.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CustomFontItem
import com.example.data.DisplaySettings
import com.example.data.ReadingFont
import java.io.File
import java.util.concurrent.ConcurrentHashMap

val InterFontFamily = FontFamily(
    Font(R.font.inter_400, FontWeight.Normal),
    Font(R.font.inter_500, FontWeight.Medium),
    Font(R.font.inter_600, FontWeight.SemiBold),
    Font(R.font.inter_700, FontWeight.Bold)
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_500, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_600, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_700, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_800, FontWeight.ExtraBold)
)

val LoraFontFamily = FontFamily(
    Font(R.font.lora_400, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.lora_400_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.lora_500, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.lora_600, FontWeight.SemiBold, FontStyle.Normal),
    Font(R.font.lora_600_italic, FontWeight.SemiBold, FontStyle.Italic),
    Font(R.font.lora_700, FontWeight.Bold, FontStyle.Normal)
)

val VollkornFontFamily = FontFamily(
    Font(R.font.vollkorn, FontWeight.Normal)
)

val BitterFontFamily = FontFamily(
    Font(R.font.bitter, FontWeight.Normal)
)

val MerriweatherFontFamily = FontFamily(
    Font(R.font.merriweather, FontWeight.Normal)
)

val EbGaramondFontFamily = FontFamily(
    Font(R.font.eb_garamond, FontWeight.Normal)
)

val LiterataFontFamily = FontFamily(
    Font(R.font.literata, FontWeight.Normal)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal)
)

private val customFontCache = ConcurrentHashMap<String, FontFamily>()

fun readingFontFamily(font: ReadingFont): FontFamily = when (font) {
    ReadingFont.SERIF -> LoraFontFamily
    ReadingFont.VOLLKORN -> VollkornFontFamily
    ReadingFont.BITTER -> BitterFontFamily
    ReadingFont.MERRIWEATHER -> MerriweatherFontFamily
    ReadingFont.GARAMOND -> EbGaramondFontFamily
    ReadingFont.LITERATA -> LiterataFontFamily
    ReadingFont.SANS -> InterFontFamily
    ReadingFont.MONO -> JetBrainsMonoFontFamily
}

fun customFontFamily(context: Context, item: CustomFontItem): FontFamily? {
    if (item.fileName.isBlank()) return null
    customFontCache[item.fileName]?.let { return it }
    val dir = File(context.filesDir, "custom_fonts")
    val file = File(dir, item.fileName)
    if (!file.exists() || !file.isFile) return null
    return runCatching {
        val typeface = Typeface.createFromFile(file)
        val family = FontFamily(typeface)
        customFontCache[item.fileName] = family
        family
    }.getOrNull()
}

fun resolveReadingFontFamily(context: Context, display: DisplaySettings): FontFamily {
    val activeCustom = display.activeCustomFont
    if (activeCustom != null) {
        customFontFamily(context, activeCustom)?.let { return it }
    }
    return readingFontFamily(display.readingFont)
}

fun resolveHeadingFontFamily(context: Context, display: DisplaySettings): FontFamily {
    val activeCustom = display.activeCustomFont
    if (activeCustom != null) {
        customFontFamily(context, activeCustom)?.let { return it }
    }
    return if (display.readingFont != ReadingFont.SANS && display.readingFont != ReadingFont.MONO) {
        readingFontFamily(display.readingFont)
    } else {
        LoraFontFamily
    }
}


fun sanctuaryTypography(scale: Float = 1.0f): Typography {
    val s = scale.coerceIn(0.85f, 1.35f)
    return Typography(
        displayLarge = TextStyle(
            fontFamily = LoraFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (36f * s).sp,
            lineHeight = (44f * s).sp,
            letterSpacing = (-0.5).sp
        ),
        displayMedium = TextStyle(
            fontFamily = LoraFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (31f * s).sp,
            lineHeight = (38f * s).sp,
            letterSpacing = (-0.4).sp
        ),
        displaySmall = TextStyle(
            fontFamily = LoraFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (26f * s).sp,
            lineHeight = (33f * s).sp,
            letterSpacing = (-0.3).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = LoraFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (24.5f * s).sp,
            lineHeight = (31f * s).sp,
            letterSpacing = (-0.25).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = LoraFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (22f * s).sp,
            lineHeight = (28f * s).sp,
            letterSpacing = (-0.2).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = LoraFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (19f * s).sp,
            lineHeight = (25f * s).sp,
            letterSpacing = (-0.15).sp
        ),
        titleLarge = TextStyle(
            fontFamily = LoraFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18f * s).sp,
            lineHeight = (24f * s).sp,
            letterSpacing = (-0.1).sp
        ),
        titleMedium = TextStyle(
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15.5f * s).sp,
            lineHeight = (21.5f * s).sp
        ),
        titleSmall = TextStyle(
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14f * s).sp,
            lineHeight = (19.5f * s).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15.5f * s).sp,
            lineHeight = (24.8f * s).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * s).sp,
            lineHeight = (21.5f * s).sp
        ),
        bodySmall = TextStyle(
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (12.5f * s).sp,
            lineHeight = (18f * s).sp
        ),
        labelLarge = TextStyle(
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (13.5f * s).sp,
            lineHeight = (18f * s).sp,
            letterSpacing = 0.1.sp
        ),
        labelMedium = TextStyle(
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (12f * s).sp,
            lineHeight = (16f * s).sp,
            letterSpacing = 0.15.sp
        ),
        labelSmall = TextStyle(
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (11f * s).sp,
            lineHeight = (14.5f * s).sp,
            letterSpacing = 0.2.sp
        )
    )
}
