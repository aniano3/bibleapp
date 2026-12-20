package com.example.domain

import com.example.data.BibleRef
import com.example.data.DomainType
import com.example.data.JournalEntry
import com.example.data.NoteScopeType
import java.util.Locale

data class BibleBookInfo(
    val index: Int,
    val name: String,
    val shortName: String,
    val testament: String, // "at" or "nt"
    val maxChapter: Int,
    val myBibleNumber: Int,
    val aliases: List<String>
)

object BibleParser {

    val BOOKS: List<BibleBookInfo> = listOf(
        BibleBookInfo(0, "1. Mose", "1Mo", "at", 50, 10, listOf("1. Mose", "1 Mose", "1. Mo", "1 Mo", "1Mo", "1Mose", "I Mose", "I. Mose", "Genesis", "Gen", "Gn")),
        BibleBookInfo(1, "2. Mose", "2Mo", "at", 40, 20, listOf("2. Mose", "2 Mose", "2. Mo", "2 Mo", "2Mo", "2Mose", "II Mose", "II. Mose", "Exodus", "Exod", "Ex.")),
        BibleBookInfo(2, "3. Mose", "3Mo", "at", 27, 30, listOf("3. Mose", "3 Mose", "3. Mo", "3 Mo", "3Mo", "3Mose", "III Mose", "III. Mose", "Levitikus", "Leviticus", "Lev", "Lv")),
        BibleBookInfo(3, "4. Mose", "4Mo", "at", 36, 40, listOf("4. Mose", "4 Mose", "4. Mo", "4 Mo", "4Mo", "4Mose", "IV Mose", "IV. Mose", "Numeri", "Numbers", "Num", "Nm")),
        BibleBookInfo(4, "5. Mose", "5Mo", "at", 34, 50, listOf("5. Mose", "5 Mose", "5. Mo", "5 Mo", "5Mo", "5Mose", "V Mose", "V. Mose", "Deuteronomium", "Deuteronomy", "Dtn", "Deut", "Dt")),
        BibleBookInfo(5, "Josua", "Jos", "at", 24, 60, listOf("Josua", "Joshua", "Josh", "Jos")),
        BibleBookInfo(6, "Richter", "Ri", "at", 21, 70, listOf("Richter", "Richt", "Judges", "Judg", "Jdg", "Ri")),
        BibleBookInfo(7, "Rut", "Rut", "at", 4, 80, listOf("Ruth", "Rut")),
        BibleBookInfo(8, "1. Samuel", "1Sam", "at", 31, 90, listOf("1. Samuel", "1 Samuel", "1. Sam", "1 Sam", "1Sam", "1. Sa", "1 Sa", "I Samuel", "I. Samuel", "I Sam")),
        BibleBookInfo(9, "2. Samuel", "2Sam", "at", 24, 100, listOf("2. Samuel", "2 Samuel", "2. Sam", "2 Sam", "2Sam", "2. Sa", "2 Sa", "II Samuel", "II. Samuel", "II Sam")),
        BibleBookInfo(10, "1. Könige", "1Kön", "at", 22, 110, listOf("1. Könige", "1 Könige", "1. Koenige", "1 Koenige", "1. Kön", "1 Kön", "1Kön", "1Koen", "1 Kings", "1. Kings", "1 Kgs", "1Kgs", "1 Ki", "1Ki", "1 Kg", "I Könige", "I. Könige", "I Kings")),
        BibleBookInfo(11, "2. Könige", "2Kön", "at", 25, 120, listOf("2. Könige", "2 Könige", "2. Koenige", "2 Koenige", "2. Kön", "2 Kön", "2Kön", "2Koen", "2 Kings", "2. Kings", "2 Kgs", "2Kgs", "2 Ki", "2Ki", "2 Kg", "II Könige", "II. Könige", "II Kings")),
        BibleBookInfo(12, "1. Chronik", "1Chr", "at", 29, 130, listOf("1. Chronik", "1 Chronik", "1. Chronika", "1 Chronicles", "1Chronicles", "1. Chr", "1 Chr", "1Chr", "1 Ch", "1Ch", "I Chronik", "I Chronicles")),
        BibleBookInfo(13, "2. Chronik", "2Chr", "at", 36, 140, listOf("2. Chronik", "2 Chronik", "2. Chronika", "2 Chronicles", "2Chronicles", "2. Chr", "2 Chr", "2Chr", "2 Ch", "2Ch", "II Chronik", "II Chronicles")),
        BibleBookInfo(14, "Esra", "Esr", "at", 10, 150, listOf("Esra", "Ezra", "Esr", "Ezr")),
        BibleBookInfo(15, "Nehemia", "Neh", "at", 13, 160, listOf("Nehemia", "Nehemiah", "Neh")),
        BibleBookInfo(16, "Ester", "Est", "at", 10, 190, listOf("Esther", "Ester", "Esth", "Est")),
        BibleBookInfo(17, "Hiob", "Hiob", "at", 42, 220, listOf("Hiob", "Ijob", "Job")),
        BibleBookInfo(18, "Psalmen", "Ps", "at", 150, 230, listOf("Psalmen", "Psalms", "Psalm", "Psa", "Pss", "Ps")),
        BibleBookInfo(19, "Sprüche", "Spr", "at", 31, 240, listOf("Sprüche", "Sprueche", "Proverbs", "Prov", "Prv", "Sprw", "Spr")),
        BibleBookInfo(20, "Prediger", "Pred", "at", 12, 250, listOf("Prediger", "Kohelet", "Ecclesiastes", "Eccles", "Eccl", "Ecc", "Qoh", "Pred", "Koh")),
        BibleBookInfo(21, "Hohelied", "Hld", "at", 8, 260, listOf("Hohelied", "Hoheslied", "Hohes Lied", "Song of Solomon", "Song of Songs", "Canticles", "Cant", "SoS", "Hld", "Hhl")),
        BibleBookInfo(22, "Jesaja", "Jes", "at", 66, 290, listOf("Jesaja", "Isaiah", "Isa", "Jes")),
        BibleBookInfo(23, "Jeremia", "Jer", "at", 52, 300, listOf("Jeremia", "Jeremiah", "Jer")),
        BibleBookInfo(24, "Klagelieder", "Klgl", "at", 5, 310, listOf("Klagelieder", "Lamentations", "Lam", "Klgl", "Klg")),
        BibleBookInfo(25, "Hesekiel", "Hes", "at", 48, 330, listOf("Hesekiel", "Ezechiel", "Ezekiel", "Ezek", "Eze", "Hes", "Ez")),
        BibleBookInfo(26, "Daniel", "Dan", "at", 12, 340, listOf("Daniel", "Dan")),
        BibleBookInfo(27, "Hosea", "Hos", "at", 14, 350, listOf("Hosea", "Hos")),
        BibleBookInfo(28, "Joel", "Joel", "at", 4, 360, listOf("Joel")),
        BibleBookInfo(29, "Amos", "Am", "at", 9, 370, listOf("Amos", "Am.")),
        BibleBookInfo(30, "Obadja", "Obd", "at", 1, 380, listOf("Obadja", "Obadiah", "Obad", "Oba", "Obd")),
        BibleBookInfo(31, "Jona", "Jona", "at", 4, 390, listOf("Jona", "Jonah", "Jon")),
        BibleBookInfo(32, "Micha", "Mi", "at", 7, 400, listOf("Micha", "Micah", "Mic", "Mi.")),
        BibleBookInfo(33, "Nahum", "Nah", "at", 3, 410, listOf("Nahum", "Nah")),
        BibleBookInfo(34, "Habakuk", "Hab", "at", 3, 420, listOf("Habakuk", "Habakkuk", "Hab")),
        BibleBookInfo(35, "Zefanja", "Zef", "at", 3, 430, listOf("Zefanja", "Zephanja", "Zephaniah", "Zeph", "Zef", "Zep")),
        BibleBookInfo(36, "Haggai", "Hag", "at", 2, 440, listOf("Haggai", "Hag")),
        BibleBookInfo(37, "Sacharja", "Sach", "at", 14, 450, listOf("Sacharja", "Zechariah", "Zech", "Zec", "Sach")),
        BibleBookInfo(38, "Maleachi", "Mal", "at", 3, 460, listOf("Maleachi", "Malachi", "Mal")),
        BibleBookInfo(39, "Matthäus", "Mt", "nt", 28, 470, listOf("Matthäus", "Matthaeus", "Matthew", "Matth", "Matt", "Mat", "Mt")),
        BibleBookInfo(40, "Markus", "Mk", "nt", 16, 480, listOf("Markus", "Mark", "Mrk", "Mk")),
        BibleBookInfo(41, "Lukas", "Lk", "nt", 24, 490, listOf("Lukas", "Luke", "Luk", "Luc", "Lk")),
        BibleBookInfo(42, "Johannes", "Joh", "nt", 21, 500, listOf("Johannes", "John", "Joh", "Jhn", "Jn")),
        BibleBookInfo(43, "Apostelgeschichte", "Apg", "nt", 28, 510, listOf("Apostelgeschichte", "Apostelgesch", "Apostelg", "Acts of the Apostles", "Acts", "Act", "Apg")),
        BibleBookInfo(44, "Römer", "Röm", "nt", 16, 520, listOf("Römer", "Roemer", "Romans", "Rom", "Röm", "Roem")),
        BibleBookInfo(45, "1. Korinther", "1Kor", "nt", 16, 530, listOf("1. Korinther", "1 Korinther", "1. Kor", "1 Kor", "1Kor", "1 Corinthians", "1Corinthians", "1. Cor", "1 Cor", "1Cor", "1 Co", "I Korinther", "I Corinthians", "I Kor", "I Cor")),
        BibleBookInfo(46, "2. Korinther", "2Kor", "nt", 13, 540, listOf("2. Korinther", "2 Korinther", "2. Kor", "2 Kor", "2Kor", "2 Corinthians", "2Corinthians", "2. Cor", "2 Cor", "2Cor", "2 Co", "II Korinther", "II Corinthians", "II Kor", "II Cor")),
        BibleBookInfo(47, "Galater", "Gal", "nt", 6, 550, listOf("Galater", "Galatians", "Gal")),
        BibleBookInfo(48, "Epheser", "Eph", "nt", 6, 560, listOf("Epheser", "Ephesians", "Ephes", "Eph")),
        BibleBookInfo(49, "Philipper", "Phil", "nt", 4, 570, listOf("Philipper", "Philippians", "Phil", "Php")),
        BibleBookInfo(50, "Kolosser", "Kol", "nt", 4, 580, listOf("Kolosser", "Colossians", "Col", "Kol")),
        BibleBookInfo(51, "1. Thessalonicher", "1Thess", "nt", 5, 590, listOf("1. Thessalonicher", "1 Thessalonicher", "1. Thess", "1 Thess", "1Thess", "1 Thessalonians", "1Thessalonians", "1 Thes", "1Thes", "1. Th", "1 Th", "1Th", "I Thessalonicher", "I Thessalonians", "I Thess")),
        BibleBookInfo(52, "2. Thessalonicher", "2Thess", "nt", 3, 600, listOf("2. Thessalonicher", "2 Thessalonicher", "2. Thess", "2 Thess", "2Thess", "2 Thessalonians", "2Thessalonians", "2 Thes", "2Thes", "2. Th", "2 Th", "2Th", "II Thessalonicher", "II Thessalonians", "II Thess")),
        BibleBookInfo(53, "1. Timotheus", "1Tim", "nt", 6, 610, listOf("1. Timotheus", "1 Timotheus", "1. Tim", "1 Tim", "1Tim", "1 Timothy", "1Timothy", "1 Ti", "1Ti", "1Tm", "I Timotheus", "I Timothy", "I Tim")),
        BibleBookInfo(54, "2. Timotheus", "2Tim", "nt", 4, 620, listOf("2. Timotheus", "2 Timotheus", "2. Tim", "2 Tim", "2Tim", "2 Timothy", "2Timothy", "2 Ti", "2Ti", "2Tm", "II Timotheus", "II Timothy", "II Tim")),
        BibleBookInfo(55, "Titus", "Tit", "nt", 3, 630, listOf("Titus", "Tit")),
        BibleBookInfo(56, "Philemon", "Phlm", "nt", 1, 640, listOf("Philemon", "Philem", "Phlm", "Phm")),
        BibleBookInfo(57, "Hebräer", "Hebr", "nt", 13, 650, listOf("Hebräer", "Hebraeer", "Hebrews", "Hebr", "Heb")),
        BibleBookInfo(58, "Jakobus", "Jak", "nt", 5, 660, listOf("Jakobus", "James", "Jas", "Jak")),
        BibleBookInfo(59, "1. Petrus", "1Petr", "nt", 5, 670, listOf("1. Petrus", "1 Petrus", "1. Petr", "1 Petr", "1Petr", "1 Peter", "1Peter", "1 Pet", "1Pet", "1 Pe", "1. Pt", "1 Pt", "1Pt", "I Petrus", "I Peter", "I Petr", "I Pet")),
        BibleBookInfo(60, "2. Petrus", "2Petr", "nt", 3, 680, listOf("2. Petrus", "2 Petrus", "2. Petr", "2 Petr", "2Petr", "2 Peter", "2Peter", "2 Pet", "2Pet", "2 Pe", "2. Pt", "2 Pt", "2Pt", "II Petrus", "II Peter", "II Petr", "II Pet")),
        BibleBookInfo(61, "1. Johannes", "1Joh", "nt", 5, 690, listOf("1. Johannes", "1 Johannes", "1. Joh", "1 Joh", "1Joh", "1 John", "1John", "1 Jn", "1Jn", "1 Jo", "1Jh", "I Johannes", "I John", "I Joh")),
        BibleBookInfo(62, "2. Johannes", "2Joh", "nt", 1, 700, listOf("2. Johannes", "2 Johannes", "2. Joh", "2 Joh", "2Joh", "2 John", "2John", "2 Jn", "2Jn", "2 Jo", "2Jh", "II Johannes", "II John", "II Joh")),
        BibleBookInfo(63, "3. Johannes", "3Joh", "nt", 1, 710, listOf("3. Johannes", "3 Johannes", "3. Joh", "3 Joh", "3Joh", "3 John", "3John", "3 Jn", "3Jn", "3 Jo", "3Jh", "III Johannes", "III John", "III Joh")),
        BibleBookInfo(64, "Judas", "Jud", "nt", 1, 720, listOf("Judas", "Jude", "Jud")),
        BibleBookInfo(65, "Offenbarung", "Offb", "nt", 22, 730, listOf("Offenbarung", "Offb", "Off", "Revelation", "Revelations", "Rev", "Apocalypse", "Apoc", "Apk"))
    )

