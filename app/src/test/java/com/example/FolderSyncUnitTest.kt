package com.example

import com.example.data.BibleRef
import com.example.data.CollectionItem
import com.example.data.DomainType
import com.example.data.EntryStatus
import com.example.data.EntryTitleDefaults
import com.example.data.JournalEntry
import com.example.data.NoteScopeType
import com.example.sync.FolderSyncCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderSyncUnitTest {

    @Test
    fun domainFolderMappingRoundTripsAllSevenDomains() {
        DomainType.entries.forEach { domain ->
            val folder = FolderSyncCodec.domainFolderName(domain)
            assertTrue(folder.isNotBlank())
            assertEquals(domain, FolderSyncCodec.domainFromFolderName(folder))
        }
        assertEquals(DomainType.BIBELNOTIZ, FolderSyncCodec.domainFromFolderName("bibelnotizen"))
        assertEquals(DomainType.TRAUM, FolderSyncCodec.domainFromFolderName("Traeume"))
        assertEquals(DomainType.EINDRUCK, FolderSyncCodec.domainFromFolderName("Eindrücke"))
        assertEquals(DomainType.EINDRUCK, FolderSyncCodec.domainFromFolderName("Eindruck"))
        assertEquals(DomainType.EBOOK, FolderSyncCodec.domainFromFolderName("Bücher"))
        assertNull(FolderSyncCodec.domainFromFolderName("_System"))
    }

    @Test
    fun entryTitleDefaultsAndDateFieldVisibilityMatchSpec() {
        val iso = "2026-12-12"
        val compact = "20261212-2115"

        assertEquals("Traum 2026-12-12", EntryTitleDefaults.defaultTitleFor(DomainType.TRAUM, iso, compact))
        assertEquals("Gesicht 2026-12-12", EntryTitleDefaults.defaultTitleFor(DomainType.GESICHT, iso, compact))
        assertEquals("Eindruck 20261212-2115", EntryTitleDefaults.defaultTitleFor(DomainType.EINDRUCK, iso, compact))
        assertEquals("", EntryTitleDefaults.defaultTitleFor(DomainType.BIBELNOTIZ, iso, compact))

        assertTrue(EntryTitleDefaults.hidesDateField(DomainType.TRAUM))
        assertTrue(EntryTitleDefaults.hidesDateField(DomainType.GESICHT))
        assertTrue(EntryTitleDefaults.hidesDateField(DomainType.EINDRUCK))
        assertFalse(EntryTitleDefaults.hidesDateField(DomainType.BIBELNOTIZ))
        assertFalse(EntryTitleDefaults.hidesDateField(DomainType.PREDIGT))
        assertFalse(EntryTitleDefaults.hidesDateField(DomainType.JOURNAL))

        // Smart switching preserves custom title and updates auto-generated title
        val switchedToImpression = EntryTitleDefaults.titleWhenSwitchingDomain(
            currentTitle = "Traum 2026-12-12",
            targetDomain = DomainType.EINDRUCK,
            dateIso = iso,
            compactTimestamp = compact
        )
        assertEquals("Eindruck 20261212-2115", switchedToImpression)

        val customPreserved = EntryTitleDefaults.titleWhenSwitchingDomain(
            currentTitle = "Mein eigener Titel",
            targetDomain = DomainType.GESICHT,
            dateIso = iso,
            compactTimestamp = compact
        )
        assertEquals("Mein eigener Titel", customPreserved)

        // Gesichte & Eindrücke have no extra status pills
        assertTrue(EntryStatus.forDomain(DomainType.TRAUM).isEmpty())
        assertTrue(EntryStatus.forDomain(DomainType.GESICHT).isEmpty())
        assertTrue(EntryStatus.forDomain(DomainType.EINDRUCK).isEmpty())
        assertFalse(EntryStatus.forDomain(DomainType.PREDIGT).isEmpty())
    }

    @Test
    fun computeRelativePathIncludesJournalSubfolderAndDeduplicatesTitles() {
        val collections = mapOf(
            "col_gedichte" to CollectionItem(
                id = "col_gedichte",
                name = "Gedichte & Gebete",
                kind = "journal"
            )
        )
        val e1 = JournalEntry(
            id = "e-111111",
            domain = DomainType.JOURNAL,
            title = "Morgenlied",
            collectionId = "col_gedichte"
        )
        val e2 = JournalEntry(
            id = "e-222222",
            domain = DomainType.JOURNAL,
            title = "Morgenlied",
            collectionId = "col_gedichte"
        )
        val e3 = JournalEntry(
            id = "e-333333",
            domain = DomainType.PREDIGT,
            title = "Gnade: Überfluß / Kap. 1?"
        )

        val used = mutableSetOf<String>()
        val path1 = FolderSyncCodec.computeRelativePath(e1, collections, used)
        val path2 = FolderSyncCodec.computeRelativePath(e2, collections, used)
        val path3 = FolderSyncCodec.computeRelativePath(e3, collections, used)

        assertEquals("Journal/Gedichte & Gebete/Morgenlied.md", path1)
        assertEquals("Journal/Gedichte & Gebete/Morgenlied (222222).md", path2)
        assertEquals("Predigten/Gnade Überfluß Kap. 1.md", path3)
    }

    @Test
    fun encodeAndDecodeEntryMarkdownRoundTripsMetadataAndContent() {
        val collections = listOf(
            CollectionItem(id = "col_praise", name = "Psalmen-Studium", kind = "journal")
        )
        val original = JournalEntry(
            id = "note-abc123",
            domain = DomainType.BIBELNOTIZ,
            status = EntryStatus.defaultForDomain(DomainType.BIBELNOTIZ),
            pinned = true,
            date = "2026-04-18",
            title = "Der gute Hirte: Psalm 23",
            primaryText = "Ps 23,1-3",
            noteType = NoteScopeType.VERSE,
            bibleRef = BibleRef(book = "Psalmen", chapter = 23, verseStart = 1, verseEnd = 3),
            content = "## Beobachtungen\nDer Herr ist mein Hirte.\n\n- Ruhe\n- Führung",
            created = "2026-04-18T08:00:00Z",
            updated = "2026-04-18T09:15:00Z"
        )

        val markdown = FolderSyncCodec.encodeEntryMarkdown(
            entry = original,
            collectionsById = collections.associateBy { it.id }
        )
        assertTrue(markdown.startsWith("---\n"))
        assertTrue(markdown.contains("""sanctuary_id: "note-abc123""""))
        assertTrue(markdown.contains("pinned: true"))

        val decoded = FolderSyncCodec.decodeMarkdownFile(
            rawText = markdown,
            fileName = "Der gute Hirte Psalm 23.md",
            folderDomain = DomainType.BIBELNOTIZ,
            subJournalName = null,
            existingEntry = null,
            existingCollections = collections,
            fallbackTimestamp = "2026-04-18T10:00:00Z"
        )

        assertTrue(decoded.hadFrontmatterId)
        assertEquals(original.id, decoded.entry.id)
        assertEquals(original.domain, decoded.entry.domain)
        assertEquals(original.title, decoded.entry.title)
        assertEquals(original.date, decoded.entry.date)
        assertEquals(original.pinned, decoded.entry.pinned)
        assertEquals(original.bibleRef?.label, decoded.entry.bibleRef?.label)
        assertEquals("Ps 23,1–3", decoded.entry.bibleRef?.label)
        assertEquals(original.content, decoded.entry.content)
        assertNull(decoded.inferredSubJournalName)
    }

    @Test
    fun plainMarkdownDroppedIntoJournalSubfolderInfersTitleAndSubJournal() {
        val rawPlainMd = "# Abendgebet im Herbst\n\nDanke für diesen ruhigen Tag."
        val decoded = FolderSyncCodec.decodeMarkdownFile(
            rawText = rawPlainMd,
            fileName = "abendgebet.md",
            folderDomain = DomainType.JOURNAL,
            subJournalName = "Gebete",
            existingEntry = null,
            existingCollections = emptyList(),
            fallbackTimestamp = "2026-05-01T20:30:00Z"
        )

        assertFalse(decoded.hadFrontmatterId)
        assertEquals(DomainType.JOURNAL, decoded.entry.domain)
        assertEquals("Abendgebet im Herbst", decoded.entry.title)
        assertEquals("Danke für diesen ruhigen Tag.", decoded.entry.content)
        assertEquals("2026-05-01", decoded.entry.date)
        assertEquals("Gebete", decoded.inferredSubJournalName)
        assertNull(decoded.entry.collectionId)
    }

    @Test
    fun plainMarkdownMatchesExistingSubJournalByName() {
        val existingCollections = listOf(
            CollectionItem(id = "col_geb", name = "Gebete", kind = "journal")
        )
        val decoded = FolderSyncCodec.decodeMarkdownFile(
            rawText = "Freitext ohne H1 Überschrift",
            fileName = "Stille Zeit (a1b2c3).md",
            folderDomain = DomainType.JOURNAL,
            subJournalName = "Gebete",
            existingEntry = null,
            existingCollections = existingCollections,
            fallbackTimestamp = "2026-05-02T07:00:00Z"
        )

        assertEquals("Stille Zeit", decoded.entry.title)
        assertEquals("col_geb", decoded.entry.collectionId)
        assertNull(decoded.inferredSubJournalName)
        assertNotNull(decoded.entry.id)
    }

    @Test
    fun sha256HexIsDeterministicAndDistinct() {
        val a1 = FolderSyncCodec.sha256Hex("Psalm 23")
        val a2 = FolderSyncCodec.sha256Hex("Psalm 23")
        val b = FolderSyncCodec.sha256Hex("Psalm 24")
        assertEquals(64, a1.length)
        assertEquals(a1, a2)
        assertFalse(a1 == b)
    }

    @Test
    fun ebookSubfolderAndFrontmatterTimestampRoundTripPreservesIdentity() {
        val ebookFolder = CollectionItem(id = "col_theo", name = "Theologie", kind = "ebook")
        val ebook = JournalEntry(
            id = "ebook-xyz",
            domain = DomainType.EBOOK,
            title = "Die Nachfolge",
            subtitle = "Dietrich Bonhoeffer",
            collectionId = ebookFolder.id,
            content = "# Kapitel 1\n\nTeure Gnade.",
            created = "2026-12-01T10:00:00Z",
            updated = "2026-12-15T18:30:00Z"
        )
        val used = mutableSetOf<String>()
        val relPath = FolderSyncCodec.computeRelativePath(ebook, mapOf(ebookFolder.id to ebookFolder), used)
        assertEquals("E-Books/Theologie/Die Nachfolge.md", relPath)

        val encoded = FolderSyncCodec.encodeEntryMarkdown(ebook, mapOf(ebookFolder.id to ebookFolder))
        val decoded = FolderSyncCodec.decodeMarkdownFile(
            rawText = encoded,
            fileName = "Die Nachfolge.md",
            folderDomain = DomainType.EBOOK,
            subJournalName = "Theologie",
            existingEntry = null,
            existingCollections = listOf(ebookFolder),
            fallbackTimestamp = "2026-12-15T19:00:00Z"
        )

        assertTrue(decoded.hadFrontmatterId)
        assertTrue(decoded.hadFrontmatterUpdated)
        assertEquals("2026-12-15T18:30:00Z", decoded.entry.updated)
        assertEquals("Dietrich Bonhoeffer", decoded.entry.subtitle)
        assertEquals(ebookFolder.id, decoded.entry.collectionId)
        assertNull(decoded.inferredCollectionName)
        assertEquals(encoded, FolderSyncCodec.encodeEntryMarkdown(decoded.entry, mapOf(ebookFolder.id to ebookFolder)))

        // Dropping an external .md file into a new E-Books/<Folder>/ infers the folder name
        val externalEbook = FolderSyncCodec.decodeMarkdownFile(
            rawText = "# Neues Buch\n\nInhalt",
            fileName = "Neues Buch.md",
            folderDomain = DomainType.EBOOK,
            subJournalName = "Dogmatik",
            existingEntry = null,
            existingCollections = emptyList(),
            fallbackTimestamp = "2026-12-15T19:00:00Z"
        )
        assertFalse(externalEbook.hadFrontmatterUpdated)
        assertEquals("Dogmatik", externalEbook.inferredCollectionName)
        assertNull(externalEbook.inferredSubJournalName)
    }
}
