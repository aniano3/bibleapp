package com.example.data

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.BibleParser
import com.example.domain.CalloutKind
import com.example.domain.InlineSegment
import com.example.domain.MarkdownBlock
import com.example.domain.MarkdownListItem
import com.example.domain.MarkdownParser
import com.example.domain.TableAlign
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Einheitlicher, WebView-freier Canvas-Renderer für PNG-Karten und mehrseitige A4-PDFs.
 * Verwendet ausschließlich natives Android Canvas / StaticLayout / PdfDocument
 * (kein Chromium/WebView-Prozess → keine Renderer-Abstürze, exakte Ränder & volle Markdown-Treue).
 */
internal class EntryCanvasRenderer(private val context: Context) {

    private data class HeadingBand(val bg: String, val stripe: String, val fg: String)

    private data class Palette(
        val isDark: Boolean,
        val paperBg: String,
        val surface: String,
        val zebra: String,
        val border: String,
        val borderStrong: String,
        val text: String,
        val muted: String,
        val navActiveBg: String,
        val navActiveFg: String,
        val accent: String,
        val verseBg: String,
        val verseText: String,
        val personBg: String,
        val personText: String,
        val highlightBg: String,
        val codeBg: String,
        val codeFg: String,
        val quoteBg: String,
        val success: String,
        val headingBands: List<HeadingBand>
    ) {
        fun headingBand(level: Int): HeadingBand =
            headingBands[(level - 1).coerceIn(0, headingBands.lastIndex)]

        fun calloutColors(kind: CalloutKind): Pair<String, String> = when (kind) {
            CalloutKind.TIP -> if (isDark) "#84BE9F" to "#212B26" else "#214235" to "#E9F0EC"
            CalloutKind.INFO -> if (isDark) "#88B2D6" to "#202730" else "#2D557A" to "#E8EFF5"
            CalloutKind.WARNING -> if (isDark) "#D6B074" to "#2D271E" else "#825B24" to "#F5EFE3"
            CalloutKind.DANGER -> if (isDark) "#D99586" to "#302320" else "#914636" to "#F6EBE8"
            CalloutKind.QUOTE -> if (isDark) "#B4A3D9" to "#272230" else "#56427E" to "#EFEBF5"
        }

        fun domainColors(domain: DomainType): Pair<String, String> = when (domain) {
            DomainType.BIBELNOTIZ -> when {
                isDark -> "#212B26" to "#84BE9F"
                surface == "#EDE4D2" -> "#E3EAE0" to "#214737"
                else -> "#E9F0EC" to "#214235"
            }
            DomainType.PREDIGT -> when {
                isDark -> "#202730" to "#88B2D6"
                surface == "#EDE4D2" -> "#E1E6EC" to "#2B5275"
                else -> "#E8EFF5" to "#2D557A"
            }
            DomainType.TRAUM -> when {
                isDark -> "#272230" to "#B4A3D9"
                surface == "#EDE4D2" -> "#E7E1EC" to "#53407A"
                else -> "#EFEBF5" to "#56427E"
            }
            DomainType.GESICHT -> when {
                isDark -> "#302320" to "#D99586"
                surface == "#EDE4D2" -> "#EDE0DB" to "#8B4333"
                else -> "#F6EBE8" to "#914636"
            }
            DomainType.EINDRUCK -> when {
                isDark -> "#1F2A2B" to "#84B9BC"
                surface == "#EDE4D2" -> "#E1E7E6" to "#2C5657"
                else -> "#E8F1F1" to "#2D5A5B"
            }
            DomainType.JOURNAL -> when {
                isDark -> "#2D271E" to "#D6B074"
                surface == "#EDE4D2" -> "#ECE2CE" to "#7A5520"
                else -> "#F5EFE3" to "#825B24"
            }
            DomainType.EBOOK -> when {
                isDark -> "#2F2126" to "#D694A4"
                surface == "#EDE4D2" -> "#ECDEE2" to "#7B3748"
                else -> "#F5E9EC" to "#823A4C"
            }
        }
    }

    private fun paletteFor(themeMode: ThemeMode, forPdf: Boolean): Palette {
        val effectiveTheme = if (forPdf && themeMode == ThemeMode.DARK) ThemeMode.LIGHT else themeMode
        return when (effectiveTheme) {
            ThemeMode.LIGHT -> Palette(
                isDark = false,
                paperBg = "#FAF9F6",
                surface = "#F3F1EC",
                zebra = "#EDEAE3",
                border = "#E4E0D8",
                borderStrong = "#D4CFC5",
                text = "#1F1E1B",
                muted = "#75716A",
                navActiveBg = "#E3ECE7",
                navActiveFg = "#214235",
                accent = "#214235",
                verseBg = "#E9F0EC",
                verseText = "#214235",
                personBg = "#EFEBF5",
                personText = "#56427E",
                highlightBg = "#EED484",
                codeBg = "#EFECE6",
                codeFg = "#1F1E1B",
                quoteBg = "#F3F1EC",
                success = "#214235",
                headingBands = listOf(
                    HeadingBand("#F3F1EC", "#1F1E1B", "#1F1E1B"),
                    HeadingBand("#E9F0EC", "#214235", "#214235"),
                    HeadingBand("#EBE8E1", "#1F1E1B", "#1F1E1B"),
                    HeadingBand("#EFEBF5", "#56427E", "#56427E"),
                    HeadingBand("#E8EFF5", "#2D557A", "#2D557A"),
                    HeadingBand("#F5EFE3", "#825B24", "#825B24")
                )
            )
            ThemeMode.SEPIA -> Palette(
                isDark = false,
                paperBg = "#F6EFE1",
                surface = "#EDE4D2",
                zebra = "#E6DBC6",
                border = "#DAD0BC",
                borderStrong = "#CCC0A9",
                text = "#221B14",
                muted = "#6E6151",
                navActiveBg = "#DCE4D8",
                navActiveFg = "#214737",
                accent = "#214737",
                verseBg = "#E3EAE0",
                verseText = "#214737",
                personBg = "#E7E1EC",
                personText = "#53407A",
                highlightBg = "#DEC06B",
                codeBg = "#E8DEC9",
                codeFg = "#221B14",
                quoteBg = "#EDE4D2",
                success = "#214737",
                headingBands = listOf(
                    HeadingBand("#EDE4D2", "#221B14", "#221B14"),
                    HeadingBand("#E3EAE0", "#214737", "#214737"),
                    HeadingBand("#E4D8C1", "#221B14", "#221B14"),
                    HeadingBand("#E7E1EC", "#53407A", "#53407A"),
                    HeadingBand("#E1E6EC", "#2B5275", "#2B5275"),
                    HeadingBand("#ECE2CE", "#7A5520", "#7A5520")
                )
            )
            ThemeMode.DARK -> Palette(
                isDark = true,
                paperBg = "#1A1917",
                surface = "#23211E",
                zebra = "#292622",
                border = "#322F2A",
                borderStrong = "#3E3B35",
                text = "#EBE8E1",
                muted = "#9C968D",
                navActiveBg = "#23322B",
                navActiveFg = "#84BE9F",
                accent = "#84BE9F",
                verseBg = "#212B26",
                verseText = "#84BE9F",
                personBg = "#272230",
                personText = "#B4A3D9",
                highlightBg = "#8F6224",
                codeBg = "#2A2824",
                codeFg = "#EBE8E1",
                quoteBg = "#23211E",
                success = "#84BE9F",
                headingBands = listOf(
                    HeadingBand("#23211E", "#EBE8E1", "#EBE8E1"),
                    HeadingBand("#212B26", "#84BE9F", "#84BE9F"),
                    HeadingBand("#2C2925", "#EBE8E1", "#EBE8E1"),
                    HeadingBand("#272230", "#B4A3D9", "#B4A3D9"),
                    HeadingBand("#202730", "#88B2D6", "#88B2D6"),
                    HeadingBand("#2D271E", "#D6B074", "#D6B074")
                )
            )
        }
    }