    val BOOK_BY_NAME: Map<String, BibleBookInfo> = BOOKS.associateBy { it.name }
    val BOOK_BY_SHORT_NAME: Map<String, BibleBookInfo> = BOOKS.associateBy { it.shortName }
    val BOOK_BY_MYBIBLE_NUMBER: Map<Int, BibleBookInfo> = BOOKS.associateBy { it.myBibleNumber }
    val BOOK_ORDER: Map<String, Int> = BOOKS.associate { it.name to it.index }

    private fun normalizeAlias(s: String): String {
        var out = s.trim().trimEnd('.').replace(Regex("\\s+"), " ").lowercase(Locale.GERMAN)
        // Map leading Roman numerals I / II / III / IV / V to digits
        out = when {
            out.startsWith("iii.") || out.startsWith("iii ") -> "3 " + out.drop(4).trimStart()
            out.startsWith("ii.") || out.startsWith("ii ") -> "2 " + out.drop(3).trimStart()
            out.startsWith("iv.") || out.startsWith("iv ") -> "4 " + out.drop(3).trimStart()
            out.startsWith("i.") || out.startsWith("i ") -> "1 " + out.drop(2).trimStart()
            out.startsWith("v.") || out.startsWith("v ") -> "5 " + out.drop(2).trimStart()
            else -> out
        }
        return out
    }

    private fun normalizeCompact(s: String): String =
        normalizeAlias(s)
            .replace("ä", "ae")
            .replace("ö", "oe")
            .replace("ü", "ue")
            .replace("ß", "ss")
            .replace(".", "")
            .replace(" ", "")

    private val aliasToCanonical: Map<String, String> = buildMap {
        BOOKS.forEach { b ->
            put(normalizeAlias(b.name), b.name)
            put(normalizeAlias(b.shortName), b.name)
            b.aliases.forEach { a -> put(normalizeAlias(a), b.name) }
        }
        // Extra explicit short forms for lookup
        put("am", "Amos")
        put("mi", "Micha")
        put("ex", "2. Mose")
    }

    private val compactToCanonical: Map<String, String> = buildMap {
        BOOKS.forEach { b ->
            put(normalizeCompact(b.name), b.name)
            put(normalizeCompact(b.shortName), b.name)
            b.aliases.forEach { a -> put(normalizeCompact(a), b.name) }
        }
        put("am", "Amos")
        put("mi", "Micha")
        put("ex", "2. Mose")
    }

