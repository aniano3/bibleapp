package com.example.data

import com.example.domain.BibleParser
import org.json.JSONArray
import org.json.JSONObject

object SanctuaryJsonCodec {

    fun CollectionEntity.toDomain(): CollectionItem = CollectionItem(
        id = id,
        name = name,
        kind = kind,
        color = color,
        description = description
    )

    fun CollectionItem.toEntity(): CollectionEntity = CollectionEntity(
        id = id,
        name = name,
        kind = kind,
        color = color,
        description = description
    )

    fun PersonEntity.toDomain(): PersonItem = PersonItem(
        id = id,
        name = name,
        group = groupName,
        aliases = decodeStringList(aliasesJson),
        notes = notes
    )

    fun PersonItem.toEntity(): PersonEntity = PersonEntity(
        id = id,
        name = name,
        groupName = group,
        aliasesJson = encodeStringList(aliases),
        notes = notes
    )

    fun EntryEntity.toDomain(): JournalEntry = JournalEntry(
        id = id,
        domain = DomainType.fromId(domain),
        status = EntryStatus.fromId(status),
        pinned = pinned,
        date = date,
        timeOfDay = timeOfDay,
        title = title,
        subtitle = subtitle,
        essence = essence,
        primaryText = primaryText,
        targetMinutes = targetMinutes,
        collectionId = collectionId,
        noteType = NoteScopeType.fromId(noteType),
        bibleRef = bibleRefJson?.let { decodeBibleRef(it) },
        symbols = decodeStringList(symbolsJson),
        tags = decodeStringList(tagsJson),
        events = decodeEvents(eventsJson),
        content = content,
        created = created,
        updated = updated
    )

    fun JournalEntry.toEntity(): EntryEntity = EntryEntity(
        id = id,
        domain = domain.id,
        status = status.id,
        pinned = pinned,
        date = date,
        timeOfDay = timeOfDay,
        title = title,
        subtitle = subtitle,
        essence = essence,
        primaryText = primaryText,
        targetMinutes = targetMinutes,
        collectionId = collectionId,
        noteType = noteType.id,
        bibleRefJson = bibleRef?.let { encodeBibleRef(it).toString() },
        symbolsJson = encodeStringList(symbols),
        tagsJson = encodeStringList(tags),
        eventsJson = encodeEvents(events),
        content = content,
        created = created,
        updated = updated
    )

    fun ReadingStateEntity.toDomain(): EntryReadingState = EntryReadingState(
        entryId = entryId,
        lastReadAt = lastReadAt,
        progress = progress,
        chapterIndex = chapterIndex,
        lastChapterTitle = lastChapterTitle,
        bookmarks = decodeBookmarks(bookmarksJson),
        highlights = decodeHighlights(highlightsJson)
    )

    fun EntryReadingState.toEntity(): ReadingStateEntity = ReadingStateEntity(
        entryId = entryId,
        lastReadAt = lastReadAt,
        progress = progress,
        chapterIndex = chapterIndex,
        lastChapterTitle = lastChapterTitle,
        bookmarksJson = encodeBookmarks(bookmarks),
        highlightsJson = encodeHighlights(highlights)
    )

    fun AttachmentEntity.toDomain(): EntryAttachment = EntryAttachment(
        id = id,
        entryId = entryId,
        fileName = fileName,
        mimeType = mimeType,
        mediaKind = AttachmentMediaKind.fromId(mediaKind),
        relativePath = relativePath,
        sizeBytes = sizeBytes,
        durationMs = durationMs,
        width = width,
        height = height,
        createdAt = createdAt
    )

    fun EntryAttachment.toEntity(): AttachmentEntity = AttachmentEntity(
        id = id,
        entryId = entryId,
        fileName = fileName,
        mimeType = mimeType,
        mediaKind = mediaKind.id,
        relativePath = relativePath,
        sizeBytes = sizeBytes,
        durationMs = durationMs,
        width = width,
        height = height,
        createdAt = createdAt
    )

