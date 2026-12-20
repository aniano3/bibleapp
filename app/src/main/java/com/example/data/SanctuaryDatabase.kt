package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val color: String,
    val description: String
)

@Entity(tableName = "people")
data class PersonEntity(
    @PrimaryKey val id: String,
    val name: String,
    val groupName: String,
    val aliasesJson: String,
    val notes: String
)

@Entity(
    tableName = "entries",
    indices = [
        Index(value = ["domain"]),
        Index(value = ["collectionId"]),
        Index(value = ["date", "updated"])
    ]
)
data class EntryEntity(
    @PrimaryKey val id: String,
    val domain: String,
    val status: String,
    val pinned: Boolean,
    val date: String,
    val timeOfDay: String,
    val title: String,
    val subtitle: String,
    val essence: String,
    val primaryText: String,
    val targetMinutes: Int,
    val collectionId: String?,
    val noteType: String,
    val bibleRefJson: String?,
    val symbolsJson: String,
    val tagsJson: String,
    val eventsJson: String,
    val content: String,
    val created: String,
    val updated: String
)

@Entity(tableName = "bible_passages")
data class BiblePassageEntity(
    @PrimaryKey val passageKey: String,
    val translation: String,
    val versesJson: String
)

@Entity(tableName = "reading_states")
data class ReadingStateEntity(
    @PrimaryKey val entryId: String,
    val lastReadAt: Long,
    val progress: Float,
    val chapterIndex: Int,
    val lastChapterTitle: String,
    val bookmarksJson: String,
    val highlightsJson: String
)

@Entity(tableName = "deleted_items", primaryKeys = ["itemType", "itemId"])
data class DeletedItemEntity(
    val itemType: String,
    val itemId: String,
    val deletedAt: Long
)

@Entity(tableName = "ai_chat_sessions")
data class AiChatSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val presetId: String,
    val systemPrompt: String,
    val model: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean
)

@Entity(
    tableName = "ai_chat_messages",
    indices = [
        Index(value = ["sessionId", "createdAt"])
    ]
)
data class AiChatMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String,
    val content: String,
    val reasoning: String,
    val createdAt: Long,
    val savedEntryId: String?
)

@Entity(tableName = "entry_bible_refs")
data class EntryBibleRefIndexEntity(
    @PrimaryKey val entryId: String,
    val updatedStamp: String,
    val contentLength: Int,
    val refsJson: String,
    val chapterCount: Int = 1,
    val previewText: String = ""
)

@Fts4
@Entity(tableName = "entry_fts")
data class EntryFtsEntity(
    val entryId: String,
    val title: String,
    val body: String
)

@Entity(
    tableName = "entry_attachments",
    indices = [
        Index(value = ["entryId"]),
        Index(value = ["mediaKind"])
    ]
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val entryId: String,
    val fileName: String,
    val mimeType: String,
    val mediaKind: String,
    val relativePath: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val createdAt: Long
)

