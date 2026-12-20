package com.example.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.Color
import com.example.MainActivity
import com.example.R
import com.example.data.BibleExplorerPrefs
import com.example.data.DisplaySettings
import com.example.data.DomainType
import com.example.data.ImportExportManager
import com.example.data.SanctuaryDatabase
import com.example.data.SanctuaryJsonCodec
import com.example.data.SanctuaryRepository
import com.example.data.SettingsRepository
import com.example.data.ThemeMode
import com.example.domain.BibleParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class WidgetVersePayload(
    val refLabel: String,
    val bookName: String,
    val chapter: Int,
    val verse: Int,
    val text: String,
    val translation: String,
    val isFromLocalBible: Boolean,
    val isEmptySaved: Boolean = false
)

data class WidgetLibraryItem(
    val entryId: String,
    val title: String,
    val domain: DomainType,
    val subtitle: String,
    val progressPercent: Int?,
    val pinned: Boolean
)

data class WidgetLibraryPayload(
    val items: List<WidgetLibraryItem>,
    val totalEntriesCount: Int
)

data class WidgetResolvedPalette(
    val lightBg: Color,
    val darkBg: Color,
    val lightText: Color,
    val darkText: Color,
    val lightMuted: Color,
    val darkMuted: Color,
    val lightAccent: Color,
    val darkAccent: Color,
    val lightPillBg: Color,
    val darkPillBg: Color,
    val lightDivider: Color,
    val darkDivider: Color,
    val borderDrawableRes: Int?,
    val isSystemDayNight: Boolean
)

object WidgetDeepLinks {
    const val EXTRA_ROUTE = "sanctuary_widget_route"
    const val EXTRA_ENTRY_ID = "sanctuary_widget_entry_id"
    const val EXTRA_DOMAIN_ID = "sanctuary_widget_domain_id"
    const val EXTRA_BIBLE_BOOK = "sanctuary_widget_bible_book"
    const val EXTRA_BIBLE_CHAPTER = "sanctuary_widget_bible_chapter"
    const val EXTRA_BIBLE_VERSE = "sanctuary_widget_bible_verse"

    const val ROUTE_HOME = "home"
    const val ROUTE_OPEN_ENTRY = "open_entry"
    const val ROUTE_NEW_ENTRY = "new_entry"
    const val ROUTE_BIBLE_REF = "bible_ref"
    const val ROUTE_BIBLE_EXPLORER = "bible_explorer"
    const val ROUTE_BIBLE_INDEX = "bible_index"
    const val ROUTE_BOOKMARKS = "bookmarks"
    const val ROUTE_MEDIA = "media"
    const val ROUTE_WIDGETS_HUB = "widgets_hub"

    fun openHome(context: Context): Intent = baseIntent(context, "home")
        .putExtra(EXTRA_ROUTE, ROUTE_HOME)

    fun openEntry(context: Context, entryId: String): Intent =
        baseIntent(context, "entry/$entryId")
            .putExtra(EXTRA_ROUTE, ROUTE_OPEN_ENTRY)
            .putExtra(EXTRA_ENTRY_ID, entryId)

    fun newEntry(context: Context, domain: DomainType): Intent =
        baseIntent(context, "new/${domain.id}")
            .putExtra(EXTRA_ROUTE, ROUTE_NEW_ENTRY)
            .putExtra(EXTRA_DOMAIN_ID, domain.id)

    fun openBibleRef(
        context: Context,
        book: String,
        chapter: Int,
        verse: Int
    ): Intent =
        if (book.isBlank() || chapter <= 0) {
            openBibleExplorer(context)
        } else {
            baseIntent(context, "bible/${Uri.encode(book)}/$chapter/$verse")
                .putExtra(EXTRA_ROUTE, ROUTE_BIBLE_REF)
                .putExtra(EXTRA_BIBLE_BOOK, book)
                .putExtra(EXTRA_BIBLE_CHAPTER, chapter)
                .putExtra(EXTRA_BIBLE_VERSE, verse)
        }

