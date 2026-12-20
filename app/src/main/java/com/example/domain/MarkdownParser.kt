package com.example.domain

import com.example.data.BibleRef
import com.example.data.DomainType
import com.example.data.PersonItem
import kotlin.math.ceil

enum class CalloutKind(val id: String, val defaultTitle: String) {
    TIP("tip", "Tipp"),
    INFO("info", "Hinweis"),
    WARNING("warning", "Achtung"),
    DANGER("danger", "Wichtig"),
    QUOTE("quote", "Zitat");

    companion object {
        fun fromTag(tag: String): CalloutKind = when (tag.lowercase()) {
            "tip", "hint", "tipp" -> TIP
            "warning", "caution", "achtung", "warnung" -> WARNING
            "danger", "error", "important", "wichtig" -> DANGER
            "quote", "cite", "zitat" -> QUOTE
            else -> INFO
        }
    }
}

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String, val id: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class Blockquote(val lines: List<String>) : MarkdownBlock
    data class Callout(val kind: CalloutKind, val title: String, val lines: List<String>) : MarkdownBlock
    data class ListBlock(val items: List<MarkdownListItem>) : MarkdownBlock
    data class TableBlock(
        val headers: List<String>,
        val alignments: List<TableAlign>,
        val rows: List<List<String>>
    ) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    data object HorizontalRule : MarkdownBlock
    data object OrnamentalRule : MarkdownBlock
}

enum class TableAlign { LEFT, CENTER, RIGHT }

data class MarkdownListItem(
    val text: String,
    val level: Int,
    val ordered: Boolean,
    val orderNumber: Int = 1,
    val isChecklist: Boolean = false,
    val checked: Boolean = false,
    val checklistIndex: Int = -1
)

data class OutlineHeading(
    val level: Int,
    val text: String,
    val id: String,
    val chapterIndex: Int = 0
)

data class MarkdownChapter(
    val index: Int,
    val title: String,
    val level: Int,
    val headId: String,
    val markdown: String,
    val charCount: Int,
    val readingMinutes: Int,
    val headings: List<OutlineHeading>
)

sealed interface InlineSegment {
    data class Plain(val text: String) : InlineSegment
    data class Bold(val text: String) : InlineSegment
    data class Italic(val text: String) : InlineSegment
    data class BoldItalic(val text: String) : InlineSegment
    data class Strike(val text: String) : InlineSegment
    data class Highlight(val text: String) : InlineSegment
    data class Code(val text: String) : InlineSegment
    data class Link(val label: String, val url: String) : InlineSegment
    data class VerseChip(
        val displayText: String,
        val ref: BibleRef,
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val isHighlight: Boolean = false,
        val isStrike: Boolean = false
    ) : InlineSegment
    data class PersonChip(
        val displayText: String,
        val person: PersonItem,
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val isHighlight: Boolean = false,
        val isStrike: Boolean = false
    ) : InlineSegment
}

object MarkdownParser {

    private val headingRegex = Regex("""^(#{1,6})\s+(.+?)\s*#*$""")
    private val ornamentalRegex = Regex("""^\*{3,}\s*$""")
    private val hrRegex = Regex("""^(\*{3,}|-{3,}|_{3,})\s*$""")
    private val calloutHeaderRegex = Regex("""^\[!([A-Za-z]+)\]\s*(.*)$""")
    private val checklistRegex = Regex("""^(\s*)[-*+]\s+\[([ xX])\]\s+(.*)$""")
    private val bulletRegex = Regex("""^(\s*)[-*+•]\s+(.*)$""")
    private val orderedRegex = Regex("""^(\s*)(\d+)[.)]\s+(.*)$""")
    private val tableSepRegex = Regex("""^\s*\|?(?:\s*:?-{1,}:?\s*\|)+\s*(?::?-{1,}:?\s*\|?)?\s*$""")

    private fun matchOrderedList(line: String): MatchResult? {
        val m = orderedRegex.find(line) ?: return null
        if (BibleParser.startsWithNumberedBook(line)) return null
        return m
    }

