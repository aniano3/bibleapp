package com.example.sync

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.util.Log
import androidx.compose.runtime.Immutable
import com.example.ai.AiChatMessage
import com.example.ai.AiChatSession
import com.example.ai.AiChatSessionBundle
import com.example.ai.AiTeacherFileCodec
import com.example.ai.AiTeacherSettings
import com.example.ai.CustomAiTeacher
import com.example.ai.normalizeDeepSeekModel
import com.example.data.AttachmentMediaKind
import com.example.data.AttachmentStorageManager
import com.example.data.BibleExplorerState
import com.example.data.BookmarkCategory
import com.example.data.CollectionItem
import com.example.data.DisplaySettings
import com.example.data.DisplaySettingsCodec
import com.example.data.DomainType
import com.example.data.EntryAttachment
import com.example.data.EntryReadingState
import com.example.data.EntryStatus
import com.example.data.FolderSyncConfig
import com.example.data.JournalEntry
import com.example.data.NoteScopeType
import com.example.data.PersonItem
import com.example.data.ReadingBookmark
import com.example.data.ReadingStateEntity
import com.example.data.SanctuaryJsonCodec
import com.example.data.SanctuaryRepository
import com.example.data.SettingsRepository
import com.example.data.TextHighlight
import com.example.domain.BibleParser
import com.example.domain.MarkdownParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

enum class FolderSyncPhase {
    DISABLED,
    IDLE,
    SYNCING,
    SYNCED,
    ERROR
}

@Immutable
data class FolderSyncState(
    val phase: FolderSyncPhase = FolderSyncPhase.DISABLED,
    val folderLabel: String = "",
    val trackedFilesCount: Int = 0,
    val lastSyncedAt: Long = 0L,
    val lastSummary: String = "",
    val errorMessage: String? = null
) {
    val statusLabel: String
        get() = when (phase) {
            FolderSyncPhase.DISABLED -> "Deaktiviert"
            FolderSyncPhase.IDLE -> "Bereit · $folderLabel"
            FolderSyncPhase.SYNCING -> lastSummary.ifBlank { "Synchronisiere Ordner…" }
            FolderSyncPhase.SYNCED -> if (trackedFilesCount > 0) {
                "Live-Sync · $trackedFilesCount Dateien"
            } else {
                "Live-Sync aktiv"
            }
            FolderSyncPhase.ERROR -> errorMessage ?: "Ordner-Sync fehlgeschlagen"
        }
}

data class FolderSyncRunOutcome(
    val summary: String,
    val pulledChanges: Boolean = false,
    val anyStorageChange: Boolean = false
)

data class DecodedFolderEntry(
    val entry: JournalEntry,
    val hadFrontmatterId: Boolean,
    val inferredSubJournalName: String? = null,
    val inferredCollectionName: String? = null,
    val hadFrontmatterUpdated: Boolean = false
)

data class DecodedFolderSettings(
    val display: DisplaySettings? = null,
    val displayUpdatedAt: Long = 0L,
    val aiSettings: AiTeacherSettings? = null,
    val bibleExplorer: BibleExplorerState? = null,
    val bibleExplorerUpdatedAt: Long = 0L
)

internal data class TrackedFolderEntry(
    val entryId: String,
    val relativePath: String,
    val docId: String,
    val updatedStamp: String,
    val contentHash: String,
    val lastKnownMtime: Long,
    val lastKnownSize: Long = -1L
)

internal data class TrackedAiTeacherFile(
    val teacherId: String,
    val fileName: String,
    val docId: String,
    val contentHash: String,
    val lastKnownMtime: Long,
    val lastKnownSize: Long = -1L
)

internal data class TrackedBibleFile(
    val fileName: String,
    val docId: String,
    val lastKnownMtime: Long,
    val lastKnownSize: Long = -1L
)

internal data class SyncedAttachmentRecord(
    val attachment: EntryAttachment,
    val safRelativePath: String
)

internal data class DecodedAttachmentsManifest(
    val attachments: List<SyncedAttachmentRecord>,
    val deleted: Map<String, Long>
)

internal data class FolderSyncIndex(
    val treeUri: String = "",
    var metaHash: String = "",
    var metaMtime: Long = 0L,
    var metaSize: Long = -1L,
    var settingsHash: String = "",
    var settingsMtime: Long = 0L,
    var settingsSize: Long = -1L,
    var aiHash: String = "",
    var aiMtime: Long = 0L,
    var aiSize: Long = -1L,
    var bibleHash: String = "",
    var bibleMtime: Long = 0L,
    var bibleSize: Long = -1L,
    var attachmentsHash: String = "",
    var attachmentsMtime: Long = 0L,
    var attachmentsSize: Long = -1L,
    val pushedFonts: MutableMap<String, Long> = LinkedHashMap(),
    val pushedAttachments: MutableMap<String, String> = LinkedHashMap(),
    val entries: MutableMap<String, TrackedFolderEntry> = LinkedHashMap(),
    val aiTeachers: MutableMap<String, TrackedAiTeacherFile> = LinkedHashMap(),
    val bibleFiles: MutableMap<String, TrackedBibleFile> = LinkedHashMap(),
    val commentaryFiles: MutableMap<String, TrackedBibleFile> = LinkedHashMap(),
    val dictionaryFiles: MutableMap<String, TrackedBibleFile> = LinkedHashMap()
)

object FolderSyncCodec {

    const val SYSTEM_FOLDER_NAME = "_System"
    const val FONTS_FOLDER_NAME = "fonts"
    const val ATTACHMENTS_FOLDER_NAME = "Anhaenge"
    const val AI_TEACHERS_FOLDER_NAME = "KI-Lehrer"
    const val BIBLE_FOLDER_NAME = "Bibel"
    const val COMMENTARIES_FOLDER_NAME = "Kommentare"
    const val DICTIONARIES_FOLDER_NAME = "Wörterbücher"
    const val METADATA_FILE_NAME = "sammlungen_personen.json"
    const val SETTINGS_FILE_NAME = "einstellungen.json"
    const val AI_CHATS_FILE_NAME = "ki_bibellehrer.json"
    const val BIBLE_FILE_NAME = "bibel.json.gz"
    const val ATTACHMENTS_MANIFEST_FILE_NAME = "anhaenge.json"

    fun domainFolderName(domain: DomainType): String = when (domain) {
        DomainType.BIBELNOTIZ -> "Bibelnotizen"
        DomainType.PREDIGT -> "Predigten"
        DomainType.TRAUM -> "Träume"
        DomainType.GESICHT -> "Gesichte"
        DomainType.EINDRUCK -> "Eindrücke"
        DomainType.JOURNAL -> "Journal"
        DomainType.EBOOK -> "E-Books"
    }

    fun domainFromFolderName(folderName: String): DomainType? {
        val norm = folderName.trim().lowercase(Locale.ROOT)
        return when (norm) {
            "bibelnotizen", "bibelnotiz" -> DomainType.BIBELNOTIZ
            "predigten", "predigt" -> DomainType.PREDIGT
            "träume", "traeume", "traum" -> DomainType.TRAUM
            "gesichte", "gesicht", "visionen" -> DomainType.GESICHT
            "eindrücke", "eindruecke", "eindruck", "eindrueck" -> DomainType.EINDRUCK
            "journal", "journals" -> DomainType.JOURNAL
            "e-books", "ebooks", "ebook", "bücher", "buecher" -> DomainType.EBOOK
            else -> null
        }
    }

    fun sanitizeSegment(raw: String, fallback: String = "Eintrag"): String {
        val cleaned = raw
            .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.', ' ')
        if (cleaned.isEmpty()) return fallback
        return if (cleaned.length <= 64) cleaned else cleaned.take(64).trimEnd('.', ' ').ifBlank { fallback }
    }

