package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiBiblePresets
import com.example.ai.AiChatMessage
import com.example.ai.AiChatRepository
import com.example.ai.AiChatSession
import com.example.ai.AiTeacherFileCodec
import com.example.ai.AiTeacherSettings
import com.example.ai.CustomAiTeacher
import com.example.ai.DeepSeekService
import com.example.ai.DeepSeekStreamResult
import com.example.ai.normalizeDeepSeekModel
import com.example.data.BibleComparisonItem
import com.example.data.BibleExplorerPrefs
import com.example.data.BibleExplorerSavedVerse
import com.example.data.BibleExplorerState
import com.example.data.BibleExplorerVerse
import com.example.data.BibleReaderPosition
import com.example.data.BibleRef
import com.example.data.BibleSearchHit
import com.example.data.BibleVerseLine
import com.example.data.CommentaryEntry
import com.example.data.DictionaryEntry
import com.example.data.DictionaryTopicItem
import com.example.data.SqliteBibleModule
import com.example.data.SqliteCommentaryModule
import com.example.data.SqliteDictionaryModule
import com.example.data.BookmarkCategory
import com.example.data.CollectionItem
import com.example.data.CustomFontItem
import com.example.data.DisplaySettings
import com.example.data.AttachmentStorageManager
import com.example.data.DomainType
import com.example.data.EntryAttachment
import com.example.data.EntryReadingState
import com.example.data.EntryStatus
import com.example.data.EntryTitleDefaults
import com.example.data.FolderSyncConfig
import com.example.data.ImportExportManager
import com.example.data.ImportMode
import com.example.data.JournalEntry
import com.example.data.LibraryViewMode
import com.example.data.NoteScopeType
import com.example.data.PersonItem
import com.example.data.PrayerItem
import com.example.data.PrayerOutcome
import com.example.data.PrayerStatus
import com.example.data.ReadingBookmark
import com.example.data.SanctuaryDatabase
import com.example.data.SanctuaryRepository
import com.example.data.SettingsRepository
import com.example.data.TextHighlight
import com.example.domain.BibleParser
import com.example.domain.MarkdownParser
import com.example.domain.PersonMatcher
import com.example.sync.FolderSyncManager
import com.example.sync.FolderSyncState
import com.example.ui.components.AiSavePayload
import com.example.ui.components.EntryFilterState
import com.example.ui.components.PageScopeKey
import com.example.ui.components.PrimaryTab
import com.example.ui.components.SortOption
import com.example.ui.components.extractCanonicalBibleBook
import com.example.ui.components.extractEntryMonthKey
import com.example.ui.components.hasEntryBibleAnchor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface NavDestination {
    data object Home : NavDestination
    data object EbookLibrary : NavDestination
    data object AiTeacher : NavDestination
    data class Section(val domain: DomainType) : NavDestination
    data class BibleReader(
        val bookName: String? = null,
        val chapter: Int? = null,
        val highlightVerse: Int? = null,
        val openVerseDetail: Boolean = false,
        val verseDetailTab: String? = null,
        val focusedCommentaryModuleFile: String? = null
    ) : NavDestination
    data class GlobalSearch(val initialQuery: String = "") : NavDestination
    data object Prayers : NavDestination
    data class BibleCommentaries(
        val initialBookName: String? = null,
        val initialChapter: Int? = null,
        val initialVerse: Int? = null,
        val initialModuleFile: String? = null
    ) : NavDestination
    data class BibleDictionaries(
        val initialTopic: String? = null,
        val initialModuleFile: String? = null,
        val preferStrongs: Boolean = false
    ) : NavDestination
    data object BibleExplorer : NavDestination
    data object ReadingPlan : NavDestination
    data object RssFeeds : NavDestination
    data object PeopleAndSymbols : NavDestination
    data object Bookmarks : NavDestination
    data class PersonDetail(val personId: String) : NavDestination
    data class Reader(
        val entryId: String,
        val contextIds: List<String> = emptyList(),
        val targetChapterIndex: Int? = null,
        val targetProgress: Float? = null,
        val targetQuote: String? = null,
        val jumpNonce: Long = 0L
    ) : NavDestination
    data class Editor(
        val entryId: String? = null,
        val initialDomain: DomainType = DomainType.BIBELNOTIZ,
        val initialRef: BibleRef? = null,
        val initialCollectionId: String? = null,
        val initialTitle: String? = null,
        val initialContent: String? = null
    ) : NavDestination
    data object MediaLibrary : NavDestination
    data object WidgetsHub : NavDestination
    data object Setup : NavDestination
}

data class StrongPopoverTarget(
    val code: String,
    val preferredModuleFile: String? = null,
    val preferStrongs: Boolean = true
)

data class UndoEvent(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val actionLabel: String? = null,
    val onUndo: (() -> Unit)? = null
)

data class PulpitTimerState(
    val isActive: Boolean = false,
    val isRunning: Boolean = false,
    val elapsedSeconds: Int = 0
)

data class SanctuaryUiState(
    val isLoading: Boolean = true,
    val entries: List<JournalEntry> = emptyList(),
    val collections: List<CollectionItem> = emptyList(),
    val collectionsById: Map<String, CollectionItem> = emptyMap(),
    val availableYears: List<String> = emptyList(),
    val people: List<PersonItem> = emptyList(),
    val prayers: List<PrayerItem> = emptyList(),
    val bibleModules: List<SqliteBibleModule> = emptyList(),
    val commentaryModules: List<SqliteCommentaryModule> = emptyList(),
    val dictionaryModules: List<SqliteDictionaryModule> = emptyList(),
    val biblePassagesCount: Int = 0,
    val readingStates: Map<String, EntryReadingState> = emptyMap(),
    val attachments: List<EntryAttachment> = emptyList(),
    val display: DisplaySettings = DisplaySettings(),
    val backStack: List<NavDestination> = listOf(NavDestination.Home),
    val searchQueriesByScope: Map<String, String> = emptyMap(),
    val filtersByScope: Map<String, EntryFilterState> = emptyMap(),
    val activeFilterScopeKey: String? = null,
    val activeVersePopover: BibleRef? = null,
    val activeStrongPopover: StrongPopoverTarget? = null,
    val versePopoverFontSizeSp: Float? = null,
    val showImportExportSheet: Boolean = false,
    val showSyncModal: Boolean = false,
    val folderSyncConfig: FolderSyncConfig = FolderSyncConfig(),
    val isZenMode: Boolean = false
) {
    val currentDestination: NavDestination get() = backStack.lastOrNull() ?: NavDestination.Home
    val canNavigateBack: Boolean get() = backStack.size > 1
    val showFilterSheet: Boolean get() = activeFilterScopeKey != null

    val activeBibleModule: SqliteBibleModule?
        get() {
            if (bibleModules.isEmpty()) return null
            val pref = display.activeTranslation.trim()
            if (pref.isNotEmpty()) {
                bibleModules.firstOrNull { it.fileName.equals(pref, ignoreCase = true) }?.let { return it }
                bibleModules.firstOrNull { it.abbreviation.equals(pref, ignoreCase = true) }?.let { return it }
                bibleModules.firstOrNull { it.displayName.equals(pref, ignoreCase = true) }?.let { return it }
            }
            return bibleModules.first()
        }

    val hasBible: Boolean get() = bibleModules.isNotEmpty()

    fun searchQueryFor(scopeKey: String): String = searchQueriesByScope[scopeKey].orEmpty()

    fun filterFor(scopeKey: String, domain: DomainType? = null): EntryFilterState =
        filtersByScope[scopeKey] ?: EntryFilterState.defaultFor(domain)

    val activeBibleDisplayLabel: String
        get() = activeBibleModule?.shortBadge ?: ""

    val activePrimaryTab: PrimaryTab?
        get() = when (val d = currentDestination) {
            NavDestination.Home -> PrimaryTab.HOME
            NavDestination.EbookLibrary -> PrimaryTab.EBOOKS
            NavDestination.AiTeacher -> PrimaryTab.AI_TEACHER
            is NavDestination.Section -> when (d.domain) {
                DomainType.TRAUM -> PrimaryTab.DREAMS
                DomainType.PREDIGT -> PrimaryTab.SERMONS
                DomainType.GESICHT, DomainType.EINDRUCK -> PrimaryTab.VISIONS
                DomainType.BIBELNOTIZ -> null
                DomainType.JOURNAL -> PrimaryTab.JOURNAL
                DomainType.EBOOK -> PrimaryTab.EBOOKS
            }
            else -> null
        }

    val availableTags: List<String> = emptyList()
}

private data class LocalNavState(
    val backStack: List<NavDestination> = listOf(NavDestination.Home),
    val searchQueriesByScope: Map<String, String> = emptyMap(),
    val filtersByScope: Map<String, EntryFilterState> = emptyMap(),
    val activeFilterScopeKey: String? = null,
    val activeVersePopover: BibleRef? = null,
    val activeStrongPopover: StrongPopoverTarget? = null,
    val versePopoverFontSizeSp: Float? = null,
    val showImportExportSheet: Boolean = false,
    val showSyncModal: Boolean = false,
    val isZenMode: Boolean = false
)

data class AiTeacherUiState(
    val isApiKeyConfigured: Boolean = false,
    val settings: AiTeacherSettings = AiTeacherSettings(),
    val sessions: List<AiChatSession> = emptyList(),
    val activeSession: AiChatSession? = null,
    val messages: List<AiChatMessage> = emptyList(),
    val isStreaming: Boolean = false,
    val streamingContent: String = "",
    val streamingReasoning: String = "",
    val errorMessage: String? = null
)

