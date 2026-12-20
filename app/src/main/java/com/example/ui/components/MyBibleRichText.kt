package com.example.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import com.example.data.BibleRef
import com.example.domain.BibleParser
import com.example.ui.theme.LocalSanctuaryColors
import java.util.Locale

private const val TAG_BIBLE = "MYBIBLE_REF"
private const val TAG_STRONG = "MYBIBLE_STRONG"
private const val TAG_DICT = "MYBIBLE_DICT"

/**
 * Interactive MyBible HTML renderer for Commentaries & Dictionaries.
 * Supports:
 * - Rich text formatting (`<b>`, `<i>`, `<u>`, `<p>`, `<br>`, `<li>`, `<h3>`..`<h6>`)
 * - MyBible native links: `<a href="B:430 1:1">` (Bible), `<a href="S:G3056">` (Strong's), `<a href="D:Gnade">` (Dictionary)
 * - Automatic plain-text German Bible verse recognition via [BibleParser]
 * - Automatic plain-text Strong's code recognition (`G3056`, `H430`)
 *
 * Uses `addStringAnnotation` + `pointerInput(detectTapGestures)` (Compose 1.7.0 crash-safe).
 */
@Composable
fun MyBibleRichText(
    rawHtml: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    defaultBookNumber: Int? = null,
    onBibleRefClick: (BibleRef) -> Unit = {},
    onStrongClick: (String) -> Unit = {},
    onDictionaryTopicClick: (String) -> Unit = {}
) {
    val palette = LocalSanctuaryColors.current
    val bibleLinkColor = palette.verseText
    val strongLinkColor = palette.symbolText
    val dictLinkColor = palette.personText

    val annotated = remember(rawHtml, defaultBookNumber, bibleLinkColor, strongLinkColor, dictLinkColor) {
        parseMyBibleHtmlToAnnotatedString(
            rawHtml = rawHtml,
            bibleColor = bibleLinkColor,
            strongColor = strongLinkColor,
            dictColor = dictLinkColor,
            defaultBookNumber = defaultBookNumber
        )
    }

    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

    Text(
        text = annotated,
        style = style,
        onTextLayout = { textLayout = it },
        modifier = modifier.pointerInput(annotated, onBibleRefClick, onStrongClick, onDictionaryTopicClick) {
            detectTapGestures { pos ->
                val layout = textLayout ?: return@detectTapGestures
                val offset = layout.getOffsetForPosition(pos)
                annotated.getStringAnnotations(tag = TAG_BIBLE, start = offset, end = offset)
                    .firstOrNull()?.let { ann ->
                        parseStoredBibleAnnotation(ann.item)?.let(onBibleRefClick)
                        return@detectTapGestures
                    }
                annotated.getStringAnnotations(tag = TAG_STRONG, start = offset, end = offset)
                    .firstOrNull()?.let { ann ->
                        onStrongClick(ann.item)
                        return@detectTapGestures
                    }
                annotated.getStringAnnotations(tag = TAG_DICT, start = offset, end = offset)
                    .firstOrNull()?.let { ann ->
                        onDictionaryTopicClick(ann.item)
                        return@detectTapGestures
                    }
            }
        }
    )
}

private val HTML_TOKEN_REGEX = Regex("""<[^>]+>|[^<]+""")
private val HREF_ATTR_REGEX = Regex("""href\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""", RegexOption.IGNORE_CASE)
private val STRONG_INLINE_REGEX = Regex("""\b([GH])0*(\d{1,5}[a-zA-Z]?)\b""")
private val MYBIBLE_BIBLE_HREF_REGEX = Regex("""^B:\s*(\d+)(?:\s+(\d+)(?::(\d+)(?:-(\d+))?)?)?""", RegexOption.IGNORE_CASE)
private val MYSWORD_BIBLE_HREF_REGEX = Regex("""^#?b(\d+)[.\s:_]+(\d+)(?:[.\s:_,]+(\d+)(?:-(\d+))?)?""", RegexOption.IGNORE_CASE)
private val NUMERIC_ENTITY_REGEX = Regex("""&#(x[0-9a-fA-F]+|\d+);""")
private val MULTI_NEWLINE_REGEX = Regex("""\n{3,}""")