    fun openBibleExplorer(context: Context): Intent =
        baseIntent(context, "explorer")
            .putExtra(EXTRA_ROUTE, ROUTE_BIBLE_EXPLORER)

    fun openBibleIndex(context: Context): Intent =
        baseIntent(context, "bible_index")
            .putExtra(EXTRA_ROUTE, ROUTE_BIBLE_INDEX)

    fun openBookmarks(context: Context): Intent =
        baseIntent(context, "bookmarks")
            .putExtra(EXTRA_ROUTE, ROUTE_BOOKMARKS)

    fun openMedia(context: Context): Intent =
        baseIntent(context, "media")
            .putExtra(EXTRA_ROUTE, ROUTE_MEDIA)

    fun openWidgetsHub(context: Context): Intent =
        baseIntent(context, "widgets_hub")
            .putExtra(EXTRA_ROUTE, ROUTE_WIDGETS_HUB)

    private fun baseIntent(context: Context, path: String): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("sanctuary://widget/$path")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
}

object WidgetThemeResolver {

    fun resolve(
        config: SanctuaryWidgetConfig,
        appDisplay: DisplaySettings
    ): WidgetResolvedPalette {
        val alpha = config.backgroundOpacity.coerceIn(0f, 1f)
        val useBorder = config.showGlassBorder

        fun lightColors(bgColor: Color): WidgetResolvedPalette = WidgetResolvedPalette(
            lightBg = bgColor.copy(alpha = alpha),
            darkBg = bgColor.copy(alpha = alpha),
            lightText = Color(0xFF1F1E1B),
            darkText = Color(0xFF1F1E1B),
            lightMuted = Color(0xFF75716A),
            darkMuted = Color(0xFF75716A),
            lightAccent = Color(0xFF214235),
            darkAccent = Color(0xFF214235),
            lightPillBg = Color(0xFFEBE8E1),
            darkPillBg = Color(0xFFEBE8E1),
            lightDivider = Color.Transparent,
            darkDivider = Color.Transparent,
            borderDrawableRes = if (useBorder) borderRes(false, false, config.cornerStyle) else null,
            isSystemDayNight = false
        )

        fun sepiaColors(): WidgetResolvedPalette = WidgetResolvedPalette(
            lightBg = Color(0xFFF6EFE1).copy(alpha = alpha),
            darkBg = Color(0xFFF6EFE1).copy(alpha = alpha),
            lightText = Color(0xFF221B14),
            darkText = Color(0xFF221B14),
            lightMuted = Color(0xFF6E6151),
            darkMuted = Color(0xFF6E6151),
            lightAccent = Color(0xFF214737),
            darkAccent = Color(0xFF214737),
            lightPillBg = Color(0xFFE4D8C1),
            darkPillBg = Color(0xFFE4D8C1),
            lightDivider = Color.Transparent,
            darkDivider = Color.Transparent,
            borderDrawableRes = if (useBorder) borderRes(false, true, config.cornerStyle) else null,
            isSystemDayNight = false
        )

        fun darkColors(): WidgetResolvedPalette = WidgetResolvedPalette(
            lightBg = Color(0xFF1A1917).copy(alpha = alpha),
            darkBg = Color(0xFF1A1917).copy(alpha = alpha),
            lightText = Color(0xFFEBE8E1),
            darkText = Color(0xFFEBE8E1),
            lightMuted = Color(0xFF9C968D),
            darkMuted = Color(0xFF9C968D),
            lightAccent = Color(0xFF84BE9F),
            darkAccent = Color(0xFF84BE9F),
            lightPillBg = Color(0xFF2C2925),
            darkPillBg = Color(0xFF2C2925),
            lightDivider = Color.Transparent,
            darkDivider = Color.Transparent,
            borderDrawableRes = if (useBorder) borderRes(true, false, config.cornerStyle) else null,
            isSystemDayNight = false
        )

        return when (config.themeChoice) {
            WidgetThemeChoice.LIGHT -> lightColors(Color(0xFFFAF9F6))
            WidgetThemeChoice.SEPIA -> sepiaColors()
            WidgetThemeChoice.DARK -> darkColors()
            WidgetThemeChoice.FOLLOW_APP -> when (appDisplay.themeMode) {
                ThemeMode.LIGHT -> lightColors(Color(0xFFFAF9F6))
                ThemeMode.SEPIA -> sepiaColors()
                ThemeMode.DARK -> darkColors()
            }
            WidgetThemeChoice.SYSTEM -> WidgetResolvedPalette(
                lightBg = Color(0xFFFAF9F6).copy(alpha = alpha),
                darkBg = Color(0xFF1A1917).copy(alpha = alpha),
                lightText = Color(0xFF1F1E1B),
                darkText = Color(0xFFEBE8E1),
                lightMuted = Color(0xFF75716A),
                darkMuted = Color(0xFF9C968D),
                lightAccent = Color(0xFF214235),
                darkAccent = Color(0xFF84BE9F),
                lightPillBg = Color(0xFFEBE8E1),
                darkPillBg = Color(0xFF2C2925),
                lightDivider = Color.Transparent,
                darkDivider = Color.Transparent,
                borderDrawableRes = if (useBorder) borderResDayNight(config.cornerStyle) else null,
                isSystemDayNight = true
            )
        }
    }