    fun resolveBookName(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val norm = normalizeAlias(raw)
        aliasToCanonical[norm]?.let { return it }
        val compact = normalizeCompact(raw)
        return compactToCanonical[compact]
    }

    fun shortNameFor(rawBook: String): String {
        val canonical = resolveBookName(rawBook) ?: rawBook
        return BOOK_BY_NAME[canonical]?.shortName ?: canonical
    }

    private val aliasAlternation: String by lazy {
        val allAliases = BOOKS.flatMap { listOf(it.name, it.shortName) + it.aliases }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedWith(compareByDescending<String> { it.length }.thenBy { it })

        allAliases.joinToString("|") { alias ->
            aliasToRegexPattern(alias)
        }
    }

    private fun aliasToRegexPattern(alias: String): String {
        val leadingDigit = Regex("""^([1-5])\.?\s*(.+)$""").matchEntire(alias)
        if (leadingDigit != null) {
            val d = leadingDigit.groupValues[1]
            val rest = leadingDigit.groupValues[2].trim()
            val escapedRest = Regex.escape(rest).replace("\\ ", "\\s+").replace("\\.", "\\.?")
            return "$d\\.?\\s*$escapedRest"
        }
        val leadingRoman = Regex("""^(III|II|IV|I|V)\.?\s+(.+)$""").matchEntire(alias)
        if (leadingRoman != null) {
            val rom = leadingRoman.groupValues[1]
            val rest = leadingRoman.groupValues[2].trim()
            val escapedRest = Regex.escape(rest).replace("\\ ", "\\s+").replace("\\.", "\\.?")
            return "$rom(?:\\.\\s*|\\s+)$escapedRest"
        }
        // Keep intentional trailing dot on ambiguous 2-letter abbreviations like "Am." or "Mi."
        val hasIntentionalDot = alias == "Am." || alias == "Mi."
        return if (hasIntentionalDot) {
            Regex.escape(alias.dropLast(1)) + "\\.?"
        } else {
            Regex.escape(alias).replace("\\ ", "\\s+").replace("\\.", "\\.?")
        }
    }

    // Matches the book + chapter head of a reference. Tail syntax (verses, ranges, ff, lists, semicolons)
    // is parsed cleanly by the scanner below to avoid regex backtracking issues.
    private val bookChapterHeadRegex: Regex by lazy {
        Regex(
            """(?<![A-Za-zÄÖÜäöüß0-9])($aliasAlternation)(\.?\s*)(?:Kapitel\s+|Kap\.?\s*)?([1-9]\d{0,2})(?![0-9])""",
            RegexOption.IGNORE_CASE
        )
    }

    // Bare reference matcher for contextual matches near an active book or within a book-scoped entry
    private val bareChapterVerseHeadRegex = Regex(
        """(?<![A-Za-zÄÖÜäöüß0-9.,:])([1-9]\d{0,2})(?:,\s*|:\s*|\.(?=[1-9]))([1-9]\d{0,2})(?![0-9])"""
    )

    // Continuation patterns applied right after a parsed reference
    private val verseSepPrefixRegex = Regex("""^(?:,\s*|:\s*|\.(?=[1-9])|\s+(?:Vers|V\.?)\s*)([1-9]\d{0,2})(?![0-9])""")
    private val subVerseSuffixRegex = Regex("""^([a-e])(?![A-Za-zÄÖÜäöüß])""", RegexOption.IGNORE_CASE)
    private val subVerseRangeOnlyRegex = Regex("""^\s*[-–—]\s*[a-e](?![A-Za-zÄÖÜäöüß])""", RegexOption.IGNORE_CASE)
    private val ffSuffixRegex = Regex("""^\s*(ff?\.?)(?![A-Za-zÄÖÜäöüß])""", RegexOption.IGNORE_CASE)
    private val crossChapterRangeRegex = Regex("""^\s*(?:[-–—]|\bbis\b)\s*([1-9]\d{0,2})(?:,\s*|:\s*|\.(?=[1-9]))([1-9]\d{0,2})(?![0-9])""", RegexOption.IGNORE_CASE)
    private val simpleRangeEndRegex = Regex("""^\s*(?:[-–—]|\bbis\b)\s*([1-9]\d{0,2})(?![0-9])""", RegexOption.IGNORE_CASE)
    private val semiSepRegex = Regex("""^\s*;\s*""")
    private val commaNewChapLookaheadRegex = Regex("""^\s*,\s*([1-9]\d{0,2})(?:,\s*(?=[1-9])|:\s*(?=[1-9])|\.(?=[1-9]))""")
    private val explicitVerseKeywordRegex = Regex("""^(?:Vers|V\.?)\s*([1-9]\d{0,2})(?![0-9])""", RegexOption.IGNORE_CASE)
    private val sameChapListItemRegex = Regex("""^\s*([.,])\s*([1-9]\d{0,2})(?![0-9])""")
    private val bareChapterOnlyRegex = Regex("""^([1-9]\d{0,2})(?![0-9])""")
    private val yearAfterDotRegex = Regex("""^\.\d{4}\b""")
    private val unitSuffixRegex = Regex(
        """^\s*(?:€|EUR|\$|%|Uhr|kg|km|cm|mm|ml|MB|GB|KB|Hz|Std|Min|Sek|Mio|Mrd|Tage|Tag|Jahre|Jahr|Monate|Monat|Wochen|Woche|Stunden|Stunde|Minuten|Minute|Euro|Prozent|Mal|mal)\b""",
        RegexOption.IGNORE_CASE
    )
    private val ordinalProseWordRegex = Regex(
        """^\.\s*(?:Mai|Juni|Juli|April|August|März|Maerz|Januar|Februar|September|Oktober|November|Dezember|Tag|Tage|Tagen|Woche|Wochen|Monat|Monate|Monaten|Jahr|Jahre|Jahren|Mal|Buch|Bücher|Kapitel|Klasse|Platz|Rang|Teil|Auflage|Person|Personen|Leute)\b""",
        RegexOption.IGNORE_CASE
    )
    private val personalBookNames = setOf(
        "johannes", "john", "lukas", "luke", "markus", "mark", "matthäus", "matthaeus", "matthew",
        "daniel", "jakobus", "james", "judas", "jude", "ruth", "rut", "esther", "ester",
        "joel", "jona", "jonah", "micha", "hiob", "job", "samuel", "amos", "am", "mi"
    )
    private val chapterUnitBlacklist = Regex(
        """^\s*(?:Tage|Tag|Tagen|Jahre|Jahr|Jahren|Monate|Monat|Monaten|Wochen|Woche|Stunden|Stunde|Minuten|Minute|Sekunden|Uhr|Euro|EUR|€|%|Prozent|Mal|mal|Personen|Leute|Kinder|Bücher|Punkte)\b""",
        RegexOption.IGNORE_CASE
    )

    private val leadingNumberedLineRegex = Regex("""^([1-5])\.\s+(.+)$""")

    private val numberedBookTokenMap: Map<Int, Regex> by lazy {
        val grouped = mutableMapOf<Int, MutableSet<String>>()
        for (book in BOOKS) {
            val firstDigit = book.name.firstOrNull()?.digitToIntOrNull() ?: continue
            if (firstDigit !in 1..5) continue
            val set = grouped.getOrPut(firstDigit) { linkedSetOf() }
            val candidates = listOf(book.name, book.shortName) + book.aliases
            for (alias in candidates) {
                val m = Regex("""^$firstDigit\.?\s+(.+)$""").matchEntire(alias.trim()) ?: continue
                val suffix = m.groupValues[1].trim()
                if (suffix.isNotEmpty()) {
                    set.add(suffix)
                    if (suffix in setOf("Mose", "Samuel", "Könige", "Koenige", "Chronik")) {
                        set.add("${suffix}buch")
                    }
                    if (suffix in setOf("Korinther", "Thessalonicher", "Timotheus", "Petrus", "Johannes")) {
                        set.add("${suffix}brief")
                    }
                }
            }
        }
        grouped.mapValues { (_, tokens) ->
            val safeTokens = tokens
                .filter { it.length >= 3 || it.endsWith(".") }
                .sortedByDescending { it.length }
            val alternation = safeTokens.joinToString("|") { tok ->
                Regex.escape(tok).replace("\\ ", "\\s+").replace("\\.", "\\.?")
            }
            Regex(
                """^(?:Buch\s+(?:der\s+)?)?(?:$alternation)\.?(?=$|[\s:.,;–—\-)\]*_~=`!?])""",
                RegexOption.IGNORE_CASE
            )
        }
    }