    private data class FontPack(
        val body: Typeface,
        val heading: Typeface,
        val mono: Typeface
    )

    private fun loadTypefaces(display: DisplaySettings): FontPack {
        fun safeResFont(resId: Int, fallback: Typeface): Typeface =
            runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: fallback

        val custom = display.activeCustomFont?.let { cf ->
            val file = File(File(context.filesDir, "custom_fonts"), cf.fileName)
            if (file.exists() && file.isFile) runCatching { Typeface.createFromFile(file) }.getOrNull() else null
        }

        val body = custom ?: when (display.readingFont) {
            ReadingFont.SERIF -> safeResFont(R.font.lora_400, Typeface.SERIF)
            ReadingFont.VOLLKORN -> safeResFont(R.font.vollkorn, Typeface.SERIF)
            ReadingFont.BITTER -> safeResFont(R.font.bitter, Typeface.SERIF)
            ReadingFont.MERRIWEATHER -> safeResFont(R.font.merriweather, Typeface.SERIF)
            ReadingFont.GARAMOND -> safeResFont(R.font.eb_garamond, Typeface.SERIF)
            ReadingFont.LITERATA -> safeResFont(R.font.literata, Typeface.SERIF)
            ReadingFont.SANS -> safeResFont(R.font.inter_400, Typeface.SANS_SERIF)
            ReadingFont.MONO -> safeResFont(R.font.jetbrains_mono, Typeface.MONOSPACE)
        }

        val heading = custom ?: when {
            display.readingFont != ReadingFont.SANS && display.readingFont != ReadingFont.MONO -> body
            else -> safeResFont(R.font.plus_jakarta_sans_700, Typeface.SANS_SERIF)
        }

        val mono = safeResFont(R.font.jetbrains_mono, Typeface.MONOSPACE)
        return FontPack(body = body, heading = heading, mono = mono)
    }