    private fun borderRes(isDark: Boolean, isSepia: Boolean, corner: WidgetCornerStyle): Int = when {
        isDark -> when (corner) {
            WidgetCornerStyle.COMPACT -> R.drawable.widget_glass_border_dark_14
            WidgetCornerStyle.ROUNDED -> R.drawable.widget_glass_border_dark_22
            WidgetCornerStyle.PILL -> R.drawable.widget_glass_border_dark_28
        }
        isSepia -> when (corner) {
            WidgetCornerStyle.COMPACT -> R.drawable.widget_glass_border_sepia_14
            WidgetCornerStyle.ROUNDED -> R.drawable.widget_glass_border_sepia_22
            WidgetCornerStyle.PILL -> R.drawable.widget_glass_border_sepia_28
        }
        else -> when (corner) {
            WidgetCornerStyle.COMPACT -> R.drawable.widget_glass_border_light_14
            WidgetCornerStyle.ROUNDED -> R.drawable.widget_glass_border_light_22
            WidgetCornerStyle.PILL -> R.drawable.widget_glass_border_light_28
        }
    }

    private fun borderResDayNight(corner: WidgetCornerStyle): Int = when (corner) {
        WidgetCornerStyle.COMPACT -> R.drawable.widget_glass_border_system_14
        WidgetCornerStyle.ROUNDED -> R.drawable.widget_glass_border_system_22
        WidgetCornerStyle.PILL -> R.drawable.widget_glass_border_system_28
    }

    fun domainDotColor(domain: DomainType): Color = when (domain) {
        DomainType.BIBELNOTIZ -> Color(0xFF10B981)
        DomainType.PREDIGT -> Color(0xFF3B82F6)
        DomainType.TRAUM -> Color(0xFFA855F7)
        DomainType.GESICHT -> Color(0xFFF97316)
        DomainType.EINDRUCK -> Color(0xFF0EA5E9)
        DomainType.JOURNAL -> Color(0xFFF59E0B)
        DomainType.EBOOK -> Color(0xFFF43F5E)
    }
}

object WidgetDataProvider {

    private data class BuiltinVerse(
        val ref: String,
        val book: String,
        val chapter: Int,
        val verse: Int,
        val text: String
    )

