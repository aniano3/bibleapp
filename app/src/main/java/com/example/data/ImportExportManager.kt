package com.example.data

import android.app.Activity
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import com.example.domain.BibleParser
import com.example.domain.MarkdownParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ParsedImportPayload(
    val store: SanctuaryStoreData?,
    val bibleTranslation: String?,
    val biblePassages: List<BiblePassageEntity>,
    val displaySettings: DisplaySettings? = null
)

class ImportExportManager(private val context: Context) {

    private fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun nowIso(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    // -------------------------------------------------------------------------
    // EXPORT 1: Sanctuary JSON Backup
    // -------------------------------------------------------------------------
    suspend fun exportJsonBackup(
        uri: Uri,
        store: SanctuaryStoreData,
        translation: String,
        biblePassages: List<BiblePassageEntity>,
        display: DisplaySettings
    ) = withContext(Dispatchers.IO) {
        val storeJson = SanctuaryJsonCodec.encodeStoreToJson(store)
        val bibleJson = SanctuaryJsonCodec.encodeBibleToJson(translation, biblePassages)
        val root = JSONObject().apply {
            put("app", "Sanctuary")
            put("version", 3)
            put("exportedAt", nowIso())
            put("theme", display.themeMode.id)
            put("display", JSONObject().apply {
                put("scale", display.scale.toDouble())
                put("lh", display.lineHeight.toDouble())
                put("gap", display.stackGapDp)
                put("glass", display.glassEnabled)
                put("editorGrow", display.editorGrow)
                put("readingFont", display.readingFont.id)
                put("readingMode", display.readingMode.id)
                put("libraryView", display.libraryView.id)
                put("chapterSplitLevel", display.chapterSplitLevel)
                put("justifyText", display.justifyText)
                put("textWidthLevel", display.textWidthLevel)
                put("keepLineBreaks", display.keepLineBreaks)
            })
            // Top-level store keys for direct web-app compatibility
            put("collections", storeJson.getJSONArray("collections"))
            put("people", storeJson.getJSONArray("people"))
            put("entries", storeJson.getJSONArray("entries"))
            put("readingStates", storeJson.getJSONArray("readingStates"))
            put("bible", bibleJson)
        }
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(root.toString(2).toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Konnte Zieldatei nicht öffnen")
    }

    // -------------------------------------------------------------------------
    // IMPORT 1 & 2: Sanctuary JSON or legacy Sanctuary HTML Backup
    // -------------------------------------------------------------------------
    suspend fun parseJsonOrHtmlImport(uri: Uri): ParsedImportPayload = withContext(Dispatchers.IO) {
        val rawText = context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Konnte Datei nicht lesen")

        val trimmed = rawText.trimStart()
        if (trimmed.startsWith("<") || rawText.contains("EMBEDDED_STORE")) {
            parseOfflineHtmlImport(rawText)
        } else {
            parseJsonImport(trimmed)
        }
    }

    private fun parseJsonImport(jsonText: String): ParsedImportPayload {
        val root = JSONObject(jsonText)

        // Support Lesesaal-Reader JSON Backups (books / folders / bookmarks / highlights)
        val isLesesaalBackup = root.optString("app", "").equals("lesesaal", ignoreCase = true) ||
            (root.has("books") && !root.has("entries"))
        if (isLesesaalBackup) {
            return parseLesesaalJsonBackup(root)
        }

        val storeObj = if (root.has("store") && root.optJSONObject("store") != null) {
            root.getJSONObject("store")
        } else {
            root
        }

        val hasStore = storeObj.has("entries") || storeObj.has("collections") ||
            storeObj.has("people") || storeObj.has("readingStates")
        val store = if (hasStore) SanctuaryJsonCodec.parseStoreJson(storeObj) else null

        var translation: String? = null
        var passages: List<BiblePassageEntity> = emptyList()
        val bibleObj = root.optJSONObject("bible")
            ?: if (root.has("passages")) root else null
        if (bibleObj != null) {
            val (t, p) = SanctuaryJsonCodec.parseBibleJson(bibleObj)
            translation = t
            passages = p
        }

        val displayObj = root.optJSONObject("display")
        val themeStr = root.optString("theme", "")
        val display = if (displayObj != null || themeStr.isNotBlank()) {
            DisplaySettings(
                themeMode = ThemeMode.fromId(themeStr.ifBlank { "light" }),
                scale = displayObj?.optDouble("scale", 1.0)?.toFloat()?.coerceIn(0.85f, 1.35f) ?: 1.0f,
                lineHeight = displayObj?.optDouble("lh", 1.68)?.toFloat() ?: 1.68f,
                stackGapDp = displayObj?.optInt("gap", 6) ?: 6,
                glassEnabled = displayObj?.optBoolean("glass", true) ?: true,
                editorGrow = displayObj?.optBoolean("editorGrow", false) ?: false,
                activeTranslation = translation ?: "",
                readingFont = ReadingFont.fromId(displayObj?.optString("readingFont", "sans")),
                readingMode = ReadingMode.fromId(displayObj?.optString("readingMode", "scroll")),
                libraryView = LibraryViewMode.fromId(displayObj?.optString("libraryView", "list")),
                chapterSplitLevel = displayObj?.optInt("chapterSplitLevel", 0) ?: 0,
                justifyText = displayObj?.optBoolean("justifyText", false) ?: false,
                textWidthLevel = displayObj?.optInt("textWidthLevel", 1) ?: 1,
                keepLineBreaks = displayObj?.optBoolean("keepLineBreaks", false) ?: false
            )
        } else null

        if (store == null && passages.isEmpty()) {
            error("Die JSON-Datei enthält keine gültigen Sanctuary- oder Bibeldaten.")
        }
        return ParsedImportPayload(store, translation, passages, display)
    }

    private fun parseLesesaalJsonBackup(root: JSONObject): ParsedImportPayload {
        val collections = mutableListOf<CollectionItem>()
        val foldersArr = root.optJSONArray("folders")
        if (foldersArr != null) {
            for (i in 0 until foldersArr.length()) {
                val f = foldersArr.optJSONObject(i) ?: continue
                val id = f.optString("id", "").ifBlank { "les-col-$i" }
                val name = f.optString("name", "").ifBlank { "Ordner ${i + 1}" }
                collections.add(
                    CollectionItem(
                        id = id,
                        name = name,
                        kind = "journal",
                        color = f.optString("color", "#D97706").ifBlank { "#D97706" },
                        description = "Aus Lesesaal importiert"
                    )
                )
            }
        }

        val entries = mutableListOf<JournalEntry>()
        val readingStates = mutableListOf<EntryReadingState>()
        val booksArr = root.optJSONArray("books")
        val today = todayIso()
        val now = nowIso()

        if (booksArr != null) {
            for (i in 0 until booksArr.length()) {
                val b = booksArr.optJSONObject(i) ?: continue
                val id = b.optString("id", "").ifBlank { "les-book-${System.currentTimeMillis()}-$i" }
                val rawTitle = b.optString("title", "").ifBlank {
                    b.optString("filename", "Dokument ${i + 1}").removeSuffix(".md").removeSuffix(".txt")
                }
                val content = b.optString("content", b.optString("markdown", ""))
                val folderId = if (b.isNull("folderId")) null else b.optString("folderId", "").ifBlank { null }
                val explicitType = b.optString("type", "")
                val domain = if (explicitType.isNotBlank()) {
                    mapLesesaalTypeToDomain(explicitType, rawTitle, content)
                } else {
                    DomainType.EBOOK
                }

                val tagsArr = b.optJSONArray("tags")
                val tags = if (tagsArr != null) {
                    List(tagsArr.length()) { tagsArr.optString(it, "") }.filter { it.isNotBlank() }
                } else emptyList()

                val firstRef = BibleParser.extractBibleRefs("$rawTitle\n$content").firstOrNull()
                val dateStr = b.optString("date", "").ifBlank {
                    val createdMs = b.optLong("createdAt", b.optLong("addedAt", 0L))
                    if (createdMs > 0L) SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(createdMs)) else today
                }

                entries.add(
                    JournalEntry(
                        id = id,
                        domain = domain,
                        status = EntryStatus.defaultForDomain(domain),
                        pinned = b.optBoolean("favorite", b.optBoolean("pinned", false)),
                        date = dateStr,
                        title = rawTitle.trim(),
                        subtitle = b.optString("author", b.optString("subtitle", "")).trim(),
                        primaryText = firstRef?.label ?: "",
                        collectionId = folderId,
                        noteType = if (firstRef != null) NoteScopeType.VERSE else NoteScopeType.GENERAL,
                        bibleRef = firstRef,
                        tags = tags,
                        content = content,
                        created = now,
                        updated = now
                    )
                )

                val progress = b.optDouble("progress", 0.0).toFloat().coerceIn(0f, 1f)
                val lastReadAt = b.optLong("lastRead", b.optLong("lastReadAt", 0L))
                val chapterIdx = b.optInt("chapterIndex", b.optInt("lastChapter", 0))
                val bmList = mutableListOf<ReadingBookmark>()
                val bmArr = b.optJSONArray("bookmarks")
                if (bmArr != null) {
                    for (j in 0 until bmArr.length()) {
                        val bm = bmArr.optJSONObject(j) ?: continue
                        bmList.add(
                            ReadingBookmark(
                                id = bm.optString("id", "bm-$id-$j"),
                                chapterIndex = bm.optInt("chapterIndex", bm.optInt("chapter", 0)),
                                progress = bm.optDouble("progress", bm.optDouble("pct", 0.0)).toFloat().coerceIn(0f, 1f),
                                chapterTitle = bm.optString("chapterTitle", bm.optString("label", "")),
                                snippet = bm.optString("snippet", bm.optString("text", "")),
                                createdAt = bm.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
                val hlList = mutableListOf<TextHighlight>()
                val hlArr = b.optJSONArray("highlights")
                if (hlArr != null) {
                    for (j in 0 until hlArr.length()) {
                        val hl = hlArr.optJSONObject(j) ?: continue
                        val txt = hl.optString("text", "").trim()
                        if (txt.isNotEmpty()) {
                            hlList.add(
                                TextHighlight(
                                    id = hl.optString("id", "hl-$id-$j"),
                                    chapterIndex = hl.optInt("chapterIndex", hl.optInt("chapter", 0)),
                                    text = txt,
                                    colorHex = mapLesesaalHighlightColor(hl.optString("color", "#FDE68A")),
                                    createdAt = hl.optLong("createdAt", System.currentTimeMillis())
                                )
                            )
                        }
                    }
                }
                if (progress > 0f || lastReadAt > 0L || bmList.isNotEmpty() || hlList.isNotEmpty()) {
                    readingStates.add(
                        EntryReadingState(
                            entryId = id,
                            lastReadAt = lastReadAt,
                            progress = progress,
                            chapterIndex = chapterIdx,
                            lastChapterTitle = b.optString("lastChapterTitle", ""),
                            bookmarks = bmList,
                            highlights = hlList
                        )
                    )
                }
            }
        }

        if (entries.isEmpty() && collections.isEmpty()) {
            error("Das Lesesaal-Backup enthält keine Einträge.")
        }

        val settingsObj = root.optJSONObject("settings")
        val importedDisplay = settingsObj?.let { s ->
            DisplaySettings(
                themeMode = ThemeMode.fromId(s.optString("theme", "light")),
                readingFont = ReadingFont.fromId(s.optString("font", "serif")),
                readingMode = ReadingMode.fromId(s.optString("mode", "scroll")),
                libraryView = LibraryViewMode.fromId(s.optString("view", "grid")),
                justifyText = s.optBoolean("justify", false)
            )
        }

        return ParsedImportPayload(
            store = SanctuaryStoreData(
                collections = collections,
                people = emptyList(),
                entries = entries,
                readingStates = readingStates
            ),
            bibleTranslation = null,
            biblePassages = emptyList(),
            displaySettings = importedDisplay
        )
    }

    private fun mapLesesaalHighlightColor(raw: String): String = when (raw.lowercase()) {
        "yellow", "gelb" -> "#FDE68A"
        "green", "grün", "gruen" -> "#BBF7D0"
        "blue", "blau" -> "#BFDBFE"
        "pink", "rosa" -> "#FBCFE8"
        "purple", "lila", "violet" -> "#DDD6FE"
        else -> if (raw.startsWith("#")) raw else "#FDE68A"
    }

    private fun mapLesesaalTypeToDomain(type: String, title: String, content: String): DomainType =
        when (type.lowercase()) {
            "predigt", "sermon" -> DomainType.PREDIGT
            "traum", "dream" -> DomainType.TRAUM
            "gesicht", "vision" -> DomainType.GESICHT
            "eindruck", "impression" -> DomainType.EINDRUCK
            "bibel", "bibelnotiz", "studie", "study", "kommentar" -> DomainType.BIBELNOTIZ
            "ebook", "e-book", "buch", "book", "lesesaal" -> DomainType.EBOOK
            "journal", "tagebuch", "notiz" -> DomainType.JOURNAL
            else -> DomainType.EBOOK
        }

    fun detectDomainFromText(title: String, content: String): DomainType {
        val sample = (title + "\n" + content.take(900)).lowercase()
        return when {
            Regex("""\b(predigt|kanzel|verkündigung|homilie|predigttext|predigtreihe)\b""").containsMatchIn(sample) ->
                DomainType.PREDIGT
            Regex("""\b(traum|träume|geträumt|nachtgesicht|traumbild)\b""").containsMatchIn(sample) ->
                DomainType.TRAUM
            Regex("""\b(eindruck|eindrücke|impuls)\b""").containsMatchIn(sample) ->
                DomainType.EINDRUCK
            Regex("""\b(gesicht|vision|offenbarung|prophetisch)\b""").containsMatchIn(sample) ->
                DomainType.GESICHT
            BibleParser.extractBibleRefs(title + "\n" + content.take(500)).isNotEmpty() ||
                Regex("""\b(bibel|auslegung|exegese|kommentar|kapitel|vers|studie|psalm|evangelium)\b""").containsMatchIn(sample) ->
                DomainType.BIBELNOTIZ
            else -> DomainType.EBOOK
        }
    }

    // -------------------------------------------------------------------------
    // IMPORT 4: One or Multiple Markdown (.md / .txt) Files (1 Datei = 1 Buch)
    // -------------------------------------------------------------------------
    suspend fun parseSingleMarkdownUri(
        uri: Uri,
        idx: Int,
        forceEbook: Boolean = false,
        today: String = todayIso(),
        now: String = nowIso()
    ): List<JournalEntry> = withContext(Dispatchers.IO) {
        val rawText = context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: return@withContext emptyList()

        val cleanContent = rawText.trimStart('\uFEFF').replace("\r\n", "\n").trim()
        if (cleanContent.isBlank()) return@withContext emptyList()

        val fileName = queryDisplayName(uri) ?: "Dokument_${idx + 1}.md"
        val cleanedFileName = fileName
            .replace(Regex("""\.(md|markdown|txt)$""", RegexOption.IGNORE_CASE), "")
            .replace('_', ' ')
            .trim()

        // Count H1 headings quickly (ignoring fenced code blocks) so we distinguish
        // a single leading book title (# Title) from a multi-chapter H1 book (# Kap 1, # Kap 2, ...).
        val h1Count = countTopLevelH1Fast(cleanContent)
        val headerProbe = cleanContent.take(2000)
        val h1Match = Regex("""^#\s+(.+)$""", RegexOption.MULTILINE).find(headerProbe)

        val (baseTitle, body) = if (h1Count == 1 && h1Match != null && h1Match.range.first == 0) {
            val extractedTitle = MarkdownParser.stripInlineFormatting(h1Match.groupValues[1]).trim()
                .ifBlank { cleanedFileName.ifBlank { "Importiertes eBook" } }
            val strippedBody = cleanContent.substring(h1Match.range.last + 1).trimStart('\n', ' ')
                .ifBlank { cleanContent }
            extractedTitle to strippedBody
        } else {
            val fallbackTitle = cleanedFileName.ifBlank {
                h1Match?.groupValues?.get(1)?.let { MarkdownParser.stripInlineFormatting(it).trim() }
                    ?.takeIf { it.isNotBlank() }
                    ?: "Importiertes eBook"
            }
            // Keep all H1..H6 headings intact inside the book so ChapterSplitter organizes H1–H6 cleanly
            fallbackTitle to cleanContent
        }

        val domain = if (forceEbook) DomainType.EBOOK else detectDomainFromText(baseTitle, body)
        val allowBibleRef = domain == DomainType.BIBELNOTIZ || domain == DomainType.GESICHT || domain == DomainType.EINDRUCK
        val refs = if (allowBibleRef) BibleParser.extractBibleRefs("$baseTitle\n${body.take(1200)}") else emptyList()
        val primaryRef = refs.firstOrNull()

        // Strictly 1 Markdown file = 1 single book (large files are stored transparently via SanctuaryRepository blob storage)
        listOf(
            JournalEntry(
                id = "md-${java.util.UUID.randomUUID().toString().take(12)}",
                domain = domain,
                status = EntryStatus.defaultForDomain(domain),
                pinned = false,
                date = today,
                title = baseTitle,
                subtitle = "",
                essence = "",
                primaryText = if (allowBibleRef) (primaryRef?.label ?: "") else "",
                noteType = if (allowBibleRef && primaryRef != null) NoteScopeType.VERSE else NoteScopeType.GENERAL,
                bibleRef = if (allowBibleRef) primaryRef else null,
                tags = emptyList(),
                content = body,
                created = now,
                updated = now
            )
        )
    }

    private fun countTopLevelH1Fast(markdown: String): Int {
        var count = 0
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
            } else if (!inCode && start + 1 < lineEnd &&
                markdown[start] == '#' &&
                (markdown[start + 1] == ' ' || markdown[start + 1] == '\t')
            ) {
                count++
                if (count >= 2) return count
            }
            pos = lineEnd + 1
        }
        return count
    }

    suspend fun parseMarkdownFilesImport(
        uris: List<Uri>,
        forceEbook: Boolean = false
    ): List<JournalEntry> = withContext(Dispatchers.IO) {
        val today = todayIso()
        val now = nowIso()
        val result = mutableListOf<JournalEntry>()
        uris.forEachIndexed { idx, uri ->
            runCatching {
                result.addAll(parseSingleMarkdownUri(uri, idx, forceEbook, today, now))
            }
        }
        result
    }

    companion object {
        // Slice chunk size when streaming legacy oversized SQLite rows into local blob files
        const val MAX_SAFE_ENTRY_CHARS = 500_000
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    // -------------------------------------------------------------------------
    // EXPORT 5: Single Entry as Clean Markdown (.md)
    // -------------------------------------------------------------------------
    suspend fun exportEntryToMarkdown(uri: Uri, entry: JournalEntry) = withContext(Dispatchers.IO) {
        val md = buildString {
            append("# ").append(entry.title.ifBlank { "Ohne Titel" }).append("\n\n")
            val showStatus = entry.domain == DomainType.PREDIGT
            val showRef = entry.domain == DomainType.BIBELNOTIZ || entry.domain == DomainType.GESICHT || entry.domain == DomainType.EINDRUCK
            val meta = listOfNotNull(
                entry.domain.label,
                if (showStatus) entry.status.label else null,
                entry.date.ifBlank { null },
                if (showRef) BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText).ifBlank { null } else null
            )
            if (meta.isNotEmpty()) {
                append("> ").append(meta.joinToString(" · ")).append("\n\n")
            }
            append(entry.content)
        }
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(md.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Konnte Markdown-Zieldatei nicht öffnen")
    }

    private fun parseOfflineHtmlImport(html: String): ParsedImportPayload {
        val storeJsonStr = extractJsObjectConst(html, "EMBEDDED_STORE")
        val bibleJsonStr = extractJsObjectConst(html, "EMBEDDED_BIBLE")

        val store = storeJsonStr?.let { SanctuaryJsonCodec.parseStoreJson(JSONObject(it)) }
        val (translation, passages) = if (bibleJsonStr != null) {
            SanctuaryJsonCodec.parseBibleJson(JSONObject(bibleJsonStr))
        } else {
            null to emptyList()
        }

        if (store == null && passages.isEmpty()) {
            error("Keine Sanctuary-Daten (EMBEDDED_STORE / EMBEDDED_BIBLE) in der HTML-Datei gefunden.")
        }
        return ParsedImportPayload(store, translation, passages, null)
    }

    private fun extractJsObjectConst(text: String, constName: String): String? {
        val regex = Regex("""const\s+$constName\s*=\s*""")
        val m = regex.find(text) ?: return null
        val start = m.range.last + 1
        if (start >= text.length || text[start] != '{') return null
        var depth = 0
        var inStr = false
        var esc = false
        for (i in start until text.length) {
            val c = text[i]
            if (inStr) {
                if (esc) {
                    esc = false
                } else if (c == '\\') {
                    esc = true
                } else if (c == '"') {
                    inStr = false
                }
            } else {
                when (c) {
                    '"' -> inStr = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return text.substring(start, i + 1)
                    }
                }
            }
        }
        return null
    }

    // -------------------------------------------------------------------------
    // IMPORT 3: SQLite MyBible Module (.SQLite3 / .sqlite / .db)
    // -------------------------------------------------------------------------
    suspend fun parseSqliteBibleImport(uri: Uri, fallbackName: String = "Bibel"): Pair<String, List<BiblePassageEntity>> =
        withContext(Dispatchers.IO) {
            val tempFile = File(context.cacheDir, "import_bible_${System.currentTimeMillis()}.sqlite")
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output -> input.copyTo(output) }
                } ?: error("Konnte SQLite-Datei nicht öffnen")

                val db = SQLiteDatabase.openDatabase(
                    tempFile.absolutePath,
                    null,
                    SQLiteDatabase.OPEN_READONLY
                )
                try {
                    var translationName = fallbackName
                    runCatching {
                        db.rawQuery("SELECT name, value FROM info", null).use { c ->
                            while (c.moveToNext()) {
                                val k = c.getString(0)?.lowercase() ?: continue
                                val v = c.getString(1)?.trim() ?: continue
                                if ((k == "description" || k == "detailed_info" || k == "abbreviation") && v.isNotBlank()) {
                                    if (k == "abbreviation" || translationName == fallbackName) {
                                        translationName = v.take(24)
                                    }
                                }
                            }
                        }
                    }

                    val chaptersMap = LinkedHashMap<String, MutableList<BibleVerseLine>>()

                    val stripTagBlocks = Regex("""<(S|s|f|n|m|h|rf|RF)\b[^>]*>.*?</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    val stripHtmlTags = Regex("""<[^>]+>""")
                    val collapseWs = Regex("""\s+""")

                    db.rawQuery(
                        "SELECT book_number, chapter, verse, text FROM verses ORDER BY book_number, chapter, verse",
                        null
                    ).use { c ->
                        while (c.moveToNext()) {
                            val bookNum = c.getInt(0)
                            val chap = c.getInt(1)
                            val verse = c.getInt(2)
                            val rawTxt = c.getString(3) ?: continue
                            val bookInfo = BibleParser.BOOK_BY_MYBIBLE_NUMBER[bookNum] ?: continue
                            val cleanText = rawTxt
                                .replace(stripTagBlocks, " ")
                                .replace(stripHtmlTags, " ")
                                .replace("&nbsp;", " ")
                                .replace("&amp;", "&")
                                .replace("&lt;", "<")
                                .replace("&gt;", ">")
                                .replace("&quot;", "\"")
                                .replace("&#39;", "'")
                                .replace(collapseWs, " ")
                                .trim()
                            if (cleanText.isNotEmpty()) {
                                val chapKey = "${bookInfo.name} $chap"
                                chaptersMap.getOrPut(chapKey) { mutableListOf() }
                                    .add(
                                        BibleVerseLine(
                                            chapter = chap,
                                            verse = verse,
                                            text = cleanText
                                        )
                                    )
                            }
                        }
                    }

                    if (chaptersMap.isEmpty()) {
                        error("Keine Verse in der SQLite-Datenbank gefunden (Tabelle 'verses' erwartet).")
                    }

                    val entities = chaptersMap.map { (key, lines) ->
                        BiblePassageEntity(
                            passageKey = key,
                            translation = translationName,
                            versesJson = SanctuaryJsonCodec.encodeVerses(lines)
                        )
                    }
                    translationName to entities
                } finally {
                    db.close()
                }
            } finally {
                tempFile.delete()
            }
        }

    private val entryCanvasRenderer by lazy { EntryCanvasRenderer(context) }

    // -------------------------------------------------------------------------
    // EXPORT 3: High-Resolution Entry PNG Card (Max-Width, No Left Border, Full Markdown)
    // -------------------------------------------------------------------------
    suspend fun exportEntryToPng(
        uri: Uri,
        entry: JournalEntry,
        collectionName: String?,
        display: DisplaySettings = DisplaySettings(),
        people: List<PersonItem> = emptyList()
    ) = withContext(Dispatchers.IO) {
        val bitmap = renderEntryBitmap(entry, collectionName, display, people)
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            } ?: error("Konnte PNG-Zieldatei nicht öffnen")
        } finally {
            bitmap.recycle()
        }
    }

    fun renderEntryBitmap(
        entry: JournalEntry,
        collectionName: String?,
        display: DisplaySettings = DisplaySettings(),
        people: List<PersonItem> = emptyList()
    ): Bitmap = entryCanvasRenderer.renderEntryBitmap(entry, collectionName, display, people)

    // -------------------------------------------------------------------------
    // EXPORT 4: Natives PDF über Android PrintManager + PdfDocument (WebView-frei)
    // -------------------------------------------------------------------------
    fun printEntryAsPdf(
        activity: Activity,
        entry: JournalEntry,
        collectionName: String?,
        display: DisplaySettings = DisplaySettings(),
        people: List<PersonItem> = emptyList()
    ) {
        entryCanvasRenderer.printEntryAsPdf(activity, entry, collectionName, display, people)
    }
}