    fun PrayerEntity.toDomain(): PrayerItem = PrayerItem(
        id = id,
        title = title,
        reason = reason,
        status = PrayerStatus.fromId(status),
        outcome = PrayerOutcome.fromId(outcome),
        answerNote = answerNote,
        bibleRefText = bibleRefText,
        pinned = pinned,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    fun PrayerItem.toEntity(): PrayerEntity = PrayerEntity(
        id = id,
        title = title,
        reason = reason,
        status = status.id,
        outcome = outcome.id,
        answerNote = answerNote,
        bibleRefText = bibleRefText,
        pinned = pinned,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    fun parsePrayerJson(o: JSONObject, fallbackId: String? = null): PrayerItem? {
        val id = o.optString("id", "").trim().ifBlank { fallbackId ?: return null }
        val title = o.optString("title", "").trim()
        if (title.isEmpty()) return null
        val now = System.currentTimeMillis()
        return PrayerItem(
            id = id,
            title = title,
            reason = o.optString("reason", ""),
            status = PrayerStatus.fromId(o.optString("status", PrayerStatus.IN_PRAYER.id)),
            outcome = PrayerOutcome.fromId(o.optString("outcome", PrayerOutcome.NONE.id)),
            answerNote = o.optString("answerNote", ""),
            bibleRefText = o.optString("bibleRefText", ""),
            pinned = o.optBoolean("pinned", false),
            createdAt = o.optLong("createdAt", now),
            updatedAt = o.optLong("updatedAt", now)
        )
    }

    fun encodePrayerToJson(p: PrayerItem): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("title", p.title)
        put("reason", p.reason)
        put("status", p.status.id)
        put("outcome", p.outcome.id)
        put("answerNote", p.answerNote)
        put("bibleRefText", p.bibleRefText)
        put("pinned", p.pinned)
        put("createdAt", p.createdAt)
        put("updatedAt", p.updatedAt)
    }

    fun parsePrayersArray(arr: JSONArray?): List<PrayerItem> {
        if (arr == null) return emptyList()
        val list = mutableListOf<PrayerItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            parsePrayerJson(obj, fallbackId = "pr-${System.currentTimeMillis()}-$i")?.let { list.add(it) }
        }
        return list
    }

    fun encodePrayersArray(prayers: List<PrayerItem>): JSONArray {
        val arr = JSONArray()
        prayers.forEach { arr.put(encodePrayerToJson(it)) }
        return arr
    }