    private val builtinFallbackVerses = listOf(
        BuiltinVerse("Ps 23,1", "Psalmen", 23, 1, "Der HERR ist mein Hirte, mir wird nichts mangeln."),
        BuiltinVerse("Joh 3,16", "Johannes", 3, 16, "Denn also hat Gott die Welt geliebt, dass er seinen eingeborenen Sohn gab, damit alle, die an ihn glauben, nicht verloren werden, sondern das ewige Leben haben."),
        BuiltinVerse("Röm 8,28", "Römer", 8, 28, "Wir wissen aber, dass denen, die Gott lieben, alle Dinge zum Besten dienen."),
        BuiltinVerse("Phil 4,6-7", "Philipper", 4, 6, "Sorgt euch um nichts, sondern in allen Dingen lasst eure Bitten in Gebet und Flehen mit Danksagung vor Gott kundwerden!"),
        BuiltinVerse("Spr 3,5", "Sprüche", 3, 5, "Verlass dich auf den HERRN von ganzem Herzen, und verlass dich nicht auf deinen Verstand."),
        BuiltinVerse("Jes 40,31", "Jesaja", 40, 31, "Die auf den HERRN harren, kriegen neue Kraft, dass sie auffahren mit Flügeln wie Adler."),
        BuiltinVerse("Ps 119,105", "Psalmen", 119, 105, "Dein Wort ist meines Fußes Leuchte und ein Licht auf meinem Wege."),
        BuiltinVerse("2Kor 12,9", "2. Korinther", 12, 9, "Lass dir an meiner Gnade genügen; denn meine Kraft ist in den Schwachen mächtig.")
    )

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    suspend fun loadDisplaySettings(context: Context): DisplaySettings = withContext(Dispatchers.IO) {
        SettingsRepository(context.applicationContext).displaySettingsFlow.first()
    }

    suspend fun loadVersePayload(
        context: Context,
        appWidgetId: Int,
        config: SanctuaryWidgetConfig,
        forceReroll: Boolean = false
    ): Pair<SanctuaryWidgetConfig, WidgetVersePayload> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val settings = SettingsRepository(appCtx)
        val display = settings.displaySettingsFlow.first()
        val appTranslation = display.activeTranslation
        val requestedModKey = config.translationOverride.takeIf { it.isNotBlank() } ?: appTranslation
        val today = todayKey()
        val bibleLib = com.example.data.BibleLibraryManager(appCtx)
        val activeMod = bibleLib.resolveActiveModule(requestedModKey)
        val effectiveTranslationLabel = activeMod?.shortBadge ?: ""
        val effectiveTranslationKey = activeMod?.fileName ?: requestedModKey