private data class AiStreamingState(
    val isStreaming: Boolean = false,
    val content: String = "",
    val reasoning: String = "",
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class SanctuaryViewModel(application: Application) : AndroidViewModel(application) {

    private val db = SanctuaryDatabase.getInstance(application)
    private val settingsRepo = SettingsRepository(application)
    val importExportManager = ImportExportManager(application)
    val repository = SanctuaryRepository(
        context = application,
        dao = db.sanctuaryDao(),
        settings = settingsRepo,
        importExport = importExportManager
    )
    private val folderSyncManager = FolderSyncManager(
        context = application,
        repository = repository,
        settingsRepo = settingsRepo
    )
    private val aiChatRepo = AiChatRepository(db.sanctuaryDao())
    private val deepSeekService = DeepSeekService()

    private val readyFlow = MutableStateFlow(false)
    private val localState = MutableStateFlow(LocalNavState())
    private val _pulpitTimer = MutableStateFlow(PulpitTimerState())
    val pulpitTimerState: StateFlow<PulpitTimerState> = _pulpitTimer.asStateFlow()
    val isPulpitActive: StateFlow<Boolean> = _pulpitTimer
        .map { it.isActive }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _snackbar = MutableStateFlow<UndoEvent?>(null)
    val snackbarEvent: StateFlow<UndoEvent?> = _snackbar.asStateFlow()

    val folderSyncStateFlow: StateFlow<FolderSyncState> = folderSyncManager.state

    private val activeAiSessionIdFlow = MutableStateFlow<String?>(null)
    private val aiStreamingFlow = MutableStateFlow(AiStreamingState())
    private var timerJob: Job? = null
    private var aiStreamJob: Job? = null

    private val indexingMutex = Mutex()
    @Volatile
    private var lastForegroundFolderSyncAt: Long = 0L

    private val activeAiMessagesFlow = activeAiSessionIdFlow.flatMapLatest { sid ->
        if (sid.isNullOrBlank()) flowOf(emptyList()) else aiChatRepo.observeMessages(sid)
    }

    val aiUiState: StateFlow<AiTeacherUiState> = combine(
        settingsRepo.aiTeacherSettingsFlow,
        aiChatRepo.sessionsFlow,
        activeAiSessionIdFlow,
        activeAiMessagesFlow,
        aiStreamingFlow
    ) { settings, sessions, activeId, messages, stream ->
        val activeSess = activeId?.let { id -> sessions.firstOrNull { it.id == id } }
        val effectiveSettings = if (activeSess != null) {
            settings.copy(
                presetId = activeSess.presetId.ifBlank { settings.presetId },
                customSystemPrompt = activeSess.systemPrompt.ifBlank {
                    settings.promptForPreset(activeSess.presetId)
                },
                model = normalizeDeepSeekModel(activeSess.model.ifBlank { settings.model })
            )
        } else {
            settings
        }
        AiTeacherUiState(
            isApiKeyConfigured = deepSeekService.isApiKeyConfigured(),
            settings = effectiveSettings,
            sessions = sessions,
            activeSession = activeSess,
            messages = messages,
            isStreaming = stream.isStreaming,
            streamingContent = stream.content,
            streamingReasoning = stream.reasoning,
            errorMessage = stream.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Lazily,
        initialValue = AiTeacherUiState(isApiKeyConfigured = deepSeekService.isApiKeyConfigured())
    )

    val bibleExplorerState: StateFlow<BibleExplorerState> = settingsRepo.bibleExplorerStateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Lazily,
        initialValue = BibleExplorerState()
    )

    private val _savedBiblePosition = MutableStateFlow(settingsRepo.getLastBiblePositionSync())
    val savedBiblePosition: StateFlow<BibleReaderPosition> = _savedBiblePosition.asStateFlow()
    private var biblePosSaveJob: Job? = null

    // Keep entries and Bible passage count cached in ViewModel across app background/foreground switches.
    // Bible verse text itself is loaded on demand via SQLite + LRU cache (~10-20 MB RAM saved at startup).
    private val sharedEntriesFlow = repository.entriesFlow.shareIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        replay = 1
    )

    private val sharedBibleModulesFlow = repository.bibleModulesFlow.shareIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        replay = 1
    )

    val uiState: StateFlow<SanctuaryUiState> = combine(
        combine(
            sharedEntriesFlow,
            repository.collectionsFlow,
            repository.peopleFlow,
            sharedBibleModulesFlow,
            repository.displaySettingsFlow
        ) { entries, cols, people, bibleMods, display ->
            val colsById = cols.associateBy { it.id }
            val years = entries.mapNotNull { e ->
                e.date.takeIf { it.length >= 4 }?.substring(0, 4)
            }.distinct().sortedDescending()
            DataBundle(entries, cols, colsById, years, people, bibleMods, display)
        },
        combine(
            repository.readingStatesMapFlow,
            settingsRepo.folderSyncConfigFlow,
            repository.attachmentsFlow,
            repository.prayersFlow,
            combine(repository.commentaryModulesFlow, repository.dictionaryModulesFlow) { c, d -> c to d }
        ) { rs, fldCfg, atts, prayers, resPair ->
            SyncBundle(rs, fldCfg, atts, prayers, resPair.first, resPair.second)
        },
        localState,
        readyFlow
    ) { data, sync, local, ready ->
        SanctuaryUiState(
            isLoading = !ready,
            entries = data.entries,
            collections = data.collections,
            collectionsById = data.collectionsById,
            availableYears = data.availableYears,
            people = data.people,
            prayers = sync.prayers,
            bibleModules = data.bibleModules,
            commentaryModules = sync.commentaryModules,
            dictionaryModules = sync.dictionaryModules,
            biblePassagesCount = data.bibleModules.size,
            readingStates = sync.readingStates,
            attachments = sync.attachments,
            display = data.display,
            backStack = local.backStack,
            searchQueriesByScope = local.searchQueriesByScope,
            filtersByScope = local.filtersByScope,
            activeFilterScopeKey = local.activeFilterScopeKey,
            activeVersePopover = local.activeVersePopover,
            activeStrongPopover = local.activeStrongPopover,
            versePopoverFontSizeSp = local.versePopoverFontSizeSp,
            showImportExportSheet = local.showImportExportSheet,
            showSyncModal = local.showSyncModal,
            folderSyncConfig = sync.folderSyncConfig,
            isZenMode = local.isZenMode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SanctuaryUiState()
    )

    private data class DataBundle(
        val entries: List<JournalEntry>,
        val collections: List<CollectionItem>,
        val collectionsById: Map<String, CollectionItem>,
        val availableYears: List<String>,
        val people: List<PersonItem>,
        val bibleModules: List<SqliteBibleModule>,
        val display: DisplaySettings
    )

    private data class SyncBundle(
        val readingStates: Map<String, EntryReadingState>,
        val folderSyncConfig: FolderSyncConfig,
        val attachments: List<EntryAttachment>,
        val prayers: List<PrayerItem>,
        val commentaryModules: List<SqliteCommentaryModule>,
        val dictionaryModules: List<SqliteDictionaryModule>
    )

    private fun scheduleMissingBibleIndexBuild() {
        viewModelScope.launch(Dispatchers.IO) {
            indexingMutex.withLock {
                runCatching { repository.indexMissingEntriesOnce() }
            }
        }
    }

    suspend fun loadFullEntry(entryId: String): JournalEntry? =
        repository.getFullEntryOnce(entryId)

    suspend fun searchEntriesFullText(query: String): Set<String> =
        repository.searchEntryIdsFullText(query)

    suspend fun searchEntriesAdvanced(query: String, targetKey: String): Map<String, Int> =
        repository.searchEntriesMatchingAdvanced(query, targetKey)

    init {
        repository.onStoreMutated = { reason, delayMs ->
            folderSyncManager.scheduleSync(delayMs = delayMs, reason = reason)
        }
        viewModelScope.launch {
            runCatching { repository.ensureSeeded() }
            readyFlow.value = true
            // Full-Markdown: erster H1 ist der Titel – bestehende Einträge im Hintergrund angleichen
            // (blockiert den App-Start nicht)
            launch(Dispatchers.IO) {
                runCatching { repository.migrateMarkdownTitlesOnce() }
            }
            folderSyncManager.startWatchingIfConfigured()
            runCatching {
                val cfg = settingsRepo.getFolderSyncConfigOnce()
                com.example.sync.FolderSyncScheduler.syncPeriodicRegistration(
                    getApplication(),
                    enabled = cfg.enabled,
                    configured = cfg.isConfigured
                )
            }
            scheduleMissingBibleIndexBuild()
        }
    }

    override fun onCleared() {
        super.onCleared()
        aiStreamJob?.cancel()
        folderSyncManager.stopWatching()
    }

    // -------------------------------------------------------------------------
    // Navigation
    // -------------------------------------------------------------------------
    fun selectPrimaryTab(tab: PrimaryTab) {
        val dest = when (tab) {
            PrimaryTab.HOME -> NavDestination.Home
            PrimaryTab.EBOOKS -> NavDestination.EbookLibrary
            PrimaryTab.AI_TEACHER -> NavDestination.AiTeacher
            PrimaryTab.DREAMS -> NavDestination.Section(DomainType.TRAUM)
            PrimaryTab.SERMONS -> NavDestination.Section(DomainType.PREDIGT)
            PrimaryTab.VISIONS -> NavDestination.Section(DomainType.GESICHT)
            PrimaryTab.JOURNAL -> NavDestination.Section(DomainType.JOURNAL)
        }
        stopPulpitMode()
        localState.update { state ->
            val updatedFilters = if (tab == PrimaryTab.JOURNAL) {
                val jScope = PageScopeKey.forDomain(DomainType.JOURNAL)
                val cur = state.filtersByScope[jScope] ?: EntryFilterState.defaultFor(DomainType.JOURNAL)
                state.filtersByScope + (jScope to cur.copy(collectionId = null))
            } else state.filtersByScope
            val updatedQueries = if (tab == PrimaryTab.JOURNAL) {
                state.searchQueriesByScope + (PageScopeKey.forDomain(DomainType.JOURNAL) to "")
            } else state.searchQueriesByScope
            state.copy(
                backStack = listOf(dest),
                activeFilterScopeKey = null,
                activeVersePopover = null,
                activeStrongPopover = null,
                isZenMode = false,
                filtersByScope = updatedFilters,
                searchQueriesByScope = updatedQueries
            )
        }
    }

    fun navigateTo(dest: NavDestination) {
        if (dest !is NavDestination.Reader) stopPulpitMode()
        localState.update { state ->
            val current = state.backStack.lastOrNull()
            if (current == dest) state
            else {
                val resetJournalOverview = dest is NavDestination.Section && dest.domain == DomainType.JOURNAL
                val updatedFilters = if (resetJournalOverview) {
                    val jScope = PageScopeKey.forDomain(DomainType.JOURNAL)
                    val cur = state.filtersByScope[jScope] ?: EntryFilterState.defaultFor(DomainType.JOURNAL)
                    state.filtersByScope + (jScope to cur.copy(collectionId = null))
                } else state.filtersByScope
                val updatedQueries = if (resetJournalOverview) {
                    state.searchQueriesByScope + (PageScopeKey.forDomain(DomainType.JOURNAL) to "")
                } else state.searchQueriesByScope
                state.copy(
                    backStack = state.backStack + dest,
                    isZenMode = if (dest is NavDestination.Reader) state.isZenMode else false,
                    filtersByScope = updatedFilters,
                    searchQueriesByScope = updatedQueries
                )
            }
        }
    }

    fun replaceTop(dest: NavDestination) {
        localState.update { state ->
            val dropped = if (state.backStack.size > 1) state.backStack.dropLast(1) else emptyList()
            state.copy(backStack = dropped + dest)
        }
    }

    fun navigateBack(): Boolean {
        if (localState.value.isZenMode) {
            localState.update { it.copy(isZenMode = false) }
            return true
        }
        val stack = localState.value.backStack
        if (stack.size <= 1) return false
        stopPulpitMode()
        localState.update { it.copy(backStack = it.backStack.dropLast(1), isZenMode = false) }
        return true
    }

    fun openBibleRef(ref: BibleRef) {
        val canonicalBook = BibleParser.resolveBookName(ref.book) ?: ref.book
        val dest = NavDestination.BibleReader(
            bookName = canonicalBook,
            chapter = ref.chapter ?: 1,
            highlightVerse = ref.verseStart,
            openVerseDetail = ref.verseStart != null
        )
        stopPulpitMode()
        localState.update { state ->
            val current = state.backStack.lastOrNull()
            val updatedStack = if (current == dest) state.backStack else state.backStack + dest
            state.copy(
                backStack = updatedStack,
                activeVersePopover = null,
                isZenMode = false
            )
        }
    }

    fun handleWidgetIntent(intent: Intent?) {
        val route = intent?.getStringExtra(com.example.widget.WidgetDeepLinks.EXTRA_ROUTE) ?: return
        intent.removeExtra(com.example.widget.WidgetDeepLinks.EXTRA_ROUTE)
        stopPulpitMode()
        when (route) {
            com.example.widget.WidgetDeepLinks.ROUTE_OPEN_ENTRY -> {
                val entryId = intent.getStringExtra(com.example.widget.WidgetDeepLinks.EXTRA_ENTRY_ID)
                if (!entryId.isNullOrBlank()) {
                    localState.update {
                        it.copy(
                            backStack = listOf(NavDestination.Home, NavDestination.Reader(entryId)),
                            isZenMode = false,
                            activeVersePopover = null
                        )
                    }
                }
            }
            com.example.widget.WidgetDeepLinks.ROUTE_NEW_ENTRY -> {
                val dom = DomainType.fromId(
                    intent.getStringExtra(com.example.widget.WidgetDeepLinks.EXTRA_DOMAIN_ID)
                )
                localState.update {
                    it.copy(
                        backStack = listOf(NavDestination.Home, NavDestination.Editor(initialDomain = dom)),
                        isZenMode = false,
                        activeVersePopover = null
                    )
                }
            }
            com.example.widget.WidgetDeepLinks.ROUTE_BIBLE_REF -> {
                val book = intent.getStringExtra(com.example.widget.WidgetDeepLinks.EXTRA_BIBLE_BOOK).orEmpty()
                val chapter = intent.getIntExtra(com.example.widget.WidgetDeepLinks.EXTRA_BIBLE_CHAPTER, 0)
                val verse = intent.getIntExtra(com.example.widget.WidgetDeepLinks.EXTRA_BIBLE_VERSE, 0)
                if (book.isNotBlank() && chapter > 0) {
                    val canonical = BibleParser.resolveBookName(book) ?: book
                    val target = NavDestination.BibleReader(
                        bookName = canonical,
                        chapter = chapter,
                        highlightVerse = verse.takeIf { it > 0 },
                        openVerseDetail = verse > 0
                    )
                    localState.update {
                        it.copy(
                            backStack = listOf(NavDestination.Home, target),
                            isZenMode = false,
                            activeVersePopover = null
                        )
                    }
                } else {
                    localState.update {
                        it.copy(
                            backStack = listOf(NavDestination.Home, NavDestination.BibleReader()),
                            isZenMode = false,
                            activeVersePopover = null
                        )
                    }
                }
            }
            com.example.widget.WidgetDeepLinks.ROUTE_BIBLE_EXPLORER -> {
                localState.update {
                    it.copy(
                        backStack = listOf(NavDestination.Home, NavDestination.BibleExplorer),
                        isZenMode = false,
                        activeVersePopover = null
                    )
                }
            }
            com.example.widget.WidgetDeepLinks.ROUTE_BIBLE_INDEX -> {
                localState.update {
                    it.copy(
                        backStack = listOf(NavDestination.Home, NavDestination.BibleReader()),
                        isZenMode = false,
                        activeVersePopover = null
                    )
                }
            }
            com.example.widget.WidgetDeepLinks.ROUTE_BOOKMARKS -> {
                localState.update {
                    it.copy(
                        backStack = listOf(NavDestination.Home, NavDestination.Bookmarks),
                        isZenMode = false,
                        activeVersePopover = null
                    )
                }
            }
            com.example.widget.WidgetDeepLinks.ROUTE_MEDIA -> {
                localState.update {
                    it.copy(
                        backStack = listOf(NavDestination.Home, NavDestination.MediaLibrary),
                        isZenMode = false,
                        activeVersePopover = null
                    )
                }
            }
            com.example.widget.WidgetDeepLinks.ROUTE_WIDGETS_HUB -> {
                localState.update {
                    it.copy(
                        backStack = listOf(NavDestination.Home, NavDestination.Setup, NavDestination.WidgetsHub),
                        isZenMode = false,
                        activeVersePopover = null
                    )
                }
            }
            com.example.widget.WidgetDeepLinks.ROUTE_HOME -> selectPrimaryTab(PrimaryTab.HOME)
        }
    }

    // -------------------------------------------------------------------------
    // Per-Page Isolated Search, Filter, Sort, View Mode & Modals
    // -------------------------------------------------------------------------
    fun setSearchQuery(scopeKey: String, q: String) {
        localState.update { state ->
            state.copy(searchQueriesByScope = state.searchQueriesByScope + (scopeKey to q))
        }
    }

    fun setFilterState(scopeKey: String, f: EntryFilterState) {
        localState.update { state ->
            state.copy(filtersByScope = state.filtersByScope + (scopeKey to f))
        }
    }

    fun resetFilterState(scopeKey: String, domain: DomainType? = null) {
        localState.update { state ->
            val base = EntryFilterState.defaultFor(domain)
            val keptCollection = if (domain == DomainType.JOURNAL) {
                (state.filtersByScope[scopeKey] ?: EntryFilterState.defaultFor(domain)).collectionId
            } else null
            state.copy(
                filtersByScope = state.filtersByScope + (scopeKey to base.copy(collectionId = keptCollection)),
                searchQueriesByScope = state.searchQueriesByScope + (scopeKey to "")
            )
        }
    }

    fun setPageViewMode(scopeKey: String, mode: LibraryViewMode) {
        updateDisplay { current ->
            current.copy(pageViewModes = current.pageViewModes + (scopeKey to mode))
        }
    }

    fun openFilterSheet(scopeKey: String) {
        localState.update { it.copy(activeFilterScopeKey = scopeKey) }
    }

    fun closeFilterSheet() {
        localState.update { it.copy(activeFilterScopeKey = null) }
    }

    fun setShowImportExportSheet(show: Boolean) {
        localState.update { it.copy(showImportExportSheet = show) }
    }

    fun setShowSyncModal(show: Boolean) {
        localState.update { it.copy(showSyncModal = show) }
    }

    fun setAppInForeground(inForeground: Boolean) {
        folderSyncManager.setAppInForeground(inForeground)
    }

    fun onAppForegrounded() {
        folderSyncManager.setAppInForeground(true)
    }

    // -------------------------------------------------------------------------
    // Live Folder Sync (Android SAF Dateimanager-Ordner)
    // -------------------------------------------------------------------------
    fun setFolderSyncTarget(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                folderSyncManager.setTargetFolder(uri)
            }.onSuccess { cfg ->
                com.example.sync.FolderSyncScheduler.syncPeriodicRegistration(
                    getApplication(),
                    enabled = cfg.enabled,
                    configured = cfg.isConfigured
                )
                postMessage("Ordner „${cfg.folderLabel}“ wird automatisch live synchronisiert")
            }.onFailure { err ->
                postMessage("Ordner konnte nicht verknüpft werden: ${err.localizedMessage ?: "Fehler"}")
            }
        }
    }

    fun setFolderSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setFolderSyncEnabled(enabled)
            val cfg = settingsRepo.getFolderSyncConfigOnce()
            com.example.sync.FolderSyncScheduler.syncPeriodicRegistration(
                getApplication(),
                enabled = enabled,
                configured = cfg.isConfigured
            )
            if (enabled) {
                folderSyncManager.startWatchingIfConfigured()
                folderSyncManager.scheduleSync(delayMs = 200L, reason = "enable")
                postMessage("Live-Ordner-Sync aktiviert")
            } else {
                folderSyncManager.stopWatching()
                postMessage("Ordner-Sync pausiert")
            }
        }
    }

    fun setFolderSyncBidirectional(bidirectional: Boolean) {
        viewModelScope.launch {
            settingsRepo.setFolderSyncBidirectional(bidirectional)
            if (bidirectional) {
                folderSyncManager.scheduleSync(delayMs = 300L, reason = "bidirectional")
            }
        }
    }

    fun forceFolderSyncNow() {
        viewModelScope.launch {
            val summary = folderSyncManager.syncNow(reason = "manual", forceFullVerify = true)
            postMessage("Ordner-Sync: $summary")
        }
    }

    fun disconnectFolderSync() {
        viewModelScope.launch {
            folderSyncManager.disconnectFolder()
            com.example.sync.FolderSyncScheduler.cancelPeriodic(getApplication())
            postMessage("Ordner-Verknüpfung getrennt")
        }
    }

    fun showVersePopover(ref: BibleRef?) {
        localState.update { it.copy(activeVersePopover = ref) }
    }

    fun showStrongPopover(
        code: String,
        preferredModuleFile: String? = null,
        preferStrongs: Boolean = true
    ) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        localState.update {
            it.copy(
                activeStrongPopover = StrongPopoverTarget(
                    code = clean,
                    preferredModuleFile = preferredModuleFile,
                    preferStrongs = preferStrongs
                )
            )
        }
    }

    fun dismissStrongPopover() {
        localState.update { it.copy(activeStrongPopover = null) }
    }

    fun setVersePopoverFontSize(sizeSp: Float) {
        localState.update { it.copy(versePopoverFontSizeSp = sizeSp.coerceIn(13f, 30f)) }
    }

    fun dismissSnackbar() {
        _snackbar.value = null
    }

    fun postMessage(message: String, actionLabel: String? = null, onUndo: (() -> Unit)? = null) {
        _snackbar.value = UndoEvent(message = message, actionLabel = actionLabel, onUndo = onUndo)
    }

    fun filterEntries(
        source: List<JournalEntry>,
        query: String,
        filter: EntryFilterState,
        fixedDomain: DomainType? = null,
        ftsMatchedIds: Set<String> = emptySet()
    ): List<JournalEntry> {
        val people = uiState.value.people
        val activeDomain = fixedDomain ?: filter.domain
        val q = query.trim().lowercase()
        val selectedPerson = filter.personId?.let { pid -> people.firstOrNull { it.id == pid } }

        val filtered = source.filter { e ->
            val matchesDomain = when {
                fixedDomain == DomainType.GESICHT -> when (filter.domain) {
                    DomainType.GESICHT -> e.domain == DomainType.GESICHT
                    DomainType.EINDRUCK -> e.domain == DomainType.EINDRUCK
                    else -> e.domain == DomainType.GESICHT || e.domain == DomainType.EINDRUCK
                }
                activeDomain != null -> e.domain == activeDomain
                else -> true
            }
            if (!matchesDomain) return@filter false
            if (filter.status != null && e.domain == DomainType.PREDIGT && e.status != filter.status) {
                return@filter false
            }
            if (filter.pinnedOnly && !e.pinned) return@filter false
            if (filter.year != null && !e.date.startsWith(filter.year)) return@filter false
            if (filter.month != null && extractEntryMonthKey(e) != filter.month) return@filter false
            if (filter.collectionId != null && (activeDomain == DomainType.JOURNAL || activeDomain == null)) {
                if (filter.collectionId == EntryFilterState.UNASSIGNED_COLLECTION_ID) {
                    if (!e.collectionId.isNullOrBlank()) return@filter false
                } else if (e.collectionId != filter.collectionId) {
                    return@filter false
                }
            }
            if (filter.durationBucket != null && !filter.durationBucket.matches(e.targetMinutes)) {
                return@filter false
            }
            if (filter.noteScope != null && e.noteType != filter.noteScope) return@filter false
            if (filter.hasBibleRef != null && hasEntryBibleAnchor(e) != filter.hasBibleRef) {
                return@filter false
            }
            if (filter.testament != null || filter.bibleBook != null) {
                val book = extractCanonicalBibleBook(e)
                if (filter.bibleBook != null && book != filter.bibleBook && !BibleParser.matchesBook(e, filter.bibleBook)) {
                    return@filter false
                }
                if (filter.testament != null) {
                    val bookTestament = book?.let { BibleParser.BOOK_BY_NAME[it]?.testament }
                    if (bookTestament != filter.testament) return@filter false
                }
            }
            if (selectedPerson != null) {
                val entryPeople = PersonMatcher.extractEntryPeople(e, people)
                if (entryPeople.none { it.id == selectedPerson.id }) return@filter false
            }
            if (q.isNotEmpty()) {
                val allowBible = e.domain == DomainType.BIBELNOTIZ ||
                    e.domain == DomainType.GESICHT ||
                    e.domain == DomainType.EINDRUCK
                val colName = if (e.domain == DomainType.JOURNAL) {
                    e.collectionId?.let { uiState.value.collectionsById[it]?.name }
                } else null
                val resolvedQueryBook = if (allowBible) {
                    BibleParser.resolveBookName(q) ?: BibleParser.parseSingleRef(q)?.book
                } else null
                val matched = e.id in ftsMatchedIds ||
                    e.title.contains(q, ignoreCase = true) ||
                    e.date.contains(q, ignoreCase = true) ||
                    (allowBible && e.primaryText.contains(q, ignoreCase = true)) ||
                    (allowBible && BibleParser.formatDisplayRef(e.bibleRef, e.primaryText).contains(q, ignoreCase = true)) ||
                    (allowBible && e.bibleRef?.book?.contains(q, ignoreCase = true) == true) ||
                    (allowBible && e.bibleRef?.label?.contains(q, ignoreCase = true) == true) ||
                    (allowBible && resolvedQueryBook != null && BibleParser.matchesBook(e, resolvedQueryBook)) ||
                    (colName?.contains(q, ignoreCase = true) == true) ||
                    e.content.contains(q, ignoreCase = true)
                if (!matched) return@filter false
            }
            true
        }

        fun statusRank(status: EntryStatus, domain: DomainType?): Int = when (domain) {
            DomainType.PREDIGT -> when (status) {
                EntryStatus.BEREIT -> 0
                EntryStatus.ENTWURF -> 1
                EntryStatus.GEHALTEN -> 2
                EntryStatus.ARCHIVIERT -> 3
                else -> 4
            }
            else -> status.ordinal
        }

        return when (filter.sortBy) {
            SortOption.DATE_DESC -> filtered.sortedWith(
                compareByDescending<JournalEntry> { it.pinned }
                    .thenByDescending { it.date }
                    .thenByDescending { it.updated }
            )
            SortOption.DATE_ASC -> filtered.sortedWith(
                compareByDescending<JournalEntry> { it.pinned }
                    .thenBy { it.date.ifBlank { "9999-99-99" } }
                    .thenBy { it.created }
            )
            SortOption.UPDATED_DESC -> filtered.sortedWith(
                compareByDescending<JournalEntry> { it.updated }
                    .thenByDescending { it.date }
            )
            SortOption.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            SortOption.DURATION_ASC -> filtered.sortedWith(
                compareBy<JournalEntry> { if (it.targetMinutes <= 0) Int.MAX_VALUE else it.targetMinutes }
                    .thenByDescending { it.date }
            )
            SortOption.DURATION_DESC -> filtered.sortedWith(
                compareByDescending<JournalEntry> { it.targetMinutes }
                    .thenByDescending { it.date }
            )
            SortOption.STATUS_ORDER -> filtered.sortedWith(
                compareBy<JournalEntry> { statusRank(it.status, activeDomain ?: it.domain) }
                    .thenByDescending { it.pinned }
                    .thenByDescending { it.date }
            )
            SortOption.BIBLE_CANON_ASC -> filtered.sortedWith { a, b ->
                val ra = BibleParser.getEntryPrimaryOrFirstRef(a)
                val rb = BibleParser.getEntryPrimaryOrFirstRef(b)
                val cmp = when {
                    ra == null && rb == null -> 0
                    ra == null -> 1
                    rb == null -> -1
                    else -> BibleParser.compareRefs(ra, rb)
                }
                if (cmp != 0) cmp else b.date.compareTo(a.date)
            }
        }
    }

    // -------------------------------------------------------------------------
    // CRUD Operations (with Undo)
    // -------------------------------------------------------------------------
    fun togglePin(entry: JournalEntry) {
        viewModelScope.launch {
            repository.togglePinEntry(entry.id)
        }
    }

    fun toggleChecklistInEntry(entry: JournalEntry, checklistIndex: Int) {
        viewModelScope.launch {
            val fullEntry = if (entry.isContentDeferred) {
                repository.getFullEntryOnce(entry.id) ?: entry
            } else entry
            val updatedContent = MarkdownParser.toggleChecklistItem(fullEntry.content, checklistIndex)
            if (updatedContent != fullEntry.content) {
                repository.saveEntry(fullEntry.copy(content = updatedContent))
            }
        }
    }

    fun saveEntry(entry: JournalEntry, openAfterSave: Boolean = true) {
        viewModelScope.launch {
            val saved = repository.saveEntry(entry)
            postMessage("Eintrag gespeichert")
            if (openAfterSave) {
                replaceTop(NavDestination.Reader(saved.id))
            }
        }
    }

    fun deleteEntry(entry: JournalEntry) {
        viewModelScope.launch {
            val fullEntry = if (entry.isContentDeferred) {
                repository.getFullEntryOnce(entry.id) ?: entry
            } else entry
            val entryAttachments = repository.getAttachmentsForEntryOnce(fullEntry.id)
            repository.deleteEntry(fullEntry.id)
            if ((uiState.value.currentDestination as? NavDestination.Reader)?.entryId == fullEntry.id) {
                navigateBack()
            }
            postMessage(
                message = "„${fullEntry.title.ifBlank { "Eintrag" }}“ gelöscht",
                actionLabel = "Rückgängig"
            ) {
                viewModelScope.launch {
                    repository.restoreEntry(fullEntry)
                    repository.restoreAttachments(entryAttachments)
                }
            }
        }
    }

    fun attachUrisToEntry(
        entryId: String,
        domain: DomainType,
        entryDate: String,
        uris: List<Uri>
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                repository.addAttachmentsFromUris(
                    entryId = entryId,
                    domain = domain,
                    entryDate = entryDate,
                    uris = uris
                )
            }.onSuccess { added ->
                if (added.isNotEmpty()) {
                    val label = if (added.size == 1) "„${added.first().fileName}“ angehängt" else "${added.size} Anhänge hinzugefügt"
                    postMessage(label)
                }
            }.onFailure { err ->
                postMessage("Anhang fehlgeschlagen: ${err.localizedMessage ?: "Unbekannter Fehler"}")
            }
        }
    }

    fun deleteAttachment(attachment: EntryAttachment) {
        viewModelScope.launch {
            repository.deleteAttachment(attachment)
            postMessage("Anhang „${attachment.fileName}“ gelöscht")
        }
    }

    fun renameAttachment(attachment: EntryAttachment, newName: String) {
        viewModelScope.launch {
            val updated = repository.renameAttachment(attachment.id, newName)
            if (updated != null) {
                postMessage("Umbenannt in „${updated.fileName}“")
            }
        }
    }

    fun exportAttachmentToUri(destUri: Uri, attachment: EntryAttachment) {
        viewModelScope.launch {
            runCatching {
                val bytes = repository.attachmentStorage.exportAttachmentToUri(attachment, destUri)
                AttachmentStorageManager.formatFileSize(bytes)
            }.onSuccess { sizeLabel ->
                postMessage("Gespeichert: ${attachment.fileName} ($sizeLabel)")
            }.onFailure { err ->
                postMessage("Speichern fehlgeschlagen: ${err.localizedMessage ?: "Fehler"}")
            }
        }
    }

    fun discardUnsavedDraftAttachments(entryId: String) {
        viewModelScope.launch {
            repository.deleteAttachmentsForEntryPermanent(entryId)
        }
    }

    fun savePerson(item: PersonItem) {
        viewModelScope.launch {
            repository.savePerson(item)
            postMessage("Person „${item.name}“ gespeichert")
        }
    }

    fun deletePerson(item: PersonItem) {
        viewModelScope.launch {
            repository.deletePerson(item.id)
            if ((uiState.value.currentDestination as? NavDestination.PersonDetail)?.personId == item.id) {
                navigateBack()
            }
            postMessage("Person „${item.name}“ gelöscht", "Rückgängig") {
                viewModelScope.launch {
                    repository.restorePerson(item)
                }
            }
        }
    }

    fun updateEbookOrganization(entry: JournalEntry, collectionId: String?, author: String) {
        viewModelScope.launch {
            val fullEntry = if (entry.isContentDeferred) {
                repository.getFullEntryOnce(entry.id) ?: entry
            } else entry
            val updated = fullEntry.copy(
                collectionId = collectionId?.takeIf { it.isNotBlank() },
                subtitle = author.trim()
            )
            repository.saveEntry(updated)
            postMessage("eBook „${updated.title.ifBlank { "Ohne Titel" }}“ aktualisiert")
        }
    }

    fun saveCollection(item: CollectionItem) {
        viewModelScope.launch {
            repository.saveCollection(item)
            val label = if (item.isEbookFolder) "eBook-Ordner" else "Unter-Journal"
            postMessage("$label „${item.name}“ gespeichert")
        }
    }

    fun deleteCollection(item: CollectionItem) {
        viewModelScope.launch {
            val affected = uiState.value.entries.filter { it.collectionId == item.id }
            repository.deleteCollection(item.id)
            val journalScope = PageScopeKey.forDomain(DomainType.JOURNAL)
            val curFilter = uiState.value.filterFor(journalScope, DomainType.JOURNAL)
            if (curFilter.collectionId == item.id) {
                setFilterState(journalScope, curFilter.copy(collectionId = null))
            }
            val label = if (item.isEbookFolder) "eBook-Ordner" else "Unter-Journal"
            postMessage(
                message = "$label „${item.name}“ gelöscht",
                actionLabel = "Rückgängig"
            ) {
                viewModelScope.launch {
                    repository.restoreCollection(item, affected)
                }
            }
        }
    }

    private fun onLocalDisplayChanged(
        reason: String
    ) {
        folderSyncManager.scheduleSync(delayMs = 900L, reason = reason)
        com.example.widget.SanctuaryWidgetUpdater.scheduleUpdateAll(getApplication(), delayMs = 700L)
    }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                settingsRepo.importCustomFont(uri)
            }.onSuccess { item ->
                onLocalDisplayChanged("import_font")
                postMessage("Schriftart „${item.name}“ hinzugefügt")
            }.onFailure { err ->
                postMessage(err.localizedMessage ?: "Schriftart konnte nicht importiert werden")
            }
        }
    }

    fun deleteCustomFont(font: CustomFontItem) {
        viewModelScope.launch {
            runCatching {
                settingsRepo.deleteCustomFont(font)
            }.onSuccess {
                onLocalDisplayChanged("delete_font")
                postMessage("Schriftart „${font.name}“ entfernt")
            }.onFailure { err ->
                postMessage(err.localizedMessage ?: "Schriftart konnte nicht entfernt werden")
            }
        }
    }

    // -------------------------------------------------------------------------
    // Display Settings, Theme & Reading State (Bookmarks / Highlights / Zen)
    // -------------------------------------------------------------------------
    fun toggleTheme() {
        viewModelScope.launch {
            repository.settings.updateSettings { it.copy(themeMode = it.themeMode.next()) }
            onLocalDisplayChanged("theme_mode")
        }
    }

    fun toggleZenMode() {
        localState.update { it.copy(isZenMode = !it.isZenMode) }
    }

    fun updateDisplay(transform: (DisplaySettings) -> DisplaySettings) {
        viewModelScope.launch {
            repository.settings.updateSettings(transform = transform)
            onLocalDisplayChanged("display_settings")
        }
    }

    fun resetDisplayDefaults() {
        viewModelScope.launch {
            repository.settings.resetDisplayDefaults()
            onLocalDisplayChanged("reset_display")
            postMessage("Darstellung auf Standard zurückgesetzt")
        }
    }

    fun saveReadingProgress(entryId: String, progress: Float, chapterIndex: Int, chapterTitle: String) {
        viewModelScope.launch {
            repository.saveReadingProgress(entryId, progress, chapterIndex, chapterTitle)
            com.example.widget.SanctuaryWidgetUpdater.scheduleUpdateAll(getApplication(), delayMs = 1200L)
        }
    }

    fun addBookmark(
        entryId: String,
        chapterIndex: Int,
        progress: Float,
        chapterTitle: String,
        snippet: String,
        label: String = "",
        note: String = "",
        category: String = BookmarkCategory.GENERAL.id,
        pinned: Boolean = false
    ) {
        viewModelScope.launch {
            repository.addBookmark(
                entryId = entryId,
                chapterIndex = chapterIndex,
                progress = progress,
                chapterTitle = chapterTitle,
                snippet = snippet,
                label = label,
                note = note,
                category = category,
                pinned = pinned
            )
            postMessage("Lesezeichen gesetzt")
        }
    }

    fun updateBookmark(entryId: String, bookmark: ReadingBookmark) {
        viewModelScope.launch {
            repository.updateBookmark(entryId, bookmark)
            postMessage("Lesezeichen aktualisiert")
        }
    }

    fun toggleBookmarkPinned(entryId: String, bookmarkId: String) {
        viewModelScope.launch {
            repository.toggleBookmarkPinned(entryId, bookmarkId)
        }
    }

    fun removeBookmark(entryId: String, bookmark: ReadingBookmark) {
        viewModelScope.launch {
            repository.removeBookmark(entryId, bookmark.id)
            postMessage("Lesezeichen entfernt")
        }
    }

    fun addHighlight(
        entryId: String,
        chapterIndex: Int,
        text: String,
        colorHex: String,
        note: String = "",
        tags: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            repository.addHighlight(entryId, chapterIndex, text, colorHex, note, tags)
            postMessage("Textstelle markiert")
        }
    }

    fun updateHighlight(entryId: String, highlight: TextHighlight, feedbackMessage: String? = null) {
        viewModelScope.launch {
            repository.updateHighlight(entryId, highlight)
            if (!feedbackMessage.isNullOrBlank()) {
                postMessage(feedbackMessage)
            }
        }
    }

    fun removeHighlight(entryId: String, highlight: TextHighlight) {
        viewModelScope.launch {
            repository.removeHighlight(entryId, highlight.id)
            postMessage("Markierung entfernt")
        }
    }

    fun saveQuoteToJournal(
        quote: String,
        attribution: String,
        note: String = "",
        tags: List<String> = emptyList(),
        chapterTitle: String = "",
        openAfterSave: Boolean = false
    ) {
        val cleanQuote = quote.trim()
        if (cleanQuote.isBlank()) return
        viewModelScope.launch {
            val cleanAttribution = attribution.trim()
            val cleanNote = note.trim()
            val titleBase = cleanAttribution.ifBlank {
                cleanQuote.take(48).trimEnd('.', ',', ';', ':')
            }
            val entryTitle = "Zitat · $titleBase".take(96)
            val mdContent = buildString {
                append("> »").append(cleanQuote.trim('»', '«', '„', '“', '"')).append("«\n")
                if (cleanAttribution.isNotBlank()) {
                    append(">\n> — *").append(cleanAttribution).append("*")
                    if (chapterTitle.isNotBlank() && !cleanAttribution.contains(chapterTitle, ignoreCase = true)) {
                        append(" (").append(chapterTitle).append(")")
                    }
                    append("\n")
                }
                if (cleanNote.isNotBlank()) {
                    append("\n### Eigene Gedanken\n\n").append(cleanNote).append("\n")
                }
            }
            val mergedTags = (listOf("Zitat") + tags)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            val newEntry = JournalEntry(
                id = "e-${System.currentTimeMillis()}-${java.util.UUID.randomUUID().toString().take(6)}",
                domain = DomainType.JOURNAL,
                status = EntryStatus.OFFEN,
                date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()),
                title = entryTitle,
                subtitle = cleanAttribution,
                essence = cleanQuote.take(160),
                tags = mergedTags,
                content = mdContent
            )
            val saved = repository.saveEntry(newEntry)
            postMessage("Zitat ins Journal übernommen")
            if (openAfterSave) {
                navigateTo(NavDestination.Reader(saved.id))
            }
        }
    }

    fun resetReadingProgress(entryId: String) {
        viewModelScope.launch {
            repository.resetReadingProgress(entryId)
            postMessage("Leseposition zurückgesetzt")
        }
    }

    // -------------------------------------------------------------------------
    // Pulpit Mode & Timer (isolated StateFlow -> 0 root recompositions per second!)
    // -------------------------------------------------------------------------
    fun togglePulpitMode() {
        val current = _pulpitTimer.value
        if (current.isActive) {
            stopPulpitMode()
        } else {
            _pulpitTimer.value = PulpitTimerState(isActive = true, isRunning = false, elapsedSeconds = 0)
        }
    }

    fun stopPulpitMode() {
        timerJob?.cancel()
        timerJob = null
        if (_pulpitTimer.value.isActive || _pulpitTimer.value.isRunning || _pulpitTimer.value.elapsedSeconds != 0) {
            _pulpitTimer.value = PulpitTimerState(isActive = false, isRunning = false, elapsedSeconds = 0)
        }
    }

    fun togglePulpitTimerRunning() {
        val t = _pulpitTimer.value
        if (t.isRunning) {
            timerJob?.cancel()
            timerJob = null
            _pulpitTimer.value = t.copy(isRunning = false)
        } else {
            _pulpitTimer.value = t.copy(isRunning = true)
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (isActive) {
                    delay(1000L)
                    _pulpitTimer.update { st -> st.copy(elapsedSeconds = st.elapsedSeconds + 1) }
                }
            }
        }
    }

    fun resetPulpitTimer() {
        timerJob?.cancel()
        timerJob = null
        _pulpitTimer.update { it.copy(isRunning = false, elapsedSeconds = 0) }
    }

    // -------------------------------------------------------------------------
    // Bible Lookup & Bible Reader (direct SQLite3 files in Bibel/)
    // -------------------------------------------------------------------------
    fun openBibleReader(
        bookName: String? = null,
        chapter: Int? = null,
        highlightVerse: Int? = null,
        openVerseDetail: Boolean = false
    ) {
        val canonical = bookName?.let { BibleParser.resolveBookName(it) ?: it }
        navigateTo(
            NavDestination.BibleReader(
                bookName = canonical,
                chapter = chapter,
                highlightVerse = highlightVerse,
                openVerseDetail = openVerseDetail
            )
        )
    }

    fun saveBibleReaderPosition(pos: BibleReaderPosition) {
        val canonicalBook = BibleParser.resolveBookName(pos.bookName) ?: pos.bookName.ifBlank { "Johannes" }
        val normalized = pos.copy(
            bookName = canonicalBook,
            chapter = pos.chapter.coerceAtLeast(1),
            verse = pos.verse.coerceAtLeast(1),
            scrollIndex = pos.scrollIndex.coerceAtLeast(0),
            scrollOffset = pos.scrollOffset.coerceAtLeast(0)
        )
        if (_savedBiblePosition.value == normalized) return
        _savedBiblePosition.value = normalized
        // Synchronous SharedPreferences write so even immediate app kill / back-press preserves exact position
        settingsRepo.saveLastBiblePositionSync(normalized)
        biblePosSaveJob?.cancel()
        biblePosSaveJob = viewModelScope.launch {
            settingsRepo.saveLastBiblePosition(normalized)
        }
    }

    fun updateTopBibleReaderSnapshot(
        bookName: String,
        chapter: Int,
        selectedVerse: Int?,
        openVerseDetail: Boolean,
        verseDetailTab: String?,
        focusedCommentaryModuleFile: String?
    ) {
        val canonical = BibleParser.resolveBookName(bookName) ?: bookName
        val cur = _savedBiblePosition.value
        val sameChapter = cur.bookName.equals(canonical, ignoreCase = true) && cur.chapter == chapter
        saveBibleReaderPosition(
            cur.copy(
                bookName = canonical,
                chapter = chapter,
                verse = selectedVerse ?: if (sameChapter) cur.verse else 1,
                scrollIndex = if (sameChapter) cur.scrollIndex else 0,
                scrollOffset = if (sameChapter) cur.scrollOffset else 0,
                selectedVerse = selectedVerse
            )
        )
        localState.update { state ->
            val top = state.backStack.lastOrNull()
            if (top !is NavDestination.BibleReader) state
            else state.copy(
                backStack = state.backStack.dropLast(1) + top.copy(
                    bookName = canonical,
                    chapter = chapter,
                    highlightVerse = selectedVerse,
                    openVerseDetail = openVerseDetail,
                    verseDetailTab = verseDetailTab,
                    focusedCommentaryModuleFile = focusedCommentaryModuleFile
                )
            )
        }
    }

    fun selectBibleModule(fileName: String) {
        viewModelScope.launch {
            repository.selectActiveBible(fileName)
            val chosen = uiState.value.bibleModules.firstOrNull { it.fileName.equals(fileName, ignoreCase = true) }
            if (chosen != null) {
                postMessage("Bibel gewechselt: ${chosen.shortBadge}")
            }
        }
    }

    fun deleteBibleModule(fileName: String) {
        viewModelScope.launch {
            val label = uiState.value.bibleModules
                .firstOrNull { it.fileName.equals(fileName, ignoreCase = true) }
                ?.shortBadge
                ?: fileName.substringBeforeLast('.')
            val ok = repository.deleteBibleModule(fileName)
            if (ok) postMessage("Bibel „$label“ entfernt")
        }
    }

    fun refreshBibleLibrary() {
        viewModelScope.launch {
            val mods = repository.refreshBibleLibrary()
            if (uiState.value.folderSyncConfig.enabled) {
                folderSyncManager.syncNow(forceFullVerify = false)
            }
            postMessage(
                if (mods.isEmpty()) "Keine .sqlite3-Bibel im Ordner Bibel gefunden"
                else "${mods.size} ${if (mods.size == 1) "Bibel" else "Bibeln"} verfügbar"
            )
        }
    }

    suspend fun lookupBible(ref: BibleRef): List<BibleVerseLine> =
        repository.lookupBiblePassageOnDemand(ref)

    suspend fun lookupBibleInModule(moduleFileName: String?, ref: BibleRef): List<BibleVerseLine> =
        repository.lookupBibleInModule(moduleFileName, ref)

    suspend fun loadBibleChapterVerses(
        bookName: String,
        chapter: Int
    ): List<BibleVerseLine> = repository.getBibleChapterOnDemand(bookName, chapter)

    suspend fun loadBibleChapterInModule(
        moduleFileName: String?,
        bookName: String,
        chapter: Int
    ): List<BibleVerseLine> = repository.getBibleChapterInModule(moduleFileName, bookName, chapter)

    suspend fun compareBibleRef(
        ref: BibleRef,
        excludeFileName: String? = null
    ): List<BibleComparisonItem> = repository.compareBibleRefAcrossModules(ref, excludeFileName)

    suspend fun searchBible(
        query: String,
        moduleFileName: String? = null,
        limit: Int = Int.MAX_VALUE
    ): List<BibleSearchHit> = repository.searchBibleVerses(query, moduleFileName, limit)

    suspend fun getAvailableBibleChapters(
        bookName: String,
        moduleFileName: String? = null
    ): List<Int> = repository.getAvailableBibleChapters(bookName, moduleFileName)

    suspend fun getAvailableBibleBookNumbers(
        moduleFileName: String? = null
    ): Set<Int> = repository.getAvailableBibleBookNumbers(moduleFileName)

    suspend fun countTotalBibleVerses(): Int =
        repository.countTotalBibleVersesOnce()

    /**
     * Opens [entry] in ReaderScreen and jumps directly to the exact passage where
     * [bookName]/[chapter]/[verse] (or the explicit [occurrence]) appears in the text.
     */
    fun openEntryAtBibleRef(
        entry: JournalEntry,
        contextIds: List<String>,
        bookName: String,
        chapter: Int? = null,
        verse: Int? = null,
        occurrence: BibleParser.BibleRefOccurrence? = null
    ) {
        viewModelScope.launch {
            val hit = occurrence ?: withContext(Dispatchers.Default) {
                val fullEntry = if (entry.isContentDeferred) {
                    repository.getFullEntryOnce(entry.id) ?: entry
                } else entry
                BibleParser.findFirstRefOccurrence(
                    entry = fullEntry,
                    bookName = bookName,
                    chapter = chapter,
                    verse = verse
                )
            }
            if (hit != null) {
                navigateTo(
                    NavDestination.Reader(
                        entryId = entry.id,
                        contextIds = contextIds,
                        targetChapterIndex = null,
                        targetProgress = hit.approximateProgress,
                        targetQuote = hit.snippet,
                        jumpNonce = System.nanoTime()
                    )
                )
            } else {
                navigateTo(NavDestination.Reader(entryId = entry.id, contextIds = contextIds))
            }
        }
    }

    // -------------------------------------------------------------------------
    // Bibleraten (Zufallsverse-Explorer aus der geladenen Bibel — on-demand!)
    // -------------------------------------------------------------------------
    suspend fun rollRandomBibleVerse(
        prefs: BibleExplorerPrefs,
        excludeRefLabel: String? = null
    ): BibleExplorerVerse? = repository.rollRandomBibleVerseOnDemand(prefs, excludeRefLabel)

    suspend fun findBibleExplorerVerse(
        bookName: String,
        chapter: Int,
        verse: Int
    ): BibleExplorerVerse? = withContext(Dispatchers.IO) {
        val canonical = BibleParser.resolveBookName(bookName) ?: bookName
        val bookInfo = BibleParser.BOOK_BY_NAME[canonical] ?: return@withContext null
        val line = repository.getBibleChapterOnDemand(canonical, chapter)
            .firstOrNull { it.verse == verse }
            ?: return@withContext null
        val cleanText = line.text.trim()
        if (cleanText.isEmpty()) return@withContext null
        BibleExplorerVerse(
            refLabel = "${bookInfo.name} $chapter,${line.verse}",
            bookName = bookInfo.name,
            myBibleNumber = bookInfo.myBibleNumber,
            testament = bookInfo.testament,
            chapter = chapter,
            verse = line.verse,
            text = cleanText
        )
    }

    fun updateBibleExplorerPrefs(transform: (BibleExplorerPrefs) -> BibleExplorerPrefs) {
        viewModelScope.launch {
            val current = bibleExplorerState.value
            val updated = current.copy(prefs = transform(current.prefs))
            settingsRepo.saveBibleExplorerState(updated)
            folderSyncManager.scheduleSync(delayMs = 1200L, reason = "bible_explorer_prefs")
        }
    }

    fun toggleBibleExplorerSaved(verse: BibleExplorerVerse) {
        viewModelScope.launch {
            val current = bibleExplorerState.value
            val exists = current.saved.any { it.refLabel == verse.refLabel }
            val nextSaved = if (exists) {
                current.saved.filterNot { it.refLabel == verse.refLabel }
            } else {
                val entry = BibleExplorerSavedVerse(
                    refLabel = verse.refLabel,
                    bookName = verse.bookName,
                    myBibleNumber = verse.myBibleNumber,
                    testament = verse.testament,
                    chapter = verse.chapter,
                    verse = verse.verse,
                    text = verse.text,
                    savedAt = System.currentTimeMillis()
                )
                listOf(entry) + current.saved.filterNot { it.refLabel == verse.refLabel }
            }
            settingsRepo.saveBibleExplorerState(current.copy(saved = nextSaved))
            folderSyncManager.scheduleSync(delayMs = 1200L, reason = "bible_explorer_saved")
            postMessage(if (exists) "Aus Merkliste entfernt" else "In Merkliste gespeichert")
        }
    }

    fun removeBibleExplorerSaved(refLabel: String) {
        viewModelScope.launch {
            val current = bibleExplorerState.value
            val nextSaved = current.saved.filterNot { it.refLabel == refLabel }
            settingsRepo.saveBibleExplorerState(current.copy(saved = nextSaved))
            folderSyncManager.scheduleSync(delayMs = 1200L, reason = "bible_explorer_saved")
            postMessage("Aus Merkliste entfernt")
        }
    }

    fun clearBibleExplorerSaved() {
        viewModelScope.launch {
            val current = bibleExplorerState.value
            settingsRepo.saveBibleExplorerState(current.copy(saved = emptyList()))
            folderSyncManager.scheduleSync(delayMs = 1200L, reason = "bible_explorer_saved")
            postMessage("Merkliste geleert")
        }
    }

    fun recordBibleExplorerSeen(verse: BibleExplorerVerse) {
        viewModelScope.launch {
            val current = bibleExplorerState.value
            val item = BibleExplorerSavedVerse(
                refLabel = verse.refLabel,
                bookName = verse.bookName,
                myBibleNumber = verse.myBibleNumber,
                testament = verse.testament,
                chapter = verse.chapter,
                verse = verse.verse,
                text = verse.text,
                savedAt = System.currentTimeMillis()
            )
            val nextSeen = (listOf(item) + current.seen.filterNot { it.refLabel == verse.refLabel }).take(50)
            settingsRepo.saveBibleExplorerState(current.copy(seen = nextSeen))
        }
    }

    // -------------------------------------------------------------------------
    // Native Import & Export
    // -------------------------------------------------------------------------
    fun exportJsonBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val (store, translation, passages) = repository.getSnapshotForExport()
                importExportManager.exportJsonBackup(uri, store, translation, passages, uiState.value.display)
            }.onSuccess {
                postMessage("JSON-Backup erfolgreich exportiert")
            }.onFailure { err ->
                postMessage("JSON-Export fehlgeschlagen: ${err.localizedMessage ?: "Unbekannter Fehler"}")
            }
        }
    }

    fun importJsonOrHtml(uri: Uri, mode: ImportMode) {
        viewModelScope.launch {
            runCatching {
                repository.importJsonOrHtml(uri, mode)
            }.onSuccess { res ->
                scheduleMissingBibleIndexBuild()
                postMessage(res.summary)
            }.onFailure { err ->
                postMessage("Import fehlgeschlagen: ${err.localizedMessage ?: "Ungültiges Dateiformat"}")
            }
        }
    }

    fun importSqliteBible(uri: Uri, mode: ImportMode) {
        viewModelScope.launch {
            runCatching {
                repository.importSqliteBible(uri, mode)
            }.onSuccess { res ->
                postMessage(res.summary)
            }.onFailure { err ->
                postMessage("Bibel-Import fehlgeschlagen: ${err.localizedMessage ?: "Ungültige SQLite-Datei"}")
            }
        }
    }

    fun importMarkdownFiles(uris: List<Uri>, forceEbook: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            if (uris.size >= 5) {
                postMessage("Importiere ${uris.size} Dateien…")
            }
            runCatching {
                repository.importMarkdownFiles(uris, forceEbook = forceEbook)
            }.onSuccess { res ->
                postMessage(res.summary)
                if (res.entriesCount > 0) {
                    scheduleMissingBibleIndexBuild()
                }
            }.onFailure { err ->
                postMessage("Markdown-Import fehlgeschlagen: ${err.localizedMessage ?: "Fehler"}")
            }
        }
    }

    fun exportEntryMarkdown(uri: Uri, entry: JournalEntry) {
        viewModelScope.launch {
            runCatching {
                val fullEntry = if (entry.isContentDeferred) {
                    repository.getFullEntryOnce(entry.id) ?: entry
                } else entry
                importExportManager.exportEntryToMarkdown(uri, fullEntry)
            }.onSuccess {
                postMessage("Markdown-Datei (.md) erfolgreich gespeichert")
            }.onFailure { err ->
                postMessage("Markdown-Export fehlgeschlagen: ${err.localizedMessage ?: "Fehler"}")
            }
        }
    }

    fun exportEntryPng(uri: Uri, entry: JournalEntry) {
        viewModelScope.launch {
            runCatching {
                val fullEntry = if (entry.isContentDeferred) {
                    repository.getFullEntryOnce(entry.id) ?: entry
                } else entry
                val colName = fullEntry.collectionId?.let { uiState.value.collectionsById[it]?.name }
                importExportManager.exportEntryToPng(
                    uri,
                    fullEntry,
                    colName,
                    uiState.value.display,
                    uiState.value.people
                )
            }.onSuccess {
                postMessage("PNG-Bild erfolgreich gespeichert")
            }.onFailure { err ->
                postMessage("PNG-Export fehlgeschlagen: ${err.localizedMessage ?: "Fehler"}")
            }
        }
    }

    // -------------------------------------------------------------------------
    // KI-Bibellehrer (DeepSeek API + Persistent Chat History + Entry Export)
    // -------------------------------------------------------------------------
    private fun broadcastAiSession() {
        folderSyncManager.scheduleSync(delayMs = 1500L, reason = "ai_session")
    }

    fun selectAiPreset(presetId: String) {
        val current = aiUiState.value.settings
        val preset = current.presetById(presetId)
        val savedPromptForMode = current.promptForPreset(preset.id)
        val updated = current.copy(
            presetId = preset.id,
            customSystemPrompt = savedPromptForMode
        )
        saveAiTeacherSettings(updated)
    }

    fun saveAiTeacherSettings(settings: AiTeacherSettings) {
        viewModelScope.launch {
            val savedSettings = settingsRepo.updateAiTeacherSettings(bumpTimestamp = true) { current ->
                val baseTeachers = if (settings.customTeachers.isNotEmpty() || current.customTeachers.isEmpty()) {
                    settings.customTeachers
                } else {
                    current.customTeachers
                }
                val activePrompt = settings.customSystemPrompt.trim()
                val customIdx = baseTeachers.indexOfFirst { it.id == settings.presetId }
                if (customIdx >= 0) {
                    val existingTeacher = baseTeachers[customIdx]
                    val nextPrompt = activePrompt.ifBlank { existingTeacher.systemPrompt }
                    val updatedTeacher = existingTeacher.copy(
                        systemPrompt = nextPrompt,
                        updatedAt = if (nextPrompt != existingTeacher.systemPrompt) System.currentTimeMillis() else existingTeacher.updatedAt
                    )
                    val updatedTeachers = baseTeachers.toMutableList().apply { set(customIdx, updatedTeacher) }
                    settings.copy(
                        customSystemPrompt = nextPrompt,
                        customTeachers = updatedTeachers
                    )
                } else {
                    val updatedMap = settings.customPromptsByPreset.toMutableMap()
                    val defaultForActive = AiBiblePresets.byId(settings.presetId).systemPrompt.trim()
                    if (activePrompt.isNotEmpty() && activePrompt != defaultForActive) {
                        updatedMap[settings.presetId] = activePrompt
                    } else if (activePrompt == defaultForActive) {
                        updatedMap.remove(settings.presetId)
                    }
                    settings.copy(
                        customSystemPrompt = activePrompt.ifBlank { defaultForActive },
                        customPromptsByPreset = updatedMap,
                        customTeachers = baseTeachers
                    )
                }
            }
            folderSyncManager.scheduleSync(delayMs = 900L, reason = "ai_settings")
            activeAiSessionIdFlow.value?.let { sid ->
                aiChatRepo.getSessionOnce(sid)?.let { sess ->
                    aiChatRepo.updateSession(
                        sess.copy(
                            presetId = savedSettings.presetId,
                            systemPrompt = savedSettings.customSystemPrompt,
                            model = savedSettings.model
                        )
                    )
                    broadcastAiSession()
                }
            }
            postMessage("Bibellehrer-Einstellungen gespeichert")
        }
    }

    fun saveCustomAiTeacher(teacher: CustomAiTeacher, selectAfter: Boolean = true) {
        val cleanName = teacher.name.trim()
        val cleanPrompt = teacher.systemPrompt.trim()
        if (cleanName.isEmpty() || cleanPrompt.isEmpty()) {
            postMessage("Bitte Name und System-Prompt eingeben")
            return
        }
        viewModelScope.launch {
            val (savedSettings, resolvedTeacher) = settingsRepo.upsertCustomAiTeacher(
                teacher = teacher.copy(
                    name = cleanName,
                    systemPrompt = cleanPrompt,
                    description = teacher.description.trim(),
                    updatedAt = System.currentTimeMillis()
                ),
                selectAfter = selectAfter,
                bumpTimestamp = true
            )
            folderSyncManager.scheduleSync(delayMs = 800L, reason = "save_custom_ai_teacher")
            if (selectAfter) {
                activeAiSessionIdFlow.value?.let { sid ->
                    aiChatRepo.getSessionOnce(sid)?.let { sess ->
                        aiChatRepo.updateSession(
                            sess.copy(
                                presetId = savedSettings.presetId,
                                systemPrompt = savedSettings.customSystemPrompt,
                                model = savedSettings.model
                            )
                        )
                        broadcastAiSession()
                    }
                }
            }
            val syncConfigured = settingsRepo.getFolderSyncConfigOnce().let { it.isConfigured && it.enabled }
            val locationHint = if (syncConfigured) "KI-Lehrer/${resolvedTeacher.resolvedFileName()}" else resolvedTeacher.resolvedFileName()
            postMessage("KI-Lehrer „${resolvedTeacher.name}“ gespeichert ($locationHint)")
        }
    }

    fun deleteCustomAiTeacher(teacherId: String) {
        viewModelScope.launch {
            val existing = aiUiState.value.settings.customTeacherById(teacherId)
            val savedSettings = settingsRepo.deleteCustomAiTeacher(teacherId, bumpTimestamp = true)
            folderSyncManager.scheduleSync(delayMs = 800L, reason = "delete_custom_ai_teacher")
            activeAiSessionIdFlow.value?.let { sid ->
                aiChatRepo.getSessionOnce(sid)?.let { sess ->
                    if (sess.presetId == teacherId) {
                        aiChatRepo.updateSession(
                            sess.copy(
                                presetId = savedSettings.presetId,
                                systemPrompt = savedSettings.customSystemPrompt
                            )
                        )
                        broadcastAiSession()
                    }
                }
            }
            val label = existing?.name?.let { "„$it“" } ?: ""
            postMessage("KI-Lehrer $label gelöscht".trim())
        }
    }

    fun importCustomAiTeacherFromUri(uri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val displayName = resolveDocumentDisplayName(app, uri) ?: "ki_lehrer.md"
                    val rawText = app.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Datei konnte nicht gelesen werden.")
                    AiTeacherFileCodec.parse(
                        fileName = displayName,
                        rawText = rawText,
                        fallbackUpdatedAt = System.currentTimeMillis()
                    ) ?: error("Kein gültiger KI-Lehrer (.md oder .json) gefunden.")
                }
            }
            result.onSuccess { parsed ->
                saveCustomAiTeacher(parsed.copy(updatedAt = System.currentTimeMillis()), selectAfter = true)
            }.onFailure { err ->
                postMessage("Import fehlgeschlagen: ${err.localizedMessage ?: "Ungültige Datei"}")
            }
        }
    }

    fun exportCustomAiTeacherToUri(teacher: CustomAiTeacher, uri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val encoded = AiTeacherFileCodec.encode(teacher)
                    app.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(encoded.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Ziel-Datei konnte nicht geöffnet werden.")
                }
            }
            result.onSuccess {
                postMessage("KI-Lehrer als ${teacher.resolvedFileName()} exportiert")
            }.onFailure { err ->
                postMessage("Export fehlgeschlagen: ${err.localizedMessage ?: "Fehler"}")
            }
        }
    }

    private fun resolveDocumentDisplayName(context: Context, uri: Uri): String? {
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    }

    fun startNewAiChat() {
        stopAiStreaming()
        activeAiSessionIdFlow.value = null
        aiStreamingFlow.value = AiStreamingState()
    }

    fun selectAiSession(sessionId: String) {
        stopAiStreaming()
        activeAiSessionIdFlow.value = sessionId
        aiStreamingFlow.value = AiStreamingState()
    }

    fun togglePinAiSession(sessionId: String) {
        viewModelScope.launch {
            aiChatRepo.togglePinSession(sessionId)
            broadcastAiSession()
        }
    }

    fun renameAiSession(sessionId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            aiChatRepo.touchSession(sessionId, newTitle = clean)
            broadcastAiSession()
            postMessage("Chat umbenannt")
        }
    }

    fun deleteAiSession(sessionId: String) {
        viewModelScope.launch {
            if (activeAiSessionIdFlow.value == sessionId) {
                stopAiStreaming()
                activeAiSessionIdFlow.value = null
            }
            repository.deleteAiSession(sessionId)
            folderSyncManager.scheduleSync(delayMs = 900L, reason = "delete_ai_session")
            postMessage("Chatverlauf gelöscht")
        }
    }

    fun sendAiMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || aiStreamingFlow.value.isStreaming) return

        aiStreamJob?.cancel()
        aiStreamJob = viewModelScope.launch {
            val settings = aiUiState.value.settings
            val sessionId = activeAiSessionIdFlow.value ?: run {
                val generatedTitle = prompt
                    .replace(Regex("""\s+"""), " ")
                    .take(54)
                    .trimEnd('?', '.', '!', ',', ' ')
                    .ifBlank { "Neues Bibelstudium" }
                val created = aiChatRepo.createSession(generatedTitle, settings)
                activeAiSessionIdFlow.value = created.id
                created.id
            }

            aiChatRepo.addMessage(sessionId = sessionId, role = "user", content = prompt)
            broadcastAiSession()
            streamResponseForSession(sessionId, settings)
        }
    }

    fun regenerateLastAiResponse() {
        val sid = activeAiSessionIdFlow.value ?: return
        if (aiStreamingFlow.value.isStreaming) return

        aiStreamJob?.cancel()
        aiStreamJob = viewModelScope.launch {
            val existing = aiChatRepo.getMessagesOnce(sid)
            if (existing.isEmpty()) return@launch
            val last = existing.last()
            if (last.role == "assistant") {
                aiChatRepo.deleteMessage(last.id, sessionId = sid)
                broadcastAiSession()
            }
            streamResponseForSession(sid, aiUiState.value.settings)
        }
    }

    fun stopAiStreaming() {
        val current = aiStreamingFlow.value
        val sid = activeAiSessionIdFlow.value
        aiStreamJob?.cancel()
        aiStreamJob = null
        if (current.isStreaming && sid != null && current.content.isNotBlank()) {
            val partialContent = current.content.trim()
            val partialReasoning = current.reasoning.trim()
            viewModelScope.launch {
                aiChatRepo.addMessage(
                    sessionId = sid,
                    role = "assistant",
                    content = partialContent,
                    reasoning = partialReasoning
                )
                broadcastAiSession()
            }
        }
        aiStreamingFlow.value = AiStreamingState()
    }

    private suspend fun streamResponseForSession(sessionId: String, settings: AiTeacherSettings) {
        aiStreamingFlow.value = AiStreamingState(isStreaming = true)
        try {
            val history = aiChatRepo.getMessagesOnce(sessionId)
            val systemPrompt = settings.customSystemPrompt.ifBlank {
                settings.presetById(settings.presetId).systemPrompt
            }
            val result = deepSeekService.streamCompletion(
                systemPrompt = systemPrompt,
                history = history,
                model = settings.model,
                thinkingEnabled = settings.thinkingEnabled,
                temperature = settings.temperature
            ) { contentSoFar, reasoningSoFar ->
                aiStreamingFlow.value = AiStreamingState(
                    isStreaming = true,
                    content = contentSoFar,
                    reasoning = reasoningSoFar,
                    errorMessage = null
                )
            }
            aiChatRepo.addMessage(
                sessionId = sessionId,
                role = "assistant",
                content = result.content,
                reasoning = result.reasoning
            )
            broadcastAiSession()
            aiStreamingFlow.value = AiStreamingState()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val msg = t.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Verbindung zu DeepSeek fehlgeschlagen."
            aiStreamingFlow.value = AiStreamingState(
                isStreaming = false,
                errorMessage = msg
            )
        }
    }

    fun createEntryFromAi(
        payload: AiSavePayload,
        title: String,
        domain: DomainType,
        collectionId: String?,
        includeQuestion: Boolean,
        openAfterSave: Boolean
    ) {
        viewModelScope.launch {
            val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val compactTs = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
            val bodyMarkdown = buildString {
                if (includeQuestion && !payload.questionText.isNullOrBlank()) {
                    append("> **Frage an den KI-Bibellehrer:** ")
                    append(payload.questionText.trim().replace("\n", "\n> "))
                    append("\n\n")
                }
                append(payload.answerMarkdown.trim())
            }

            val allowBibleRef = domain == DomainType.BIBELNOTIZ ||
                domain == DomainType.GESICHT ||
                domain == DomainType.EINDRUCK
            val detectedRef = if (allowBibleRef) BibleParser.findRefSpans("$title\n$bodyMarkdown").firstOrNull()?.ref else null
            val noteScope = when {
                detectedRef?.verseStart != null -> NoteScopeType.VERSE
                detectedRef?.chapter != null -> NoteScopeType.CHAPTER
                detectedRef != null -> NoteScopeType.BOOK
                else -> NoteScopeType.GENERAL
            }
            val fallbackTitle = EntryTitleDefaults.defaultTitleFor(domain, todayIso, compactTs).ifBlank { "Bibelstudium" }

            val newEntry = JournalEntry(
                id = "ai-entry-${UUID.randomUUID().toString().take(10)}",
                domain = domain,
                status = EntryStatus.defaultForDomain(domain),
                date = todayIso,
                title = title.trim().ifBlank { fallbackTitle },
                subtitle = "",
                essence = "",
                primaryText = if (allowBibleRef) (detectedRef?.label ?: "") else "",
                collectionId = if (domain == DomainType.JOURNAL || domain == DomainType.EBOOK) collectionId else null,
                noteType = if (allowBibleRef) noteScope else NoteScopeType.GENERAL,
                bibleRef = detectedRef,
                tags = emptyList(),
                content = bodyMarkdown
            )

            val saved = repository.saveEntry(newEntry)
            val sid = activeAiSessionIdFlow.value
            payload.messageId?.let { msgId ->
                aiChatRepo.markMessageSaved(msgId, saved.id, sessionId = sid)
                if (sid != null) broadcastAiSession()
            }
            postMessage("In ${domain.label} „${saved.title}“ gespeichert")
            if (openAfterSave) {
                navigateTo(NavDestination.Reader(saved.id))
            }
        }
    }

    fun appendToEntryFromAi(
        payload: AiSavePayload,
        targetEntry: JournalEntry,
        sectionTitle: String,
        includeQuestion: Boolean,
        openAfterSave: Boolean
    ) {
        viewModelScope.launch {
            val fullTarget = if (targetEntry.isContentDeferred) {
                repository.getFullEntryOnce(targetEntry.id) ?: targetEntry
            } else targetEntry
            val heading = sectionTitle.trim().ifBlank { "KI-Bibellehrer Ergänzung" }
            val addition = buildString {
                if (fullTarget.content.isNotBlank()) {
                    append("\n\n---\n\n")
                }
                append("### $heading\n\n")
                if (includeQuestion && !payload.questionText.isNullOrBlank()) {
                    append("> **Frage:** ")
                    append(payload.questionText.trim().replace("\n", "\n> "))
                    append("\n\n")
                }
                append(payload.answerMarkdown.trim())
            }
            val saved = repository.saveEntry(
                fullTarget.copy(
                    content = fullTarget.content.trimEnd() + addition
                )
            )
            val sid = activeAiSessionIdFlow.value
            payload.messageId?.let { msgId ->
                aiChatRepo.markMessageSaved(msgId, saved.id, sessionId = sid)
                if (sid != null) broadcastAiSession()
            }
            postMessage("An „${saved.title}“ angehängt")
            if (openAfterSave) {
                navigateTo(NavDestination.Reader(saved.id))
            }
        }
    }

    // -------------------------------------------------------------------------
    // Gebetssammlung (Prayers)
    // -------------------------------------------------------------------------

    fun savePrayer(item: PrayerItem) {
        if (item.title.isBlank()) return
        viewModelScope.launch {
            val saved = repository.savePrayer(item)
            val isNew = item.id.isBlank()
            postMessage(if (isNew) "Gebet „${saved.title}“ angelegt" else "Gebet gespeichert")
        }
    }

    fun updatePrayerStatus(item: PrayerItem, status: PrayerStatus, outcome: PrayerOutcome = item.outcome) {
        viewModelScope.launch {
            repository.savePrayer(item.copy(status = status, outcome = outcome))
        }
    }

    fun updatePrayerOutcome(item: PrayerItem, outcome: PrayerOutcome) {
        viewModelScope.launch {
            repository.savePrayer(item.copy(outcome = outcome))
        }
    }

    fun togglePrayerPinned(item: PrayerItem) {
        viewModelScope.launch {
            repository.savePrayer(item.copy(pinned = !item.pinned))
        }
    }

    fun deletePrayer(item: PrayerItem) {
        viewModelScope.launch {
            repository.deletePrayer(item.id)
            _snackbar.value = UndoEvent(
                message = "Gebet „${item.title}“ gelöscht",
                actionLabel = "Rückgängig",
                onUndo = {
                    viewModelScope.launch {
                        repository.restorePrayer(item)
                    }
                }
            )
        }
    }

    // -------------------------------------------------------------------------
    // MyBible Kommentare & Wörterbücher (+ Strong's)
    // -------------------------------------------------------------------------

    fun importCommentaryModule(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                repository.importCommentaryModule(uri)
            }.onSuccess { mod ->
                postMessage("Kommentar „${mod.shortBadge}“ hinzugefügt")
            }.onFailure { err ->
                postMessage("Kommentar-Import fehlgeschlagen: ${err.localizedMessage ?: "Ungültige Datei"}")
            }
        }
    }

    fun deleteCommentaryModule(fileName: String) {
        viewModelScope.launch {
            if (repository.deleteCommentaryModule(fileName)) {
                postMessage("Kommentar-Modul entfernt")
            }
        }
    }

    fun importDictionaryModule(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                repository.importDictionaryModule(uri)
            }.onSuccess { mod ->
                val tag = if (mod.isStrongsDictionary) " (Strong's)" else ""
                postMessage("Wörterbuch „${mod.shortBadge}“$tag hinzugefügt")
            }.onFailure { err ->
                postMessage("Wörterbuch-Import fehlgeschlagen: ${err.localizedMessage ?: "Ungültige Datei"}")
            }
        }
    }

    fun deleteDictionaryModule(fileName: String) {
        viewModelScope.launch {
            if (repository.deleteDictionaryModule(fileName)) {
                postMessage("Wörterbuch-Modul entfernt")
            }
        }
    }

    suspend fun loadCommentariesForVerse(
        bookName: String,
        chapter: Int,
        verse: Int,
        moduleFileName: String? = null
    ): List<CommentaryEntry> = repository.getCommentariesForVerse(bookName, chapter, verse, moduleFileName)

    suspend fun loadCommentariesForChapter(
        bookName: String,
        chapter: Int,
        moduleFileName: String? = null
    ): List<CommentaryEntry> = repository.getCommentariesForChapter(bookName, chapter, moduleFileName)

    suspend fun loadCommentaryAvailableBooks(moduleFileName: String? = null): Set<Int> =
        repository.getCommentaryAvailableBooks(moduleFileName)

    suspend fun listDictionaryTopics(
        moduleFileName: String?,
        query: String = "",
        limit: Int = 120
    ): List<DictionaryTopicItem> = repository.listDictionaryTopics(moduleFileName, query, limit)

    suspend fun lookupDictionaryEntry(
        moduleFileName: String,
        topic: String
    ): DictionaryEntry? = repository.lookupDictionaryEntry(moduleFileName, topic)

    suspend fun findTopicAcrossDictionaries(
        topic: String,
        preferStrongs: Boolean = false
    ): List<DictionaryEntry> = repository.findTopicAcrossDictionaries(topic, preferStrongs)

    suspend fun findSimilarDictionaryTopics(
        moduleFileName: String,
        currentTopic: String,
        limit: Int = 12
    ): List<DictionaryTopicItem> = repository.findSimilarDictionaryTopics(moduleFileName, currentTopic, limit)

    fun openDictionaryTopic(topic: String, preferStrongs: Boolean = false, moduleFile: String? = null) {
        navigateTo(
            NavDestination.BibleDictionaries(
                initialTopic = topic.trim(),
                initialModuleFile = moduleFile,
                preferStrongs = preferStrongs
            )
        )
    }

    fun openCommentaryFor(bookName: String, chapter: Int, verse: Int? = null, moduleFile: String? = null) {
        navigateTo(
            NavDestination.BibleCommentaries(
                initialBookName = bookName,
                initialChapter = chapter,
                initialVerse = verse,
                initialModuleFile = moduleFile
            )
        )
    }

    suspend fun streamVerseAiResponse(
        systemPrompt: String,
        userPrompt: String,
        model: String,
        thinkingEnabled: Boolean,
        temperature: Float,
        onDelta: (contentSoFar: String, reasoningSoFar: String) -> Unit
    ): DeepSeekStreamResult = deepSeekService.streamCompletion(
        systemPrompt = systemPrompt,
        history = listOf(
            AiChatMessage(
                id = "verse-prompt",
                sessionId = "verse",
                role = "user",
                content = userPrompt,
                createdAt = System.currentTimeMillis()
            )
        ),
        model = model,
        thinkingEnabled = thinkingEnabled,
        temperature = temperature,
        onDelta = onDelta
    )

    fun saveVerseAiAsBibleNote(
        ref: BibleRef,
        question: String,
        answerMarkdown: String,
        presetLabel: String = ""
    ) {
        if (answerMarkdown.isBlank()) return
        viewModelScope.launch {
            val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val bodyMarkdown = buildString {
                if (question.isNotBlank()) {
                    append("> **Frage")
                    if (presetLabel.isNotBlank()) append(" ($presetLabel)")
                    append(":** ")
                    append(question.trim().replace("\n", "\n> "))
                    append("\n\n")
                }
                append(answerMarkdown.trim())
            }
            val qShort = question.trim().take(48).let {
                if (question.trim().length > 48) "$it…" else it
            }
            val noteTitle = if (qShort.isNotBlank()) {
                "${ref.label} · $qShort"
            } else {
                "${ref.label} · KI-Studium"
            }
            val newEntry = JournalEntry(
                id = "verse-ai-${UUID.randomUUID().toString().take(10)}",
                domain = DomainType.BIBELNOTIZ,
                status = EntryStatus.defaultForDomain(DomainType.BIBELNOTIZ),
                date = todayIso,
                title = noteTitle,
                primaryText = ref.label,
                noteType = if (ref.verseStart != null) NoteScopeType.VERSE else NoteScopeType.CHAPTER,
                bibleRef = ref,
                content = bodyMarkdown
            )
            repository.saveEntry(newEntry)
            postMessage("Als Bibelnotiz zu ${ref.label} gespeichert")
        }
    }
}