    private fun buildSpannable(
        text: String,
        scopeBook: String?,
        people: List<PersonItem>,
        domain: DomainType,
        pal: Palette,
        monoTypeface: Typeface,
        mutedStrike: Boolean = false
    ): CharSequence {
        val segments = MarkdownParser.parseInline(text, scopeBook, people, domain, enableChips = true)
        val ssb = SpannableStringBuilder()
        val accentInt = Color.parseColor(pal.accent)
        val highlightBgInt = Color.parseColor(pal.highlightBg)
        val highlightFgInt = Color.parseColor(pal.text)
        val codeBgInt = Color.parseColor(pal.codeBg)
        val codeFgInt = Color.parseColor(pal.codeFg)
        val verseBgInt = Color.parseColor(pal.verseBg)
        val verseFgInt = Color.parseColor(pal.verseText)
        val personBgInt = Color.parseColor(pal.personBg)
        val personFgInt = Color.parseColor(pal.personText)
        val mutedInt = Color.parseColor(pal.muted)

        for (seg in segments) {
            val start = ssb.length
            when (seg) {
                is InlineSegment.Plain -> ssb.append(seg.text)
                is InlineSegment.Bold -> {
                    ssb.append(seg.text)
                    ssb.setSpan(StyleSpan(Typeface.BOLD), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                is InlineSegment.Italic -> {
                    ssb.append(seg.text)
                    ssb.setSpan(StyleSpan(Typeface.ITALIC), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                is InlineSegment.BoldItalic -> {
                    ssb.append(seg.text)
                    ssb.setSpan(StyleSpan(Typeface.BOLD_ITALIC), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                is InlineSegment.Strike -> {
                    ssb.append(seg.text)
                    ssb.setSpan(StrikethroughSpan(), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    ssb.setSpan(ForegroundColorSpan(mutedInt), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                is InlineSegment.Highlight -> {
                    ssb.append(seg.text)
                    ssb.setSpan(BackgroundColorSpan(highlightBgInt), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    ssb.setSpan(ForegroundColorSpan(highlightFgInt), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    ssb.setSpan(StyleSpan(Typeface.BOLD), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                is InlineSegment.Code -> {
                    ssb.append(" ${seg.text} ")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        ssb.setSpan(TypefaceSpan(monoTypeface), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    } else {
                        ssb.setSpan(TypefaceSpan("monospace"), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    ssb.setSpan(BackgroundColorSpan(codeBgInt), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    ssb.setSpan(ForegroundColorSpan(codeFgInt), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                is InlineSegment.Link -> {
                    ssb.append(seg.label)
                    ssb.setSpan(ForegroundColorSpan(accentInt), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    ssb.setSpan(UnderlineSpan(), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                is InlineSegment.VerseChip -> {
                    ssb.append(seg.displayText)
                    ssb.setSpan(ForegroundColorSpan(verseFgInt), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    val chipStyle = if (seg.isItalic) Typeface.BOLD_ITALIC else Typeface.BOLD
                    ssb.setSpan(StyleSpan(chipStyle), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    if (seg.isHighlight) {
                        ssb.setSpan(BackgroundColorSpan(highlightBgInt), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    if (seg.isStrike) {
                        ssb.setSpan(StrikethroughSpan(), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
                is InlineSegment.PersonChip -> {
                    ssb.append(" ${seg.displayText} ")
                    ssb.setSpan(
                        BackgroundColorSpan(if (seg.isHighlight) highlightBgInt else personBgInt),
                        start,
                        ssb.length,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    ssb.setSpan(ForegroundColorSpan(personFgInt), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    val chipStyle = if (seg.isItalic) Typeface.BOLD_ITALIC else Typeface.BOLD
                    ssb.setSpan(StyleSpan(chipStyle), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    if (seg.isStrike) {
                        ssb.setSpan(StrikethroughSpan(), start, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
            }
        }
        if (mutedStrike && ssb.isNotEmpty()) {
            ssb.setSpan(StrikethroughSpan(), 0, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            ssb.setSpan(ForegroundColorSpan(mutedInt), 0, ssb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return ssb
    }

    private sealed class RenderSlice {
        abstract val height: Float
        abstract val spaceAfter: Float
        open val keepWithNext: Boolean get() = false

        abstract fun draw(canvas: Canvas, x: Float, top: Float, contentWidth: Float, pageWidth: Float)

        class HeaderSlice(
            override val height: Float,
            override val spaceAfter: Float,
            private val badgeText: String,
            private val domBg: Int,
            private val domFg: Int,
            private val domTextPaint: TextPaint,
            private val titleLayout: StaticLayout,
            private val metaLine: String,
            private val smallPaint: TextPaint,
            private val dividerColor: Int,
            private val u: Float
        ) : RenderSlice() {
            override fun draw(canvas: Canvas, x: Float, top: Float, contentWidth: Float, pageWidth: Float) {
                var curY = top
                val badgeW = domTextPaint.measureText(badgeText)
                val badgeH = 13.5f * u
                canvas.drawRoundRect(
                    RectF(x, curY, x + badgeW + 10f * u, curY + badgeH),
                    4f * u, 4f * u,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = domBg }
                )
                canvas.drawText(badgeText, x + 5f * u, curY + 9.6f * u, domTextPaint)
                curY += badgeH + 4f * u

                canvas.save()
                canvas.translate(x, curY)
                titleLayout.draw(canvas)
                canvas.restore()
                curY += titleLayout.height + 3.5f * u

                if (metaLine.isNotBlank()) {
                    canvas.drawText(metaLine, x, curY + 8.5f * u, smallPaint)
                }
            }
        }

        class HeadingSlice(
            override val height: Float,
            override val spaceAfter: Float,
            private val level: Int,
            private val layout: StaticLayout,
            private val bgColor: Int,
            private val stripeColor: Int,
            private val u: Float
        ) : RenderSlice() {
            override val keepWithNext: Boolean = true
            private fun withAlphaFactor(colorInt: Int, factor: Float): Int {
                val a = (Color.alpha(colorInt) * factor).roundToInt().coerceIn(0, 255)
                return Color.argb(a, Color.red(colorInt), Color.green(colorInt), Color.blue(colorInt))
            }

            override fun draw(canvas: Canvas, x: Float, top: Float, contentWidth: Float, pageWidth: Float) {
                val totalW = pageWidth.coerceAtLeast(x + contentWidth)
                val washShader = LinearGradient(
                    0f, top, totalW, top,
                    intArrayOf(
                        withAlphaFactor(bgColor, 0.16f),
                        bgColor,
                        bgColor,
                        withAlphaFactor(bgColor, 0.16f)
                    ),
                    floatArrayOf(0f, 0.05f, 0.95f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, top, totalW, top + height, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = washShader })

                val vertPad = if (level <= 2) 5f * u else 4f * u
                canvas.save()
                canvas.translate(x, top + vertPad)
                layout.draw(canvas)
                canvas.restore()
            }
        }

        class LayoutLinesSlice(
            private val layout: StaticLayout,
            private val startLine: Int,
            private val endLine: Int,
            override val spaceAfter: Float
        ) : RenderSlice() {
            private val sliceTop = layout.getLineTop(startLine).toFloat()
            private val sliceBottom = layout.getLineBottom(endLine - 1).toFloat()
            override val height: Float = (sliceBottom - sliceTop).coerceAtLeast(1f)

            override fun draw(canvas: Canvas, x: Float, top: Float, contentWidth: Float, pageWidth: Float) {
                canvas.save()
                canvas.clipRect(x - 2f, top - 1f, x + contentWidth + 2f, top + height + 1f)
                canvas.translate(x, top - sliceTop)
                layout.draw(canvas)
                canvas.restore()
            }
        }

        class QuoteSlice(
            override val height: Float,
            override val spaceAfter: Float,
            private val layout: StaticLayout,
            private val startLine: Int,
            private val endLine: Int,
            private val quoteBgColor: Int,
            private val accentColor: Int,
            private val u: Float
        ) : RenderSlice() {
            private val sliceTop = layout.getLineTop(startLine).toFloat()
            override fun draw(canvas: Canvas, x: Float, top: Float, contentWidth: Float, pageWidth: Float) {
                val rect = RectF(x, top, x + contentWidth, top + height)
                val radius = 6f * u
                canvas.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = quoteBgColor })

                val padXInner = 7f * u
                val padYInner = 5f * u
                val badgeD = 10f * u
                val badgeGap = 5f * u
                if (startLine == 0) {
                    val cx = x + padXInner + badgeD * 0.5f
                    val cy = top + padYInner + badgeD * 0.55f
                    canvas.drawCircle(
                        cx, cy, badgeD * 0.5f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = accentColor
                            alpha = 34
                        }
                    )
                    val markPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = accentColor
                        textSize = 9.5f * u
                        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("“", cx, cy + 4.4f * u, markPaint)
                }

                val textLeft = x + padXInner + badgeD + badgeGap
                val lineAreaH = (layout.getLineBottom(endLine - 1) - layout.getLineTop(startLine)).toFloat()
                canvas.save()
                canvas.clipRect(textLeft, top + padYInner, x + contentWidth - padXInner, top + padYInner + lineAreaH + 1f)
                canvas.translate(textLeft, top + padYInner - sliceTop)
                layout.draw(canvas)
                canvas.restore()
            }
        }

        class CalloutSlice(
            override val height: Float,
            override val spaceAfter: Float,
            private val titleLay: StaticLayout?,
            private val bodyLay: StaticLayout?,
            private val startLine: Int,
            private val endLine: Int,
            private val bgColor: Int,
            private val accentColor: Int,
            private val u: Float
        ) : RenderSlice() {
            override fun draw(canvas: Canvas, x: Float, top: Float, contentWidth: Float, pageWidth: Float) {
                val rect = RectF(x, top, x + contentWidth, top + height)
                val radius = 6f * u
                canvas.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })

                val padInner = 7.5f * u
                var innerY = top + 5.5f * u
                if (titleLay != null) {
                    val pillSize = 8f * u
                    val pillRect = RectF(x + padInner, innerY + 1.5f * u, x + padInner + pillSize, innerY + 1.5f * u + pillSize)
                    canvas.drawRoundRect(
                        pillRect, 2.5f * u, 2.5f * u,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = accentColor
                            alpha = 44
                        }
                    )
                    canvas.drawCircle(
                        pillRect.centerX(), pillRect.centerY(), 1.8f * u,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
                    )

                    canvas.save()
                    canvas.translate(x + padInner + pillSize + 4.5f * u, innerY)
                    titleLay.draw(canvas)
                    canvas.restore()
                    innerY += titleLay.height + 3f * u
                }
                if (bodyLay != null && endLine > startLine) {
                    val sliceTop = bodyLay.getLineTop(startLine).toFloat()
                    val sliceH = (bodyLay.getLineBottom(endLine - 1) - sliceTop)
                    canvas.save()
                    canvas.clipRect(x + padInner, innerY, x + contentWidth - padInner, innerY + sliceH + 1f)
                    canvas.translate(x + padInner, innerY - sliceTop)
                    bodyLay.draw(canvas)
                    canvas.restore()
                }
            }
        }

        class ListItemSlice(
            override val height: Float,
            override val spaceAfter: Float,
            private val item: MarkdownListItem,
            private val layout: StaticLayout,
            private val indentPx: Float,
            private val markerWidthPx: Float,
            private val bodyTextPx: Float,
            private val accentColor: Int,
            private val mutedColor: Int,
            private val successColor: Int,
            private val numPaint: TextPaint,
            private val checkMarkPaint: TextPaint,
            private val u: Float
        ) : RenderSlice() {
            override fun draw(canvas: Canvas, x: Float, top: Float, contentWidth: Float, pageWidth: Float) {
                val startX = x + indentPx
                when {
                    item.isChecklist -> {
                        val boxSize = 9.5f * u
                        val boxRect = RectF(startX, top + 2f * u, startX + boxSize, top + 2f * u + boxSize)
                        if (item.checked) {
                            canvas.drawRoundRect(boxRect, 2.4f * u, 2.4f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = successColor })
                            canvas.drawText("✓", startX + boxSize * 0.5f, top + 9.5f * u, checkMarkPaint)
                        } else {
                            canvas.drawRoundRect(
                                boxRect, 2.4f * u, 2.4f * u,
                                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = accentColor
                                    style = Paint.Style.STROKE
                                    strokeWidth = 1f * u
                                }
                            )
                        }
                    }
                    item.ordered -> {
                        canvas.drawText("${item.orderNumber}.", startX, top + bodyTextPx * 0.95f, numPaint)
                    }
                    else -> {
                        val cy = top + bodyTextPx * 0.52f
                        when (item.level) {
                            0 -> canvas.drawRoundRect(
                                RectF(startX + 1.5f * u, cy - 2.3f * u, startX + 6.1f * u, cy + 2.3f * u),
                                1.2f * u, 1.2f * u,
                                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
                            )
                            1 -> canvas.drawRect(
                                RectF(startX + 0.8f * u, cy - 0.8f * u, startX + 7f * u, cy + 0.8f * u),
                                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedColor }
                            )
                            else -> canvas.drawCircle(
                                startX + 4f * u, cy, 2.1f * u,
                                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = accentColor
                                    style = Paint.Style.STROKE
                                    strokeWidth = 1f * u
                                }
                            )
                        }
                    }
                }
                canvas.save()
                canvas.translate(startX + markerWidthPx, top)
                layout.draw(canvas)
                canvas.restore()
            }
        }

        class TableHeaderSlice(
            val tableId: Int,
            override val height: Float,
            val colWidths: FloatArray,
            private val headerLayouts: List<StaticLayout>,
            private val cellPadX: Float,
            private val cellPadY: Float,
            private val headBgInt: Int,
            private val gridPaint: Paint
        ) : RenderSlice() {
            override val spaceAfter: Float = 0f
            override val keepWithNext: Boolean = true
            override fun draw(canvas: Canvas, x: Float, top: Float, contentWidth: Float, pageWidth: Float) {
                canvas.drawRect(x, top, x + contentWidth, top + height, Paint().apply { color = headBgInt })
                var cx = x
                for (c in colWidths.indices) {
                    canvas.save()
                    canvas.translate(cx + cellPadX, top + cellPadY)
                    headerLayouts[c].draw(canvas)
                    canvas.restore()
                    cx += colWidths[c]
                }
            }
        }

        class TableRowSlice(
            val tableId: Int,
            val isLastRow: Boolean,
            override val height: Float,
            override val spaceAfter: Float,
            val headerSlice: TableHeaderSlice,
            private val colWidths: FloatArray,
            private val cellLayouts: List<StaticLayout>,
            private val cellPadX: Float,
            private val cellPadY: Float,
            private val rowBgInt: Int,
            private val gridPaint: Paint
        ) : RenderSlice() {
            override fun draw(canvas: Canvas, x: Float, top: Float, contentWidth: Float, pageWidth: Float) {
                canvas.drawRect(x, top, x + contentWidth, top + height, Paint().apply { color = rowBgInt })
                var cx = x
                for (c in colWidths.indices) {
                    canvas.save()
                    canvas.translate(cx + cellPadX, top + cellPadY)
                    cellLayouts[c].draw(canvas)
                    canvas.restore()
                    cx += colWidths[c]
                }
            }
        }

        class CodeSlice(
            override val height: Float,
            override val spaceAfter: Float,
            private val layout: StaticLayout,
            private val startLine: Int,
            private val endLine: Int,
            private val codeBgInt: Int,
            private val borderColor: Int,
            private val u: Float
        ) : RenderSlice() {
            private val sliceTop = layout.getLineTop(startLine).toFloat()
            override fun draw(canvas: Canvas, x: Float, top: Float, contentWidth: Float, pageWidth: Float) {
                val rect = RectF(x, top, x + contentWidth, top + height)
                val radius = 4.8f * u
                canvas.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = codeBgInt })
                val lineAreaH = (layout.getLineBottom(endLine - 1) - sliceTop)
                canvas.save()
                canvas.clipRect(x + 7f * u, top + 5.5f * u, x + contentWidth - 7f * u, top + 5.5f * u + lineAreaH + 1f)
                canvas.translate(x + 7f * u, top + 5.5f * u - sliceTop)
                layout.draw(canvas)
                canvas.restore()
            }
        }

        class HrSlice(
            override val height: Float,
            override val spaceAfter: Float,
            private val borderColor: Int,
            private val u: Float
        ) : RenderSlice() {
            override fun draw(canvas: Canvas, x: Float, top: Float, contentWidth: Float, pageWidth: Float) {
                canvas.drawLine(
                    x, top + height * 0.5f, x + contentWidth, top + height * 0.5f,
                    Paint().apply {
                        color = borderColor
                        strokeWidth = 0.8f * u
                    }
                )
            }
        }

        class OrnamentSlice(
            override val height: Float,
            override val spaceAfter: Float,
            private val accentColor: Int,
            private val textSize: Float
        ) : RenderSlice() {
            override fun draw(canvas: Canvas, x: Float, top: Float, contentWidth: Float, pageWidth: Float) {
                val p = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
                    color = accentColor
                    this.textSize = this@OrnamentSlice.textSize
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("✦   ✦   ✦", x + contentWidth * 0.5f, top + height * 0.68f, p)
            }
        }
    }

    private fun makeTextPaint(
        colorInt: Int,
        size: Float,
        tf: Typeface,
        style: Int = Typeface.NORMAL
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
        color = colorInt
        textSize = size
        typeface = if (style == Typeface.NORMAL) tf else Typeface.create(tf, style)
    }

    private fun makeLayout(
        text: CharSequence,
        paint: TextPaint,
        widthPx: Float,
        lineMult: Float,
        justifyText: Boolean,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        allowJustify: Boolean = false
    ): StaticLayout {
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.roundToInt().coerceAtLeast(32))
            .setAlignment(alignment)
            .setLineSpacing(0f, lineMult)
        if (allowJustify && justifyText && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
        }
        return builder.build()
    }

    private fun buildSlices(
        entry: JournalEntry,
        collectionName: String?,
        display: DisplaySettings,
        people: List<PersonItem>,
        contentWidth: Float,
        maxPageBodyHeight: Float?,
        u: Float,
        pal: Palette
    ): List<RenderSlice> {
        val fonts = loadTypefaces(display)
        val blocks = MarkdownParser.parseBlocks(entry.content, display.keepLineBreaks)
        val scope = BibleParser.getEntryScope(entry)

        val surfaceColor = Color.parseColor(pal.surface)
        val borderColor = Color.parseColor(pal.border)
        val borderStrongColor = Color.parseColor(pal.borderStrong)
        val textColor = Color.parseColor(pal.text)
        val mutedColor = Color.parseColor(pal.muted)
        val accentColor = Color.parseColor(pal.accent)
        val successColor = Color.parseColor(pal.success)
        val (domBgHex, domFgHex) = pal.domainColors(entry.domain)

        // Strict typography bounds: headers 12-14px (scaled by u), minimum 10px anywhere
        val titlePt = 14f * u
        val bodyPt = (10.5f * display.scale).coerceIn(10f, 11.5f) * u
        val smallPt = 10f * u
        val lineMult = (display.lineHeight / 1.18f).coerceIn(1.0f, 2.2f)
        val blockGap = (display.stackGapDp * 0.85f + 5f) * u

        val titlePaint = makeTextPaint(textColor, titlePt, fonts.heading, Typeface.BOLD)
        val bodyPaint = makeTextPaint(textColor, bodyPt, fonts.body, Typeface.NORMAL)
        val tableHeadPaint = makeTextPaint(Color.parseColor(pal.navActiveFg), smallPt, fonts.heading, Typeface.BOLD)
        val tableCellPaint = makeTextPaint(textColor, smallPt, fonts.body, Typeface.NORMAL)
        val codePaint = makeTextPaint(textColor, smallPt, fonts.mono, Typeface.NORMAL)
        val smallPaint = makeTextPaint(mutedColor, smallPt, Typeface.SANS_SERIF, Typeface.NORMAL)

        val slices = mutableListOf<RenderSlice>()

        // Header slice
        val showRef = entry.domain == DomainType.BIBELNOTIZ || entry.domain == DomainType.GESICHT || entry.domain == DomainType.EINDRUCK
        val showStatus = entry.domain == DomainType.PREDIGT
        val badgeText = if (showStatus) {
            "${entry.domain.label.uppercase()}  ·  ${entry.status.label.uppercase()}"
        } else {
            entry.domain.label.uppercase()
        }
        val domTextPaint = makeTextPaint(Color.parseColor(domFgHex), smallPt, fonts.heading, Typeface.BOLD)
        val titleLayout = makeLayout(entry.title.ifBlank { "Ohne Titel" }, titlePaint, contentWidth, lineMult, display.justifyText)
        val metaParts = buildList {
            if (!collectionName.isNullOrBlank()) add(collectionName)
            if (showStatus) add(entry.status.label)
            if (entry.date.isNotBlank()) add(entry.date)
            if (showRef) {
                val refOut = BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText)
                if (refOut.isNotBlank()) add(refOut)
            }
            if (entry.domain == DomainType.PREDIGT && entry.targetMinutes > 0) add("${entry.targetMinutes} Min")
        }
        val metaLine = metaParts.joinToString("  ·  ")
        val headerH = (13.5f * u) + (4f * u) + titleLayout.height + (3.5f * u) +
            (if (metaLine.isNotBlank()) 12.5f * u else 0f) + (3f * u)
        slices.add(
            RenderSlice.HeaderSlice(
                height = headerH,
                spaceAfter = blockGap,
                badgeText = badgeText,
                domBg = Color.parseColor(domBgHex),
                domFg = Color.parseColor(domFgHex),
                domTextPaint = domTextPaint,
                titleLayout = titleLayout,
                metaLine = metaLine,
                smallPaint = smallPaint,
                dividerColor = borderColor,
                u = u
            )
        )

        var tableIdCounter = 0

        for (block in blocks) {
            when (block) {
                is MarkdownBlock.Heading -> {
                    val band = pal.headingBand(block.level)
                    val hPt = when (block.level) {
                        1 -> 13.5f * u
                        2 -> 12.5f * u
                        3 -> 12.0f * u
                        4 -> 11.5f * u
                        5 -> 11.0f * u
                        else -> 10.5f * u
                    }
                    val hPaint = makeTextPaint(Color.parseColor(band.fg), hPt, fonts.heading, Typeface.BOLD)
                    val rich = buildSpannable(block.text, scope?.book, people, entry.domain, pal, fonts.mono)
                    val layout = makeLayout(rich, hPaint, contentWidth, lineMult, display.justifyText)
                    val vertPad = if (block.level <= 2) 5f * u else 4f * u
                    val bandH = layout.height + vertPad * 2f
                    slices.add(
                        RenderSlice.HeadingSlice(
                            height = bandH,
                            spaceAfter = blockGap,
                            level = block.level,
                            layout = layout,
                            bgColor = Color.parseColor(band.bg),
                            stripeColor = Color.parseColor(band.stripe),
                            u = u
                        )
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    val rich = buildSpannable(block.text, scope?.book, people, entry.domain, pal, fonts.mono)
                    val layout = makeLayout(rich, bodyPaint, contentWidth, lineMult, display.justifyText, allowJustify = true)
                    if (maxPageBodyHeight == null || layout.lineCount <= 1) {
                        slices.add(RenderSlice.LayoutLinesSlice(layout, 0, layout.lineCount, blockGap))
                    } else {
                        // Chunk long paragraphs cleanly by line groups (~6 lines max per slice for smooth page breaks)
                        val chunkLines = 6
                        var line = 0
                        while (line < layout.lineCount) {
                            val end = (line + chunkLines).coerceAtMost(layout.lineCount)
                            val gap = if (end == layout.lineCount) blockGap else 0f
                            slices.add(RenderSlice.LayoutLinesSlice(layout, line, end, gap))
                            line = end
                        }
                    }
                }

                is MarkdownBlock.Blockquote -> {
                    val joined = block.lines.joinToString("\n")
                    val rich = buildSpannable(joined, scope?.book, people, entry.domain, pal, fonts.mono)
                    val qPaint = makeTextPaint(textColor, bodyPt, fonts.body, Typeface.ITALIC)
                    val quoteTextW = (contentWidth - 29f * u).coerceAtLeast(60f * u)
                    val layout = makeLayout(rich, qPaint, quoteTextW, lineMult, display.justifyText, allowJustify = true)
                    val fullH = layout.height + 10f * u
                    val quoteBgColor = Color.parseColor(pal.quoteBg)
                    if (maxPageBodyHeight == null || fullH <= maxPageBodyHeight * 0.85f || layout.lineCount <= 1) {
                        slices.add(
                            RenderSlice.QuoteSlice(
                                height = fullH,
                                spaceAfter = blockGap,
                                layout = layout,
                                startLine = 0,
                                endLine = layout.lineCount,
                                quoteBgColor = quoteBgColor,
                                accentColor = accentColor,
                                u = u
                            )
                        )
                    } else {
                        val linesPerSlice = 8
                        var line = 0
                        while (line < layout.lineCount) {
                            val end = (line + linesPerSlice).coerceAtMost(layout.lineCount)
                            val sliceH = (layout.getLineBottom(end - 1) - layout.getLineTop(line)) + 10f * u
                            val gap = if (end == layout.lineCount) blockGap else 2f * u
                            slices.add(
                                RenderSlice.QuoteSlice(
                                    height = sliceH,
                                    spaceAfter = gap,
                                    layout = layout,
                                    startLine = line,
                                    endLine = end,
                                    quoteBgColor = quoteBgColor,
                                    accentColor = accentColor,
                                    u = u
                                )
                            )
                            line = end
                        }
                    }
                }

                is MarkdownBlock.Callout -> {
                    val (cAccentHex, cBgHex) = pal.calloutColors(block.kind)
                    val cAccent = Color.parseColor(cAccentHex)
                    val cBg = Color.parseColor(cBgHex)
                    val titleStr = block.title.ifBlank { block.kind.defaultTitle }
                    val cTitlePaint = makeTextPaint(cAccent, max(smallPt, bodyPt * 0.96f), fonts.heading, Typeface.BOLD)
                    val titleLay = makeLayout(titleStr, cTitlePaint, (contentWidth - 28f * u).coerceAtLeast(60f * u), lineMult, display.justifyText)
                    val joinedBody = block.lines.joinToString("\n")
                    val bodyLay = if (joinedBody.isNotBlank()) {
                        val rich = buildSpannable(joinedBody, scope?.book, people, entry.domain, pal, fonts.mono)
                        makeLayout(rich, bodyPaint, (contentWidth - 15f * u).coerceAtLeast(60f * u), lineMult, display.justifyText, allowJustify = true)
                    } else null
                    val boxH = 5.5f * u + titleLay.height + (if (bodyLay != null) 3f * u + bodyLay.height else 0f) + 5.5f * u
                    if (maxPageBodyHeight == null || bodyLay == null || boxH <= maxPageBodyHeight * 0.85f || bodyLay.lineCount <= 1) {
                        slices.add(
                            RenderSlice.CalloutSlice(
                                height = boxH,
                                spaceAfter = blockGap,
                                titleLay = titleLay,
                                bodyLay = bodyLay,
                                startLine = 0,
                                endLine = bodyLay?.lineCount ?: 0,
                                bgColor = cBg,
                                accentColor = cAccent,
                                u = u
                            )
                        )
                    } else {
                        val linesPerSlice = 8
                        var line = 0
                        while (line < bodyLay.lineCount) {
                            val end = (line + linesPerSlice).coerceAtMost(bodyLay.lineCount)
                            val activeTitle = if (line == 0) titleLay else null
                            val bodyH = (bodyLay.getLineBottom(end - 1) - bodyLay.getLineTop(line)).toFloat()
                            val h = 5.5f * u + (if (activeTitle != null) activeTitle.height + 3f * u else 0f) + bodyH + 5.5f * u
                            val gap = if (end == bodyLay.lineCount) blockGap else 2f * u
                            slices.add(
                                RenderSlice.CalloutSlice(
                                    height = h,
                                    spaceAfter = gap,
                                    titleLay = activeTitle,
                                    bodyLay = bodyLay,
                                    startLine = line,
                                    endLine = end,
                                    bgColor = cBg,
                                    accentColor = cAccent,
                                    u = u
                                )
                            )
                            line = end
                        }
                    }
                }

                is MarkdownBlock.ListBlock -> {
                    val itemGap = 4f * u
                    val numPaint = makeTextPaint(accentColor, bodyPt, fonts.heading, Typeface.BOLD)
                    val checkMarkPaint = makeTextPaint(Color.WHITE, max(smallPt, 8f * u), Typeface.SANS_SERIF, Typeface.BOLD).apply {
                        textAlign = Paint.Align.CENTER
                    }
                    block.items.forEachIndexed { idx, item ->
                        val indentPx = item.level * 12f * u
                        val markerW = if (item.ordered) 17f * u else 14f * u
                        val availW = (contentWidth - indentPx - markerW).coerceAtLeast(45f * u)
                        val rich = buildSpannable(
                            text = item.text,
                            scopeBook = scope?.book,
                            people = people,
                            domain = entry.domain,
                            pal = pal,
                            monoTypeface = fonts.mono,
                            mutedStrike = item.isChecklist && item.checked
                        )
                        val lay = makeLayout(rich, bodyPaint, availW, lineMult, display.justifyText)
                        val isLast = idx == block.items.lastIndex
                        slices.add(
                            RenderSlice.ListItemSlice(
                                height = lay.height.toFloat(),
                                spaceAfter = if (isLast) blockGap else itemGap,
                                item = item,
                                layout = lay,
                                indentPx = indentPx,
                                markerWidthPx = markerW,
                                bodyTextPx = bodyPt,
                                accentColor = accentColor,
                                mutedColor = mutedColor,
                                successColor = successColor,
                                numPaint = numPaint,
                                checkMarkPaint = checkMarkPaint,
                                u = u
                            )
                        )
                    }
                }

                is MarkdownBlock.TableBlock -> {
                    val tableId = ++tableIdCounter
                    val colCount = maxOf(block.headers.size, block.rows.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
                    val cellPadX = 5.5f * u
                    val cellPadY = 4.5f * u
                    val natural = FloatArray(colCount) { c ->
                        val hTxt = MarkdownParser.stripInlineFormatting(block.headers.getOrNull(c).orEmpty())
                        var maxW = Layout.getDesiredWidth(hTxt.ifEmpty { " " }, tableHeadPaint) + cellPadX * 2f
                        block.rows.take(60).forEach { row ->
                            val cTxt = MarkdownParser.stripInlineFormatting(row.getOrNull(c).orEmpty())
                            val w = Layout.getDesiredWidth(cTxt.ifEmpty { " " }, tableCellPaint) + cellPadX * 2f
                            if (w > maxW) maxW = w
                        }
                        maxW.coerceIn(42f * u, contentWidth * 0.72f)
                    }
                    val sumNat = natural.sum().coerceAtLeast(1f)
                    val colWidths = FloatArray(colCount) { c -> (natural[c] / sumNat) * contentWidth }
                    val colAligns = Array(colCount) { c ->
                        when (block.alignments.getOrNull(c) ?: TableAlign.LEFT) {
                            TableAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                            TableAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                            TableAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
                        }
                    }

                    val headerLayouts = (0 until colCount).map { c ->
                        val rich = buildSpannable(block.headers.getOrNull(c).orEmpty(), scope?.book, people, entry.domain, pal, fonts.mono)
                        makeLayout(rich, tableHeadPaint, (colWidths[c] - cellPadX * 2f).coerceAtLeast(16f * u), lineMult, display.justifyText, colAligns[c])
                    }
                    val headerH = (headerLayouts.maxOfOrNull { it.height } ?: (10f * u).roundToInt()) + cellPadY * 2f
                    val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = borderStrongColor
                        style = Paint.Style.STROKE
                        strokeWidth = 0.8f * u
                    }
                    val headSlice = RenderSlice.TableHeaderSlice(
                        tableId = tableId,
                        height = headerH,
                        colWidths = colWidths,
                        headerLayouts = headerLayouts,
                        cellPadX = cellPadX,
                        cellPadY = cellPadY,
                        headBgInt = Color.parseColor(pal.navActiveBg),
                        gridPaint = gridPaint
                    )
                    slices.add(headSlice)

                    val zebraBgInt = Color.parseColor(pal.zebra)
                    block.rows.forEachIndexed { rIdx, row ->
                        val cellLayouts = (0 until colCount).map { c ->
                            val rich = buildSpannable(row.getOrNull(c).orEmpty(), scope?.book, people, entry.domain, pal, fonts.mono)
                            makeLayout(rich, tableCellPaint, (colWidths[c] - cellPadX * 2f).coerceAtLeast(16f * u), lineMult, display.justifyText, colAligns[c])
                        }
                        val rowH = (cellLayouts.maxOfOrNull { it.height } ?: (10f * u).roundToInt()) + cellPadY * 2f
                        val isLast = rIdx == block.rows.lastIndex
                        slices.add(
                            RenderSlice.TableRowSlice(
                                tableId = tableId,
                                isLastRow = isLast,
                                height = rowH,
                                spaceAfter = if (isLast) blockGap else 0f,
                                headerSlice = headSlice,
                                colWidths = colWidths,
                                cellLayouts = cellLayouts,
                                cellPadX = cellPadX,
                                cellPadY = cellPadY,
                                rowBgInt = if (rIdx % 2 == 1) zebraBgInt else surfaceColor,
                                gridPaint = gridPaint
                            )
                        )
                    }
                    if (block.rows.isEmpty()) {
                        // Ensure trailing spacing if header-only table
                        slices.add(RenderSlice.HrSlice(0f, blockGap, Color.TRANSPARENT, u))
                    }
                }

                is MarkdownBlock.CodeBlock -> {
                    val layout = makeLayout(block.code, codePaint, contentWidth - 14f * u, 1.32f, false)
                    val fullH = layout.height + 11f * u
                    val codeBgInt = Color.parseColor(pal.codeBg)
                    if (maxPageBodyHeight == null || fullH <= maxPageBodyHeight * 0.85f || layout.lineCount <= 1) {
                        slices.add(
                            RenderSlice.CodeSlice(
                                height = fullH,
                                spaceAfter = blockGap,
                                layout = layout,
                                startLine = 0,
                                endLine = layout.lineCount,
                                codeBgInt = codeBgInt,
                                borderColor = borderStrongColor,
                                u = u
                            )
                        )
                    } else {
                        val linesPerSlice = 14
                        var line = 0
                        while (line < layout.lineCount) {
                            val end = (line + linesPerSlice).coerceAtMost(layout.lineCount)
                            val h = (layout.getLineBottom(end - 1) - layout.getLineTop(line)) + 11f * u
                            val gap = if (end == layout.lineCount) blockGap else 2f * u
                            slices.add(
                                RenderSlice.CodeSlice(
                                    height = h,
                                    spaceAfter = gap,
                                    layout = layout,
                                    startLine = line,
                                    endLine = end,
                                    codeBgInt = codeBgInt,
                                    borderColor = borderStrongColor,
                                    u = u
                                )
                            )
                            line = end
                        }
                    }
                }

                MarkdownBlock.HorizontalRule -> {
                    slices.add(RenderSlice.HrSlice(8f * u, blockGap * 0.5f, borderStrongColor, u))
                }

                MarkdownBlock.OrnamentalRule -> {
                    slices.add(RenderSlice.OrnamentSlice(14f * u, blockGap * 0.5f, accentColor, max(smallPt, bodyPt * 0.92f)))
                }
            }
        }
        return slices
    }

    // -------------------------------------------------------------------------
    // PNG Export: Maximale Breite (95%), kein äußerer Rahmen, kein Border-Left
    // -------------------------------------------------------------------------
    fun renderEntryBitmap(
        entry: JournalEntry,
        collectionName: String?,
        display: DisplaySettings,
        people: List<PersonItem>
    ): Bitmap {
        val u = 2.55f
        val width = 1080
        val padX = 28 // Maximal width, no outer card frame or left accent border
        val contentWidth = (width - padX * 2).toFloat()
        val pal = paletteFor(display.themeMode, forPdf = false)
        val slices = buildSlices(entry, collectionName, display, people, contentWidth, null, u, pal)

        val topPad = 28f
        val footerReserve = 52f
        val totalSlicesHeight = slices.sumOf { (it.height + it.spaceAfter).toDouble() }.toFloat()
        val finalHeight = ceil((topPad + totalSlicesHeight + footerReserve).toDouble()).toInt().coerceIn(480, 24000)

        val bitmap = Bitmap.createBitmap(width, finalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor(pal.surface))

        var curY = topPad
        for (slice in slices) {
            if (curY + slice.height > finalHeight - footerReserve + 8f) break
            slice.draw(canvas, padX.toFloat(), curY, contentWidth, width.toFloat())
            curY += slice.height + slice.spaceAfter
        }

        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val footerPaint = makeTextPaint(Color.parseColor(pal.muted), 10f * u, Typeface.SANS_SERIF)
        canvas.drawText("Sanctuary  ·  Exportiert am $todayStr", padX.toFloat(), (finalHeight - 20).toFloat(), footerPaint)
        return bitmap
    }

    // -------------------------------------------------------------------------
    // PDF Export: Natives PdfDocument + PrintDocumentAdapter (WebView-frei!)
    // Exakter 1 cm Seitenrand (1cm 1cm 1cm 1cm), 10-14px Typo, volle Farben
    // -------------------------------------------------------------------------
    private data class PlacedSlice(val slice: RenderSlice, val y: Float)
    private data class PdfLayoutPlan(
        val pageWidthPt: Int,
        val pageHeightPt: Int,
        val marginLeftPt: Float,
        val marginTopPt: Float,
        val marginBottomPt: Float,
        val contentWidthPt: Float,
        val palette: Palette,
        val pages: List<List<PlacedSlice>>
    )

    private fun buildPdfPlan(
        entry: JournalEntry,
        collectionName: String?,
        display: DisplaySettings,
        people: List<PersonItem>,
        attrs: PrintAttributes
    ): PdfLayoutPlan {
        // 1 inch = 72 pt = 2.54 cm => 1 cm = 28.3465 pt
        val oneCmPt = 72f / 2.54f
        val pageW = (((attrs.mediaSize?.widthMils ?: 8270) * 72f) / 1000f).roundToInt().coerceAtLeast(300)
        val pageH = (((attrs.mediaSize?.heightMils ?: 11690) * 72f) / 1000f).roundToInt().coerceAtLeast(400)

        val minL = ((attrs.minMargins?.leftMils ?: 0) * 72f) / 1000f
        val minT = ((attrs.minMargins?.topMils ?: 0) * 72f) / 1000f
        val minR = ((attrs.minMargins?.rightMils ?: 0) * 72f) / 1000f
        val minB = ((attrs.minMargins?.bottomMils ?: 0) * 72f) / 1000f

        val mL = max(oneCmPt, minL)
        val mT = max(oneCmPt, minT)
        val mR = max(oneCmPt, minR)
        val mB = max(oneCmPt, minB)

        val contentW = (pageW - mL - mR).coerceAtLeast(180f)
        val footerAreaH = 18f
        val contentBottom = (pageH - mB - footerAreaH).coerceAtLeast(mT + 120f)
        val usableBodyH = contentBottom - mT

        val pal = paletteFor(display.themeMode, forPdf = true)
        val slices = buildSlices(entry, collectionName, display, people, contentW, usableBodyH, 1f, pal)

        val pages = mutableListOf<MutableList<PlacedSlice>>()
        var currentPage = mutableListOf<PlacedSlice>()
        var curY = mT

        fun finishCurrentPage() {
            if (currentPage.isNotEmpty()) {
                pages.add(currentPage)
                currentPage = mutableListOf()
            }
            curY = mT
        }

        slices.forEachIndexed { idx, slice ->
            val nextSlice = slices.getOrNull(idx + 1)
            val neededH = if (slice.keepWithNext && nextSlice != null) {
                slice.height + slice.spaceAfter + nextSlice.height.coerceAtMost(48f)
            } else {
                slice.height
            }

            if (curY > mT + 1f && curY + neededH > contentBottom) {
                finishCurrentPage()
                // Repeat table header automatically when a table continues onto a new page
                if (slice is RenderSlice.TableRowSlice) {
                    val repHeader = slice.headerSlice
                    currentPage.add(PlacedSlice(repHeader, curY))
                    curY += repHeader.height
                }
            }

            currentPage.add(PlacedSlice(slice, curY))
            curY += slice.height + slice.spaceAfter
        }

        if (currentPage.isNotEmpty() || pages.isEmpty()) {
            pages.add(currentPage)
        }

        return PdfLayoutPlan(
            pageWidthPt = pageW,
            pageHeightPt = pageH,
            marginLeftPt = mL,
            marginTopPt = mT,
            marginBottomPt = mB,
            contentWidthPt = contentW,
            palette = pal,
            pages = pages
        )
    }

    fun printEntryAsPdf(
        activity: Activity,
        entry: JournalEntry,
        collectionName: String?,
        display: DisplaySettings,
        people: List<PersonItem>
    ) {
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val jobName = "Sanctuary - ${entry.title.ifBlank { "Eintrag" }}"
        val adapter = EntryPdfPrintAdapter(
            entry = entry,
            collectionName = collectionName,
            display = display,
            people = people,
            jobName = jobName
        )
        val defaultAttrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, defaultAttrs)
    }

    private inner class EntryPdfPrintAdapter(
        private val entry: JournalEntry,
        private val collectionName: String?,
        private val display: DisplaySettings,
        private val people: List<PersonItem>,
        private val jobName: String
    ) : PrintDocumentAdapter() {

        private var activeAttrs: PrintAttributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        private var cachedPlan: PdfLayoutPlan? = null

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            activeAttrs = newAttributes
            val plan = buildPdfPlan(entry, collectionName, display, people, newAttributes)
            cachedPlan = plan
            val info = PrintDocumentInfo.Builder(jobName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(plan.pages.size)
                .build()
            callback.onLayoutFinished(info, newAttributes != oldAttributes)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onWriteCancelled()
                return
            }
            val plan = cachedPlan ?: buildPdfPlan(entry, collectionName, display, people, activeAttrs)
            val totalPages = plan.pages.size
            val (selectedIndices, writtenRanges) = resolveWrittenPages(pages, totalPages)

            val pdfDoc = PdfDocument()
            try {
                val pal = plan.palette
                val paperBgInt = Color.parseColor(pal.paperBg)
                val borderInt = Color.parseColor(pal.border)
                val mutedInt = Color.parseColor(pal.muted)
                val footerPaint = makeTextPaint(mutedInt, 10f, Typeface.SANS_SERIF)
                val pageNumPaint = makeTextPaint(mutedInt, 10f, Typeface.SANS_SERIF).apply {
                    textAlign = Paint.Align.RIGHT
                }
                val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

                for (pageIdx in 0 until totalPages) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return
                    }
                    if (pageIdx !in selectedIndices) continue

                    val pageInfo = PdfDocument.PageInfo.Builder(plan.pageWidthPt, plan.pageHeightPt, pageIdx + 1).create()
                    val page = pdfDoc.startPage(pageInfo)
                    val canvas = page.canvas

                    // Fill paper background (white for Light, warm parchment for Sepia)
                    canvas.drawColor(paperBgInt)

                    val placed = plan.pages[pageIdx]
                    for (item in placed) {
                        item.slice.draw(canvas, plan.marginLeftPt, item.y, plan.contentWidthPt, plan.pageWidthPt.toFloat())
                    }

                    // Footer strictly inside bottom 1cm margin boundary (borderless)
                    val footerBaselineY = plan.pageHeightPt - plan.marginBottomPt - 2f
                    canvas.drawText("Sanctuary · Exportiert am $todayStr", plan.marginLeftPt, footerBaselineY, footerPaint)
                    canvas.drawText(
                        "Seite ${pageIdx + 1} / $totalPages",
                        plan.marginLeftPt + plan.contentWidthPt,
                        footerBaselineY,
                        pageNumPaint
                    )

                    pdfDoc.finishPage(page)
                }

                FileOutputStream(destination.fileDescriptor).use { out ->
                    pdfDoc.writeTo(out)
                    out.flush()
                }
                callback.onWriteFinished(writtenRanges)
            } catch (t: Throwable) {
                callback.onWriteFailed(t.message ?: "PDF-Export fehlgeschlagen")
            } finally {
                pdfDoc.close()
            }
        }

        private fun resolveWrittenPages(requested: Array<out PageRange>, pageCount: Int): Pair<Set<Int>, Array<PageRange>> {
            if (pageCount <= 0) return emptySet<Int>() to emptyArray()
            if (requested.any { it == PageRange.ALL_PAGES }) {
                return (0 until pageCount).toSet() to arrayOf(PageRange(0, pageCount - 1))
            }
            val indices = sortedSetOf<Int>()
            val outRanges = mutableListOf<PageRange>()
            for (range in requested) {
                val start = range.start.coerceAtLeast(0)
                val end = range.end.coerceAtMost(pageCount - 1)
                if (start <= end) {
                    for (i in start..end) indices.add(i)
                    outRanges.add(PageRange(start, end))
                }
            }
            return indices to outRanges.toTypedArray()
        }
    }
}