        if (config.verseSource == VerseWidgetSource.SAVED_ONLY) {
            val saved = settings.bibleExplorerStateFlow.first().saved
            if (saved.isEmpty()) {
                return@withContext config to WidgetVersePayload(
                    refLabel = "Merkliste leer",
                    bookName = "",
                    chapter = 0,
                    verse = 0,
                    text = "Merke dir Verse im Bibleraten-Explorer, damit sie hier auf deinem Homescreen erscheinen.",
                    translation = effectiveTranslationLabel.ifBlank { appTranslation },
                    isFromLocalBible = false,
                    isEmptySaved = true
                )
            }
            val savedCacheValid = !forceReroll &&
                config.cachedVerseText.isNotBlank() &&
                saved.any { it.refLabel == config.cachedVerseRefLabel || (it.bookName == config.cachedVerseBook && it.chapter == config.cachedVerseChapter && it.verse == config.cachedVerseNumber) } &&
                config.cachedVerseTranslation == effectiveTranslationKey &&
                config.cachedVerseLengthId == config.verseLength.id &&
                config.cachedShowVerseNumbers == config.showVerseNumbers
            if (savedCacheValid) {
                return@withContext config to WidgetVersePayload(
                    refLabel = config.cachedVerseRefLabel,
                    bookName = config.cachedVerseBook,
                    chapter = config.cachedVerseChapter,
                    verse = config.cachedVerseNumber,
                    text = config.cachedVerseText,
                    translation = effectiveTranslationLabel.ifBlank { appTranslation },
                    isFromLocalBible = true
                )
            }
            val picked = if (!forceReroll && config.cachedVerseBook.isNotBlank()) {
                saved.firstOrNull {
                    it.refLabel == config.cachedVerseRefLabel ||
                        (it.bookName == config.cachedVerseBook && it.chapter == config.cachedVerseChapter && it.verse == config.cachedVerseNumber)
                } ?: saved.random()
            } else {
                val candidates = if (forceReroll && saved.size > 1) {
                    saved.filterNot { it.refLabel == config.cachedVerseRefLabel }.ifEmpty { saved }
                } else saved
                candidates.random()
            }
            val expandedSection = if (activeMod != null && picked.chapter > 0 && picked.verse > 0) {
                bibleLib.loadSectionStartingAt(
                    moduleFileName = activeMod.fileName,
                    bookName = picked.bookName,
                    chapter = picked.chapter,
                    startVerse = picked.verse,
                    maxVerses = config.verseLength.maxVerses
                )
            } else null

            val resolvedRef = expandedSection?.refLabel ?: picked.refLabel
            val resolvedBook = expandedSection?.bookName ?: picked.bookName
            val resolvedChapter = expandedSection?.chapter ?: picked.chapter
            val resolvedVerse = expandedSection?.startVerse ?: picked.verse
            val resolvedText = expandedSection?.formatText(config.showVerseNumbers)
                ?: if (config.showVerseNumbers && picked.verse > 0) "${picked.verse} ${picked.text}" else picked.text

            val updatedCfg = config.copy(
                cachedVerseRefLabel = resolvedRef,
                cachedVerseBook = resolvedBook,
                cachedVerseChapter = resolvedChapter,
                cachedVerseNumber = resolvedVerse,
                cachedVerseText = resolvedText,
                cachedVerseDayKey = today,
                cachedVerseTranslation = effectiveTranslationKey,
                cachedVerseLengthId = config.verseLength.id,
                cachedShowVerseNumbers = config.showVerseNumbers
            )
            if (appWidgetId > 0 && updatedCfg != config) {
                SanctuaryWidgetPrefsStore(appCtx).saveConfig(appWidgetId, SanctuaryWidgetKind.VERSE, updatedCfg)
            }
            return@withContext updatedCfg to WidgetVersePayload(
                refLabel = resolvedRef,
                bookName = resolvedBook,
                chapter = resolvedChapter,
                verse = resolvedVerse,
                text = resolvedText,
                translation = effectiveTranslationLabel.ifBlank { appTranslation },
                isFromLocalBible = true
            )
        }

        // Reuse cached verse when not re-rolling (unless Daily Verse rolled into a new day or display options changed)
        val shouldReuseCache = !forceReroll &&
            config.cachedVerseText.isNotBlank() &&
            (config.verseSource != VerseWidgetSource.DAILY_ALL || config.cachedVerseDayKey == today) &&
            config.cachedVerseTranslation == effectiveTranslationKey &&
            config.cachedVerseLengthId == config.verseLength.id &&
            config.cachedShowVerseNumbers == config.showVerseNumbers

        if (shouldReuseCache) {
            return@withContext config to WidgetVersePayload(
                refLabel = config.cachedVerseRefLabel,
                bookName = config.cachedVerseBook,
                chapter = config.cachedVerseChapter,
                verse = config.cachedVerseNumber,
                text = config.cachedVerseText,
                translation = effectiveTranslationLabel.ifBlank { appTranslation },
                isFromLocalBible = activeMod != null
            )
        }