    fun encodeBookmarks(list: List<ReadingBookmark>): String {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("chapterIndex", b.chapterIndex)
                put("progress", b.progress.toDouble())
                put("chapterTitle", b.chapterTitle)
                put("snippet", b.snippet)
                if (b.label.isNotBlank()) put("label", b.label)
                if (b.note.isNotBlank()) put("note", b.note)
                if (b.category.isNotBlank() && b.category != BookmarkCategory.GENERAL.id) put("category", b.category)
                if (b.pinned) put("pinned", true)
                put("createdAt", b.createdAt)
            })
        }
        return arr.toString()
    }

    fun decodeBookmarks(json: String?): List<ReadingBookmark> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val o = arr.optJSONObject(i) ?: JSONObject()
                ReadingBookmark(
                    id = o.optString("id", "bm-$i"),
                    chapterIndex = o.optInt("chapterIndex", 0),
                    progress = o.optDouble("progress", 0.0).toFloat().coerceIn(0f, 1f),
                    chapterTitle = o.optString("chapterTitle", ""),
                    snippet = o.optString("snippet", ""),
                    label = o.optString("label", ""),
                    note = o.optString("note", ""),
                    category = BookmarkCategory.fromId(o.optString("category", "")).id,
                    pinned = o.optBoolean("pinned", false),
                    createdAt = o.optLong("createdAt", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeHighlights(list: List<TextHighlight>): String {
        val arr = JSONArray()
        list.forEach { h ->
            arr.put(JSONObject().apply {
                put("id", h.id)
                put("chapterIndex", h.chapterIndex)
                put("text", h.text)
                put("colorHex", h.colorHex)
                if (h.note.isNotBlank()) put("note", h.note)
                if (h.tags.isNotEmpty()) put("tags", JSONArray(h.tags))
                put("createdAt", h.createdAt)
            })
        }
        return arr.toString()
    }

    fun decodeHighlights(json: String?): List<TextHighlight> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val o = arr.optJSONObject(i) ?: JSONObject()
                val tagsArr = o.optJSONArray("tags")
                val parsedTags = if (tagsArr != null) {
                    List(tagsArr.length()) { idx -> tagsArr.optString(idx, "").trim() }
                        .filter { it.isNotBlank() }
                        .distinct()
                } else {
                    emptyList()
                }
                TextHighlight(
                    id = o.optString("id", "hl-$i"),
                    chapterIndex = o.optInt("chapterIndex", 0),
                    text = o.optString("text", ""),
                    colorHex = o.optString("colorHex", "#FDE68A").ifBlank { "#FDE68A" },
                    note = o.optString("note", ""),
                    tags = parsedTags,
                    createdAt = o.optLong("createdAt", 0L)
                )
            }.filter { it.text.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun decodeStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { arr.optString(it, "") }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun encodeStringList(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { if (it.isNotBlank()) arr.put(it.trim()) }
        return arr.toString()
    }

    fun encodeBibleRef(ref: BibleRef): JSONObject = JSONObject().apply {
        put("book", ref.book)
        if (ref.chapter != null) put("chapter", ref.chapter)
        if (ref.verseStart != null) put("verseStart", ref.verseStart)
        if (ref.verseEnd != null) put("verseEnd", ref.verseEnd)
        if (ref.chapterEnd != null) put("chapterEnd", ref.chapterEnd)
        if (ref.raw.isNotBlank()) put("raw", ref.raw)
    }

    fun decodeBibleRef(json: String): BibleRef? = runCatching {
        decodeBibleRefObj(JSONObject(json))
    }.getOrNull()

    fun decodeBibleRefObj(obj: JSONObject?): BibleRef? {
        if (obj == null) return null
        val bookRaw = obj.optString("book", "").trim()
        if (bookRaw.isEmpty()) return null
        val canonical = BibleParser.resolveBookName(bookRaw) ?: bookRaw
        val chapter = if (obj.has("chapter") && !obj.isNull("chapter")) obj.optInt("chapter", 0).takeIf { it > 0 } else null
        val verseStart = if (obj.has("verseStart") && !obj.isNull("verseStart")) obj.optInt("verseStart", 0).takeIf { it > 0 } else null
        val verseEnd = if (obj.has("verseEnd") && !obj.isNull("verseEnd")) obj.optInt("verseEnd", 0).takeIf { it > 0 } else null
        val chapterEnd = if (obj.has("chapterEnd") && !obj.isNull("chapterEnd")) obj.optInt("chapterEnd", 0).takeIf { it > 0 } else null
        return BibleRef(
            book = canonical,
            chapter = chapter,
            verseStart = verseStart,
            verseEnd = verseEnd,
            chapterEnd = chapterEnd,
            raw = obj.optString("raw", "")
        )
    }

    fun encodeEvents(events: List<EntryEvent>): String {
        val arr = JSONArray()
        events.forEach { ev ->
            arr.put(JSONObject().apply {
                put("id", ev.id)
                put("date", ev.date)
                put("location", ev.location)
                put("occasion", ev.occasion)
                put("notes", ev.notes)
            })
        }
        return arr.toString()
    }

    fun decodeEvents(json: String?): List<EntryEvent> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val o = arr.optJSONObject(i) ?: JSONObject()
                EntryEvent(
                    id = o.optString("id", "ev-$i"),
                    date = o.optString("date", ""),
                    location = o.optString("location", ""),
                    occasion = o.optString("occasion", ""),
                    notes = o.optString("notes", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeVerses(verses: List<BibleVerseLine>): String {
        val arr = JSONArray()
        verses.forEach { v ->
            val triple = JSONArray()
            triple.put(v.chapter)
            triple.put(v.verse)
            triple.put(v.text)
            arr.put(triple)
        }
        return arr.toString()
    }

    fun decodeVerses(json: String?): List<BibleVerseLine> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val item = arr.optJSONArray(i)
                if (item != null && item.length() >= 3) {
                    BibleVerseLine(
                        chapter = item.optInt(0, 1),
                        verse = item.optInt(1, i + 1),
                        text = item.optString(2, "")
                    )
                } else {
                    val obj = arr.optJSONObject(i)
                    BibleVerseLine(
                        chapter = obj?.optInt("chapter", 1) ?: 1,
                        verse = obj?.optInt("verse", i + 1) ?: (i + 1),
                        text = obj?.optString("text", "") ?: ""
                    )
                }
            }.filter { it.text.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun parseStoreJson(obj: JSONObject): SanctuaryStoreData {
        val collections = mutableListOf<CollectionItem>()
        val colArr = obj.optJSONArray("collections")
        if (colArr != null) {
            for (i in 0 until colArr.length()) {
                val c = colArr.optJSONObject(i) ?: continue
                val id = c.optString("id", "").ifBlank { "col-$i" }
                collections.add(
                    CollectionItem(
                        id = id,
                        name = c.optString("name", "Sammlung"),
                        kind = c.optString("kind", "journal").ifBlank { "journal" },
                        color = c.optString("color", "#d97706").ifBlank { "#d97706" },
                        description = c.optString("description", "")
                    )
                )
            }
        }

        val people = mutableListOf<PersonItem>()
        val perArr = obj.optJSONArray("people")
        if (perArr != null) {
            for (i in 0 until perArr.length()) {
                val p = perArr.optJSONObject(i) ?: continue
                val id = p.optString("id", "").ifBlank { "per-$i" }
                val aliasesArr = p.optJSONArray("aliases")
                val aliases = if (aliasesArr != null) {
                    List(aliasesArr.length()) { aliasesArr.optString(it, "") }.filter { it.isNotBlank() }
                } else emptyList()
                people.add(
                    PersonItem(
                        id = id,
                        name = p.optString("name", ""),
                        group = p.optString("group", ""),
                        aliases = aliases,
                        notes = p.optString("notes", "")
                    )
                )
            }
        }

        val entries = mutableListOf<JournalEntry>()
        val entArr = obj.optJSONArray("entries")
        if (entArr != null) {
            for (i in 0 until entArr.length()) {
                val e = entArr.optJSONObject(i) ?: continue
                parseEntryJson(e, fallbackId = "e-${System.currentTimeMillis()}-$i")?.let { entries.add(it) }
            }
        }
        val readingStates = mutableListOf<EntryReadingState>()
        val rsArr = obj.optJSONArray("readingStates")
        if (rsArr != null) {
            for (i in 0 until rsArr.length()) {
                val r = rsArr.optJSONObject(i) ?: continue
                val eid = r.optString("entryId", "").ifBlank { continue }
                val bmArr = r.optJSONArray("bookmarks")
                val bookmarks = if (bmArr != null) decodeBookmarks(bmArr.toString()) else emptyList()
                val hlArr = r.optJSONArray("highlights")
                val highlights = if (hlArr != null) decodeHighlights(hlArr.toString()) else emptyList()
                readingStates.add(
                    EntryReadingState(
                        entryId = eid,
                        lastReadAt = r.optLong("lastReadAt", 0L),
                        progress = r.optDouble("progress", 0.0).toFloat().coerceIn(0f, 1f),
                        chapterIndex = r.optInt("chapterIndex", 0),
                        lastChapterTitle = r.optString("lastChapterTitle", ""),
                        bookmarks = bookmarks,
                        highlights = highlights
                    )
                )
            }
        }
        val attachments = mutableListOf<EntryAttachment>()
        val attArr = obj.optJSONArray("attachments")
        if (attArr != null) {
            for (i in 0 until attArr.length()) {
                val a = attArr.optJSONObject(i) ?: continue
                val aid = a.optString("id", "").ifBlank { continue }
                val eid = a.optString("entryId", "").ifBlank { continue }
                val fileName = a.optString("fileName", "").ifBlank { continue }
                val mimeType = a.optString("mimeType", "application/octet-stream")
                val relPath = a.optString("relativePath", "").ifBlank { continue }
                attachments.add(
                    EntryAttachment(
                        id = aid,
                        entryId = eid,
                        fileName = fileName,
                        mimeType = mimeType,
                        mediaKind = AttachmentMediaKind.fromId(a.optString("mediaKind", ""))
                            .let { if (it == AttachmentMediaKind.OTHER) AttachmentMediaKind.detect(mimeType, fileName) else it },
                        relativePath = relPath,
                        sizeBytes = a.optLong("sizeBytes", 0L).coerceAtLeast(0L),
                        durationMs = a.optLong("durationMs", 0L).coerceAtLeast(0L),
                        width = a.optInt("width", 0).coerceAtLeast(0),
                        height = a.optInt("height", 0).coerceAtLeast(0),
                        createdAt = a.optLong("createdAt", 0L).coerceAtLeast(0L)
                    )
                )
            }
        }
        val prayers = parsePrayersArray(obj.optJSONArray("prayers"))
        return SanctuaryStoreData(
            collections = collections,
            people = people,
            entries = entries,
            readingStates = readingStates,
            attachments = attachments,
            prayers = prayers
        )
    }

    fun encodeStoreToJson(store: SanctuaryStoreData): JSONObject = JSONObject().apply {
        val colArr = JSONArray()
        store.collections.forEach { c ->
            colArr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("kind", c.kind)
                put("color", c.color)
                put("description", c.description)
            })
        }
        put("collections", colArr)

        val perArr = JSONArray()
        store.people.forEach { p ->
            perArr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("group", p.group)
                put("aliases", JSONArray(p.aliases))
                put("notes", p.notes)
            })
        }
        put("people", perArr)

        val entArr = JSONArray()
        store.entries.forEach { e ->
            entArr.put(encodeEntryToJson(e))
        }
        put("entries", entArr)

        val rsArr = JSONArray()
        store.readingStates.forEach { r ->
            rsArr.put(JSONObject().apply {
                put("entryId", r.entryId)
                put("lastReadAt", r.lastReadAt)
                put("progress", r.progress.toDouble())
                put("chapterIndex", r.chapterIndex)
                put("lastChapterTitle", r.lastChapterTitle)
                put("bookmarks", JSONArray(encodeBookmarks(r.bookmarks)))
                put("highlights", JSONArray(encodeHighlights(r.highlights)))
            })
        }
        put("readingStates", rsArr)

        if (store.attachments.isNotEmpty()) {
            val attArr = JSONArray()
            store.attachments.forEach { a ->
                attArr.put(JSONObject().apply {
                    put("id", a.id)
                    put("entryId", a.entryId)
                    put("fileName", a.fileName)
                    put("mimeType", a.mimeType)
                    put("mediaKind", a.mediaKind.id)
                    put("relativePath", a.relativePath)
                    put("sizeBytes", a.sizeBytes)
                    put("durationMs", a.durationMs)
                    put("width", a.width)
                    put("height", a.height)
                    put("createdAt", a.createdAt)
                })
            }
            put("attachments", attArr)
        }
        if (store.prayers.isNotEmpty()) {
            put("prayers", encodePrayersArray(store.prayers))
        }
    }

    fun parseBibleJson(obj: JSONObject): Pair<String, List<BiblePassageEntity>> {
        val translation = obj.optString("translation", "").trim()
        val passagesObj = obj.optJSONObject("passages") ?: return translation to emptyList()
        val list = mutableListOf<BiblePassageEntity>()
        val keys = passagesObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val valArr = passagesObj.optJSONArray(key) ?: continue
            list.add(
                BiblePassageEntity(
                    passageKey = key,
                    translation = translation,
                    versesJson = valArr.toString()
                )
            )
        }
        return translation to list
    }

    fun encodeBibleToJson(translation: String, passages: List<BiblePassageEntity>): JSONObject {
        val passagesObj = JSONObject()
        passages.forEach { p ->
            runCatching {
                passagesObj.put(p.passageKey, JSONArray(p.versesJson))
            }
        }
        return JSONObject().apply {
            put("translation", translation)
            put("passages", passagesObj)
        }
    }

    fun parseEntryJson(e: JSONObject, fallbackId: String? = null): JournalEntry? {
        val id = e.optString("id", "").trim().ifBlank { fallbackId ?: return null }
        val domain = DomainType.fromId(e.optString("domain", "bibelnotiz"))
        val statusStr = e.optString("status", "")
        val status = if (statusStr.isBlank()) EntryStatus.defaultForDomain(domain) else EntryStatus.fromId(statusStr)

        val colId = if (e.isNull("collectionId")) null else e.optString("collectionId", "").ifBlank { null }
        val bibleRefObj = if (e.isNull("bibleRef")) null else e.optJSONObject("bibleRef")
        val bibleRef = if (bibleRefObj != null) {
            decodeBibleRefObj(bibleRefObj)
        } else if (!e.isNull("bibleRef") && e.optString("bibleRef", "").isNotBlank()) {
            BibleParser.parseSingleRef(e.optString("bibleRef"))
        } else null

        val symArr = e.optJSONArray("symbols")
        val symbols = if (symArr != null) {
            List(symArr.length()) { symArr.optString(it, "") }.filter { it.isNotBlank() }
        } else emptyList()

        val tagArr = e.optJSONArray("tags")
        val tags = if (tagArr != null) {
            List(tagArr.length()) { tagArr.optString(it, "") }.filter { it.isNotBlank() }
        } else emptyList()

        val evArr = e.optJSONArray("events")
        val events = if (evArr != null) {
            List(evArr.length()) { idx ->
                val ev = evArr.optJSONObject(idx) ?: JSONObject()
                EntryEvent(
                    id = ev.optString("id", "ev-$idx"),
                    date = ev.optString("date", ""),
                    location = ev.optString("location", ""),
                    occasion = ev.optString("occasion", ""),
                    notes = ev.optString("notes", "")
                )
            }
        } else emptyList()

        return JournalEntry(
            id = id,
            domain = domain,
            status = status,
            pinned = e.optBoolean("pinned", false),
            date = e.optString("date", ""),
            timeOfDay = e.optString("timeOfDay", ""),
            title = e.optString("title", ""),
            subtitle = e.optString("subtitle", ""),
            essence = e.optString("essence", ""),
            primaryText = e.optString("primaryText", ""),
            targetMinutes = e.optInt("targetMinutes", 0),
            collectionId = colId,
            noteType = NoteScopeType.fromId(e.optString("noteType", "general")),
            bibleRef = bibleRef,
            symbols = symbols,
            tags = tags,
            events = events,
            content = e.optString("content", ""),
            created = e.optString("created", ""),
            updated = e.optString("updated", "")
        )
    }

    fun encodeEntryToJson(e: JournalEntry): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("domain", e.domain.id)
        put("status", e.status.id)
        put("pinned", e.pinned)
        put("date", e.date)
        put("timeOfDay", e.timeOfDay)
        put("title", e.title)
        put("subtitle", e.subtitle)
        put("essence", e.essence)
        put("primaryText", e.primaryText)
        put("targetMinutes", e.targetMinutes)
        put("collectionId", e.collectionId ?: JSONObject.NULL)
        put("noteType", e.noteType.id)
        put("bibleRef", e.bibleRef?.let { encodeBibleRef(it) } ?: JSONObject.NULL)
        put("symbols", JSONArray(e.symbols))
        put("tags", JSONArray(e.tags))
        val evArr = JSONArray()
        e.events.forEach { ev ->
            evArr.put(JSONObject().apply {
                put("id", ev.id)
                put("date", ev.date)
                put("location", ev.location)
                put("occasion", ev.occasion)
                put("notes", ev.notes)
            })
        }
        put("events", evArr)
        put("content", e.content)
        put("created", e.created)
        put("updated", e.updated)
    }
}
