package com.example.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import com.example.domain.BibleParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

data class SqliteBibleModule(
    val fileName: String,
    val abbreviation: String,
    val displayName: String,
    val fileSizeBytes: Long,
    val lastModified: Long,
    val hasStrongs: Boolean = false
) {
    val shortBadge: String
        get() = BibleLibraryManager.normalizeShortName(
            abbreviation.ifBlank { displayName },
            fallbackStem = fileName.substringBeforeLast('.')
        )
}

data class BibleSearchHit(
    val bookName: String,
    val shortBookName: String,
    val chapter: Int,
    val verse: Int,
    val text: String
)

data class BibleComparisonItem(
    val module: SqliteBibleModule,
    val verses: List<BibleVerseLine>
)

data class BibleSectionSelection(
    val refLabel: String,
    val bookName: String,
    val myBibleNumber: Int,
    val testament: String,
    val chapter: Int,
    val startVerse: Int,
    val endVerse: Int,
    val verses: List<BibleVerseLine>
) {
    fun formatText(showVerseNumbers: Boolean): String {
        if (verses.isEmpty()) return ""
        return if (verses.size == 1 && startVerse == endVerse) {
            val v = verses.first()
            if (showVerseNumbers && v.verse > 0) "${v.verse} ${v.text}" else v.text
        } else {
            verses.joinToString(" ") { v ->
                if (showVerseNumbers) "${v.verse} ${v.text}" else v.text
            }
        }
    }
}

/**
 * Direct SQLite3 (MyBible format) Bible library backed by `filesDir/Bibel/`.
 * Supports multiple `.sqlite3` / `.sqlite` / `.db` translations simultaneously with
 * zero pre-bundled Bible text, instant chapter queries, full-text search, and
 * seamless mirroring with the user's `Bibel/` sync subfolder.
 */
class BibleLibraryManager(private val context: Context) {

    val bibleDir: File = File(context.filesDir, FOLDER_NAME).apply { mkdirs() }

    private val _modules = MutableStateFlow<List<SqliteBibleModule>>(emptyList())
    val modulesFlow: StateFlow<List<SqliteBibleModule>> = _modules.asStateFlow()

    private data class OpenDbHandle(
        val stamp: String,
        val db: SQLiteDatabase
    )

    private val dbLock = Any()
    private val rwLock = ReentrantReadWriteLock()
    private val openDbs = LinkedHashMap<String, OpenDbHandle>()
    private val chapterCache = LruCache<String, List<BibleVerseLine>>(200)
    private val verseCountCache = HashMap<String, Int>()
    private val bookNumbersCache = HashMap<String, Set<Int>>()

    init {
        refreshSync()
    }

    fun refreshSync(): List<SqliteBibleModule> {
        bibleDir.mkdirs()
        val files = bibleDir.listFiles()
            ?.filter { it.isFile && isSupportedBibleFileName(it.name) && it.length() > 0L }
            ?.sortedBy { it.name.lowercase(Locale.ROOT) }
            .orEmpty()

        val activeNames = files.map { it.name }.toHashSet()
        rwLock.write {
            synchronized(dbLock) {
                val staleKeys = openDbs.keys.filter { it !in activeNames }
                for (k in staleKeys) {
                    runCatching { openDbs.remove(k)?.db?.close() }
                    verseCountCache.remove(k)
                    bookNumbersCache.remove(k)
                }
            }
        }

        val discovered = files.mapNotNull { file -> inspectModule(file) }
            .sortedWith(compareBy<SqliteBibleModule> { it.abbreviation.lowercase(Locale.ROOT) }.thenBy { it.fileName.lowercase(Locale.ROOT) })

        _modules.value = discovered
        return discovered
    }

    suspend fun refresh(): List<SqliteBibleModule> = withContext(Dispatchers.IO) {
        chapterCache.evictAll()
        refreshSync()
    }

    fun listLocalFiles(): List<File> {
        bibleDir.mkdirs()
        return bibleDir.listFiles()
            ?.filter { it.isFile && isSupportedBibleFileName(it.name) && it.length() > 0L }
            ?.sortedBy { it.name.lowercase(Locale.ROOT) }
            .orEmpty()
    }

    fun resolveLocalFile(fileName: String): File {
        val safe = sanitizeFileName(fileName)
        return File(bibleDir, safe)
    }