    private val stripBoldItalicRegex = Regex("""\*\*\*(.+?)\*\*\*""")
    private val stripBoldRegex = Regex("""\*\*(.+?)\*\*""")
    private val stripUnderlineRegex = Regex("""__(.+?)__""")
    private val stripHighlightRegex = Regex("""==(.+?)==""")
    private val stripItalicRegex = Regex("""\*([^*]+)\*""")
    private val stripUnderscoreItalicRegex = Regex("""(?<![\p{L}\p{N}_])_([^_\n]+)_(?![\p{L}\p{N}_])""")
    private val stripStrikeRegex = Regex("""~~(.+?)~~""")
    private val stripCodeRegex = Regex("""`([^`]+)`""")
    private val stripLinkRegex = Regex("""\[([^\]]+)\]\(([^)]+)\)""")

    /**
     * O(1) instant reading-time estimate (~210 words/min ≈ 1,300 chars/min including Markdown syntax).
     * Avoids allocating tens of thousands of strings or running regexes over 100KB+ documents on UI scroll.
     */
    fun estimateReadingMinutes(markdown: String): Int =
        estimateReadingMinutesForLength(markdown.length)

    fun estimateReadingMinutesForLength(charCount: Int): Int {
        if (charCount <= 0) return 1
        return ceil(charCount / 1300.0).toInt().coerceAtLeast(1)
    }