    /**
     * Returns true when [line] starts with a numbered Bible book (e.g., "1. Korinther 12,25",
     * "2. Mose 3,14", "1. Petrus", "3. Joh 4") so Markdown parsers do not treat the leading
     * book number ("1.") as an ordered list item.
     */
    fun startsWithNumberedBook(line: String): Boolean {
        val trimmed = line.trimStart()
        val m = leadingNumberedLineRegex.find(trimmed) ?: return false
        val digit = m.groupValues[1].toIntOrNull() ?: return false
        val restRaw = m.groupValues[2].trimStart()
        if (restRaw.isEmpty()) return false

        val restPlain = MarkdownParser.stripInlineFormatting(restRaw).trimStart()
        val tokenRegex = numberedBookTokenMap[digit]
        if (tokenRegex != null && (tokenRegex.containsMatchIn(restRaw) || tokenRegex.containsMatchIn(restPlain))) {
            return true
        }

        val candidate = "$digit. $restPlain"
        val spans = findRefSpans(candidate)
        return spans.firstOrNull()?.start == 0
    }

    data class RefMatchSpan(
        val start: Int,
        val end: Int,
        val ref: BibleRef,
        val displayText: String
    )

    private data class TailParseResult(
        val ref: BibleRef,
        val endOffset: Int
    )

    fun parseSingleRef(input: String?): BibleRef? {
        if (input.isNullOrBlank()) return null
        val trimmed = input.trim()
        val spans = findRefSpans(trimmed)
        if (spans.isNotEmpty()) {
            return spans.first().ref
        }
        val book = resolveBookName(trimmed) ?: return null
        return BibleRef(book = book, raw = trimmed)
    }

    fun formatDisplayRef(bibleRef: BibleRef?, rawPrimaryText: String): String {
        val trimmed = rawPrimaryText.trim()
        if (trimmed.isNotEmpty()) {
            val spans = findRefSpans(trimmed, bibleRef?.book?.let { resolveBookName(it) ?: it })
            if (spans.isNotEmpty()) {
                if (spans.size == 1 && spans[0].start == 0 && spans[0].end >= trimmed.length - 1) {
                    return spans[0].ref.label
                }
                val sb = StringBuilder(trimmed)
                var lastBook: String? = null
                val replacements = mutableListOf<Triple<Int, Int, String>>()
                for (s in spans) {
                    val startsWithDigitPrefix = s.displayText.firstOrNull()?.isDigit() == true &&
                        s.displayText.length >= 2 && (s.displayText[1].isLetter() || s.displayText[1] == '.')
                    val startsWithLetter = s.displayText.firstOrNull()?.isLetter() == true
                    val isContinuation = lastBook == s.ref.book && !startsWithLetter && !startsWithDigitPrefix
                    val rep = if (isContinuation) {
                        s.ref.formatWithoutBook()
                    } else {
                        s.ref.label
                    }
                    lastBook = s.ref.book
                    replacements.add(Triple(s.start, s.end, rep))
                }
                for (i in replacements.indices.reversed()) {
                    val (st, en, rep) = replacements[i]
                    sb.replace(st, en, rep)
                }
                return sb.toString()
            }
            resolveBookName(trimmed)?.let { return shortNameFor(it) }
            return trimmed
        }
        return bibleRef?.label ?: ""
    }

    fun getEntryPrimaryOrFirstRef(entry: JournalEntry): BibleRef? {
        if (entry.domain != DomainType.BIBELNOTIZ && entry.domain != DomainType.GESICHT && entry.domain != DomainType.EINDRUCK) {
            return getEntryAllRefs(entry).firstOrNull()
        }
        entry.bibleRef?.let { raw ->
            val resolved = resolveBookName(raw.book) ?: raw.book
            return if (resolved == raw.book) raw else raw.copy(book = resolved)
        }
        if (entry.primaryText.isNotBlank()) {
            parseSingleRef(entry.primaryText)?.let { return it }
        }
        return getEntryAllRefs(entry).firstOrNull()
    }

    private fun BibleRef.formatWithoutBook(): String = buildString {
        if (chapter != null) {
            append(chapter)
            if (verseStart != null) {
                append(',')
                append(verseStart)
                if (chapterEnd != null && chapterEnd != chapter) {
                    append('–')
                    append(chapterEnd)
                    if (verseEnd != null) {
                        append(',')
                        append(verseEnd)
                    }
                } else if (verseEnd != null && verseEnd != verseStart) {
                    append('–')
                    append(verseEnd)
                }
            } else if (chapterEnd != null && chapterEnd != chapter) {
                append('–')
                append(chapterEnd)
            }
        }
    }

    private fun tailSlice(text: String, cursor: Int, maxLen: Int = 64): String {
        if (cursor >= text.length) return ""
        return text.substring(cursor, minOf(text.length, cursor + maxLen))
    }