    fun computeRelativePath(
        entry: JournalEntry,
        collectionsById: Map<String, CollectionItem>,
        usedPaths: MutableSet<String>
    ): String {
        val domainDir = domainFolderName(entry.domain)
        val subDir = if ((entry.domain == DomainType.JOURNAL || entry.domain == DomainType.EBOOK || entry.domain == DomainType.PREDIGT) && !entry.collectionId.isNullOrBlank()) {
            collectionsById[entry.collectionId]?.name?.let { name ->
                sanitizeSegment(name, if (entry.domain == DomainType.EBOOK) "Ordner" else "Unter-Journal")
            }
        } else null

        val dirPrefix = buildList {
            add(domainDir)
            // Träume & Gesichte werden nach Jahren (YYYY aus YYYY-MM-DD) einsortiert
            if (entry.domain == DomainType.TRAUM || entry.domain == DomainType.GESICHT) {
                val yearFromDate = entry.date.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }
                add(yearFromDate ?: java.time.LocalDate.now().year.toString())
            }
            if (subDir != null) add(subDir)
        }.joinToString("/")
        val baseTitle = sanitizeSegment(entry.title, "Eintrag")
        var candidate = "$dirPrefix/$baseTitle.md"
        if (usedPaths.add(candidate.lowercase(Locale.ROOT))) {
            return candidate
        }
        val shortId = sanitizeSegment(entry.id.takeLast(6), "copy")
        candidate = "$dirPrefix/$baseTitle ($shortId).md"
        var suffix = 2
        while (!usedPaths.add(candidate.lowercase(Locale.ROOT))) {
            candidate = "$dirPrefix/$baseTitle ($shortId-$suffix).md"
            suffix++
        }
        return candidate
    }

    fun encodeEntryMarkdown(
        entry: JournalEntry,
        collectionsById: Map<String, CollectionItem>
    ): String {
        val collectionName = entry.collectionId?.let { collectionsById[it]?.name }.orEmpty()
        val allowBibleRef = entry.domain == DomainType.BIBELNOTIZ ||
            entry.domain == DomainType.GESICHT ||
            entry.domain == DomainType.EINDRUCK
        val displayRef = if (allowBibleRef) {
            BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText)
        } else ""

        return buildString(entry.content.length + 320) {
            append("---\n")
            append("sanctuary_id: ").append(yamlScalar(entry.id)).append('\n')
            append("domain: ").append(entry.domain.id).append('\n')
            append("title: ").append(yamlScalar(entry.title)).append('\n')
            if (entry.domain == DomainType.EBOOK && entry.subtitle.isNotBlank()) {
                append("author: ").append(yamlScalar(entry.subtitle)).append('\n')
            }
            if (entry.date.isNotBlank()) append("date: ").append(yamlScalar(entry.date)).append('\n')
            if (entry.domain == DomainType.PREDIGT) {
                append("status: ").append(entry.status.id).append('\n')
            }
            if (entry.pinned) append("pinned: true\n")
            if (displayRef.isNotBlank()) append("bible_ref: ").append(yamlScalar(displayRef)).append('\n')
            if (!entry.collectionId.isNullOrBlank()) {
                append("collection_id: ").append(yamlScalar(entry.collectionId)).append('\n')
            }
            if (collectionName.isNotBlank()) {
                append("collection_name: ").append(yamlScalar(collectionName)).append('\n')
            }
            if (entry.created.isNotBlank()) append("created: ").append(yamlScalar(entry.created)).append('\n')
            if (entry.updated.isNotBlank()) append("updated: ").append(yamlScalar(entry.updated)).append('\n')
            append("---\n")
            append(entry.content)
        }
    }

    fun decodeMarkdownFile(
        rawText: String,
        fileName: String,
        folderDomain: DomainType,
        subJournalName: String?,
        existingEntry: JournalEntry?,
        existingCollections: List<CollectionItem>,
        fallbackTimestamp: String
    ): DecodedFolderEntry {
        val normalized = rawText.replace("\r\n", "\n").replace("\r", "\n").removePrefix("\uFEFF")
        val (meta, body) = splitFrontmatter(normalized)

        val fmId = meta["sanctuary_id"]?.takeIf { it.isNotBlank() }
        val resolvedDomain = meta["domain"]?.let { DomainType.fromId(it) } ?: folderDomain
        val cleanFileBase = fileName
            .substringBeforeLast('.')
            .replace(Regex("""\s*\([A-Za-z0-9_-]{3,12}\)$"""), "")
            .trim()
            .ifBlank { "Importierter Eintrag" }

        val fmTitle = meta["title"]?.trim().orEmpty()
        val bodyContent: String
        val resolvedTitle: String
        if (fmTitle.isNotBlank()) {
            resolvedTitle = fmTitle
            bodyContent = body
        } else {
            val h1 = Regex("""^#\s+(.+)$""", RegexOption.MULTILINE).find(body.take(1500))
            if (h1 != null && h1.range.first == 0) {
                resolvedTitle = MarkdownParser.stripInlineFormatting(h1.groupValues[1]).trim().ifBlank { cleanFileBase }
                bodyContent = body.substring(h1.range.last + 1).trimStart('\n')
            } else {
                resolvedTitle = cleanFileBase
                bodyContent = body
            }
        }

        val resolvedDate = meta["date"]?.takeIf { it.isNotBlank() }
            ?: existingEntry?.date?.takeIf { it.isNotBlank() }
            ?: if (fmId != null) "" else fallbackTimestamp.take(10)

        val resolvedStatus = meta["status"]?.let { EntryStatus.fromId(it) }
            ?: existingEntry?.status
            ?: EntryStatus.defaultForDomain(resolvedDomain)

        val resolvedPinned = when (meta["pinned"]?.lowercase(Locale.ROOT)) {
            "true", "1", "yes", "ja" -> true
            "false", "0", "no", "nein" -> false
            else -> existingEntry?.pinned ?: false
        }

        val allowBibleRef = resolvedDomain == DomainType.BIBELNOTIZ ||
            resolvedDomain == DomainType.GESICHT ||
            resolvedDomain == DomainType.EINDRUCK
        val rawBibleRef = meta["bible_ref"]?.trim().orEmpty()
        val parsedRef = if (allowBibleRef) {
            if (rawBibleRef.isNotBlank()) {
                BibleParser.parseSingleRef(rawBibleRef)
            } else {
                BibleParser.extractBibleRefs("$resolvedTitle\n${bodyContent.take(1000)}").firstOrNull()
            }
        } else null

        val fmCollectionId = meta["collection_id"]?.takeIf { it.isNotBlank() }
        val fmCollectionName = meta["collection_name"]?.takeIf { it.isNotBlank() } ?: subJournalName
        val resolvedCollectionId = if (resolvedDomain == DomainType.JOURNAL || resolvedDomain == DomainType.EBOOK) {
            val expectedKind = if (resolvedDomain == DomainType.EBOOK) "ebook" else "journal"
            fmCollectionId
                ?: fmCollectionName?.let { name ->
                    existingCollections.firstOrNull {
                        it.kind == expectedKind && (
                            it.name.equals(name, ignoreCase = true) ||
                                sanitizeSegment(it.name, "").equals(name, ignoreCase = true)
                            )
                    }?.id
                }
                ?: existingEntry?.collectionId
        } else null
        val resolvedAuthor = if (resolvedDomain == DomainType.EBOOK) {
            meta["author"]?.trim()?.takeIf { it.isNotBlank() }
                ?: existingEntry?.subtitle.orEmpty()
        } else ""

        val entryId = existingEntry?.id
            ?: fmId
            ?: "fld-${UUID.randomUUID().toString().take(12)}"

        val resolvedCreated = meta["created"]?.takeIf { it.isNotBlank() }
            ?: existingEntry?.created?.takeIf { it.isNotBlank() }
            ?: fallbackTimestamp
        val resolvedUpdated = meta["updated"]?.takeIf { it.isNotBlank() }
            ?: fallbackTimestamp

        val entry = JournalEntry(
            id = entryId,
            domain = resolvedDomain,
            status = resolvedStatus,
            pinned = resolvedPinned,
            date = resolvedDate,
            title = resolvedTitle,
            subtitle = resolvedAuthor,
            essence = "",
            primaryText = if (allowBibleRef) (parsedRef?.label ?: rawBibleRef) else "",
            collectionId = resolvedCollectionId,
            noteType = if (allowBibleRef && parsedRef != null) NoteScopeType.VERSE else NoteScopeType.GENERAL,
            bibleRef = parsedRef,
            tags = emptyList(),
            content = bodyContent,
            created = resolvedCreated,
            updated = resolvedUpdated
        )

        val hadFmUpdated = !meta["updated"].isNullOrBlank()
        val missingCollectionName = if ((resolvedDomain == DomainType.JOURNAL || resolvedDomain == DomainType.EBOOK) && resolvedCollectionId == null) {
            fmCollectionName?.takeIf { it.isNotBlank() }
        } else null

        return DecodedFolderEntry(
            entry = entry,
            hadFrontmatterId = fmId != null,
            inferredSubJournalName = if (resolvedDomain == DomainType.JOURNAL) missingCollectionName else null,
            inferredCollectionName = missingCollectionName,
            hadFrontmatterUpdated = hadFmUpdated
        )
    }

    fun encodeSystemMetadataJson(
        collections: List<CollectionItem>,
        people: List<PersonItem>,
        readingStates: List<ReadingStateEntity>,
        prayers: List<com.example.data.PrayerItem> = emptyList()
    ): String {
        val root = JSONObject()
        val colsArr = JSONArray()
        collections.sortedBy { it.id }.forEach { c ->
            colsArr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("kind", c.kind)
                put("color", c.color)
                put("description", c.description)
            })
        }
        val pplArr = JSONArray()
        people.sortedBy { it.id }.forEach { p ->
            pplArr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("group", p.group)
                put("aliases", JSONArray(p.aliases))
                put("notes", p.notes)
            })
        }
        val rsArr = JSONArray()
        readingStates.sortedBy { it.entryId }.forEach { rs ->
            val domainRs = with(SanctuaryJsonCodec) { rs.toDomain() }
            rsArr.put(JSONObject().apply {
                put("entryId", domainRs.entryId)
                put("lastReadAt", domainRs.lastReadAt)
                put("progress", domainRs.progress.toDouble())
                put("chapterIndex", domainRs.chapterIndex)
                put("lastChapterTitle", domainRs.lastChapterTitle)
                put("bookmarks", JSONArray(domainRs.bookmarks.map { b ->
                    JSONObject().apply {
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
                    }
                }))
                put("highlights", JSONArray(domainRs.highlights.map { h ->
                    JSONObject().apply {
                        put("id", h.id)
                        put("chapterIndex", h.chapterIndex)
                        put("text", h.text)
                        put("colorHex", h.colorHex)
                        if (h.note.isNotBlank()) put("note", h.note)
                        if (h.tags.isNotEmpty()) put("tags", JSONArray(h.tags))
                        put("createdAt", h.createdAt)
                    }
                }))
            })
        }
        root.put("collections", colsArr)
        root.put("people", pplArr)
        root.put("readingStates", rsArr)
        if (prayers.isNotEmpty()) {
            root.put("prayers", SanctuaryJsonCodec.encodePrayersArray(prayers.sortedBy { it.id }))
        }
        return root.toString(2)
    }

    fun encodeSettingsJson(
        display: DisplaySettings,
        displayUpdatedAt: Long,
        aiSettings: AiTeacherSettings,
        bibleExplorer: BibleExplorerState? = null,
        bibleExplorerUpdatedAt: Long = 0L,
        settingsRepo: SettingsRepository? = null
    ): String = JSONObject().apply {
        put("displayUpdatedAt", displayUpdatedAt)
        put("display", DisplaySettingsCodec.encodeDisplaySettingsJson(display))
        put("aiSettings", DisplaySettingsCodec.encodeAiSettingsJson(aiSettings))
        if (bibleExplorer != null && bibleExplorerUpdatedAt > 0L && settingsRepo != null) {
            put("bibleExplorerUpdatedAt", bibleExplorerUpdatedAt)
            put("bibleExplorer", settingsRepo.encodeBibleExplorerJson(bibleExplorer))
        }
    }.toString(2)

    fun settingsContentEqualsIgnoringTimestamps(aJson: String?, bJson: String?): Boolean {
        if (aJson.isNullOrBlank() || bJson.isNullOrBlank()) return false
        if (aJson == bJson) return true
        return runCatching {
            val a = JSONObject(aJson).apply {
                remove("displayUpdatedAt")
                remove("bibleExplorerUpdatedAt")
            }
            val b = JSONObject(bJson).apply {
                remove("displayUpdatedAt")
                remove("bibleExplorerUpdatedAt")
            }
            a.toString() == b.toString()
        }.getOrDefault(false)
    }

    fun decodeSettingsJson(
        rawJson: String,
        settingsRepo: SettingsRepository? = null
    ): DecodedFolderSettings =
        runCatching {
            val root = JSONObject(rawJson)
            val dispObj = root.optJSONObject("display")
            val display = dispObj?.let { DisplaySettingsCodec.decodeDisplaySettingsJson(it) }
            val dispTs = root.optLong("displayUpdatedAt", 0L)
            val ai = DisplaySettingsCodec.decodeAiSettingsJson(root.optJSONObject("aiSettings"))
            val explorerTs = root.optLong("bibleExplorerUpdatedAt", 0L)
            val explorerObj = root.optJSONObject("bibleExplorer")
            val explorer = if (explorerObj != null && explorerTs > 0L && settingsRepo != null) {
                settingsRepo.decodeBibleExplorerJson(explorerObj)
            } else null
            DecodedFolderSettings(
                display = display,
                displayUpdatedAt = dispTs,
                aiSettings = ai,
                bibleExplorer = explorer,
                bibleExplorerUpdatedAt = explorerTs
            )
        }.getOrElse { DecodedFolderSettings() }

    fun encodeAiSessionsJson(bundles: List<AiChatSessionBundle>): String {
        val arr = JSONArray()
        bundles.sortedBy { it.session.id }.forEach { b ->
            val s = b.session
            val msgArr = JSONArray()
            b.messages.forEach { m ->
                msgArr.put(JSONObject().apply {
                    put("id", m.id)
                    put("sessionId", m.sessionId)
                    put("role", m.role)
                    put("content", m.content)
                    put("reasoning", m.reasoning)
                    put("createdAt", m.createdAt)
                    if (m.savedEntryId != null) put("savedEntryId", m.savedEntryId)
                })
            }
            arr.put(JSONObject().apply {
                put("session", JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("presetId", s.presetId)
                    put("systemPrompt", s.systemPrompt)
                    put("model", s.model)
                    put("createdAt", s.createdAt)
                    put("updatedAt", s.updatedAt)
                    put("pinned", s.pinned)
                })
                put("messages", msgArr)
            })
        }
        return JSONObject().apply {
            put("sessions", arr)
        }.toString(2)
    }

    fun decodeAiSessionsJson(rawJson: String): List<AiChatSessionBundle> =
        runCatching {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("sessions") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val sObj = o.optJSONObject("session") ?: continue
                    val id = sObj.optString("id").trim()
                    if (id.isEmpty()) continue
                    val session = AiChatSession(
                        id = id,
                        title = sObj.optString("title", "Bibelstudium"),
                        presetId = sObj.optString("presetId", "teacher"),
                        systemPrompt = sObj.optString("systemPrompt", ""),
                        model = normalizeDeepSeekModel(sObj.optString("model", "")),
                        createdAt = sObj.optLong("createdAt", 0L),
                        updatedAt = sObj.optLong("updatedAt", 0L),
                        pinned = sObj.optBoolean("pinned", false)
                    )
                    val msgs = mutableListOf<AiChatMessage>()
                    val mArr = o.optJSONArray("messages")
                    if (mArr != null) {
                        for (mIdx in 0 until mArr.length()) {
                            val mObj = mArr.optJSONObject(mIdx) ?: continue
                            val mid = mObj.optString("id").trim()
                            if (mid.isEmpty()) continue
                            msgs.add(
                                AiChatMessage(
                                    id = mid,
                                    sessionId = id,
                                    role = mObj.optString("role", "user"),
                                    content = mObj.optString("content", ""),
                                    reasoning = mObj.optString("reasoning", ""),
                                    createdAt = mObj.optLong("createdAt", 0L),
                                    savedEntryId = if (mObj.isNull("savedEntryId")) null
                                    else mObj.optString("savedEntryId", "").ifBlank { null }
                                )
                            )
                        }
                    }
                    add(AiChatSessionBundle(session = session, messages = msgs))
                }
            }
        }.getOrDefault(emptyList())

    fun gzipUtf8(text: String): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).bufferedWriter(Charsets.UTF_8).use { it.write(text) }
        return bos.toByteArray()
    }

    fun gunzipUtf8(bytes: ByteArray): String? = runCatching {
        GZIPInputStream(ByteArrayInputStream(bytes)).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }.getOrNull()

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (b in digest) {
                val i = b.toInt() and 0xFF
                if (i < 16) append('0')
                append(i.toString(16))
            }
        }
    }

    private fun yamlScalar(value: String): String {
        val clean = value.replace("\r", "").replace("\n", " ")
        val escaped = clean.replace("\\", "\\\\").replace("\"", "\\\"")
        return "\"$escaped\""
    }

    private fun splitFrontmatter(text: String): Pair<Map<String, String>, String> {
        if (!text.startsWith("---\n")) return emptyMap<String, String>() to text
        val closeIdx = text.indexOf("\n---\n", startIndex = 4)
        val closeEndIdx = if (closeIdx >= 0) closeIdx else if (text.endsWith("\n---")) text.length - 4 else -1
        if (closeEndIdx < 0) return emptyMap<String, String>() to text

        val headerBlock = text.substring(4, closeEndIdx)
        val body = if (closeIdx >= 0) text.substring(closeIdx + 5) else ""
        val map = LinkedHashMap<String, String>()
        headerBlock.lineSequence().forEach { rawLine ->
            val colon = rawLine.indexOf(':')
            if (colon > 0) {
                val k = rawLine.substring(0, colon).trim()
                val rawVal = rawLine.substring(colon + 1).trim()
                map[k] = unquoteYaml(rawVal)
            }
        }
        return map to body
    }

    private fun unquoteYaml(raw: String): String {
        if (raw.length >= 2 && raw.startsWith("\"") && raw.endsWith("\"")) {
            return raw.substring(1, raw.length - 1)
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
        }
        if (raw.length >= 2 && raw.startsWith("'") && raw.endsWith("'")) {
            return raw.substring(1, raw.length - 1)
        }
        return raw
    }

    internal fun computeAttachmentSafTarget(
        att: EntryAttachment,
        parentEntry: com.example.data.EntryEntity?
    ): Pair<List<String>, String> {
        val domainDir = if (parentEntry != null) {
            domainFolderName(DomainType.fromId(parentEntry.domain))
        } else {
            val fromRel = att.relativePath.split('/').firstOrNull()
            if (!fromRel.isNullOrBlank()) domainFolderName(DomainType.fromId(fromRel)) else "Allgemein"
        }
        val monthDir = att.relativePath.split('/').getOrNull(1)
            ?.takeIf { Regex("""\d{4}-\d{2}""").matches(it) }
            ?: SimpleDateFormat("yyyy-MM", Locale.US).format(Date(att.createdAt))
        val entryTitleSeg = sanitizeSegment(
            parentEntry?.title ?: "Eintrag",
            "Eintrag"
        ) + "_${att.entryId.takeLast(6)}"
        val safFileName = "${att.id.takeLast(6)}_${AttachmentStorageManager.sanitizeFileName(att.fileName)}"
        return listOf(domainDir, monthDir, entryTitleSeg) to safFileName
    }

    internal fun encodeAttachmentsManifestJson(
        records: List<SyncedAttachmentRecord>,
        deleted: Map<String, Long>
    ): String {
        val sortedRecords = records.sortedBy { it.attachment.id }
        val arr = JSONArray()
        for (rec in sortedRecords) {
            val a = rec.attachment
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("entryId", a.entryId)
                put("fileName", a.fileName)
                put("mimeType", a.mimeType)
                put("mediaKind", a.mediaKind.id)
                put("relativePath", a.relativePath)
                put("safRelativePath", rec.safRelativePath)
                put("sizeBytes", a.sizeBytes)
                put("durationMs", a.durationMs)
                put("width", a.width)
                put("height", a.height)
                put("createdAt", a.createdAt)
            })
        }
        val delObj = JSONObject()
        deleted.entries.sortedBy { it.key }.forEach { (id, ts) ->
            if (id.isNotBlank() && ts > 0L) delObj.put(id, ts)
        }
        return JSONObject().apply {
            put("version", 1)
            put("attachments", arr)
            put("deleted", delObj)
        }.toString(2)
    }

    internal fun decodeAttachmentsManifestJson(rawJson: String): DecodedAttachmentsManifest? = runCatching {
        val root = JSONObject(rawJson)
        val records = mutableListOf<SyncedAttachmentRecord>()
        val arr = root.optJSONArray("attachments") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "").trim()
            val entryId = o.optString("entryId", "").trim()
            val fileName = o.optString("fileName", "").trim()
            if (id.isBlank() || entryId.isBlank() || fileName.isBlank()) continue
            val mimeType = o.optString("mimeType", "").ifBlank {
                AttachmentStorageManager.guessMimeFromName(fileName) ?: "application/octet-stream"
            }
            val kind = AttachmentMediaKind.fromId(o.optString("mediaKind", "")).let {
                if (it == AttachmentMediaKind.OTHER) AttachmentMediaKind.detect(mimeType, fileName) else it
            }
            val relPath = o.optString("relativePath", "").trim()
            val safRelPath = o.optString("safRelativePath", "").trim()
            val att = EntryAttachment(
                id = id,
                entryId = entryId,
                fileName = fileName,
                mimeType = mimeType,
                mediaKind = kind,
                relativePath = relPath,
                sizeBytes = o.optLong("sizeBytes", 0L).coerceAtLeast(0L),
                durationMs = o.optLong("durationMs", 0L).coerceAtLeast(0L),
                width = o.optInt("width", 0).coerceAtLeast(0),
                height = o.optInt("height", 0).coerceAtLeast(0),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
            records.add(SyncedAttachmentRecord(att, safRelPath))
        }
        val deleted = LinkedHashMap<String, Long>()
        val delObj = root.optJSONObject("deleted")
        if (delObj != null) {
            val keys = delObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = delObj.optLong(k, 0L)
                if (k.isNotBlank() && v > 0L) deleted[k] = v
            }
        }
        DecodedAttachmentsManifest(records, deleted)
    }.getOrNull()
}

private data class SafDocItem(
    val docId: String,
    val name: String,
    val isDir: Boolean,
    val lastModified: Long,
    val sizeBytes: Long = -1L
)

private data class ScannedAttachmentsTree(
    val filesByRelPath: Map<String, SafDocItem> = emptyMap(),
    val filesByRelPathLower: Map<String, Pair<String, SafDocItem>> = emptyMap(),
    val filesByDocId: Map<String, Pair<String, SafDocItem>> = emptyMap(),
    val hasTempFiles: Boolean = false
)