private fun decodeHtmlEntities(input: String): String {
    var out = input
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&ndash;", "–")
        .replace("&mdash;", "—")
        .replace("&laquo;", "«")
        .replace("&raquo;", "»")
        .replace("&bdquo;", "„")
        .replace("&ldquo;", "“")
        .replace("&rdquo;", "”")
        .replace("&sbquo;", "‚")
        .replace("&lsquo;", "‘")
        .replace("&rsquo;", "’")
        .replace("&lsaquo;", "‹")
        .replace("&rsaquo;", "›")
        .replace("&hellip;", "…")
        .replace("&auml;", "ä")
        .replace("&ouml;", "ö")
        .replace("&uuml;", "ü")
        .replace("&Auml;", "Ä")
        .replace("&Ouml;", "Ö")
        .replace("&Uuml;", "Ü")
        .replace("&szlig;", "ß")
        .replace("&sect;", "§")
        .replace("&deg;", "°")
        .replace("&times;", "×")
    if (out.contains("&#")) {
        out = NUMERIC_ENTITY_REGEX.replace(out) { m ->
            val raw = m.groupValues[1]
            val codePoint = if (raw.startsWith("x", ignoreCase = true)) {
                raw.substring(1).toIntOrNull(16)
            } else {
                raw.toIntOrNull(10)
            }
            if (codePoint != null && codePoint in 1..0x10FFFF) {
                String(Character.toChars(codePoint))
            } else {
                m.value
            }
        }
    }
    return out
}

private fun encodeBibleAnnotation(ref: BibleRef): String =
    "${ref.book}|${ref.chapter ?: 0}|${ref.verseStart ?: 0}|${ref.verseEnd ?: 0}|${ref.chapterEnd ?: 0}"

private fun parseStoredBibleAnnotation(payload: String): BibleRef? {
    val parts = payload.split('|')
    if (parts.isEmpty() || parts[0].isBlank()) return null
    val ch = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }
    val vs = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it > 0 }
    val ve = parts.getOrNull(3)?.toIntOrNull()?.takeIf { it > 0 }
    val che = parts.getOrNull(4)?.toIntOrNull()?.takeIf { it > 0 }
    return BibleRef(book = parts[0], chapter = ch, verseStart = vs, verseEnd = ve, chapterEnd = che)
}

private fun parseMyBibleHref(hrefRaw: String, defaultBookNumber: Int?): Pair<String, String>? {
    val href = decodeHtmlEntities(hrefRaw).trim()
    if (href.isEmpty()) return null
    // MyBible format: B:470 1:1 or B:470 1:1-5
    val bibleMatch = MYBIBLE_BIBLE_HREF_REGEX.find(href)
    if (bibleMatch != null) {
        val bookNum = bibleMatch.groupValues[1].toIntOrNull() ?: return null
        val bookInfo = BibleParser.BOOK_BY_MYBIBLE_NUMBER[bookNum]
            ?: BibleParser.BOOKS.getOrNull(bookNum - 1)
            ?: return null
        val ch = bibleMatch.groupValues[2].toIntOrNull()
        val vs = bibleMatch.groupValues[3].toIntOrNull()
        val ve = bibleMatch.groupValues[4].toIntOrNull()
        val ref = BibleRef(book = bookInfo.name, chapter = ch, verseStart = vs, verseEnd = ve)
        return TAG_BIBLE to encodeBibleAnnotation(ref)
    }
    // MySword format: b40.1.1 or #b40.1.1-5 (1..66 book index or MyBible book number)
    val mySwordBible = MYSWORD_BIBLE_HREF_REGEX.find(href)
    if (mySwordBible != null) {
        val bookNum = mySwordBible.groupValues[1].toIntOrNull() ?: return null
        val bookInfo = if (bookNum in 1..BibleParser.BOOKS.size) {
            BibleParser.BOOKS[bookNum - 1]
        } else {
            BibleParser.BOOK_BY_MYBIBLE_NUMBER[bookNum]
        } ?: return null
        val ch = mySwordBible.groupValues[2].toIntOrNull()
        val vs = mySwordBible.groupValues[3].toIntOrNull()
        val ve = mySwordBible.groupValues[4].toIntOrNull()
        val ref = BibleRef(book = bookInfo.name, chapter = ch, verseStart = vs, verseEnd = ve)
        return TAG_BIBLE to encodeBibleAnnotation(ref)
    }
    // S:G3056 or S:H430 or S:3056 or #sG3056
    if (href.startsWith("S:", ignoreCase = true) || href.startsWith("#s", ignoreCase = true)) {
        val codeRaw = href.removePrefix("#").substring(2).trim()
        val norm = com.example.data.BibleLibraryManager.normalizeStrongCode(codeRaw, defaultBookNumber ?: 470)
            ?: codeRaw.uppercase(Locale.ROOT)
        if (norm.isNotEmpty()) return TAG_STRONG to norm
    }
    if (href.length >= 2 && (href[0] == 's' || href[0] == 'S') && (href[1] == 'G' || href[1] == 'H' || href[1] == 'g' || href[1] == 'h' || href[1].isDigit())) {
        val codeRaw = href.substring(1).trim()
        val norm = com.example.data.BibleLibraryManager.normalizeStrongCode(codeRaw, defaultBookNumber ?: 470)
        if (!norm.isNullOrEmpty()) return TAG_STRONG to norm
    }
    // Direct Strong's href without S: prefix (e.g. href="G427", href="H0430", or pure-digit href="427" inside Strong's entry)
    if (Regex("""^[GH]0*\d{1,5}[a-zA-Z]?$""", RegexOption.IGNORE_CASE).matches(href) ||
        Regex("""^\d{1,5}$""").matches(href)
    ) {
        val norm = com.example.data.BibleLibraryManager.normalizeStrongCode(href, defaultBookNumber ?: 470)
        if (!norm.isNullOrEmpty()) return TAG_STRONG to norm
    }
    // D:Topic or #dTopic
    if (href.startsWith("D:", ignoreCase = true)) {
        val topic = href.substring(2).trim()
        if (topic.isNotEmpty()) return TAG_DICT to topic
    }
    if (href.startsWith("#d", ignoreCase = true) && href.length > 2) {
        val topic = href.substring(2).trim()
        if (topic.isNotEmpty()) return TAG_DICT to topic
    }
    // Fallback: maybe href itself is a German Bible reference
    BibleParser.parseSingleRef(href)?.let { ref ->
        return TAG_BIBLE to encodeBibleAnnotation(ref)
    }
    return null
}