    private fun parseHeadMatch(
        text: String,
        m: MatchResult
    ): TailParseResult? {
        val bookRaw = m.groupValues[1]
        val sepRaw = m.groupValues[2]
        val chapStr = m.groupValues[3]
        val chap = chapStr.toIntOrNull() ?: return null
        val book = resolveBookName(bookRaw) ?: return null
        val bookInfo = BOOK_BY_NAME[book] ?: return null

        val hasDotOnAlias = bookRaw.endsWith(".") || sepRaw.startsWith(".")
        val hasBookChapSep = sepRaw.isNotEmpty() ||
            m.value.contains("Kap", ignoreCase = true)

        val afterChap = m.range.last + 1
        val rest = tailSlice(text, afterChap, 64)

        // Ambiguous stopword / personal-name guards
        val lowerAliasTrimmed = bookRaw.trim().trimEnd('.').lowercase(Locale.GERMAN)
        val hasVerseAhead = verseSepPrefixRegex.find(rest) != null
        if (lowerAliasTrimmed == "am" && !hasDotOnAlias) {
            // Avoid German "am 10. Mai" / "Am 3. Tag"; allow "Am 3,7" (uppercase + verse sep)
            if (!bookRaw.first().isUpperCase() || !hasVerseAhead) return null
        }
        if (lowerAliasTrimmed == "mi" && !hasDotOnAlias) {
            if (!bookRaw.first().isUpperCase() || !hasVerseAhead) return null
        }
        if (lowerAliasTrimmed == "job" && bookRaw.first().isLowerCase() && !hasVerseAhead) {
            return null
        }

        // If no whitespace or dot between alias and digits (e.g. "Ps2"), require an explicit verse separator
        if (!hasBookChapSep && !hasVerseAhead) return null

        // Reject dates like "Johannes 12.10.2024"
        if (rest.startsWith(".") && hasVerseAhead) {
            val vMatch = verseSepPrefixRegex.find(rest)!!
            val afterV = tailSlice(text, afterChap + vMatch.range.last + 1, 16)
            if (yearAfterDotRegex.containsMatchIn(afterV)) return null
        }

        val vStartMatch = if (bookInfo.maxChapter == 1 && chap > 1) null else verseSepPrefixRegex.find(rest)
        if (vStartMatch != null) {
            // Reject unit suffixes immediately after verse like "3,50 €" or "12,5 Uhr"
            val vDigits = vStartMatch.groupValues[1]
            val vStart = vDigits.toIntOrNull() ?: return null
            if (chap !in 1..bookInfo.maxChapter || vStart !in 1..176) return null

            var cursor = afterChap + vStartMatch.range.last + 1
            // Consume optional sub-verse letter [a-e]
            subVerseSuffixRegex.find(tailSlice(text, cursor, 8))?.let { sv ->
                cursor += sv.range.last + 1
            }

            // Check unit suffixes right after verse (before consuming ranges)
            if (unitSuffixRegex.containsMatchIn(tailSlice(text, cursor, 32))) return null

            var chapterEnd: Int? = null
            var verseEnd: Int? = null

            val afterVerseText = tailSlice(text, cursor, 48)
            val crossMatch = crossChapterRangeRegex.find(afterVerseText)
            if (crossMatch != null) {
                val c2 = crossMatch.groupValues[1].toIntOrNull()
                val v2 = crossMatch.groupValues[2].toIntOrNull()
                if (c2 != null && v2 != null && c2 in chap..bookInfo.maxChapter && v2 in 1..176) {
                    chapterEnd = c2
                    verseEnd = v2
                    cursor += crossMatch.range.last + 1
                    subVerseSuffixRegex.find(tailSlice(text, cursor, 8))?.let { cursor += it.range.last + 1 }
                    ffSuffixRegex.find(tailSlice(text, cursor, 16))?.let { ff ->
                        if (ff.groupValues[1].startsWith("ff", ignoreCase = true)) {
                            verseEnd = (v2 + 3).coerceAtMost(176)
                        } else {
                            verseEnd = (v2 + 1).coerceAtMost(176)
                        }
                        cursor += ff.range.last + 1
                    }
                }
            } else {
                val simpleMatch = simpleRangeEndRegex.find(afterVerseText)
                if (simpleMatch != null) {
                    val v2 = simpleMatch.groupValues[1].toIntOrNull()
                    if (v2 != null && v2 >= vStart && v2 <= 176) {
                        val afterSimple = tailSlice(text, cursor + simpleMatch.range.last + 1, 32)
                        if (!unitSuffixRegex.containsMatchIn(afterSimple)) {
                            verseEnd = v2
                            cursor += simpleMatch.range.last + 1
                            subVerseSuffixRegex.find(tailSlice(text, cursor, 8))?.let { cursor += it.range.last + 1 }
                            ffSuffixRegex.find(tailSlice(text, cursor, 16))?.let { ff ->
                                verseEnd = if (ff.groupValues[1].startsWith("ff", true)) (v2 + 3).coerceAtMost(176) else (v2 + 1).coerceAtMost(176)
                                cursor += ff.range.last + 1
                            }
                        }
                    }
                } else {
                    val subRange = subVerseRangeOnlyRegex.find(afterVerseText)
                    if (subRange != null) {
                        cursor += subRange.range.last + 1
                    }
                    ffSuffixRegex.find(tailSlice(text, cursor, 16))?.let { ff ->
                        verseEnd = if (ff.groupValues[1].startsWith("ff", true)) (vStart + 3).coerceAtMost(176) else (vStart + 1).coerceAtMost(176)
                        cursor += ff.range.last + 1
                    }
                }
            }

            val ref = BibleRef(
                book = book,
                chapter = chap,
                verseStart = vStart,
                verseEnd = verseEnd,
                chapterEnd = chapterEnd,
                raw = text.substring(m.range.first, cursor).trim()
            )
            return TailParseResult(ref, cursor)
        }

        // Chapter-only OR single-chapter book verse ("Judas 24-25", "Phlm 10")
        if (ordinalProseWordRegex.containsMatchIn(rest)) return null
        if (lowerAliasTrimmed in personalBookNames && chapterUnitBlacklist.containsMatchIn(rest)) return null
        if (unitSuffixRegex.containsMatchIn(rest)) return null

        var cursor = afterChap
        if (bookInfo.maxChapter == 1 && chap > 1) {
            if (chap > 176) return null
            var vEnd: Int? = null
            val simpleMatch = simpleRangeEndRegex.find(rest)
            if (simpleMatch != null) {
                val v2 = simpleMatch.groupValues[1].toIntOrNull()
                if (v2 != null && v2 >= chap && v2 <= 176) {
                    vEnd = v2
                    cursor += simpleMatch.range.last + 1
                    subVerseSuffixRegex.find(tailSlice(text, cursor, 8))?.let { cursor += it.range.last + 1 }
                }
            } else {
                subVerseSuffixRegex.find(rest)?.let { cursor += it.range.last + 1 }
                ffSuffixRegex.find(tailSlice(text, cursor, 16))?.let { ff ->
                    vEnd = if (ff.groupValues[1].startsWith("ff", true)) (chap + 3).coerceAtMost(176) else (chap + 1).coerceAtMost(176)
                    cursor += ff.range.last + 1
                }
            }
            val ref = BibleRef(
                book = book,
                chapter = 1,
                verseStart = chap,
                verseEnd = vEnd,
                raw = text.substring(m.range.first, cursor).trim()
            )
            return TailParseResult(ref, cursor)
        }

        if (chap !in 1..bookInfo.maxChapter) return null
        var chapEnd: Int? = null
        val chapRange = simpleRangeEndRegex.find(rest)
        if (chapRange != null) {
            val c2 = chapRange.groupValues[1].toIntOrNull()
            if (c2 != null && c2 in (chap + 1)..bookInfo.maxChapter) {
                val afterChapRange = tailSlice(text, cursor + chapRange.range.last + 1, 32)
                if (!chapterUnitBlacklist.containsMatchIn(afterChapRange) && !unitSuffixRegex.containsMatchIn(afterChapRange)) {
                    chapEnd = c2
                    cursor += chapRange.range.last + 1
                }
            }
        } else {
            ffSuffixRegex.find(rest)?.let { ff ->
                val delta = if (ff.groupValues[1].startsWith("ff", true)) 3 else 1
                chapEnd = (chap + delta).coerceAtMost(bookInfo.maxChapter)
                cursor += ff.range.last + 1
            }
        }

        val ref = BibleRef(
            book = book,
            chapter = chap,
            chapterEnd = chapEnd,
            raw = text.substring(m.range.first, cursor).trim()
        )
        return TailParseResult(ref, cursor)
    }

    private fun parseContinuations(
        text: String,
        startCursor: Int,
        bookInfo: BibleBookInfo,
        initialChapter: Int,
        initialHasVerse: Boolean
    ): List<RefMatchSpan> {
        val out = mutableListOf<RefMatchSpan>()
        var cursor = startCursor
        var activeChapter = initialChapter
        var inVerseList = initialHasVerse

        while (cursor < text.length) {
            val rest = tailSlice(text, cursor, 64)

            // 1. Check semicolon or comma introducing a NEW chapter+verse (e.g. "; 4,14", "; 12", ", 4:14")
            val semiMatch = semiSepRegex.find(rest)
            val commaNewChap = if (semiMatch == null && inVerseList) {
                commaNewChapLookaheadRegex.find(rest)?.takeIf { m ->
                    val candChap = m.groupValues[1].toIntOrNull()
                    val sepCharIndex = m.groups[1]!!.range.last + 1
                    val hasSpaceAfterInnerComma = rest.getOrNull(sepCharIndex) == ',' &&
                        rest.getOrNull(sepCharIndex + 1)?.isWhitespace() == true
                    candChap != null && candChap in 1..bookInfo.maxChapter && !hasSpaceAfterInnerComma
                }
            } else null
            if (semiMatch != null || commaNewChap != null) {
                val sepLen = if (semiMatch != null) {
                    semiMatch.range.last + 1
                } else {
                    rest.indexOfFirst { it.isDigit() }
                }
                val itemStart = cursor + sepLen
                if (itemStart >= text.length) break

                // Do NOT consume if a new book reference starts right after ';' / ','
                if (bookChapterHeadRegex.matchAt(text, itemStart) != null) break

                val afterSep = tailSlice(text, itemStart, 64)
                // Case 1a: "; V. 31" or "; Vers 31" keeps activeChapter
                val vKw = explicitVerseKeywordRegex.find(afterSep)
                if (vKw != null && inVerseList) {
                    val parsed = parseVerseToken(text, itemStart, vKw, bookInfo, activeChapter)
                    if (parsed != null) {
                        out.add(RefMatchSpan(itemStart, parsed.endOffset, parsed.ref, text.substring(itemStart, parsed.endOffset)))
                        cursor = parsed.endOffset
                        continue
                    }
                }

                // Case 1b: "; 4,14" / "; 4:14" / "; 4.14-16" (new chapter + verse)
                val cvMatch = bareChapterVerseHeadRegex.matchAt(text, itemStart)
                if (cvMatch != null) {
                    val c2 = cvMatch.groupValues[1].toIntOrNull()
                    val v2 = cvMatch.groupValues[2].toIntOrNull()
                    if (c2 != null && v2 != null && c2 in 1..bookInfo.maxChapter && v2 in 1..176) {
                        val parsed = parseBareChapterVerseTail(text, itemStart, cvMatch, bookInfo)
                        if (parsed != null) {
                            out.add(RefMatchSpan(itemStart, parsed.endOffset, parsed.ref, text.substring(itemStart, parsed.endOffset)))
                            activeChapter = parsed.ref.chapterEnd ?: parsed.ref.chapter ?: activeChapter
                            inVerseList = true
                            cursor = parsed.endOffset
                            continue
                        }
                    }
                }

                // Case 1c: After semicolon ONLY: chapter-only "; 12" (or verse-only in 1-chapter book "; 25")
                if (semiMatch != null) {
                    val cOnly = bareChapterOnlyRegex.find(afterSep)
                    if (cOnly != null) {
                        val n = cOnly.groupValues[1].toIntOrNull()
                        val tailAfterNum = tailSlice(text, itemStart + cOnly.range.last + 1, 32)
                        if (n != null && !ordinalProseWordRegex.containsMatchIn(tailAfterNum) &&
                            !unitSuffixRegex.containsMatchIn(tailAfterNum) &&
                            !chapterUnitBlacklist.containsMatchIn(tailAfterNum)
                        ) {
                            if (bookInfo.maxChapter == 1 && n in 1..176 && inVerseList) {
                                val parsed = parseVerseToken(text, itemStart, cOnly, bookInfo, 1)
                                if (parsed != null) {
                                    out.add(RefMatchSpan(itemStart, parsed.endOffset, parsed.ref, text.substring(itemStart, parsed.endOffset)))
                                    cursor = parsed.endOffset
                                    continue
                                }
                            } else if (n in 1..bookInfo.maxChapter) {
                                var endOff = itemStart + cOnly.range.last + 1
                                var cEnd: Int? = null
                                val cRange = simpleRangeEndRegex.find(tailSlice(text, endOff, 24))
                                if (cRange != null) {
                                    val c2 = cRange.groupValues[1].toIntOrNull()
                                    if (c2 != null && c2 in (n + 1)..bookInfo.maxChapter) {
                                        cEnd = c2
                                        endOff += cRange.range.last + 1
                                    }
                                } else {
                                    ffSuffixRegex.find(tailSlice(text, endOff, 16))?.let { ff ->
                                        val delta = if (ff.groupValues[1].startsWith("ff", true)) 3 else 1
                                        cEnd = (n + delta).coerceAtMost(bookInfo.maxChapter)
                                        endOff += ff.range.last + 1
                                    }
                                }
                                val ref = BibleRef(
                                    book = bookInfo.name,
                                    chapter = n,
                                    chapterEnd = cEnd,
                                    raw = text.substring(itemStart, endOff)
                                )
                                out.add(RefMatchSpan(itemStart, endOff, ref, text.substring(itemStart, endOff)))
                                activeChapter = n
                                inVerseList = false
                                cursor = endOff
                                continue
                            }
                        }
                    }
                }
                break
            }

            // 2. Check same-chapter verse list item (".18", ", 28", ". 38f.")
            if (inVerseList) {
                val listMatch = sameChapListItemRegex.find(rest)
                if (listMatch != null) {
                    val vStr = listMatch.groupValues[2]
                    val numStartInRest = listMatch.groups[2]!!.range.first
                    val itemStart = cursor + numStartInRest
                    // Stop if a new book reference starts here (e.g. ", 1.Kor 13")
                    if (bookChapterHeadRegex.matchAt(text, itemStart) != null) break

                    val sep = listMatch.groupValues[1]
                    val afterNum = tailSlice(text, cursor + listMatch.range.last + 1, 16)
                    // Guard against years like .2024 or dates .10.2024
                    if (sep == "." && yearAfterDotRegex.containsMatchIn(afterNum)) break

                    // If comma-separated and followed immediately by chapter-verse separator (handled above, or out-of-range), stop
                    val vNum = vStr.toIntOrNull() ?: break
                    if (vNum !in 1..176) break

                    val fakeMatch = bareChapterOnlyRegex.find(tailSlice(text, itemStart, 16)) ?: break
                    val parsed = parseVerseToken(text, itemStart, fakeMatch, bookInfo, activeChapter)
                    if (parsed != null) {
                        out.add(RefMatchSpan(itemStart, parsed.endOffset, parsed.ref, text.substring(itemStart, parsed.endOffset)))
                        cursor = parsed.endOffset
                        continue
                    }
                }
            }

            break
        }
        return out
    }