    fun extractOutline(markdown: String): List<OutlineHeading> {
        val result = mutableListOf<OutlineHeading>()
        var idx = 0
        var inCode = false
        for (rawLine in markdown.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) {
                inCode = !inCode
                continue
            }
            if (inCode) continue
            val m = headingRegex.find(trimmed)
            if (m != null) {
                val level = m.groupValues[1].length
                val text = stripInlineFormatting(m.groupValues[2])
                result.add(OutlineHeading(level, text, "h-${idx++}"))
            }
        }
        return result
    }

    fun stripInlineFormatting(s: String): String {
        if (s.isEmpty()) return ""
        return s
            .replace(stripBoldItalicRegex, "$1")
            .replace(stripBoldRegex, "$1")
            .replace(stripUnderlineRegex, "$1")
            .replace(stripHighlightRegex, "$1")
            .replace(stripItalicRegex, "$1")
            .replace(stripUnderscoreItalicRegex, "$1")
            .replace(stripStrikeRegex, "$1")
            .replace(stripCodeRegex, "$1")
            .replace(stripLinkRegex, "$1")
            .trim()
    }

    fun toggleChecklistItem(markdown: String, targetChecklistIndex: Int): String {
        val lines = markdown.lines().toMutableList()
        var currentChecklistIdx = 0
        var inCode = false
        for (i in lines.indices) {
            val line = lines[i]
            if (line.trim().startsWith("```")) {
                inCode = !inCode
                continue
            }
            if (inCode) continue
            val m = checklistRegex.find(line)
            if (m != null) {
                if (currentChecklistIdx == targetChecklistIndex) {
                    val isChecked = m.groupValues[2].equals("x", ignoreCase = true)
                    val replacement = if (isChecked) "[ ]" else "[x]"
                    lines[i] = line.replaceFirst(Regex("""\[[ xX]\]"""), replacement)
                    break
                }
                currentChecklistIdx++
            }
        }
        return lines.joinToString("\n")
    }

    private val blocksCache = android.util.LruCache<String, List<MarkdownBlock>>(8)

    fun parseBlocksCached(
        cacheKey: String,
        markdown: String,
        keepLineBreaks: Boolean = false
    ): List<MarkdownBlock> {
        blocksCache.get(cacheKey)?.let { return it }
        val parsed = parseBlocks(markdown, keepLineBreaks)
        if (markdown.length >= 2_000) {
            blocksCache.put(cacheKey, parsed)
        }
        return parsed
    }

    fun parseBlocks(markdown: String, keepLineBreaks: Boolean = false): List<MarkdownBlock> {
        val lines = markdown.replace("\r\n", "\n").split("\n")
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0
        var headingIdx = 0
        var checklistIdx = 0

        while (i < lines.size) {
            val raw = lines[i]
            val trimmed = raw.trim()

            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // Fenced code block
            if (trimmed.startsWith("```")) {
                val lang = trimmed.removePrefix("```").trim()
                i++
                val codeLines = mutableListOf<String>()
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size) i++
                blocks.add(MarkdownBlock.CodeBlock(lang, codeLines.joinToString("\n")))
                continue
            }

            // Ornamental rule (***) vs Horizontal rule (--- / ___)
            if (ornamentalRegex.matches(trimmed)) {
                blocks.add(MarkdownBlock.OrnamentalRule)
                i++
                continue
            }
            if (hrRegex.matches(trimmed)) {
                blocks.add(MarkdownBlock.HorizontalRule)
                i++
                continue
            }

            // Heading
            val hm = headingRegex.find(trimmed)
            if (hm != null) {
                blocks.add(
                    MarkdownBlock.Heading(
                        level = hm.groupValues[1].length,
                        text = hm.groupValues[2].trim(),
                        id = "h-${headingIdx++}"
                    )
                )
                i++
                continue
            }

            // Blockquote or Obsidian/Lesesaal Callout (> [!TIP] ...)
            if (trimmed.startsWith(">")) {
                val qLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    qLines.add(lines[i].trim().removePrefix(">").trimStart())
                    i++
                }
                val firstLine = qLines.firstOrNull().orEmpty().trim()
                val cm = calloutHeaderRegex.find(firstLine)
                if (cm != null) {
                    val kind = CalloutKind.fromTag(cm.groupValues[1])
                    val customTitle = cm.groupValues[2].trim().ifEmpty { kind.defaultTitle }
                    val bodyLines = qLines.drop(1).dropWhile { it.isBlank() }
                    blocks.add(MarkdownBlock.Callout(kind, customTitle, bodyLines))
                } else {
                    blocks.add(MarkdownBlock.Blockquote(qLines))
                }
                continue
            }

            // GFM Table
            if (trimmed.contains("|") && i + 1 < lines.size && tableSepRegex.matches(lines[i + 1])) {
                val headers = splitTableRow(trimmed)
                val sepCells = splitTableRow(lines[i + 1])
                val alignments = sepCells.map { cell ->
                    val c = cell.trim()
                    when {
                        c.startsWith(":") && c.endsWith(":") -> TableAlign.CENTER
                        c.endsWith(":") -> TableAlign.RIGHT
                        else -> TableAlign.LEFT
                    }
                }
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size) {
                    val rowRaw = lines[i]
                    val rowTrimmed = rowRaw.trim()
                    if (rowTrimmed.isEmpty() ||
                        !rowTrimmed.contains("|") ||
                        rowTrimmed.startsWith("```") ||
                        rowTrimmed.startsWith(">") ||
                        headingRegex.matches(rowTrimmed) ||
                        hrRegex.matches(rowTrimmed)
                    ) {
                        break
                    }
                    rows.add(splitTableRow(rowRaw))
                    i++
                }
                blocks.add(MarkdownBlock.TableBlock(headers, alignments, rows))
                continue
            }

            // Lists (checklist, bullet, ordered)
            if (checklistRegex.matches(raw) || bulletRegex.matches(raw) || matchOrderedList(raw) != null) {
                val items = mutableListOf<MarkdownListItem>()
                while (i < lines.size) {
                    val l = lines[i]
                    val cm = checklistRegex.find(l)
                    if (cm != null) {
                        val indent = (cm.groupValues[1].replace("\t", "  ").length / 2).coerceAtMost(3)
                        val checked = cm.groupValues[2].equals("x", ignoreCase = true)
                        items.add(
                            MarkdownListItem(
                                text = cm.groupValues[3],
                                level = indent,
                                ordered = false,
                                isChecklist = true,
                                checked = checked,
                                checklistIndex = checklistIdx++
                            )
                        )
                        i++
                        continue
                    }
                    val bm = bulletRegex.find(l)
                    if (bm != null) {
                        val indent = (bm.groupValues[1].replace("\t", "  ").length / 2).coerceAtMost(3)
                        var itemText = bm.groupValues[2]
                        if (itemText.isBlank() && i + 1 < lines.size) {
                            val nextLine = lines[i + 1]
                            val nextTrimmed = nextLine.trim()
                            val nextIndented = nextLine.firstOrNull()?.isWhitespace() == true
                            if (nextIndented && nextTrimmed.isNotEmpty() &&
                                !nextTrimmed.startsWith("```") &&
                                !hrRegex.matches(nextTrimmed) &&
                                !headingRegex.matches(nextTrimmed) &&
                                !nextTrimmed.startsWith(">") &&
                                !checklistRegex.matches(nextLine) &&
                                !bulletRegex.matches(nextLine) &&
                                matchOrderedList(nextLine) == null
                            ) {
                                itemText = nextTrimmed
                                i++
                            }
                        }
                        items.add(
                            MarkdownListItem(
                                text = itemText,
                                level = indent,
                                ordered = false
                            )
                        )
                        i++
                        continue
                    }
                    val om = matchOrderedList(l)
                    if (om != null) {
                        val indent = (om.groupValues[1].replace("\t", "  ").length / 2).coerceAtMost(3)
                        val num = om.groupValues[2].toIntOrNull() ?: 1
                        items.add(
                            MarkdownListItem(
                                text = om.groupValues[3],
                                level = indent,
                                ordered = true,
                                orderNumber = num
                            )
                        )
                        i++
                        continue
                    }
                    break
                }
                blocks.add(MarkdownBlock.ListBlock(items))
                continue
            }

            // Paragraph
            val paraLines = mutableListOf<String>()
            while (i < lines.size) {
                val cur = lines[i]
                val t = cur.trim()
                if (t.isEmpty() ||
                    t.startsWith("```") ||
                    hrRegex.matches(t) ||
                    headingRegex.matches(t) ||
                    t.startsWith(">") ||
                    checklistRegex.matches(cur) ||
                    bulletRegex.matches(cur) ||
                    matchOrderedList(cur) != null ||
                    (t.contains("|") && i + 1 < lines.size && tableSepRegex.matches(lines[i + 1]))
                ) {
                    break
                }
                paraLines.add(t)
                i++
            }
            if (paraLines.isNotEmpty()) {
                val separator = if (keepLineBreaks) "\n" else "\n"
                blocks.add(MarkdownBlock.Paragraph(paraLines.joinToString(separator)))
            }
        }
        return blocks
    }

    private val unescapedPipeRegex = Regex("""(?<!\\)\|""")

    private fun splitTableRow(row: String): List<String> {
        var r = row.trim()
        if (r.startsWith("|")) r = r.substring(1)
        if (r.endsWith("|") && !r.endsWith("\\|")) {
            r = r.substring(0, r.length - 1)
        }
        return r.split(unescapedPipeRegex).map { cell ->
            cell.replace("\\|", "|").trim()
        }
    }

    private val inlineTokenRegex = Regex(
        """(\*\*\*([^*]+)\*\*\*|\*\*([^*]+)\*\*|__([^_]+)__|==([^=]+)==|~~([^~]+)~~|`([^`]+)`|\*([^*]+)\*|(?<![\p{L}\p{N}_])_([^_\n]+)_(?![\p{L}\p{N}_])|\[([^\]]+)\]\(([^)]+)\))"""
    )

    private fun hasInlineSyntaxMarker(text: String): Boolean {
        for (i in 0 until text.length) {
            when (text[i]) {
                '*', '_', '=', '~', '`', '[' -> return true
            }
        }
        return false
    }

    fun parseInline(
        text: String,
        scopeBook: String?,
        people: List<PersonItem>,
        domain: DomainType,
        enableChips: Boolean = true
    ): List<InlineSegment> {
        if (text.isEmpty()) return emptyList()
        return parseInlineWithStyle(
            text = text,
            scopeBook = scopeBook,
            people = people,
            domain = domain,
            enableChips = enableChips,
            inheritBold = false,
            inheritItalic = false,
            inheritHighlight = false,
            inheritStrike = false
        )
    }

    private fun parseInlineWithStyle(
        text: String,
        scopeBook: String?,
        people: List<PersonItem>,
        domain: DomainType,
        enableChips: Boolean,
        inheritBold: Boolean,
        inheritItalic: Boolean,
        inheritHighlight: Boolean,
        inheritStrike: Boolean
    ): List<InlineSegment> {
        if (text.isEmpty()) return emptyList()
        if (!hasInlineSyntaxMarker(text)) {
            return emitStyledTextOrChips(
                text = text,
                scopeBook = scopeBook,
                people = people,
                domain = domain,
                enableChips = enableChips,
                isBold = inheritBold,
                isItalic = inheritItalic,
                isHighlight = inheritHighlight,
                isStrike = inheritStrike
            )
        }
        val segments = mutableListOf<InlineSegment>()
        var lastIdx = 0
        for (m in inlineTokenRegex.findAll(text)) {
            if (m.range.first > lastIdx) {
                val plain = text.substring(lastIdx, m.range.first)
                segments.addAll(
                    emitStyledTextOrChips(
                        text = plain,
                        scopeBook = scopeBook,
                        people = people,
                        domain = domain,
                        enableChips = enableChips,
                        isBold = inheritBold,
                        isItalic = inheritItalic,
                        isHighlight = inheritHighlight,
                        isStrike = inheritStrike
                    )
                )
            }
            when {
                m.groupValues[2].isNotEmpty() -> segments.addAll(
                    parseInlineWithStyle(
                        text = m.groupValues[2],
                        scopeBook = scopeBook,
                        people = people,
                        domain = domain,
                        enableChips = enableChips,
                        inheritBold = true,
                        inheritItalic = true,
                        inheritHighlight = inheritHighlight,
                        inheritStrike = inheritStrike
                    )
                )
                m.groupValues[3].isNotEmpty() -> segments.addAll(
                    parseInlineWithStyle(
                        text = m.groupValues[3],
                        scopeBook = scopeBook,
                        people = people,
                        domain = domain,
                        enableChips = enableChips,
                        inheritBold = true,
                        inheritItalic = inheritItalic,
                        inheritHighlight = inheritHighlight,
                        inheritStrike = inheritStrike
                    )
                )
                m.groupValues[4].isNotEmpty() -> segments.addAll(
                    parseInlineWithStyle(
                        text = m.groupValues[4],
                        scopeBook = scopeBook,
                        people = people,
                        domain = domain,
                        enableChips = enableChips,
                        inheritBold = true,
                        inheritItalic = inheritItalic,
                        inheritHighlight = inheritHighlight,
                        inheritStrike = inheritStrike
                    )
                )
                m.groupValues[5].isNotEmpty() -> segments.addAll(
                    parseInlineWithStyle(
                        text = m.groupValues[5],
                        scopeBook = scopeBook,
                        people = people,
                        domain = domain,
                        enableChips = enableChips,
                        inheritBold = inheritBold,
                        inheritItalic = inheritItalic,
                        inheritHighlight = true,
                        inheritStrike = inheritStrike
                    )
                )
                m.groupValues[6].isNotEmpty() -> segments.addAll(
                    parseInlineWithStyle(
                        text = m.groupValues[6],
                        scopeBook = scopeBook,
                        people = people,
                        domain = domain,
                        enableChips = enableChips,
                        inheritBold = inheritBold,
                        inheritItalic = inheritItalic,
                        inheritHighlight = inheritHighlight,
                        inheritStrike = true
                    )
                )
                m.groupValues[7].isNotEmpty() -> segments.add(InlineSegment.Code(m.groupValues[7]))
                m.groupValues[8].isNotEmpty() -> segments.addAll(
                    parseInlineWithStyle(
                        text = m.groupValues[8],
                        scopeBook = scopeBook,
                        people = people,
                        domain = domain,
                        enableChips = enableChips,
                        inheritBold = inheritBold,
                        inheritItalic = true,
                        inheritHighlight = inheritHighlight,
                        inheritStrike = inheritStrike
                    )
                )
                m.groupValues[9].isNotEmpty() -> segments.addAll(
                    parseInlineWithStyle(
                        text = m.groupValues[9],
                        scopeBook = scopeBook,
                        people = people,
                        domain = domain,
                        enableChips = enableChips,
                        inheritBold = inheritBold,
                        inheritItalic = true,
                        inheritHighlight = inheritHighlight,
                        inheritStrike = inheritStrike
                    )
                )
                m.groupValues[10].isNotEmpty() -> segments.add(InlineSegment.Link(m.groupValues[10], m.groupValues[11]))
            }
            lastIdx = m.range.last + 1
        }
        if (lastIdx < text.length) {
            val tail = text.substring(lastIdx)
            segments.addAll(
                emitStyledTextOrChips(
                    text = tail,
                    scopeBook = scopeBook,
                    people = people,
                    domain = domain,
                    enableChips = enableChips,
                    isBold = inheritBold,
                    isItalic = inheritItalic,
                    isHighlight = inheritHighlight,
                    isStrike = inheritStrike
                )
            )
        }
        return segments
    }

    private fun styledPlainSegment(
        text: String,
        isBold: Boolean,
        isItalic: Boolean,
        isHighlight: Boolean,
        isStrike: Boolean
    ): InlineSegment = when {
        isHighlight -> InlineSegment.Highlight(text)
        isStrike -> InlineSegment.Strike(text)
        isBold && isItalic -> InlineSegment.BoldItalic(text)
        isBold -> InlineSegment.Bold(text)
        isItalic -> InlineSegment.Italic(text)
        else -> InlineSegment.Plain(text)
    }

    private fun emitStyledTextOrChips(
        text: String,
        scopeBook: String?,
        people: List<PersonItem>,
        domain: DomainType,
        enableChips: Boolean,
        isBold: Boolean,
        isItalic: Boolean,
        isHighlight: Boolean,
        isStrike: Boolean
    ): List<InlineSegment> {
        if (text.isEmpty()) return emptyList()
        if (!enableChips) {
            return listOf(styledPlainSegment(text, isBold, isItalic, isHighlight, isStrike))
        }
        return enrichWithChips(
            text = text,
            scopeBook = scopeBook,
            people = people,
            domain = domain,
            isBold = isBold,
            isItalic = isItalic,
            isHighlight = isHighlight,
            isStrike = isStrike
        )
    }

    private fun enrichWithChips(
        text: String,
        scopeBook: String?,
        people: List<PersonItem>,
        domain: DomainType,
        isBold: Boolean = false,
        isItalic: Boolean = false,
        isHighlight: Boolean = false,
        isStrike: Boolean = false
    ): List<InlineSegment> {
        val verseSpans = BibleParser.findRefSpans(text, scopeBook)
        val personSpans = PersonMatcher.findPersonSpans(text, people, domain)

        if (verseSpans.isEmpty() && personSpans.isEmpty()) {
            return listOf(styledPlainSegment(text, isBold, isItalic, isHighlight, isStrike))
        }

        data class ChipSpan(val start: Int, val end: Int, val seg: InlineSegment)

        val combined = mutableListOf<ChipSpan>()
        verseSpans.forEach { vs ->
            combined.add(
                ChipSpan(
                    vs.start,
                    vs.end,
                    InlineSegment.VerseChip(
                        displayText = vs.displayText,
                        ref = vs.ref,
                        isBold = isBold,
                        isItalic = isItalic,
                        isHighlight = isHighlight,
                        isStrike = isStrike
                    )
                )
            )
        }
        personSpans.forEach { ps ->
            val overlapsVerse = verseSpans.any { vs -> ps.start < vs.end && ps.end > vs.start }
            if (!overlapsVerse) {
                combined.add(
                    ChipSpan(
                        ps.start,
                        ps.end,
                        InlineSegment.PersonChip(
                            displayText = ps.matchedText,
                            person = ps.person,
                            isBold = isBold,
                            isItalic = isItalic,
                            isHighlight = isHighlight,
                            isStrike = isStrike
                        )
                    )
                )
            }
        }
        combined.sortBy { it.start }

        val out = mutableListOf<InlineSegment>()
        var cursor = 0
        for (c in combined) {
            if (c.start < cursor) continue
            if (c.start > cursor) {
                out.add(styledPlainSegment(text.substring(cursor, c.start), isBold, isItalic, isHighlight, isStrike))
            }
            out.add(c.seg)
            cursor = c.end
        }
        if (cursor < text.length) {
            out.add(styledPlainSegment(text.substring(cursor), isBold, isItalic, isHighlight, isStrike))
        }
        return out
    }
}

