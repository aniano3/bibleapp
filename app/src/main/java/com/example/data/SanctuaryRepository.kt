package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.ai.AiChatMessage
import com.example.ai.AiChatSession
import com.example.ai.AiChatSessionBundle
import com.example.ai.AiTeacherSettings
import com.example.data.SanctuaryJsonCodec.toDomain
import com.example.data.SanctuaryJsonCodec.toEntity
import com.example.domain.AdvancedSearchMatcher
import com.example.domain.BibleParser
import com.example.domain.ChapterSplitter
import com.example.sync.SyncUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class BibleSyncPayload(
    val translation: String,
    val passages: List<BiblePassageEntity>,
    val updatedAt: Long,
    val hash: String
)

class SanctuaryRepository(
    private val context: Context,
    private val dao: SanctuaryDao,
    val settings: SettingsRepository,
    val importExport: ImportExportManager
) {

    @Volatile
    var onStoreMutated: ((reason: String, delayMs: Long) -> Unit)? = null

    private fun notifyMutated(reason: String, delayMs: Long = 800L) {
        onStoreMutated?.invoke(reason, delayMs)
        com.example.widget.SanctuaryWidgetUpdater.scheduleUpdateAll(context, delayMs = delayMs + 400L)
    }

    val attachmentStorage = AttachmentStorageManager(context)
    val bibleLibrary = BibleLibraryManager(context)
    val bibleResources = BibleResourcesManager(context)

    suspend fun getAllEntryEntitiesOnce(): List<EntryEntity> = withContext(Dispatchers.IO) {
        dao.getAllEntriesOnce()
    }

    /**
     * Einmalige Migration auf die Full-Markdown-Titelregel:
     * erster H1 ist der Titel; fehlt ein H1, wird der bisherige Titel als H1 vorangestellt.
     * Liefert die Anzahl geänderter Einträge.
     */
    suspend fun migrateMarkdownTitlesOnce(): Int = withContext(Dispatchers.IO) {
        val entities = getAllEntryEntitiesOnce()
        var changed = 0
        for (entity in entities) {
            val entry = runCatching { hydrateEntityPublic(entity) }.getOrNull() ?: continue
            val h1 = com.example.domain.MarkdownTitles.firstH1(entry.content)
            if (h1 != null) {
                if (entry.title != h1) {
                    runCatching { saveEntry(entry.copy(title = h1), notifyFolderSync = false) }
                    changed++
                }
            } else if (entry.title.isNotBlank()) {
                val newContent = com.example.domain.MarkdownTitles.ensureTitleHeading(entry.content, entry.title)
                if (newContent != entry.content) {
                    runCatching { saveEntry(entry.copy(content = newContent), notifyFolderSync = false) }
                    changed++
                }
            }
        }
        changed
    }

    suspend fun getAllCollectionsOnce(): List<CollectionItem> = withContext(Dispatchers.IO) {
        dao.getAllCollectionsOnce().map { it.toDomain() }
    }

    suspend fun getAllPeopleOnce(): List<PersonItem> = withContext(Dispatchers.IO) {
        dao.getAllPeopleOnce().map { it.toDomain() }
    }

    suspend fun getAllReadingStateEntitiesOnce(): List<ReadingStateEntity> = withContext(Dispatchers.IO) {
        dao.getAllReadingStatesOnce()
    }

    suspend fun getAllAttachmentsOnce(): List<EntryAttachment> = withContext(Dispatchers.IO) {
        dao.getAllAttachmentsOnce().map { it.toDomain() }
    }

    suspend fun getAttachmentsForEntryOnce(entryId: String): List<EntryAttachment> = withContext(Dispatchers.IO) {
        dao.getAttachmentsForEntryOnce(entryId).map { it.toDomain() }
    }

    suspend fun getAllPrayersOnce(): List<PrayerItem> = withContext(Dispatchers.IO) {
        dao.getAllPrayersOnce().map { it.toDomain() }
    }

    private val blobPreviewCache = ConcurrentHashMap<String, Pair<String, String>>()
    private val seededIndexSignatures = ConcurrentHashMap<String, String>()
    private val bibleChapterCache = android.util.LruCache<String, List<BibleVerseLine>>(96)
    @Volatile
    private var cachedTotalBibleVerseCount: Int? = null

    private fun invalidateBibleCache() {
        bibleChapterCache.evictAll()
        cachedTotalBibleVerseCount = null
    }

    fun hydrateEntityPublic(entity: EntryEntity): JournalEntry {
        val hydrated = hydrateEntity(entity)
        return hydrated.toDomain().copy(
            contentLength = hydrated.content.length,
            isContentDeferred = false
        )
    }

    suspend fun getFullEntryOnce(entryId: String): JournalEntry? = withContext(Dispatchers.IO) {
        val entity = dao.getEntryByIdOnce(entryId) ?: return@withContext null
        hydrateEntityPublic(entity)
    }

    private val blobDir: File by lazy {
        File(context.filesDir, "sanctuary_blobs").apply { mkdirs() }
    }

    private fun safeBlobFile(entryId: String): File {
        val safeName = entryId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(blobDir, "$safeName.md")
    }

    private fun parseBlobDeclaredLength(content: String): Int {
        if (!content.startsWith(BLOB_PREFIX)) return content.length
        val afterPrefix = content.removePrefix(BLOB_PREFIX)
        val colonIdx = afterPrefix.lastIndexOf(':')
        if (colonIdx >= 0) {
            afterPrefix.substring(colonIdx + 1).toIntOrNull()?.let { return it }
        }
        val f = safeBlobFile(afterPrefix.substringBefore(':'))
        return if (f.exists()) f.length().toInt().coerceAtLeast(0) else 0
    }

    private fun readBlobPreview(entryId: String, updatedStamp: String): String {
        blobPreviewCache[entryId]?.let { (cachedStamp, cachedPreview) ->
            if (cachedStamp == updatedStamp) return cachedPreview
        }
        val file = safeBlobFile(entryId)
        val preview = if (file.exists()) {
            runCatching {
                val buf = ByteArray(2048)
                val read = FileInputStream(file).use { it.read(buf) }
                if (read > 0) String(buf, 0, read, Charsets.UTF_8).take(DEFERRED_PREVIEW_CHARS) else ""
            }.getOrDefault("")
        } else {
            ""
        }
        blobPreviewCache[entryId] = updatedStamp to preview
        return preview
    }

    private fun dehydrateEntity(entity: EntryEntity): EntryEntity {
        val content = entity.content
        if (content.startsWith(BLOB_PREFIX)) return entity
        return if (content.length > INLINE_CONTENT_LIMIT) {
            val target = safeBlobFile(entity.id)
            val contentBytes = content.toByteArray(Charsets.UTF_8)
            val matchesDisk = target.exists() &&
                target.length() == contentBytes.size.toLong() &&
                runCatching { target.readBytes().contentEquals(contentBytes) }.getOrDefault(false)
            if (!matchesDisk) {
                val tmp = File(blobDir, "${target.name}.tmp")
                tmp.writeBytes(contentBytes)
                if (!tmp.renameTo(target)) {
                    target.writeBytes(contentBytes)
                    tmp.delete()
                }
            }
            blobPreviewCache[entity.id] = entity.updated to content.take(DEFERRED_PREVIEW_CHARS)
            entity.copy(content = "$BLOB_PREFIX${entity.id}:${content.length}")
        } else {
            val stale = safeBlobFile(entity.id)
            if (stale.exists()) stale.delete()
            blobPreviewCache.remove(entity.id)
            entity
        }
    }

    private fun hydrateEntity(entity: EntryEntity): EntryEntity {
        if (!entity.content.startsWith(BLOB_PREFIX)) return entity
        val file = safeBlobFile(entity.id)
        val text = if (file.exists()) {
            runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
        } else {
            ""
        }
        return entity.copy(content = text)
    }

    private fun deleteBlobForEntry(entryId: String) {
        blobPreviewCache.remove(entryId)
        runCatching {
            val f = safeBlobFile(entryId)
            if (f.exists()) f.delete()
        }
    }

    private fun toLightweightEntry(
        row: EntryListRow,
        indexRow: EntryBibleRefIndexEntity?
    ): JournalEntry {
        val chapterCount = indexRow?.chapterCount ?: 0
        val entity = row.toEntryEntity()
        if (row.content.startsWith(BLOB_PREFIX)) {
            val fullLen = parseBlobDeclaredLength(row.content)
            val preview = indexRow?.previewText?.takeIf { it.isNotEmpty() }
                ?: readBlobPreview(row.id, row.updated)
            return entity.copy(content = preview).toDomain().copy(
                contentLength = fullLen,
                isContentDeferred = true,
                cachedChapterCount = chapterCount
            )
        }
        if (row.rawContentLength > DEFERRED_THRESHOLD_CHARS) {
            val fullLen = row.rawContentLength
            val preview = indexRow?.previewText?.takeIf { it.isNotEmpty() }
                ?: row.content.take(DEFERRED_PREVIEW_CHARS)
            return entity.copy(content = preview).toDomain().copy(
                contentLength = fullLen,
                isContentDeferred = true,
                cachedChapterCount = chapterCount
            )
        }
        return entity.toDomain().copy(
            contentLength = row.rawContentLength,
            isContentDeferred = false,
            cachedChapterCount = chapterCount
        )
    }

    private fun buildFtsEntityForFullEntry(fullEntry: JournalEntry): EntryFtsEntity {
        val body = buildString {
            if (fullEntry.primaryText.isNotBlank()) {
                append(fullEntry.primaryText).append('\n')
            }
            if (fullEntry.subtitle.isNotBlank()) {
                append(fullEntry.subtitle).append('\n')
            }
            append(fullEntry.content)
        }
        return EntryFtsEntity(
            entryId = fullEntry.id,
            title = fullEntry.title,
            body = body
        )
    }

    private fun seedBibleRefIndexIntoMemory(rows: List<EntryBibleRefIndexEntity>) {
        for (row in rows) {
            val sig = "${row.updatedStamp}|${row.contentLength}"
            if (seededIndexSignatures[row.entryId] != sig) {
                val refs = BibleParser.decodeRefsJson(row.refsJson)
                BibleParser.seedPersistedEntryRefs(row.entryId, row.updatedStamp, row.contentLength, refs)
                seededIndexSignatures[row.entryId] = sig
            }
        }
    }

    private fun buildIndexRowForFullEntry(fullEntry: JournalEntry): EntryBibleRefIndexEntity {
        val normalized = if (fullEntry.isContentDeferred) {
            fullEntry.copy(contentLength = fullEntry.content.length, isContentDeferred = false)
        } else fullEntry
        val refs = BibleParser.getEntryAllRefs(normalized)
        val fullLen = normalized.content.length
        val chapters = if (fullLen > 0) {
            ChapterSplitter.countChaptersFast("${normalized.id}|${normalized.updated}|$fullLen", normalized.content)
        } else 1
        val preview = normalized.content.take(DEFERRED_PREVIEW_CHARS)
        BibleParser.seedPersistedEntryRefs(normalized.id, normalized.updated, fullLen, refs)
        seededIndexSignatures[normalized.id] = "${normalized.updated}|$fullLen"
        return EntryBibleRefIndexEntity(
            entryId = normalized.id,
            updatedStamp = normalized.updated,
            contentLength = fullLen,
            refsJson = BibleParser.encodeRefsJson(refs),
            chapterCount = chapters,
            previewText = preview
        )
    }

    suspend fun indexMissingEntriesOnce(): Int = withContext(Dispatchers.IO) {
        val entities = dao.getAllEntriesOnce()
        if (entities.isEmpty()) return@withContext 0
        val existingIndex = dao.getAllBibleRefIndexOnce().associateBy { it.entryId }
        val existingFtsIds = runCatching { dao.getAllFtsEntryIdsOnce().toHashSet() }.getOrDefault(HashSet())
        seedBibleRefIndexIntoMemory(existingIndex.values.toList())

        var indexedCount = 0
        val pendingIndexBatch = ArrayList<EntryBibleRefIndexEntity>(4)
        val pendingFtsBatch = ArrayList<EntryFtsEntity>(4)
        for (entity in entities) {
            // Migrate any older oversized inline rows (> 32 KB) cleanly to disk blobs
            val effectiveEntity = if (!entity.content.startsWith(BLOB_PREFIX) && entity.content.length > INLINE_CONTENT_LIMIT) {
                val dehydrated = dehydrateEntity(entity)
                dao.upsertEntry(dehydrated)
                dehydrated
            } else {
                entity
            }
            val fullLen = parseBlobDeclaredLength(effectiveEntity.content)
            val prev = existingIndex[effectiveEntity.id]
            val needsBibleIndex = prev == null || prev.updatedStamp != effectiveEntity.updated || prev.contentLength != fullLen
            val needsFtsIndex = effectiveEntity.id !in existingFtsIds
            if (!needsBibleIndex && !needsFtsIndex) {
                continue
            }
            yield()
            val fullEntry = hydrateEntityPublic(effectiveEntity)
            if (needsBibleIndex) {
                val row = withContext(Dispatchers.Default) {
                    buildIndexRowForFullEntry(fullEntry)
                }
                pendingIndexBatch.add(row)
            }
            if (needsFtsIndex || needsBibleIndex) {
                pendingFtsBatch.add(buildFtsEntityForFullEntry(fullEntry))
            }
            indexedCount++
            if (pendingIndexBatch.size >= 4 || pendingFtsBatch.size >= 4) {
                if (pendingIndexBatch.isNotEmpty()) {
                    dao.upsertBibleRefIndices(pendingIndexBatch.toList())
                    pendingIndexBatch.clear()
                }
                if (pendingFtsBatch.isNotEmpty()) {
                    runCatching { dao.replaceEntryFtsBatch(pendingFtsBatch.toList()) }
                    pendingFtsBatch.clear()
                }
            }
        }
        if (pendingIndexBatch.isNotEmpty()) {
            dao.upsertBibleRefIndices(pendingIndexBatch)
        }
        if (pendingFtsBatch.isNotEmpty()) {
            runCatching { dao.replaceEntryFtsBatch(pendingFtsBatch) }
        }
        indexedCount
    }

    suspend fun searchEntryIdsFullText(rawQuery: String): Set<String> = withContext(Dispatchers.IO) {
        val parsed = AdvancedSearchMatcher.parse(rawQuery)
        val ftsQuery = parsed.ftsCandidateQuery() ?: return@withContext emptySet()
        runCatching { dao.searchEntryIdsByFts(ftsQuery).toHashSet() }
            .getOrDefault(emptySet())
    }

    suspend fun searchEntriesMatchingAdvanced(
        rawQuery: String,
        targetKey: String
    ): Map<String, Int> = withContext(Dispatchers.IO) {
        val parsed = AdvancedSearchMatcher.parse(rawQuery)
        if (!parsed.hasPositiveTerms) return@withContext emptyMap()

        val allEntities = dao.getAllEntriesOnce()
        if (allEntities.isEmpty()) return@withContext emptyMap()

        val ftsQuery = if (targetKey == "all" || targetKey == "content") {
            parsed.ftsCandidateQuery()
        } else null
        val ftsCandidates: Set<String>? = if (ftsQuery != null) {
            runCatching { dao.searchEntryIdsByFts(ftsQuery).toHashSet() }.getOrNull()
        } else null

        val scores = LinkedHashMap<String, Int>()
        for (entity in allEntities) {
            yield()
            val domain = entity.toDomain()
            val titleHaystack = buildString {
                append(domain.title)
                if (domain.subtitle.isNotBlank()) append(' ').append(domain.subtitle)
                if (domain.primaryText.isNotBlank()) append(' ').append(domain.primaryText)
            }
            val tagsHaystack = buildString {
                domain.tags.forEach { append(it).append(' ') }
                domain.symbols.forEach { append(it).append(' ') }
            }

            when (targetKey) {
                "title" -> {
                    if (parsed.matches(titleHaystack)) {
                        var score = parsed.relevanceScore(titleHaystack)
                        if (domain.title.equals(rawQuery.trim(), ignoreCase = true)) score += 300
                        if (domain.pinned) score += 20
                        scores[domain.id] = score
                    }
                }
                "tags" -> {
                    if (parsed.matches(tagsHaystack)) {
                        var score = parsed.relevanceScore(tagsHaystack)
                        if (domain.pinned) score += 20
                        scores[domain.id] = score
                    }
                }
                "content" -> {
                    val isCandidate = ftsCandidates == null ||
                        domain.id in ftsCandidates ||
                        entity.content.length <= INLINE_CONTENT_LIMIT
                    if (!isCandidate) continue
                    val fullEntry = hydrateEntityPublic(entity)
                    val contentHaystack = buildString {
                        if (fullEntry.essence.isNotBlank()) append(fullEntry.essence).append(' ')
                        if (fullEntry.primaryText.isNotBlank()) append(fullEntry.primaryText).append(' ')
                        append(fullEntry.content)
                    }
                    if (parsed.matches(contentHaystack)) {
                        var score = parsed.relevanceScore(contentHaystack)
                        if (fullEntry.pinned) score += 20
                        scores[fullEntry.id] = score
                    }
                }
                else -> {
                    // "all": check metadata immediately; hydrate blob only if FTS matched or metadata didn't already confirm a miss on huge unindexed blobs
                    val inFts = ftsCandidates == null || domain.id in ftsCandidates
                    val quickMetaMatch = parsed.matches("$titleHaystack $tagsHaystack ${domain.essence}")
                    val fullEntry = if (inFts || entity.content.length <= INLINE_CONTENT_LIMIT) {
                        hydrateEntityPublic(entity)
                    } else if (quickMetaMatch) {
                        hydrateEntityPublic(entity)
                    } else {
                        null
                    }
                    if (fullEntry != null) {
                        val fullHaystack = buildString {
                            append(fullEntry.title).append(' ')
                            if (fullEntry.subtitle.isNotBlank()) append(fullEntry.subtitle).append(' ')
                            if (fullEntry.essence.isNotBlank()) append(fullEntry.essence).append(' ')
                            if (fullEntry.primaryText.isNotBlank()) append(fullEntry.primaryText).append(' ')
                            fullEntry.tags.forEach { append(it).append(' ') }
                            fullEntry.symbols.forEach { append(it).append(' ') }
                            append(fullEntry.content)
                        }
                        if (parsed.matches(fullHaystack)) {
                            var score = parsed.relevanceScore(fullHaystack)
                            if (fullEntry.title.equals(rawQuery.trim(), ignoreCase = true)) score += 350
                            else if (parsed.matches(titleHaystack)) score += 120
                            if (fullEntry.pinned) score += 20
                            scores[fullEntry.id] = score
                        }
                    }
                }
            }
        }
        scores
    }

    private fun parseDedupeContentLength(row: EntryDedupeRow): Int {
        if (row.contentHead.startsWith(BLOB_PREFIX)) {
            val afterPrefix = row.contentHead.removePrefix(BLOB_PREFIX)
            val colonIdx = afterPrefix.lastIndexOf(':')
            if (colonIdx >= 0) {
                afterPrefix.substring(colonIdx + 1).toIntOrNull()?.let { return it }
            }
        }
        return row.contentLength
    }
    val collectionsFlow: Flow<List<CollectionItem>> =
        dao.observeCollections()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    val peopleFlow: Flow<List<PersonItem>> =
        dao.observePeople()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    val entriesFlow: Flow<List<JournalEntry>> =
        combine(dao.observeEntryListRows(), dao.observeBibleRefIndex()) { rows, indexRows ->
            seedBibleRefIndexIntoMemory(indexRows)
            val indexById = indexRows.associateBy { it.entryId }
            rows.map { row -> toLightweightEntry(row, indexById[row.id]) }
        }
            .flowOn(Dispatchers.IO)
            .catch { err ->
                Log.e("SanctuaryRepo", "entriesFlow failed (recovering safely)", err)
                runCatching { repairOversizedEntries() }
                emit(emptyList())
            }

    val bibleModulesFlow: Flow<List<SqliteBibleModule>> = bibleLibrary.modulesFlow

    val biblePassagesCountFlow: Flow<Int> =
        bibleLibrary.modulesFlow
            .map { it.size }
            .catch { err ->
                Log.e("SanctuaryRepo", "biblePassagesCountFlow failed", err)
                emit(0)
            }

    val readingStatesMapFlow: Flow<Map<String, EntryReadingState>> =
        dao.observeReadingStates()
            .map { list ->
                list.associate { it.entryId to it.toDomain() }
            }
            .flowOn(Dispatchers.Default)
            .catch { err ->
                Log.e("SanctuaryRepo", "readingStatesMapFlow failed", err)
                emit(emptyMap())
            }

    val attachmentsFlow: Flow<List<EntryAttachment>> =
        dao.observeAllAttachments()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.IO)
            .catch { err ->
                Log.e("SanctuaryRepo", "attachmentsFlow failed", err)
                emit(emptyList())
            }

    val prayersFlow: Flow<List<PrayerItem>> =
        dao.observePrayers()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)
            .catch { err ->
                Log.e("SanctuaryRepo", "prayersFlow failed", err)
                emit(emptyList())
            }

    val commentaryModulesFlow: Flow<List<SqliteCommentaryModule>> = bibleResources.commentaryModulesFlow
    val dictionaryModulesFlow: Flow<List<SqliteDictionaryModule>> = bibleResources.dictionaryModulesFlow

    val displaySettingsFlow: Flow<DisplaySettings> = settings.displaySettingsFlow

    /**
     * Automatically heals any legacy row that exceeds Android SQLite's 2 MB CursorWindow ceiling
     * by streaming its content via SQLite substr() directly into a local UTF-8 blob file
     * so the book remains ONE single entry with zero data loss and zero CursorWindow crashes.
     */
    suspend fun repairOversizedEntries() = withContext(Dispatchers.IO) {
        val oversized = runCatching { dao.getOversizedEntriesOnce() }.getOrDefault(emptyList())
        if (oversized.isEmpty()) return@withContext
        val sliceSize = ImportExportManager.MAX_SAFE_ENTRY_CHARS
        for (row in oversized) {
            runCatching {
                val target = safeBlobFile(row.id)
                val tmp = File(blobDir, "${target.name}.tmp")
                var totalChars = 0
                FileOutputStream(tmp).bufferedWriter(Charsets.UTF_8).use { writer ->
                    var offset = 1 // SQLite substr is 1-based
                    while (offset <= row.charLen) {
                        val piece = dao.getEntryContentSlice(row.id, offset, sliceSize).orEmpty()
                        if (piece.isEmpty()) break
                        writer.write(piece)
                        totalChars += piece.length
                        offset += piece.length
                    }
                }
                if (totalChars > 0) {
                    if (!tmp.renameTo(target)) {
                        tmp.copyTo(target, overwrite = true)
                        tmp.delete()
                    }
                    dao.updateEntryContent(row.id, "$BLOB_PREFIX${row.id}:$totalChars")
                } else {
                    tmp.delete()
                }
            }
        }
    }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        // Heal any pre-existing oversized rows BEFORE Room observers touch the entries table
        runCatching { repairOversizedEntries() }

        // Remove any legacy pre-installed Room Bible passages (Bibles now live as .sqlite3 files in Bibel/)
        val legacyBibleCount = runCatching { dao.countBiblePassages() }.getOrDefault(0)
        if (legacyBibleCount > 0) {
            runCatching { dao.deleteAllBiblePassages() }
            invalidateBibleCache()
        }

        val modules = bibleLibrary.refresh()
        runCatching { bibleResources.refreshAll() }
        val currentActive = settings.getDisplaySettingsOnce().activeTranslation
        if (modules.isEmpty()) {
            if (currentActive.isNotBlank()) {
                settings.updateSettings(bumpTimestamp = false) { it.copy(activeTranslation = "") }
            }
        } else {
            val resolved = bibleLibrary.resolveActiveModule(currentActive)
            if (resolved != null && currentActive != resolved.fileName) {
                settings.updateSettings(bumpTimestamp = false) { it.copy(activeTranslation = resolved.fileName) }
            }
        }

        val alreadySeeded = settings.isSeeded()
        if (!alreadySeeded) {
            settings.markSeeded()
        }
    }

    fun computeBibleHash(translation: String, passages: List<BiblePassageEntity>): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(translation.toByteArray(Charsets.UTF_8))
        md.update('|'.code.toByte())
        val sorted = passages.sortedBy { it.passageKey }
        for (p in sorted) {
            md.update(p.passageKey.toByteArray(Charsets.UTF_8))
            md.update('='.code.toByte())
            md.update(p.versesJson.toByteArray(Charsets.UTF_8))
            md.update('\n'.code.toByte())
        }
        val digest = md.digest()
        return buildString(digest.size * 2) {
            for (b in digest) {
                val v = b.toInt() and 0xFF
                if (v < 16) append('0')
                append(v.toString(16))
            }
        }
    }

    suspend fun ensureBibleSyncMetaPopulated(): BibleSyncMeta = withContext(Dispatchers.IO) {
        val existing = settings.getBibleSyncMetaOnce()
        if (existing.hash.isNotBlank() && existing.passageCount > 0 && existing.updatedAt > 0L) {
            return@withContext existing
        }
        val passages = dao.getAllBiblePassagesOnce()
        if (passages.isEmpty()) return@withContext existing
        val translation = passages.firstOrNull()?.translation?.ifBlank { null }
            ?: settings.getDisplaySettingsOnce().activeTranslation
        val hash = computeBibleHash(translation, passages)
        val inferredTs = when {
            existing.updatedAt > 0L -> existing.updatedAt
            passages.size > 400 || !translation.equals("SLT2000", ignoreCase = true) -> System.currentTimeMillis()
            else -> 1L
        }
        settings.updateBibleSyncMeta(
            translation = translation,
            passageCount = passages.size,
            hash = hash,
            updatedAt = inferredTs
        )
        BibleSyncMeta(
            translation = translation,
            passageCount = passages.size,
            hash = hash,
            updatedAt = inferredTs
        )
    }

    suspend fun getAllAiSessionBundlesOnce(): List<AiChatSessionBundle> = withContext(Dispatchers.IO) {
        val sessions = dao.getAllAiChatSessionsOnce()
        sessions.map { sess ->
            val msgs = dao.getAiChatMessagesOnce(sess.id).map { m ->
                AiChatMessage(
                    id = m.id,
                    sessionId = m.sessionId,
                    role = m.role,
                    content = m.content,
                    reasoning = m.reasoning,
                    createdAt = m.createdAt,
                    savedEntryId = m.savedEntryId
                )
            }
            AiChatSessionBundle(
                session = AiChatSession(
                    id = sess.id,
                    title = sess.title,
                    presetId = sess.presetId,
                    systemPrompt = sess.systemPrompt,
                    model = sess.model,
                    createdAt = sess.createdAt,
                    updatedAt = sess.updatedAt,
                    pinned = sess.pinned
                ),
                messages = msgs
            )
        }
    }

    private fun nowStamp(): String = SyncUtils.nowUtcStamp()

    suspend fun getAllDeletedItemsOnce(): List<DeletedItemEntity> = withContext(Dispatchers.IO) {
        dao.getAllDeletedItemsOnce()
    }

    suspend fun clearUserStoreForAccountSwitch() = withContext(Dispatchers.IO) {
        runCatching { blobDir.listFiles()?.forEach { it.delete() } }
        attachmentStorage.clearAllLocalFiles()
        blobPreviewCache.clear()
        seededIndexSignatures.clear()
        BibleParser.clearPersistedEntryRefs()
        dao.clearUserStoreForSwitch()
        settings.resetUserScopedTimestampsForAccountSwitch()
    }

    suspend fun saveEntry(
        entry: JournalEntry,
        notifyFolderSync: Boolean = true,
        preserveUpdatedTimestamp: Boolean = false
    ): JournalEntry = withContext(Dispatchers.IO) {
        val stamp = nowStamp()
        val existingEntity = dao.getEntryByIdOnce(entry.id)
        val existingFull = existingEntity?.let { hydrateEntity(it).toDomain() }
        // Safety invariant: never overwrite a full blob with a truncated deferred preview
        val safeContent = if (entry.isContentDeferred) {
            existingFull?.content ?: entry.content
        } else {
            entry.content
        }
        if (existingFull != null && !hasEntryContentOrMetaChanged(existingFull, entry.copy(content = safeContent))) {
            return@withContext existingFull.copy(
                contentLength = safeContent.length,
                isContentDeferred = false
            )
        }
        val resolvedUpdated = if (preserveUpdatedTimestamp && entry.updated.isNotBlank()) {
            entry.updated
        } else {
            stamp
        }
        val finalized = entry.copy(
            content = safeContent,
            contentLength = safeContent.length,
            isContentDeferred = false,
            created = entry.created.ifBlank { existingFull?.created?.ifBlank { stamp } ?: stamp },
            updated = resolvedUpdated
        )
        dao.removeDeletedItem("entry", finalized.id)
        dao.upsertEntry(dehydrateEntity(finalized.toEntity()))
        val indexRow = withContext(Dispatchers.Default) {
            buildIndexRowForFullEntry(finalized)
        }
        dao.upsertBibleRefIndex(indexRow)
        runCatching { dao.replaceEntryFts(buildFtsEntityForFullEntry(finalized)) }
        if (notifyFolderSync) notifyMutated("entry_saved", 700L)
        finalized
    }

    private fun hasEntryContentOrMetaChanged(a: JournalEntry, b: JournalEntry): Boolean {
        return a.domain != b.domain ||
            a.status != b.status ||
            a.pinned != b.pinned ||
            a.date != b.date ||
            a.timeOfDay != b.timeOfDay ||
            a.title != b.title ||
            a.subtitle != b.subtitle ||
            a.essence != b.essence ||
            a.primaryText != b.primaryText ||
            a.targetMinutes != b.targetMinutes ||
            a.collectionId != b.collectionId ||
            a.noteType != b.noteType ||
            a.bibleRef != b.bibleRef ||
            a.symbols != b.symbols ||
            a.tags != b.tags ||
            a.events != b.events ||
            a.content != b.content
    }

    suspend fun togglePinEntry(entryId: String): JournalEntry? = withContext(Dispatchers.IO) {
        val entity = dao.getEntryByIdOnce(entryId) ?: return@withContext null
        val stamp = nowStamp()
        val updatedEntity = entity.copy(pinned = !entity.pinned, updated = stamp)
        dao.removeDeletedItem("entry", entryId)
        dao.upsertEntry(updatedEntity)

        // Carry forward existing Bible ref index with the new updatedStamp (0 regex re-scans!)
        val prevIdx = dao.getBibleRefIndexOnce(entryId)
        if (prevIdx != null) {
            val carried = prevIdx.copy(updatedStamp = stamp)
            dao.upsertBibleRefIndex(carried)
            val refs = BibleParser.decodeRefsJson(carried.refsJson)
            BibleParser.seedPersistedEntryRefs(entryId, stamp, carried.contentLength, refs)
            seededIndexSignatures[entryId] = "$stamp|${carried.contentLength}"
        }
        notifyMutated("entry_pin", 700L)
        hydrateEntityPublic(updatedEntity)
    }

    suspend fun getAiTeacherSettingsOnce(): AiTeacherSettings = withContext(Dispatchers.IO) {
        settings.getAiTeacherSettingsOnce()
    }

    suspend fun mergeRemoteAiTeacherSettings(remote: AiTeacherSettings): Boolean = withContext(Dispatchers.IO) {
        settings.mergeRemoteAiTeacherSettings(remote)
    }

    suspend fun mergeRemoteAiSessionBundle(bundle: AiChatSessionBundle): Boolean = withContext(Dispatchers.IO) {
        val sess = bundle.session
        val tombstone = dao.getDeletedItemOnce("ai_session", sess.id)
        if (tombstone != null && tombstone.deletedAt >= sess.updatedAt) {
            return@withContext false
        }
        val existing = dao.getAiChatSessionOnce(sess.id)
        if (existing == null || sess.updatedAt > existing.updatedAt) {
            if (tombstone != null) dao.removeDeletedItem("ai_session", sess.id)
            dao.upsertAiChatSession(
                AiChatSessionEntity(
                    id = sess.id,
                    title = sess.title,
                    presetId = sess.presetId,
                    systemPrompt = sess.systemPrompt,
                    model = sess.model,
                    createdAt = sess.createdAt,
                    updatedAt = sess.updatedAt,
                    pinned = sess.pinned
                )
            )
            dao.deleteAiChatMessagesForSession(sess.id)
            if (bundle.messages.isNotEmpty()) {
                dao.upsertAiChatMessages(
                    bundle.messages.map { m ->
                        AiChatMessageEntity(
                            id = m.id,
                            sessionId = sess.id,
                            role = m.role,
                            content = m.content,
                            reasoning = m.reasoning,
                            createdAt = m.createdAt,
                            savedEntryId = m.savedEntryId
                        )
                    }
                )
            }
            true
        } else {
            false
        }
    }

    suspend fun getDisplaySettingsWithTimestampOnce(): Pair<DisplaySettings, Long> =
        withContext(Dispatchers.IO) {
            settings.getDisplaySettingsWithTimestampOnce()
        }

    suspend fun mergeRemoteDisplaySettingsBytes(
        remote: DisplaySettings,
        remoteUpdatedAt: Long,
        fontBytes: Map<String, ByteArray>
    ): Boolean = withContext(Dispatchers.IO) {
        val applied = settings.mergeRemoteDisplaySettings(remote, remoteUpdatedAt, fontBytes)
        if (applied) notifyMutated("cloud_display_settings", 1200L)
        applied
    }

    suspend fun getBibleSyncPayloadOnce(): BibleSyncPayload = withContext(Dispatchers.IO) {
        val meta = ensureBibleSyncMetaPopulated()
        val passages = dao.getAllBiblePassagesOnce()
        val translation = passages.firstOrNull()?.translation?.ifBlank { null } ?: meta.translation
        val hash = meta.hash.ifBlank { computeBibleHash(translation, passages) }
        BibleSyncPayload(
            translation = translation,
            passages = passages,
            updatedAt = meta.updatedAt.takeIf { it > 0L } ?: 1L,
            hash = hash
        )
    }

    suspend fun mergeRemoteBible(
        translation: String,
        passages: List<BiblePassageEntity>,
        updatedAt: Long,
        bibleHash: String
    ): Boolean = mergeRemoteBibleInternal(
        translation = translation,
        passages = passages,
        updatedAt = updatedAt,
        bibleHash = bibleHash,
        notifyFolderSync = true
    )

    suspend fun mergeRemoteBibleInternal(
        translation: String,
        passages: List<BiblePassageEntity>,
        updatedAt: Long,
        bibleHash: String,
        notifyFolderSync: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        if (passages.isEmpty()) return@withContext false
        val localMeta = ensureBibleSyncMetaPopulated()
        val effectiveRemoteHash = bibleHash.ifBlank { computeBibleHash(translation, passages) }
        if (localMeta.passageCount > 0 && effectiveRemoteHash == localMeta.hash && updatedAt <= localMeta.updatedAt) {
            return@withContext false
        }
        val shouldApply = updatedAt > localMeta.updatedAt ||
            localMeta.passageCount == 0 ||
            (updatedAt == localMeta.updatedAt && localMeta.updatedAt > 1L && effectiveRemoteHash != localMeta.hash)
        if (!shouldApply) return@withContext false

        dao.replaceBiblePassages(passages)
        invalidateBibleCache()
        val effectiveTs = maxOf(updatedAt, 1L)
        settings.updateSettings(bumpTimestamp = false) { it.copy(activeTranslation = translation) }
        settings.updateBibleSyncMeta(
            translation = translation,
            passageCount = passages.size,
            hash = effectiveRemoteHash,
            updatedAt = effectiveTs
        )
        if (notifyFolderSync) notifyMutated("cloud_bible", 1200L)
        true
    }

    suspend fun shouldApplyRemoteEntry(entryId: String, remoteUpdatedAt: Long): Boolean = withContext(Dispatchers.IO) {
        val tombstone = dao.getDeletedItemOnce("entry", entryId)
        if (tombstone != null && tombstone.deletedAt >= remoteUpdatedAt) {
            return@withContext false
        }
        val existing = dao.getEntryByIdOnce(entryId) ?: return@withContext true
        val localTs = SyncUtils.parseTimestampMillis(existing.updated)
        remoteUpdatedAt > localTs
    }

    suspend fun mergeRemoteEntry(entry: JournalEntry, remoteUpdatedAt: Long): Boolean = withContext(Dispatchers.IO) {
        val effectiveRemoteTs = remoteUpdatedAt.takeIf { it > 0L }
            ?: SyncUtils.parseTimestampMillis(entry.updated)
        val tombstone = dao.getDeletedItemOnce("entry", entry.id)
        if (tombstone != null && tombstone.deletedAt >= effectiveRemoteTs) {
            return@withContext false
        }

        val existing = dao.getEntryByIdOnce(entry.id)
        val localTs = existing?.let { SyncUtils.parseTimestampMillis(it.updated) } ?: -1L
        if (existing == null || effectiveRemoteTs > localTs) {
            if (tombstone != null) dao.removeDeletedItem("entry", entry.id)
            val normalizedUpdated = entry.updated.ifBlank { SyncUtils.formatUtcStamp(effectiveRemoteTs) }
            val normalizedCreated = entry.created.ifBlank { normalizedUpdated }
            val normalizedEntry = entry.copy(
                created = normalizedCreated,
                updated = normalizedUpdated,
                contentLength = entry.content.length,
                isContentDeferred = false
            )
            dao.upsertEntry(dehydrateEntity(normalizedEntry.toEntity()))
            val indexRow = withContext(Dispatchers.Default) {
                buildIndexRowForFullEntry(normalizedEntry)
            }
            dao.upsertBibleRefIndex(indexRow)
            runCatching { dao.replaceEntryFts(buildFtsEntityForFullEntry(normalizedEntry)) }
            notifyMutated("cloud_entry", 900L)
            true
        } else {
            false
        }
    }

    suspend fun mergeRemoteCollection(collection: CollectionItem): Boolean =
        mergeRemoteCollectionInternal(collection, notifyFolderSync = true)

    suspend fun mergeRemoteCollectionInternal(
        collection: CollectionItem,
        notifyFolderSync: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        if (dao.getDeletedItemOnce("collection", collection.id) != null) return@withContext false
        val existing = dao.getCollectionByIdOnce(collection.id)
        if (existing == null || existing.toDomain() != collection) {
            dao.upsertCollection(collection.toEntity())
            if (notifyFolderSync) notifyMutated("cloud_collection", 900L)
            true
        } else {
            false
        }
    }

    suspend fun mergeRemotePerson(person: PersonItem): Boolean =
        mergeRemotePersonInternal(person, notifyFolderSync = true)

    suspend fun mergeRemotePersonInternal(
        person: PersonItem,
        notifyFolderSync: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        if (dao.getDeletedItemOnce("person", person.id) != null) return@withContext false
        val existing = dao.getPersonByIdOnce(person.id)
        if (existing == null || existing.toDomain() != person) {
            dao.upsertPerson(person.toEntity())
            if (notifyFolderSync) notifyMutated("cloud_person", 900L)
            true
        } else {
            false
        }
    }

    suspend fun mergeRemoteReadingState(state: EntryReadingState): Boolean =
        mergeRemoteReadingStateInternal(state, notifyFolderSync = true)

    suspend fun mergeRemoteReadingStateInternal(
        state: EntryReadingState,
        notifyFolderSync: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        if (dao.getDeletedItemOnce("entry", state.entryId) != null && dao.getEntryByIdOnce(state.entryId) == null) {
            return@withContext false
        }
        val existing = dao.getReadingStateOnce(state.entryId)?.toDomain()
        if (existing == null || state.lastReadAt > existing.lastReadAt) {
            dao.upsertReadingState(state.toEntity())
            if (notifyFolderSync) notifyMutated("cloud_reading_state", 1800L)
            true
        } else {
            false
        }
    }

    suspend fun applyRemoteDeletion(
        itemType: String,
        itemId: String,
        deletedAt: Long,
        notifyFolderSync: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        if (deletedAt <= 0L || itemId.isBlank()) return@withContext false
        when (itemType) {
            "entry" -> {
                val existing = dao.getEntryByIdOnce(itemId)
                val localTs = existing?.let { SyncUtils.parseTimestampMillis(it.updated) } ?: 0L
                if (existing != null && localTs > deletedAt) {
                    dao.removeDeletedItem("entry", itemId)
                    return@withContext false
                }
                val prevDel = dao.getDeletedItemOnce("entry", itemId)?.deletedAt ?: 0L
                if (deletedAt > prevDel) {
                    dao.upsertDeletedItem(DeletedItemEntity("entry", itemId, deletedAt))
                }
                if (existing != null) {
                    val atts = dao.getAttachmentsForEntryOnce(itemId).map { it.toDomain() }
                    dao.deleteAttachmentsForEntry(itemId)
                    atts.forEach { attachmentStorage.deleteLocalFile(it) }
                    dao.deleteEntry(itemId)
                    dao.deleteReadingState(itemId)
                    dao.deleteBibleRefIndex(itemId)
                    runCatching { dao.deleteEntryFts(itemId) }
                    seededIndexSignatures.remove(itemId)
                    BibleParser.clearPersistedEntryRefs(itemId)
                    deleteBlobForEntry(itemId)
                    if (notifyFolderSync) notifyMutated("cloud_delete_entry", 900L)
                    true
                } else {
                    false
                }
            }
            "collection" -> {
                val existing = dao.getCollectionByIdOnce(itemId)
                val prevDel = dao.getDeletedItemOnce("collection", itemId)?.deletedAt ?: 0L
                if (deletedAt > prevDel) {
                    dao.upsertDeletedItem(DeletedItemEntity("collection", itemId, deletedAt))
                }
                if (existing != null) {
                    dao.clearCollectionFromEntries(itemId)
                    dao.deleteCollection(itemId)
                    if (notifyFolderSync) notifyMutated("cloud_delete_collection", 900L)
                    true
                } else {
                    false
                }
            }
            "person" -> {
                val existing = dao.getPersonByIdOnce(itemId)
                val prevDel = dao.getDeletedItemOnce("person", itemId)?.deletedAt ?: 0L
                if (deletedAt > prevDel) {
                    dao.upsertDeletedItem(DeletedItemEntity("person", itemId, deletedAt))
                }
                if (existing != null) {
                    dao.deletePerson(itemId)
                    if (notifyFolderSync) notifyMutated("cloud_delete_person", 900L)
                    true
                } else {
                    false
                }
            }
            "ai_session" -> {
                val existing = dao.getAiChatSessionOnce(itemId)
                if (existing != null && existing.updatedAt > deletedAt) {
                    dao.removeDeletedItem("ai_session", itemId)
                    return@withContext false
                }
                val prevDel = dao.getDeletedItemOnce("ai_session", itemId)?.deletedAt ?: 0L
                if (deletedAt > prevDel) {
                    dao.upsertDeletedItem(DeletedItemEntity("ai_session", itemId, deletedAt))
                }
                if (existing != null) {
                    dao.deleteAiSessionWithMessages(itemId)
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }

    suspend fun getBibleExplorerSyncBundleOnce(): Pair<BibleExplorerState, Long> = withContext(Dispatchers.IO) {
        settings.getBibleExplorerSyncBundleOnce()
    }

    suspend fun mergeRemoteBibleExplorerState(
        remote: BibleExplorerState,
        updatedAt: Long
    ): Boolean = withContext(Dispatchers.IO) {
        val applied = settings.mergeRemoteBibleExplorerState(remote, updatedAt)
        if (applied) notifyMutated("cloud_bible_explorer", 1200L)
        applied
    }

    suspend fun addAttachmentsFromUris(
        entryId: String,
        domain: DomainType,
        entryDate: String,
        uris: List<Uri>
    ): List<EntryAttachment> = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext emptyList()
        val added = mutableListOf<EntryAttachment>()
        for (uri in uris) {
            val att = attachmentStorage.importUriToEntry(
                uri = uri,
                entryId = entryId,
                domain = domain,
                entryDate = entryDate
            )
            dao.upsertAttachment(att.toEntity())
            added.add(att)
        }
        if (added.isNotEmpty()) {
            notifyMutated("add_attachments", 1200L)
        }
        added
    }

    suspend fun deleteAttachment(attachment: EntryAttachment) = withContext(Dispatchers.IO) {
        dao.upsertDeletedItem(DeletedItemEntity("attachment", attachment.id, System.currentTimeMillis()))
        dao.deleteAttachment(attachment.id)
        attachmentStorage.deleteLocalFile(attachment)
        notifyMutated("delete_attachment", 1000L)
    }

    suspend fun renameAttachment(attachmentId: String, newName: String): EntryAttachment? =
        withContext(Dispatchers.IO) {
            val entity = dao.getAttachmentByIdOnce(attachmentId) ?: return@withContext null
            val current = entity.toDomain()
            val clean = AttachmentStorageManager.sanitizeFileName(newName)
            val ext = current.fileName.substringAfterLast('.', "")
            val finalName = if ('.' !in clean && ext.isNotBlank()) "$clean.$ext" else clean
            if (finalName == current.fileName) return@withContext current
            val updated = current.copy(fileName = finalName)
            dao.upsertAttachment(updated.toEntity())
            notifyMutated("rename_attachment", 1000L)
            updated
        }

    suspend fun restoreAttachments(attachments: List<EntryAttachment>) = withContext(Dispatchers.IO) {
        if (attachments.isEmpty()) return@withContext
        attachments.forEach { dao.removeDeletedItem("attachment", it.id) }
        dao.upsertAttachments(attachments.map { it.toEntity() })
        notifyMutated("restore_attachments", 900L)
    }

    suspend fun getDeletedAttachmentsMapOnce(): Map<String, Long> = withContext(Dispatchers.IO) {
        dao.getAllDeletedItemsOnce()
            .asSequence()
            .filter { it.itemType == "attachment" }
            .associate { it.itemId to it.deletedAt }
    }

    suspend fun mergeRemoteAttachmentInternal(
        remote: EntryAttachment,
        notifyFolderSync: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        val tombstone = dao.getDeletedItemOnce("attachment", remote.id)
        if (tombstone != null && tombstone.deletedAt > remote.createdAt) {
            return@withContext false
        }
        val existing = dao.getAttachmentByIdOnce(remote.id)?.toDomain()
        if (existing != null &&
            existing.entryId == remote.entryId &&
            existing.fileName == remote.fileName &&
            existing.mimeType == remote.mimeType &&
            existing.mediaKind == remote.mediaKind &&
            existing.relativePath == remote.relativePath &&
            existing.sizeBytes == remote.sizeBytes &&
            existing.durationMs == remote.durationMs &&
            existing.width == remote.width &&
            existing.height == remote.height
        ) {
            return@withContext false
        }
        dao.upsertAttachment(remote.toEntity())
        if (notifyFolderSync) {
            notifyMutated("merge_remote_attachment", 1000L)
        }
        true
    }

    suspend fun applyRemoteAttachmentDeletionInternal(
        attachmentId: String,
        deletedAt: Long
    ): Boolean = withContext(Dispatchers.IO) {
        val existingTombstone = dao.getDeletedItemOnce("attachment", attachmentId)
        val effectiveDeletedAt = maxOf(deletedAt, existingTombstone?.deletedAt ?: 0L)
        if (existingTombstone == null || effectiveDeletedAt > existingTombstone.deletedAt) {
            dao.upsertDeletedItem(DeletedItemEntity("attachment", attachmentId, effectiveDeletedAt))
        }
        val existing = dao.getAttachmentByIdOnce(attachmentId)?.toDomain() ?: return@withContext false
        if (effectiveDeletedAt < existing.createdAt) {
            return@withContext false
        }
        dao.deleteAttachment(attachmentId)
        attachmentStorage.deleteLocalFile(existing)
        true
    }

    suspend fun deleteAttachmentsForEntryPermanent(entryId: String) = withContext(Dispatchers.IO) {
        val list = dao.getAttachmentsForEntryOnce(entryId).map { it.toDomain() }
        val now = System.currentTimeMillis()
        list.forEach { dao.upsertDeletedItem(DeletedItemEntity("attachment", it.id, now)) }
        dao.deleteAttachmentsForEntry(entryId)
        list.forEach { attachmentStorage.deleteLocalFile(it) }
    }

    suspend fun deleteEntry(id: String): Long = withContext(Dispatchers.IO) {
        val deletedAt = System.currentTimeMillis()
        val entryAtts = dao.getAttachmentsForEntryOnce(id)
        entryAtts.forEach { dao.upsertDeletedItem(DeletedItemEntity("attachment", it.id, deletedAt)) }
        dao.upsertDeletedItem(DeletedItemEntity("entry", id, deletedAt))
        dao.deleteAttachmentsForEntry(id)
        dao.deleteEntry(id)
        dao.deleteReadingState(id)
        dao.deleteBibleRefIndex(id)
        runCatching { dao.deleteEntryFts(id) }
        seededIndexSignatures.remove(id)
        BibleParser.clearPersistedEntryRefs(id)
        deleteBlobForEntry(id)
        notifyMutated("delete_entry", 700L)
        deletedAt
    }

    suspend fun deleteAiSession(sessionId: String): Long = withContext(Dispatchers.IO) {
        val deletedAt = System.currentTimeMillis()
        dao.upsertDeletedItem(DeletedItemEntity("ai_session", sessionId, deletedAt))
        dao.deleteAiSessionWithMessages(sessionId)
        deletedAt
    }

    suspend fun saveReadingProgress(
        entryId: String,
        progress: Float,
        chapterIndex: Int,
        chapterTitle: String
    ): EntryReadingState = withContext(Dispatchers.IO) {
        val current = dao.getReadingStateOnce(entryId)?.toDomain() ?: EntryReadingState(entryId = entryId)
        val clampedProgress = progress.coerceIn(0f, 1f)
        val safeChapter = chapterIndex.coerceAtLeast(0)
        if (kotlin.math.abs(current.progress - clampedProgress) < 0.005f &&
            current.chapterIndex == safeChapter &&
            current.lastChapterTitle == chapterTitle
        ) {
            return@withContext current
        }
        val updated = current.copy(
            lastReadAt = System.currentTimeMillis(),
            progress = clampedProgress,
            chapterIndex = safeChapter,
            lastChapterTitle = chapterTitle
        )
        dao.upsertReadingState(updated.toEntity())
        // Deliberately do NOT trigger notifyMutated / folder sync on passive reading progress:
        // reading/opening entries must never cause automatic JSON file writes.
        updated
    }

    suspend fun addBookmark(
        entryId: String,
        chapterIndex: Int,
        progress: Float,
        chapterTitle: String,
        snippet: String,
        label: String = "",
        note: String = "",
        category: String = BookmarkCategory.GENERAL.id,
        pinned: Boolean = false
    ): EntryReadingState = withContext(Dispatchers.IO) {
        val current = dao.getReadingStateOnce(entryId)?.toDomain() ?: EntryReadingState(entryId = entryId)
        val bm = ReadingBookmark(
            id = "bm-${System.currentTimeMillis()}",
            chapterIndex = chapterIndex,
            progress = progress.coerceIn(0f, 1f),
            chapterTitle = chapterTitle,
            snippet = snippet.take(180),
            label = label.trim().take(120),
            note = note.trim().take(600),
            category = BookmarkCategory.fromId(category).id,
            pinned = pinned,
            createdAt = System.currentTimeMillis()
        )
        val updated = current.copy(
            lastReadAt = System.currentTimeMillis(),
            bookmarks = listOf(bm) + current.bookmarks
        )
        dao.upsertReadingState(updated.toEntity())
        notifyMutated("add_bookmark", 900L)
        updated
    }

    suspend fun updateBookmark(
        entryId: String,
        bookmark: ReadingBookmark
    ): EntryReadingState? = withContext(Dispatchers.IO) {
        val current = dao.getReadingStateOnce(entryId)?.toDomain() ?: return@withContext null
        val sanitized = bookmark.copy(
            label = bookmark.label.trim().take(120),
            note = bookmark.note.trim().take(600),
            category = BookmarkCategory.fromId(bookmark.category).id
        )
        val existingBm = current.bookmarks.firstOrNull { it.id == bookmark.id }
        if (existingBm == sanitized) return@withContext current
        val updated = current.copy(
            lastReadAt = System.currentTimeMillis(),
            bookmarks = current.bookmarks.map { if (it.id == bookmark.id) sanitized else it }
        )
        dao.upsertReadingState(updated.toEntity())
        notifyMutated("update_bookmark", 900L)
        updated
    }

    suspend fun toggleBookmarkPinned(
        entryId: String,
        bookmarkId: String
    ): EntryReadingState? = withContext(Dispatchers.IO) {
        val current = dao.getReadingStateOnce(entryId)?.toDomain() ?: return@withContext null
        val updated = current.copy(
            lastReadAt = System.currentTimeMillis(),
            bookmarks = current.bookmarks.map {
                if (it.id == bookmarkId) it.copy(pinned = !it.pinned) else it
            }
        )
        dao.upsertReadingState(updated.toEntity())
        notifyMutated("toggle_bookmark_pin", 900L)
        updated
    }

    suspend fun removeBookmark(entryId: String, bookmarkId: String): EntryReadingState? = withContext(Dispatchers.IO) {
        val current = dao.getReadingStateOnce(entryId)?.toDomain() ?: return@withContext null
        val updated = current.copy(
            lastReadAt = System.currentTimeMillis(),
            bookmarks = current.bookmarks.filterNot { it.id == bookmarkId }
        )
        dao.upsertReadingState(updated.toEntity())
        notifyMutated("remove_bookmark", 900L)
        updated
    }

    suspend fun addHighlight(
        entryId: String,
        chapterIndex: Int,
        text: String,
        colorHex: String,
        note: String = "",
        tags: List<String> = emptyList()
    ): EntryReadingState? = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext null
        val current = dao.getReadingStateOnce(entryId)?.toDomain() ?: EntryReadingState(entryId = entryId)
        val hl = TextHighlight(
            id = "hl-${System.currentTimeMillis()}",
            chapterIndex = chapterIndex,
            text = clean,
            colorHex = colorHex,
            note = note.trim(),
            tags = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            createdAt = System.currentTimeMillis()
        )
        val updated = current.copy(
            lastReadAt = System.currentTimeMillis(),
            highlights = listOf(hl) + current.highlights
        )
        dao.upsertReadingState(updated.toEntity())
        notifyMutated("add_highlight", 900L)
        updated
    }

    suspend fun updateHighlight(
        entryId: String,
        highlight: TextHighlight
    ): EntryReadingState? = withContext(Dispatchers.IO) {
        val current = dao.getReadingStateOnce(entryId)?.toDomain() ?: return@withContext null
        val normalized = highlight.copy(
            text = highlight.text.trim(),
            note = highlight.note.trim(),
            tags = highlight.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        )
        val replaced = current.highlights.map { existing ->
            if (existing.id == normalized.id) normalized else existing
        }
        val updated = current.copy(
            lastReadAt = System.currentTimeMillis(),
            highlights = replaced
        )
        dao.upsertReadingState(updated.toEntity())
        notifyMutated("update_highlight", 900L)
        updated
    }

    suspend fun removeHighlight(entryId: String, highlightId: String): EntryReadingState? = withContext(Dispatchers.IO) {
        val current = dao.getReadingStateOnce(entryId)?.toDomain() ?: return@withContext null
        val updated = current.copy(
            lastReadAt = System.currentTimeMillis(),
            highlights = current.highlights.filterNot { it.id == highlightId }
        )
        dao.upsertReadingState(updated.toEntity())
        notifyMutated("remove_highlight", 900L)
        updated
    }

    suspend fun resetReadingProgress(entryId: String): EntryReadingState? = withContext(Dispatchers.IO) {
        val current = dao.getReadingStateOnce(entryId)?.toDomain() ?: return@withContext null
        val updated = current.copy(
            lastReadAt = System.currentTimeMillis(),
            progress = 0f,
            chapterIndex = 0,
            lastChapterTitle = ""
        )
        dao.upsertReadingState(updated.toEntity())
        notifyMutated("reset_progress", 1200L)
        updated
    }

    suspend fun restoreEntry(entry: JournalEntry): JournalEntry = withContext(Dispatchers.IO) {
        val stamp = nowStamp()
        val restored = entry.copy(
            updated = stamp,
            contentLength = entry.content.length,
            isContentDeferred = false
        )
        dao.removeDeletedItem("entry", restored.id)
        dao.upsertEntry(dehydrateEntity(restored.toEntity()))
        val indexRow = withContext(Dispatchers.Default) {
            buildIndexRowForFullEntry(restored)
        }
        dao.upsertBibleRefIndex(indexRow)
        runCatching { dao.replaceEntryFts(buildFtsEntityForFullEntry(restored)) }
        notifyMutated("restore_entry", 700L)
        restored
    }

    suspend fun saveCollection(item: CollectionItem, notifyFolderSync: Boolean = true) = withContext(Dispatchers.IO) {
        val existing = dao.getCollectionByIdOnce(item.id)?.toDomain()
        val hasTombstone = dao.getDeletedItemOnce("collection", item.id) != null
        if (existing == item && !hasTombstone) return@withContext
        dao.removeDeletedItem("collection", item.id)
        dao.upsertCollection(item.toEntity())
        if (notifyFolderSync) notifyMutated("save_collection", 800L)
    }

    suspend fun deleteCollection(id: String): Long = withContext(Dispatchers.IO) {
        val deletedAt = System.currentTimeMillis()
        dao.upsertDeletedItem(DeletedItemEntity("collection", id, deletedAt))
        dao.clearCollectionFromEntries(id)
        dao.deleteCollection(id)
        notifyMutated("delete_collection", 800L)
        deletedAt
    }

    suspend fun restoreCollection(item: CollectionItem, affectedEntries: List<JournalEntry>): List<JournalEntry> =
        withContext(Dispatchers.IO) {
            val stamp = nowStamp()
            val updatedEntries = affectedEntries.map { entry ->
                val fullContent = if (entry.isContentDeferred) {
                    dao.getEntryByIdOnce(entry.id)?.let { hydrateEntity(it).content } ?: entry.content
                } else entry.content
                entry.copy(
                    content = fullContent,
                    contentLength = fullContent.length,
                    isContentDeferred = false,
                    updated = stamp
                )
            }
            dao.removeDeletedItem("collection", item.id)
            dao.upsertCollection(item.toEntity())
            dao.upsertEntries(updatedEntries.map { dehydrateEntity(it.toEntity()) })
            for (u in updatedEntries) {
                val indexRow = withContext(Dispatchers.Default) { buildIndexRowForFullEntry(u) }
                dao.upsertBibleRefIndex(indexRow)
                runCatching { dao.replaceEntryFts(buildFtsEntityForFullEntry(u)) }
            }
            notifyMutated("restore_collection", 800L)
            updatedEntries
        }

    suspend fun savePerson(item: PersonItem) = withContext(Dispatchers.IO) {
        val existing = dao.getPersonByIdOnce(item.id)?.toDomain()
        val hasTombstone = dao.getDeletedItemOnce("person", item.id) != null
        if (existing == item && !hasTombstone) return@withContext
        dao.removeDeletedItem("person", item.id)
        dao.upsertPerson(item.toEntity())
        notifyMutated("save_person", 800L)
    }

    suspend fun deletePerson(id: String): Long = withContext(Dispatchers.IO) {
        val deletedAt = System.currentTimeMillis()
        dao.upsertDeletedItem(DeletedItemEntity("person", id, deletedAt))
        dao.deletePerson(id)
        notifyMutated("delete_person", 800L)
        deletedAt
    }

    suspend fun restorePerson(item: PersonItem) = withContext(Dispatchers.IO) {
        dao.removeDeletedItem("person", item.id)
        dao.upsertPerson(item.toEntity())
        notifyMutated("restore_person", 800L)
    }

    suspend fun savePrayer(item: PrayerItem, notifyFolderSync: Boolean = true): PrayerItem = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val normalized = item.copy(
            id = item.id.ifBlank { "pr-${UUID.randomUUID().toString().take(8)}" },
            title = item.title.trim(),
            reason = item.reason.trim(),
            answerNote = item.answerNote.trim(),
            bibleRefText = item.bibleRefText.trim(),
            createdAt = if (item.createdAt > 0L) item.createdAt else now,
            updatedAt = now
        )
        dao.removeDeletedItem("prayer", normalized.id)
        dao.upsertPrayer(normalized.toEntity())
        if (notifyFolderSync) notifyMutated("save_prayer", 800L)
        normalized
    }

    suspend fun deletePrayer(id: String): Long = withContext(Dispatchers.IO) {
        val deletedAt = System.currentTimeMillis()
        dao.upsertDeletedItem(DeletedItemEntity("prayer", id, deletedAt))
        dao.deletePrayer(id)
        notifyMutated("delete_prayer", 800L)
        deletedAt
    }

    suspend fun restorePrayer(item: PrayerItem) = withContext(Dispatchers.IO) {
        dao.removeDeletedItem("prayer", item.id)
        dao.upsertPrayer(item.copy(updatedAt = System.currentTimeMillis()).toEntity())
        notifyMutated("restore_prayer", 800L)
    }

    suspend fun mergeRemotePrayerInternal(remote: PrayerItem, notifyFolderSync: Boolean = false): Boolean =
        withContext(Dispatchers.IO) {
            val tombstone = dao.getDeletedItemOnce("prayer", remote.id)
            if (tombstone != null && tombstone.deletedAt > remote.updatedAt) {
                return@withContext false
            }
            val existing = dao.getAllPrayersOnce().firstOrNull { it.id == remote.id }?.toDomain()
            if (existing != null && existing.updatedAt >= remote.updatedAt) {
                return@withContext false
            }
            dao.removeDeletedItem("prayer", remote.id)
            dao.upsertPrayer(remote.toEntity())
            if (notifyFolderSync) notifyMutated("merge_prayer", 800L)
            true
        }

    suspend fun getSnapshotForExport(): Triple<SanctuaryStoreData, String, List<BiblePassageEntity>> =
        withContext(Dispatchers.IO) {
            val cols = dao.getAllCollectionsOnce().map { it.toDomain() }
            val people = dao.getAllPeopleOnce().map { it.toDomain() }
            val entries = dao.getAllEntriesOnce().map { hydrateEntity(it).toDomain() }
            val readingStates = dao.getAllReadingStatesOnce().map { it.toDomain() }
            val attachments = dao.getAllAttachmentsOnce().map { it.toDomain() }
            val prayers = dao.getAllPrayersOnce().map { it.toDomain() }
            val passages = dao.getAllBiblePassagesOnce()
            val translation = passages.firstOrNull()?.translation ?: ""
            Triple(SanctuaryStoreData(cols, people, entries, readingStates, attachments, prayers), translation, passages)
        }

    suspend fun importJsonOrHtml(uri: Uri, mode: ImportMode): ImportResult = withContext(Dispatchers.IO) {
        val payload = importExport.parseJsonOrHtmlImport(uri)
        var entriesCount = 0
        var collectionsCount = 0
        var peopleCount = 0
        var readingStatesCount = 0
        var prayersCount = 0

        if (payload.store != null) {
            if (mode == ImportMode.REPLACE) {
                runCatching { blobDir.listFiles()?.forEach { it.delete() } }
                attachmentStorage.clearAllLocalFiles()
            }
            val colEntities = payload.store.collections.map { it.toEntity() }
            val perEntities = payload.store.people.map { it.toEntity() }
            val entEntities = payload.store.entries.map { dehydrateEntity(it.toEntity()) }
            val rsEntities = payload.store.readingStates.map { it.toEntity() }
            val attEntities = payload.store.attachments.map { it.toEntity() }
            val prayerEntities = payload.store.prayers.map { it.toEntity() }
            if (mode == ImportMode.REPLACE) {
                dao.replaceStore(colEntities, perEntities, entEntities, rsEntities, attEntities, prayerEntities)
            } else {
                dao.mergeStore(colEntities, perEntities, entEntities, rsEntities, attEntities, prayerEntities)
            }
            entriesCount = entEntities.size
            collectionsCount = colEntities.size
            peopleCount = perEntities.size
            readingStatesCount = rsEntities.size
            prayersCount = prayerEntities.size
        }

        if (payload.biblePassages.isNotEmpty()) {
            if (mode == ImportMode.REPLACE) {
                dao.replaceBiblePassages(payload.biblePassages)
            } else {
                dao.upsertBiblePassages(payload.biblePassages)
            }
            invalidateBibleCache()
            val resultingPassages = if (mode == ImportMode.REPLACE) payload.biblePassages else dao.getAllBiblePassagesOnce()
            val effectiveTranslation = payload.bibleTranslation?.ifBlank { null }
                ?: resultingPassages.firstOrNull()?.translation
                ?: settings.getDisplaySettingsOnce().activeTranslation
            settings.updateSettings(bumpTimestamp = true) { it.copy(activeTranslation = effectiveTranslation) }
            settings.updateBibleSyncMeta(
                translation = effectiveTranslation,
                passageCount = resultingPassages.size,
                hash = computeBibleHash(effectiveTranslation, resultingPassages),
                updatedAt = System.currentTimeMillis()
            )
        }

        payload.displaySettings?.let { importedDisplay ->
            settings.updateSettings(bumpTimestamp = true) { current ->
                importedDisplay.copy(
                    customFontId = current.customFontId,
                    customFonts = current.customFonts
                )
            }
        }

        val summaryParts = buildList {
            if (entriesCount > 0) add("$entriesCount Einträge")
            if (collectionsCount > 0) add("$collectionsCount Sammlungen")
            if (peopleCount > 0) add("$peopleCount Personen")
            if (prayersCount > 0) add("$prayersCount Gebete")
            if (readingStatesCount > 0) add("$readingStatesCount Lesestände")
            if (payload.biblePassages.isNotEmpty()) add("${payload.biblePassages.size} Bibelpassagen")
        }
        if (payload.store != null || payload.biblePassages.isNotEmpty() || payload.displaySettings != null) {
            notifyMutated("import_json", 1000L)
        }
        ImportResult(
            entriesCount = entriesCount,
            collectionsCount = collectionsCount,
            peopleCount = peopleCount,
            biblePassagesCount = payload.biblePassages.size,
            readingStatesCount = readingStatesCount,
            translationName = payload.bibleTranslation,
            summary = "Importiert (${if (mode == ImportMode.REPLACE) "Ersetzt" else "Zusammengeführt"}): ${summaryParts.joinToString(", ")}"
        )
    }

    suspend fun importMarkdownFiles(uris: List<Uri>, forceEbook: Boolean = false): ImportResult = withContext(Dispatchers.IO) {
        // Lightweight dedupe projection (title + logical char length, blob-aware without loading book bodies into RAM!)
        val existingKeys = dao.getEntryDedupeKeysOnce()
            .map { "${it.title.trim().lowercase()}|${parseDedupeContentLength(it)}" }
            .toHashSet()

        val stamp = nowStamp()
        val today = stamp.take(10)
        val batch = mutableListOf<EntryEntity>()
        var importedCount = 0
        var skippedCount = 0
        var failedCount = 0
        var totalParsed = 0

        for ((idx, uri) in uris.withIndex()) {
            val entriesFromUri = runCatching {
                importExport.parseSingleMarkdownUri(
                    uri = uri,
                    idx = idx,
                    forceEbook = forceEbook,
                    today = today,
                    now = stamp
                )
            }.onFailure { err ->
                Log.w("SanctuaryRepo", "Skipped unreadable Markdown URI #$idx", err)
                failedCount++
            }.getOrDefault(emptyList())

            for (entry in entriesFromUri) {
                totalParsed++
                val key = "${entry.title.trim().lowercase()}|${entry.content.length}"
                if (existingKeys.add(key)) {
                    batch.add(dehydrateEntity(entry.toEntity()))
                    importedCount++
                } else {
                    skippedCount++
                }
            }

            // Flush in small batches of 10 so RAM stays low even when importing 100+ large .md books
            if (batch.size >= 10) {
                dao.upsertEntries(batch.toList())
                batch.clear()
            }
        }

        if (batch.isNotEmpty()) {
            dao.upsertEntries(batch.toList())
            batch.clear()
        }

        if (totalParsed == 0) {
            error("Keine lesbaren Markdown-Dateien gefunden.")
        }

        val summary = buildString {
            val noun = if (forceEbook) {
                if (importedCount == 1) "eBook" else "eBooks"
            } else {
                if (importedCount == 1) "Markdown-Dokument" else "Markdown-Dokumente"
            }
            append("$importedCount $noun importiert")
            if (skippedCount > 0) append(" ($skippedCount Duplikat${if (skippedCount == 1) "" else "e"} übersprungen)")
            if (failedCount > 0) append(" · $failedCount nicht lesbar")
        }
        if (importedCount > 0) {
            notifyMutated("import_markdown", 1000L)
        }
        ImportResult(
            entriesCount = importedCount,
            summary = summary
        )
    }

    suspend fun importSqliteBible(uri: Uri, mode: ImportMode = ImportMode.MERGE): ImportResult = withContext(Dispatchers.IO) {
        if (mode == ImportMode.REPLACE) {
            bibleLibrary.listLocalFiles().forEach { bibleLibrary.deleteModule(it.name) }
        }
        val imported = bibleLibrary.importSqliteFile(uri)
        invalidateBibleCache()
        settings.updateSettings(bumpTimestamp = true) { it.copy(activeTranslation = imported.fileName) }
        notifyMutated("import_bible", 1000L)
        ImportResult(
            biblePassagesCount = 1,
            translationName = imported.shortBadge,
            summary = "Bibel „${imported.shortBadge}“ gespeichert."
        )
    }

    suspend fun selectActiveBible(fileName: String) = withContext(Dispatchers.IO) {
        val mod = bibleLibrary.resolveActiveModule(fileName) ?: return@withContext
        invalidateBibleCache()
        settings.updateSettings(bumpTimestamp = true) { it.copy(activeTranslation = mod.fileName) }
        notifyMutated("select_bible", 800L)
    }

    suspend fun deleteBibleModule(fileName: String): Boolean = withContext(Dispatchers.IO) {
        val deleted = bibleLibrary.deleteModule(fileName)
        invalidateBibleCache()
        val remaining = bibleLibrary.modulesFlow.value
        val cur = settings.getDisplaySettingsOnce().activeTranslation
        if (remaining.isEmpty()) {
            settings.updateSettings(bumpTimestamp = true) { it.copy(activeTranslation = "") }
        } else if (cur.equals(fileName, ignoreCase = true) || bibleLibrary.resolveActiveModule(cur) == null) {
            settings.updateSettings(bumpTimestamp = true) { it.copy(activeTranslation = remaining.first().fileName) }
        }
        if (deleted) {
            notifyMutated("delete_bible", 800L)
        }
        deleted
    }

    suspend fun refreshBibleLibrary(): List<SqliteBibleModule> = withContext(Dispatchers.IO) {
        invalidateBibleCache()
        val modules = bibleLibrary.refresh()
        val cur = settings.getDisplaySettingsOnce().activeTranslation
        if (modules.isEmpty()) {
            if (cur.isNotBlank()) {
                settings.updateSettings(bumpTimestamp = false) { it.copy(activeTranslation = "") }
            }
        } else {
            val resolved = bibleLibrary.resolveActiveModule(cur)
            if (resolved != null && cur != resolved.fileName) {
                settings.updateSettings(bumpTimestamp = false) { it.copy(activeTranslation = resolved.fileName) }
            }
        }
        modules
    }

    private suspend fun activeBibleFileName(): String? {
        val pref = settings.getDisplaySettingsOnce().activeTranslation
        return bibleLibrary.resolveActiveModule(pref)?.fileName
    }

    suspend fun getBibleChapterOnDemand(bookName: String, chapter: Int): List<BibleVerseLine> =
        withContext(Dispatchers.IO) {
            bibleLibrary.getChapterVerses(activeBibleFileName(), bookName, chapter)
        }

    suspend fun getBibleChapterInModule(
        moduleFileName: String?,
        bookName: String,
        chapter: Int
    ): List<BibleVerseLine> = withContext(Dispatchers.IO) {
        val target = moduleFileName?.takeIf { it.isNotBlank() } ?: activeBibleFileName()
        bibleLibrary.getChapterVerses(target, bookName, chapter)
    }

    suspend fun lookupBiblePassageOnDemand(ref: BibleRef): List<BibleVerseLine> =
        withContext(Dispatchers.IO) {
            bibleLibrary.lookupRef(activeBibleFileName(), ref)
        }

    suspend fun lookupBibleInModule(
        moduleFileName: String?,
        ref: BibleRef
    ): List<BibleVerseLine> = withContext(Dispatchers.IO) {
        val target = moduleFileName?.takeIf { it.isNotBlank() } ?: activeBibleFileName()
        bibleLibrary.lookupRef(target, ref)
    }

    suspend fun compareBibleRefAcrossModules(
        ref: BibleRef,
        excludeFileName: String? = null
    ): List<BibleComparisonItem> = withContext(Dispatchers.IO) {
        bibleLibrary.compareRefAcrossModules(ref, excludeFileName)
    }

    suspend fun searchBibleVerses(
        query: String,
        moduleFileName: String? = null,
        limit: Int = Int.MAX_VALUE
    ): List<BibleSearchHit> = withContext(Dispatchers.IO) {
        val target = moduleFileName?.takeIf { it.isNotBlank() } ?: activeBibleFileName()
        bibleLibrary.searchVerses(target, query, limit)
    }

    suspend fun getAvailableBibleChapters(
        bookName: String,
        moduleFileName: String? = null
    ): List<Int> = withContext(Dispatchers.IO) {
        val target = moduleFileName?.takeIf { it.isNotBlank() } ?: activeBibleFileName()
        bibleLibrary.getAvailableChapters(target, bookName)
    }

    suspend fun getAvailableBibleBookNumbers(
        moduleFileName: String? = null
    ): Set<Int> = withContext(Dispatchers.IO) {
        val target = moduleFileName?.takeIf { it.isNotBlank() } ?: activeBibleFileName()
        bibleLibrary.getAvailableBookNumbers(target)
    }

    suspend fun countTotalBibleVersesOnce(): Int = withContext(Dispatchers.IO) {
        bibleLibrary.countTotalVerses(activeBibleFileName())
    }

    suspend fun rollRandomBibleVerseOnDemand(
        prefs: BibleExplorerPrefs,
        excludeRefLabel: String? = null
    ): BibleExplorerVerse? = withContext(Dispatchers.IO) {
        bibleLibrary.rollRandomVerse(activeBibleFileName(), prefs, excludeRefLabel)
    }

    // ── MyBible Commentaries & Dictionaries ─────────────────────────────────

    suspend fun importCommentaryModule(uri: Uri): SqliteCommentaryModule = withContext(Dispatchers.IO) {
        val imported = bibleResources.importCommentaryFile(uri)
        notifyMutated("import_commentary", 900L)
        imported
    }

    suspend fun deleteCommentaryModule(fileName: String): Boolean = withContext(Dispatchers.IO) {
        val ok = bibleResources.deleteCommentaryModule(fileName)
        if (ok) notifyMutated("delete_commentary", 800L)
        ok
    }

    suspend fun refreshBibleResources() = withContext(Dispatchers.IO) {
        bibleResources.refreshAll()
    }

    suspend fun getCommentariesForVerse(
        bookName: String,
        chapter: Int,
        verse: Int,
        moduleFileName: String? = null
    ): List<CommentaryEntry> = bibleResources.getCommentariesForVerse(bookName, chapter, verse, moduleFileName)

    suspend fun getCommentariesForChapter(
        bookName: String,
        chapter: Int,
        moduleFileName: String? = null
    ): List<CommentaryEntry> = bibleResources.getCommentariesForChapter(bookName, chapter, moduleFileName)

    suspend fun getCommentaryAvailableBooks(moduleFileName: String? = null): Set<Int> =
        bibleResources.getCommentaryAvailableBooks(moduleFileName)

    suspend fun importDictionaryModule(uri: Uri): SqliteDictionaryModule = withContext(Dispatchers.IO) {
        val imported = bibleResources.importDictionaryFile(uri)
        notifyMutated("import_dictionary", 900L)
        imported
    }

    suspend fun deleteDictionaryModule(fileName: String): Boolean = withContext(Dispatchers.IO) {
        val ok = bibleResources.deleteDictionaryModule(fileName)
        if (ok) notifyMutated("delete_dictionary", 800L)
        ok
    }

    suspend fun listDictionaryTopics(
        moduleFileName: String?,
        query: String = "",
        limit: Int = 120
    ): List<DictionaryTopicItem> = bibleResources.listDictionaryTopics(moduleFileName, query, limit)

    suspend fun lookupDictionaryEntry(
        moduleFileName: String,
        topic: String
    ): DictionaryEntry? = bibleResources.lookupDictionaryEntry(moduleFileName, topic)

    suspend fun findTopicAcrossDictionaries(
        topic: String,
        preferStrongs: Boolean = false
    ): List<DictionaryEntry> = bibleResources.findTopicAcrossDictionaries(topic, preferStrongs)

    suspend fun findSimilarDictionaryTopics(
        moduleFileName: String,
        currentTopic: String,
        limit: Int = 12
    ): List<DictionaryTopicItem> = bibleResources.findSimilarTopics(moduleFileName, currentTopic, limit)

    private fun filterVerseRange(ref: BibleRef, lines: List<BibleVerseLine>): List<BibleVerseLine> {
        val ch = ref.chapter ?: return lines
        val vStart = ref.verseStart ?: return lines
        val vEnd = ref.verseEnd ?: vStart
        val filtered = lines.filter { line ->
            if (ref.chapterEnd != null && ref.chapterEnd != ch) {
                (line.chapter == ch && line.verse >= vStart) ||
                    (line.chapter in (ch + 1) until ref.chapterEnd) ||
                    (line.chapter == ref.chapterEnd && line.verse <= vEnd)
            } else {
                line.chapter == ch && line.verse in vStart..vEnd
            }
        }
        return filtered.ifEmpty { lines }
    }

    fun lookupBiblePassage(
        ref: BibleRef,
        passagesMap: Map<String, List<BibleVerseLine>>
    ): List<BibleVerseLine> {
        if (passagesMap.isEmpty()) return emptyList()
        val book = BibleParser.resolveBookName(ref.book) ?: ref.book
        val shortBook = BibleParser.shortNameFor(book)
        val ch = ref.chapter ?: return emptyList()
        val exactCandidates = listOf(
            ref.label,
            ref.longLabel,
            ref.label.replace('–', '-'),
            ref.label.replace('-', '–'),
            "$book $ch",
            "$shortBook $ch"
        ).distinct()
        for (key in exactCandidates) {
            val found = passagesMap[key]
            if (!found.isNullOrEmpty()) {
                return filterVerseRange(ref, found)
            }
        }
        return emptyList()
    }

    companion object {
        private const val INLINE_CONTENT_LIMIT = 32_000
        private const val DEFERRED_THRESHOLD_CHARS = 4_000
        private const val DEFERRED_PREVIEW_CHARS = 800
        private const val BLOB_PREFIX = "@@SANCTUARY_BLOB@@:"
        private val FTS_TOKEN_SPLIT_REGEX = Regex("""[^\p{L}\p{Nd}]+""")
    }
}