    private fun parseVerseToken(
        text: String,
        itemStart: Int,
        numMatch: MatchResult,
        bookInfo: BibleBookInfo,
        chapter: Int
    ): TailParseResult? {
        val vStart = numMatch.groupValues[1].toIntOrNull() ?: return null
        if (vStart !in 1..176) return null
        var cursor = itemStart + numMatch.range.last + 1
        subVerseSuffixRegex.find(tailSlice(text, cursor, 8))?.let { cursor += it.range.last + 1 }
        if (unitSuffixRegex.containsMatchIn(tailSlice(text, cursor, 32))) return null

        var vEnd: Int? = null
        val afterText = tailSlice(text, cursor, 32)
        val rangeMatch = simpleRangeEndRegex.find(afterText)
        if (rangeMatch != null) {
            val v2 = rangeMatch.groupValues[1].toIntOrNull()
            if (v2 != null && v2 in vStart..176) {
                val afterSimple = tailSlice(text, cursor + rangeMatch.range.last + 1, 32)
                if (!unitSuffixRegex.containsMatchIn(afterSimple)) {
                    vEnd = v2
                    cursor += rangeMatch.range.last + 1
                    subVerseSuffixRegex.find(tailSlice(text, cursor, 8))?.let { cursor += it.range.last + 1 }
                    ffSuffixRegex.find(tailSlice(text, cursor, 16))?.let { ff ->
                        vEnd = if (ff.groupValues[1].startsWith("ff", true)) (v2 + 3).coerceAtMost(176) else (v2 + 1).coerceAtMost(176)
                        cursor += ff.range.last + 1
                    }
                }
            }
        } else {
            subVerseRangeOnlyRegex.find(afterText)?.let { cursor += it.range.last + 1 }
            ffSuffixRegex.find(tailSlice(text, cursor, 16))?.let { ff ->
                vEnd = if (ff.groupValues[1].startsWith("ff", true)) (vStart + 3).coerceAtMost(176) else (vStart + 1).coerceAtMost(176)
                cursor += ff.range.last + 1
            }
        }

        val ref = BibleRef(
            book = bookInfo.name,
            chapter = chapter,
            verseStart = vStart,
            verseEnd = vEnd,
            raw = text.substring(itemStart, cursor)
        )
        return TailParseResult(ref, cursor)
    }

    private fun parseBareChapterVerseTail(
        text: String,
        matchStart: Int,
        cvMatch: MatchResult,
        bookInfo: BibleBookInfo
    ): TailParseResult? {
        val chap = cvMatch.groupValues[1].toIntOrNull() ?: return null
        val vStart = cvMatch.groupValues[2].toIntOrNull() ?: return null
        if (chap !in 1..bookInfo.maxChapter || vStart !in 1..176) return null

        var cursor = cvMatch.range.last + 1
        // Reject DD.MM.YYYY dates
        if (yearAfterDotRegex.containsMatchIn(tailSlice(text, cursor, 16))) return null

        subVerseSuffixRegex.find(tailSlice(text, cursor, 8))?.let { cursor += it.range.last + 1 }
        if (unitSuffixRegex.containsMatchIn(tailSlice(text, cursor, 32))) return null

        var chapterEnd: Int? = null
        var verseEnd: Int? = null
        val afterText = tailSlice(text, cursor, 48)

        val crossMatch = crossChapterRangeRegex.find(afterText)
        if (crossMatch != null) {
            val c2 = crossMatch.groupValues[1].toIntOrNull()
            val v2 = crossMatch.groupValues[2].toIntOrNull()
            if (c2 != null && v2 != null && c2 in chap..bookInfo.maxChapter && v2 in 1..176) {
                chapterEnd = c2
                verseEnd = v2
                cursor += crossMatch.range.last + 1
                subVerseSuffixRegex.find(tailSlice(text, cursor, 8))?.let { cursor += it.range.last + 1 }
                ffSuffixRegex.find(tailSlice(text, cursor, 16))?.let { ff ->
                    verseEnd = if (ff.groupValues[1].startsWith("ff", true)) (v2 + 3).coerceAtMost(176) else (v2 + 1).coerceAtMost(176)
                    cursor += ff.range.last + 1
                }
            }
        } else {
            val simpleMatch = simpleRangeEndRegex.find(afterText)
            if (simpleMatch != null) {
                val v2 = simpleMatch.groupValues[1].toIntOrNull()
                if (v2 != null && v2 in vStart..176) {
                    val afterSimple = tailSlice(text, cursor + simpleMatch.range.last + 1, 32)
                    if (!unitSuffixRegex.containsMatchIn(afterSimple)) {
                        verseEnd = v2
                        cursor += simpleMatch.range.last + 1
                        subVerseSuffixRegex.find(tailSlice(text, cursor, 8))?.let { cursor += it.range.last + 1 }
                        ffSuffixRegex.find(tailSlice(text, cursor, 16))?.let { ff ->
                            verseEnd = if (ff.groupValues[1].startsWith("ff", true)) (v2 + 3).coerceAtMost(176) else (v2 + 1).coerceAtMost(176)
                            cursor += ff.range.last + 1
                        }
                    }
                }
            } else {
                subVerseRangeOnlyRegex.find(afterText)?.let { cursor += it.range.last + 1 }
                ffSuffixRegex.find(tailSlice(text, cursor, 16))?.let { ff ->
                    verseEnd = if (ff.groupValues[1].startsWith("ff", true)) (vStart + 3).coerceAtMost(176) else (vStart + 1).coerceAtMost(176)
                    cursor += ff.range.last + 1
                }
            }
        }

        val ref = BibleRef(
            book = bookInfo.name,
            chapter = chap,
            verseStart = vStart,
            verseEnd = verseEnd,
            chapterEnd = chapterEnd,
            raw = text.substring(matchStart, cursor)
        )
        return TailParseResult(ref, cursor)
    }