        if (activeMod == null) {
            val pool = if (forceReroll && builtinFallbackVerses.size > 1) {
                builtinFallbackVerses.filterNot { it.ref == config.cachedVerseRefLabel }.ifEmpty { builtinFallbackVerses }
            } else builtinFallbackVerses
            val picked = if (config.verseSource == VerseWidgetSource.DAILY_ALL && !forceReroll) {
                pool[abs(today.hashCode()) % pool.size]
            } else {
                pool.random()
            }
            val displayText = if (config.showVerseNumbers && picked.verse > 0) "${picked.verse} ${picked.text}" else picked.text
            val updatedCfg = config.copy(
                cachedVerseRefLabel = picked.ref,
                cachedVerseBook = picked.book,
                cachedVerseChapter = picked.chapter,
                cachedVerseNumber = picked.verse,
                cachedVerseText = displayText,
                cachedVerseDayKey = today,
                cachedVerseTranslation = effectiveTranslationKey,
                cachedVerseLengthId = config.verseLength.id,
                cachedShowVerseNumbers = config.showVerseNumbers
            )
            if (appWidgetId > 0 && updatedCfg != config) {
                SanctuaryWidgetPrefsStore(appCtx).saveConfig(appWidgetId, SanctuaryWidgetKind.VERSE, updatedCfg)
            }
            return@withContext updatedCfg to WidgetVersePayload(
                refLabel = picked.ref,
                bookName = picked.book,
                chapter = picked.chapter,
                verse = picked.verse,
                text = displayText,
                translation = effectiveTranslationLabel.ifBlank { "Bibel" },
                isFromLocalBible = false
            )
        }

        val section = if (config.verseSource == VerseWidgetSource.DAILY_ALL && !forceReroll) {
            bibleLib.pickDeterministicDailySection(
                moduleFileName = activeMod.fileName,
                todayKey = today,
                maxVerses = config.verseLength.maxVerses
            )
        } else {
            val explorerPrefs = when (config.verseSource) {
                VerseWidgetSource.DAILY_ALL,
                VerseWidgetSource.RANDOM_ALL -> BibleExplorerPrefs(bookScope = "all", testament = "all", difficulty = "normal")
                VerseWidgetSource.RANDOM_FAMILIAR -> BibleExplorerPrefs(bookScope = "all", testament = "all", difficulty = "easy")
                VerseWidgetSource.RANDOM_AT -> BibleExplorerPrefs(bookScope = "at", testament = "at", difficulty = "normal")
                VerseWidgetSource.RANDOM_NT -> BibleExplorerPrefs(bookScope = "nt", testament = "nt", difficulty = "normal")
                VerseWidgetSource.SAVED_ONLY -> BibleExplorerPrefs()
            }
            bibleLib.rollRandomSection(
                moduleFileName = activeMod.fileName,
                prefs = explorerPrefs,
                maxVerses = config.verseLength.maxVerses,
                excludeRefLabel = config.cachedVerseRefLabel.takeIf { it.isNotBlank() }
            )
        }
        val pickedPayload = section?.let {
            WidgetVersePayload(
                refLabel = it.refLabel,
                bookName = it.bookName,
                chapter = it.chapter,
                verse = it.startVerse,
                text = it.formatText(config.showVerseNumbers),
                translation = effectiveTranslationLabel,
                isFromLocalBible = true
            )
        }

        if (pickedPayload != null) {
            val updatedCfg = config.copy(
                cachedVerseRefLabel = pickedPayload.refLabel,
                cachedVerseBook = pickedPayload.bookName,
                cachedVerseChapter = pickedPayload.chapter,
                cachedVerseNumber = pickedPayload.verse,
                cachedVerseText = pickedPayload.text,
                cachedVerseDayKey = today,
                cachedVerseTranslation = effectiveTranslationKey,
                cachedVerseLengthId = config.verseLength.id,
                cachedShowVerseNumbers = config.showVerseNumbers
            )
            if (appWidgetId > 0 && updatedCfg != config) {
                SanctuaryWidgetPrefsStore(appCtx).saveConfig(appWidgetId, SanctuaryWidgetKind.VERSE, updatedCfg)
            }
            return@withContext updatedCfg to pickedPayload
        }