class FolderSyncManager(
    private val context: Context,
    private val repository: SanctuaryRepository,
    private val settingsRepo: SettingsRepository,
    private val onEntriesChangedLocally: (List<JournalEntry>) -> Unit = {},
    private val onCollectionsChangedLocally: (List<CollectionItem>) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private var scheduledJob: Job? = null
    private var watcherJob: Job? = null
    private var observerDebounceJob: Job? = null
    private val isAppInForeground = AtomicBoolean(false)
    private val localMutationEpoch = AtomicLong(1L)
    @Volatile
    private var lastVerifiedCleanLocalEpoch: Long = -1L
    @Volatile
    private var lastVerifiedCleanTreeUri: String = ""
    @Volatile
    private var cachedIndex: FolderSyncIndex? = null
    @Volatile
    private var lastSavedSerializedIndex: String? = null
    private val teacherHashCache = ConcurrentHashMap<String, Triple<Long, String, String>>()
    @Volatile
    private var suppressObserverUntilMs: Long = 0L
    @Volatile
    private var activeContentObserver: ContentObserver? = null
    @Volatile
    private var lastObservedTreeUri: String = ""
    @Volatile
    private var lastObservedDirIds: Set<String> = emptySet()

    private val _state = MutableStateFlow(FolderSyncState())
    val state: StateFlow<FolderSyncState> = _state.asStateFlow()

    private val indexFile: File by lazy {
        File(context.filesDir, "folder_sync_index.json")
    }

    init {
        scope.launch {
            settingsRepo.folderSyncConfigFlow.collect { cfg ->
                updateStateFromConfig(cfg)
                if (!cfg.isConfigured || !cfg.enabled) {
                    stopWatcherInternal()
                } else if (isAppInForeground.get()) {
                    ensureWatcherRunning()
                }
            }
        }
    }

    private fun updateStateFromConfig(cfg: FolderSyncConfig) {
        _state.update { cur ->
            val nextPhase = when {
                !cfg.isConfigured || !cfg.enabled -> FolderSyncPhase.DISABLED
                cur.phase == FolderSyncPhase.SYNCING -> FolderSyncPhase.SYNCING
                cur.phase == FolderSyncPhase.ERROR -> FolderSyncPhase.ERROR
                cfg.lastSyncedAt > 0L -> FolderSyncPhase.SYNCED
                else -> FolderSyncPhase.IDLE
            }
            cur.copy(
                phase = nextPhase,
                folderLabel = cfg.folderLabel,
                lastSyncedAt = cfg.lastSyncedAt,
                lastSummary = if (cur.phase == FolderSyncPhase.SYNCING) cur.lastSummary else cfg.lastSummary
            )
        }
    }

    fun setAppInForeground(inForeground: Boolean) {
        val prev = isAppInForeground.getAndSet(inForeground)
        if (inForeground) {
            if (!prev || watcherJob?.isActive != true) {
                startWatchingIfConfigured()
            }
        } else {
            stopWatcherInternal()
        }
    }

    fun startWatchingIfConfigured() {
        scope.launch {
            val cfg = settingsRepo.getFolderSyncConfigOnce()
            if (cfg.isConfigured && cfg.enabled && isAppInForeground.get()) {
                ensureWatcherRunning()
            } else if (!cfg.isConfigured || !cfg.enabled) {
                stopWatcherInternal()
            }
        }
    }

    fun stopWatching() {
        isAppInForeground.set(false)
        stopWatcherInternal()
    }

    fun markLocalDirty() {
        localMutationEpoch.incrementAndGet()
        lastVerifiedCleanLocalEpoch = -1L
    }

    fun shutdown() {
        isAppInForeground.set(false)
        scheduledJob?.cancel()
        scheduledJob = null
        stopWatcherInternal()
        scope.cancel()
    }

    private fun ensureWatcherRunning() {
        if (watcherJob?.isActive == true) return
        watcherJob = scope.launch {
            // Brief settle delay on cold launch/resume so DB seed finishes cleanly first
            delay(300L)
            checkAndSyncIfNeeded(reason = "foreground_resume")
            while (isActive && isAppInForeground.get()) {
                delay(4_000L)
                if (!isActive || !isAppInForeground.get()) break
                checkAndSyncIfNeeded(reason = "live_watch")
            }
        }
    }

    private fun stopWatcherInternal() {
        watcherJob?.cancel()
        watcherJob = null
        observerDebounceJob?.cancel()
        observerDebounceJob = null
        unregisterContentObserver()
    }

    private fun unregisterContentObserver() {
        val prev = activeContentObserver ?: return
        activeContentObserver = null
        lastObservedTreeUri = ""
        lastObservedDirIds = emptySet()
        runCatching { context.contentResolver.unregisterContentObserver(prev) }
    }

    private fun refreshContentObservers(treeUri: Uri, dirDocIds: Set<String>) {
        if (!isAppInForeground.get()) return
        val uriStr = treeUri.toString()
        if (activeContentObserver != null &&
            lastObservedTreeUri == uriStr &&
            lastObservedDirIds == dirDocIds
        ) {
            return
        }
        unregisterContentObserver()
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                onChange(selfChange, null)
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                if (!isAppInForeground.get()) return
                if (System.currentTimeMillis() < suppressObserverUntilMs) return
                if (syncMutex.isLocked) return
                observerDebounceJob?.cancel()
                observerDebounceJob = scope.launch {
                    delay(450L)
                    if (isAppInForeground.get() && System.currentTimeMillis() >= suppressObserverUntilMs) {
                        checkAndSyncIfNeeded(reason = "observer")
                    }
                }
            }
        }
        val resolver = context.contentResolver
        for (docId in dirDocIds) {
            runCatching {
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                resolver.registerContentObserver(childrenUri, true, observer)
            }
        }
        activeContentObserver = observer
        lastObservedTreeUri = uriStr
        lastObservedDirIds = dirDocIds
    }

    private suspend fun checkAndSyncIfNeeded(reason: String) {
        if (syncMutex.isLocked) return
        val needsSync = withContext(Dispatchers.IO) {
            syncMutex.withLock {
                detectPendingChangesReadOnlyLocked()
            }
        }
        if (needsSync) {
            runCatching { syncNow(reason = reason, forceFullVerify = false) }
        }
    }

    private suspend fun detectPendingChangesReadOnlyLocked(): Boolean {
        val cfg = settingsRepo.getFolderSyncConfigOnce()
        if (!cfg.isConfigured || !cfg.enabled) return false
        val treeUri = runCatching { Uri.parse(cfg.treeUri) }.getOrNull() ?: return false
        if (!hasTreeAccess(treeUri)) return false
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: return false

        if (!indexFile.exists()) return true
        val index = loadIndex(cfg.treeUri)
        if (index.treeUri != cfg.treeUri) return true

        val resolver = context.contentResolver
        val rootChildren = queryChildren(resolver, treeUri, rootDocId)
        if (rootChildren.any { !it.isDir && isSyncthingTempName(it.name) }) {
            return false
        }

        val dirCache = HashMap<String, String>()
        val watchedDirIds = LinkedHashSet<String>().apply { add(rootDocId) }
        rootChildren.filter { it.isDir }.forEach { child ->
            dirCache[child.name] = child.docId
            watchedDirIds.add(child.docId)
        }

        val diskFilesByRelPathLower = LinkedHashMap<String, SafDocItem>()
        val diskFilesByDocId = HashMap<String, SafDocItem>()
        for (domain in DomainType.entries) {
            val domainDirName = FolderSyncCodec.domainFolderName(domain)
            val domainDocId = dirCache[domainDirName] ?: continue
            val items = queryChildren(resolver, treeUri, domainDocId)
            for (item in items) {
                if (!item.isDir && isSyncthingTempName(item.name)) return false
                if (item.isDir && (domain == DomainType.JOURNAL || domain == DomainType.EBOOK || domain == DomainType.TRAUM || domain == DomainType.GESICHT)) {
                    watchedDirIds.add(item.docId)
                    val subFiles = queryChildren(resolver, treeUri, item.docId)
                    for (sf in subFiles) {
                        if (!sf.isDir && isSyncthingTempName(sf.name)) return false
                        if (!sf.isDir && isSyncableMarkdownName(sf.name)) {
                            val relLower = "$domainDirName/${item.name}/${sf.name}".lowercase(Locale.ROOT)
                            diskFilesByRelPathLower[relLower] = sf
                            diskFilesByDocId[sf.docId] = sf
                        }
                    }
                } else if (!item.isDir && isSyncableMarkdownName(item.name)) {
                    val relLower = "$domainDirName/${item.name}".lowercase(Locale.ROOT)
                    diskFilesByRelPathLower[relLower] = item
                    diskFilesByDocId[item.docId] = item
                }
            }
        }

        refreshContentObservers(treeUri, watchedDirIds)

        if (cfg.bidirectional) {
            val sysDocId = dirCache[FolderSyncCodec.SYSTEM_FOLDER_NAME]
            if (sysDocId != null) {
                val sysChildren = queryChildren(resolver, treeUri, sysDocId)
                if (sysChildren.any { !it.isDir && isSyncthingTempName(it.name) }) return false
                val sysFilesByName = sysChildren.filter { !it.isDir }.associateBy { it.name }

                if (hasSysFileChanged(
                        sysFilesByName[FolderSyncCodec.SETTINGS_FILE_NAME],
                        index.settingsMtime,
                        index.settingsSize,
                        index.settingsHash
                    )
                ) return true

                if (hasSysFileChanged(
                        sysFilesByName[FolderSyncCodec.METADATA_FILE_NAME],
                        index.metaMtime,
                        index.metaSize,
                        index.metaHash
                    )
                ) return true

                if (hasSysFileChanged(
                        sysFilesByName[FolderSyncCodec.AI_CHATS_FILE_NAME],
                        index.aiMtime,
                        index.aiSize,
                        index.aiHash
                    )
                ) return true

                if (hasSysFileChanged(
                        sysFilesByName[FolderSyncCodec.ATTACHMENTS_MANIFEST_FILE_NAME],
                        index.attachmentsMtime,
                        index.attachmentsSize,
                        index.attachmentsHash
                    )
                ) return true
            }

            // Check Bibel/ subfolder for added/updated/removed .sqlite3 Bible files
            val bibleDirDocIdCheck = dirCache[FolderSyncCodec.BIBLE_FOLDER_NAME]
            if (bibleDirDocIdCheck != null) {
                val bibleItems = queryChildren(resolver, treeUri, bibleDirDocIdCheck)
                if (bibleItems.any { !it.isDir && isSyncthingTempName(it.name) }) return false
                val diskBibles = bibleItems.filter {
                    !it.isDir && com.example.data.BibleLibraryManager.isSupportedBibleFileName(it.name)
                }
                val diskByLower = diskBibles.associateBy { it.name.lowercase(Locale.ROOT) }
                for (doc in diskBibles) {
                    val key = doc.name.lowercase(Locale.ROOT)
                    val tracked = index.bibleFiles[key]
                    if (tracked == null) return true
                    if (doc.lastModified > 0L && doc.lastModified > tracked.lastKnownMtime + 1500L) return true
                    if (doc.sizeBytes >= 0L && tracked.lastKnownSize >= 0L && doc.sizeBytes != tracked.lastKnownSize) return true
                }
                if (index.bibleFiles.keys.any { !diskByLower.containsKey(it) }) return true
            }

            // Check Kommentare/ and Wörterbücher/ subfolders for SQLite3 modules (Unicode NFC/NFD + alias tolerant)
            val commCheckDirId = resolveResourceDirId(dirCache, FolderSyncCodec.COMMENTARIES_FOLDER_NAME, COMMENTARY_DIR_ALIASES)
            val dictCheckDirId = resolveResourceDirId(dirCache, FolderSyncCodec.DICTIONARIES_FOLDER_NAME, DICTIONARY_DIR_ALIASES)
            for ((resDirId, trackedMap) in listOf(
                commCheckDirId to index.commentaryFiles,
                dictCheckDirId to index.dictionaryFiles
            )) {
                if (resDirId == null) continue
                val resItems = queryChildren(resolver, treeUri, resDirId)
                if (resItems.any { !it.isDir && isSyncthingTempName(it.name) }) return false
                val diskFiles = resItems.filter {
                    !it.isDir && com.example.data.BibleLibraryManager.isSupportedBibleFileName(it.name)
                }
                val diskByLower = diskFiles.associateBy { it.name.lowercase(Locale.ROOT) }
                for (doc in diskFiles) {
                    val key = doc.name.lowercase(Locale.ROOT)
                    val tracked = trackedMap[key] ?: return true
                    if (doc.lastModified > 0L && doc.lastModified > tracked.lastKnownMtime + 1500L) return true
                    if (doc.sizeBytes >= 0L && tracked.lastKnownSize >= 0L && doc.sizeBytes != tracked.lastKnownSize) return true
                }
                if (trackedMap.keys.any { !diskByLower.containsKey(it) }) return true
            }

            val attachmentsDirDocId = dirCache[FolderSyncCodec.ATTACHMENTS_FOLDER_NAME]
            if (attachmentsDirDocId != null) {
                val scannedAtts = scanAttachmentsTree(
                    resolver = resolver,
                    treeUri = treeUri,
                    attachmentsRootDocId = attachmentsDirDocId,
                    dirCache = dirCache,
                    watchedDirIds = watchedDirIds
                )
                refreshContentObservers(treeUri, watchedDirIds)
                if (scannedAtts.hasTempFiles) return false
                val trackedDocIds = index.pushedAttachments.values.toHashSet()
                if (scannedAtts.filesByDocId.keys.any { it !in trackedDocIds }) return true
                if (trackedDocIds.any { !scannedAtts.filesByDocId.containsKey(it) }) return true
            }

            val trackedByDocId = index.entries.values.associateBy { it.docId }
            val trackedByRelPathLower = index.entries.values.associateBy {
                it.relativePath.lowercase(Locale.ROOT)
            }

            for ((relLower, safDoc) in diskFilesByRelPathLower) {
                val tracked = trackedByDocId[safDoc.docId] ?: trackedByRelPathLower[relLower]
                if (tracked == null) return true
                if (safDoc.lastModified > 0L && safDoc.lastModified > tracked.lastKnownMtime + 1000L) return true
                if (safDoc.sizeBytes >= 0L && tracked.lastKnownSize >= 0L && safDoc.sizeBytes != tracked.lastKnownSize) {
                    return true
                }
            }

            for (tracked in index.entries.values) {
                if (tracked.updatedStamp.isNotBlank() &&
                    !diskFilesByDocId.containsKey(tracked.docId) &&
                    !diskFilesByRelPathLower.containsKey(tracked.relativePath.lowercase(Locale.ROOT))
                ) {
                    return true
                }
            }
            val teachersDirDocId = dirCache[FolderSyncCodec.AI_TEACHERS_FOLDER_NAME]
            if (teachersDirDocId != null) {
                val teacherItems = queryChildren(resolver, treeUri, teachersDirDocId)
                if (teacherItems.any { !it.isDir && isSyncthingTempName(it.name) }) return false
                val diskTeachers = teacherItems.filter { !it.isDir && isSyncableTeacherFileName(it.name) }
                val diskTeachersByLower = diskTeachers.associateBy { it.name.lowercase(Locale.ROOT) }
                val diskTeachersByDocId = diskTeachers.associateBy { it.docId }
                val trackedByDocId = index.aiTeachers.values.associateBy { it.docId }
                val trackedByLower = index.aiTeachers.values.associateBy { it.fileName.lowercase(Locale.ROOT) }
                for (doc in diskTeachers) {
                    val tracked = trackedByDocId[doc.docId] ?: trackedByLower[doc.name.lowercase(Locale.ROOT)]
                    if (tracked == null) return true
                    if (doc.lastModified > 0L && doc.lastModified > tracked.lastKnownMtime + 1000L) return true
                    if (doc.sizeBytes >= 0L && tracked.lastKnownSize >= 0L && doc.sizeBytes != tracked.lastKnownSize) return true
                }
                for (tracked in index.aiTeachers.values) {
                    if (!diskTeachersByDocId.containsKey(tracked.docId) &&
                        !diskTeachersByLower.containsKey(tracked.fileName.lowercase(Locale.ROOT))
                    ) {
                        return true
                    }
                }
            }
        }

        val epochAtCheckStart = localMutationEpoch.get()
        if (epochAtCheckStart != lastVerifiedCleanLocalEpoch || cfg.treeUri != lastVerifiedCleanTreeUri) {
            val allEntities = repository.getAllEntryEntitiesOnce()
            val currentIds = HashSet<String>(allEntities.size * 2)
            for (entity in allEntities) {
                currentIds.add(entity.id)
                val tracked = index.entries[entity.id] ?: return true
                if (tracked.updatedStamp != entity.updated) return true
            }
            if (index.entries.keys.any { it !in currentIds }) return true
            val localAttachments = repository.getAllAttachmentsOnce()
            if (localAttachments.size != index.pushedAttachments.size) return true
            if (localAttachments.any { !index.pushedAttachments.containsKey(it.id) }) return true
            if (localAttachments.isNotEmpty() && index.attachmentsHash.isBlank()) return true

            val localCustomTeachers = settingsRepo.getAiTeacherSettingsOnce().customTeachers
            if (localCustomTeachers.size != index.aiTeachers.size) return true
            for (t in localCustomTeachers) {
                val tracked = index.aiTeachers[t.id] ?: return true
                val resolvedName = t.resolvedFileName()
                if (tracked.fileName != resolvedName) return true
                val cachedTeacher = teacherHashCache[t.id]
                val hash = if (cachedTeacher != null &&
                    cachedTeacher.first == t.updatedAt &&
                    cachedTeacher.second == resolvedName
                ) {
                    cachedTeacher.third
                } else {
                    FolderSyncCodec.sha256Hex(AiTeacherFileCodec.encode(t)).also { computed ->
                        teacherHashCache[t.id] = Triple(t.updatedAt, resolvedName, computed)
                    }
                }
                if (tracked.contentHash != hash) return true
            }

            if (localMutationEpoch.get() == epochAtCheckStart) {
                lastVerifiedCleanLocalEpoch = epochAtCheckStart
                lastVerifiedCleanTreeUri = cfg.treeUri
            }
        }

        return false
    }

    private fun isSyncableTeacherFileName(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.startsWith(".") || isSyncthingTempName(trimmed)) return false
        val lower = trimmed.lowercase(Locale.ROOT)
        return lower.endsWith(".md") || lower.endsWith(".json")
    }

    private fun hasSysFileChanged(
        doc: SafDocItem?,
        prevMtime: Long,
        prevSize: Long,
        prevHash: String,
        ignoreMissingHash: Boolean = false
    ): Boolean {
        if (doc == null) return false
        if (!ignoreMissingHash && prevMtime == 0L && prevHash.isBlank()) return true
        if (ignoreMissingHash && prevMtime == 0L) return true
        if (doc.lastModified > 0L && doc.lastModified > prevMtime + 1000L) return true
        if (doc.sizeBytes >= 0L && prevSize >= 0L && doc.sizeBytes != prevSize) return true
        return false
    }

    fun scheduleSync(delayMs: Long = 900L, reason: String = "auto") {
        markLocalDirty()
        scheduledJob?.cancel()
        scheduledJob = scope.launch {
            delay(delayMs)
            runCatching { syncNow(reason = reason, forceFullVerify = false) }
        }
    }

    suspend fun setTargetFolder(uri: Uri): FolderSyncConfig = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { resolver.takePersistableUriPermission(uri, flags) }

        val label = resolveTreeDisplayName(uri)
        settingsRepo.setFolderSyncTarget(uri.toString(), label)
        markLocalDirty()
        cachedIndex = null
        lastSavedSerializedIndex = null
        val cfg = settingsRepo.getFolderSyncConfigOnce()
        _state.update {
            FolderSyncState(
                phase = FolderSyncPhase.IDLE,
                folderLabel = label,
                lastSummary = "Ordner verknüpft – starte Abgleich…"
            )
        }
        syncNow(reason = "Ordner verknüpft", forceFullVerify = true)
        if (isAppInForeground.get()) {
            ensureWatcherRunning()
        }
        cfg
    }

    suspend fun disconnectFolder() = withContext(Dispatchers.IO) {
        markLocalDirty()
        cachedIndex = null
        lastSavedSerializedIndex = null
        scheduledJob?.cancel()
        stopWatcherInternal()
        val cfg = settingsRepo.getFolderSyncConfigOnce()
        if (cfg.treeUri.isNotBlank()) {
            runCatching {
                val uri = Uri.parse(cfg.treeUri)
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.releasePersistableUriPermission(uri, flags)
            }
        }
        runCatching { if (indexFile.exists()) indexFile.delete() }
        settingsRepo.clearFolderSyncTarget()
        _state.value = FolderSyncState(phase = FolderSyncPhase.DISABLED)
    }

    suspend fun syncNow(
        reason: String = "manual",
        forceFullVerify: Boolean = false
    ): String = syncNowDetailed(reason = reason, forceFullVerify = forceFullVerify).summary

    suspend fun syncNowDetailed(
        reason: String = "manual",
        forceFullVerify: Boolean = false
    ): FolderSyncRunOutcome = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val epochBeforeSync = localMutationEpoch.get()
            val cfg = settingsRepo.getFolderSyncConfigOnce()
            if (!cfg.isConfigured || !cfg.enabled) {
                _state.update { it.copy(phase = FolderSyncPhase.DISABLED) }
                return@withLock FolderSyncRunOutcome("Ordner-Sync deaktiviert")
            }

            val treeUri = runCatching { Uri.parse(cfg.treeUri) }.getOrNull()
            if (treeUri == null || !hasTreeAccess(treeUri)) {
                val errMsg = "Ordner-Zugriff verloren – bitte Ordner neu wählen"
                _state.update {
                    it.copy(
                        phase = FolderSyncPhase.ERROR,
                        folderLabel = cfg.folderLabel,
                        errorMessage = errMsg
                    )
                }
                return@withLock FolderSyncRunOutcome(errMsg)
            }

            val rootDocId: String = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: run {
                    val errMsg = "Ungültiger Zielordner"
                    _state.update { it.copy(phase = FolderSyncPhase.ERROR, errorMessage = errMsg) }
                    return@withLock FolderSyncRunOutcome(errMsg)
                }

            _state.update {
                it.copy(
                    phase = FolderSyncPhase.SYNCING,
                    folderLabel = cfg.folderLabel,
                    lastSummary = "Prüfe Änderungen…",
                    errorMessage = null
                )
            }

            try {
                val resolver = context.contentResolver
                val index = loadIndex(cfg.treeUri)
                val dirCache = HashMap<String, String>() // relative dir path -> docId
                val changedEntriesFromFolder = mutableListOf<JournalEntry>()
                val createdColsFromFolder = mutableListOf<CollectionItem>()

                // Track existing SAF docs in domain folders (relativePath -> SafDocItem)
                val diskFilesByRelPath = LinkedHashMap<String, SafDocItem>()
                val diskFilesByDocId = HashMap<String, Pair<String, SafDocItem>>()

                val rootChildren = queryChildren(resolver, treeUri, rootDocId)
                val watchedDirIds = LinkedHashSet<String>().apply { add(rootDocId) }
                var hasActiveSyncthingTempFiles = rootChildren.any { !it.isDir && isSyncthingTempName(it.name) }
                rootChildren.filter { it.isDir }.forEach { child ->
                    dirCache[child.name] = child.docId
                    watchedDirIds.add(child.docId)
                }

                // Scan existing domain folders (fast 1 query per folder)
                for (domain in DomainType.entries) {
                    val domainDirName = FolderSyncCodec.domainFolderName(domain)
                    val domainDocId = dirCache[domainDirName] ?: continue
                    val items = queryChildren(resolver, treeUri, domainDocId)
                    for (item in items) {
                        if (!item.isDir && isSyncthingTempName(item.name)) {
                            hasActiveSyncthingTempFiles = true
                            continue
                        }
                        if (item.isDir && (domain == DomainType.JOURNAL || domain == DomainType.EBOOK || domain == DomainType.TRAUM || domain == DomainType.GESICHT)) {
                            watchedDirIds.add(item.docId)
                            val subDirRel = "$domainDirName/${item.name}"
                            dirCache[subDirRel] = item.docId
                            val subFiles = queryChildren(resolver, treeUri, item.docId)
                            for (sf in subFiles) {
                                if (!sf.isDir && isSyncthingTempName(sf.name)) {
                                    hasActiveSyncthingTempFiles = true
                                    continue
                                }
                                if (!sf.isDir && isSyncableMarkdownName(sf.name)) {
                                    val rel = "$subDirRel/${sf.name}"
                                    diskFilesByRelPath[rel] = sf
                                    diskFilesByDocId[sf.docId] = rel to sf
                                }
                            }
                        } else if (!item.isDir && isSyncableMarkdownName(item.name)) {
                            val rel = "$domainDirName/${item.name}"
                            diskFilesByRelPath[rel] = item
                            diskFilesByDocId[item.docId] = rel to item
                        }
                    }
                }

                val attachmentsRootDocId = dirCache[FolderSyncCodec.ATTACHMENTS_FOLDER_NAME]
                val scannedAttachments = if (attachmentsRootDocId != null) {
                    scanAttachmentsTree(
                        resolver = resolver,
                        treeUri = treeUri,
                        attachmentsRootDocId = attachmentsRootDocId,
                        dirCache = dirCache,
                        watchedDirIds = watchedDirIds
                    )
                } else {
                    ScannedAttachmentsTree()
                }
                if (scannedAttachments.hasTempFiles) {
                    hasActiveSyncthingTempFiles = true
                }

                refreshContentObservers(treeUri, watchedDirIds)

                // Scan _System folder + _System/fonts subfolder (lightweight metadata check)
                val sysDocId = dirCache[FolderSyncCodec.SYSTEM_FOLDER_NAME]
                val sysChildren = if (sysDocId != null) queryChildren(resolver, treeUri, sysDocId) else emptyList()
                val sysFilesByName = sysChildren.filter { !it.isDir }.associateBy { it.name }
                val sysFontsDir = sysChildren.firstOrNull { it.isDir && it.name == FolderSyncCodec.FONTS_FOLDER_NAME }
                if (sysFontsDir != null) {
                    dirCache["${FolderSyncCodec.SYSTEM_FOLDER_NAME}/${FolderSyncCodec.FONTS_FOLDER_NAME}"] = sysFontsDir.docId
                }
                val fontFilesByName = if (sysFontsDir != null) {
                    queryChildren(resolver, treeUri, sysFontsDir.docId)
                        .filter { !it.isDir }
                        .associateBy { it.name }
                } else emptyMap()

                var pulledFromFolder = 0
                var writtenToFolder = 0
                var deletedFromFolder = 0
                var deletedFromApp = 0

                // -----------------------------------------------------------------
                // PHASE A: Two-way read of externally modified or newly dropped .md files + _System data
                // -----------------------------------------------------------------
                if (cfg.bidirectional) {
                    // A0: _System/fonts + _System/einstellungen.json (global display, AI, Bibleraten)
                    val safSettingsDoc = sysFilesByName[FolderSyncCodec.SETTINGS_FILE_NAME]
                    if (safSettingsDoc != null &&
                        (forceFullVerify ||
                            safSettingsDoc.lastModified > index.settingsMtime + 1000L ||
                            (safSettingsDoc.sizeBytes >= 0L && index.settingsSize >= 0L && safSettingsDoc.sizeBytes != index.settingsSize) ||
                            index.settingsHash.isBlank())
                    ) {
                        val rawSettings = readDocText(resolver, treeUri, safSettingsDoc.docId)
                        if (!rawSettings.isNullOrBlank()) {
                            val decoded = FolderSyncCodec.decodeSettingsJson(rawSettings, settingsRepo)
                            if (decoded.display != null && decoded.displayUpdatedAt > 0L) {
                                val fontBytes = LinkedHashMap<String, ByteArray>()
                                for (cf in decoded.display.customFonts) {
                                    val existingFont = settingsRepo.getCustomFontFile(cf.fileName)
                                    if (existingFont == null || !existingFont.exists()) {
                                        val remoteFontDoc = fontFilesByName[cf.fileName]
                                        if (remoteFontDoc != null) {
                                            readDocBytes(resolver, treeUri, remoteFontDoc.docId)?.let { bytes ->
                                                fontBytes[cf.fileName] = bytes
                                            }
                                        }
                                    }
                                }
                                if (settingsRepo.mergeRemoteDisplaySettings(decoded.display, decoded.displayUpdatedAt, fontBytes)) {
                                    pulledFromFolder++
                                }
                            }
                            if (decoded.aiSettings != null && settingsRepo.mergeRemoteAiTeacherSettings(decoded.aiSettings)) {
                                pulledFromFolder++
                            }
                            if (decoded.bibleExplorer != null && decoded.bibleExplorerUpdatedAt > 0L) {
                                if (settingsRepo.mergeRemoteBibleExplorerState(decoded.bibleExplorer, decoded.bibleExplorerUpdatedAt)) {
                                    pulledFromFolder++
                                }
                            }
                            index.settingsMtime = safSettingsDoc.lastModified
                            index.settingsSize = safSettingsDoc.sizeBytes
                        }
                    }

                    // A0b: KI-Lehrer/*.md & *.json (eigene KI-Lehrer als einzelne Dateien)
                    val aiTeachersDirDocId = dirCache[FolderSyncCodec.AI_TEACHERS_FOLDER_NAME]
                    if (aiTeachersDirDocId != null) {
                        val teacherChildren = queryChildren(resolver, treeUri, aiTeachersDirDocId)
                        if (teacherChildren.any { !it.isDir && isSyncthingTempName(it.name) }) {
                            hasActiveSyncthingTempFiles = true
                        }
                        val diskTeachers = teacherChildren.filter { !it.isDir && isSyncableTeacherFileName(it.name) }
                        val diskByDocId = diskTeachers.associateBy { it.docId }
                        val diskByLower = diskTeachers.associateBy { it.name.lowercase(Locale.ROOT) }
                        val trackedByDocId = index.aiTeachers.values.associateBy { it.docId }
                        val trackedByLower = index.aiTeachers.values.associateBy { it.fileName.lowercase(Locale.ROOT) }
                        val currentLocalTeachersById = settingsRepo.getAiTeacherSettingsOnce().customTeachers.associateBy { it.id }

                        val externalUpserts = mutableListOf<CustomAiTeacher>()
                        for (doc in diskTeachers) {
                            val tracked = trackedByDocId[doc.docId] ?: trackedByLower[doc.name.lowercase(Locale.ROOT)]
                            val needsRead = forceFullVerify ||
                                tracked == null ||
                                (doc.lastModified > 0L && doc.lastModified > tracked.lastKnownMtime + 1000L) ||
                                (doc.sizeBytes >= 0L && tracked.lastKnownSize >= 0L && doc.sizeBytes != tracked.lastKnownSize)
                            if (!needsRead) continue
                            val rawText = readDocText(resolver, treeUri, doc.docId) ?: continue
                            val hash = FolderSyncCodec.sha256Hex(rawText)
                            if (tracked != null && tracked.contentHash == hash && currentLocalTeachersById.containsKey(tracked.teacherId)) {
                                index.aiTeachers[tracked.teacherId] = tracked.copy(
                                    fileName = doc.name,
                                    docId = doc.docId,
                                    lastKnownMtime = doc.lastModified,
                                    lastKnownSize = doc.sizeBytes
                                )
                                continue
                            }
                            val parsed = AiTeacherFileCodec.parse(
                                fileName = doc.name,
                                rawText = rawText,
                                fallbackUpdatedAt = doc.lastModified.takeIf { it > 0L } ?: System.currentTimeMillis()
                            ) ?: continue
                            externalUpserts.add(parsed)
                            index.aiTeachers[parsed.id] = TrackedAiTeacherFile(
                                teacherId = parsed.id,
                                fileName = doc.name,
                                docId = doc.docId,
                                contentHash = hash,
                                lastKnownMtime = doc.lastModified,
                                lastKnownSize = doc.sizeBytes
                            )
                        }

                        val externalDeletedIds = LinkedHashSet<String>()
                        if (!hasActiveSyncthingTempFiles) {
                            val trackedCopy = index.aiTeachers.values.toList()
                            for (tracked in trackedCopy) {
                                val stillOnDisk = diskByDocId.containsKey(tracked.docId) ||
                                    diskByLower.containsKey(tracked.fileName.lowercase(Locale.ROOT))
                                if (!stillOnDisk) {
                                    val localTeacher = currentLocalTeachersById[tracked.teacherId]
                                    val locallyModifiedAfterTrack = localTeacher != null &&
                                        localTeacher.updatedAt > tracked.lastKnownMtime + 1500L
                                    if (!locallyModifiedAfterTrack) {
                                        externalDeletedIds.add(tracked.teacherId)
                                        index.aiTeachers.remove(tracked.teacherId)
                                    }
                                }
                            }
                        }

                        if (externalUpserts.isNotEmpty() || externalDeletedIds.isNotEmpty()) {
                            if (settingsRepo.mergeExternalCustomAiTeachers(externalUpserts, externalDeletedIds)) {
                                pulledFromFolder += externalUpserts.size
                                deletedFromApp += externalDeletedIds.size
                            }
                        }
                    }

                    // A1: _System/sammlungen_personen.json (Sub-Journals, Personen, Lesezeichen/Markierungen/Lesestände)
                    val safMetaDoc = sysFilesByName[FolderSyncCodec.METADATA_FILE_NAME]
                    if (safMetaDoc != null &&
                        (safMetaDoc.lastModified > index.metaMtime + 1000L ||
                            (safMetaDoc.sizeBytes >= 0L && index.metaSize >= 0L && safMetaDoc.sizeBytes != index.metaSize) ||
                            index.metaHash.isBlank())
                    ) {
                        val rawMeta = readDocText(resolver, treeUri, safMetaDoc.docId)
                        if (!rawMeta.isNullOrBlank()) {
                            val parsedMeta = runCatching {
                                SanctuaryJsonCodec.parseStoreJson(JSONObject(rawMeta))
                            }.getOrNull()
                            if (parsedMeta != null) {
                                var appliedMeta = 0
                                for (c in parsedMeta.collections) {
                                    if (repository.mergeRemoteCollectionInternal(c, notifyFolderSync = false)) {
                                        createdColsFromFolder.add(c)
                                        appliedMeta++
                                    }
                                }
                                for (p in parsedMeta.people) {
                                    if (repository.mergeRemotePersonInternal(p, notifyFolderSync = false)) {
                                        appliedMeta++
                                    }
                                }
                                for (rs in parsedMeta.readingStates) {
                                    if (repository.mergeRemoteReadingStateInternal(rs, notifyFolderSync = false)) {
                                        appliedMeta++
                                    }
                                }
                                for (pr in parsedMeta.prayers) {
                                    if (repository.mergeRemotePrayerInternal(pr, notifyFolderSync = false)) {
                                        appliedMeta++
                                    }
                                }
                                if (appliedMeta > 0) pulledFromFolder++
                                index.metaMtime = safMetaDoc.lastModified
                                index.metaSize = safMetaDoc.sizeBytes
                            }
                        }
                    }

                    // A2: _System/ki_bibellehrer.json (KI-Chats)
                    val safAiDoc = sysFilesByName[FolderSyncCodec.AI_CHATS_FILE_NAME]
                    if (safAiDoc != null &&
                        (safAiDoc.lastModified > index.aiMtime + 1000L ||
                            (safAiDoc.sizeBytes >= 0L && index.aiSize >= 0L && safAiDoc.sizeBytes != index.aiSize) ||
                            index.aiHash.isBlank())
                    ) {
                        val rawAi = readDocText(resolver, treeUri, safAiDoc.docId)
                        if (!rawAi.isNullOrBlank()) {
                            val bundles = FolderSyncCodec.decodeAiSessionsJson(rawAi)
                            var appliedChats = 0
                            for (b in bundles) {
                                if (repository.mergeRemoteAiSessionBundle(b)) appliedChats++
                            }
                            if (appliedChats > 0) pulledFromFolder++
                            index.aiMtime = safAiDoc.lastModified
                            index.aiSize = safAiDoc.sizeBytes
                        }
                    }

                    // A3: Bibel/*.sqlite3 / .sqlite / .db (direkte SQLite3-Bibeln im Bibel-Unterordner)
                    val bibleRes = pullSqliteResourceFolder(
                        resolver = resolver,
                        treeUri = treeUri,
                        dirDocId = dirCache[FolderSyncCodec.BIBLE_FOLDER_NAME],
                        labelPrefix = "Bibel",
                        trackedMap = index.bibleFiles,
                        forceFullVerify = forceFullVerify,
                        hasTempFilesAlready = hasActiveSyncthingTempFiles,
                        resolveLocal = { repository.bibleLibrary.resolveLocalFile(it) },
                        invalidateLocal = { repository.bibleLibrary.invalidateModule(it) },
                        deleteLocal = { repository.bibleLibrary.deleteModule(it) }
                    )
                    if (bibleRes.sawTempFiles) hasActiveSyncthingTempFiles = true
                    pulledFromFolder += bibleRes.pulled
                    deletedFromApp += bibleRes.deleted
                    if (bibleRes.changed) {
                        repository.refreshBibleLibrary()
                    }

                    // A3b: Kommentare/ und Wörterbücher/ (SQLite3 MyBible/MySword-Module, inkl. NFC/NFD & Alias-Ordner)
                    val commDirDocId = resolveResourceDirId(dirCache, FolderSyncCodec.COMMENTARIES_FOLDER_NAME, COMMENTARY_DIR_ALIASES)
                    if (commDirDocId != null) dirCache[FolderSyncCodec.COMMENTARIES_FOLDER_NAME] = commDirDocId
                    val commRes = pullSqliteResourceFolder(
                        resolver = resolver,
                        treeUri = treeUri,
                        dirDocId = commDirDocId,
                        labelPrefix = "Kommentar",
                        trackedMap = index.commentaryFiles,
                        forceFullVerify = forceFullVerify,
                        hasTempFilesAlready = hasActiveSyncthingTempFiles,
                        resolveLocal = { repository.bibleResources.resolveCommentaryFile(it) },
                        invalidateLocal = { repository.bibleResources.invalidateCommentaryModule(it) },
                        deleteLocal = { repository.bibleResources.deleteCommentaryModule(it) }
                    )
                    if (commRes.sawTempFiles) hasActiveSyncthingTempFiles = true
                    pulledFromFolder += commRes.pulled
                    deletedFromApp += commRes.deleted

                    val dictDirDocId = resolveResourceDirId(dirCache, FolderSyncCodec.DICTIONARIES_FOLDER_NAME, DICTIONARY_DIR_ALIASES)
                    if (dictDirDocId != null) dirCache[FolderSyncCodec.DICTIONARIES_FOLDER_NAME] = dictDirDocId
                    val dictRes = pullSqliteResourceFolder(
                        resolver = resolver,
                        treeUri = treeUri,
                        dirDocId = dictDirDocId,
                        labelPrefix = "Wörterbuch",
                        trackedMap = index.dictionaryFiles,
                        forceFullVerify = forceFullVerify,
                        hasTempFilesAlready = hasActiveSyncthingTempFiles,
                        resolveLocal = { repository.bibleResources.resolveDictionaryFile(it) },
                        invalidateLocal = { repository.bibleResources.invalidateDictionaryModule(it) },
                        deleteLocal = { repository.bibleResources.deleteDictionaryModule(it) }
                    )
                    if (dictRes.sawTempFiles) hasActiveSyncthingTempFiles = true
                    pulledFromFolder += dictRes.pulled
                    deletedFromApp += dictRes.deleted

                    if (bibleRes.changed || commRes.changed || dictRes.changed) {
                        repository.refreshBibleResources()
                    }
                }

                if (cfg.bidirectional && diskFilesByRelPath.isNotEmpty()) {
                    val existingEntities = repository.getAllEntryEntitiesOnce()
                    val entitiesById = existingEntities.associateBy { it.id }
                    var collectionsList = repository.getAllCollectionsOnce()
                    val trackedByDocId = index.entries.values.associateBy { it.docId }
                    val trackedByRelPath = index.entries.values.associateBy { it.relativePath.lowercase(Locale.ROOT) }
                    val nowStamp = SyncUtils.nowUtcStamp()

                    for ((relPath, safDoc) in diskFilesByRelPath) {
                        yield()
                        val tracked = trackedByDocId[safDoc.docId]
                            ?: trackedByRelPath[relPath.lowercase(Locale.ROOT)]

                        val needsRead = tracked == null ||
                            (safDoc.lastModified > 0L && safDoc.lastModified > tracked.lastKnownMtime + 1000L) ||
                            (safDoc.sizeBytes >= 0L && tracked.lastKnownSize >= 0L && safDoc.sizeBytes != tracked.lastKnownSize)
                        if (!needsRead) continue

                        val rawText = readDocText(resolver, treeUri, safDoc.docId) ?: continue
                        val diskHash = FolderSyncCodec.sha256Hex(rawText)
                        if (tracked != null && diskHash == tracked.contentHash) {
                            // Content didn't change, just refresh mtime & size in index
                            index.entries[tracked.entryId] = tracked.copy(
                                docId = safDoc.docId,
                                relativePath = relPath,
                                lastKnownMtime = safDoc.lastModified,
                                lastKnownSize = safDoc.sizeBytes
                            )
                            continue
                        }

                        val segments = relPath.split('/')
                        val domainFromDir = FolderSyncCodec.domainFromFolderName(segments.firstOrNull().orEmpty())
                            ?: DomainType.EBOOK
                        val subFolderName = if ((domainFromDir == DomainType.JOURNAL || domainFromDir == DomainType.EBOOK || domainFromDir == DomainType.PREDIGT) && segments.size >= 3) {
                            segments[1]
                        } else null

                        val existingEntity = tracked?.let { entitiesById[it.entryId] }
                        val existingEntry = existingEntity?.let { repository.hydrateEntityPublic(it) }

                        val decoded = FolderSyncCodec.decodeMarkdownFile(
                            rawText = rawText,
                            fileName = safDoc.name,
                            folderDomain = domainFromDir,
                            subJournalName = subFolderName,
                            existingEntry = existingEntry,
                            existingCollections = collectionsList,
                            fallbackTimestamp = nowStamp
                        )

                        var targetEntry = decoded.entry
                        // Auto-create Sub-Journal or E-Book folder if file was placed in a new subfolder
                        val expectedCollectionKind = when (targetEntry.domain) {
                            DomainType.EBOOK -> "ebook"
                            DomainType.JOURNAL -> "journal"
                            else -> null
                        }
                        if (expectedCollectionKind != null &&
                            targetEntry.collectionId == null &&
                            !decoded.inferredCollectionName.isNullOrBlank()
                        ) {
                            val colName = decoded.inferredCollectionName
                            val existingCol = collectionsList.firstOrNull {
                                it.kind == expectedCollectionKind && (
                                    it.name.equals(colName, ignoreCase = true) ||
                                        FolderSyncCodec.sanitizeSegment(it.name, "").equals(colName, ignoreCase = true)
                                    )
                            }
                            val resolvedCol = existingCol ?: CollectionItem(
                                id = "col-${UUID.randomUUID().toString().take(8)}",
                                name = colName,
                                kind = expectedCollectionKind
                            ).also { newCol ->
                                repository.saveCollection(newCol, notifyFolderSync = false)
                                collectionsList = collectionsList + newCol
                                createdColsFromFolder.add(newCol)
                            }
                            targetEntry = targetEntry.copy(collectionId = resolvedCol.id)
                        }

                        val matchedInDb = entitiesById[targetEntry.id]
                        if (matchedInDb != null) {
                            val localTs = SyncUtils.parseTimestampMillis(matchedInDb.updated)
                            val diskTs = SyncUtils.parseTimestampMillis(targetEntry.updated)
                            if (tracked == null && diskTs <= localTs) {
                                // DB copy is already newer or equal; verify if disk copy already matches canonical markdown
                                val hydratedMatched = repository.hydrateEntityPublic(matchedInDb)
                                val canonicalHash = FolderSyncCodec.sha256Hex(
                                    FolderSyncCodec.encodeEntryMarkdown(hydratedMatched, collectionsList.associateBy { it.id })
                                )
                                val exactMatch = canonicalHash == diskHash
                                index.entries[matchedInDb.id] = TrackedFolderEntry(
                                    entryId = matchedInDb.id,
                                    relativePath = relPath,
                                    docId = safDoc.docId,
                                    updatedStamp = if (exactMatch) matchedInDb.updated else "",
                                    contentHash = if (exactMatch) diskHash else "",
                                    lastKnownMtime = safDoc.lastModified,
                                    lastKnownSize = safDoc.sizeBytes
                                )
                                continue
                            }
                        }

                        val matchedUpdatedMs = matchedInDb?.let { SyncUtils.parseTimestampMillis(it.updated) } ?: -1L
                        val diskUpdatedMs = SyncUtils.parseTimestampMillis(targetEntry.updated)
                        val preserveUpdated = when {
                            !decoded.hadFrontmatterUpdated -> true
                            matchedInDb == null -> true
                            diskUpdatedMs > matchedUpdatedMs -> true
                            else -> false
                        }

                        val savedEntry = repository.saveEntry(
                            entry = targetEntry,
                            notifyFolderSync = false,
                            preserveUpdatedTimestamp = preserveUpdated
                        )
                        changedEntriesFromFolder.add(savedEntry)
                        pulledFromFolder++

                        // Record clean hash & timestamp if canonical markdown matches disk (zero rewrite loop)
                        val renderedCanonical = FolderSyncCodec.encodeEntryMarkdown(
                            savedEntry,
                            collectionsList.associateBy { it.id }
                        )
                        val renderedHash = FolderSyncCodec.sha256Hex(renderedCanonical)
                        index.entries[savedEntry.id] = TrackedFolderEntry(
                            entryId = savedEntry.id,
                            relativePath = relPath,
                            docId = safDoc.docId,
                            updatedStamp = if (decoded.hadFrontmatterId && diskHash == renderedHash) savedEntry.updated else "",
                            contentHash = diskHash,
                            lastKnownMtime = safDoc.lastModified,
                            lastKnownSize = safDoc.sizeBytes
                        )
                    }
                }

                // -----------------------------------------------------------------
                // PHASE A2: Propagate external deletions (e.g., deleted via Syncthing on another device)
                // -----------------------------------------------------------------
                if (cfg.bidirectional && !hasActiveSyncthingTempFiles && index.entries.isNotEmpty()) {
                    val currentDiskRelPathsLower = diskFilesByRelPath.keys
                        .asSequence()
                        .map { it.lowercase(Locale.ROOT) }
                        .toHashSet()
                    val dbEntitiesById = repository.getAllEntryEntitiesOnce().associateBy { it.id }
                    val nowMillis = System.currentTimeMillis()
                    for ((entryId, tracked) in index.entries.entries.toList()) {
                        if (tracked.updatedStamp.isBlank()) continue
                        if (diskFilesByDocId.containsKey(tracked.docId)) continue
                        if (currentDiskRelPathsLower.contains(tracked.relativePath.lowercase(Locale.ROOT))) continue

                        val dbEnt = dbEntitiesById[entryId]
                        if (dbEnt == null) {
                            index.entries.remove(entryId)
                        } else if (dbEnt.updated == tracked.updatedStamp) {
                            index.entries.remove(entryId)
                            if (repository.applyRemoteDeletion(
                                    itemType = "entry",
                                    itemId = entryId,
                                    deletedAt = nowMillis,
                                    notifyFolderSync = false
                                )
                            ) {
                                deletedFromApp++
                            }
                        }
                    }
                }

                // -----------------------------------------------------------------
                // PHASE A4: Bidirectional PULL of Attachments (_System/anhaenge.json + Anhaenge/)
                // Runs after entries are pulled so parent entryIds already exist locally.
                // -----------------------------------------------------------------
                val remoteAttachmentTombstones = LinkedHashMap<String, Long>()
                if (cfg.bidirectional) {
                    val attachmentStorage = repository.attachmentStorage
                    val allEntriesAfterPull = repository.getAllEntryEntitiesOnce()
                    val entriesAfterPullById = allEntriesAfterPull.associateBy { it.id }
                    var localDeletedAtts = repository.getDeletedAttachmentsMapOnce()

                    // A4a: Pull structured manifest _System/anhaenge.json
                    val safAttManifestDoc = sysFilesByName[FolderSyncCodec.ATTACHMENTS_MANIFEST_FILE_NAME]
                    val existingLocalAttsPre = repository.getAllAttachmentsOnce()
                    val anyLocalAttachmentFileMissing = existingLocalAttsPre.any { !attachmentStorage.fileExists(it) }
                    if (safAttManifestDoc != null &&
                        (forceFullVerify ||
                            anyLocalAttachmentFileMissing ||
                            safAttManifestDoc.lastModified > index.attachmentsMtime + 1000L ||
                            (safAttManifestDoc.sizeBytes >= 0L && index.attachmentsSize >= 0L && safAttManifestDoc.sizeBytes != index.attachmentsSize) ||
                            index.attachmentsHash.isBlank())
                    ) {
                        val rawAttJson = readDocText(resolver, treeUri, safAttManifestDoc.docId)
                        val decodedAtts = rawAttJson?.let { FolderSyncCodec.decodeAttachmentsManifestJson(it) }
                        if (decodedAtts != null) {
                            remoteAttachmentTombstones.putAll(decodedAtts.deleted)
                            for ((deadAttId, deletedAt) in decodedAtts.deleted) {
                                if (repository.applyRemoteAttachmentDeletionInternal(deadAttId, deletedAt)) {
                                    index.pushedAttachments.remove(deadAttId)
                                    deletedFromApp++
                                }
                            }
                            localDeletedAtts = repository.getDeletedAttachmentsMapOnce()

                            for (rec in decodedAtts.attachments) {
                                yield()
                                val remoteAtt = rec.attachment
                                val localDelTs = localDeletedAtts[remoteAtt.id]
                                if (localDelTs != null && localDelTs >= remoteAtt.createdAt) continue

                                val safDocMatch = resolveSafAttachmentDoc(
                                    scanned = scannedAttachments,
                                    preferredSafRelPath = rec.safRelativePath,
                                    attachmentId = remoteAtt.id,
                                    entryId = remoteAtt.entryId,
                                    fileName = remoteAtt.fileName
                                ) ?: continue

                                val parentEntry = entriesAfterPullById[remoteAtt.entryId]
                                val targetRelPath = remoteAtt.relativePath.takeIf { it.isNotBlank() }
                                    ?: attachmentStorage.buildStructuredRelativePath(
                                        domain = parentEntry?.let { DomainType.fromId(it.domain) } ?: DomainType.JOURNAL,
                                        entryDate = parentEntry?.date.orEmpty(),
                                        entryId = remoteAtt.entryId,
                                        attachmentId = remoteAtt.id,
                                        cleanFileName = AttachmentStorageManager.sanitizeFileName(remoteAtt.fileName)
                                    )
                                val normalizedAtt = remoteAtt.copy(relativePath = targetRelPath)
                                val localFile = attachmentStorage.resolveFile(normalizedAtt)
                                val expectedBytes = safDocMatch.sizeBytes.takeIf { it > 0L } ?: normalizedAtt.sizeBytes
                                val needsBinaryCopy = !localFile.exists() ||
                                    !localFile.isFile ||
                                    localFile.length() <= 0L ||
                                    (expectedBytes > 0L && localFile.length() != expectedBytes)

                                var fileCopied = false
                                if (needsBinaryCopy) {
                                    if (copyDocToFileAtomic(resolver, treeUri, safDocMatch.docId, localFile)) {
                                        fileCopied = true
                                    } else {
                                        continue
                                    }
                                }
                                val enriched = attachmentStorage.enrichLocalFileMetadata(normalizedAtt)
                                val merged = repository.mergeRemoteAttachmentInternal(enriched, notifyFolderSync = false)
                                index.pushedAttachments[enriched.id] = safDocMatch.docId
                                if (fileCopied || merged) {
                                    pulledFromFolder++
                                }
                            }
                            index.attachmentsMtime = safAttManifestDoc.lastModified
                            index.attachmentsSize = safAttManifestDoc.sizeBytes
                        }
                    }

                    // A4b: Direct / Legacy discovery in Anhaenge/ (immediately imports files already pushed
                    // by another device without a manifest, or files placed directly in Anhaenge/)
                    if (scannedAttachments.filesByRelPath.isNotEmpty()) {
                        val currentAtts = repository.getAllAttachmentsOnce().toMutableList()
                        val knownDocIds = index.pushedAttachments.values.toHashSet()
                        val entriesByDomain = allEntriesAfterPull.groupBy { DomainType.fromId(it.domain) }

                        for ((safRelPath, safDoc) in scannedAttachments.filesByRelPath) {
                            yield()
                            if (safDoc.docId in knownDocIds) continue
                            if (safDoc.sizeBytes == 0L) continue

                            val parsed = parseSafAttachmentPath(safRelPath, safDoc.name)
                            val parentEntry = matchEntryForSafAttachment(
                                parsed = parsed,
                                allEntries = allEntriesAfterPull,
                                entriesByDomain = entriesByDomain
                            ) ?: continue

                            // Check if this attachment is already in local DB (avoid duplicates!)
                            val existingMatch = currentAtts.firstOrNull { att ->
                                att.entryId == parentEntry.id && (
                                    (parsed.attIdPrefix.isNotBlank() && att.id.endsWith(parsed.attIdPrefix, ignoreCase = true)) ||
                                        att.fileName.equals(parsed.cleanFileName, ignoreCase = true)
                                    )
                            }
                            if (existingMatch != null) {
                                val localFile = attachmentStorage.resolveFile(existingMatch)
                                if (!localFile.exists() || localFile.length() <= 0L) {
                                    if (copyDocToFileAtomic(resolver, treeUri, safDoc.docId, localFile)) {
                                        val enriched = attachmentStorage.enrichLocalFileMetadata(existingMatch)
                                        repository.mergeRemoteAttachmentInternal(enriched, notifyFolderSync = false)
                                        pulledFromFolder++
                                    }
                                }
                                index.pushedAttachments[existingMatch.id] = safDoc.docId
                                knownDocIds.add(safDoc.docId)
                                continue
                            }

                            val deterministicId = "att-sync-" + FolderSyncCodec.sha256Hex(
                                "${parentEntry.id}|${safRelPath.lowercase(Locale.ROOT)}"
                            ).take(12)
                            if (localDeletedAtts.containsKey(deterministicId) || remoteAttachmentTombstones.containsKey(deterministicId)) {
                                continue
                            }

                            val domain = DomainType.fromId(parentEntry.domain)
                            val cleanName = AttachmentStorageManager.sanitizeFileName(parsed.cleanFileName)
                            val relPath = attachmentStorage.buildStructuredRelativePath(
                                domain = domain,
                                entryDate = parentEntry.date,
                                entryId = parentEntry.id,
                                attachmentId = deterministicId,
                                cleanFileName = cleanName
                            )
                            val mime = AttachmentStorageManager.guessMimeFromName(cleanName) ?: "application/octet-stream"
                            val baseAtt = EntryAttachment(
                                id = deterministicId,
                                entryId = parentEntry.id,
                                fileName = cleanName,
                                mimeType = mime,
                                mediaKind = AttachmentMediaKind.detect(mime, cleanName),
                                relativePath = relPath,
                                sizeBytes = safDoc.sizeBytes.coerceAtLeast(0L),
                                createdAt = safDoc.lastModified.takeIf { it > 0L } ?: System.currentTimeMillis()
                            )
                            val localFile = attachmentStorage.resolveFile(baseAtt)
                            if (!copyDocToFileAtomic(resolver, treeUri, safDoc.docId, localFile)) continue

                            val enriched = attachmentStorage.enrichLocalFileMetadata(baseAtt)
                            if (repository.mergeRemoteAttachmentInternal(enriched, notifyFolderSync = false)) {
                                currentAtts.add(enriched)
                                pulledFromFolder++
                            }
                            index.pushedAttachments[enriched.id] = safDoc.docId
                            knownDocIds.add(safDoc.docId)
                        }
                    }
                }

                // -----------------------------------------------------------------
                // PHASE B: Push only changed, new, moved, or deleted entries to SAF
                // -----------------------------------------------------------------
                val allEntities = repository.getAllEntryEntitiesOnce()
                val collections = repository.getAllCollectionsOnce()
                val collectionsById = collections.associateBy { it.id }
                val currentEntryIds = allEntities.asSequence().map { it.id }.toHashSet()

                // 1. Remove files whose entries were deleted in the app
                val removedIds = index.entries.keys.filter { it !in currentEntryIds }
                for (deadId in removedIds) {
                    val tracked = index.entries.remove(deadId) ?: continue
                    deleteDocIfExists(resolver, treeUri, tracked.docId)
                    deletedFromFolder++
                }

                // 2. Deterministic target relative path per entry
                val usedPaths = HashSet<String>(allEntities.size * 2)
                val sortedForPaths = allEntities.sortedWith(
                    compareBy<com.example.data.EntryEntity> { it.created }.thenBy { it.id }
                )
                val targetPathById = HashMap<String, String>(allEntities.size * 2)
                for (e in sortedForPaths) {
                    val tempDomain = DomainType.fromId(e.domain)
                    val dummy = JournalEntry(
                        id = e.id,
                        domain = tempDomain,
                        title = e.title,
                        collectionId = e.collectionId
                    )
                    targetPathById[e.id] = FolderSyncCodec.computeRelativePath(dummy, collectionsById, usedPaths)
                }

                val pendingWrites = allEntities.filter { entity ->
                    val targetRel = targetPathById[entity.id] ?: return@filter false
                    val tracked = index.entries[entity.id]
                    if (tracked == null) return@filter true
                    if (tracked.updatedStamp != entity.updated) return@filter true
                    if (tracked.relativePath != targetRel) return@filter true
                    if (forceFullVerify && !diskFilesByDocId.containsKey(tracked.docId)) return@filter true
                    false
                }

                val totalPending = pendingWrites.size
                for ((idx, entity) in pendingWrites.withIndex()) {
                    yield()
                    if (totalPending >= 8 && idx % 5 == 0) {
                        _state.update {
                            it.copy(lastSummary = "Synchronisiere ${idx + 1} / $totalPending Dateien…")
                        }
                    }

                    val targetRel = targetPathById[entity.id] ?: continue
                    val tracked = index.entries[entity.id]
                    val hydrated = repository.hydrateEntityPublic(entity)
                    val mdText = FolderSyncCodec.encodeEntryMarkdown(hydrated, collectionsById)
                    val newHash = FolderSyncCodec.sha256Hex(mdText)

                    val existingAtTarget = diskFilesByRelPath[targetRel]

                    // If moved/renamed, remove the old file first (unless it's literally the same doc)
                    if (tracked != null &&
                        tracked.relativePath != targetRel &&
                        tracked.docId != existingAtTarget?.docId
                    ) {
                        deleteDocIfExists(resolver, treeUri, tracked.docId)
                        deletedFromFolder++
                    }

                    val hasExistingTrackedTarget = tracked != null &&
                        tracked.relativePath == targetRel &&
                        diskFilesByDocId.containsKey(tracked.docId)
                    val isNewDoc = existingAtTarget == null && !hasExistingTrackedTarget
                    val targetDocId: String = when {
                        existingAtTarget != null -> existingAtTarget.docId
                        hasExistingTrackedTarget -> tracked.docId
                        else -> {
                            val parts = targetRel.split('/')
                            var parentDocId: String = rootDocId
                            var pathAcc = ""
                            for (dIdx in 0 until parts.lastIndex) {
                                val seg = parts[dIdx]
                                pathAcc = if (pathAcc.isEmpty()) seg else "$pathAcc/$seg"
                                parentDocId = ensureDir(resolver, treeUri, parentDocId, pathAcc, seg, dirCache)
                            }
                            createFile(resolver, treeUri, parentDocId, "text/markdown", parts.last())
                        }
                    }

                    val writtenMtime = writeDocTextIfChanged(
                        resolver = resolver,
                        treeUri = treeUri,
                        docId = targetDocId,
                        text = mdText,
                        docExistedBefore = !isNewDoc
                    )
                    val docMeta = queryDocMeta(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, targetDocId))
                    val effectiveMtime = writtenMtime ?: existingAtTarget?.lastModified ?: docMeta.first
                    val effectiveSize = if (docMeta.second >= 0L) docMeta.second else mdText.toByteArray(Charsets.UTF_8).size.toLong()
                    index.entries[entity.id] = TrackedFolderEntry(
                        entryId = entity.id,
                        relativePath = targetRel,
                        docId = targetDocId,
                        updatedStamp = hydrated.updated,
                        contentHash = newHash,
                        lastKnownMtime = effectiveMtime,
                        lastKnownSize = effectiveSize
                    )
                    if (writtenMtime != null) {
                        writtenToFolder++
                    }
                }

                // 3. Complete _System Sync (Collections/People/ReadingStates, Display Settings + Fonts, AI Chats, GZIP Bible)
                var sysFilesWritten = 0
                suspend fun resolveSysDirId(): String = ensureDir(
                    resolver = resolver,
                    treeUri = treeUri,
                    parentDocId = rootDocId,
                    relDirPath = FolderSyncCodec.SYSTEM_FOLDER_NAME,
                    dirName = FolderSyncCodec.SYSTEM_FOLDER_NAME,
                    dirCache = dirCache
                )

                // 3a. Collections, People, ReadingStates, Prayers
                val people = repository.getAllPeopleOnce()
                val readingStates = repository.getAllReadingStateEntitiesOnce()
                val prayers = repository.getAllPrayersOnce()
                val sysMetaFile = sysFilesByName[FolderSyncCodec.METADATA_FILE_NAME]
                if (sysMetaFile != null || collections.isNotEmpty() || people.isNotEmpty() || readingStates.isNotEmpty() || prayers.isNotEmpty()) {
                    val metaJson = FolderSyncCodec.encodeSystemMetadataJson(collections, people, readingStates, prayers)
                    val metaHash = FolderSyncCodec.sha256Hex(metaJson)
                    if (metaHash != index.metaHash || sysMetaFile == null) {
                        val isNewMeta = sysMetaFile == null
                        val metaDocId = sysMetaFile?.docId ?: createFile(
                            resolver = resolver,
                            treeUri = treeUri,
                            parentDocId = resolveSysDirId(),
                            mimeType = "application/json",
                            fileName = FolderSyncCodec.METADATA_FILE_NAME
                        )
                        val writtenMtime = writeDocTextIfChanged(
                            resolver = resolver,
                            treeUri = treeUri,
                            docId = metaDocId,
                            text = metaJson,
                            docExistedBefore = !isNewMeta
                        )
                        if (writtenMtime != null) {
                            val meta = queryDocMeta(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, metaDocId))
                            index.metaMtime = writtenMtime
                            index.metaSize = meta.second
                            sysFilesWritten++
                        } else if (sysMetaFile != null) {
                            index.metaMtime = sysMetaFile.lastModified
                            index.metaSize = sysMetaFile.sizeBytes
                        }
                        index.metaHash = metaHash
                    }
                }

                // 3b. Custom Fonts + Global Display & AI Settings
                val (localDisplay, localDisplayTs) = settingsRepo.getDisplaySettingsWithTimestampOnce()
                val localAiSettings = settingsRepo.getAiTeacherSettingsOnce()
                val activeFontNames = localDisplay.customFonts.map { it.fileName }.toSet()

                val staleFontNames = index.pushedFonts.keys.filter { it !in activeFontNames }
                for (deadFont in staleFontNames) {
                    index.pushedFonts.remove(deadFont)
                    fontFilesByName[deadFont]?.let {
                        deleteDocIfExists(resolver, treeUri, it.docId)
                        sysFilesWritten++
                    }
                }

                if (localDisplay.customFonts.isNotEmpty()) {
                    for (cf in localDisplay.customFonts) {
                        val existingFontDoc = fontFilesByName[cf.fileName]
                        val bytes = settingsRepo.readCustomFontBytes(cf.fileName) ?: continue
                        val prevLen = index.pushedFonts[cf.fileName]
                        if (existingFontDoc == null || prevLen != bytes.size.toLong()) {
                            val isNewFont = existingFontDoc == null
                            val resolvedSysDirId = resolveSysDirId()
                            val fontsDirId = ensureDir(
                                resolver = resolver,
                                treeUri = treeUri,
                                parentDocId = resolvedSysDirId,
                                relDirPath = "${FolderSyncCodec.SYSTEM_FOLDER_NAME}/${FolderSyncCodec.FONTS_FOLDER_NAME}",
                                dirName = FolderSyncCodec.FONTS_FOLDER_NAME,
                                dirCache = dirCache
                            )
                            val fontDocId = existingFontDoc?.docId ?: createFile(
                                resolver = resolver,
                                treeUri = treeUri,
                                parentDocId = fontsDirId,
                                mimeType = "application/octet-stream",
                                fileName = cf.fileName
                            )
                            val writtenFontMtime = writeDocBytesIfChanged(
                                resolver = resolver,
                                treeUri = treeUri,
                                docId = fontDocId,
                                bytes = bytes,
                                docExistedBefore = !isNewFont
                            )
                            if (writtenFontMtime != null) sysFilesWritten++
                            index.pushedFonts[cf.fileName] = bytes.size.toLong()
                        }
                    }
                }

                val (localExplorer, localExplorerTs) = settingsRepo.getBibleExplorerSyncBundleOnce()
                val settingsJson = FolderSyncCodec.encodeSettingsJson(
                    display = localDisplay,
                    displayUpdatedAt = localDisplayTs,
                    aiSettings = localAiSettings,
                    bibleExplorer = localExplorer,
                    bibleExplorerUpdatedAt = localExplorerTs,
                    settingsRepo = settingsRepo
                )
                val settingsHash = FolderSyncCodec.sha256Hex(settingsJson)
                val sysSettingsFile = sysFilesByName[FolderSyncCodec.SETTINGS_FILE_NAME]
                if (settingsHash != index.settingsHash || sysSettingsFile == null) {
                    val existingDiskSettings = if (sysSettingsFile != null) {
                        readDocText(resolver, treeUri, sysSettingsFile.docId)
                    } else null
                    val matchesDisk = sysSettingsFile != null &&
                        FolderSyncCodec.settingsContentEqualsIgnoringTimestamps(existingDiskSettings, settingsJson)
                    if (matchesDisk) {
                        index.settingsMtime = sysSettingsFile.lastModified
                        index.settingsSize = sysSettingsFile.sizeBytes
                        index.settingsHash = settingsHash
                    } else {
                        val settingsDocId = sysSettingsFile?.docId ?: createFile(
                            resolver = resolver,
                            treeUri = treeUri,
                            parentDocId = resolveSysDirId(),
                            mimeType = "application/json",
                            fileName = FolderSyncCodec.SETTINGS_FILE_NAME
                        )
                        index.settingsMtime = writeDocText(resolver, treeUri, settingsDocId, settingsJson)
                        index.settingsSize = queryDocMeta(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, settingsDocId)).second
                        index.settingsHash = settingsHash
                        sysFilesWritten++
                    }
                }

                // 3b2. Eigene KI-Lehrer als einzelne .md / .json Dateien in KI-Lehrer/
                val activeCustomTeachers = localAiSettings.customTeachers
                val activeTeacherIds = activeCustomTeachers.map { it.id }.toSet()
                val existingTeachersDirId = dirCache[FolderSyncCodec.AI_TEACHERS_FOLDER_NAME]
                val diskTeacherDocsByName = if (existingTeachersDirId != null) {
                    queryChildren(resolver, treeUri, existingTeachersDirId)
                        .filter { !it.isDir && isSyncableTeacherFileName(it.name) }
                        .associateBy { it.name.lowercase(Locale.ROOT) }
                        .toMutableMap()
                } else {
                    mutableMapOf()
                }

                // Remove files of deleted custom teachers from KI-Lehrer/
                val staleTeacherIds = index.aiTeachers.keys.filter { it !in activeTeacherIds }
                for (deadId in staleTeacherIds) {
                    val tracked = index.aiTeachers.remove(deadId) ?: continue
                    deleteDocIfExists(resolver, treeUri, tracked.docId)
                    diskTeacherDocsByName.remove(tracked.fileName.lowercase(Locale.ROOT))
                    deletedFromFolder++
                }

                if (activeCustomTeachers.isNotEmpty()) {
                    val teachersDirId = ensureDir(
                        resolver = resolver,
                        treeUri = treeUri,
                        parentDocId = rootDocId,
                        relDirPath = FolderSyncCodec.AI_TEACHERS_FOLDER_NAME,
                        dirName = FolderSyncCodec.AI_TEACHERS_FOLDER_NAME,
                        dirCache = dirCache
                    )
                    for (teacher in activeCustomTeachers) {
                        val fileName = teacher.resolvedFileName()
                        val fileLower = fileName.lowercase(Locale.ROOT)
                        val encoded = AiTeacherFileCodec.encode(teacher)
                        val contentHash = FolderSyncCodec.sha256Hex(encoded)
                        val prevTracked = index.aiTeachers[teacher.id]

                        // If teacher was renamed or format switched (.md <-> .json), delete old file
                        if (prevTracked != null && !prevTracked.fileName.equals(fileName, ignoreCase = true)) {
                            deleteDocIfExists(resolver, treeUri, prevTracked.docId)
                            diskTeacherDocsByName.remove(prevTracked.fileName.lowercase(Locale.ROOT))
                            deletedFromFolder++
                        }

                        val existingDoc = diskTeacherDocsByName[fileLower]
                        if (prevTracked != null &&
                            existingDoc != null &&
                            prevTracked.contentHash == contentHash &&
                            prevTracked.fileName.equals(fileName, ignoreCase = true)
                        ) {
                            index.aiTeachers[teacher.id] = prevTracked.copy(
                                docId = existingDoc.docId,
                                lastKnownMtime = existingDoc.lastModified,
                                lastKnownSize = existingDoc.sizeBytes
                            )
                            continue
                        }

                        val isNewFile = existingDoc == null
                        val docId = existingDoc?.docId ?: createFile(
                            resolver = resolver,
                            treeUri = treeUri,
                            parentDocId = teachersDirId,
                            mimeType = teacher.fileFormat.mimeType,
                            fileName = fileName
                        )
                        val writtenMtime = writeDocTextIfChanged(
                            resolver = resolver,
                            treeUri = treeUri,
                            docId = docId,
                            text = encoded,
                            docExistedBefore = !isNewFile
                        )
                        val meta = queryDocMeta(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                        if (writtenMtime != null) {
                            writtenToFolder++
                        }
                        index.aiTeachers[teacher.id] = TrackedAiTeacherFile(
                            teacherId = teacher.id,
                            fileName = fileName,
                            docId = docId,
                            contentHash = contentHash,
                            lastKnownMtime = writtenMtime ?: existingDoc?.lastModified ?: meta.first,
                            lastKnownSize = meta.second
                        )
                    }
                }

                // 3c. KI-Bibellehrer Chat Sessions
                val aiBundles = repository.getAllAiSessionBundlesOnce()
                val sysAiFile = sysFilesByName[FolderSyncCodec.AI_CHATS_FILE_NAME]
                if (sysAiFile != null || aiBundles.isNotEmpty()) {
                    val aiJson = FolderSyncCodec.encodeAiSessionsJson(aiBundles)
                    val aiHash = FolderSyncCodec.sha256Hex(aiJson)
                    if (aiHash != index.aiHash || sysAiFile == null) {
                        val isNewAi = sysAiFile == null
                        val aiDocId = sysAiFile?.docId ?: createFile(
                            resolver = resolver,
                            treeUri = treeUri,
                            parentDocId = resolveSysDirId(),
                            mimeType = "application/json",
                            fileName = FolderSyncCodec.AI_CHATS_FILE_NAME
                        )
                        val writtenMtime = writeDocTextIfChanged(
                            resolver = resolver,
                            treeUri = treeUri,
                            docId = aiDocId,
                            text = aiJson,
                            docExistedBefore = !isNewAi
                        )
                        if (writtenMtime != null) {
                            index.aiMtime = writtenMtime
                            index.aiSize = queryDocMeta(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, aiDocId)).second
                            sysFilesWritten++
                        } else if (sysAiFile != null) {
                            index.aiMtime = sysAiFile.lastModified
                            index.aiSize = sysAiFile.sizeBytes
                        }
                        index.aiHash = aiHash
                    }
                }

                // 3d. Bidirectional Bibel/, Kommentare/, and Wörterbücher/ SQLite3 subfolders
                val biblePush = pushSqliteResourceFolder(
                    resolver = resolver,
                    treeUri = treeUri,
                    rootDocId = rootDocId,
                    dirCache = dirCache,
                    watchedDirIds = watchedDirIds,
                    folderName = FolderSyncCodec.BIBLE_FOLDER_NAME,
                    labelPrefix = "Bibel",
                    localFiles = repository.bibleLibrary.listLocalFiles(),
                    trackedMap = index.bibleFiles,
                    alwaysEnsureDir = true
                )
                writtenToFolder += biblePush.first
                deletedFromFolder += biblePush.second

                val commPush = pushSqliteResourceFolder(
                    resolver = resolver,
                    treeUri = treeUri,
                    rootDocId = rootDocId,
                    dirCache = dirCache,
                    watchedDirIds = watchedDirIds,
                    folderName = FolderSyncCodec.COMMENTARIES_FOLDER_NAME,
                    labelPrefix = "Kommentar",
                    localFiles = repository.bibleResources.listLocalCommentaryFiles(),
                    trackedMap = index.commentaryFiles,
                    alwaysEnsureDir = true
                )
                writtenToFolder += commPush.first
                deletedFromFolder += commPush.second

                val dictPush = pushSqliteResourceFolder(
                    resolver = resolver,
                    treeUri = treeUri,
                    rootDocId = rootDocId,
                    dirCache = dirCache,
                    watchedDirIds = watchedDirIds,
                    folderName = FolderSyncCodec.DICTIONARIES_FOLDER_NAME,
                    labelPrefix = "Wörterbuch",
                    localFiles = repository.bibleResources.listLocalDictionaryFiles(),
                    trackedMap = index.dictionaryFiles,
                    alwaysEnsureDir = true
                )
                writtenToFolder += dictPush.first
                deletedFromFolder += dictPush.second

                // 3e. Bidirectional Attachments push into Anhaenge/<Domain>/<yyyy-MM>/<EntryTitle>/ + _System/anhaenge.json
                sysFilesWritten += pushAttachmentsAndManifest(
                    resolver = resolver,
                    treeUri = treeUri,
                    rootDocId = rootDocId,
                    dirCache = dirCache,
                    index = index,
                    allEntities = allEntities,
                    scannedAttachments = scannedAttachments,
                    remoteAttachmentTombstones = remoteAttachmentTombstones,
                    sysFilesByName = sysFilesByName,
                    resolveSysDirId = { resolveSysDirId() }
                )

                if (writtenToFolder > 0 || deletedFromFolder > 0 || sysFilesWritten > 0) {
                    suppressObserverUntilMs = System.currentTimeMillis() + 1200L
                }

                saveIndex(index)

                // Notify P2P engine if folder dropped/edited entries
                if (createdColsFromFolder.isNotEmpty()) {
                    onCollectionsChangedLocally(createdColsFromFolder)
                }
                if (changedEntriesFromFolder.isNotEmpty()) {
                    onEntriesChangedLocally(changedEntriesFromFolder)
                }

                val pulledChanges = pulledFromFolder > 0 || deletedFromApp > 0
                if (pulledChanges) {
                    com.example.widget.SanctuaryWidgetUpdater.scheduleUpdateAll(context, delayMs = 300L)
                }

                val anyStorageChange = writtenToFolder > 0 || pulledFromFolder > 0 || deletedFromFolder > 0 || deletedFromApp > 0 || sysFilesWritten > 0
                val effectiveTime = if (anyStorageChange || cfg.lastSyncedAt == 0L) {
                    System.currentTimeMillis()
                } else {
                    cfg.lastSyncedAt
                }
                val totalRemoved = deletedFromFolder + deletedFromApp
                val summary = buildString {
                    val parts = mutableListOf<String>()
                    if (writtenToFolder > 0) parts.add("$writtenToFolder geschrieben")
                    if (pulledFromFolder > 0) parts.add("$pulledFromFolder eingelesen")
                    if (totalRemoved > 0) parts.add("$totalRemoved entfernt")
                    if (parts.isEmpty()) {
                        append("Alles aktuell (${index.entries.size} Dateien)")
                    } else {
                        append(parts.joinToString(" · "))
                    }
                }
                if (anyStorageChange || cfg.lastSyncedAt == 0L || cfg.lastSummary != summary) {
                    settingsRepo.updateFolderSyncStatus(effectiveTime, summary)
                }
                if (!hasActiveSyncthingTempFiles && localMutationEpoch.get() == epochBeforeSync) {
                    lastVerifiedCleanLocalEpoch = epochBeforeSync
                    lastVerifiedCleanTreeUri = cfg.treeUri
                }
                _state.update {
                    it.copy(
                        phase = FolderSyncPhase.SYNCED,
                        folderLabel = cfg.folderLabel,
                        trackedFilesCount = index.entries.size,
                        lastSyncedAt = effectiveTime,
                        lastSummary = summary,
                        errorMessage = null
                    )
                }
                FolderSyncRunOutcome(
                    summary = summary,
                    pulledChanges = pulledChanges,
                    anyStorageChange = anyStorageChange
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.e("FolderSyncManager", "Folder sync failed ($reason)", t)
                val msg = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Ordner-Sync fehlgeschlagen"
                _state.update {
                    it.copy(
                        phase = FolderSyncPhase.ERROR,
                        errorMessage = msg
                    )
                }
                FolderSyncRunOutcome(summary = msg)
            }
        }
    }

    private val COMMENTARY_DIR_ALIASES = setOf(
        "kommentare", "kommentar", "commentaries", "commentary"
    )
    private val DICTIONARY_DIR_ALIASES = setOf(
        "wörterbücher", "woerterbuecher", "worterbucher", "wörterbuch", "woerterbuch", "worterbuch", "dictionaries", "dictionary"
    )

    private fun resolveResourceDirId(
        dirCache: Map<String, String>,
        canonicalName: String,
        aliases: Set<String>
    ): String? {
        dirCache[canonicalName]?.let { return it }
        val targetNorm = Normalizer.normalize(canonicalName, Normalizer.Form.NFC).lowercase(Locale.GERMAN)
        for ((name, docId) in dirCache) {
            if (name.contains('/')) continue
            val norm = Normalizer.normalize(name, Normalizer.Form.NFC).lowercase(Locale.GERMAN)
            if (norm == targetNorm || norm in aliases) {
                return docId
            }
        }
        return null
    }

    private data class SqlitePullOutcome(
        val pulled: Int = 0,
        val deleted: Int = 0,
        val changed: Boolean = false,
        val sawTempFiles: Boolean = false
    )

    private suspend fun pullSqliteResourceFolder(
        resolver: ContentResolver,
        treeUri: Uri,
        dirDocId: String?,
        labelPrefix: String,
        trackedMap: MutableMap<String, TrackedBibleFile>,
        forceFullVerify: Boolean,
        hasTempFilesAlready: Boolean,
        resolveLocal: (String) -> File,
        invalidateLocal: (String) -> Unit,
        deleteLocal: suspend (String) -> Unit
    ): SqlitePullOutcome {
        if (dirDocId == null) return SqlitePullOutcome()
        val children = queryChildren(resolver, treeUri, dirDocId)
        val sawTemp = hasTempFilesAlready || children.any { !it.isDir && isSyncthingTempName(it.name) }
        val diskFiles = children.filter { !it.isDir && com.example.data.BibleLibraryManager.isSupportedBibleFileName(it.name) }
        val diskByLower = diskFiles.associateBy { it.name.lowercase(Locale.ROOT) }
        var pulled = 0
        var deleted = 0
        var changed = false

        for (doc in diskFiles) {
            yield()
            val key = doc.name.lowercase(Locale.ROOT)
            val tracked = trackedMap[key]
            val localFile = resolveLocal(doc.name)
            val localMissing = !localFile.exists() || localFile.length() <= 0L
            val sizeChanged = doc.sizeBytes > 0L && localFile.exists() && localFile.length() != doc.sizeBytes
            val mtimeChanged = tracked == null || (doc.lastModified > 0L && doc.lastModified > tracked.lastKnownMtime + 1500L)
            if (localMissing || sizeChanged || (forceFullVerify && mtimeChanged)) {
                _state.update { it.copy(lastSummary = "Synchronisiere $labelPrefix „${doc.name}“…") }
                invalidateLocal(localFile.name)
                if (copyDocToFileAtomic(resolver, treeUri, doc.docId, localFile)) {
                    if (doc.lastModified > 0L) runCatching { localFile.setLastModified(doc.lastModified) }
                    pulled++
                    changed = true
                }
            }
            trackedMap[key] = TrackedBibleFile(
                fileName = doc.name,
                docId = doc.docId,
                lastKnownMtime = doc.lastModified,
                lastKnownSize = if (doc.sizeBytes >= 0L) doc.sizeBytes else localFile.length()
            )
        }

        if (!sawTemp) {
            for ((key, tracked) in trackedMap.entries.toList()) {
                if (!diskByLower.containsKey(key)) {
                    val localFile = resolveLocal(tracked.fileName)
                    val locallyNewer = localFile.exists() && localFile.lastModified() > tracked.lastKnownMtime + 2000L
                    if (!locallyNewer) {
                        deleteLocal(tracked.fileName)
                        trackedMap.remove(key)
                        deleted++
                        changed = true
                    }
                }
            }
        }
        return SqlitePullOutcome(pulled = pulled, deleted = deleted, changed = changed, sawTempFiles = sawTemp)
    }

    private suspend fun pushSqliteResourceFolder(
        resolver: ContentResolver,
        treeUri: Uri,
        rootDocId: String,
        dirCache: MutableMap<String, String>,
        watchedDirIds: MutableSet<String>,
        folderName: String,
        labelPrefix: String,
        localFiles: List<File>,
        trackedMap: MutableMap<String, TrackedBibleFile>,
        alwaysEnsureDir: Boolean = false
    ): Pair<Int, Int> {
        val existingDirId = dirCache[folderName]
        if (!alwaysEnsureDir && localFiles.isEmpty() && trackedMap.isEmpty() && existingDirId == null) return 0 to 0
        val resDirId = ensureDir(
            resolver = resolver,
            treeUri = treeUri,
            parentDocId = rootDocId,
            relDirPath = folderName,
            dirName = folderName,
            dirCache = dirCache
        )
        watchedDirIds.add(resDirId)
        val diskDocs = queryChildren(resolver, treeUri, resDirId)
            .filter { !it.isDir && com.example.data.BibleLibraryManager.isSupportedBibleFileName(it.name) }
            .associateBy { it.name.lowercase(Locale.ROOT) }
            .toMutableMap()
        val localNamesLower = localFiles.map { it.name.lowercase(Locale.ROOT) }.toHashSet()
        var written = 0
        var deleted = 0
        for (deadKey in trackedMap.keys.filter { it !in localNamesLower }) {
            val tracked = trackedMap.remove(deadKey) ?: continue
            deleteDocIfExists(resolver, treeUri, tracked.docId)
            diskDocs.remove(deadKey)
            deleted++
        }
        for (localFile in localFiles) {
            yield()
            val key = localFile.name.lowercase(Locale.ROOT)
            val existingDoc = diskDocs[key]
            val localSize = localFile.length()
            if (existingDoc != null && existingDoc.sizeBytes == localSize) {
                trackedMap[key] = TrackedBibleFile(
                    fileName = existingDoc.name,
                    docId = existingDoc.docId,
                    lastKnownMtime = existingDoc.lastModified,
                    lastKnownSize = existingDoc.sizeBytes
                )
                continue
            }
            _state.update { it.copy(lastSummary = "Sichere $labelPrefix „${localFile.name}“…") }
            val docId = existingDoc?.docId ?: createFile(
                resolver = resolver,
                treeUri = treeUri,
                parentDocId = resDirId,
                mimeType = "application/octet-stream",
                fileName = localFile.name
            )
            val writtenMtime = copyFileToDoc(resolver, treeUri, docId, localFile)
            val meta = queryDocMeta(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
            written++
            trackedMap[key] = TrackedBibleFile(
                fileName = localFile.name,
                docId = docId,
                lastKnownMtime = writtenMtime,
                lastKnownSize = if (meta.second >= 0L) meta.second else localSize
            )
        }
        return written to deleted
    }

    private suspend fun pushAttachmentsAndManifest(
        resolver: ContentResolver,
        treeUri: Uri,
        rootDocId: String,
        dirCache: MutableMap<String, String>,
        index: FolderSyncIndex,
        allEntities: List<com.example.data.EntryEntity>,
        scannedAttachments: ScannedAttachmentsTree,
        remoteAttachmentTombstones: Map<String, Long>,
        sysFilesByName: Map<String, SafDocItem>,
        resolveSysDirId: suspend () -> String
    ): Int {
        var sysWritten = 0
        val allAttachments = repository.getAllAttachmentsOnce()
        val activeAttachmentIds = allAttachments.asSequence().map { it.id }.toHashSet()
        val removedAttIds = index.pushedAttachments.keys.filter { it !in activeAttachmentIds }
        for (deadAttId in removedAttIds) {
            val docId = index.pushedAttachments.remove(deadAttId) ?: continue
            deleteDocIfExists(resolver, treeUri, docId)
            sysWritten++
        }
        val manifestRecords = mutableListOf<SyncedAttachmentRecord>()
        if (allAttachments.isNotEmpty()) {
            val entriesById = allEntities.associateBy { it.id }
            val attachmentStorage = repository.attachmentStorage
            for (att in allAttachments) {
                val localFile = attachmentStorage.resolveFile(att)
                val parentEntry = entriesById[att.entryId]
                val (dirSegsAfterAnhaenge, safFileName) = FolderSyncCodec.computeAttachmentSafTarget(att, parentEntry)
                val computedSafRelPath = (dirSegsAfterAnhaenge + safFileName).joinToString("/")

                val trackedDocId = index.pushedAttachments[att.id]
                val existingTrackedEntry = trackedDocId?.let { scannedAttachments.filesByDocId[it] }
                if (existingTrackedEntry != null) {
                    manifestRecords.add(SyncedAttachmentRecord(att, existingTrackedEntry.first))
                    continue
                }
                if (!localFile.exists() || !localFile.isFile) continue
                yield()

                val parts = listOf(FolderSyncCodec.ATTACHMENTS_FOLDER_NAME) + dirSegsAfterAnhaenge
                var parentDocId = rootDocId
                var relAcc = ""
                for (seg in parts) {
                    relAcc = if (relAcc.isEmpty()) seg else "$relAcc/$seg"
                    parentDocId = ensureDir(resolver, treeUri, parentDocId, relAcc, seg, dirCache)
                }
                val existingFile = queryChildren(resolver, treeUri, parentDocId)
                    .firstOrNull { !it.isDir && it.name == safFileName }
                val docId = existingFile?.docId ?: createFile(
                    resolver,
                    treeUri = treeUri,
                    parentDocId = parentDocId,
                    mimeType = att.mimeType.ifBlank { "application/octet-stream" },
                    fileName = safFileName
                )
                val needsCopy = when {
                    existingFile == null -> true
                    existingFile.sizeBytes >= 0L && existingFile.sizeBytes != localFile.length() -> true
                    else -> {
                        val localHash = SyncUtils.sha256FileHex(localFile)
                        val remoteHash = sha256DocHex(resolver, treeUri, existingFile.docId)
                        remoteHash.isBlank() || remoteHash != localHash
                    }
                }
                if (needsCopy) {
                    copyFileToDoc(resolver, treeUri, docId, localFile)
                    sysWritten++
                }
                index.pushedAttachments[att.id] = docId
                manifestRecords.add(SyncedAttachmentRecord(att, computedSafRelPath))
            }
        }

        val mergedAttDeleted = LinkedHashMap<String, Long>()
        val cutoffMs = System.currentTimeMillis() - 90L * 24L * 60L * 60L * 1000L
        for ((id, ts) in remoteAttachmentTombstones) {
            if (id !in activeAttachmentIds && ts >= cutoffMs) mergedAttDeleted[id] = ts
        }
        for ((id, ts) in repository.getDeletedAttachmentsMapOnce()) {
            if (id !in activeAttachmentIds && ts >= cutoffMs) {
                mergedAttDeleted[id] = maxOf(mergedAttDeleted[id] ?: 0L, ts)
            }
        }
        val sysAttManifestFile = sysFilesByName[FolderSyncCodec.ATTACHMENTS_MANIFEST_FILE_NAME]
        if (sysAttManifestFile != null || manifestRecords.isNotEmpty() || mergedAttDeleted.isNotEmpty()) {
            val attManifestJson = FolderSyncCodec.encodeAttachmentsManifestJson(manifestRecords, mergedAttDeleted)
            val attManifestHash = FolderSyncCodec.sha256Hex(attManifestJson)
            if (attManifestHash != index.attachmentsHash || sysAttManifestFile == null) {
                val isNewAttManifest = sysAttManifestFile == null
                val attManifestDocId = sysAttManifestFile?.docId ?: createFile(
                    resolver = resolver,
                    treeUri = treeUri,
                    parentDocId = resolveSysDirId(),
                    mimeType = "application/json",
                    fileName = FolderSyncCodec.ATTACHMENTS_MANIFEST_FILE_NAME
                )
                val writtenMtime = writeDocTextIfChanged(
                    resolver = resolver,
                    treeUri = treeUri,
                    docId = attManifestDocId,
                    text = attManifestJson,
                    docExistedBefore = !isNewAttManifest
                )
                if (writtenMtime != null) {
                    val meta = queryDocMeta(resolver, DocumentsContract.buildDocumentUriUsingTree(treeUri, attManifestDocId))
                    index.attachmentsMtime = writtenMtime
                    index.attachmentsSize = meta.second
                    sysWritten++
                } else if (sysAttManifestFile != null) {
                    index.attachmentsMtime = sysAttManifestFile.lastModified
                    index.attachmentsSize = sysAttManifestFile.sizeBytes
                }
                index.attachmentsHash = attManifestHash
            }
        }
        return sysWritten
    }

    private fun isSyncthingTempName(name: String): Boolean {
        val low = name.lowercase(Locale.ROOT)
        return low.contains(".syncthing.") || (low.startsWith(".") && low.endsWith(".tmp"))
    }

    private fun isSyncableMarkdownName(name: String): Boolean {
        val low = name.lowercase(Locale.ROOT)
        return (low.endsWith(".md") || low.endsWith(".markdown") || low.endsWith(".txt")) &&
            !low.startsWith(".") &&
            !low.endsWith(".tmp")
    }

    private fun hasTreeAccess(treeUri: Uri): Boolean {
        val perms = context.contentResolver.persistedUriPermissions
        if (perms.any { it.uri == treeUri && it.isReadPermission && it.isWritePermission }) {
            return true
        }
        // Fallback check by querying root doc
        return runCatching {
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)
            context.contentResolver.query(rootUri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)
                ?.use { it.moveToFirst() } == true
        }.getOrDefault(false)
    }

    private fun resolveTreeDisplayName(treeUri: Uri): String {
        runCatching {
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)
            context.contentResolver.query(
                rootUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return treeUri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')?.ifBlank { null }
            ?: "Sanctuary-Ordner"
    }

    private fun queryChildren(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocId: String
    ): List<SafDocItem> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val out = ArrayList<SafDocItem>()
        runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { c ->
                val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val mtimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                while (c.moveToNext()) {
                    val docId = if (idIdx >= 0) c.getString(idIdx) else null
                    val name = if (nameIdx >= 0) c.getString(nameIdx) else null
                    val mime = if (mimeIdx >= 0) c.getString(mimeIdx) else ""
                    val mtime = if (mtimeIdx >= 0 && !c.isNull(mtimeIdx)) c.getLong(mtimeIdx) else 0L
                    val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else -1L
                    if (!docId.isNullOrBlank() && !name.isNullOrBlank()) {
                        out.add(
                            SafDocItem(
                                docId = docId,
                                name = name,
                                isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                                lastModified = mtime,
                                sizeBytes = size
                            )
                        )
                    }
                }
            }
        }
        return out
    }

    private fun ensureDir(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocId: String,
        relDirPath: String,
        dirName: String,
        dirCache: MutableMap<String, String>
    ): String {
        dirCache[relDirPath]?.let { return it }
        val existing = queryChildren(resolver, treeUri, parentDocId)
            .firstOrNull { it.isDir && it.name.equals(dirName, ignoreCase = true) }
        if (existing != null) {
            dirCache[relDirPath] = existing.docId
            return existing.docId
        }
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val createdUri = DocumentsContract.createDocument(
            resolver,
            parentUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            dirName
        ) ?: error("Unterordner „$dirName“ konnte nicht erstellt werden")
        val docId = DocumentsContract.getDocumentId(createdUri)
        dirCache[relDirPath] = docId
        return docId
    }

    private fun createFile(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocId: String,
        mimeType: String,
        fileName: String
    ): String {
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val createdUri = DocumentsContract.createDocument(resolver, parentUri, mimeType, fileName)
            ?: error("Datei „$fileName“ konnte nicht erstellt werden")
        return DocumentsContract.getDocumentId(createdUri)
    }

    private fun writeDocTextIfChanged(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String,
        text: String,
        docExistedBefore: Boolean
    ): Long? {
        if (docExistedBefore) {
            val existing = readDocText(resolver, treeUri, docId)
            if (existing == text) return null
        }
        return writeDocText(resolver, treeUri, docId, text)
    }

    private fun writeDocBytesIfChanged(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String,
        bytes: ByteArray,
        docExistedBefore: Boolean
    ): Long? {
        if (docExistedBefore) {
            val existing = readDocBytes(resolver, treeUri, docId)
            if (existing != null && existing.contentEquals(bytes)) return null
        }
        return writeDocBytes(resolver, treeUri, docId, bytes)
    }

    private fun sha256DocHex(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String
    ): String = runCatching {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        resolver.openInputStream(docUri)?.use { input ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } ?: ""
    }.getOrDefault("")

    private fun writeDocText(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String,
        text: String
    ): Long = writeDocBytes(resolver, treeUri, docId, text.toByteArray(Charsets.UTF_8))

    private fun writeDocBytes(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String,
        bytes: ByteArray
    ): Long {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        val stream = runCatching { resolver.openOutputStream(docUri, "wt") }.getOrNull()
            ?: resolver.openOutputStream(docUri, "w")
            ?: error("Konnte Datei im Zielordner nicht zum Schreiben öffnen")
        stream.use { out ->
            out.write(bytes)
            out.flush()
        }
        return queryDocMtime(resolver, docUri)
    }

    private fun copyFileToDoc(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String,
        sourceFile: File
    ): Long {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        val stream = runCatching { resolver.openOutputStream(docUri, "wt") }.getOrNull()
            ?: resolver.openOutputStream(docUri, "w")
            ?: error("Konnte Datei im Zielordner nicht zum Schreiben öffnen")
        stream.use { out ->
            sourceFile.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                }
            }
            out.flush()
        }
        return queryDocMtime(resolver, docUri)
    }

    private fun copyDocToFileAtomic(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String,
        destFile: File
    ): Boolean {
        destFile.parentFile?.mkdirs()
        val tmpFile = File(destFile.parentFile, ".${destFile.name}.sync.tmp")
        val copied = copyDocToFile(resolver, treeUri, docId, tmpFile)
        if (copied <= 0L || !tmpFile.exists() || tmpFile.length() <= 0L) {
            runCatching { tmpFile.delete() }
            return false
        }
        if (destFile.exists()) {
            runCatching { destFile.delete() }
        }
        if (tmpFile.renameTo(destFile)) return true
        return runCatching {
            tmpFile.copyTo(destFile, overwrite = true)
            tmpFile.delete()
            destFile.exists() && destFile.length() > 0L
        }.getOrDefault(false)
    }

    private fun scanAttachmentsTree(
        resolver: ContentResolver,
        treeUri: Uri,
        attachmentsRootDocId: String,
        dirCache: MutableMap<String, String>,
        watchedDirIds: MutableSet<String>
    ): ScannedAttachmentsTree {
        val filesByRelPath = LinkedHashMap<String, SafDocItem>()
        val filesByRelPathLower = LinkedHashMap<String, Pair<String, SafDocItem>>()
        val filesByDocId = HashMap<String, Pair<String, SafDocItem>>()
        var hasTemp = false

        fun walk(dirDocId: String, relPrefix: String, depth: Int) {
            if (depth > 4) return
            watchedDirIds.add(dirDocId)
            val cacheKey = if (relPrefix.isEmpty()) {
                FolderSyncCodec.ATTACHMENTS_FOLDER_NAME
            } else {
                "${FolderSyncCodec.ATTACHMENTS_FOLDER_NAME}/$relPrefix"
            }
            dirCache[cacheKey] = dirDocId
            val children = queryChildren(resolver, treeUri, dirDocId)
            for (child in children) {
                if (!child.isDir && isSyncthingTempName(child.name)) {
                    hasTemp = true
                    continue
                }
                if (child.name.startsWith(".")) continue
                val childRel = if (relPrefix.isEmpty()) child.name else "$relPrefix/${child.name}"
                if (child.isDir) {
                    walk(child.docId, childRel, depth + 1)
                } else {
                    filesByRelPath[childRel] = child
                    filesByRelPathLower[childRel.lowercase(Locale.ROOT)] = childRel to child
                    filesByDocId[child.docId] = childRel to child
                }
            }
        }

        walk(attachmentsRootDocId, "", 0)
        return ScannedAttachmentsTree(
            filesByRelPath = filesByRelPath,
            filesByRelPathLower = filesByRelPathLower,
            filesByDocId = filesByDocId,
            hasTempFiles = hasTemp
        )
    }

    private fun resolveSafAttachmentDoc(
        scanned: ScannedAttachmentsTree,
        preferredSafRelPath: String,
        attachmentId: String,
        entryId: String,
        fileName: String
    ): SafDocItem? {
        if (preferredSafRelPath.isNotBlank()) {
            scanned.filesByRelPath[preferredSafRelPath]?.let { return it }
            scanned.filesByRelPathLower[preferredSafRelPath.lowercase(Locale.ROOT)]?.second?.let { return it }
        }
        val attSuffix = attachmentId.takeLast(6)
        val entrySuffix = entryId.takeLast(6)
        val cleanNameLower = AttachmentStorageManager.sanitizeFileName(fileName).lowercase(Locale.ROOT)
        // Fallback 1: exact attachment-ID prefix + entry-ID suffix in path
        for ((relPath, doc) in scanned.filesByRelPath) {
            val nameLower = doc.name.lowercase(Locale.ROOT)
            if (attSuffix.length >= 4 &&
                nameLower.startsWith("${attSuffix.lowercase(Locale.ROOT)}_") &&
                relPath.contains("_$entrySuffix/", ignoreCase = true)
            ) {
                return doc
            }
        }
        // Fallback 2: exact attachment-ID prefix anywhere in Anhaenge/
        if (attSuffix.length >= 4) {
            for ((_, doc) in scanned.filesByRelPath) {
                if (doc.name.startsWith("${attSuffix}_", ignoreCase = true)) {
                    return doc
                }
            }
        }
        // Fallback 3: matching entry folder suffix + filename
        for ((relPath, doc) in scanned.filesByRelPath) {
            if (relPath.contains("_$entrySuffix/", ignoreCase = true) &&
                (doc.name.lowercase(Locale.ROOT) == cleanNameLower ||
                    doc.name.lowercase(Locale.ROOT).endsWith("_$cleanNameLower"))
            ) {
                return doc
            }
        }
        return null
    }

    private data class ParsedSafAttachmentPath(
        val domainHint: DomainType?,
        val entryFolderName: String,
        val entryIdSuffix: String,
        val attIdPrefix: String,
        val cleanFileName: String
    )

    private fun parseSafAttachmentPath(safRelPath: String, fileName: String): ParsedSafAttachmentPath {
        val segs = safRelPath.split('/')
        val domainHint = segs.firstOrNull()?.let { FolderSyncCodec.domainFromFolderName(it) }
        val entryFolder = if (segs.size >= 2) segs[segs.lastIndex - 1] else ""
        val lastUnderscore = entryFolder.lastIndexOf('_')
        val entrySuffix = if (lastUnderscore > 0 && entryFolder.length - lastUnderscore - 1 in 4..10) {
            entryFolder.substring(lastUnderscore + 1)
        } else ""
        val prefixMatch = Regex("""^([A-Za-z0-9_-]{6,8})_(.+)$""").matchEntire(fileName)
        val attPrefix = prefixMatch?.groupValues?.getOrNull(1).orEmpty()
        val cleanFileName = prefixMatch?.groupValues?.getOrNull(2)?.takeIf { it.isNotBlank() } ?: fileName
        return ParsedSafAttachmentPath(
            domainHint = domainHint,
            entryFolderName = entryFolder,
            entryIdSuffix = entrySuffix,
            attIdPrefix = attPrefix,
            cleanFileName = cleanFileName
        )
    }

    private fun matchEntryForSafAttachment(
        parsed: ParsedSafAttachmentPath,
        allEntries: List<com.example.data.EntryEntity>,
        entriesByDomain: Map<DomainType, List<com.example.data.EntryEntity>>
    ): com.example.data.EntryEntity? {
        val candidatesPool = parsed.domainHint?.let { entriesByDomain[it] }.takeUnless { it.isNullOrEmpty() }
            ?: allEntries
        if (parsed.entryIdSuffix.isNotBlank()) {
            val suffixMatches = candidatesPool.filter {
                it.id.endsWith(parsed.entryIdSuffix, ignoreCase = true)
            }
            if (suffixMatches.size == 1) return suffixMatches.first()
            if (suffixMatches.size > 1) {
                val folderBase = parsed.entryFolderName.substringBeforeLast('_')
                suffixMatches.firstOrNull {
                    FolderSyncCodec.sanitizeSegment(it.title, "Eintrag").equals(folderBase, ignoreCase = true)
                }?.let { return it }
                return suffixMatches.first()
            }
            // Retry across all domains if entry moved domain
            val globalSuffix = allEntries.filter { it.id.endsWith(parsed.entryIdSuffix, ignoreCase = true) }
            if (globalSuffix.isNotEmpty()) return globalSuffix.first()
        }
        if (parsed.entryFolderName.isNotBlank()) {
            val folderBase = parsed.entryFolderName.substringBeforeLast('_')
            candidatesPool.firstOrNull {
                val safeTitle = FolderSyncCodec.sanitizeSegment(it.title, "Eintrag")
                safeTitle.equals(parsed.entryFolderName, ignoreCase = true) ||
                    safeTitle.equals(folderBase, ignoreCase = true)
            }?.let { return it }
        }
        return null
    }

    private fun copyDocToFile(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String,
        destFile: File
    ): Long = runCatching {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        resolver.openInputStream(docUri)?.use { input ->
            destFile.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    total += n
                }
                out.flush()
                total
            }
        } ?: 0L
    }.getOrDefault(0L)

    private fun queryDocMtime(resolver: ContentResolver, docUri: Uri): Long =
        queryDocMeta(resolver, docUri).first

    private fun queryDocMeta(resolver: ContentResolver, docUri: Uri): Pair<Long, Long> {
        var mtime = 0L
        var size = -1L
        runCatching {
            resolver.query(
                docUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    DocumentsContract.Document.COLUMN_SIZE
                ),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    if (!c.isNull(0)) {
                        val m = c.getLong(0)
                        if (m > 0L) mtime = m
                    }
                    if (c.columnCount > 1 && !c.isNull(1)) {
                        size = c.getLong(1)
                    }
                }
            }
        }
        return (if (mtime > 0L) mtime else System.currentTimeMillis()) to size
    }

    private fun readDocText(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String
    ): String? = runCatching {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        resolver.openInputStream(docUri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        }
    }.getOrNull()

    private fun readDocBytes(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String
    ): ByteArray? = runCatching {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        resolver.openInputStream(docUri)?.use { input ->
            input.readBytes()
        }
    }.getOrNull()

    private fun deleteDocIfExists(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String
    ) {
        if (docId.isBlank()) return
        runCatching {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            DocumentsContract.deleteDocument(resolver, docUri)
        }
    }

    private fun loadIndex(treeUri: String): FolderSyncIndex {
        cachedIndex?.takeIf { it.treeUri == treeUri }?.let { return it }
        if (!indexFile.exists()) {
            return FolderSyncIndex(treeUri = treeUri).also { cachedIndex = it }
        }
        return runCatching {
            val rawText = indexFile.readText(Charsets.UTF_8)
            val root = JSONObject(rawText)
            if (root.optString("treeUri", "") != treeUri) {
                return FolderSyncIndex(treeUri = treeUri).also { cachedIndex = it }
            }
            lastSavedSerializedIndex = rawText
            val metaHash = root.optString("metaHash", "")
            val metaMtime = root.optLong("metaMtime", 0L)
            val metaSize = root.optLong("metaSize", -1L)
            val settingsHash = root.optString("settingsHash", "")
            val settingsMtime = root.optLong("settingsMtime", 0L)
            val settingsSize = root.optLong("settingsSize", -1L)
            val aiHash = root.optString("aiHash", "")
            val aiMtime = root.optLong("aiMtime", 0L)
            val aiSize = root.optLong("aiSize", -1L)
            val bibleHash = root.optString("bibleHash", "")
            val bibleMtime = root.optLong("bibleMtime", 0L)
            val bibleSize = root.optLong("bibleSize", -1L)
            val attachmentsHash = root.optString("attachmentsHash", "")
            val attachmentsMtime = root.optLong("attachmentsMtime", 0L)
            val attachmentsSize = root.optLong("attachmentsSize", -1L)
            val pushedFonts = LinkedHashMap<String, Long>()
            val fontsObj = root.optJSONObject("pushedFonts")
            if (fontsObj != null) {
                val fKeys = fontsObj.keys()
                while (fKeys.hasNext()) {
                    val k = fKeys.next()
                    val v = fontsObj.optLong(k, -1L)
                    if (k.isNotBlank() && v >= 0L) pushedFonts[k] = v
                }
            }
            val pushedAtts = LinkedHashMap<String, String>()
            val attsObj = root.optJSONObject("pushedAttachments")
            if (attsObj != null) {
                val aKeys = attsObj.keys()
                while (aKeys.hasNext()) {
                    val k = aKeys.next()
                    val v = attsObj.optString(k, "")
                    if (k.isNotBlank() && v.isNotBlank()) pushedAtts[k] = v
                }
            }
            val map = LinkedHashMap<String, TrackedFolderEntry>()
            val arr = root.optJSONArray("entries") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val eid = o.optString("entryId", "")
                val rel = o.optString("relativePath", "")
                val docId = o.optString("docId", "")
                if (eid.isNotBlank() && rel.isNotBlank() && docId.isNotBlank()) {
                    map[eid] = TrackedFolderEntry(
                        entryId = eid,
                        relativePath = rel,
                        docId = docId,
                        updatedStamp = o.optString("updatedStamp", ""),
                        contentHash = o.optString("contentHash", ""),
                        lastKnownMtime = o.optLong("lastKnownMtime", 0L),
                        lastKnownSize = o.optLong("lastKnownSize", -1L)
                    )
                }
            }
            val aiTeachersMap = LinkedHashMap<String, TrackedAiTeacherFile>()
            val teachersArr = root.optJSONArray("aiTeachers") ?: JSONArray()
            for (i in 0 until teachersArr.length()) {
                val o = teachersArr.optJSONObject(i) ?: continue
                val tid = o.optString("teacherId", "")
                val fname = o.optString("fileName", "")
                val docId = o.optString("docId", "")
                if (tid.isNotBlank() && fname.isNotBlank() && docId.isNotBlank()) {
                    aiTeachersMap[tid] = TrackedAiTeacherFile(
                        teacherId = tid,
                        fileName = fname,
                        docId = docId,
                        contentHash = o.optString("contentHash", ""),
                        lastKnownMtime = o.optLong("lastKnownMtime", 0L),
                        lastKnownSize = o.optLong("lastKnownSize", -1L)
                    )
                }
            }
            val bibleFilesMap = LinkedHashMap<String, TrackedBibleFile>()
            val bibleFilesArr = root.optJSONArray("bibleFiles") ?: JSONArray()
            for (i in 0 until bibleFilesArr.length()) {
                val o = bibleFilesArr.optJSONObject(i) ?: continue
                val fname = o.optString("fileName", "")
                val docId = o.optString("docId", "")
                if (fname.isNotBlank() && docId.isNotBlank()) {
                    bibleFilesMap[fname.lowercase(Locale.ROOT)] = TrackedBibleFile(
                        fileName = fname,
                        docId = docId,
                        lastKnownMtime = o.optLong("lastKnownMtime", 0L),
                        lastKnownSize = o.optLong("lastKnownSize", -1L)
                    )
                }
            }
            val commentaryFilesMap = LinkedHashMap<String, TrackedBibleFile>()
            val commentaryFilesArr = root.optJSONArray("commentaryFiles") ?: JSONArray()
            for (i in 0 until commentaryFilesArr.length()) {
                val o = commentaryFilesArr.optJSONObject(i) ?: continue
                val fname = o.optString("fileName", "")
                val docId = o.optString("docId", "")
                if (fname.isNotBlank() && docId.isNotBlank()) {
                    commentaryFilesMap[fname.lowercase(Locale.ROOT)] = TrackedBibleFile(
                        fileName = fname,
                        docId = docId,
                        lastKnownMtime = o.optLong("lastKnownMtime", 0L),
                        lastKnownSize = o.optLong("lastKnownSize", -1L)
                    )
                }
            }
            val dictionaryFilesMap = LinkedHashMap<String, TrackedBibleFile>()
            val dictionaryFilesArr = root.optJSONArray("dictionaryFiles") ?: JSONArray()
            for (i in 0 until dictionaryFilesArr.length()) {
                val o = dictionaryFilesArr.optJSONObject(i) ?: continue
                val fname = o.optString("fileName", "")
                val docId = o.optString("docId", "")
                if (fname.isNotBlank() && docId.isNotBlank()) {
                    dictionaryFilesMap[fname.lowercase(Locale.ROOT)] = TrackedBibleFile(
                        fileName = fname,
                        docId = docId,
                        lastKnownMtime = o.optLong("lastKnownMtime", 0L),
                        lastKnownSize = o.optLong("lastKnownSize", -1L)
                    )
                }
            }
            FolderSyncIndex(
                treeUri = treeUri,
                metaHash = metaHash,
                metaMtime = metaMtime,
                metaSize = metaSize,
                settingsHash = settingsHash,
                settingsMtime = settingsMtime,
                settingsSize = settingsSize,
                aiHash = aiHash,
                aiMtime = aiMtime,
                aiSize = aiSize,
                bibleHash = bibleHash,
                bibleMtime = bibleMtime,
                bibleSize = bibleSize,
                attachmentsHash = attachmentsHash,
                attachmentsMtime = attachmentsMtime,
                attachmentsSize = attachmentsSize,
                pushedFonts = pushedFonts,
                pushedAttachments = pushedAtts,
                entries = map,
                aiTeachers = aiTeachersMap,
                bibleFiles = bibleFilesMap,
                commentaryFiles = commentaryFilesMap,
                dictionaryFiles = dictionaryFilesMap
            ).also { cachedIndex = it }
        }.getOrElse { FolderSyncIndex(treeUri = treeUri) }
    }

    private fun saveIndex(index: FolderSyncIndex) {
        cachedIndex = index
        runCatching {
            val arr = JSONArray()
            index.entries.values.forEach { t ->
                arr.put(JSONObject().apply {
                    put("entryId", t.entryId)
                    put("relativePath", t.relativePath)
                    put("docId", t.docId)
                    put("updatedStamp", t.updatedStamp)
                    put("contentHash", t.contentHash)
                    put("lastKnownMtime", t.lastKnownMtime)
                    put("lastKnownSize", t.lastKnownSize)
                })
            }
            val teachersArr = JSONArray()
            index.aiTeachers.values.forEach { t ->
                teachersArr.put(JSONObject().apply {
                    put("teacherId", t.teacherId)
                    put("fileName", t.fileName)
                    put("docId", t.docId)
                    put("contentHash", t.contentHash)
                    put("lastKnownMtime", t.lastKnownMtime)
                    put("lastKnownSize", t.lastKnownSize)
                })
            }
            val bibleFilesArr = JSONArray()
            index.bibleFiles.values.forEach { b ->
                bibleFilesArr.put(JSONObject().apply {
                    put("fileName", b.fileName)
                    put("docId", b.docId)
                    put("lastKnownMtime", b.lastKnownMtime)
                    put("lastKnownSize", b.lastKnownSize)
                })
            }
            val commentaryFilesArr = JSONArray()
            index.commentaryFiles.values.forEach { b ->
                commentaryFilesArr.put(JSONObject().apply {
                    put("fileName", b.fileName)
                    put("docId", b.docId)
                    put("lastKnownMtime", b.lastKnownMtime)
                    put("lastKnownSize", b.lastKnownSize)
                })
            }
            val dictionaryFilesArr = JSONArray()
            index.dictionaryFiles.values.forEach { b ->
                dictionaryFilesArr.put(JSONObject().apply {
                    put("fileName", b.fileName)
                    put("docId", b.docId)
                    put("lastKnownMtime", b.lastKnownMtime)
                    put("lastKnownSize", b.lastKnownSize)
                })
            }
            val fontsObj = JSONObject()
            index.pushedFonts.forEach { (k, v) -> fontsObj.put(k, v) }
            val attsObj = JSONObject()
            index.pushedAttachments.forEach { (k, v) -> attsObj.put(k, v) }
            val root = JSONObject().apply {
                put("treeUri", index.treeUri)
                put("metaHash", index.metaHash)
                put("metaMtime", index.metaMtime)
                put("metaSize", index.metaSize)
                put("settingsHash", index.settingsHash)
                put("settingsMtime", index.settingsMtime)
                put("settingsSize", index.settingsSize)
                put("aiHash", index.aiHash)
                put("aiMtime", index.aiMtime)
                put("aiSize", index.aiSize)
                put("bibleHash", index.bibleHash)
                put("bibleMtime", index.bibleMtime)
                put("bibleSize", index.bibleSize)
                put("attachmentsHash", index.attachmentsHash)
                put("attachmentsMtime", index.attachmentsMtime)
                put("attachmentsSize", index.attachmentsSize)
                put("pushedFonts", fontsObj)
                put("pushedAttachments", attsObj)
                put("entries", arr)
                put("aiTeachers", teachersArr)
                put("bibleFiles", bibleFilesArr)
                put("commentaryFiles", commentaryFilesArr)
                put("dictionaryFiles", dictionaryFilesArr)
            }
            val serialized = root.toString()
            if (serialized == lastSavedSerializedIndex && indexFile.exists()) return@runCatching
            val tmp = File(context.filesDir, "folder_sync_index.json.tmp")
            tmp.writeText(serialized, Charsets.UTF_8)
            if (!tmp.renameTo(indexFile)) {
                tmp.copyTo(indexFile, overwrite = true)
                tmp.delete()
            }
            lastSavedSerializedIndex = serialized
        }
    }
}