@Entity(tableName = "prayers")
data class PrayerEntity(
    @PrimaryKey val id: String,
    val title: String,
    val reason: String,
    val status: String,
    val outcome: String,
    val answerNote: String,
    val bibleRefText: String,
    val pinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class EntryListRow(
    val id: String,
    val domain: String,
    val status: String,
    val pinned: Boolean,
    val date: String,
    val timeOfDay: String,
    val title: String,
    val subtitle: String,
    val essence: String,
    val primaryText: String,
    val targetMinutes: Int,
    val collectionId: String?,
    val noteType: String,
    val bibleRefJson: String?,
    val symbolsJson: String,
    val tagsJson: String,
    val eventsJson: String,
    val content: String,
    val rawContentLength: Int,
    val created: String,
    val updated: String
) {
    fun toEntryEntity(): EntryEntity = EntryEntity(
        id = id,
        domain = domain,
        status = status,
        pinned = pinned,
        date = date,
        timeOfDay = timeOfDay,
        title = title,
        subtitle = subtitle,
        essence = essence,
        primaryText = primaryText,
        targetMinutes = targetMinutes,
        collectionId = collectionId,
        noteType = noteType,
        bibleRefJson = bibleRefJson,
        symbolsJson = symbolsJson,
        tagsJson = tagsJson,
        eventsJson = eventsJson,
        content = content,
        created = created,
        updated = updated
    )
}

data class EntryTimestampRow(
    val id: String,
    val updated: String
)

data class EntryDedupeRow(
    val title: String,
    val contentLength: Int,
    val contentHead: String
)

data class OversizedEntryRow(
    val id: String,
    val title: String,
    val charLen: Int
)

data class AiSessionTimestampRow(
    val id: String,
    val updatedAt: Long
)

@Dao
interface SanctuaryDao {
    @Query("SELECT * FROM collections ORDER BY name COLLATE NOCASE ASC")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM people ORDER BY name COLLATE NOCASE ASC")
    fun observePeople(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM entries ORDER BY date DESC, updated DESC")
    fun observeEntries(): Flow<List<EntryEntity>>

    @Query(
        """
        SELECT id, domain, status, pinned, date, timeOfDay, title, subtitle, essence,
               primaryText, targetMinutes, collectionId, noteType, bibleRefJson,
               symbolsJson, tagsJson, eventsJson,
               CASE WHEN length(content) > 4000 AND content NOT LIKE '@@SANCTUARY_BLOB@@:%'
                    THEN substr(content, 1, 800)
                    ELSE content END AS content,
               length(content) AS rawContentLength,
               created, updated
        FROM entries
        ORDER BY date DESC, updated DESC
        """
    )
    fun observeEntryListRows(): Flow<List<EntryListRow>>

    @Query("SELECT * FROM bible_passages")
    fun observeBiblePassages(): Flow<List<BiblePassageEntity>>

    @Query("SELECT COUNT(*) FROM bible_passages")
    fun observeBiblePassagesCount(): Flow<Int>

    @Query("SELECT * FROM bible_passages WHERE passageKey = :key LIMIT 1")
    suspend fun getBiblePassageByKeyOnce(key: String): BiblePassageEntity?

    @Query("SELECT * FROM bible_passages WHERE passageKey IN (:keys)")
    suspend fun getBiblePassagesByKeysOnce(keys: List<String>): List<BiblePassageEntity>

    @Query("SELECT * FROM bible_passages WHERE passageKey LIKE :prefix")
    suspend fun getBiblePassagesByPrefixOnce(prefix: String): List<BiblePassageEntity>

    @Query("SELECT passageKey FROM bible_passages")
    suspend fun getAllBiblePassageKeysOnce(): List<String>

    @Query("SELECT * FROM reading_states")
    fun observeReadingStates(): Flow<List<ReadingStateEntity>>

    @Query("SELECT COUNT(*) FROM entries")
    suspend fun countEntries(): Int

    @Query("SELECT COUNT(*) FROM bible_passages")
    suspend fun countBiblePassages(): Int

    @Query("SELECT * FROM collections")
    suspend fun getAllCollectionsOnce(): List<CollectionEntity>

    @Query("SELECT * FROM people")
    suspend fun getAllPeopleOnce(): List<PersonEntity>

    @Query("SELECT * FROM entries")
    suspend fun getAllEntriesOnce(): List<EntryEntity>

    @Query("SELECT id, updated FROM entries")
    suspend fun getEntryTimestampsOnce(): List<EntryTimestampRow>

    @Query("SELECT title, length(content) AS contentLength, substr(content, 1, 96) AS contentHead FROM entries")
    suspend fun getEntryDedupeKeysOnce(): List<EntryDedupeRow>

    @Query("SELECT id, title, length(content) AS charLen FROM entries WHERE length(CAST(content AS BLOB)) > 1400000")
    suspend fun getOversizedEntriesOnce(): List<OversizedEntryRow>

    @Query("SELECT substr(content, :start1Based, :len) FROM entries WHERE id = :id LIMIT 1")
    suspend fun getEntryContentSlice(id: String, start1Based: Int, len: Int): String?

    @Query("UPDATE entries SET content = :content WHERE id = :id")
    suspend fun updateEntryContent(id: String, content: String)

    @Query("SELECT * FROM entries WHERE id = :id LIMIT 1")
    suspend fun getEntryByIdOnce(id: String): EntryEntity?

    @Query("SELECT * FROM entries WHERE id IN (:ids)")
    suspend fun getEntriesByIdsOnce(ids: List<String>): List<EntryEntity>

    @Query("SELECT * FROM collections WHERE id = :id LIMIT 1")
    suspend fun getCollectionByIdOnce(id: String): CollectionEntity?

    @Query("SELECT * FROM people WHERE id = :id LIMIT 1")
    suspend fun getPersonByIdOnce(id: String): PersonEntity?

    @Query("SELECT * FROM bible_passages")
    suspend fun getAllBiblePassagesOnce(): List<BiblePassageEntity>

    @Query("SELECT * FROM reading_states")
    suspend fun getAllReadingStatesOnce(): List<ReadingStateEntity>

    @Query("SELECT * FROM reading_states WHERE entryId = :entryId LIMIT 1")
    suspend fun getReadingStateOnce(entryId: String): ReadingStateEntity?

    @Query("SELECT * FROM deleted_items")
    suspend fun getAllDeletedItemsOnce(): List<DeletedItemEntity>

    @Query("SELECT * FROM deleted_items WHERE itemType = :itemType AND itemId = :itemId LIMIT 1")
    suspend fun getDeletedItemOnce(itemType: String, itemId: String): DeletedItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeletedItem(item: DeletedItemEntity)

    @Query("DELETE FROM deleted_items WHERE itemType = :itemType AND itemId = :itemId")
    suspend fun removeDeletedItem(itemType: String, itemId: String)

    @Query("DELETE FROM deleted_items")
    suspend fun deleteAllDeletedItems()

    @Query("SELECT * FROM ai_chat_sessions ORDER BY pinned DESC, updatedAt DESC")
    fun observeAiChatSessions(): Flow<List<AiChatSessionEntity>>

    @Query("SELECT * FROM ai_chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    fun observeAiChatMessages(sessionId: String): Flow<List<AiChatMessageEntity>>

    @Query("SELECT * FROM ai_chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    suspend fun getAiChatMessagesOnce(sessionId: String): List<AiChatMessageEntity>

    @Query("SELECT * FROM ai_chat_sessions WHERE id = :id LIMIT 1")
    suspend fun getAiChatSessionOnce(id: String): AiChatSessionEntity?

    @Query("SELECT * FROM ai_chat_sessions")
    suspend fun getAllAiChatSessionsOnce(): List<AiChatSessionEntity>

    @Query("SELECT id, updatedAt FROM ai_chat_sessions")
    suspend fun getAiSessionTimestampsOnce(): List<AiSessionTimestampRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiChatSession(session: AiChatSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiChatMessage(message: AiChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiChatMessages(messages: List<AiChatMessageEntity>)

    @Query("DELETE FROM ai_chat_messages WHERE sessionId = :sessionId")
    suspend fun deleteAiChatMessagesForSession(sessionId: String)

    @Query("DELETE FROM ai_chat_sessions WHERE id = :sessionId")
    suspend fun deleteAiChatSession(sessionId: String)

    @Query("DELETE FROM ai_chat_messages WHERE id = :messageId")
    suspend fun deleteAiChatMessage(messageId: String)

    @Query("UPDATE ai_chat_messages SET savedEntryId = :entryId WHERE id = :messageId")
    suspend fun markAiMessageSaved(messageId: String, entryId: String)

    @Transaction
    suspend fun deleteAiSessionWithMessages(sessionId: String) {
        deleteAiChatMessagesForSession(sessionId)
        deleteAiChatSession(sessionId)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCollection(item: CollectionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCollections(items: List<CollectionEntity>)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteCollection(id: String)

    @Query("UPDATE entries SET collectionId = NULL WHERE collectionId = :collectionId")
    suspend fun clearCollectionFromEntries(collectionId: String)

    @Query("SELECT * FROM entries WHERE collectionId = :collectionId")
    suspend fun getEntriesByCollectionOnce(collectionId: String): List<EntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPerson(item: PersonEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeople(items: List<PersonEntity>)

    @Query("DELETE FROM people WHERE id = :id")
    suspend fun deletePerson(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(item: EntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntries(items: List<EntryEntity>)

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteEntry(id: String)

    @Query("SELECT * FROM entry_bible_refs")
    fun observeBibleRefIndex(): Flow<List<EntryBibleRefIndexEntity>>

    @Query("SELECT * FROM entry_bible_refs")
    suspend fun getAllBibleRefIndexOnce(): List<EntryBibleRefIndexEntity>

    @Query("SELECT * FROM entry_bible_refs WHERE entryId = :entryId LIMIT 1")
    suspend fun getBibleRefIndexOnce(entryId: String): EntryBibleRefIndexEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBibleRefIndex(item: EntryBibleRefIndexEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBibleRefIndices(items: List<EntryBibleRefIndexEntity>)

    @Query("DELETE FROM entry_bible_refs WHERE entryId = :entryId")
    suspend fun deleteBibleRefIndex(entryId: String)

    @Query("DELETE FROM entry_bible_refs")
    suspend fun deleteAllBibleRefIndices()

    @Insert
    suspend fun insertEntryFts(item: EntryFtsEntity)

    @Query("DELETE FROM entry_fts WHERE entryId = :entryId")
    suspend fun deleteEntryFts(entryId: String)

    @Query("DELETE FROM entry_fts")
    suspend fun deleteAllEntryFts()

    @Query("SELECT entryId FROM entry_fts")
    suspend fun getAllFtsEntryIdsOnce(): List<String>

    @Query("SELECT entryId FROM entry_fts WHERE entry_fts MATCH :ftsQuery LIMIT 5000")
    suspend fun searchEntryIdsByFts(ftsQuery: String): List<String>

    @Transaction
    suspend fun replaceEntryFts(item: EntryFtsEntity) {
        deleteEntryFts(item.entryId)
        insertEntryFts(item)
    }

    @Transaction
    suspend fun replaceEntryFtsBatch(items: List<EntryFtsEntity>) {
        for (item in items) {
            deleteEntryFts(item.entryId)
            insertEntryFts(item)
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReadingState(item: ReadingStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReadingStates(items: List<ReadingStateEntity>)

    @Query("DELETE FROM reading_states WHERE entryId = :entryId")
    suspend fun deleteReadingState(entryId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBiblePassages(items: List<BiblePassageEntity>)

    @Query("DELETE FROM collections")
    suspend fun deleteAllCollections()

    @Query("DELETE FROM people")
    suspend fun deleteAllPeople()

    @Query("DELETE FROM entries")
    suspend fun deleteAllEntries()

    @Query("DELETE FROM reading_states")
    suspend fun deleteAllReadingStates()

    @Query("DELETE FROM bible_passages")
    suspend fun deleteAllBiblePassages()

    @Query("DELETE FROM ai_chat_messages")
    suspend fun deleteAllAiChatMessages()

    @Query("DELETE FROM ai_chat_sessions")
    suspend fun deleteAllAiChatSessions()

    @Query("SELECT * FROM entry_attachments ORDER BY createdAt DESC")
    fun observeAllAttachments(): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM entry_attachments WHERE entryId = :entryId ORDER BY createdAt DESC")
    fun observeAttachmentsForEntry(entryId: String): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM entry_attachments ORDER BY createdAt DESC")
    suspend fun getAllAttachmentsOnce(): List<AttachmentEntity>

    @Query("SELECT * FROM entry_attachments WHERE entryId = :entryId ORDER BY createdAt DESC")
    suspend fun getAttachmentsForEntryOnce(entryId: String): List<AttachmentEntity>

    @Query("SELECT * FROM entry_attachments WHERE id = :id LIMIT 1")
    suspend fun getAttachmentByIdOnce(id: String): AttachmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttachment(item: AttachmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttachments(items: List<AttachmentEntity>)

    @Query("DELETE FROM entry_attachments WHERE id = :id")
    suspend fun deleteAttachment(id: String)

    @Query("DELETE FROM entry_attachments WHERE entryId = :entryId")
    suspend fun deleteAttachmentsForEntry(entryId: String)

    @Query("DELETE FROM entry_attachments")
    suspend fun deleteAllAttachments()

    @Query("SELECT * FROM prayers ORDER BY pinned DESC, updatedAt DESC")
    fun observePrayers(): Flow<List<PrayerEntity>>

    @Query("SELECT * FROM prayers ORDER BY pinned DESC, updatedAt DESC")
    suspend fun getAllPrayersOnce(): List<PrayerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrayer(item: PrayerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrayers(items: List<PrayerEntity>)

    @Query("DELETE FROM prayers WHERE id = :id")
    suspend fun deletePrayer(id: String)

    @Query("DELETE FROM prayers")
    suspend fun deleteAllPrayers()

    @Transaction
    suspend fun clearUserStoreForSwitch() {
        deleteAllDeletedItems()
        deleteAllReadingStates()
        deleteAllBibleRefIndices()
        deleteAllEntryFts()
        deleteAllAttachments()
        deleteAllPrayers()
        deleteAllEntries()
        deleteAllPeople()
        deleteAllCollections()
        deleteAllAiChatMessages()
        deleteAllAiChatSessions()
    }

    @Transaction
    suspend fun replaceStore(
        collections: List<CollectionEntity>,
        people: List<PersonEntity>,
        entries: List<EntryEntity>,
        readingStates: List<ReadingStateEntity> = emptyList(),
        attachments: List<AttachmentEntity> = emptyList(),
        prayers: List<PrayerEntity> = emptyList()
    ) {
        deleteAllDeletedItems()
        deleteAllReadingStates()
        deleteAllBibleRefIndices()
        deleteAllEntryFts()
        deleteAllAttachments()
        deleteAllPrayers()
        deleteAllEntries()
        deleteAllPeople()
        deleteAllCollections()
        upsertCollections(collections)
        upsertPeople(people)
        upsertEntries(entries)
        if (readingStates.isNotEmpty()) upsertReadingStates(readingStates)
        if (attachments.isNotEmpty()) upsertAttachments(attachments)
        if (prayers.isNotEmpty()) upsertPrayers(prayers)
    }

    @Transaction
    suspend fun mergeStore(
        collections: List<CollectionEntity>,
        people: List<PersonEntity>,
        entries: List<EntryEntity>,
        readingStates: List<ReadingStateEntity> = emptyList(),
        attachments: List<AttachmentEntity> = emptyList(),
        prayers: List<PrayerEntity> = emptyList()
    ) {
        collections.forEach { removeDeletedItem("collection", it.id) }
        people.forEach { removeDeletedItem("person", it.id) }
        entries.forEach { removeDeletedItem("entry", it.id) }
        prayers.forEach { removeDeletedItem("prayer", it.id) }
        upsertCollections(collections)
        upsertPeople(people)
        upsertEntries(entries)
        if (readingStates.isNotEmpty()) upsertReadingStates(readingStates)
        if (attachments.isNotEmpty()) upsertAttachments(attachments)
        if (prayers.isNotEmpty()) upsertPrayers(prayers)
    }

    @Transaction
    suspend fun replaceBiblePassages(passages: List<BiblePassageEntity>) {
        deleteAllBiblePassages()
        upsertBiblePassages(passages)
    }
}

@Entity(tableName = "rss_feeds")
data class RssFeedEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val category: String = "",
    val lastFetchedAt: Long = 0L,
    val isEnabled: Boolean = true
)

@Entity(
    tableName = "rss_articles",
    indices = [
        Index(value = ["feedId"]),
        Index(value = ["publishedAt"]),
        Index(value = ["url"], unique = true)
    ]
)
data class RssArticleEntity(
    @PrimaryKey val id: String,
    val feedId: String,
    val title: String,
    val author: String = "",
    val url: String,
    val publishedAt: Long = 0L,
    val markdownContent: String = "",
    val summary: String = "",
    val isRead: Boolean = false,
    val isSavedOffline: Boolean = true,
    val imageUrl: String? = null
)

@Dao
interface RssDao {
    @Query("SELECT * FROM rss_feeds ORDER BY title COLLATE NOCASE ASC")
    fun observeFeeds(): Flow<List<RssFeedEntity>>

    @Query("SELECT * FROM rss_feeds ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAllFeeds(): List<RssFeedEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFeed(feed: RssFeedEntity)

    @Query("DELETE FROM rss_feeds WHERE id = :feedId")
    suspend fun deleteFeedById(feedId: String)

    @Query("DELETE FROM rss_articles WHERE feedId = :feedId")
    suspend fun deleteArticlesByFeedId(feedId: String)

    @Query("SELECT * FROM rss_articles ORDER BY publishedAt DESC")
    fun observeArticles(): Flow<List<RssArticleEntity>>

    @Query("SELECT * FROM rss_articles WHERE isRead = 0 ORDER BY publishedAt DESC")
    fun observeUnreadArticles(): Flow<List<RssArticleEntity>>

    @Query("SELECT * FROM rss_articles WHERE id = :id LIMIT 1")
    suspend fun getArticleById(id: String): RssArticleEntity?

    @Query("SELECT url FROM rss_articles WHERE feedId = :feedId")
    suspend fun getArticleUrlsForFeed(feedId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertArticlesIgnore(articles: List<RssArticleEntity>): List<Long>

    @Query("UPDATE rss_articles SET isRead = :isRead WHERE id = :id")
    suspend fun setArticleRead(id: String, isRead: Boolean)

    @Query("UPDATE rss_articles SET isRead = 1 WHERE (:feedId IS NULL OR feedId = :feedId)")
    suspend fun markAllRead(feedId: String?)

    @Query("UPDATE rss_articles SET isSavedOffline = :saved WHERE id = :id")
    suspend fun setArticleSavedOffline(id: String, saved: Boolean)

    @Query("DELETE FROM rss_articles WHERE id = :id")
    suspend fun deleteArticleById(id: String)

    @Query("UPDATE rss_feeds SET lastFetchedAt = :ts WHERE id = :feedId")
    suspend fun updateFeedLastFetched(feedId: String, ts: Long)
}

@Database(
    entities = [
        CollectionEntity::class,
        PersonEntity::class,
        EntryEntity::class,
        BiblePassageEntity::class,
        ReadingStateEntity::class,
        DeletedItemEntity::class,
        AiChatSessionEntity::class,
        AiChatMessageEntity::class,
        EntryBibleRefIndexEntity::class,
        EntryFtsEntity::class,
        AttachmentEntity::class,
        PrayerEntity::class,
        RssFeedEntity::class,
        RssArticleEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class SanctuaryDatabase : RoomDatabase() {
    abstract fun sanctuaryDao(): SanctuaryDao
    abstract fun rssDao(): RssDao

    companion object {
        @Volatile
        private var INSTANCE: SanctuaryDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reading_states` (
                        `entryId` TEXT NOT NULL,
                        `lastReadAt` INTEGER NOT NULL,
                        `progress` REAL NOT NULL,
                        `chapterIndex` INTEGER NOT NULL,
                        `lastChapterTitle` TEXT NOT NULL,
                        `bookmarksJson` TEXT NOT NULL,
                        `highlightsJson` TEXT NOT NULL,
                        PRIMARY KEY(`entryId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `deleted_items` (
                        `itemType` TEXT NOT NULL,
                        `itemId` TEXT NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`itemType`, `itemId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_sessions` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `presetId` TEXT NOT NULL,
                        `systemPrompt` TEXT NOT NULL,
                        `model` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `pinned` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_messages` (
                        `id` TEXT NOT NULL,
                        `sessionId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `reasoning` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `savedEntryId` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `entry_bible_refs` (
                        `entryId` TEXT NOT NULL,
                        `updatedStamp` TEXT NOT NULL,
                        `contentLength` INTEGER NOT NULL,
                        `refsJson` TEXT NOT NULL,
                        `chapterCount` INTEGER NOT NULL DEFAULT 1,
                        `previewText` TEXT NOT NULL DEFAULT '',
                        PRIMARY KEY(`entryId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_entries_domain` ON `entries` (`domain`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_entries_collectionId` ON `entries` (`collectionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_entries_date_updated` ON `entries` (`date`, `updated`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_chat_messages_sessionId_createdAt` ON `ai_chat_messages` (`sessionId`, `createdAt`)")
                db.execSQL(
                    """
                    CREATE VIRTUAL TABLE IF NOT EXISTS `entry_fts` USING FTS4(
                        `entryId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `entry_attachments` (
                        `id` TEXT NOT NULL,
                        `entryId` TEXT NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `mediaKind` TEXT NOT NULL,
                        `relativePath` TEXT NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_attachments_entryId` ON `entry_attachments` (`entryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_attachments_mediaKind` ON `entry_attachments` (`mediaKind`)")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `prayers` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `outcome` TEXT NOT NULL,
                        `answerNote` TEXT NOT NULL,
                        `bibleRefText` TEXT NOT NULL,
                        `pinned` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rss_feeds` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `lastFetchedAt` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rss_articles` (
                        `id` TEXT NOT NULL,
                        `feedId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `author` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `publishedAt` INTEGER NOT NULL,
                        `markdownContent` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `isRead` INTEGER NOT NULL,
                        `isSavedOffline` INTEGER NOT NULL,
                        `imageUrl` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rss_articles_feedId` ON `rss_articles` (`feedId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rss_articles_publishedAt` ON `rss_articles` (`publishedAt`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_rss_articles_url` ON `rss_articles` (`url`)")
            }
        }

        fun getInstance(context: Context): SanctuaryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SanctuaryDatabase::class.java,
                    "sanctuary_offline.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