    fun findRefSpans(text: String, scopeBook: String? = null): List<RefMatchSpan> {
        if (text.isBlank()) return emptyList()
        var hasDigit = false
        for (i in 0 until text.length) {
            val ch = text[i]
            if (ch in '0'..'9') {
                hasDigit = true
                break
            }
        }
        if (!hasDigit) return emptyList()
        val found = mutableListOf<RefMatchSpan>()
        val occupied = BooleanArray(text.length)

        // 1. Full book + chapter/verse references + inline list/semicolon continuations
        var scanPos = 0
        while (scanPos < text.length) {
            val m = bookChapterHeadRegex.find(text, scanPos) ?: break
            if (m.range.first < scanPos) {
                scanPos++
                continue
            }
            val head = parseHeadMatch(text, m)
            if (head == null) {
                scanPos = m.range.first + 1
                continue
            }
            val bookInfo = BOOK_BY_NAME[head.ref.book]
            val start = m.range.first
            val end = head.endOffset
            if (start >= 0 && end <= text.length) {
                found.add(RefMatchSpan(start, end, head.ref, text.substring(start, end)))
                for (i in start until end) occupied[i] = true

                var maxEnd = end
                if (bookInfo != null) {
                    val continuations = parseContinuations(
                        text = text,
                        startCursor = end,
                        bookInfo = bookInfo,
                        initialChapter = head.ref.chapterEnd ?: head.ref.chapter ?: 1,
                        initialHasVerse = head.ref.verseStart != null
                    )
                    for (c in continuations) {
                        if (c.start >= maxEnd && c.end <= text.length) {
                            found.add(c)
                            for (i in c.start until c.end) occupied[i] = true
                            maxEnd = c.end
                        }
                    }
                }
                scanPos = maxEnd
            } else {
                scanPos = m.range.last + 1
            }
        }

        // 2. Contextual bare references like "14,34", "14:34", "14.34" within 400 chars of a book mention or scopeBook
        val resolvedScopeBook = scopeBook?.let { resolveBookName(it) ?: it }
        var barePos = 0
        while (barePos < text.length) {
            val m = bareChapterVerseHeadRegex.find(text, barePos) ?: break
            val start = m.range.first
            if ((start until (m.range.last + 1).coerceAtMost(text.length)).any { occupied[it] }) {
                barePos = m.range.last + 1
                continue
            }

            var activeBook: String? = null
            for (idx in found.lastIndex downTo 0) {
                val cand = found[idx]
                if (cand.end <= start) {
                    if (start - cand.end <= 400) {
                        activeBook = cand.ref.book
                    }
                    break
                }
            }
            if (activeBook == null) activeBook = resolvedScopeBook
            val bookInfo = activeBook?.let { BOOK_BY_NAME[it] }
            if (bookInfo == null) {
                barePos = m.range.last + 1
                continue
            }

            val parsed = parseBareChapterVerseTail(text, start, m, bookInfo)
            if (parsed == null) {
                barePos = m.range.last + 1
                continue
            }

            val end = parsed.endOffset
            if (start >= 0 && end <= text.length && !(start until end).any { occupied[it] }) {
                found.add(RefMatchSpan(start, end, parsed.ref, text.substring(start, end)))
                for (i in start until end) occupied[i] = true

                var maxEnd = end
                val continuations = parseContinuations(
                    text = text,
                    startCursor = end,
                    bookInfo = bookInfo,
                    initialChapter = parsed.ref.chapterEnd ?: parsed.ref.chapter ?: 1,
                    initialHasVerse = true
                )
                for (c in continuations) {
                    if (c.start >= maxEnd && c.end <= text.length && !(c.start until c.end).any { occupied[it] }) {
                        found.add(c)
                        for (i in c.start until c.end) occupied[i] = true
                        maxEnd = c.end
                    }
                }
                barePos = maxEnd
            } else {
                barePos = m.range.last + 1
            }
        }

        return found.sortedBy { it.start }
    }

    fun extractBibleRefs(text: String, scopeBook: String? = null): List<BibleRef> {
        val seen = LinkedHashMap<String, BibleRef>()
        for (span in findRefSpans(text, scopeBook)) {
            seen.putIfAbsent(span.ref.key, span.ref)
        }
        return seen.values.sortedWith(::compareRefs)
    }

    fun compareRefs(a: BibleRef, b: BibleRef): Int {
        val bookA = resolveBookName(a.book) ?: a.book
        val bookB = resolveBookName(b.book) ?: b.book
        val ba = BOOK_ORDER[bookA] ?: 999
        val bb = BOOK_ORDER[bookB] ?: 999
        if (ba != bb) return ba - bb
        val ca = a.chapter ?: 0
        val cb = b.chapter ?: 0
        if (ca != cb) return ca - cb
        val va = a.verseStart ?: 0
        val vb = b.verseStart ?: 0
        if (va != vb) return va - vb
        val cea = a.chapterEnd ?: ca
        val ceb = b.chapterEnd ?: cb
        if (cea != ceb) return cea - ceb
        return (a.verseEnd ?: va) - (b.verseEnd ?: vb)
    }

    fun getEntryScope(entry: JournalEntry): BibleRef? {
        if (entry.domain != DomainType.BIBELNOTIZ && entry.domain != DomainType.GESICHT && entry.domain != DomainType.EINDRUCK) return null
        if (entry.bibleRef != null) {
            val resolved = resolveBookName(entry.bibleRef.book) ?: entry.bibleRef.book
            return if (resolved == entry.bibleRef.book) entry.bibleRef else entry.bibleRef.copy(book = resolved)
        }
        if (entry.primaryText.isNotBlank()) {
            parseSingleRef(entry.primaryText)?.let { return it }
        }
        return null
    }

    private val entryRefsCache = java.util.concurrent.ConcurrentHashMap<String, List<BibleRef>>()
    private val entryRefsCacheOrder = java.util.concurrent.ConcurrentLinkedQueue<String>()
    private val entryRefsById = java.util.concurrent.ConcurrentHashMap<String, Triple<String, Int, List<BibleRef>>>()
    private val inFlightEntryLocks = java.util.concurrent.ConcurrentHashMap<String, Any>()

    private fun entryCacheKey(entry: JournalEntry): String {
        val includePrimaryRef = entry.domain == DomainType.BIBELNOTIZ ||
            entry.domain == DomainType.GESICHT ||
            entry.domain == DomainType.EINDRUCK
        return "${entry.id}|${entry.domain.id}|${entry.updated}|${entry.effectiveContentLength}|${if (includePrimaryRef) entry.primaryText else ""}|${if (includePrimaryRef) entry.bibleRef?.key ?: "" else ""}"
    }

    fun seedPersistedEntryRefs(
        entryId: String,
        updatedStamp: String,
        contentLength: Int,
        refs: List<BibleRef>
    ) {
        entryRefsById[entryId] = Triple(updatedStamp, contentLength, refs)
    }

    fun clearPersistedEntryRefs(entryId: String? = null) {
        if (entryId == null) {
            entryRefsById.clear()
            entryRefsCache.clear()
            entryRefsCacheOrder.clear()
        } else {
            entryRefsById.remove(entryId)
        }
    }

    fun encodeRefsJson(refs: List<BibleRef>): String {
        val arr = org.json.JSONArray()
        for (r in refs) {
            arr.put(
                org.json.JSONObject().apply {
                    put("b", r.book)
                    if (r.chapter != null) put("c", r.chapter)
                    if (r.verseStart != null) put("vs", r.verseStart)
                    if (r.verseEnd != null) put("ve", r.verseEnd)
                    if (r.chapterEnd != null) put("ce", r.chapterEnd)
                }
            )
        }
        return arr.toString()
    }