/**
 * Port of Lesesaal's `analyzeAndSplit` chapter engine for seamless E-Book reading
 * of any Sanctuary entry or imported Markdown book.
 */
object ChapterSplitter {

    private val headingRegex = Regex("""^(#{1,6})\s+(.+?)\s*#*$""")
    private val chapterCountCache = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /**
     * Ultra-fast cached chapter count without splitting strings or allocating substrings.
     * Supports all Markdown heading levels H1–H6 and picks the shallowest repeating level.
     */
    fun countChaptersFast(cacheKey: String, markdown: String): Int {
        chapterCountCache[cacheKey]?.let { return it }
        val counts = IntArray(7) // index 1..6 for H1..H6
        var inCode = false
        var pos = 0
        val n = markdown.length
        while (pos < n) {
            var lineEnd = markdown.indexOf('\n', pos)
            if (lineEnd == -1) lineEnd = n
            var start = pos
            while (start < lineEnd && (markdown[start] == ' ' || markdown[start] == '\t')) start++
            if (start + 2 < lineEnd &&
                markdown[start] == '`' &&
                markdown[start + 1] == '`' &&
                markdown[start + 2] == '`'
            ) {
                inCode = !inCode
            } else if (!inCode && start < lineEnd && markdown[start] == '#') {
                var hashes = 0
                var p = start
                while (p < lineEnd && markdown[p] == '#' && hashes <= 7) {
                    hashes++
                    p++
                }
                if (hashes in 1..6 && p < lineEnd && (markdown[p] == ' ' || markdown[p] == '\t')) {
                    counts[hashes]++
                }
            }
            pos = lineEnd + 1
        }
        val count = (1..6).firstOrNull { counts[it] >= 2 }?.let { counts[it] } ?: 1
        if (chapterCountCache.size > 512) chapterCountCache.clear()
        chapterCountCache[cacheKey] = count
        return count
    }

