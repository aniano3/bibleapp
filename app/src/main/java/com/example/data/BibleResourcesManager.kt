package com.example.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.util.LruCache
import androidx.compose.runtime.Immutable
import com.example.domain.BibleParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

@Immutable
data class SqliteCommentaryModule(
    val fileName: String,
    val abbreviation: String,
    val displayName: String,
    val fileSizeBytes: Long,
    val lastModified: Long,
    val entryCount: Int = 0
) {
    val shortBadge: String
        get() = BibleLibraryManager.normalizeShortName(
            abbreviation.ifBlank { displayName },
            fallbackStem = fileName
        )
}

@Immutable
data class CommentaryEntry(
    val moduleFileName: String,
    val moduleShortBadge: String,
    val bookNumber: Int,
    val chapterFrom: Int,
    val verseFrom: Int,
    val chapterTo: Int,
    val verseTo: Int,
    val marker: String = "",
    val rawHtml: String
) {
    val bookName: String
        get() = BibleParser.BOOK_BY_MYBIBLE_NUMBER[bookNumber]?.name ?: "Buch $bookNumber"

    val shortBookName: String
        get() = BibleParser.BOOK_BY_MYBIBLE_NUMBER[bookNumber]?.shortName ?: bookName

    val rangeLabel: String
        get() = buildString {
            append(shortBookName)
            if (chapterFrom > 0) {
                append(' ')
                append(chapterFrom)
                if (verseFrom > 0) {
                    append(',')
                    append(verseFrom)
                    val effChTo = if (chapterTo > 0) chapterTo else chapterFrom
                    val effVTo = if (verseTo > 0) verseTo else verseFrom
                    if (effChTo != chapterFrom) {
                        append('–')
                        append(effChTo)
                        if (effVTo > 0) {
                            append(',')
                            append(effVTo)
                        }
                    } else if (effVTo > verseFrom) {
                        append('–')
                        append(effVTo)
                    }
                } else if (chapterTo > chapterFrom) {
                    append('–')
                    append(chapterTo)
                }
            }
        }
}

@Immutable
data class SqliteDictionaryModule(
    val fileName: String,
    val abbreviation: String,
    val displayName: String,
    val isStrongsDictionary: Boolean,
    val fileSizeBytes: Long,
    val lastModified: Long,
    val entryCount: Int = 0
) {
    val shortBadge: String
        get() = BibleLibraryManager.normalizeShortName(
            abbreviation.ifBlank { displayName },
            fallbackStem = fileName
        )
}

@Immutable
data class DictionaryTopicItem(
    val topic: String,
    val preview: String = "",
    val isStrongs: Boolean = false
)

@Immutable
data class DictionaryEntry(
    val moduleFileName: String,
    val moduleShortBadge: String,
    val topic: String,
    val rawHtml: String,
    val isStrongs: Boolean = false,
    val lexeme: String = "",
    val transliteration: String = "",
    val pronunciation: String = "",
    val shortDefinition: String = ""
) {
    val previewText: String
        get() = BibleResourcesManager.composeTopicPreview(
            lexeme = lexeme,
            transliteration = transliteration,
            shortDefinition = shortDefinition,
            rawDefinition = rawHtml
        )
}

/**
 * Direct SQLite3 (MyBible Zone / MySword / hybrid SQLite format) manager for:
 * - `filesDir/Kommentare/` (`.commentaries.SQLite3`, `.cmt.mybible`, `.sqlite3`, etc.)
 * - `filesDir/Wörterbücher/` (`.dictionary.SQLite3`, `.dct.mybible`, `.sqlite3`, Strong's, etc.)
 * - Plus automatic read-only fallback discovery of commentary/dictionary files placed in `filesDir/Bibel/`.
 */
class BibleResourcesManager(private val context: Context) {

    val commentariesDir: File = File(context.filesDir, COMMENTARIES_FOLDER_NAME).apply { mkdirs() }
    val dictionariesDir: File = File(context.filesDir, DICTIONARIES_FOLDER_NAME).apply { mkdirs() }
    private val bibleFallbackDir: File = File(context.filesDir, BibleLibraryManager.FOLDER_NAME)

    private val _commentaryModules = MutableStateFlow<List<SqliteCommentaryModule>>(emptyList())
    val commentaryModulesFlow: StateFlow<List<SqliteCommentaryModule>> = _commentaryModules.asStateFlow()

    private val _dictionaryModules = MutableStateFlow<List<SqliteDictionaryModule>>(emptyList())
    val dictionaryModulesFlow: StateFlow<List<SqliteDictionaryModule>> = _dictionaryModules.asStateFlow()

    private data class OpenDbHandle(val db: SQLiteDatabase, val path: String)

    private data class CommentarySchema(
        val tableName: String,
        val colBook: String,
        val colChFrom: String,
        val colVFrom: String,
        val colChTo: String?,
        val colVTo: String?,
        val colMarker: String?,
        val colText: String,
        val bookIndexToModuleNum: Map<Int, Int> = emptyMap(),
        val moduleNumToBookIndex: Map<Int, Int> = emptyMap(),
        val usesSequentialBookNumbers: Boolean = false
    )

    private data class DictionarySchema(
        val tableName: String,
        val colTopic: String,
        val colDef: String?,
        val colLexeme: String? = null,
        val colTransliteration: String? = null,
        val colPronunciation: String? = null,
        val colShortDef: String? = null,
        val cognatesTable: String? = null,
        val cognatesColGroup: String? = null,
        val cognatesColStrong: String? = null,
        val morphologyTable: String? = null
    ) {
        val hasCognatesTable: Boolean
            get() = cognatesTable != null && cognatesColGroup != null && cognatesColStrong != null

        fun previewSelectCols(): String {
            val qTopic = quoteIdent(colTopic)
            val selDef = colDef?.let { "substr(${quoteIdent(it)}, 1, 220)" } ?: "''"
            val selLex = colLexeme?.let { quoteIdent(it) } ?: "''"
            val selTrans = colTransliteration?.let { quoteIdent(it) } ?: "''"
            val selShort = colShortDef?.let { "substr(${quoteIdent(it)}, 1, 180)" } ?: "''"
            return "$qTopic, $selDef, $selLex, $selTrans, $selShort"
        }

        fun entrySelectCols(): String {
            val qTopic = quoteIdent(colTopic)
            val selDef = colDef?.let { quoteIdent(it) } ?: "''"
            val selLex = colLexeme?.let { quoteIdent(it) } ?: "''"
            val selTrans = colTransliteration?.let { quoteIdent(it) } ?: "''"
            val selPron = colPronunciation?.let { quoteIdent(it) } ?: "''"
            val selShort = colShortDef?.let { quoteIdent(it) } ?: "''"
            return "$qTopic, $selDef, $selLex, $selTrans, $selPron, $selShort"
        }
    }

    private val rwLock = ReentrantReadWriteLock()
    private val dbLock = Any()
    private val openCommentaryDbs = LinkedHashMap<String, OpenDbHandle>()
    private val openDictionaryDbs = LinkedHashMap<String, OpenDbHandle>()
    private val commentaryFileMap = LinkedHashMap<String, File>()
    private val dictionaryFileMap = LinkedHashMap<String, File>()
    private val commentarySchemas = HashMap<String, CommentarySchema>()
    private val dictionarySchemas = HashMap<String, DictionarySchema>()
    private val verseCommentaryCache = LruCache<String, List<CommentaryEntry>>(200)
    private val dictionaryEntryCache = LruCache<String, DictionaryEntry>(200)

    init {
        refreshAllSync()
    }

    fun refreshAllSync() {
        refreshCommentariesSync()
        refreshDictionariesSync()
    }