    fun resolveActiveModule(preferredKey: String?): SqliteBibleModule? {
        val list = _modules.value.ifEmpty { refreshSync() }
        if (list.isEmpty()) return null
        val pref = preferredKey?.trim().orEmpty()
        if (pref.isNotEmpty()) {
            list.firstOrNull { it.fileName.equals(pref, ignoreCase = true) }?.let { return it }
            list.firstOrNull { it.abbreviation.equals(pref, ignoreCase = true) }?.let { return it }
            list.firstOrNull { it.displayName.equals(pref, ignoreCase = true) }?.let { return it }
        }
        return list.first()
    }

    fun invalidateModule(fileName: String) {
        rwLock.write {
            synchronized(dbLock) {
                runCatching { openDbs.remove(fileName)?.db?.close() }
                verseCountCache.remove(fileName)
                bookNumbersCache.remove(fileName)
            }
        }
        chapterCache.evictAll()
    }

    suspend fun importSqliteFile(uri: Uri): SqliteBibleModule = withContext(Dispatchers.IO) {
        bibleDir.mkdirs()
        val rawName = queryDisplayName(uri) ?: "Bibel_${System.currentTimeMillis()}.sqlite3"
        val finalName = normalizeImportedFileName(rawName)
        val tempFile = File(bibleDir, ".importing_${System.nanoTime()}.tmp")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: error("Konnte SQLite3-Datei nicht öffnen")

            val validated = inspectModule(tempFile, overrideFileName = finalName)
                ?: error("Die Datei enthält keine gültige MyBible-Tabelle „verses“.")

            val targetFile = File(bibleDir, finalName)
            invalidateModule(finalName)
            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            refreshSync()
            _modules.value.firstOrNull { it.fileName.equals(finalName, ignoreCase = true) }
                ?: validated.copy(
                    fileName = finalName,
                    fileSizeBytes = targetFile.length(),
                    lastModified = targetFile.lastModified()
                )
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    suspend fun deleteModule(fileName: String): Boolean = withContext(Dispatchers.IO) {
        val safe = sanitizeFileName(fileName)
        invalidateModule(safe)
        val file = File(bibleDir, safe)
        val deleted = if (file.exists()) file.delete() else false
        File(bibleDir, "$safe-wal").delete()
        File(bibleDir, "$safe-shm").delete()
        File(bibleDir, "$safe-journal").delete()
        refreshSync()
        deleted
    }

    suspend fun getChapterVerses(
        moduleFileName: String?,
        bookName: String,
        chapter: Int
    ): List<BibleVerseLine> = withContext(Dispatchers.IO) {
        val module = resolveActiveModule(moduleFileName) ?: return@withContext emptyList()
        val canonical = BibleParser.resolveBookName(bookName) ?: bookName
        val bookNum = BibleParser.BOOK_BY_NAME[canonical]?.myBibleNumber ?: return@withContext emptyList()
        getChapterVersesByBookNumber(module.fileName, bookNum, chapter)
    }

    suspend fun lookupRef(
        moduleFileName: String?,
        ref: BibleRef
    ): List<BibleVerseLine> = withContext(Dispatchers.IO) {
        val module = resolveActiveModule(moduleFileName) ?: return@withContext emptyList()
        val canonical = BibleParser.resolveBookName(ref.book) ?: ref.book
        val bookNum = BibleParser.BOOK_BY_NAME[canonical]?.myBibleNumber ?: return@withContext emptyList()
        val startChapter = ref.chapter ?: return@withContext emptyList()
        val endChapter = (ref.chapterEnd ?: startChapter).coerceAtLeast(startChapter)
        val vStart = ref.verseStart
        val vEnd = ref.verseEnd ?: vStart

        if (startChapter == endChapter) {
            val chapterLines = getChapterVersesByBookNumber(module.fileName, bookNum, startChapter)
            if (vStart == null) return@withContext chapterLines
            val filtered = chapterLines.filter { it.verse in vStart..(vEnd ?: vStart) }
            return@withContext filtered.ifEmpty { chapterLines }
        }

        val collected = mutableListOf<BibleVerseLine>()
        for (ch in startChapter..endChapter) {
            val lines = getChapterVersesByBookNumber(module.fileName, bookNum, ch)
            for (line in lines) {
                val keep = when {
                    vStart == null -> true
                    ch == startChapter -> line.verse >= vStart
                    ch == endChapter -> line.verse <= (vEnd ?: Int.MAX_VALUE)
                    else -> true
                }
                if (keep) collected.add(line)
            }
        }
        collected
    }

    suspend fun compareRefAcrossModules(
        ref: BibleRef,
        excludeFileName: String? = null
    ): List<BibleComparisonItem> = withContext(Dispatchers.IO) {
        val list = _modules.value.ifEmpty { refreshSync() }
        val targets = if (excludeFileName.isNullOrBlank()) {
            list
        } else {
            list.filterNot { it.fileName.equals(excludeFileName, ignoreCase = true) }
        }
        targets.mapNotNull { mod ->
            val verses = lookupRef(mod.fileName, ref)
            if (verses.isEmpty()) null else BibleComparisonItem(mod, verses)
        }
    }

    suspend fun searchVerses(
        moduleFileName: String?,
        query: String,
        limit: Int = Int.MAX_VALUE
    ): List<BibleSearchHit> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        val parsed = com.example.domain.AdvancedSearchMatcher.parse(trimmed)
        if (!parsed.hasPositiveTerms) return@withContext emptyList()
        val module = resolveActiveModule(moduleFileName) ?: return@withContext emptyList()

        val sqlFilter = parsed.sqlWhereForColumn("text") ?: return@withContext emptyList()
        val whereClause = sqlFilter.first
        val args = sqlFilter.second
        val safeMax = limit.coerceAtLeast(1)
        val scoredResults = mutableListOf<Pair<Int, BibleSearchHit>>()

        rwLock.read {
            val db = getOrOpenDb(module.fileName) ?: return@read
            runCatching {
                db.rawQuery(
                    "SELECT book_number, chapter, verse, text FROM verses WHERE $whereClause ORDER BY book_number, chapter, verse",
                    args
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val bookNum = cursor.getInt(0)
                        val ch = cursor.getInt(1)
                        val vs = cursor.getInt(2)
                        val raw = cursor.getString(3) ?: continue
                        val clean = cleanMyBibleText(raw)
                        if (clean.isEmpty()) continue
                        if (!parsed.matches(clean)) continue
                        val info = BibleParser.BOOK_BY_MYBIBLE_NUMBER[bookNum] ?: continue
                        val score = parsed.relevanceScore(clean)
                        scoredResults.add(
                            score to BibleSearchHit(
                                bookName = info.name,
                                shortBookName = info.shortName,
                                chapter = ch,
                                verse = vs,
                                text = clean
                            )
                        )
                    }
                }
            }
        }
        scoredResults
            .sortedWith(
                compareByDescending<Pair<Int, BibleSearchHit>> { it.first }
                    .thenBy { BibleParser.BOOK_BY_NAME[it.second.bookName]?.myBibleNumber ?: Int.MAX_VALUE }
                    .thenBy { it.second.chapter }
                    .thenBy { it.second.verse }
            )
            .let { list -> if (safeMax < list.size) list.take(safeMax) else list }
            .map { it.second }
    }

    suspend fun countTotalVerses(moduleFileName: String?): Int = withContext(Dispatchers.IO) {
        val module = resolveActiveModule(moduleFileName) ?: return@withContext 0
        synchronized(dbLock) {
            verseCountCache[module.fileName]?.let { return@withContext it }
        }
        val count = rwLock.read {
            val db = getOrOpenDb(module.fileName) ?: return@read 0
            runCatching {
                db.rawQuery("SELECT COUNT(*) FROM verses", null).use { c ->
                    if (c.moveToFirst()) c.getInt(0) else 0
                }
            }.getOrDefault(0)
        }
        if (count > 0) {
            synchronized(dbLock) {
                verseCountCache[module.fileName] = count
            }
        }
        count
    }

    suspend fun getAvailableBookNumbers(moduleFileName: String?): Set<Int> = withContext(Dispatchers.IO) {
        val module = resolveActiveModule(moduleFileName) ?: return@withContext emptySet()
        synchronized(dbLock) {
            bookNumbersCache[module.fileName]?.let { return@withContext it }
        }
        val set = LinkedHashSet<Int>()
        rwLock.read {
            val db = getOrOpenDb(module.fileName) ?: return@read
            runCatching {
                db.rawQuery("SELECT DISTINCT book_number FROM verses", null).use { c ->
                    while (c.moveToNext()) set.add(c.getInt(0))
                }
            }
        }
        if (set.isNotEmpty()) {
            synchronized(dbLock) {
                bookNumbersCache[module.fileName] = set
            }
        }
        set
    }

    suspend fun getAvailableChapters(moduleFileName: String?, bookName: String): List<Int> =
        withContext(Dispatchers.IO) {
            val module = resolveActiveModule(moduleFileName) ?: return@withContext emptyList()
            val canonical = BibleParser.resolveBookName(bookName) ?: bookName
            val bookNum = BibleParser.BOOK_BY_NAME[canonical]?.myBibleNumber ?: return@withContext emptyList()
            val chapters = mutableListOf<Int>()
            rwLock.read {
                val db = getOrOpenDb(module.fileName) ?: return@read
                runCatching {
                    db.rawQuery(
                        "SELECT DISTINCT chapter FROM verses WHERE book_number = ? ORDER BY chapter",
                        arrayOf(bookNum.toString())
                    ).use { c ->
                        while (c.moveToNext()) chapters.add(c.getInt(0))
                    }
                }
            }
            chapters
        }

    suspend fun rollRandomVerse(
        moduleFileName: String?,
        prefs: BibleExplorerPrefs,
        excludeRefLabel: String? = null
    ): BibleExplorerVerse? = withContext(Dispatchers.IO) {
        val module = resolveActiveModule(moduleFileName) ?: return@withContext null
        val availableBookNums = getAvailableBookNumbers(module.fileName)
        if (availableBookNums.isEmpty()) return@withContext null

        val familiarBooks = setOf(
            "1. Mose", "Psalmen", "Sprüche", "Jesaja",
            "Matthäus", "Markus", "Lukas", "Johannes",
            "Apostelgeschichte", "Römer", "1. Korinther", "2. Korinther",
            "Galater", "Epheser", "Philipper", "Kolosser",
            "Hebräer", "Jakobus", "1. Petrus", "1. Johannes", "Offenbarung"
        )
        val singleBookName = if (prefs.bookScope == "single") {
            BibleParser.BOOK_BY_MYBIBLE_NUMBER[prefs.bookNumber]?.name
        } else null
        val effectiveTestament = when {
            prefs.bookScope == "at" -> "at"
            prefs.bookScope == "nt" -> "nt"
            prefs.bookScope == "single" -> "all"
            else -> prefs.testament
        }

        val eligibleBookNums = BibleParser.BOOKS.filter { info ->
            if (info.myBibleNumber !in availableBookNums) return@filter false
            if (singleBookName != null && info.name != singleBookName) return@filter false
            if (effectiveTestament != "all" && info.testament != effectiveTestament) return@filter false
            if (prefs.difficulty == "easy" && info.name !in familiarBooks) return@filter false
            true
        }.map { it.myBibleNumber }

        val pool = eligibleBookNums.ifEmpty { availableBookNums.toList() }
        if (pool.isEmpty()) return@withContext null

        val placeholders = pool.joinToString(",") { "?" }
        val args = pool.map { it.toString() }.toTypedArray()

        var fallback: BibleExplorerVerse? = null
        var exactHit: BibleExplorerVerse? = null
        rwLock.read {
            val db = getOrOpenDb(module.fileName) ?: return@read
            runCatching {
                db.rawQuery(
                    "SELECT book_number, chapter, verse, text FROM verses WHERE book_number IN ($placeholders) ORDER BY RANDOM() LIMIT 60",
                    args
                ).use { c ->
                    while (c.moveToNext()) {
                        val bookNum = c.getInt(0)
                        val ch = c.getInt(1)
                        val vs = c.getInt(2)
                        val raw = c.getString(3) ?: continue
                        val clean = cleanMyBibleText(raw)
                        if (clean.isEmpty()) continue
                        val len = clean.length
                        val matchesDifficulty = when (prefs.difficulty) {
                            "easy" -> len >= 35
                            "normal" -> len >= 20
                            else -> true
                        }
                        if (!matchesDifficulty) continue
                        val matchesLength = when (prefs.length) {
                            "short" -> len < 90
                            "medium" -> len in 90..200
                            "long" -> len > 200
                            else -> true
                        }
                        if (!matchesLength) continue
                        val info = BibleParser.BOOK_BY_MYBIBLE_NUMBER[bookNum] ?: continue
                        val refLabel = "${info.name} $ch,$vs"
                        val candidate = BibleExplorerVerse(
                            refLabel = refLabel,
                            bookName = info.name,
                            myBibleNumber = info.myBibleNumber,
                            testament = info.testament,
                            chapter = ch,
                            verse = vs,
                            text = clean
                        )
                        if (fallback == null) fallback = candidate
                        if (refLabel != excludeRefLabel) {
                            exactHit = candidate
                            break
                        }
                    }
                }
            }
        }
        exactHit ?: fallback
    }

    suspend fun loadSectionStartingAt(
        moduleFileName: String?,
        bookName: String,
        chapter: Int,
        startVerse: Int,
        maxVerses: Int
    ): BibleSectionSelection? = withContext(Dispatchers.IO) {
        val module = resolveActiveModule(moduleFileName) ?: return@withContext null
        val canonical = BibleParser.resolveBookName(bookName) ?: bookName
        val info = BibleParser.BOOK_BY_NAME[canonical] ?: return@withContext null
        val lines = getChapterVersesByBookNumber(module.fileName, info.myBibleNumber, chapter)
        if (lines.isEmpty()) return@withContext null
        val startIdx = lines.indexOfFirst { it.verse >= startVerse }.takeIf { it >= 0 } ?: 0
        val slice = buildSectionSlice(lines, startIdx, maxVerses.coerceIn(1, 6))
        if (slice.isEmpty()) return@withContext null
        val firstV = slice.first().verse
        val lastV = slice.last().verse
        val ref = if (firstV == lastV) "${info.name} $chapter,$firstV" else "${info.name} $chapter,$firstV–$lastV"
        BibleSectionSelection(
            refLabel = ref,
            bookName = info.name,
            myBibleNumber = info.myBibleNumber,
            testament = info.testament,
            chapter = chapter,
            startVerse = firstV,
            endVerse = lastV,
            verses = slice
        )
    }

    suspend fun pickDeterministicDailySection(
        moduleFileName: String?,
        todayKey: String,
        maxVerses: Int
    ): BibleSectionSelection? = withContext(Dispatchers.IO) {
        val module = resolveActiveModule(moduleFileName) ?: return@withContext null
        val availableBookNums = getAvailableBookNumbers(module.fileName)
        if (availableBookNums.isEmpty()) return@withContext null
        val eligibleBooks = BibleParser.BOOKS.filter { it.myBibleNumber in availableBookNums }
            .ifEmpty { return@withContext null }

        val seed = ("sanctuary_daily_v2|" + todayKey).fold(0L) { acc, ch -> acc * 131L + ch.code }
        val rng = kotlin.random.Random(seed)
        val pickedBook = eligibleBooks[rng.nextInt(eligibleBooks.size)]
        val chapters = getAvailableChapters(module.fileName, pickedBook.name)
        if (chapters.isEmpty()) return@withContext null
        val pickedChapter = chapters[rng.nextInt(chapters.size)]
        val lines = getChapterVersesByBookNumber(module.fileName, pickedBook.myBibleNumber, pickedChapter)
        if (lines.isEmpty()) return@withContext null

        val candidateIndices = lines.indices.filter { lines[it].text.length >= 25 }.ifEmpty { lines.indices.toList() }
        val startIdx = candidateIndices[rng.nextInt(candidateIndices.size)]
        val targetCount = if (maxVerses <= 1) 1 else maxVerses.coerceIn(2, 6)
        val slice = buildSectionSlice(lines, startIdx, targetCount)
        if (slice.isEmpty()) return@withContext null
        val firstV = slice.first().verse
        val lastV = slice.last().verse
        val ref = if (firstV == lastV) {
            "${pickedBook.name} $pickedChapter,$firstV"
        } else {
            "${pickedBook.name} $pickedChapter,$firstV–$lastV"
        }
        BibleSectionSelection(
            refLabel = ref,
            bookName = pickedBook.name,
            myBibleNumber = pickedBook.myBibleNumber,
            testament = pickedBook.testament,
            chapter = pickedChapter,
            startVerse = firstV,
            endVerse = lastV,
            verses = slice
        )
    }

    suspend fun rollRandomSection(
        moduleFileName: String?,
        prefs: BibleExplorerPrefs,
        maxVerses: Int,
        excludeRefLabel: String? = null
    ): BibleSectionSelection? = withContext(Dispatchers.IO) {
        val anchor = rollRandomVerse(
            moduleFileName = moduleFileName,
            prefs = prefs,
            excludeRefLabel = excludeRefLabel
        ) ?: return@withContext null
        if (maxVerses <= 1) {
            return@withContext BibleSectionSelection(
                refLabel = anchor.refLabel,
                bookName = anchor.bookName,
                myBibleNumber = anchor.myBibleNumber,
                testament = anchor.testament,
                chapter = anchor.chapter,
                startVerse = anchor.verse,
                endVerse = anchor.verse,
                verses = listOf(BibleVerseLine(anchor.chapter, anchor.verse, anchor.text))
            )
        }
        loadSectionStartingAt(
            moduleFileName = moduleFileName,
            bookName = anchor.bookName,
            chapter = anchor.chapter,
            startVerse = anchor.verse,
            maxVerses = maxVerses
        )
    }

    private fun buildSectionSlice(
        lines: List<BibleVerseLine>,
        startIdx: Int,
        maxVerses: Int
    ): List<BibleVerseLine> {
        if (lines.isEmpty() || startIdx !in lines.indices) return emptyList()
        if (maxVerses <= 1) return listOf(lines[startIdx])
        val slice = mutableListOf<BibleVerseLine>()
        var totalChars = 0
        val charSoftCap = maxVerses * 130
        var idx = startIdx
        while (idx < lines.size && slice.size < maxVerses) {
            val line = lines[idx]
            if (slice.isNotEmpty() && totalChars + line.text.length > charSoftCap) break
            slice.add(line)
            totalChars += line.text.length
            idx++
        }
        return slice.ifEmpty { listOf(lines[startIdx]) }
    }

    private fun getChapterVersesByBookNumber(
        fileName: String,
        bookNum: Int,
        chapter: Int
    ): List<BibleVerseLine> {
        val cacheKey = "$fileName|$bookNum|$chapter"
        chapterCache.get(cacheKey)?.let { return it }
        val lines = mutableListOf<BibleVerseLine>()
        var succeeded = false
        rwLock.read {
            val db = getOrOpenDb(fileName) ?: return@read
            val result = runCatching {
                db.rawQuery(
                    "SELECT verse, text FROM verses WHERE book_number = ? AND chapter = ? ORDER BY verse",
                    arrayOf(bookNum.toString(), chapter.toString())
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val vs = cursor.getInt(0)
                        val raw = cursor.getString(1) ?: continue
                        val clean = cleanMyBibleText(raw)
                        if (clean.isNotEmpty()) {
                            val (startsPara, endsPara) = detectParagraphBreaks(raw)
                            val strongSpans = parseStrongSpans(raw, bookNum)
                            lines.add(
                                BibleVerseLine(
                                    chapter = chapter,
                                    verse = vs,
                                    text = clean,
                                    startsNewParagraph = startsPara,
                                    endsParagraph = endsPara,
                                    strongSpans = strongSpans
                                )
                            )
                        }
                    }
                }
            }
            succeeded = result.isSuccess
        }
        if (succeeded) {
            chapterCache.put(cacheKey, lines)
        }
        return lines
    }

    private fun getOrOpenDb(fileName: String): SQLiteDatabase? {
        val file = File(bibleDir, sanitizeFileName(fileName))
        if (!file.exists() || !file.isFile || file.length() == 0L) return null
        val stamp = "${file.length()}_${file.lastModified()}"
        synchronized(dbLock) {
            val existing = openDbs[file.name]
            if (existing != null && existing.db.isOpen) {
                return existing.db
            }
            if (existing != null) {
                openDbs.remove(file.name)
            }
            val opened = runCatching {
                SQLiteDatabase.openDatabase(
                    file.absolutePath,
                    null,
                    SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
                )
            }.getOrNull() ?: return null
            openDbs[file.name] = OpenDbHandle(stamp, opened)
            return opened
        }
    }

    private fun inspectModule(file: File, overrideFileName: String? = null): SqliteBibleModule? {
        if (!file.exists() || !file.isFile || file.length() == 0L) return null
        val db = runCatching {
            SQLiteDatabase.openDatabase(
                file.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            )
        }.getOrNull() ?: return null

        return try {
            val hasVerses = runCatching {
                db.rawQuery(
                    "SELECT 1 FROM sqlite_master WHERE type='table' AND lower(name)='verses' LIMIT 1",
                    null
                ).use { it.moveToFirst() }
            }.getOrDefault(false)
            if (!hasVerses) return null

            val hasRows = runCatching {
                db.rawQuery("SELECT 1 FROM verses LIMIT 1", null).use { it.moveToFirst() }
            }.getOrDefault(false)
            if (!hasRows) return null

            val fileName = overrideFileName ?: file.name
            val stem = fileName.substringBeforeLast('.').ifBlank { "Bibel" }
            var abbreviation = ""
            var shortName = ""
            var description = ""

            var hasStrongs = false

            runCatching {
                db.rawQuery("SELECT name, value FROM info", null).use { c ->
                    while (c.moveToNext()) {
                        val k = c.getString(0)?.trim()?.lowercase(Locale.ROOT) ?: continue
                        val v = c.getString(1)?.trim().orEmpty()
                        if (v.isBlank()) continue
                        when (k) {
                            "abbreviation" -> if (abbreviation.isBlank()) abbreviation = v
                            "short_name" -> if (shortName.isBlank()) shortName = v
                            "description", "title" -> if (description.isBlank()) description = v.take(64)
                            "strong_numbers", "is_strong", "strongs" -> {
                                if (v.equals("true", true) || v == "1" || v.equals("yes", true)) {
                                    hasStrongs = true
                                }
                            }
                        }
                    }
                }
            }

            if (!hasStrongs) {
                hasStrongs = runCatching {
                    db.rawQuery(
                        "SELECT text FROM verses WHERE text LIKE '%<S>%' OR text LIKE '%<s>%' LIMIT 1",
                        null
                    ).use { it.moveToFirst() }
                }.getOrDefault(false)
            }

            val resolvedShort = normalizeShortName(
                raw = abbreviation.ifBlank { shortName },
                fallbackStem = stem
            )
            val resolvedDisplay = description.ifBlank { resolvedShort }
            SqliteBibleModule(
                fileName = fileName,
                abbreviation = resolvedShort,
                displayName = resolvedDisplay,
                fileSizeBytes = file.length(),
                lastModified = file.lastModified(),
                hasStrongs = hasStrongs
            )
        } finally {
            runCatching { db.close() }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.trim()?.takeIf { it.isNotBlank() } else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    companion object {
        const val FOLDER_NAME = "Bibel"

        private val STRIP_TAG_BLOCKS = Regex(
            """<(S|s|f|n|m|h|c|cn|rf|RF)\b[^>]*>.*?</\1>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        private val STRIP_HTML_TAGS = Regex("""<[^>]+>""")
        private val COLLAPSE_WS = Regex("""\s+""")

        private val LEADING_PB_TAG = Regex(
            """^\s*(?:<(?:pb|p)\b[^>]*/?>\s*)+""",
            RegexOption.IGNORE_CASE
        )
        private val ANY_PB_TAG = Regex(
            """</?\s*(?:pb|p)\b[^>]*/?>""",
            RegexOption.IGNORE_CASE
        )

        fun detectParagraphBreaks(raw: String): Pair<Boolean, Boolean> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return false to false
            val startsPara = LEADING_PB_TAG.containsMatchIn(trimmed)
            val withoutLeading = LEADING_PB_TAG.replace(trimmed, "")
            val endsPara = ANY_PB_TAG.containsMatchIn(withoutLeading)
            return startsPara to endsPara
        }

        private val STRONG_TAG_REGEX = Regex(
            """<S\b[^>]*>\s*([GHgh]?\d{1,5}[a-zA-Z]?)\s*</S>""",
            RegexOption.IGNORE_CASE
        )
        private val NON_STRONG_TAG_BLOCKS = Regex(
            """<(f|n|m|h|c|cn|rf|RF)\b[^>]*>.*?</\1>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        private const val STRONG_SENTINEL_PREFIX = "\uE000"
        private const val STRONG_SENTINEL_SUFFIX = "\uE001"

        fun normalizeStrongCode(raw: String, bookNumber: Int = 470): String? {
            val clean = raw.trim().uppercase(Locale.ROOT)
            if (clean.isEmpty()) return null
            val m = Regex("""^([GH])?0*(\d{1,5})([A-Z]?)$""").matchEntire(clean) ?: return null
            val prefix = m.groupValues[1].ifEmpty { if (bookNumber < 470) "H" else "G" }
            val num = m.groupValues[2].toIntOrNull() ?: return null
            if (num <= 0) return null
            val suffix = m.groupValues[3]
            return "$prefix$num$suffix"
        }

        /**
         * Extracts word-to-Strong's associations from raw MyBible verse markup
         * (e.g. `Im<S>1722</S> Anfang<S>746</S>`) without polluting normal verse text.
         */
        fun parseStrongSpans(raw: String, bookNumber: Int): List<BibleWordStrongSpan> {
            if (!raw.contains("<S", ignoreCase = true)) return emptyList()
            val withSentinels = STRONG_TAG_REGEX.replace(raw) { match ->
                val code = normalizeStrongCode(match.groupValues[1], bookNumber)
                if (code != null) "$STRONG_SENTINEL_PREFIX$code$STRONG_SENTINEL_SUFFIX" else ""
            }
            val cleaned = withSentinels
                .replace(NON_STRONG_TAG_BLOCKS, " ")
                .replace(STRIP_HTML_TAGS, " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace(COLLAPSE_WS, " ")
                .trim()
            if (!cleaned.contains(STRONG_SENTINEL_PREFIX)) return emptyList()

            val sentinelTokenRegex = Regex("""$STRONG_SENTINEL_PREFIX([GH]\d{1,5}[A-Z]?)$STRONG_SENTINEL_SUFFIX""")
            val spans = mutableListOf<BibleWordStrongSpan>()
            var lastIndex = 0
            val matches = sentinelTokenRegex.findAll(cleaned).toList()
            var idx = 0
            while (idx < matches.size) {
                val match = matches[idx]
                val segmentBefore = cleaned.substring(lastIndex, match.range.first).trim()
                val codes = mutableListOf(match.groupValues[1])
                var endPos = match.range.last + 1
                // Merge consecutive Strong's tags attached to the same word/phrase
                while (idx + 1 < matches.size) {
                    val next = matches[idx + 1]
                    val between = cleaned.substring(endPos, next.range.first).trim()
                    if (between.isEmpty() || between == "/" || between == "-" || between == "+") {
                        codes.add(next.groupValues[1])
                        endPos = next.range.last + 1
                        idx++
                    } else {
                        break
                    }
                }
                if (segmentBefore.isNotEmpty()) {
                    // Attach Strong's codes to the trailing word(s) if there are leading untagged words
                    val words = segmentBefore.split(' ').filter { it.isNotBlank() }
                    if (words.size > 1) {
                        val prefixText = words.dropLast(1).joinToString(" ")
                        if (prefixText.isNotBlank()) {
                            spans.add(BibleWordStrongSpan(word = prefixText, strongs = emptyList()))
                        }
                        spans.add(BibleWordStrongSpan(word = words.last(), strongs = codes.distinct()))
                    } else {
                        spans.add(BibleWordStrongSpan(word = segmentBefore, strongs = codes.distinct()))
                    }
                } else if (spans.isNotEmpty()) {
                    val prev = spans.removeAt(spans.lastIndex)
                    spans.add(prev.copy(strongs = (prev.strongs + codes).distinct()))
                } else {
                    spans.add(BibleWordStrongSpan(word = codes.first(), strongs = codes.distinct()))
                }
                lastIndex = endPos
                idx++
            }
            if (lastIndex < cleaned.length) {
                val tail = cleaned.substring(lastIndex).trim()
                if (tail.isNotEmpty()) {
                    spans.add(BibleWordStrongSpan(word = tail, strongs = emptyList()))
                }
            }
            return if (spans.any { it.strongs.isNotEmpty() }) spans else emptyList()
        }

        fun cleanMyBibleText(raw: String): String = raw
            .replace(STRIP_TAG_BLOCKS, " ")
            .replace(STRIP_HTML_TAGS, " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(COLLAPSE_WS, " ")
            .trim()

        fun isSupportedBibleFileName(name: String): Boolean {
            val trimmed = name.trim()
            if (trimmed.isEmpty() || trimmed.startsWith(".")) return false
            val lower = trimmed.lowercase(Locale.ROOT)
            if (lower.endsWith("-wal") || lower.endsWith("-shm") || lower.endsWith("-journal")) return false
            if (lower.contains(".syncthing.") || lower.endsWith(".tmp")) return false
            return SUPPORTED_SQLITE_EXTENSIONS.any { lower.endsWith(it) }
        }

        private val SUPPORTED_SQLITE_EXTENSIONS = listOf(
            ".sqlite3",
            ".sqlite",
            ".db",
            ".db3",
            ".s3db",
            ".mybible",
            ".cmti",
            ".dcti",
            ".bbli",
            ".cmtx",
            ".dctx",
            ".bblx",
            ".twm"
        )

        private val STRIP_MODULE_SUFFIX_REGEX = Regex(
            """(\.(commentaries|dictionary|dictionaries|cmt|dct|bbl))?(\.(sqlite3|sqlite|db3|db|s3db|mybible|cmti|dcti|bbli|cmtx|dctx|bblx|twm))+$""",
            RegexOption.IGNORE_CASE
        )

        fun sanitizeFileName(raw: String): String {
            val base = raw.substringAfterLast('/').substringAfterLast('\\')
                .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_")
                .replace("..", "_")
                .trim()
            return base.ifBlank { "Bibel.sqlite3" }
        }

        fun normalizeShortName(raw: String, fallbackStem: String = "Bibel"): String {
            fun clean(input: String): String {
                val strippedExt = input.trim()
                    .replace(STRIP_MODULE_SUFFIX_REGEX, "")
                    .substringBefore('(')
                    .replace(COLLAPSE_WS, " ")
                    .trim()
                if (strippedExt.isBlank()) return ""
                // If short and compact already (e.g. "SLT2000", "ELB", "LUT 2017", "NGÜ"), keep cleanly
                return strippedExt.take(12).trim()
            }
            val candidate = clean(raw)
            if (candidate.isNotBlank()) return candidate
            val fromStem = clean(fallbackStem)
            return fromStem.ifBlank { "Bibel" }
        }

        private fun normalizeImportedFileName(raw: String): String {
            val safe = sanitizeFileName(raw)
            return if (isSupportedBibleFileName(safe)) {
                safe
            } else {
                "$safe.sqlite3"
            }
        }
    }
}