    private val chaptersCache = android.util.LruCache<String, List<MarkdownChapter>>(8)

    fun splitIntoChaptersCached(
        cacheKey: String,
        markdown: String,
        fallbackTitle: String,
        forceLevel: Int = 0
    ): List<MarkdownChapter> {
        chaptersCache.get(cacheKey)?.let { return it }
        val split = splitIntoChapters(markdown, fallbackTitle, forceLevel)
        if (markdown.length >= 2_000) {
            chaptersCache.put(cacheKey, split)
        }
        return split
    }

    fun splitIntoChapters(
        markdown: String,
        fallbackTitle: String,
        forceLevel: Int = 0
    ): List<MarkdownChapter> {
        val cleanMd = markdown.replace("\r\n", "\n")
        val lines = cleanMd.split("\n")

        data class HeadingLine(
            val globalIndex: Int,
            val lineIndex: Int,
            val level: Int,
            val title: String
        )

        val allHeadings = mutableListOf<HeadingLine>()
        var inCode = false
        var globalHeadingIdx = 0
        lines.forEachIndexed { idx, line ->
            val t = line.trim()
            if (t.startsWith("```")) {
                inCode = !inCode
                return@forEachIndexed
            }
            if (inCode) return@forEachIndexed
            val m = headingRegex.find(t)
            if (m != null) {
                allHeadings.add(
                    HeadingLine(
                        globalIndex = globalHeadingIdx++,
                        lineIndex = idx,
                        level = m.groupValues[1].length.coerceIn(1, 6),
                        title = MarkdownParser.stripInlineFormatting(m.groupValues[2])
                    )
                )
            }
        }

        // Auto mode picks the shallowest heading level (H1..H6) that appears at least twice
        // so higher-level headers become main chapters and deeper headers become nested subchapters.
        val splitLevel: Int = if (forceLevel in 1..6) {
            forceLevel
        } else {
            (1..6).firstOrNull { lvl -> allHeadings.count { it.level == lvl } >= 2 } ?: 0
        }

        val splitPoints = if (splitLevel > 0) {
            allHeadings.filter { it.level == splitLevel }
        } else {
            emptyList()
        }

        if (splitPoints.size < 2) {
            val headings = allHeadings.map { h ->
                OutlineHeading(
                    level = h.level,
                    text = h.title,
                    id = "h-${h.globalIndex}",
                    chapterIndex = 0
                )
            }
            return listOf(
                MarkdownChapter(
                    index = 0,
                    title = fallbackTitle.ifBlank { "Text" },
                    level = allHeadings.minOfOrNull { it.level } ?: 1,
                    headId = "ch-0",
                    markdown = cleanMd,
                    charCount = cleanMd.length,
                    readingMinutes = MarkdownParser.estimateReadingMinutes(cleanMd),
                    headings = headings
                )
            )
        }

        val chapters = mutableListOf<MarkdownChapter>()

        // Intro content before first split heading (keep if substantial OR contains higher-level H1..H6 headings)
        val firstLine = splitPoints.first().lineIndex
        if (firstLine > 0) {
            val introText = lines.subList(0, firstLine).joinToString("\n").trim()
            val introHeadings = allHeadings.filter { it.lineIndex < firstLine }
            if (introText.length >= 40 || introHeadings.isNotEmpty()) {
                val chIdx = chapters.size
                val introTitle = introHeadings.firstOrNull()?.title?.takeIf { it.isNotBlank() }
                    ?: fallbackTitle.ifBlank { "Einleitung" }
                chapters.add(
                    MarkdownChapter(
                        index = chIdx,
                        title = introTitle,
                        level = introHeadings.minOfOrNull { it.level } ?: splitLevel,
                        headId = "ch-$chIdx",
                        markdown = introText,
                        charCount = introText.length,
                        readingMinutes = MarkdownParser.estimateReadingMinutes(introText),
                        headings = introHeadings.map { h ->
                            OutlineHeading(
                                level = h.level,
                                text = h.title,
                                id = "h-${h.globalIndex}",
                                chapterIndex = chIdx
                            )
                        }
                    )
                )
            }
        }

        splitPoints.forEachIndexed { idx, sp ->
            val start = sp.lineIndex
            val end = if (idx + 1 < splitPoints.size) splitPoints[idx + 1].lineIndex else lines.size
            val chunk = lines.subList(start, end).joinToString("\n").trim()
            val chIdx = chapters.size
            val chunkHeadings = allHeadings
                .filter { it.lineIndex in start until end }
                .map { h ->
                    OutlineHeading(
                        level = h.level,
                        text = h.title,
                        id = "h-${h.globalIndex}",
                        chapterIndex = chIdx
                    )
                }
            chapters.add(
                MarkdownChapter(
                    index = chIdx,
                    title = sp.title.ifBlank { "Kapitel ${chIdx + 1}" },
                    level = sp.level,
                    headId = "ch-$chIdx",
                    markdown = chunk,
                    charCount = chunk.length,
                    readingMinutes = MarkdownParser.estimateReadingMinutes(chunk),
                    headings = chunkHeadings
                )
            )
        }

        return chapters.ifEmpty {
            listOf(
                MarkdownChapter(
                    index = 0,
                    title = fallbackTitle.ifBlank { "Text" },
                    level = 1,
                    headId = "ch-0",
                    markdown = cleanMd,
                    charCount = cleanMd.length,
                    readingMinutes = MarkdownParser.estimateReadingMinutes(cleanMd),
                    headings = allHeadings.map { h ->
                        OutlineHeading(
                            level = h.level,
                            text = h.title,
                            id = "h-${h.globalIndex}",
                            chapterIndex = 0
                        )
                    }
                )
            )
        }
    }

    fun extractSnippetSentences(markdown: String, maxItems: Int = 24): List<String> {
        val blocks = MarkdownParser.parseBlocks(markdown)
        val out = mutableListOf<String>()
        for (block in blocks) {
            val raw = when (block) {
                is MarkdownBlock.Paragraph -> block.text
                is MarkdownBlock.Blockquote -> block.lines.joinToString(" ")
                is MarkdownBlock.Callout -> block.lines.joinToString(" ")
                is MarkdownBlock.ListBlock -> block.items.joinToString("\n") { it.text }
                else -> ""
            }
            if (raw.isBlank()) continue
            val clean = MarkdownParser.stripInlineFormatting(raw)
            clean.split(Regex("""(?<=[.!?])\s+|\n+"""))
                .map { it.trim() }
                .filter { it.length >= 16 }
                .forEach { sentence ->
                    if (out.size < maxItems && out.none { it.equals(sentence, ignoreCase = true) }) {
                        out.add(sentence.take(180))
                    }
                }
            if (out.size >= maxItems) break
        }
        return out
    }
}