        val fallback = builtinFallbackVerses.first()
        return@withContext config to WidgetVersePayload(
            refLabel = fallback.ref,
            bookName = fallback.book,
            chapter = fallback.chapter,
            verse = fallback.verse,
            text = if (config.showVerseNumbers) "${fallback.verse} ${fallback.text}" else fallback.text,
            translation = effectiveTranslationLabel.ifBlank { appTranslation },
            isFromLocalBible = false
        )
    }

    suspend fun loadLibraryPayload(
        context: Context,
        config: SanctuaryWidgetConfig
    ): WidgetLibraryPayload = withContext(Dispatchers.IO) {
        val dao = SanctuaryDatabase.getInstance(context.applicationContext).sanctuaryDao()
        val rows = dao.observeEntryListRows().first()
        val readingMap = dao.getAllReadingStatesOnce().associateBy { it.entryId }
        val collectionsById = dao.getAllCollectionsOnce().associateBy { it.id }

        val entries = rows.map { row ->
            val domain = DomainType.fromId(row.domain)
            val rs = readingMap[row.id]
            val colName = row.collectionId?.let { collectionsById[it]?.name }
            val sub = buildString {
                append(domain.label)
                if (!colName.isNullOrBlank()) {
                    append(" · ")
                    append(colName)
                } else if (row.date.isNotBlank()) {
                    append(" · ")
                    append(row.date)
                }
            }
            Triple(
                row,
                rs,
                WidgetLibraryItem(
                    entryId = row.id,
                    title = row.title.ifBlank { domain.label },
                    domain = domain,
                    subtitle = sub,
                    progressPercent = rs?.let { (it.progress * 100f).toInt().coerceIn(0, 100) },
                    pinned = row.pinned
                )
            )
        }

        val filtered = when (config.libraryFilter) {
            LibraryWidgetFilter.RECENT_READ -> entries.sortedWith(
                compareByDescending<Triple<com.example.data.EntryListRow, com.example.data.ReadingStateEntity?, WidgetLibraryItem>> {
                    it.second?.lastReadAt ?: 0L
                }.thenByDescending { it.first.updated }
            )
            LibraryWidgetFilter.PINNED -> entries
                .filter { it.first.pinned }
                .sortedByDescending { it.first.updated }
            LibraryWidgetFilter.LATEST -> entries
                .sortedByDescending { maxOf(it.first.updated, it.first.date) }
            LibraryWidgetFilter.EBOOKS -> entries
                .filter { it.third.domain == DomainType.EBOOK }
                .sortedWith(
                    compareByDescending<Triple<com.example.data.EntryListRow, com.example.data.ReadingStateEntity?, WidgetLibraryItem>> {
                        it.second?.lastReadAt ?: 0L
                    }.thenByDescending { it.first.updated }
                )
            LibraryWidgetFilter.SERMONS -> entries
                .filter { it.third.domain == DomainType.PREDIGT }
                .sortedByDescending { maxOf(it.first.updated, it.first.date) }
            LibraryWidgetFilter.DREAMS -> entries
                .filter {
                    it.third.domain == DomainType.TRAUM ||
                        it.third.domain == DomainType.GESICHT ||
                        it.third.domain == DomainType.EINDRUCK
                }
                .sortedByDescending { maxOf(it.first.updated, it.first.date) }
        }

        WidgetLibraryPayload(
            items = filtered.take(config.libraryMaxItems).map { it.third },
            totalEntriesCount = rows.size
        )
    }

    suspend fun loadEntriesCount(context: Context): Int = withContext(Dispatchers.IO) {
        SanctuaryDatabase.getInstance(context.applicationContext).sanctuaryDao().countEntries()
    }
}