    suspend fun refreshAll() = withContext(Dispatchers.IO) {
        verseCommentaryCache.evictAll()
        dictionaryEntryCache.evictAll()
        refreshAllSync()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // COMMENTARIES
    // ─────────────────────────────────────────────────────────────────────────

    /** Local files inside `Kommentare/` (used for FolderSync pushing). */
    fun listLocalCommentaryFiles(): List<File> {
        commentariesDir.mkdirs()
        return commentariesDir.listFiles()
            ?.filter { it.isFile && BibleLibraryManager.isSupportedBibleFileName(it.name) && it.length() > 0L }
            ?.sortedBy { it.name.lowercase(Locale.ROOT) }
            .orEmpty()
    }

    private fun listCandidateCommentaryFiles(): List<File> {
        val byLower = LinkedHashMap<String, File>()
        for (f in listLocalCommentaryFiles()) {
            byLower[f.name.lowercase(Locale.ROOT)] = f
        }
        if (bibleFallbackDir.exists() && bibleFallbackDir.isDirectory) {
            bibleFallbackDir.listFiles()
                ?.filter { it.isFile && BibleLibraryManager.isSupportedBibleFileName(it.name) && it.length() > 0L }
                ?.sortedBy { it.name.lowercase(Locale.ROOT) }
                ?.forEach { f ->
                    byLower.putIfAbsent(f.name.lowercase(Locale.ROOT), f)
                }
        }
        return byLower.values.toList()
    }

    fun resolveCommentaryFile(fileName: String): File =
        File(commentariesDir, BibleLibraryManager.sanitizeFileName(fileName))

    fun invalidateCommentaryModule(fileName: String) {
        rwLock.write {
            synchronized(dbLock) {
                runCatching { openCommentaryDbs.remove(fileName)?.db?.close() }
                commentarySchemas.remove(fileName)
            }
        }
        verseCommentaryCache.evictAll()
    }

    fun refreshCommentariesSync(): List<SqliteCommentaryModule> {
        commentariesDir.mkdirs()
        val candidates = listCandidateCommentaryFiles()
        val discovered = mutableListOf<SqliteCommentaryModule>()
        val resolvedFiles = LinkedHashMap<String, File>()

        for (file in candidates) {
            val inspected = inspectCommentaryModule(file)
            if (inspected != null) {
                discovered.add(inspected)
                resolvedFiles[inspected.fileName] = file
            }
        }

        val active = resolvedFiles.keys.toHashSet()
        rwLock.write {
            synchronized(dbLock) {
                openCommentaryDbs.keys.filter { it !in active || openCommentaryDbs[it]?.path != resolvedFiles[it]?.absolutePath }.forEach { k ->
                    runCatching { openCommentaryDbs.remove(k)?.db?.close() }
                    commentarySchemas.remove(k)
                }
                commentaryFileMap.clear()
                commentaryFileMap.putAll(resolvedFiles)
            }
        }

        val sorted = discovered.sortedWith(
            compareBy<SqliteCommentaryModule> { it.shortBadge.lowercase(Locale.ROOT) }
                .thenBy { it.fileName.lowercase(Locale.ROOT) }
        )
        _commentaryModules.value = sorted
        return sorted
    }

    suspend fun refreshCommentaries(): List<SqliteCommentaryModule> = withContext(Dispatchers.IO) {
        verseCommentaryCache.evictAll()
        refreshCommentariesSync()
    }

    suspend fun importCommentaryFile(uri: Uri): SqliteCommentaryModule = withContext(Dispatchers.IO) {
        commentariesDir.mkdirs()
        val rawName = queryDisplayName(uri) ?: "Kommentar_${System.currentTimeMillis()}.commentaries.SQLite3"
        val finalName = normalizeResourceFileName(rawName, ".commentaries.SQLite3")
        val tempFile = File(commentariesDir, ".importing_${System.nanoTime()}.tmp")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: error("Konnte Kommentar-Datei nicht öffnen")

            validateSqliteHeaderOrThrow(tempFile)
            val validated = inspectCommentaryModule(tempFile, overrideFileName = finalName)
                ?: error("Die Datei enthält keine gültige MyBible-Kommentar-Tabelle („commentaries“ / „Commentary“).")

            val targetFile = File(commentariesDir, finalName)
            invalidateCommentaryModule(finalName)
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            refreshCommentariesSync()
            _commentaryModules.value.firstOrNull { it.fileName.equals(finalName, ignoreCase = true) }
                ?: validated.copy(fileName = finalName, fileSizeBytes = targetFile.length(), lastModified = targetFile.lastModified())
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    suspend fun deleteCommentaryModule(fileName: String): Boolean = withContext(Dispatchers.IO) {
        val safe = BibleLibraryManager.sanitizeFileName(fileName)
        val tracked = synchronized(dbLock) { commentaryFileMap[fileName] ?: commentaryFileMap[safe] }
        invalidateCommentaryModule(fileName)
        invalidateCommentaryModule(safe)
        val f = tracked?.takeIf { it.exists() } ?: File(commentariesDir, safe)
        val ok = if (f.exists()) f.delete() else false
        f.parentFile?.let { dir ->
            File(dir, "${f.name}-wal").delete()
            File(dir, "${f.name}-shm").delete()
            File(dir, "${f.name}-journal").delete()
        }
        refreshCommentariesSync()
        ok
    }

    /**
     * Returns all commentary entries covering [bookName] [chapter]:[verse]
     * (including multi-verse and multi-chapter ranges like Mt 1,3–7 when verse = 5!).
     */
    suspend fun getCommentariesForVerse(
        bookName: String,
        chapter: Int,
        verse: Int,
        moduleFileName: String? = null
    ): List<CommentaryEntry> = withContext(Dispatchers.IO) {
        val canonical = BibleParser.resolveBookName(bookName) ?: bookName
        val bookInfo = BibleParser.BOOK_BY_NAME[canonical] ?: return@withContext emptyList()
        val canonicalMyBibleNum = bookInfo.myBibleNumber
        val cacheKey = "${moduleFileName ?: "*"}|$canonicalMyBibleNum|$chapter|$verse"
        verseCommentaryCache.get(cacheKey)?.let { return@withContext it }

        val modules = _commentaryModules.value.ifEmpty { refreshCommentariesSync() }
        val targets = if (moduleFileName.isNullOrBlank()) {
            modules
        } else {
            modules.filter { it.fileName.equals(moduleFileName, ignoreCase = true) }
        }
        if (targets.isEmpty()) return@withContext emptyList()

        val collected = mutableListOf<CommentaryEntry>()
        for (mod in targets) {
            rwLock.read {
                val db = getOrOpenCommentaryDb(mod.fileName) ?: return@read
                val schema = getCommentarySchema(mod.fileName, db) ?: return@read
                val moduleBookNums = resolveModuleBookNumbers(schema, bookInfo)
                if (moduleBookNums.isEmpty()) return@read

                val qTable = quoteIdent(schema.tableName)
                val qBook = quoteIdent(schema.colBook)
                val qChFrom = quoteIdent(schema.colChFrom)
                val qVFrom = quoteIdent(schema.colVFrom)
                val selChTo = schema.colChTo?.let { quoteIdent(it) } ?: qChFrom
                val selVTo = schema.colVTo?.let { quoteIdent(it) } ?: qVFrom
                val selMarker = schema.colMarker?.let { quoteIdent(it) } ?: "''"
                val qText = quoteIdent(schema.colText)
                val bookPlaceholders = moduleBookNums.joinToString(",") { "CAST(? AS INTEGER)" }

                // CRITICAL: Always CAST both sides to INTEGER because Android rawQuery binds selectionArgs as TEXT,
                // and SQLite COALESCE(...) has NO column affinity (so INTEGER >= TEXT would always be FALSE!).
                val sql = """
                    SELECT $qChFrom, $qVFrom, $selChTo, $selVTo, $selMarker, $qText
                    FROM $qTable
                    WHERE CAST($qBook AS INTEGER) IN ($bookPlaceholders)
                      AND (
                          (
                              CAST($qChFrom AS INTEGER) <= CAST(? AS INTEGER)
                              AND COALESCE(NULLIF(CAST($selChTo AS INTEGER), 0), CAST($qChFrom AS INTEGER)) >= CAST(? AS INTEGER)
                          )
                          OR (CAST(? AS INTEGER) = 1 AND CAST(? AS INTEGER) = 1 AND CAST($qChFrom AS INTEGER) = 0)
                      )
                    ORDER BY CAST($qChFrom AS INTEGER), CAST($qVFrom AS INTEGER)
                """.trimIndent()
                val args = moduleBookNums.map { it.toString() } + listOf(
                    chapter.toString(),
                    chapter.toString(),
                    chapter.toString(),
                    verse.toString()
                )
                runCatching {
                    db.rawQuery(sql, args.toTypedArray()).use { c ->
                        while (c.moveToNext()) {
                            val chFrom = c.getIntSafe(0)
                            val vFrom = c.getIntSafe(1)
                            val rawChTo = c.getIntSafe(2)
                            val rawVTo = c.getIntSafe(3)
                            val chTo = if (rawChTo > 0) rawChTo else chFrom
                            val vTo = if (rawVTo > 0) rawVTo else vFrom
                            val marker = c.getTextSafe(4).trim()
                            val html = c.getTextSafe(5).trim()
                            if (html.isEmpty() && marker.isEmpty()) continue

                            val matches = when {
                                chFrom == 0 && chTo == 0 -> chapter == 1 && verse == 1
                                vFrom <= 0 && vTo <= 0 -> chapter in chFrom..chTo
                                else -> {
                                    val afterStart = chapter > chFrom || (chapter == chFrom && verse >= vFrom)
                                    val beforeEnd = chapter < chTo || (chapter == chTo && (vTo <= 0 || verse <= vTo))
                                    afterStart && beforeEnd
                                }
                            }
                            if (matches) {
                                collected.add(
                                    CommentaryEntry(
                                        moduleFileName = mod.fileName,
                                        moduleShortBadge = mod.shortBadge,
                                        bookNumber = canonicalMyBibleNum,
                                        chapterFrom = chFrom,
                                        verseFrom = vFrom,
                                        chapterTo = chTo,
                                        verseTo = vTo,
                                        marker = marker,
                                        rawHtml = html
                                    )
                                )
                            }
                        }
                    }
                }.onFailure { err ->
                    Log.w(TAG, "getCommentariesForVerse failed for ${mod.fileName}: ${err.message}")
                }
            }
        }
        verseCommentaryCache.put(cacheKey, collected)
        collected
    }

    /**
     * Lists all commentary entries in a given book & chapter for browsing in the dedicated Kommentare subpage.
     */
    suspend fun getCommentariesForChapter(
        bookName: String,
        chapter: Int,
        moduleFileName: String? = null
    ): List<CommentaryEntry> = withContext(Dispatchers.IO) {
        val canonical = BibleParser.resolveBookName(bookName) ?: bookName
        val bookInfo = BibleParser.BOOK_BY_NAME[canonical] ?: return@withContext emptyList()
        val canonicalMyBibleNum = bookInfo.myBibleNumber
        val modules = _commentaryModules.value.ifEmpty { refreshCommentariesSync() }
        val targets = if (moduleFileName.isNullOrBlank()) {
            modules
        } else {
            modules.filter { it.fileName.equals(moduleFileName, ignoreCase = true) }
        }
        val collected = mutableListOf<CommentaryEntry>()
        for (mod in targets) {
            rwLock.read {
                val db = getOrOpenCommentaryDb(mod.fileName) ?: return@read
                val schema = getCommentarySchema(mod.fileName, db) ?: return@read
                val moduleBookNums = resolveModuleBookNumbers(schema, bookInfo)
                if (moduleBookNums.isEmpty()) return@read

                val qTable = quoteIdent(schema.tableName)
                val qBook = quoteIdent(schema.colBook)
                val qChFrom = quoteIdent(schema.colChFrom)
                val qVFrom = quoteIdent(schema.colVFrom)
                val selChTo = schema.colChTo?.let { quoteIdent(it) } ?: qChFrom
                val selVTo = schema.colVTo?.let { quoteIdent(it) } ?: qVFrom
                val selMarker = schema.colMarker?.let { quoteIdent(it) } ?: "''"
                val qText = quoteIdent(schema.colText)
                val bookPlaceholders = moduleBookNums.joinToString(",") { "CAST(? AS INTEGER)" }

                val sql = """
                    SELECT $qChFrom, $qVFrom, $selChTo, $selVTo, $selMarker, $qText
                    FROM $qTable
                    WHERE CAST($qBook AS INTEGER) IN ($bookPlaceholders)
                      AND (
                          (
                              CAST($qChFrom AS INTEGER) <= CAST(? AS INTEGER)
                              AND COALESCE(NULLIF(CAST($selChTo AS INTEGER), 0), CAST($qChFrom AS INTEGER)) >= CAST(? AS INTEGER)
                          )
                          OR (CAST(? AS INTEGER) = 1 AND CAST($qChFrom AS INTEGER) = 0)
                      )
                    ORDER BY CAST($qChFrom AS INTEGER), CAST($qVFrom AS INTEGER)
                    LIMIT 250
                """.trimIndent()
                val args = moduleBookNums.map { it.toString() } + listOf(
                    chapter.toString(),
                    chapter.toString(),
                    chapter.toString()
                )
                runCatching {
                    db.rawQuery(sql, args.toTypedArray()).use { c ->
                        while (c.moveToNext()) {
                            val chFrom = c.getIntSafe(0)
                            val vFrom = c.getIntSafe(1)
                            val rawChTo = c.getIntSafe(2)
                            val rawVTo = c.getIntSafe(3)
                            val chTo = if (rawChTo > 0) rawChTo else chFrom
                            val vTo = if (rawVTo > 0) rawVTo else vFrom
                            val marker = c.getTextSafe(4).trim()
                            val html = c.getTextSafe(5).trim()
                            if (html.isEmpty() && marker.isEmpty()) continue
                            collected.add(
                                CommentaryEntry(
                                    moduleFileName = mod.fileName,
                                    moduleShortBadge = mod.shortBadge,
                                    bookNumber = canonicalMyBibleNum,
                                    chapterFrom = chFrom,
                                    verseFrom = vFrom,
                                    chapterTo = chTo,
                                    verseTo = vTo,
                                    marker = marker,
                                    rawHtml = html
                                )
                            )
                        }
                    }
                }.onFailure { err ->
                    Log.w(TAG, "getCommentariesForChapter failed for ${mod.fileName}: ${err.message}")
                }
            }
        }
        collected.sortedWith(compareBy<CommentaryEntry> { it.chapterFrom }.thenBy { it.verseFrom }.thenBy { it.moduleShortBadge })
    }

    suspend fun getCommentaryAvailableBooks(moduleFileName: String?): Set<Int> = withContext(Dispatchers.IO) {
        val modules = _commentaryModules.value.ifEmpty { refreshCommentariesSync() }
        val targets = if (moduleFileName.isNullOrBlank()) modules else modules.filter { it.fileName.equals(moduleFileName, true) }
        val out = LinkedHashSet<Int>()
        for (mod in targets) {
            rwLock.read {
                val db = getOrOpenCommentaryDb(mod.fileName) ?: return@read
                val schema = getCommentarySchema(mod.fileName, db) ?: return@read
                runCatching {
                    db.rawQuery(
                        "SELECT DISTINCT CAST(${quoteIdent(schema.colBook)} AS INTEGER) FROM ${quoteIdent(schema.tableName)}",
                        null
                    ).use { c ->
                        while (c.moveToNext()) {
                            val rawNum = c.getIntSafe(0)
                            resolveCanonicalMyBibleNumber(schema, rawNum)?.let { out.add(it) }
                        }
                    }
                }
            }
        }
        out
    }

    // ─────────────────────────────────────────────────────────────────────────
    // DICTIONARIES & STRONG'S
    // ─────────────────────────────────────────────────────────────────────────

    /** Local files inside `Wörterbücher/` (used for FolderSync pushing). */
    fun listLocalDictionaryFiles(): List<File> {
        dictionariesDir.mkdirs()
        return dictionariesDir.listFiles()
            ?.filter { it.isFile && BibleLibraryManager.isSupportedBibleFileName(it.name) && it.length() > 0L }
            ?.sortedBy { it.name.lowercase(Locale.ROOT) }
            .orEmpty()
    }

    private fun listCandidateDictionaryFiles(): List<File> {
        val byLower = LinkedHashMap<String, File>()
        for (f in listLocalDictionaryFiles()) {
            byLower[f.name.lowercase(Locale.ROOT)] = f
        }
        if (bibleFallbackDir.exists() && bibleFallbackDir.isDirectory) {
            bibleFallbackDir.listFiles()
                ?.filter { it.isFile && BibleLibraryManager.isSupportedBibleFileName(it.name) && it.length() > 0L }
                ?.sortedBy { it.name.lowercase(Locale.ROOT) }
                ?.forEach { f ->
                    byLower.putIfAbsent(f.name.lowercase(Locale.ROOT), f)
                }
        }
        return byLower.values.toList()
    }

    fun resolveDictionaryFile(fileName: String): File =
        File(dictionariesDir, BibleLibraryManager.sanitizeFileName(fileName))

    fun invalidateDictionaryModule(fileName: String) {
        rwLock.write {
            synchronized(dbLock) {
                runCatching { openDictionaryDbs.remove(fileName)?.db?.close() }
                dictionarySchemas.remove(fileName)
            }
        }
        dictionaryEntryCache.evictAll()
    }

    fun refreshDictionariesSync(): List<SqliteDictionaryModule> {
        dictionariesDir.mkdirs()
        val candidates = listCandidateDictionaryFiles()
        val discovered = mutableListOf<SqliteDictionaryModule>()
        val resolvedFiles = LinkedHashMap<String, File>()

        for (file in candidates) {
            val inspected = inspectDictionaryModule(file)
            if (inspected != null) {
                discovered.add(inspected)
                resolvedFiles[inspected.fileName] = file
            }
        }

        val active = resolvedFiles.keys.toHashSet()
        rwLock.write {
            synchronized(dbLock) {
                openDictionaryDbs.keys.filter { it !in active || openDictionaryDbs[it]?.path != resolvedFiles[it]?.absolutePath }.forEach { k ->
                    runCatching { openDictionaryDbs.remove(k)?.db?.close() }
                    dictionarySchemas.remove(k)
                }
                dictionaryFileMap.clear()
                dictionaryFileMap.putAll(resolvedFiles)
            }
        }

        val sorted = discovered.sortedWith(
            compareByDescending<SqliteDictionaryModule> { it.isStrongsDictionary }
                .thenBy { it.shortBadge.lowercase(Locale.ROOT) }
                .thenBy { it.fileName.lowercase(Locale.ROOT) }
        )
        _dictionaryModules.value = sorted
        return sorted
    }

    suspend fun refreshDictionaries(): List<SqliteDictionaryModule> = withContext(Dispatchers.IO) {
        dictionaryEntryCache.evictAll()
        refreshDictionariesSync()
    }

    suspend fun importDictionaryFile(uri: Uri): SqliteDictionaryModule = withContext(Dispatchers.IO) {
        dictionariesDir.mkdirs()
        val rawName = queryDisplayName(uri) ?: "Woerterbuch_${System.currentTimeMillis()}.dictionary.SQLite3"
        val finalName = normalizeResourceFileName(rawName, ".dictionary.SQLite3")
        val tempFile = File(dictionariesDir, ".importing_${System.nanoTime()}.tmp")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: error("Konnte Wörterbuch-Datei nicht öffnen")

            validateSqliteHeaderOrThrow(tempFile)
            val validated = inspectDictionaryModule(tempFile, overrideFileName = finalName)
                ?: error("Die Datei enthält keine gültige MyBible-Wörterbuch-Tabelle („dictionary“ / „Dictionary_“).")

            val targetFile = File(dictionariesDir, finalName)
            invalidateDictionaryModule(finalName)
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            refreshDictionariesSync()
            _dictionaryModules.value.firstOrNull { it.fileName.equals(finalName, ignoreCase = true) }
                ?: validated.copy(fileName = finalName, fileSizeBytes = targetFile.length(), lastModified = targetFile.lastModified())
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    suspend fun deleteDictionaryModule(fileName: String): Boolean = withContext(Dispatchers.IO) {
        val safe = BibleLibraryManager.sanitizeFileName(fileName)
        val tracked = synchronized(dbLock) { dictionaryFileMap[fileName] ?: dictionaryFileMap[safe] }
        invalidateDictionaryModule(fileName)
        invalidateDictionaryModule(safe)
        val f = tracked?.takeIf { it.exists() } ?: File(dictionariesDir, safe)
        val ok = if (f.exists()) f.delete() else false
        f.parentFile?.let { dir ->
            File(dir, "${f.name}-wal").delete()
            File(dir, "${f.name}-shm").delete()
            File(dir, "${f.name}-journal").delete()
        }
        refreshDictionariesSync()
        ok
    }

    private fun strongNaturalSortKey(topic: String): Triple<Int, Int, String> {
        val t = topic.trim()
        if (t.isEmpty()) return Triple(9, Int.MAX_VALUE, t)
        val first = t[0].uppercaseChar()
        val bucket = when (first) {
            'G' -> 0
            'H' -> 1
            else -> 2
        }
        val num = if (bucket < 2) {
            var i = 1
            while (i < t.length && (t[i] == ' ' || t[i] == '-')) i++
            var n = 0
            var hasDigit = false
            while (i < t.length && t[i] in '0'..'9') {
                n = n * 10 + (t[i] - '0')
                hasDigit = true
                i++
            }
            if (hasDigit) n else Int.MAX_VALUE
        } else {
            Int.MAX_VALUE
        }
        return Triple(bucket, num, t.lowercase(Locale.ROOT))
    }

    suspend fun listDictionaryTopics(
        moduleFileName: String?,
        query: String = "",
        limit: Int = 120
    ): List<DictionaryTopicItem> = withContext(Dispatchers.IO) {
        val modules = _dictionaryModules.value.ifEmpty { refreshDictionariesSync() }
        val mod = modules.firstOrNull { it.fileName.equals(moduleFileName, ignoreCase = true) }
            ?: modules.firstOrNull()
            ?: return@withContext emptyList()
        val trimmed = query.trim()
        val safeLimit = limit.coerceIn(1, 500)
        val out = mutableListOf<DictionaryTopicItem>()
        rwLock.read {
            val db = getOrOpenDictionaryDb(mod.fileName) ?: return@read
            val schema = getDictionarySchema(mod.fileName, db) ?: return@read
            val qTable = quoteIdent(schema.tableName)
            val qTopic = quoteIdent(schema.colTopic)
            val selectCols = schema.previewSelectCols()
            runCatching {
                if (trimmed.isEmpty() && mod.isStrongsDictionary) {
                    // Covering-index fast path: read ONLY topic keys from index (no HTML blobs),
                    // sort naturally (G1, G2, G3... / H1, H2, H3...), then fetch only the top N rows by index!
                    val allKeys = ArrayList<String>(2048)
                    db.rawQuery("SELECT $qTopic FROM $qTable", null).use { c ->
                        while (c.moveToNext()) {
                            val k = c.getTextSafe(0)
                            if (k.isNotBlank()) allKeys.add(k)
                        }
                    }
                    val topKeys = allKeys
                        .sortedWith(compareBy<String> { strongNaturalSortKey(it).first }
                            .thenBy { strongNaturalSortKey(it).second }
                            .thenBy { strongNaturalSortKey(it).third })
                        .take(safeLimit)
                    if (topKeys.isNotEmpty()) {
                        val ph = topKeys.joinToString(",") { "?" }
                        val byKey = HashMap<String, DictionaryTopicItem>(topKeys.size * 2)
                        db.rawQuery(
                            "SELECT $selectCols FROM $qTable WHERE $qTopic IN ($ph)",
                            topKeys.toTypedArray()
                        ).use { c ->
                            while (c.moveToNext()) {
                                val rawKey = c.getTextSafe(0)
                                val topic = rawKey.trim()
                                if (topic.isEmpty()) continue
                                val preview = composeTopicPreview(
                                    lexeme = c.getTextSafe(2).trim(),
                                    transliteration = c.getTextSafe(3).trim(),
                                    shortDefinition = c.getTextSafe(4).trim(),
                                    rawDefinition = c.getTextSafe(1)
                                )
                                byKey[rawKey] = DictionaryTopicItem(
                                    topic = topic,
                                    preview = preview,
                                    isStrongs = true
                                )
                            }
                        }
                        topKeys.forEach { k -> byKey[k]?.let { out.add(it) } }
                    }
                    return@read
                }

                val cursor = if (trimmed.isEmpty()) {
                    db.rawQuery(
                        "SELECT $selectCols FROM $qTable ORDER BY $qTopic LIMIT CAST(? AS INTEGER)",
                        arrayOf(safeLimit.toString())
                    )
                } else {
                    // Fast path for Strong's number search (e.g. "G2384" or "2384") inside a Strong's dictionary
                    val compactQ = trimmed.replace(" ", "").replace("-", "")
                    val isStrongCodeQuery = mod.isStrongsDictionary && (
                        STRONG_TOPIC_REGEX.matches(compactQ) ||
                            Regex("""^\d{1,5}$""").matches(compactQ)
                        )
                    if (isStrongCodeQuery) {
                        val directCandidates = LinkedHashSet<String>()
                        if (Regex("""^\d{1,5}$""").matches(compactQ)) {
                            directCandidates.addAll(buildTopicLookupCandidates("G$compactQ"))
                            directCandidates.addAll(buildTopicLookupCandidates("H$compactQ"))
                            directCandidates.add(compactQ)
                            directCandidates.add(compactQ.padStart(4, '0'))
                        } else {
                            directCandidates.addAll(buildTopicLookupCandidates(compactQ))
                        }
                        val ph = directCandidates.joinToString(",") { "?" }
                        db.rawQuery(
                            "SELECT $selectCols FROM $qTable WHERE $qTopic IN ($ph) LIMIT CAST(? AS INTEGER)",
                            (directCandidates.toList() + safeLimit.toString()).toTypedArray()
                        ).use { c ->
                            while (c.moveToNext()) {
                                val topic = c.getTextSafe(0).trim()
                                if (topic.isEmpty()) continue
                                val preview = composeTopicPreview(
                                    lexeme = c.getTextSafe(2).trim(),
                                    transliteration = c.getTextSafe(3).trim(),
                                    shortDefinition = c.getTextSafe(4).trim(),
                                    rawDefinition = c.getTextSafe(1)
                                )
                                out.add(DictionaryTopicItem(topic = topic, preview = preview, isStrongs = true))
                            }
                        }
                        if (out.isNotEmpty()) {
                            out.sortWith(
                                compareBy<DictionaryTopicItem> { strongNaturalSortKey(it.topic).first }
                                    .thenBy { strongNaturalSortKey(it.topic).second }
                            )
                            return@read
                        }
                    }

                    // Build German case variants so SQLite LIKE matches umlauts (ä/Ä, ö/Ö, ü/Ü) too!
                    val variants = LinkedHashSet<String>().apply {
                        add(trimmed)
                        add(trimmed.lowercase(Locale.GERMAN))
                        add(trimmed.uppercase(Locale.GERMAN))
                        add(trimmed.replaceFirstChar { it.titlecase(Locale.GERMAN) })
                    }.toList()

                    val searchableCols = buildList {
                        add(qTopic)
                        schema.colShortDef?.let { add(quoteIdent(it)) }
                        schema.colTransliteration?.let { add(quoteIdent(it)) }
                        schema.colLexeme?.let { add(quoteIdent(it)) }
                    }
                    val whereParts = mutableListOf<String>()
                    val args = mutableListOf<String>()
                    for (colExpr in searchableCols) {
                        for (v in variants) {
                            whereParts.add("$colExpr LIKE ?")
                            args.add("%$v%")
                        }
                    }
                    args.add(trimmed)
                    args.add("$trimmed%")
                    args.add(safeLimit.toString())
                    db.rawQuery(
                        """
                        SELECT $selectCols
                        FROM $qTable
                        WHERE ${whereParts.joinToString(" OR ")}
                        ORDER BY
                            CASE WHEN lower($qTopic) = lower(?) THEN 0
                                 WHEN lower($qTopic) LIKE lower(?) THEN 1
                                 ELSE 2 END,
                            $qTopic COLLATE NOCASE
                        LIMIT CAST(? AS INTEGER)
                        """.trimIndent(),
                        args.toTypedArray()
                    )
                }
                cursor.use { c ->
                    while (c.moveToNext()) {
                        val topic = c.getTextSafe(0).trim()
                        if (topic.isEmpty()) continue
                        val rawDef = c.getTextSafe(1)
                        val lexeme = c.getTextSafe(2).trim()
                        val translit = c.getTextSafe(3).trim()
                        val shortDef = c.getTextSafe(4).trim()
                        val preview = composeTopicPreview(lexeme, translit, shortDef, rawDef)
                        out.add(
                            DictionaryTopicItem(
                                topic = topic,
                                preview = preview,
                                isStrongs = mod.isStrongsDictionary || STRONG_TOPIC_REGEX.matches(topic)
                            )
                        )
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "listDictionaryTopics failed for ${mod.fileName}: ${err.message}")
            }
        }
        out
    }

    private fun cursorToDictionaryEntry(
        c: Cursor,
        mod: SqliteDictionaryModule,
        forceStrongs: Boolean = false
    ): DictionaryEntry? {
        val matchedTopic = c.getTextSafe(0).trim()
        if (matchedTopic.isEmpty()) return null
        val def = c.getTextSafe(1).trim()
        val lexeme = c.getTextSafe(2).trim()
        val translit = c.getTextSafe(3).trim()
        val pron = c.getTextSafe(4).trim()
        val shortDef = c.getTextSafe(5).trim()
        // Accept any entry that has content in definition OR short_definition OR lexeme/transliteration/pronunciation!
        if (def.isEmpty() && shortDef.isEmpty() && lexeme.isEmpty() && translit.isEmpty() && pron.isEmpty()) {
            return null
        }
        return DictionaryEntry(
            moduleFileName = mod.fileName,
            moduleShortBadge = mod.shortBadge,
            topic = matchedTopic,
            rawHtml = def,
            isStrongs = forceStrongs || mod.isStrongsDictionary || STRONG_TOPIC_REGEX.matches(matchedTopic),
            lexeme = lexeme,
            transliteration = translit,
            pronunciation = pron,
            shortDefinition = shortDef
        )
    }

    /**
     * Index-backed B-tree range prefix helper: `col >= prefix AND col < prefix + '\uFFFF'`.
     * Executes in O(log N) on indexed `topic` columns instead of O(N) full-table `LIKE` scans!
     */
    private fun queryByIndexedPrefix(
        db: SQLiteDatabase,
        qTable: String,
        qTopic: String,
        selectCols: String,
        prefixes: List<String>,
        mod: SqliteDictionaryModule,
        forceStrongs: Boolean = false
    ): DictionaryEntry? {
        if (prefixes.isEmpty()) return null
        val whereParts = mutableListOf<String>()
        val args = mutableListOf<String>()
        for (p in prefixes) {
            whereParts.add("($qTopic >= ? AND $qTopic < ?)")
            args.add(p)
            args.add("$p\uFFFF")
        }
        return runCatching {
            db.rawQuery(
                "SELECT $selectCols FROM $qTable WHERE ${whereParts.joinToString(" OR ")} LIMIT 1",
                args.toTypedArray()
            ).use { c ->
                if (c.moveToFirst()) cursorToDictionaryEntry(c, mod, forceStrongs = forceStrongs) else null
            }
        }.getOrNull()
    }

    /**
     * Looks up a topic (or Strong's code like `G3056` / `G03056` / `H430`) inside a specific dictionary module.
     * Uses purely B-tree index-backed queries (sub-millisecond on 15,000+ row MyBibleZone SQLite3 modules).
     */
    suspend fun lookupDictionaryEntry(
        moduleFileName: String,
        topic: String
    ): DictionaryEntry? = withContext(Dispatchers.IO) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) return@withContext null
        val cacheKey = "$moduleFileName|${cleanTopic.lowercase(Locale.ROOT)}"
        dictionaryEntryCache.get(cacheKey)?.let { return@withContext it }

        val modules = _dictionaryModules.value.ifEmpty { refreshDictionariesSync() }
        val mod = modules.firstOrNull { it.fileName.equals(moduleFileName, ignoreCase = true) }
            ?: return@withContext null

        val candidates = buildTopicLookupCandidates(cleanTopic)
        val strongParsed = Regex("""^([GH])0*(\d{1,5})([a-zA-Z]?)$""", RegexOption.IGNORE_CASE)
            .matchEntire(cleanTopic.replace(" ", "").replace("-", ""))
        val primaryHeadword = extractPrimaryHeadword(cleanTopic)
        var found: DictionaryEntry? = null
        rwLock.read {
            val db = getOrOpenDictionaryDb(mod.fileName) ?: return@read
            val schema = getDictionarySchema(mod.fileName, db) ?: return@read
            val qTable = quoteIdent(schema.tableName)
            val qTopic = quoteIdent(schema.colTopic)
            val selectCols = schema.entrySelectCols()
            val placeholders = candidates.joinToString(",") { "?" }
            runCatching {
                // Tier 1: Fast B-tree indexed exact match (uses PRIMARY KEY or UNIQUE INDEX on topic directly — < 1ms)
                db.rawQuery(
                    "SELECT $selectCols FROM $qTable WHERE $qTopic IN ($placeholders) LIMIT 1",
                    candidates.toTypedArray()
                ).use { c ->
                    if (c.moveToFirst()) {
                        found = cursorToDictionaryEntry(c, mod)
                    }
                }

                // Tier 2: Indexed prefix / fallback queries (strictly scoped by dictionary type so we NEVER full-scan!)
                if (found == null && strongParsed != null) {
                    // Only run Strong's fallbacks against Strong's dictionaries
                    if (mod.isStrongsDictionary) {
                        val prefix = strongParsed.groupValues[1].uppercase(Locale.ROOT)
                        val digits = strongParsed.groupValues[2]
                        val suffix = strongParsed.groupValues[3]
                        val forms = linkedSetOf(
                            "$prefix$digits$suffix",
                            "$prefix${digits.padStart(3, '0')}$suffix",
                            "$prefix${digits.padStart(4, '0')}$suffix",
                            "$prefix${digits.padStart(5, '0')}$suffix"
                        )
                        val prefixTargets = forms.flatMap { f -> listOf("$f ", "$f,", "$f(", "$f-") }
                        found = queryByIndexedPrefix(db, qTable, qTopic, selectCols, prefixTargets, mod, forceStrongs = true)

                        // Tier 3: Indexed bare-numeric Strong's fallback (for single-testament DBs storing "1" / "0001")
                        if (found == null) {
                            val bareCandidates = buildStrongBareNumericCandidates(cleanTopic)
                            if (bareCandidates.isNotEmpty()) {
                                val barePh = bareCandidates.joinToString(",") { "?" }
                                db.rawQuery(
                                    "SELECT $selectCols FROM $qTable WHERE $qTopic IN ($barePh) LIMIT 1",
                                    bareCandidates.toTypedArray()
                                ).use { c ->
                                    if (c.moveToFirst()) {
                                        found = cursorToDictionaryEntry(c, mod, forceStrongs = true)
                                    }
                                }
                            }
                        }
                    }
                } else if (found == null && !mod.isStrongsDictionary && primaryHeadword.length >= 2) {
                    // Indexed B-tree prefix match for compound headwords like "Heilig, Heiligkeit" or "Abend (m.)"
                    val hwVariants = linkedSetOf(
                        primaryHeadword,
                        primaryHeadword.replaceFirstChar { it.titlecase(Locale.GERMAN) },
                        primaryHeadword.uppercase(Locale.GERMAN),
                        primaryHeadword.lowercase(Locale.GERMAN)
                    )
                    val prefixTargets = hwVariants.flatMap { hw ->
                        listOf("$hw,", "$hw (", "$hw;", "$hw /", "$hw -", "$hw:")
                    }
                    found = queryByIndexedPrefix(db, qTable, qTopic, selectCols, prefixTargets, mod)
                }
            }.onFailure { err ->
                Log.w(TAG, "lookupDictionaryEntry failed for ${mod.fileName}: ${err.message}")
            }
        }
        found?.let { dictionaryEntryCache.put(cacheKey, it) }
        found
    }

    /**
     * Finds matching entries for [topic] (including Strong's variants) across installed dictionaries,
     * enabling 1-tap dictionary switching and side-by-side comparison.
     */
    suspend fun findTopicAcrossDictionaries(
        topic: String,
        preferStrongs: Boolean = false
    ): List<DictionaryEntry> = withContext(Dispatchers.IO) {
        val modules = _dictionaryModules.value.ifEmpty { refreshDictionariesSync() }
        val compact = topic.trim().replace(" ", "").replace("-", "")
        val isStrongQuery = STRONG_TOPIC_REGEX.matches(compact)
        val targets = when {
            isStrongQuery -> {
                val strongsOnly = modules.filter { it.isStrongsDictionary }
                if (strongsOnly.isNotEmpty()) strongsOnly else modules
            }
            preferStrongs -> modules.sortedByDescending { it.isStrongsDictionary }
            else -> modules
        }
        targets.mapNotNull { mod ->
            lookupDictionaryEntry(mod.fileName, topic)
        }
    }

    /**
     * Finds cognate Strong's numbers (via indexed 2-step lookup on `cognate_strong_numbers`),
     * similar & neighboring entries in the same dictionary (sub-millisecond B-tree indexed).
     */
    suspend fun findSimilarTopics(
        moduleFileName: String,
        currentTopic: String,
        limit: Int = 12
    ): List<DictionaryTopicItem> = withContext(Dispatchers.IO) {
        val modules = _dictionaryModules.value.ifEmpty { refreshDictionariesSync() }
        val mod = modules.firstOrNull { it.fileName.equals(moduleFileName, ignoreCase = true) }
            ?: return@withContext emptyList()
        val trimmed = currentTopic.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val safeLimit = limit.coerceIn(1, 40)

        val result = LinkedHashMap<String, DictionaryTopicItem>()
        rwLock.read {
            val db = getOrOpenDictionaryDb(mod.fileName) ?: return@read
            val schema = getDictionarySchema(mod.fileName, db) ?: return@read
            val qTable = quoteIdent(schema.tableName)
            val qTopic = quoteIdent(schema.colTopic)
            val selectCols = schema.previewSelectCols()

            val strongMatch = Regex("""^([GH])0*(\d+)([a-zA-Z]?)$""", RegexOption.IGNORE_CASE)
                .matchEntire(trimmed.replace(" ", "").replace("-", ""))

            // 1a. Pure index-backed 2-step lookup on `cognate_strong_numbers` (NO O(N^2) self-join!)
            if (strongMatch != null && schema.hasCognatesTable) {
                val qCog = quoteIdent(schema.cognatesTable!!)
                val qGrp = quoteIdent(schema.cognatesColGroup!!)
                val qStr = quoteIdent(schema.cognatesColStrong!!)
                val selfCandidates = buildTopicLookupCandidates(trimmed)
                val selfPh = selfCandidates.joinToString(",") { "?" }
                val selfLowerSet = selfCandidates.map { it.lowercase(Locale.ROOT) }.toHashSet()

                // Step A: Uses `cognate_strong_numbers_number` index directly (< 0.5ms)
                val groupNumericIds = LinkedHashSet<Long>()
                val groupTextIds = LinkedHashSet<String>()
                runCatching {
                    db.rawQuery(
                        "SELECT DISTINCT $qGrp FROM $qCog WHERE $qStr IN ($selfPh) LIMIT 5",
                        selfCandidates.toTypedArray()
                    ).use { c ->
                        while (c.moveToNext()) {
                            val raw = c.getTextSafe(0).trim()
                            if (raw.isEmpty()) continue
                            val asLong = raw.toLongOrNull()
                            if (asLong != null) groupNumericIds.add(asLong) else groupTextIds.add(raw)
                        }
                    }
                }

                // Step B: Uses `cognate_strong_numbers_group` index directly (< 0.5ms)
                val cognateCodes = LinkedHashSet<String>()
                if (groupNumericIds.isNotEmpty()) {
                    val inClause = groupNumericIds.joinToString(",") { it.toString() }
                    runCatching {
                        db.rawQuery(
                            "SELECT DISTINCT $qStr FROM $qCog WHERE $qGrp IN ($inClause) LIMIT 24",
                            null
                        ).use { c ->
                            while (c.moveToNext()) {
                                val code = c.getTextSafe(0).trim()
                                if (code.isNotEmpty() && code.lowercase(Locale.ROOT) !in selfLowerSet) {
                                    cognateCodes.add(code)
                                }
                            }
                        }
                    }
                }
                if (groupTextIds.isNotEmpty() && cognateCodes.size < 24) {
                    val gPh = groupTextIds.joinToString(",") { "?" }
                    runCatching {
                        db.rawQuery(
                            "SELECT DISTINCT $qStr FROM $qCog WHERE $qGrp IN ($gPh) LIMIT 24",
                            groupTextIds.toTypedArray()
                        ).use { c ->
                            while (c.moveToNext()) {
                                val code = c.getTextSafe(0).trim()
                                if (code.isNotEmpty() && code.lowercase(Locale.ROOT) !in selfLowerSet) {
                                    cognateCodes.add(code)
                                }
                            }
                        }
                    }
                }

                if (cognateCodes.isNotEmpty()) {
                    val expanded = cognateCodes.flatMap { buildTopicLookupCandidates(it) }.distinct()
                    val ph = expanded.joinToString(",") { "?" }
                    runCatching {
                        db.rawQuery(
                            "SELECT $selectCols FROM $qTable WHERE $qTopic IN ($ph)",
                            expanded.toTypedArray()
                        ).use { c ->
                            while (c.moveToNext()) {
                                val t = c.getTextSafe(0).trim()
                                if (t.isNotEmpty() && t.lowercase(Locale.ROOT) !in selfLowerSet) {
                                    val preview = composeTopicPreview(
                                        lexeme = c.getTextSafe(2).trim(),
                                        transliteration = c.getTextSafe(3).trim(),
                                        shortDefinition = c.getTextSafe(4).trim(),
                                        rawDefinition = c.getTextSafe(1)
                                    )
                                    val taggedPreview = if (preview.isNotBlank()) "Wortfamilie · $preview" else "Wortfamilie"
                                    result.putIfAbsent(
                                        t.lowercase(Locale.ROOT),
                                        DictionaryTopicItem(topic = t, preview = taggedPreview, isStrongs = true)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1b. Indexed lookup of numerically adjacent Strong's entries (< 0.5ms)
            if (strongMatch != null && result.size < safeLimit) {
                val prefix = strongMatch.groupValues[1].uppercase(Locale.ROOT)
                val prefixLower = prefix.lowercase(Locale.ROOT)
                val num = strongMatch.groupValues[2].toIntOrNull() ?: 0
                val low = (num - 4).coerceAtLeast(1)
                val high = low + safeLimit + 6
                val neighborNums = (low..high).filter { it != num }
                val candidates = neighborNums.flatMap { target ->
                    val s = target.toString()
                    listOf(
                        "$prefix$s",
                        "$prefix${s.padStart(3, '0')}",
                        "$prefix${s.padStart(4, '0')}",
                        "$prefix${s.padStart(5, '0')}",
                        "$prefixLower$s",
                        "$prefixLower${s.padStart(4, '0')}"
                    )
                }.distinct()
                if (candidates.isNotEmpty()) {
                    val ph = candidates.joinToString(",") { "?" }
                    val foundStrongs = mutableListOf<Pair<Int, DictionaryTopicItem>>()
                    runCatching {
                        db.rawQuery(
                            "SELECT $selectCols FROM $qTable WHERE $qTopic IN ($ph)",
                            candidates.toTypedArray()
                        ).use { c ->
                            while (c.moveToNext()) {
                                val t = c.getTextSafe(0).trim()
                                val m = Regex("""^[GH]0*(\d+)""", RegexOption.IGNORE_CASE).find(t)
                                val parsedNum = m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
                                if (t.isNotEmpty() && !t.equals(trimmed, true)) {
                                    foundStrongs.add(
                                        parsedNum to DictionaryTopicItem(
                                            topic = t,
                                            preview = composeTopicPreview(
                                                lexeme = c.getTextSafe(2).trim(),
                                                transliteration = c.getTextSafe(3).trim(),
                                                shortDefinition = c.getTextSafe(4).trim(),
                                                rawDefinition = c.getTextSafe(1)
                                            ),
                                            isStrongs = true
                                        )
                                    )
                                }
                            }
                        }
                    }
                    foundStrongs
                        .sortedWith(compareBy<Pair<Int, DictionaryTopicItem>> { it.first }.thenBy { it.second.topic })
                        .forEach { (_, item) ->
                            result.putIfAbsent(item.topic.lowercase(Locale.ROOT), item)
                        }
                }
                if (result.isNotEmpty()) {
                    return@read
                }
            }

            // 2. Shared word prefix / stem matches (e.g. "Gnade" -> "Gnadenbund", "Gnadengabe")
            val headword = extractPrimaryHeadword(trimmed)
            val stem = headword.take(4)
            if (stem.length >= 3 && result.size < safeLimit) {
                val stemVariants = linkedSetOf(
                    stem,
                    stem.lowercase(Locale.GERMAN),
                    stem.replaceFirstChar { it.titlecase(Locale.GERMAN) }
                ).toList()
                val likeClause = stemVariants.joinToString(" OR ") { "$qTopic LIKE ? COLLATE NOCASE" }
                val args = stemVariants.map { "$it%" } + listOf(trimmed, (safeLimit - result.size).toString())
                runCatching {
                    db.rawQuery(
                        "SELECT $selectCols FROM $qTable WHERE ($likeClause) AND lower($qTopic) != lower(?) ORDER BY $qTopic COLLATE NOCASE LIMIT CAST(? AS INTEGER)",
                        args.toTypedArray()
                    ).use { c ->
                        while (c.moveToNext()) {
                            val t = c.getTextSafe(0).trim()
                            if (t.isNotEmpty()) {
                                result.putIfAbsent(
                                    t.lowercase(Locale.ROOT),
                                    DictionaryTopicItem(
                                        topic = t,
                                        preview = composeTopicPreview(
                                            lexeme = c.getTextSafe(2).trim(),
                                            transliteration = c.getTextSafe(3).trim(),
                                            shortDefinition = c.getTextSafe(4).trim(),
                                            rawDefinition = c.getTextSafe(1)
                                        ),
                                        isStrongs = mod.isStrongsDictionary || STRONG_TOPIC_REGEX.matches(t)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 3. Alphabetical next entries
            if (result.size < safeLimit) {
                runCatching {
                    db.rawQuery(
                        "SELECT $selectCols FROM $qTable WHERE $qTopic > ? COLLATE NOCASE ORDER BY $qTopic COLLATE NOCASE LIMIT CAST(? AS INTEGER)",
                        arrayOf(trimmed, (safeLimit - result.size).toString())
                    ).use { c ->
                        while (c.moveToNext()) {
                            val t = c.getTextSafe(0).trim()
                            if (t.isNotEmpty() && !t.equals(trimmed, true)) {
                                result.putIfAbsent(
                                    t.lowercase(Locale.ROOT),
                                    DictionaryTopicItem(
                                        topic = t,
                                        preview = composeTopicPreview(
                                            lexeme = c.getTextSafe(2).trim(),
                                            transliteration = c.getTextSafe(3).trim(),
                                            shortDefinition = c.getTextSafe(4).trim(),
                                            rawDefinition = c.getTextSafe(1)
                                        ),
                                        isStrongs = mod.isStrongsDictionary || STRONG_TOPIC_REGEX.matches(t)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
        result.values.take(safeLimit)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // INTERNAL INSPECTION, BOOK MAPPING & SQLITE HANDLES
    // ─────────────────────────────────────────────────────────────────────────

    private fun openSqliteSafe(file: File): SQLiteDatabase? {
        if (!file.exists() || !file.isFile || file.length() < 16L) return null
        val readOnly = runCatching {
            SQLiteDatabase.openDatabase(
                file.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            )
        }.getOrNull()
        if (readOnly != null) return readOnly

        // Fallback for WAL-mode SQLite files without -shm sidecar
        return runCatching {
            SQLiteDatabase.openDatabase(
                file.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            )
        }.onFailure { err ->
            Log.w(TAG, "Could not open SQLite file ${file.name}: ${err.message}")
        }.getOrNull()
    }

    private fun validateSqliteHeaderOrThrow(file: File) {
        if (!file.exists() || file.length() < 16L) {
            error("Die Datei ist leer oder unvollständig.")
        }
        val header = ByteArray(16)
        FileInputStream(file).use { input ->
            val read = input.read(header)
            if (read < 16) error("Die Datei ist zu klein für eine SQLite3-Datenbank.")
        }
        val magic = String(header, Charsets.US_ASCII)
        if (magic.startsWith("SQLite format 3")) return
        if (header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()) {
            error("Die Datei ist ein ZIP-Archiv – bitte zuerst entpacken und die SQLite3-Datei importieren.")
        }
        if (header[0] == 0x1F.toByte() && header[1] == 0x8B.toByte()) {
            error("Die Datei ist GZIP-komprimiert – bitte zuerst entpacken und die SQLite3-Datei importieren.")
        }
        error("Keine gültige SQLite3-Datei (Header ungültig).")
    }

    private fun getOrOpenCommentaryDb(fileName: String): SQLiteDatabase? {
        val file = synchronized(dbLock) {
            commentaryFileMap[fileName]
                ?: commentaryFileMap.entries.firstOrNull { it.key.equals(fileName, true) }?.value
        } ?: File(commentariesDir, BibleLibraryManager.sanitizeFileName(fileName))
        if (!file.exists() || !file.isFile || file.length() == 0L) return null
        synchronized(dbLock) {
            openCommentaryDbs[fileName]?.let {
                if (it.db.isOpen && it.path == file.absolutePath) return it.db
                runCatching { it.db.close() }
                openCommentaryDbs.remove(fileName)
            }
            val opened = openSqliteSafe(file) ?: return null
            openCommentaryDbs[fileName] = OpenDbHandle(opened, file.absolutePath)
            return opened
        }
    }

    private fun getOrOpenDictionaryDb(fileName: String): SQLiteDatabase? {
        val file = synchronized(dbLock) {
            dictionaryFileMap[fileName]
                ?: dictionaryFileMap.entries.firstOrNull { it.key.equals(fileName, true) }?.value
        } ?: File(dictionariesDir, BibleLibraryManager.sanitizeFileName(fileName))
        if (!file.exists() || !file.isFile || file.length() == 0L) return null
        synchronized(dbLock) {
            openDictionaryDbs[fileName]?.let {
                if (it.db.isOpen && it.path == file.absolutePath) return it.db
                runCatching { it.db.close() }
                openDictionaryDbs.remove(fileName)
            }
            val opened = openSqliteSafe(file) ?: return null
            openDictionaryDbs[fileName] = OpenDbHandle(opened, file.absolutePath)
            return opened
        }
    }

    private fun getCommentarySchema(fileName: String, db: SQLiteDatabase): CommentarySchema? {
        synchronized(dbLock) {
            commentarySchemas[fileName]?.let { return it }
        }
        val schema = detectCommentarySchema(db) ?: return null
        synchronized(dbLock) { commentarySchemas[fileName] = schema }
        return schema
    }

    private fun getDictionarySchema(fileName: String, db: SQLiteDatabase): DictionarySchema? {
        synchronized(dbLock) {
            dictionarySchemas[fileName]?.let { return it }
        }
        val schema = detectDictionarySchema(db) ?: return null
        synchronized(dbLock) { dictionarySchemas[fileName] = schema }
        return schema
    }

    private fun detectCommentarySchema(db: SQLiteDatabase): CommentarySchema? {
        val table = runCatching {
            db.rawQuery(
                """
                SELECT name FROM sqlite_master
                WHERE type IN ('table', 'view')
                  AND lower(name) IN ('commentaries', 'commentary', 'comments')
                ORDER BY CASE WHEN type = 'table' THEN 0 ELSE 1 END,
                         CASE WHEN lower(name) = 'commentaries' THEN 0 ELSE 1 END
                LIMIT 1
                """.trimIndent(),
                null
            ).use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull() ?: return null

        val cols = readColumns(db, table)
        val colBook = cols.firstOrNull {
            it.equals("book_number", true) || it.equals("book", true) || it.equals("book_id", true)
        } ?: return null
        val colChFrom = cols.firstOrNull {
            it.equals("chapter_number_from", true) ||
                it.equals("chapter_from", true) ||
                it.equals("chapter", true) ||
                it.equals("chapter_begin", true)
        } ?: return null
        val colVFrom = cols.firstOrNull {
            it.equals("verse_number_from", true) ||
                it.equals("verse_from", true) ||
                it.equals("fromverse", true) ||
                it.equals("verse", true) ||
                it.equals("verse_begin", true)
        } ?: return null
        val colChTo = cols.firstOrNull {
            it.equals("chapter_number_to", true) || it.equals("chapter_to", true) || it.equals("chapter_end", true)
        }
        val colVTo = cols.firstOrNull {
            it.equals("verse_number_to", true) ||
                it.equals("verse_to", true) ||
                it.equals("toverse", true) ||
                it.equals("verse_end", true)
        }
        val colMarker = cols.firstOrNull {
            it.equals("marker", true) || it.equals("title", true) || it.equals("heading", true)
        }
        val colText = cols.firstOrNull {
            it.equals("text", true) || it.equals("data", true) || it.equals("commentary", true) || it.equals("content", true)
        } ?: return null

        // Load optional Books (book_number -> book 1..66) mapping table if present
        val idxToMod = HashMap<Int, Int>()
        val modToIdx = HashMap<Int, Int>()
        if (colBook.equals("book_number", true)) {
            runCatching {
                val booksTable = db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type IN ('table', 'view') AND lower(name) = 'books' LIMIT 1",
                    null
                ).use { if (it.moveToFirst()) it.getString(0) else null }
                if (booksTable != null) {
                    val bCols = readColumns(db, booksTable)
                    val bColNum = bCols.firstOrNull { it.equals("book_number", true) }
                    val bColBook = bCols.firstOrNull { it.equals("book", true) }
                    if (bColNum != null && bColBook != null) {
                        db.rawQuery(
                            "SELECT CAST(${quoteIdent(bColNum)} AS INTEGER), CAST(${quoteIdent(bColBook)} AS INTEGER) FROM ${quoteIdent(booksTable)}",
                            null
                        ).use { c ->
                            while (c.moveToNext()) {
                                val modNum = c.getIntSafe(0)
                                val bookIdx = c.getIntSafe(1)
                                if (modNum > 0 && bookIdx in 1..BibleParser.BOOKS.size) {
                                    idxToMod[bookIdx] = modNum
                                    modToIdx[modNum] = bookIdx
                                }
                            }
                        }
                    }
                }
            }
        }

        val maxBookNum = runCatching {
            db.rawQuery(
                "SELECT MAX(CAST(${quoteIdent(colBook)} AS INTEGER)) FROM ${quoteIdent(table)}",
                null
            ).use { if (it.moveToFirst()) it.getIntSafe(0) else 0 }
        }.getOrDefault(0)
        val usesSequential = idxToMod.isEmpty() && maxBookNum in 1..75

        return CommentarySchema(
            tableName = table,
            colBook = colBook,
            colChFrom = colChFrom,
            colVFrom = colVFrom,
            colChTo = colChTo,
            colVTo = colVTo,
            colMarker = colMarker,
            colText = colText,
            bookIndexToModuleNum = idxToMod,
            moduleNumToBookIndex = modToIdx,
            usesSequentialBookNumbers = usesSequential
        )
    }

    private fun resolveModuleBookNumbers(
        schema: CommentarySchema,
        bookInfo: com.example.domain.BibleBookInfo
    ): List<Int> {
        val canonicalIdx = bookInfo.index + 1 // 1..66
        val mapped = schema.bookIndexToModuleNum[canonicalIdx]
        if (mapped != null) return listOf(mapped)
        return if (schema.usesSequentialBookNumbers) {
            listOf(canonicalIdx)
        } else {
            listOf(bookInfo.myBibleNumber)
        }
    }

    private fun resolveCanonicalMyBibleNumber(schema: CommentarySchema, rawBookNum: Int): Int? {
        schema.moduleNumToBookIndex[rawBookNum]?.let { idx ->
            return BibleParser.BOOKS.getOrNull(idx - 1)?.myBibleNumber
        }
        if (schema.usesSequentialBookNumbers) {
            return BibleParser.BOOKS.getOrNull(rawBookNum - 1)?.myBibleNumber
        }
        return BibleParser.BOOK_BY_MYBIBLE_NUMBER[rawBookNum]?.myBibleNumber
            ?: BibleParser.BOOKS.getOrNull(rawBookNum - 1)?.myBibleNumber
    }

    private fun detectDictionarySchema(db: SQLiteDatabase): DictionarySchema? {
        val table = runCatching {
            db.rawQuery(
                """
                SELECT name FROM sqlite_master
                WHERE type IN ('table', 'view')
                  AND lower(name) IN (
                      'dictionary', 'dictionary_', 'dictionaries',
                      'lexicon', 'strongs', 'strong_numbers', 'entries', 'topics'
                  )
                ORDER BY CASE WHEN type = 'table' THEN 0 ELSE 1 END,
                         CASE WHEN lower(name) = 'dictionary' THEN 0
                              WHEN lower(name) = 'dictionary_' THEN 1
                              ELSE 2 END
                LIMIT 1
                """.trimIndent(),
                null
            ).use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull() ?: return null

        val cols = readColumns(db, table)
        val colTopic = cols.firstOrNull {
            it.equals("topic", true) ||
                it.equals("word", true) ||
                it.equals("term", true) ||
                it.equals("key", true) ||
                it.equals("title", true) ||
                it.equals("strong_number", true) ||
                it.equals("strong", true)
        } ?: return null
        val colDef = cols.firstOrNull {
            it.equals("definition", true) ||
                it.equals("data", true) ||
                it.equals("text", true) ||
                it.equals("content", true) ||
                it.equals("meaning", true) ||
                it.equals("description", true)
        }
        val colLexeme = cols.firstOrNull {
            it.equals("lexeme", true) ||
                it.equals("lemma", true) ||
                it.equals("original", true)
        }
        val colTranslit = cols.firstOrNull {
            it.equals("transliteration", true) ||
                it.equals("translit", true) ||
                it.equals("transcription", true)
        }
        val colPron = cols.firstOrNull {
            it.equals("pronunciation", true) ||
                it.equals("phonetic", true)
        }
        val colShortDef = cols.firstOrNull {
            it.equals("short_definition", true) ||
                it.equals("short_def", true) ||
                it.equals("gloss", true) ||
                it.equals("summary", true)
        }
        // Require at least one content column (definition, short_definition, or lexeme)
        if (colDef == null && colShortDef == null && colLexeme == null) return null

        // Detect optional MyBibleZone auxiliary tables (cognate_strong_numbers, morphology_indications)
        val cognatesTable = runCatching {
            db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type IN ('table', 'view') AND lower(name) = 'cognate_strong_numbers' LIMIT 1",
                null
            ).use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()
        var cogGroup: String? = null
        var cogStrong: String? = null
        if (cognatesTable != null) {
            val cogCols = readColumns(db, cognatesTable)
            cogGroup = cogCols.firstOrNull { it.equals("group_id", true) || it.equals("group", true) }
            cogStrong = cogCols.firstOrNull { it.equals("strong_number", true) || it.equals("strong", true) || it.equals("topic", true) }
        }
        val morphologyTable = runCatching {
            db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type IN ('table', 'view') AND lower(name) = 'morphology_indications' LIMIT 1",
                null
            ).use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()

        return DictionarySchema(
            tableName = table,
            colTopic = colTopic,
            colDef = colDef,
            colLexeme = colLexeme,
            colTransliteration = colTranslit,
            colPronunciation = colPron,
            colShortDef = colShortDef,
            cognatesTable = cognatesTable,
            cognatesColGroup = cogGroup,
            cognatesColStrong = cogStrong,
            morphologyTable = morphologyTable
        )
    }

    private fun readColumns(db: SQLiteDatabase, table: String): List<String> {
        val list = mutableListOf<String>()
        runCatching {
            db.rawQuery("PRAGMA table_info(${quoteIdent(table)})", null).use { c ->
                val nameIdx = c.getColumnIndex("name")
                while (c.moveToNext()) {
                    if (nameIdx >= 0) c.getString(nameIdx)?.let { list.add(it) }
                }
            }
        }
        return list
    }

    private fun inspectCommentaryModule(file: File, overrideFileName: String? = null): SqliteCommentaryModule? {
        if (!file.exists() || !file.isFile || file.length() < 16L) return null
        val db = openSqliteSafe(file) ?: return null
        return try {
            val schema = detectCommentarySchema(db) ?: return null
            val count = runCatching {
                db.rawQuery("SELECT COUNT(*) FROM ${quoteIdent(schema.tableName)}", null).use {
                    if (it.moveToFirst()) it.getIntSafe(0) else 0
                }
            }.getOrDefault(0)
            if (count <= 0) return null

            val fileName = overrideFileName ?: file.name
            val info = readModuleMetadata(db)
            val resolvedShort = BibleLibraryManager.normalizeShortName(
                raw = info.abbreviation.ifBlank { info.shortName },
                fallbackStem = fileName
            )
            SqliteCommentaryModule(
                fileName = fileName,
                abbreviation = resolvedShort,
                displayName = info.description.ifBlank { resolvedShort },
                fileSizeBytes = file.length(),
                lastModified = file.lastModified(),
                entryCount = count
            )
        } finally {
            runCatching { db.close() }
        }
    }

    private fun inspectDictionaryModule(file: File, overrideFileName: String? = null): SqliteDictionaryModule? {
        if (!file.exists() || !file.isFile || file.length() < 16L) return null
        val db = openSqliteSafe(file) ?: return null
        return try {
            val schema = detectDictionarySchema(db) ?: return null
            val count = runCatching {
                db.rawQuery("SELECT COUNT(*) FROM ${quoteIdent(schema.tableName)}", null).use {
                    if (it.moveToFirst()) it.getIntSafe(0) else 0
                }
            }.getOrDefault(0)
            if (count <= 0) return null

            val fileName = overrideFileName ?: file.name
            val info = readModuleMetadata(db)
            // Strong's detection checks metadata, MyBibleZone cognate_strong_numbers table, indexed probes & bounded GLOB
            var isStrongs = info.isStrongs || schema.hasCognatesTable
            if (!isStrongs) {
                val qTable = quoteIdent(schema.tableName)
                val qTopic = quoteIdent(schema.colTopic)
                val directProbeHit = runCatching {
                    db.rawQuery(
                        """
                        SELECT 1 FROM $qTable
                        WHERE TRIM(CAST($qTopic AS TEXT)) COLLATE NOCASE IN (
                            'G1','G01','G001','G0001','G00001',
                            'G3056','G03056','H1','H01','H001','H0001','H00001','H430','H0430',
                            'G 1','G 0001','H 1','H 0001'
                        )
                        OR TRIM(CAST($qTopic AS TEXT)) LIKE 'G1 %' COLLATE NOCASE
                        OR TRIM(CAST($qTopic AS TEXT)) LIKE 'G0001 %' COLLATE NOCASE
                        OR TRIM(CAST($qTopic AS TEXT)) LIKE 'H1 %' COLLATE NOCASE
                        OR TRIM(CAST($qTopic AS TEXT)) LIKE 'H0001 %' COLLATE NOCASE
                        LIMIT 1
                        """.trimIndent(),
                        null
                    ).use { it.moveToFirst() }
                }.getOrDefault(false)

                val globProbeHit = if (directProbeHit) true else runCatching {
                    db.rawQuery(
                        "SELECT COUNT(*) FROM (SELECT 1 FROM $qTable WHERE UPPER(TRIM(CAST($qTopic AS TEXT))) GLOB '[GH][0-9]*' LIMIT 5)",
                        null
                    ).use { if (it.moveToFirst()) it.getIntSafe(0) >= 3 else false }
                }.getOrDefault(false)

                isStrongs = globProbeHit || runCatching {
                    var strongHits = 0
                    var total = 0
                    db.rawQuery("SELECT $qTopic FROM $qTable LIMIT 30", null).use { c ->
                        while (c.moveToNext()) {
                            total++
                            val t = c.getTextSafe(0).trim()
                            val leading = t.substringBefore(' ').substringBefore(',').substringBefore('-')
                            if (STRONG_TOPIC_REGEX.matches(t) || STRONG_TOPIC_REGEX.matches(leading)) {
                                strongHits++
                            }
                        }
                    }
                    total > 0 && strongHits * 3 >= total
                }.getOrDefault(false)
            }
            val resolvedShort = BibleLibraryManager.normalizeShortName(
                raw = info.abbreviation.ifBlank { info.shortName },
                fallbackStem = fileName
            )
            SqliteDictionaryModule(
                fileName = fileName,
                abbreviation = resolvedShort,
                displayName = info.description.ifBlank { resolvedShort },
                isStrongsDictionary = isStrongs,
                fileSizeBytes = file.length(),
                lastModified = file.lastModified(),
                entryCount = count
            )
        } finally {
            runCatching { db.close() }
        }
    }

    private data class ModuleInfoMeta(
        val abbreviation: String = "",
        val shortName: String = "",
        val description: String = "",
        val isStrongs: Boolean = false
    )

    private fun isTruthyFlag(v: String): Boolean {
        val norm = v.trim().lowercase(Locale.ROOT)
        return norm == "true" || norm == "1" || norm == "yes" || norm == "t" || norm == "y"
    }

    /**
     * Reads metadata from BOTH MyBible `info(name, value)` table AND MySword/hybrid `Details` view/table
     * (e.g. `title`, `abbreviation`, `strong`), regardless of identifier quoting or column name casing.
     */
    private fun readModuleMetadata(db: SQLiteDatabase): ModuleInfoMeta {
        var abbreviation = ""
        var shortName = ""
        var description = ""
        var isStrongs = false

        // 1. Standard MyBible `info` table
        runCatching {
            val infoTable = db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type IN ('table', 'view') AND lower(name) = 'info' LIMIT 1",
                null
            ).use { if (it.moveToFirst()) it.getString(0) else null }
            if (infoTable != null) {
                val iCols = readColumns(db, infoTable)
                val colKey = iCols.firstOrNull { it.equals("name", true) || it.equals("key", true) } ?: iCols.getOrNull(0)
                val colVal = iCols.firstOrNull { it.equals("value", true) || it.equals("val", true) } ?: iCols.getOrNull(1)
                if (colKey != null && colVal != null) {
                    db.rawQuery("SELECT ${quoteIdent(colKey)}, ${quoteIdent(colVal)} FROM ${quoteIdent(infoTable)}", null).use { c ->
                        while (c.moveToNext()) {
                            val k = c.getTextSafe(0).trim().lowercase(Locale.ROOT)
                            val v = c.getTextSafe(1).trim()
                            if (k.isEmpty() || v.isBlank()) continue
                            when (k) {
                                "abbreviation", "abbr" -> if (abbreviation.isBlank()) abbreviation = v
                                "short_name", "shortname" -> if (shortName.isBlank()) shortName = v
                                "description", "title" -> if (description.isBlank()) description = v.take(72)
                                "is_strong", "is_strongs", "is_strong_numbers",
                                "strong", "strong_numbers", "strongs", "strong_dictionary" -> {
                                    if (isTruthyFlag(v)) isStrongs = true
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Hybrid MySword/MyBible `Details` view/table (e.g. `title`, `abbreviation`, `strong`)
        runCatching {
            val detailsTable = db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type IN ('table', 'view') AND lower(name) = 'details' LIMIT 1",
                null
            ).use { if (it.moveToFirst()) it.getString(0) else null }
            if (detailsTable != null) {
                db.rawQuery("SELECT * FROM ${quoteIdent(detailsTable)} LIMIT 1", null).use { c ->
                    if (c.moveToFirst()) {
                        for (i in 0 until c.columnCount) {
                            val col = c.getColumnName(i)?.trim()?.lowercase(Locale.ROOT) ?: continue
                            val v = c.getTextSafe(i).trim()
                            if (v.isBlank()) continue
                            when (col) {
                                "abbreviation", "abbr" -> if (abbreviation.isBlank()) abbreviation = v
                                "short_name", "shortname" -> if (shortName.isBlank()) shortName = v
                                "title", "description" -> if (description.isBlank()) description = v.take(72)
                                "strong", "is_strong", "is_strongs", "strongs", "strong_numbers" -> {
                                    if (isTruthyFlag(v)) isStrongs = true
                                }
                            }
                        }
                    }
                }
            }
        }

        return ModuleInfoMeta(abbreviation, shortName, description, isStrongs)
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.trim()?.takeIf { it.isNotBlank() } else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

    private fun normalizeResourceFileName(raw: String, fallbackSuffix: String): String {
        val safe = BibleLibraryManager.sanitizeFileName(raw)
        return if (BibleLibraryManager.isSupportedBibleFileName(safe)) {
            safe
        } else {
            "$safe$fallbackSuffix"
        }
    }

    companion object {
        private const val TAG = "BibleResourcesManager"
        const val COMMENTARIES_FOLDER_NAME = "Kommentare"
        const val DICTIONARIES_FOLDER_NAME = "Wörterbücher"

        val STRONG_TOPIC_REGEX = Regex("""^[GH]\d{1,5}[a-zA-Z]?$""", RegexOption.IGNORE_CASE)
        private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
        private val WS_REGEX = Regex("""\s+""")

        private fun quoteIdent(ident: String): String = "\"${ident.replace("\"", "\"\"")}\""

        private fun Cursor.getTextSafe(colIdx: Int): String {
            if (colIdx < 0 || isNull(colIdx)) return ""
            return when (getType(colIdx)) {
                Cursor.FIELD_TYPE_STRING -> getString(colIdx).orEmpty()
                Cursor.FIELD_TYPE_BLOB -> runCatching { String(getBlob(colIdx), Charsets.UTF_8) }.getOrDefault("")
                Cursor.FIELD_TYPE_INTEGER -> getLong(colIdx).toString()
                Cursor.FIELD_TYPE_FLOAT -> {
                    val d = getDouble(colIdx)
                    if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()
                }
                else -> ""
            }
        }

        private fun Cursor.getIntSafe(colIdx: Int): Int {
            if (colIdx < 0 || isNull(colIdx)) return 0
            return when (getType(colIdx)) {
                Cursor.FIELD_TYPE_INTEGER -> getInt(colIdx)
                Cursor.FIELD_TYPE_FLOAT -> getDouble(colIdx).toInt()
                Cursor.FIELD_TYPE_STRING -> getString(colIdx)?.trim()?.toDoubleOrNull()?.toInt() ?: 0
                else -> 0
            }
        }

        fun stripHtmlQuick(raw: String): String = raw
            .replace(HTML_TAG_REGEX, " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&auml;", "ä")
            .replace("&ouml;", "ö")
            .replace("&uuml;", "ü")
            .replace("&Auml;", "Ä")
            .replace("&Ouml;", "Ö")
            .replace("&Uuml;", "Ü")
            .replace("&szlig;", "ß")
            .replace(WS_REGEX, " ")
            .trim()

        /**
         * Extracts the clean leading headword from compound dictionary titles like
         * `"Heilig, Heiligkeit"` or `"Abend (m.)"` so cross-dictionary matching works seamlessly.
         */
        fun extractPrimaryHeadword(topic: String): String {
            val trimmed = topic.trim()
            val cut = trimmed.split(',', ';', '(', '/', '–', '—')
                .firstOrNull()
                ?.trim()
                .orEmpty()
            return cut.ifBlank { trimmed }
        }

        /**
         * Composes a crisp single-line preview for dictionary list items & comparison rows,
         * gracefully combining MyBibleZone `lexeme`, `transliteration`, `short_definition`, and `definition`.
         */
        fun composeTopicPreview(
            lexeme: String = "",
            transliteration: String = "",
            shortDefinition: String = "",
            rawDefinition: String = ""
        ): String {
            val cleanLex = stripHtmlQuick(lexeme)
            val cleanTrans = stripHtmlQuick(transliteration)
            val cleanShort = stripHtmlQuick(shortDefinition)
            val cleanDef = stripHtmlQuick(rawDefinition)
            val parts = mutableListOf<String>()
            if (cleanLex.isNotEmpty()) parts.add(cleanLex)
            if (cleanTrans.isNotEmpty() && !cleanTrans.equals(cleanLex, true)) parts.add(cleanTrans)
            val gloss = cleanShort.ifBlank { cleanDef }
            if (gloss.isNotEmpty()) parts.add(gloss)
            return parts.joinToString(" · ").take(120)
        }

        /**
         * Builds lookup candidates for Strong's codes (`G1`, `G01`, `G001`, `G0001`, `G00001`, `g1`, `G 1`)
         * or regular German topics (including primary headword & umlaut case variants).
         */
        fun buildTopicLookupCandidates(topic: String): List<String> {
            val trimmed = topic.trim()
            val out = LinkedHashSet<String>()
            fun addCaseVariants(s: String) {
                if (s.isBlank()) return
                out.add(s)
                out.add(s.lowercase(Locale.GERMAN))
                out.add(s.uppercase(Locale.GERMAN))
                out.add(s.replaceFirstChar { it.titlecase(Locale.GERMAN) })
            }
            addCaseVariants(trimmed)
            val headword = extractPrimaryHeadword(trimmed)
            if (!headword.equals(trimmed, ignoreCase = true)) {
                addCaseVariants(headword)
            }
            val compact = trimmed.replace(" ", "").replace("-", "")
            val m = Regex("""^([GH])0*(\d{1,5})([a-zA-Z]?)$""", RegexOption.IGNORE_CASE).matchEntire(compact)
            if (m != null) {
                val prefix = m.groupValues[1].uppercase(Locale.ROOT)
                val prefixLower = prefix.lowercase(Locale.ROOT)
                val digits = m.groupValues[2]
                val suffix = m.groupValues[3]
                val numVariants = linkedSetOf(
                    digits,
                    digits.padStart(2, '0'),
                    digits.padStart(3, '0'),
                    digits.padStart(4, '0'),
                    digits.padStart(5, '0')
                )
                numVariants.forEach { d ->
                    out.add("$prefix$d$suffix")
                    out.add("$prefixLower$d$suffix")
                }
                out.add("$prefix $digits$suffix")
                out.add("$prefix ${digits.padStart(4, '0')}$suffix")
                out.add("$prefix-$digits$suffix")
            }
            return out.toList()
        }

        /**
         * Builds bare numeric fallback candidates (`1`, `0001`, `00001`) strictly for Strong's-only modules
         * that omit the `G`/`H` prefix.
         */
        fun buildStrongBareNumericCandidates(topic: String): List<String> {
            val compact = topic.trim().replace(" ", "").replace("-", "")
            val m = Regex("""^([GH])0*(\d{1,5})([a-zA-Z]?)$""", RegexOption.IGNORE_CASE).matchEntire(compact)
                ?: return emptyList()
            val digits = m.groupValues[2]
            val suffix = m.groupValues[3]
            return linkedSetOf(
                "$digits$suffix",
                "${digits.padStart(3, '0')}$suffix",
                "${digits.padStart(4, '0')}$suffix",
                "${digits.padStart(5, '0')}$suffix"
            ).toList()
        }
    }
}
