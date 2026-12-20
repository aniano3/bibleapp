package com.example

import com.example.data.BibleRef
import com.example.data.DomainType
import com.example.data.JournalEntry
import com.example.domain.BibleParser
import com.example.domain.InlineSegment
import com.example.domain.MarkdownBlock
import com.example.domain.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BibleParserUnitTest {

    @Test
    fun allSixtySixBooksHaveShortNamesAndUniqueIndices() {
        assertEquals(66, BibleParser.BOOKS.size)
        assertTrue(BibleParser.BOOKS.all { it.shortName.isNotBlank() })
        assertEquals(66, BibleParser.BOOKS.map { it.shortName }.distinct().size)
        assertEquals("1Mo", BibleParser.shortNameFor("1. Mose"))
        assertEquals("Apg", BibleParser.shortNameFor("Apostelgeschichte"))
        assertEquals("Offb", BibleParser.shortNameFor("Revelation"))
        assertEquals("1Kor", BibleParser.shortNameFor("1 Corinthians"))
        assertEquals("Röm", BibleParser.shortNameFor("Romans"))
    }

    @Test
    fun bibleRefLabelUsesShortName() {
        val ref = BibleRef(book = "Apostelgeschichte", chapter = 2, verseStart = 38)
        assertEquals("Apg 2,38", ref.label)
        assertEquals("Apostelgeschichte 2,38", ref.longLabel)

        val cross = BibleRef(book = "1. Mose", chapter = 1, verseStart = 1, chapterEnd = 2, verseEnd = 3)
        assertEquals("1Mo 1,1–2,3", cross.label)
    }

    @Test
    fun parsesGermanAndEnglishVariationsAndAbbreviations() {
        val cases = listOf(
            "1.Joh 4,8" to "1Joh 4,8",
            "1Joh 4,8" to "1Joh 4,8",
            "1. Johannes 4:8" to "1Joh 4,8",
            "I Joh 4,8" to "1Joh 4,8",
            "1 John 4:8" to "1Joh 4,8",
            "1Jn 4.8" to "1Joh 4,8",
            "1Cor 13.4-7" to "1Kor 13,4–7",
            "II Kor 5,17" to "2Kor 5,17",
            "Gen 1:1-3" to "1Mo 1,1–3",
            "Exodus 3:14" to "2Mo 3,14",
            "Deut 6:4" to "5Mo 6,4",
            "Acts 2:38" to "Apg 2,38",
            "Romans 8:28" to "Röm 8,28",
            "Rev 21:1-4" to "Offb 21,1–4",
            "Revelation 22,17" to "Offb 22,17",
            "Matt 5:3" to "Mt 5,3",
            "James 1:5" to "Jak 1,5",
            "Hebrews 11,1" to "Hebr 11,1",
            "Song of Solomon 2:1" to "Hld 2,1",
            "Psalm 23.1-6" to "Ps 23,1–6",
            "1. Mose 1,1 – 2,3" to "1Mo 1,1–2,3"
        )
        for ((input, expectedLabel) in cases) {
            val ref = BibleParser.parseSingleRef(input)
            assertNotNull("Expected to parse '$input'", ref)
            assertEquals("Mismatch for '$input'", expectedLabel, ref!!.label)
        }
    }

    @Test
    fun parsesSubVerseLettersAndFortfolgendVariants() {
        val r1 = BibleParser.parseSingleRef("Joh 3,16a")
        assertEquals("Joh 3,16", r1?.label)

        val r2 = BibleParser.parseSingleRef("Röm 8,28b-29a")
        assertEquals("Röm 8,28–29", r2?.label)

        val r3 = BibleParser.parseSingleRef("Joh 3,16 f.")
        assertEquals("Joh 3,16–17", r3?.label)

        val r4 = BibleParser.parseSingleRef("Joh 3,16ff.")
        assertEquals("Joh 3,16–19", r4?.label)

        val r5 = BibleParser.parseSingleRef("1Kor 13,4 ff")
        assertEquals("1Kor 13,4–7", r5?.label)

        val r6 = BibleParser.parseSingleRef("Matt 5 ff.")
        assertEquals("Mt 5–8", r6?.label)
    }

    @Test
    fun parsesVerseListsAndSemicolonChainsAcrossBooks() {
        val dotList = BibleParser.extractBibleRefs("Lies Joh 3,16.18.21 und vergleiche.")
        assertEquals(listOf("Joh 3,16", "Joh 3,18", "Joh 3,21"), dotList.map { it.label })

        val commaList = BibleParser.extractBibleRefs("Röm 8,1, 28, 38f.")
        assertEquals(listOf("Röm 8,1", "Röm 8,28", "Röm 8,38–39"), commaList.map { it.label })

        val semiSameBook = BibleParser.extractBibleRefs("Joh 3,16; 4,14; 5,24ff.")
        assertEquals(listOf("Joh 3,16", "Joh 4,14", "Joh 5,24–27"), semiSameBook.map { it.label })

        val mixedBooks = BibleParser.extractBibleRefs("Joh 3,16; 1.Kor 13,4.7; Rev 21:1-4; 22:17")
        assertEquals(
            listOf("Joh 3,16", "1Kor 13,4", "1Kor 13,7", "Offb 21,1–4", "Offb 22,17"),
            mixedBooks.map { it.label }
        )

        val semiChapters = BibleParser.extractBibleRefs("Röm 8; 12")
        assertEquals(listOf("Röm 8", "Röm 12"), semiChapters.map { it.label })
    }

    @Test
    fun parsesSingleChapterBooksWithoutExplicitChapterOne() {
        val jud = BibleParser.extractBibleRefs("Judas 24-25; Phlm 10f.")
        assertEquals(listOf("Phlm 1,10–11", "Jud 1,24–25"), jud.map { it.label })

        val judList = BibleParser.extractBibleRefs("Jud 12.14")
        assertEquals(listOf("Jud 1,12", "Jud 1,14"), judList.map { it.label })
    }

    @Test
    fun rejectsGermanDatesUnitsAndStopwordFalsePositives() {
        val prose = """
            Am 10. Mai 2024 trafen wir uns um 14.30 Uhr.
            In 3 Tagen fahren wir mit Daniel 2 mal in den Urlaub.
            Das Buch von Johannes 12.10.2024 kostet 12,50 € und dauerte 3 Tage.
            Ps2 ist keine Bibelstelle, und am 3. Tag ging es weiter.
        """.trimIndent()
        val refs = BibleParser.extractBibleRefs(prose)
        assertTrue("Expected no false positives, got: ${refs.map { it.label }}", refs.isEmpty())

        // Genuine Amos, Micha & Psalm chapter-only STILL parse:
        val realRefs = BibleParser.extractBibleRefs("Am 3,7 und Mi. 6,8 sowie Amos 5,24 und Psalm 2")
        assertEquals(listOf("Ps 2", "Am 3,7", "Am 5,24", "Mi 6,8"), realRefs.map { it.label })
    }

    @Test
    fun sortsRefsCanonicallyFromGenesisToRevelation() {
        val unsorted = listOf(
            BibleParser.parseSingleRef("Revelation 21:1")!!,
            BibleParser.parseSingleRef("Joh 3,18")!!,
            BibleParser.parseSingleRef("Joh 3,16-18")!!,
            BibleParser.parseSingleRef("Joh 3,16")!!,
            BibleParser.parseSingleRef("1. Mose 1,1")!!,
            BibleParser.parseSingleRef("Ps 23,1")!!
        )
        val sorted = unsorted.sortedWith(BibleParser::compareRefs)
        assertEquals(
            listOf("1Mo 1,1", "Ps 23,1", "Joh 3,16", "Joh 3,16–18", "Joh 3,18", "Offb 21,1"),
            sorted.map { it.label }
        )
    }

    @Test
    fun formatsLegacyLongPrimaryTextIntoShortDisplayRef() {
        val ref = BibleRef(book = "1. Korinther", chapter = 13, verseStart = 4, verseEnd = 7)
        assertEquals("1Kor 13,4–7", BibleParser.formatDisplayRef(ref, "1. Korinther 13,4-7"))
        assertEquals("1Kor 13,4; 14,1", BibleParser.formatDisplayRef(null, "1. Korinther 13,4; 14,1"))
        assertEquals("Röm 8,28", BibleParser.formatDisplayRef(null, "Romans 8:28"))

        val entry = JournalEntry(
            id = "e1",
            domain = DomainType.BIBELNOTIZ,
            title = "Glaube",
            primaryText = "Hebrews 11:1",
            content = "Nachdenken über Glauben."
        )
        val scope = BibleParser.getEntryScope(entry)
        assertEquals("Hebr 11,1", scope?.label)
        assertTrue(BibleParser.matchesBook(entry, "Hebräer"))
        assertNull(BibleParser.parseSingleRef("am 10. Mai"))
    }

    @Test
    fun parsesLargeEbookWithManyReferencesQuicklyAndHandlesBookSwitches() {
        val mixed = BibleParser.extractBibleRefs("Lies Joh 3,16, 1Kor 13,4; Röm 8,28 und Mt 5,3; Mk 1,15.")
        assertEquals(
            listOf("Mt 5,3", "Mk 1,15", "Joh 3,16", "Röm 8,28", "1Kor 13,4"),
            mixed.map { it.label }
        )

        val paragraph = """
            Am 12. Mai 2024 besprachen wir die Verheißungen aus Jes 53,4-6; 55,1-3 sowie Joh 3,16.18; 14,6.
            Auch 1.Kor 13,4-7, Röm 8,28-30 und Offb 21,1-4 zeigen das Heil. Im Alltag am 14.30 Uhr für 12,50 €.
            Psalm 23,1-6 bleibt unser Anker, dazu Hebr 11,1 und Jak 1,5.
        """.trimIndent() + "\n"
        val largeEbookContent = paragraph.repeat(850) // ~220 KB Markdown eBook

        val entry = JournalEntry(
            id = "large_ebook_perf",
            domain = DomainType.EBOOK,
            title = "Großes Studienbuch",
            content = largeEbookContent,
            updated = "2026-12-12T10:00:00Z"
        )

        val startNs = System.nanoTime()
        val refs = BibleParser.getEntryAllRefs(entry)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        assertTrue("Expected extracted refs, got ${refs.size}", refs.size >= 10)
        assertTrue(BibleParser.matchesVerse(entry, "Johannes", 3, 16))
        assertTrue(BibleParser.matchesVerse(entry, "Römer", 8, 29))
        assertTrue(BibleParser.matchesChapter(entry, "Jesaja", 55))
        assertTrue("Parsing ~220KB eBook took ${elapsedMs}ms (expected < 1500ms)", elapsedMs < 1500L)
    }

    @Test
    fun numberedBibleBooksAtLineStartAreNotParsedAsOrderedLists() {
        val md = """
            1. Korinther 12,25: „...damit keine Spaltung im Leib sei.“
            2. Mose 3,14
            1. Petrus 2,9
            3. Johannes 1,4
            1. Mo 1,1
            2. Tim 3,16
            1. Korinther – Einleitung

            1. Einleitung
            2. Die Spaltung des Leibes Christi
            3. Montag: Vorbereitung
        """.trimIndent()

        val blocks = MarkdownParser.parseBlocks(md)
        assertEquals(2, blocks.size)

        val para = blocks[0] as MarkdownBlock.Paragraph
        assertTrue(para.text.startsWith("1. Korinther 12,25:"))
        val inline = MarkdownParser.parseInline(para.text.lines().first(), null, emptyList(), DomainType.EBOOK)
        val firstChip = inline.firstOrNull() as? InlineSegment.VerseChip
        assertNotNull("Expected VerseChip for 1. Korinther 12,25", firstChip)
        assertEquals("1Kor 12,25", firstChip?.ref?.label)

        val list = blocks[1] as MarkdownBlock.ListBlock
        assertEquals(3, list.items.size)
        assertTrue(list.items.all { it.ordered })
        assertEquals("Einleitung", list.items[0].text)
        assertEquals("Die Spaltung des Leibes Christi", list.items[1].text)
        assertEquals("Montag: Vorbereitung", list.items[2].text)
    }

    @Test
    fun indentedNumberedBibleBooksAndEmptyBulletsKeepReferenceIntact() {
        val md = """
            - Johannes 17,21: „...damit sie alle eins seien...“
              - 
              1. Korinther 12,25: „...damit keine Spaltung im Leib sei...“
            - Das Urteil: Einheit bleibt.
        """.trimIndent()

        val blocks = MarkdownParser.parseBlocks(md)
        assertEquals(1, blocks.size)
        val list = blocks[0] as MarkdownBlock.ListBlock
        assertEquals(3, list.items.size)
        assertTrue(list.items.none { it.ordered })
        assertTrue(list.items[1].text.startsWith("1. Korinther 12,25:"))
        assertEquals(1, list.items[1].level)

        assertFalse(BibleParser.startsWithNumberedBook("1. Die Spaltung"))
        assertFalse(BibleParser.startsWithNumberedBook("1. 1. Korinther 12,25"))
        assertTrue(BibleParser.startsWithNumberedBook("  1. Korinther 12,25: Test"))
    }

    @Test
    fun styledBibleReferencesInMarkdownAreRecognizedWithPreservedFormatting() {
        val quoteMd = """
            > *„Welcher Mensch unter euch gibt seinem Sohn...“
            > (Matthäus 7,9–11)*
        """.trimIndent()
        val blocks = MarkdownParser.parseBlocks(quoteMd)
        assertEquals(1, blocks.size)
        val bq = blocks[0] as MarkdownBlock.Blockquote
        val quoteSegments = MarkdownParser.parseInline(
            bq.lines.joinToString("\n"),
            null,
            emptyList(),
            DomainType.EBOOK
        )
        val quoteChip = quoteSegments.filterIsInstance<InlineSegment.VerseChip>().firstOrNull()
        assertNotNull("Expected VerseChip inside italic blockquote", quoteChip)
        assertEquals("Mt 7,9–11", quoteChip?.ref?.label)
        assertTrue(quoteChip?.isItalic == true)

        val cases = listOf(
            "*(Matthäus 7,9–11)*" to listOf(true, false, false, false),
            "_(Matthäus 7,9–11)_" to listOf(true, false, false, false),
            "**Joh 3,16**" to listOf(false, true, false, false),
            "***Röm 8,28***" to listOf(true, true, false, false),
            "==Ps 23,1==" to listOf(false, false, true, false),
            "~~1. Kor 13,4~~" to listOf(false, false, false, true)
        )
        for ((md, flags) in cases) {
            val segs = MarkdownParser.parseInline(md, null, emptyList(), DomainType.BIBELNOTIZ)
            val chip = segs.filterIsInstance<InlineSegment.VerseChip>().firstOrNull()
            assertNotNull("Expected VerseChip for '$md'", chip)
            assertEquals("Italic mismatch for '$md'", flags[0], chip?.isItalic)
            assertEquals("Bold mismatch for '$md'", flags[1], chip?.isBold)
            assertEquals("Highlight mismatch for '$md'", flags[2], chip?.isHighlight)
            assertEquals("Strike mismatch for '$md'", flags[3], chip?.isStrike)
        }

        // Snake case identifiers must not trigger underscore italics
        val snakeSegs = MarkdownParser.parseInline("datei_name_v2 mit Joh 3,16", null, emptyList(), DomainType.BIBELNOTIZ)
        assertTrue(snakeSegs.first() is InlineSegment.Plain)
        assertEquals("datei_name_v2 mit ", (snakeSegs.first() as InlineSegment.Plain).text)
    }
}