fun parseMyBibleHtmlToAnnotatedString(
    rawHtml: String,
    bibleColor: Color,
    strongColor: Color,
    dictColor: Color,
    defaultBookNumber: Int? = null
): AnnotatedString {
    if (rawHtml.isBlank()) return AnnotatedString("")
    val normalized = rawHtml
        .replace("\r\n", "\n")
        .replace("\r", "\n")
        .trim()

    val base = buildAnnotatedString {
        var boldDepth = 0
        var italicDepth = 0
        var underlineDepth = 0
        var headingDepth = 0
        var activeLink: Pair<String, String>? = null
        var linkStartIndex = -1
        var insideStrongTag = false
        var strongTagStart = -1

        fun appendNewline(doubleBreak: Boolean) {
            val cur = this.length
            if (cur == 0) return
            val existing = this.toAnnotatedString().text
            if (doubleBreak) {
                when {
                    existing.endsWith("\n\n") -> Unit
                    existing.endsWith("\n") -> append("\n")
                    else -> append("\n\n")
                }
            } else {
                if (!existing.endsWith("\n")) append("\n")
            }
        }

        for (match in HTML_TOKEN_REGEX.findAll(normalized)) {
            val token = match.value
            if (token.startsWith("<") && token.endsWith(">")) {
                val inner = token.substring(1, token.length - 1).trim()
                if (inner.isEmpty() || inner.startsWith("!--")) continue
                val isClosing = inner.startsWith("/")
                val tagName = inner.removePrefix("/").substringBefore(' ').substringBefore('/').lowercase(Locale.ROOT)
                when (tagName) {
                    "b", "strong" -> boldDepth = (boldDepth + if (isClosing) -1 else 1).coerceAtLeast(0)
                    "i", "em", "cite" -> italicDepth = (italicDepth + if (isClosing) -1 else 1).coerceAtLeast(0)
                    "u" -> underlineDepth = (underlineDepth + if (isClosing) -1 else 1).coerceAtLeast(0)
                    "h1", "h2", "h3", "h4", "h5", "h6", "h" -> {
                        if (!isClosing) {
                            appendNewline(doubleBreak = true)
                            headingDepth++
                        } else {
                            headingDepth = (headingDepth - 1).coerceAtLeast(0)
                            appendNewline(doubleBreak = false)
                        }
                    }
                    "br" -> appendNewline(doubleBreak = false)
                    "pb", "p", "div", "blockquote" -> {
                        appendNewline(doubleBreak = true)
                    }
                    "li" -> {
                        if (!isClosing) {
                            appendNewline(doubleBreak = false)
                            append("• ")
                        } else {
                            appendNewline(doubleBreak = false)
                        }
                    }
                    "s" -> {
                        if (!isClosing) {
                            insideStrongTag = true
                            strongTagStart = this.length
                        } else {
                            val endIndex = this.length
                            if (insideStrongTag && strongTagStart in 0 until endIndex) {
                                val rawCode = this.toAnnotatedString().text.substring(strongTagStart, endIndex).trim()
                                val norm = com.example.data.BibleLibraryManager.normalizeStrongCode(rawCode, defaultBookNumber ?: 470)
                                if (!norm.isNullOrEmpty()) {
                                    addStringAnnotation(TAG_STRONG, norm, strongTagStart, endIndex)
                                    addStyle(
                                        SpanStyle(
                                            color = strongColor,
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = TextDecoration.Underline
                                        ),
                                        strongTagStart,
                                        endIndex
                                    )
                                }
                            }
                            insideStrongTag = false
                            strongTagStart = -1
                        }
                    }
                    "a" -> {
                        if (!isClosing) {
                            val hrefMatch = HREF_ATTR_REGEX.find(inner)
                            val hrefVal = hrefMatch?.let { m ->
                                m.groupValues[1].ifEmpty { m.groupValues[2].ifEmpty { m.groupValues[3] } }
                            }.orEmpty()
                            activeLink = parseMyBibleHref(hrefVal, defaultBookNumber)
                            linkStartIndex = this.length
                        } else {
                            val link = activeLink
                            val endIndex = this.length
                            if (link != null && linkStartIndex in 0 until endIndex) {
                                addStringAnnotation(link.first, link.second, linkStartIndex, endIndex)
                                val color = when (link.first) {
                                    TAG_STRONG -> strongColor
                                    TAG_DICT -> dictColor
                                    else -> bibleColor
                                }
                                addStyle(
                                    SpanStyle(
                                        color = color,
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = TextDecoration.Underline
                                    ),
                                    linkStartIndex,
                                    endIndex
                                )
                            } else if (link == null && linkStartIndex in 0 until endIndex) {
                                // Try parsing the link label itself as Bible ref or Strong's
                                val labelText = this.toAnnotatedString().text.substring(linkStartIndex, endIndex).trim()
                                BibleParser.parseSingleRef(labelText)?.let { ref ->
                                    addStringAnnotation(TAG_BIBLE, encodeBibleAnnotation(ref), linkStartIndex, endIndex)
                                    addStyle(
                                        SpanStyle(
                                            color = bibleColor,
                                            fontWeight = FontWeight.Medium,
                                            textDecoration = TextDecoration.Underline
                                        ),
                                        linkStartIndex,
                                        endIndex
                                    )
                                }
                            }
                            activeLink = null
                            linkStartIndex = -1
                        }
                    }
                }
            } else {
                val decoded = decodeHtmlEntities(token)
                    .replace(Regex("""[ \t]+"""), " ")
                if (decoded.isEmpty()) continue
                val spanStyle = SpanStyle(
                    fontWeight = if (boldDepth > 0 || headingDepth > 0) FontWeight.SemiBold else null,
                    fontStyle = if (italicDepth > 0) FontStyle.Italic else null,
                    textDecoration = if (underlineDepth > 0) TextDecoration.Underline else null
                )
                withStyle(spanStyle) {
                    append(decoded)
                }
            }
        }
    }

    // Second pass: auto-detect plain-text German Bible refs and Strong's codes on unlinked spans!
    val plainText = MULTI_NEWLINE_REGEX.replace(base.text.trim(), "\n\n")
    if (plainText.isEmpty()) return AnnotatedString("")

    // If trimming changed text offsets, rebuild cleanly using base when length matches, or apply on base directly.
    val working = base
    val existingRanges = (
        working.getStringAnnotations(TAG_BIBLE, 0, working.length) +
            working.getStringAnnotations(TAG_STRONG, 0, working.length) +
            working.getStringAnnotations(TAG_DICT, 0, working.length)
        ).map { it.start until it.end }

    fun overlapsExisting(start: Int, end: Int): Boolean =
        existingRanges.any { r -> start < r.last + 1 && end > r.first }

    val builder = AnnotatedString.Builder(working)
    val fullText = working.text

    // Auto-detect plain Bible references via BibleParser
    val refSpans = runCatching { BibleParser.findRefSpans(fullText) }.getOrDefault(emptyList())
    for (span in refSpans) {
        val start = span.start
        val end = span.end
        if (start in 0 until end && end <= fullText.length && !overlapsExisting(start, end)) {
            builder.addStringAnnotation(TAG_BIBLE, encodeBibleAnnotation(span.ref), start, end)
            builder.addStyle(
                SpanStyle(
                    color = bibleColor,
                    fontWeight = FontWeight.Medium,
                    textDecoration = TextDecoration.Underline
                ),
                start,
                end
            )
        }
    }

    // Auto-detect plain Strong's codes like G3056, H430
    for (m in STRONG_INLINE_REGEX.findAll(fullText)) {
        val start = m.range.first
        val end = m.range.last + 1
        if (start in 0 until end && end <= fullText.length && !overlapsExisting(start, end)) {
            val code = "${m.groupValues[1].uppercase(Locale.ROOT)}${m.groupValues[2].trimStart('0').ifEmpty { "0" }}"
            builder.addStringAnnotation(TAG_STRONG, code, start, end)
            builder.addStyle(
                SpanStyle(
                    color = strongColor,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = TextDecoration.Underline
                ),
                start,
                end
            )
        }
    }

    return builder.toAnnotatedString()
}