    fun decodeRefsJson(raw: String): List<BibleRef> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            val list = ArrayList<BibleRef>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val book = o.optString("b", "").trim()
                if (book.isEmpty()) continue
                list.add(
                    BibleRef(
                        book = book,
                        chapter = if (o.has("c")) o.optInt("c") else null,
                        verseStart = if (o.has("vs")) o.optInt("vs") else null,
                        verseEnd = if (o.has("ve")) o.optInt("ve") else null,
                        chapterEnd = if (o.has("ce")) o.optInt("ce") else null
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    fun getEntryAllRefs(entry: JournalEntry): List<BibleRef> {
        val cacheKey = entryCacheKey(entry)
        entryRefsCache[cacheKey]?.let { return it }

        // Fast O(1) lookup from SQLite-backed persisted index (avoids parsing 1-MB blobs!)
        entryRefsById[entry.id]?.let { (savedUpdated, savedLen, savedRefs) ->
            if (savedUpdated == entry.updated && savedLen == entry.effectiveContentLength) {
                cacheEntryRefs(cacheKey, savedRefs)
                return savedRefs
            }
        }

        // Deduplicate concurrent parses of the same large entry across threads
        val lock = inFlightEntryLocks.computeIfAbsent(cacheKey) { Any() }
        return try {
            synchronized(lock) {
                entryRefsCache[cacheKey]?.let { return it }

                val includePrimaryRef = entry.domain == DomainType.BIBELNOTIZ ||
                    entry.domain == DomainType.GESICHT ||
                    entry.domain == DomainType.EINDRUCK
                val scope = getEntryScope(entry)
                val combined = buildString(
                    entry.title.length + entry.content.length + 64
                ) {
                    if (entry.title.isNotBlank()) append(entry.title).append('\n')
                    if (includePrimaryRef && entry.primaryText.isNotBlank()) {
                        append(entry.primaryText).append('\n')
                    }
                    append(entry.content)
                }
                val refs = LinkedHashMap<String, BibleRef>()
                if (scope != null) {
                    refs[scope.key] = scope
                }
                for (ref in extractBibleRefs(combined, scope?.book)) {
                    refs.putIfAbsent(ref.key, ref)
                }
                val sorted = refs.values.sortedWith(::compareRefs)
                // Only cache in full entryRefsCache if content was not truncated/deferred
                if (!entry.isContentDeferred) {
                    cacheEntryRefs(cacheKey, sorted)
                }
                sorted
            }
        } finally {
            inFlightEntryLocks.remove(cacheKey, lock)
        }
    }

    private fun cacheEntryRefs(cacheKey: String, sorted: List<BibleRef>) {
        if (entryRefsCache.putIfAbsent(cacheKey, sorted) == null) {
            entryRefsCacheOrder.offer(cacheKey)
            while (entryRefsCache.size > 4096) {
                val oldest = entryRefsCacheOrder.poll() ?: break
                entryRefsCache.remove(oldest)
            }
        }
    }

    fun matchesBook(entry: JournalEntry, bookName: String): Boolean {
        val canonical = resolveBookName(bookName) ?: bookName
        return getEntryAllRefs(entry).any { it.book == canonical }
    }

    fun matchesChapter(entry: JournalEntry, bookName: String, chapter: Int): Boolean {
        val canonical = resolveBookName(bookName) ?: bookName
        return getEntryAllRefs(entry).any {
            it.book == canonical && (
                it.chapter == chapter ||
                    (it.chapter != null && it.chapterEnd != null && chapter in it.chapter..it.chapterEnd)
                )
        }
    }

    fun matchesVerse(entry: JournalEntry, bookName: String, chapter: Int, verse: Int): Boolean {
        val canonical = resolveBookName(bookName) ?: bookName
        return getEntryAllRefs(entry).any { r ->
            if (r.book != canonical) return@any false
            if (r.chapter != chapter) return@any false
            val vs = r.verseStart ?: return@any false
            val ve = r.verseEnd ?: vs
            verse in vs..ve
        }
    }

    data class BibleRefOccurrence(
        val charOffset: Int,
        val endOffset: Int,
        val matchedRaw: String,
        val snippet: String,
        val approximateProgress: Float
    )

    /**
     * Finds every occurrence of [bookName] (optionally narrowed to [chapter] and/or [verse])
     * inside [entry.content], returning character offset, a clean surrounding text snippet
     * suitable for exact block & chapter matching in ReaderScreen, and approximate progress (0..1).
     */
    fun findRefOccurrences(
        entry: JournalEntry,
        bookName: String,
        chapter: Int? = null,
        verse: Int? = null
    ): List<BibleRefOccurrence> {
        val content = entry.content
        if (content.isBlank()) return emptyList()
        val canonical = resolveBookName(bookName) ?: bookName
        val scope = getEntryScope(entry)
        val spans = findRefSpans(content, scopeBook = scope?.book)
        if (spans.isEmpty()) return emptyList()

        val matchedSpans = spans.filter { span ->
            val r = span.ref
            if (r.book != canonical) return@filter false
            if (chapter != null) {
                val cStart = r.chapter ?: return@filter false
                val cEnd = r.chapterEnd ?: cStart
                if (chapter !in cStart..cEnd) return@filter false
            }
            if (verse != null) {
                if (r.chapter != chapter) return@filter false
                val vs = r.verseStart ?: return@filter false
                val ve = r.verseEnd ?: vs
                if (verse !in vs..ve) return@filter false
            }
            true
        }
        if (matchedSpans.isEmpty()) return emptyList()

        val totalLen = content.length.coerceAtLeast(1).toFloat()
        return matchedSpans.map { span ->
            val snippet = buildOccurrenceSnippet(content, span.start, span.end)
            BibleRefOccurrence(
                charOffset = span.start,
                endOffset = span.end,
                matchedRaw = span.displayText.trim(),
                snippet = snippet,
                approximateProgress = (span.start.toFloat() / totalLen).coerceIn(0f, 1f)
            )
        }
    }

    fun findFirstRefOccurrence(
        entry: JournalEntry,
        bookName: String,
        chapter: Int? = null,
        verse: Int? = null
    ): BibleRefOccurrence? = findRefOccurrences(entry, bookName, chapter, verse).firstOrNull()

    private fun buildOccurrenceSnippet(content: String, start: Int, end: Int): String {
        val safeStart = start.coerceIn(0, content.length)
        val safeEnd = end.coerceIn(safeStart, content.length)

        // Stay inside the same line/paragraph so block matching never crosses block boundaries
        val lineStart = content.lastIndexOf('\n', (safeStart - 1).coerceAtLeast(0))
            .let { if (it < 0) 0 else it + 1 }
        val lineEnd = content.indexOf('\n', safeEnd).let { if (it < 0) content.length else it }

        var winStart = (safeStart - 28).coerceAtLeast(lineStart)
        var winEnd = (safeEnd + 46).coerceAtMost(lineEnd)

        // Snap gently to word boundaries so we don't slice mid-word
        if (winStart > lineStart) {
            val nextSpace = content.indexOf(' ', winStart)
            if (nextSpace in winStart until safeStart) {
                winStart = nextSpace + 1
            }
        }
        if (winEnd < lineEnd) {
            val prevSpace = content.lastIndexOf(' ', winEnd)
            if (prevSpace in safeEnd..winEnd) {
                winEnd = prevSpace
            }
        }

        val rawSlice = content.substring(winStart, winEnd)
        val strippedInline = MarkdownParser.stripInlineFormatting(rawSlice)
        val cleaned = (if (startsWithNumberedBook(strippedInline)) {
            strippedInline
        } else {
            strippedInline.replace(Regex("""^\s*(?:#{1,6}|[-*+•>]|\d+[.)])\s+"""), "")
        })
            .replace(Regex("""\s+"""), " ")
            .trim()

        return if (cleaned.length >= 4) {
            cleaned
        } else {
            MarkdownParser.stripInlineFormatting(content.substring(safeStart, safeEnd))
                .replace(Regex("""\s+"""), " ")
                .trim()
        }
    }

    fun isChapterScoped(entry: JournalEntry, bookName: String, chapter: Int): Boolean {
        val canonical = resolveBookName(bookName) ?: bookName
        val scope = getEntryScope(entry) ?: return false
        return scope.book == canonical && scope.chapter == chapter &&
            (entry.noteType == NoteScopeType.CHAPTER || scope.verseStart == null)
    }

    fun isBookScoped(entry: JournalEntry, bookName: String): Boolean {
        val canonical = resolveBookName(bookName) ?: bookName
        val scope = getEntryScope(entry) ?: return false
        return scope.book == canonical &&
            (entry.noteType == NoteScopeType.BOOK || scope.chapter == null)
    }

    fun isVisionOrDream(entry: JournalEntry): Boolean =
        entry.domain == DomainType.TRAUM || entry.domain == DomainType.GESICHT || entry.domain == DomainType.EINDRUCK
}
