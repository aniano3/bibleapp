package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Subject
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiTeacherSettings
import com.example.ai.DeepSeekStreamResult
import com.example.data.BibleComparisonItem
import com.example.data.BibleReaderPosition
import com.example.data.BibleRef
import com.example.data.BibleVerseLine
import com.example.data.CommentaryEntry
import com.example.data.CustomFontItem
import com.example.data.DictionaryEntry
import com.example.data.DisplaySettings
import com.example.data.JournalEntry
import com.example.data.SqliteBibleModule
import com.example.data.SqliteCommentaryModule
import com.example.data.SqliteDictionaryModule
import com.example.domain.BibleParser
import com.example.ui.components.ReaderDisplaySheet
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPillDivider
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.compactTouchEnvelope
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.resolveReadingFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

internal enum class BibleReaderMode {
    READ,
    PARALLEL,
    BOOKS,
    CHAPTERS,
    VERSES
}

internal enum class VerseSubpageTab {
    LINKED,
    COMPARE,
    COMMENTARY,
    STRONGS,
    CONTEXT,
    AI
}

@Composable
fun BibleReaderScreen(
    initialBookName: String?,
    initialChapter: Int?,
    initialHighlightVerse: Int?,
    initialOpenVerseDetail: Boolean = false,
    initialVerseDetailTab: String? = null,
    initialFocusedCommentaryModuleFile: String? = null,
    savedPosition: BibleReaderPosition = BibleReaderPosition(),
    onSavePosition: (BibleReaderPosition) -> Unit = {},
    bibleModules: List<SqliteBibleModule>,
    activeModule: SqliteBibleModule?,
    commentaryModules: List<SqliteCommentaryModule>,
    dictionaryModules: List<SqliteDictionaryModule>,
    entries: List<JournalEntry>,
    hasFolderSync: Boolean,
    loadChapterInModule: suspend (String?, String, Int) -> List<BibleVerseLine>,
    compareVerseAcrossModules: suspend (BibleRef, String?) -> List<BibleComparisonItem>,
    loadCommentariesForVerse: suspend (String, Int, Int, String?) -> List<CommentaryEntry>,
    lookupStrongEntries: suspend (String) -> List<DictionaryEntry>,
    getAvailableBookNumbers: suspend (String?) -> Set<Int>,
    getAvailableChapters: suspend (String, String?) -> List<Int>,
    loadFullEntry: suspend (String) -> JournalEntry?,
    onSelectModule: (String) -> Unit,
    onDeleteModule: (String) -> Unit,
    onImportSqliteBible: () -> Unit,
    onImportCommentary: () -> Unit,
    onImportDictionary: () -> Unit,
    onSyncBibleFolder: () -> Unit,
    onUpdateDisplaySettings: ((DisplaySettings) -> DisplaySettings) -> Unit,
    onUploadCustomFont: () -> Unit,
    onDeleteCustomFont: (CustomFontItem) -> Unit,
    onBack: () -> Unit,
    onBeforeLeaveToChild: (
        book: String,
        chapter: Int,
        selectedVerse: Int?,
        openVerseDetail: Boolean,
        verseDetailTab: String?,
        focusedCommentaryModuleFile: String?
    ) -> Unit = { _, _, _, _, _, _ -> },
    onOpenEntryAtRef: (JournalEntry, String, Int, Int?) -> Unit,
    onEditEntry: (JournalEntry) -> Unit,
    onTogglePin: (JournalEntry) -> Unit,
    onCreateNoteForRef: (BibleRef) -> Unit,
    onCopyText: (String) -> Unit,
    onOpenBibleExplorer: () -> Unit,
    onOpenCommentaries: (String, Int, Int?, String?) -> Unit,
    onOpenDictionaries: (String?, Boolean, String?) -> Unit,
    onBibleRefClick: (BibleRef) -> Unit,
    aiSettings: AiTeacherSettings = AiTeacherSettings(),
    isAiApiKeyConfigured: Boolean = false,
    onStrongClick: (String, String?) -> Unit = { code, mod -> onOpenDictionaries(code, true, mod) },
    onInsertIntoSermon: (BibleRef, String, String) -> Unit = { _, _, _ -> },
    onStreamVerseAi: suspend (
        systemPrompt: String,
        userPrompt: String,
        model: String,
        thinkingEnabled: Boolean,
        temperature: Float,
        onDelta: (String, String) -> Unit
    ) -> DeepSeekStreamResult = { _, _, _, _, _, _ -> DeepSeekStreamResult("", "") },
    onSaveAiBibleNote: (BibleRef, String, String, String) -> Unit = { _, _, _, _ -> }
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    val context = LocalContext.current
    val readingFamily = remember(display.readingFont, display.customFontId, display.customFonts) {
        resolveReadingFontFamily(context, display)
    }
    val safeScale = display.scale.takeIf { it.isFinite() }?.coerceIn(0.85f, 1.35f) ?: 1.0f
    val safeLineHeight = display.lineHeight.takeIf { it.isFinite() }?.coerceIn(1.1f, 2.5f) ?: 1.68f
    val fontSizeSp = (17f * safeScale).coerceIn(13f, 29f)
    val lineHeightSp = (fontSizeSp * safeLineHeight).coerceIn(18f, 64f)
    val textAlign = if (display.justifyText) TextAlign.Justify else TextAlign.Start
    val maxTextWidth = when (display.textWidthLevel) {
        0 -> 540.dp
        2 -> 860.dp
        else -> 680.dp
    }

    val resolvedInitBook = remember(initialBookName, savedPosition.bookName) {
        val raw = initialBookName?.takeIf { it.isNotBlank() } ?: savedPosition.bookName
        BibleParser.resolveBookName(raw) ?: raw.ifBlank { "Johannes" }
    }
    val resolvedInitChapter = remember(initialChapter, initialBookName, savedPosition.chapter) {
        if (initialChapter != null && initialChapter > 0) initialChapter
        else if (!initialBookName.isNullOrBlank()) 1
        else savedPosition.chapter.coerceAtLeast(1)
    }
    val matchesSavedOnEntry = remember(resolvedInitBook, resolvedInitChapter, savedPosition) {
        savedPosition.bookName.equals(resolvedInitBook, ignoreCase = true) &&
            savedPosition.chapter == resolvedInitChapter
    }

    var currentBook by rememberSaveable { mutableStateOf(resolvedInitBook) }
    var currentChapter by rememberSaveable { mutableIntStateOf(resolvedInitChapter) }
    var selectedVerse by rememberSaveable {
        mutableStateOf(
            initialHighlightVerse ?: if (matchesSavedOnEntry) savedPosition.selectedVerse else null
        )
    }
    var lastScrollVerse by rememberSaveable {
        mutableIntStateOf(
            initialHighlightVerse ?: if (matchesSavedOnEntry) savedPosition.verse.coerceAtLeast(1) else 1
        )
    }
    var lastScrollIndex by rememberSaveable {
        mutableIntStateOf(
            if (initialHighlightVerse == null && matchesSavedOnEntry) savedPosition.scrollIndex.coerceAtLeast(0) else 0
        )
    }
    var lastScrollOffset by rememberSaveable {
        mutableIntStateOf(
            if (initialHighlightVerse == null && matchesSavedOnEntry) savedPosition.scrollOffset.coerceAtLeast(0) else 0
        )
    }
    var savedParagraphModeAtScroll by rememberSaveable {
        mutableStateOf(if (matchesSavedOnEntry) savedPosition.paragraphModeAtSave else display.bibleParagraphMode)
    }
    var explicitJumpVerse by remember { mutableStateOf<Int?>(initialHighlightVerse) }
    var explicitJumpNonce by remember { mutableIntStateOf(if (initialHighlightVerse != null) 1 else 0) }

    var activeVerseSubpage by rememberSaveable {
        mutableStateOf(if (initialOpenVerseDetail) initialHighlightVerse else null)
    }
    var verseSubpageTabName by rememberSaveable {
        mutableStateOf(
            initialVerseDetailTab?.takeIf { candidate ->
                VerseSubpageTab.entries.any { it.name == candidate }
            } ?: VerseSubpageTab.LINKED.name
        )
    }
    var focusedCommentaryModuleFile by rememberSaveable {
        mutableStateOf(if (initialOpenVerseDetail) initialFocusedCommentaryModuleFile else null)
    }
    var readerModeName by rememberSaveable { mutableStateOf(BibleReaderMode.READ.name) }
    var secondaryModuleFile by rememberSaveable { mutableStateOf(savedPosition.secondaryModuleFile) }
    var showDisplaySheet by remember { mutableStateOf(false) }

    val verseSubpageTab = remember(verseSubpageTabName) {
        runCatching { VerseSubpageTab.valueOf(verseSubpageTabName) }.getOrDefault(VerseSubpageTab.LINKED)
    }
    val readerMode = remember(readerModeName) {
        runCatching { BibleReaderMode.valueOf(readerModeName) }.getOrDefault(BibleReaderMode.READ)
    }
    fun persistCurrentPosition(
        book: String = currentBook,
        chapter: Int = currentChapter,
        verse: Int = lastScrollVerse,
        scrollIndex: Int = lastScrollIndex,
        scrollOffset: Int = lastScrollOffset,
        selVerse: Int? = selectedVerse,
        secMod: String? = secondaryModuleFile,
        paraMode: Boolean = display.bibleParagraphMode
    ) {
        onSavePosition(
            BibleReaderPosition(
                bookName = book,
                chapter = chapter.coerceAtLeast(1),
                verse = verse.coerceAtLeast(1),
                scrollIndex = scrollIndex.coerceAtLeast(0),
                scrollOffset = scrollOffset.coerceAtLeast(0),
                selectedVerse = selVerse,
                secondaryModuleFile = secMod,
                paragraphModeAtSave = paraMode
            )
        )
    }
    fun navigateChapter(newBook: String = currentBook, newChapter: Int) {
        val canonicalBook = BibleParser.resolveBookName(newBook) ?: newBook
        val targetCh = newChapter.coerceAtLeast(1)
        val sameChapter = canonicalBook.equals(currentBook, ignoreCase = true) && targetCh == currentChapter
        currentBook = canonicalBook
        currentChapter = targetCh
        if (!sameChapter) {
            selectedVerse = null
            lastScrollVerse = 1
            lastScrollIndex = 0
            lastScrollOffset = 0
            savedParagraphModeAtScroll = display.bibleParagraphMode
            explicitJumpVerse = null
        }
        persistCurrentPosition(
            book = canonicalBook,
            chapter = targetCh,
            verse = if (sameChapter) lastScrollVerse else 1,
            scrollIndex = if (sameChapter) lastScrollIndex else 0,
            scrollOffset = if (sameChapter) lastScrollOffset else 0,
            selVerse = if (sameChapter) selectedVerse else null
        )
    }
    fun setReaderMode(mode: BibleReaderMode) {
        readerModeName = mode.name
    }
    fun setVerseSubpageTab(tab: VerseSubpageTab) {
        verseSubpageTabName = tab.name
    }
    fun snapshotBeforeChild() {
        persistCurrentPosition()
        onBeforeLeaveToChild(
            currentBook,
            currentChapter,
            activeVerseSubpage ?: selectedVerse,
            activeVerseSubpage != null,
            verseSubpageTabName,
            focusedCommentaryModuleFile
        )
    }

    // Always persist latest reading state on dispose (when leaving BibleReader or closing the app)
    DisposableEffect(Unit) {
        onDispose {
            persistCurrentPosition()
        }
    }

    LaunchedEffect(
        initialBookName,
        initialChapter,
        initialHighlightVerse,
        initialOpenVerseDetail,
        initialVerseDetailTab,
        initialFocusedCommentaryModuleFile
    ) {
        var changedChapter = false
        if (!initialBookName.isNullOrBlank()) {
            val resolved = BibleParser.resolveBookName(initialBookName) ?: initialBookName
            if (!resolved.equals(currentBook, ignoreCase = true)) {
                currentBook = resolved
                changedChapter = true
            }
        }
        if (initialChapter != null && initialChapter > 0 && initialChapter != currentChapter) {
            currentChapter = initialChapter
            changedChapter = true
        }
        if (changedChapter && initialHighlightVerse == null) {
            lastScrollVerse = 1
            lastScrollIndex = 0
            lastScrollOffset = 0
            selectedVerse = null
        }
        if (initialHighlightVerse != null) {
            selectedVerse = initialHighlightVerse
            lastScrollVerse = initialHighlightVerse
            explicitJumpVerse = initialHighlightVerse
            explicitJumpNonce++
            activeVerseSubpage = if (initialOpenVerseDetail) initialHighlightVerse else null
            setReaderMode(BibleReaderMode.READ)
        }
        if (!initialVerseDetailTab.isNullOrBlank() && VerseSubpageTab.entries.any { it.name == initialVerseDetailTab }) {
            verseSubpageTabName = initialVerseDetailTab
        }
        if (initialOpenVerseDetail) {
            focusedCommentaryModuleFile = initialFocusedCommentaryModuleFile
        }
        if (changedChapter || initialHighlightVerse != null) {
            persistCurrentPosition()
        }
    }

    val handleBack: () -> Unit = {
        when {
            showDisplaySheet -> showDisplaySheet = false
            activeVerseSubpage != null && verseSubpageTab == VerseSubpageTab.COMMENTARY && focusedCommentaryModuleFile != null -> {
                focusedCommentaryModuleFile = null
            }
            activeVerseSubpage != null -> {
                focusedCommentaryModuleFile = null
                activeVerseSubpage = null
            }
            readerMode != BibleReaderMode.READ -> setReaderMode(BibleReaderMode.READ)
            else -> onBack()
        }
    }

    BackHandler(enabled = showDisplaySheet || activeVerseSubpage != null || readerMode != BibleReaderMode.READ) {
        handleBack()
    }

    val resolvedSecondaryModule = remember(bibleModules, activeModule, secondaryModuleFile) {
        val others = bibleModules.filterNot { it.fileName.equals(activeModule?.fileName, ignoreCase = true) }
        others.firstOrNull { it.fileName.equals(secondaryModuleFile, ignoreCase = true) }
            ?: others.firstOrNull()
    }

    val bookInfo = remember(currentBook) {
        BibleParser.BOOK_BY_NAME[currentBook]
            ?: BibleParser.BOOKS.firstOrNull { it.name == "Johannes" }
            ?: BibleParser.BOOKS.first()
    }

    val availableChapters by produceState(
        initialValue = (1..bookInfo.maxChapter.coerceAtLeast(1)).toList(),
        activeModule?.fileName,
        currentBook
    ) {
        val loaded = if (activeModule != null) {
            runCatching { getAvailableChapters(currentBook, activeModule.fileName) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        value = loaded.ifEmpty { (1..bookInfo.maxChapter.coerceAtLeast(1)).toList() }
    }

    val maxChapter = availableChapters.maxOrNull() ?: bookInfo.maxChapter.coerceAtLeast(1)
    val minChapter = availableChapters.minOrNull() ?: 1

    val primaryVerses by produceState(
        initialValue = emptyList<BibleVerseLine>(),
        activeModule?.fileName,
        currentBook,
        currentChapter
    ) {
        value = if (activeModule != null) {
            runCatching {
                loadChapterInModule(activeModule.fileName, currentBook, currentChapter)
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    }

    val secondaryVerses by produceState(
        initialValue = emptyList<BibleVerseLine>(),
        readerMode == BibleReaderMode.PARALLEL,
        resolvedSecondaryModule?.fileName,
        currentBook,
        currentChapter
    ) {
        value = if (readerMode == BibleReaderMode.PARALLEL && resolvedSecondaryModule != null) {
            runCatching {
                loadChapterInModule(resolvedSecondaryModule.fileName, currentBook, currentChapter)
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    }

    // Per-verse linked entries computed off the main thread to prevent UI jank/ANR
    val verseLinkedMap by produceState<Map<Int, List<JournalEntry>>>(
        initialValue = emptyMap(),
        entries,
        currentBook,
        currentChapter
    ) {
        value = withContext(Dispatchers.Default) {
            val map = HashMap<Int, MutableList<JournalEntry>>()
            for (entry in entries) {
                val matchedVerses = HashSet<Int>()
                for (ref in BibleParser.getEntryAllRefs(entry)) {
                    val canon = BibleParser.resolveBookName(ref.book) ?: ref.book
                    if (!canon.equals(currentBook, ignoreCase = true) || ref.chapter != currentChapter) continue
                    val start = ref.verseStart ?: continue
                    val end = (ref.verseEnd ?: start).coerceAtLeast(start).coerceAtMost(start + 120)
                    for (v in start..end) matchedVerses.add(v)
                }
                for (v in matchedVerses) {
                    map.getOrPut(v) { mutableListOf() }.add(entry)
                }
            }
            map
        }
    }

    val verseLinkCounts = remember(verseLinkedMap) {
        verseLinkedMap.mapValues { it.value.size }
    }

    // Group verses into paragraphs for Absatz (</pb>) mode
    val verseParagraphs = remember(primaryVerses) {
        groupVersesIntoParagraphs(primaryVerses)
    }

    val focusedVerse = activeVerseSubpage
    val focusedRef = remember(currentBook, currentChapter, focusedVerse) {
        focusedVerse?.let { v ->
            BibleRef(book = currentBook, chapter = currentChapter, verseStart = v, verseEnd = v)
        }
    }

    val verseComparisons by produceState(
        initialValue = emptyList<BibleComparisonItem>(),
        focusedRef,
        activeModule?.fileName,
        bibleModules.size
    ) {
        value = if (focusedRef != null && bibleModules.size > 1) {
            runCatching {
                compareVerseAcrossModules(focusedRef, activeModule?.fileName)
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    }

    val verseCommentaries by produceState(
        initialValue = emptyList<CommentaryEntry>(),
        focusedRef,
        commentaryModules
    ) {
        val v = focusedVerse
        value = if (v != null && commentaryModules.isNotEmpty()) {
            runCatching {
                loadCommentariesForVerse(currentBook, currentChapter, v, null)
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    }

    val hasStrongsDictionaries = remember(dictionaryModules) {
        dictionaryModules.any { it.isStrongsDictionary }
    }

    val availableBookNumbers by produceState(
        initialValue = emptySet<Int>(),
        readerMode == BibleReaderMode.BOOKS,
        activeModule?.fileName
    ) {
        value = if (readerMode == BibleReaderMode.BOOKS && activeModule != null) {
            runCatching { getAvailableBookNumbers(activeModule.fileName) }.getOrDefault(emptySet())
        } else {
            emptySet()
        }
    }

    var showModuleMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val rightSidebarController = com.example.ui.components.LocalRightSidebarController.current
    val inVerseSubpage = activeVerseSubpage != null && activeModule != null

    // Nächster Abschnitt im Tages-Leseplan (Horner) für den Hinweis am Kapitelende
    val readingPlan = remember(context) { loadReadingPlan(context) }
    val planNextReading = remember(readingPlan, currentBook, currentChapter) {
        val plan = readingPlan ?: return@remember null
        val day = java.time.LocalDate.now().dayOfYear
        val today = plan.sessions.mapNotNull { refs ->
            if (refs.isEmpty()) null else refs[((day - 1).coerceAtLeast(0)) % refs.size]
        }
        val idx = today.indexOfFirst {
            val canonical = BibleParser.resolveBookName(it.book) ?: it.book
            canonical.equals(currentBook, ignoreCase = true) && it.chapter == currentChapter
        }
        if (idx >= 0 && idx < today.lastIndex) today[idx + 1] else null
    }

    // Kontextfunktionen der Kapitel-/Leseansicht für die rechte Sidebar
    val readerSidebarSpec = com.example.ui.components.RightSidebarSpec(
        title = currentBook.ifBlank { bookInfo.shortName },
        subtitle = "Kapitel $currentChapter · ${activeModule?.shortBadge ?: ""}",
        sections = listOf(
            "ANSICHT" to buildList {
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "read",
                        label = "Lesen",
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        onClick = { setReaderMode(BibleReaderMode.READ) }
                    )
                )
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "books",
                        label = "Bücher",
                        icon = Icons.Outlined.Explore,
                        onClick = { setReaderMode(BibleReaderMode.BOOKS) }
                    )
                )
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "chapters",
                        label = "Kapitel",
                        icon = Icons.Outlined.FormatListNumbered,
                        badgeText = "$currentChapter",
                        onClick = { setReaderMode(BibleReaderMode.CHAPTERS) }
                    )
                )
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "verses",
                        label = "Verse",
                        icon = Icons.Outlined.Subject,
                        onClick = { setReaderMode(BibleReaderMode.VERSES) }
                    )
                )
            },
            "WERKZEUGE" to buildList {
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "typography",
                        label = "Schriftbild & Lesemodus",
                        icon = Icons.Outlined.FormatSize,
                        onClick = { showDisplaySheet = true }
                    )
                )
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "explorer",
                        label = "Bibel-Explorer",
                        icon = Icons.Outlined.Explore,
                        onClick = {
                            snapshotBeforeChild()
                            onOpenBibleExplorer()
                        }
                    )
                )
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "import",
                        label = "Bibel (.sqlite3) hinzufügen",
                        icon = Icons.Outlined.Add,
                        onClick = onImportSqliteBible
                    )
                )
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "sync",
                        label = "Bibelordner aktualisieren",
                        icon = Icons.Outlined.Sync,
                        onClick = onSyncBibleFolder
                    )
                )
            },
            "ÜBERSETZUNG" to bibleModules.map { mod ->
                com.example.ui.components.RightSidebarItem(
                    id = "module_${mod.fileName}",
                    label = mod.shortBadge,
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    dotColor = if (mod.fileName == activeModule?.fileName) palette.accent else null,
                    onClick = { onSelectModule(mod.fileName) }
                )
            }
        )
    )

    androidx.compose.runtime.DisposableEffect(rightSidebarController, inVerseSubpage) {
        onDispose {
            if (!inVerseSubpage) rightSidebarController?.publish(null)
        }
    }
    androidx.compose.runtime.SideEffect {
        if (!inVerseSubpage) rightSidebarController?.publish(readerSidebarSpec)
    }

    val subpageVerseNum = activeVerseSubpage
    val resolvedSubpageVerseLine = remember(primaryVerses, subpageVerseNum, currentChapter) {
        subpageVerseNum?.let { v ->
            primaryVerses.firstOrNull { it.verse == v }
                ?: BibleVerseLine(chapter = currentChapter, verse = v, text = "")
        }
    }

    // Single stable composition root (no early returns, single ModalBottomSheet host)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .testTag("bible_reader_screen")
    ) {
        when {
            activeModule == null -> {
                BibleReaderEmptyState(
                    hasFolderSync = hasFolderSync,
                    onBack = onBack,
                    onImportSqliteBible = onImportSqliteBible,
                    onSyncBibleFolder = onSyncBibleFolder
                )
            }

            subpageVerseNum != null && resolvedSubpageVerseLine != null -> {
                val subpageRef = remember(currentBook, currentChapter, subpageVerseNum) {
                    BibleRef(
                        book = currentBook,
                        chapter = currentChapter,
                        verseStart = subpageVerseNum,
                        verseEnd = subpageVerseNum
                    )
                }
                val prevVerse = remember(primaryVerses, subpageVerseNum) {
                    primaryVerses.lastOrNull { it.verse < subpageVerseNum }?.verse
                }
                val nextVerse = remember(primaryVerses, subpageVerseNum) {
                    primaryVerses.firstOrNull { it.verse > subpageVerseNum }?.verse
                }
                val exactLinked = verseLinkedMap[subpageVerseNum].orEmpty()
                val showStrongsActive = false // Strong-Nummern werden nicht mehr angezeigt
                val resolvedTab = if (verseSubpageTab == VerseSubpageTab.STRONGS &&
                    (!activeModule.hasStrongs || resolvedSubpageVerseLine.strongSpans.isEmpty())
                ) {
                    VerseSubpageTab.LINKED
                } else {
                    verseSubpageTab
                }

                BibleVerseStudySubpage(
                    ref = subpageRef,
                    bookShortName = bookInfo.shortName,
                    verseLine = resolvedSubpageVerseLine,
                    activeModule = activeModule,
                    activeTab = resolvedTab,
                    onSelectTab = { setVerseSubpageTab(it) },
                    linkedEntries = exactLinked,
                    comparisons = verseComparisons,
                    commentaries = verseCommentaries,
                    commentaryModules = commentaryModules,
                    selectedCommentaryModuleFile = focusedCommentaryModuleFile,
                    onSelectCommentaryModuleFile = { focusedCommentaryModuleFile = it },
                    hasStrongsDictionaries = hasStrongsDictionaries,
                    readingFamily = readingFamily,
                    fontSizeSp = fontSizeSp,
                    lineHeightMultiplier = safeLineHeight,
                    prevVerse = prevVerse,
                    nextVerse = nextVerse,
                    loadFullEntry = loadFullEntry,
                    onLookupStrongEntries = lookupStrongEntries,
                    onStepVerse = { targetV ->
                        selectedVerse = targetV
                        activeVerseSubpage = targetV
                        lastScrollVerse = targetV
                        explicitJumpVerse = targetV
                        explicitJumpNonce += 1
                        persistCurrentPosition(
                            verse = targetV,
                            scrollIndex = 0,
                            scrollOffset = 0,
                            selVerse = targetV
                        )
                    },
                    onOpenBooksBreadcrumb = {
                        focusedCommentaryModuleFile = null
                        activeVerseSubpage = null
                        setReaderMode(BibleReaderMode.BOOKS)
                    },
                    onOpenChaptersBreadcrumb = {
                        focusedCommentaryModuleFile = null
                        activeVerseSubpage = null
                        setReaderMode(BibleReaderMode.CHAPTERS)
                    },
                    onOpenVersesBreadcrumb = {
                        focusedCommentaryModuleFile = null
                        activeVerseSubpage = null
                        setReaderMode(BibleReaderMode.VERSES)
                    },
                    onOpenTypography = { showDisplaySheet = true },
                    onBack = handleBack,
                    onOpenEntry = { entry ->
                        snapshotBeforeChild()
                        onOpenEntryAtRef(entry, currentBook, currentChapter, subpageVerseNum)
                    },
                    onEditEntry = { entry ->
                        snapshotBeforeChild()
                        onEditEntry(entry)
                    },
                    onTogglePin = onTogglePin,
                    onCreateNote = {
                        snapshotBeforeChild()
                        onCreateNoteForRef(subpageRef)
                    },
                    onCopy = onCopyText,
                    onImportSqliteBible = onImportSqliteBible,
                    onImportCommentary = onImportCommentary,
                    onImportDictionary = onImportDictionary,
                    onOpenCommentariesSubpage = { modFile ->
                        snapshotBeforeChild()
                        onOpenCommentaries(currentBook, currentChapter, subpageVerseNum, modFile)
                    },
                    onBibleRefClick = onBibleRefClick,
                    onStrongClick = { code, modFile ->
                        onStrongClick(code, modFile)
                    },
                    onDictionaryTopicClick = { topic ->
                        snapshotBeforeChild()
                        onOpenDictionaries(topic, false, null)
                    },
                    chapterVerses = primaryVerses,
                    showStrongsInBible = showStrongsActive,
                    aiSettings = aiSettings,
                    isAiApiKeyConfigured = isAiApiKeyConfigured,
                    onJumpToVerse = { targetV ->
                        selectedVerse = targetV
                        activeVerseSubpage = targetV
                        lastScrollVerse = targetV
                        explicitJumpVerse = targetV
                        explicitJumpNonce += 1
                        persistCurrentPosition(
                            verse = targetV,
                            scrollIndex = 0,
                            scrollOffset = 0,
                            selVerse = targetV
                        )
                    },
                    onInsertIntoSermon = { refArg, txtArg, badgeArg ->
                        snapshotBeforeChild()
                        onInsertIntoSermon(refArg, txtArg, badgeArg)
                    },
                    onStreamVerseAi = onStreamVerseAi,
                    onSaveAiBibleNote = onSaveAiBibleNote
                )
            }

            else -> {
                val isReadingOrParallel = readerMode == BibleReaderMode.READ || readerMode == BibleReaderMode.PARALLEL

                Column(modifier = Modifier.fillMaxSize()) {
                    // Clean balanced Breadcrumb + Chapter Stepper + Single-Row Action Bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Reiner Bibeltext-Header: nur Breadcrumb + Kapitel-Stepper (keine Tab-Leiste)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bible_reader_header")
                        ) {
                            BibleBreadcrumbPill(
                                bookLabel = currentBook.ifBlank { bookInfo.shortName },
                                chapter = currentChapter,
                                verseNumber = selectedVerse,
                                activeSegment = when (readerMode) {
                                    BibleReaderMode.BOOKS -> BibleBreadcrumbSegment.BOOK
                                    BibleReaderMode.CHAPTERS -> BibleBreadcrumbSegment.CHAPTER
                                    BibleReaderMode.VERSES -> BibleBreadcrumbSegment.VERSE
                                    else -> null
                                },
                                onClickBook = {
                                    setReaderMode(
                                        if (readerMode == BibleReaderMode.BOOKS) BibleReaderMode.READ
                                        else BibleReaderMode.BOOKS
                                    )
                                },
                                onClickChapter = {
                                    setReaderMode(
                                        if (readerMode == BibleReaderMode.CHAPTERS) BibleReaderMode.READ
                                        else BibleReaderMode.CHAPTERS
                                    )
                                },
                                onClickVerse = {
                                    setReaderMode(
                                        if (readerMode == BibleReaderMode.VERSES) BibleReaderMode.READ
                                        else BibleReaderMode.VERSES
                                    )
                                },
                                fillMaxWidth = true,
                                compact = true,
                                onPrev = if (isReadingOrParallel) {
                                    {
                                        val prev = availableChapters.lastOrNull { it < currentChapter }
                                        if (prev != null) {
                                            navigateChapter(newChapter = prev)
                                        }
                                    }
                                } else null,
                                prevEnabled = currentChapter > minChapter,
                                prevContentDescription = "Vorheriges Kapitel",
                                prevTestTag = "bible_prev_chapter",
                                onNext = if (isReadingOrParallel) {
                                    {
                                        val next = availableChapters.firstOrNull { it > currentChapter }
                                        if (next != null) {
                                            navigateChapter(newChapter = next)
                                        }
                                    }
                                } else null,
                                nextEnabled = currentChapter < maxChapter,
                                nextContentDescription = "Nächstes Kapitel",
                                nextTestTag = "bible_next_chapter"
                            )
                        }
                    }

                    // Dynamic Subpage Content — each mode owns its own scroll state to prevent
                    // LazyListState dual-attachment crashes during AnimatedContent transitions.
                    AnimatedContent(
                        targetState = readerMode,
                        transitionSpec = {
                            fadeIn(ExpressiveMotion.fastEffects()) togetherWith fadeOut(ExpressiveMotion.fastEffects())
                        },
                        label = "bibleReaderModeTransition",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) { mode ->
                        when (mode) {
                            BibleReaderMode.READ -> {
                                BibleChapterReadContent(
                                    activeModule = activeModule,
                                    currentBook = currentBook,
                                    currentChapter = currentChapter,
                                    availableChapters = availableChapters,
                                    primaryVerses = primaryVerses,
                                    verseParagraphs = verseParagraphs,
                                    selectedVerse = selectedVerse,
                                    savedScrollVerse = lastScrollVerse,
                                    savedScrollIndex = lastScrollIndex,
                                    savedScrollOffset = lastScrollOffset,
                                    savedParagraphModeAtScroll = savedParagraphModeAtScroll,
                                    explicitJumpVerse = explicitJumpVerse,
                                    explicitJumpNonce = explicitJumpNonce,
                                    onConsumeExplicitJump = { explicitJumpVerse = null },
                                    planNextLabel = planNextReading?.label,
                                    onOpenPlanNext = planNextReading?.let { next ->
                                        {
                                            navigateChapter(
                                                newBook = BibleParser.resolveBookName(next.book) ?: next.book,
                                                newChapter = next.chapter
                                            )
                                        }
                                    },
                                    bibleParagraphMode = display.bibleParagraphMode,
                                    showStrongsInBible = false,
                                    readingFamily = readingFamily,
                                    fontSizeSp = fontSizeSp,
                                    lineHeightSp = lineHeightSp,
                                    textAlign = textAlign,
                                    maxTextWidth = maxTextWidth,
                                    onScrollPositionChanged = { v, idx, off ->
                                        lastScrollVerse = v
                                        lastScrollIndex = idx
                                        lastScrollOffset = off
                                        savedParagraphModeAtScroll = display.bibleParagraphMode
                                        persistCurrentPosition(
                                            verse = v,
                                            scrollIndex = idx,
                                            scrollOffset = off,
                                            paraMode = display.bibleParagraphMode
                                        )
                                    },
                                    onSelectVerse = { verseNum ->
                                        selectedVerse = verseNum
                                        lastScrollVerse = verseNum
                                        persistCurrentPosition(verse = verseNum, selVerse = verseNum)
                                        focusedCommentaryModuleFile = null
                                        setVerseSubpageTab(VerseSubpageTab.LINKED)
                                        activeVerseSubpage = verseNum
                                    },
                                    onStrongClick = { code ->
                                        onStrongClick(code, null)
                                    },
                                    onChangeChapter = { ch ->
                                        navigateChapter(newChapter = ch)
                                    }
                                )
                            }

                            BibleReaderMode.PARALLEL -> {
                                BibleParallelSubpage(
                                    activeModule = activeModule,
                                    secondaryModule = resolvedSecondaryModule,
                                    allModules = bibleModules,
                                    primaryVerses = primaryVerses,
                                    secondaryVerses = secondaryVerses,
                                    readingFamily = readingFamily,
                                    fontSizeSp = fontSizeSp,
                                    onSelectPrimary = onSelectModule,
                                    onSelectSecondary = {
                                        secondaryModuleFile = it
                                        persistCurrentPosition(secMod = it)
                                    },
                                    onSwapModules = {
                                        val sec = resolvedSecondaryModule
                                        if (sec != null) {
                                            secondaryModuleFile = activeModule.fileName
                                            persistCurrentPosition(secMod = activeModule.fileName)
                                            onSelectModule(sec.fileName)
                                        }
                                    },
                                    onImportSqliteBible = onImportSqliteBible,
                                    onTapVerse = { verse ->
                                        selectedVerse = verse
                                        lastScrollVerse = verse
                                        persistCurrentPosition(verse = verse, selVerse = verse)
                                        focusedCommentaryModuleFile = null
                                        setVerseSubpageTab(VerseSubpageTab.COMPARE)
                                        activeVerseSubpage = verse
                                    }
                                )
                            }

                            BibleReaderMode.BOOKS -> {
                                BibleBooksSubpage(
                                    currentBook = currentBook,
                                    availableBookNumbers = availableBookNumbers,
                                    onSelectBook = { chosenBook ->
                                        navigateChapter(newBook = chosenBook, newChapter = 1)
                                        setReaderMode(BibleReaderMode.CHAPTERS)
                                    }
                                )
                            }

                            BibleReaderMode.CHAPTERS -> {
                                BibleChaptersSubpage(
                                    chapters = availableChapters,
                                    currentChapter = currentChapter,
                                    onSelectChapter = { ch ->
                                        navigateChapter(newChapter = ch)
                                        setReaderMode(BibleReaderMode.READ)
                                    }
                                )
                            }

                            BibleReaderMode.VERSES -> {
                                BibleVersesPickerSubpage(
                                    verses = primaryVerses,
                                    selectedVerse = selectedVerse,
                                    verseLinkCounts = verseLinkCounts,
                                    onSelectVerse = { v ->
                                        selectedVerse = v
                                        lastScrollVerse = v
                                        explicitJumpVerse = v
                                        explicitJumpNonce++
                                        persistCurrentPosition(verse = v, selVerse = v)
                                        focusedCommentaryModuleFile = null
                                        setVerseSubpageTab(VerseSubpageTab.LINKED)
                                        activeVerseSubpage = v
                                        setReaderMode(BibleReaderMode.READ)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Single stable host for Schriftbild & Lesemodus sheet across chapter & verse views
    if (showDisplaySheet) {
        ReaderDisplaySheet(
            settings = display,
            onUpdateSettings = onUpdateDisplaySettings,
            onUploadCustomFont = onUploadCustomFont,
            onDeleteCustomFont = onDeleteCustomFont,
            isBibleReader = true,
            activeModuleHasStrongs = activeModule?.hasStrongs == true,
            onDismiss = { showDisplaySheet = false }
        )
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun BibleChapterReadContent(
    activeModule: SqliteBibleModule,
    currentBook: String,
    currentChapter: Int,
    availableChapters: List<Int>,
    primaryVerses: List<BibleVerseLine>,
    verseParagraphs: List<List<BibleVerseLine>>,
    selectedVerse: Int?,
    savedScrollVerse: Int,
    savedScrollIndex: Int,
    savedScrollOffset: Int,
    savedParagraphModeAtScroll: Boolean,
    explicitJumpVerse: Int?,
    explicitJumpNonce: Int,
    bibleParagraphMode: Boolean,
    showStrongsInBible: Boolean,
    readingFamily: FontFamily,
    fontSizeSp: Float,
    lineHeightSp: Float,
    textAlign: TextAlign,
    maxTextWidth: Dp,
    onScrollPositionChanged: (verse: Int, scrollIndex: Int, scrollOffset: Int) -> Unit,
    onConsumeExplicitJump: () -> Unit,
    planNextLabel: String? = null,
    onOpenPlanNext: (() -> Unit)? = null,
    onSelectVerse: (Int) -> Unit,
    onStrongClick: (String) -> Unit,
    onChangeChapter: (Int) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyListState()
    var restoredKey by remember { mutableStateOf("") }
    var lastHandledJumpNonce by remember { mutableIntStateOf(0) }

    fun resolveVisibleVerseForIndex(idx: Int): Int {
        return if (bibleParagraphMode) {
            verseParagraphs.getOrNull(idx)?.firstOrNull()?.verse ?: 1
        } else {
            primaryVerses.getOrNull(idx)?.verse ?: 1
        }
    }

    // 1. Restore saved scroll position (pixel-exact when same mode, verse-exact when mode toggled) once chapter loads
    val chapterKey = "$currentBook|$currentChapter|$bibleParagraphMode"
    LaunchedEffect(chapterKey, primaryVerses.size) {
        if (primaryVerses.isEmpty()) return@LaunchedEffect
        if (restoredKey == chapterKey) return@LaunchedEffect
        val maxIdx = (if (bibleParagraphMode) verseParagraphs.size else primaryVerses.size) - 1
        if (maxIdx < 0) return@LaunchedEffect

        val jumpV = if (explicitJumpNonce > lastHandledJumpNonce) explicitJumpVerse else null
        if (jumpV != null) {
            lastHandledJumpNonce = explicitJumpNonce
            val idx = if (bibleParagraphMode) {
                verseParagraphs.indexOfFirst { para -> para.any { it.verse == jumpV } }
            } else {
                primaryVerses.indexOfFirst { it.verse == jumpV }
            }
            if (idx in 0..maxIdx) {
                runCatching { listState.scrollToItem(idx, 0) }
            }
            onConsumeExplicitJump()
        } else if (savedParagraphModeAtScroll == bibleParagraphMode && (savedScrollIndex > 0 || savedScrollOffset > 0)) {
            val safeIdx = savedScrollIndex.coerceIn(0, maxIdx)
            val safeOff = if (safeIdx == savedScrollIndex) savedScrollOffset.coerceAtLeast(0) else 0
            runCatching { listState.scrollToItem(safeIdx, safeOff) }
        } else if (savedScrollVerse > 1) {
            val idx = if (bibleParagraphMode) {
                verseParagraphs.indexOfFirst { para -> para.any { it.verse == savedScrollVerse } }
            } else {
                primaryVerses.indexOfFirst { it.verse == savedScrollVerse }
            }
            if (idx in 0..maxIdx) {
                runCatching { listState.scrollToItem(idx, 0) }
            } else {
                runCatching { listState.scrollToItem(0, 0) }
            }
        } else {
            runCatching { listState.scrollToItem(0, 0) }
        }
        restoredKey = chapterKey
    }

    // 2. Handle explicit verse jump while already inside the same chapter
    LaunchedEffect(explicitJumpNonce, primaryVerses.size) {
        val jumpV = explicitJumpVerse ?: return@LaunchedEffect
        if (explicitJumpNonce <= lastHandledJumpNonce || primaryVerses.isEmpty()) return@LaunchedEffect
        val maxIdx = (if (bibleParagraphMode) verseParagraphs.size else primaryVerses.size) - 1
        val idx = if (bibleParagraphMode) {
            verseParagraphs.indexOfFirst { para -> para.any { it.verse == jumpV } }
        } else {
            primaryVerses.indexOfFirst { it.verse == jumpV }
        }
        if (idx in 0..maxIdx) {
            runCatching { listState.scrollToItem(idx, 0) }
            lastHandledJumpNonce = explicitJumpNonce
            restoredKey = chapterKey
            onConsumeExplicitJump()
        }
    }

    // 3. Continuously persist scroll position (debounced while scrolling, immediate on scroll end & dispose)
    LaunchedEffect(chapterKey, primaryVerses.size) {
        if (primaryVerses.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            Triple(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
                listState.isScrollInProgress
            )
        }
            .distinctUntilChanged()
            .debounce { (_, _, scrolling) -> if (scrolling) 180L else 0L }
            .collect { (idx, off, _) ->
                if (restoredKey == chapterKey && primaryVerses.isNotEmpty()) {
                    val v = resolveVisibleVerseForIndex(idx)
                    onScrollPositionChanged(v, idx, off)
                }
            }
    }

    DisposableEffect(chapterKey, primaryVerses.size) {
        onDispose {
            if (restoredKey == chapterKey && primaryVerses.isNotEmpty()) {
                val idx = listState.firstVisibleItemIndex
                val off = listState.firstVisibleItemScrollOffset
                val v = resolveVisibleVerseForIndex(idx)
                onScrollPositionChanged(v, idx, off)
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = maxTextWidth),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 6.dp,
                bottom = navBarBottom + 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (bibleParagraphMode) 10.dp else 2.dp)
        ) {
            if (primaryVerses.isEmpty()) {
                item(key = "empty_chapter") {
                    Text(
                        text = "Dieses Kapitel ist in „${activeModule.shortBadge}“ nicht enthalten.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted),
                        modifier = Modifier.padding(vertical = 16.dp, horizontal = 2.dp)
                    )
                }
            } else if (bibleParagraphMode) {
                // Absatz (</pb>) Mode: flowing paragraphs, safe pointerInput hit-testing per verse
                itemsIndexed(
                    items = verseParagraphs,
                    key = { idx, _ -> "para_${currentBook}_${currentChapter}_$idx" }
                ) { _, paragraphVerses ->
                    BibleParagraphBlock(
                        paragraphVerses = paragraphVerses,
                        selectedVerse = selectedVerse,
                        showStrongsInBible = showStrongsInBible,
                        readingFamily = readingFamily,
                        fontSizeSp = fontSizeSp,
                        lineHeightSp = lineHeightSp,
                        textAlign = textAlign,
                        onTapVerse = onSelectVerse,
                        onStrongClick = onStrongClick
                    )
                }
            } else {
                // Vers-für-Vers Mode: crisp rows with clean verse numbers (+ optional inline Strong's)
                itemsIndexed(
                    items = primaryVerses,
                    key = { idx, line -> "v_${currentBook}_${currentChapter}_${line.verse}_$idx" }
                ) { _, line ->
                    val isHighlighted = selectedVerse == line.verse
                    val highlightBg = if (palette.isDark) {
                        Color(0xFF4A3D1F).copy(alpha = 0.55f)
                    } else {
                        Color(0xFFF6E7BE).copy(alpha = 0.72f)
                    }
                    val verseShape = RoundedCornerShape(7.dp)
                    val hasInlineStrongs = showStrongsInBible && line.strongSpans.isNotEmpty()
                    val annotated = remember(line, palette, fontSizeSp, hasInlineStrongs) {
                        val supSize = (fontSizeSp * 0.66f).coerceIn(10f, 16f).sp
                        buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = palette.verseText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = supSize,
                                    baselineShift = BaselineShift.Superscript
                                )
                            ) {
                                append("${line.verse}")
                            }
                            append("\u00A0")
                            appendVerseWithInlineStrongs(
                                line = line,
                                showStrongs = hasInlineStrongs,
                                supSize = supSize,
                                strongColor = palette.symbolText
                            )
                        }
                    }
                    var verseTextLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(verseShape)
                            .background(if (isHighlighted) highlightBg else Color.Transparent)
                            .then(
                                if (isHighlighted) {
                                    Modifier.border(
                                        1.dp,
                                        palette.accent.copy(alpha = 0.25f),
                                        verseShape
                                    )
                                } else Modifier
                            )
                            .then(
                                if (!hasInlineStrongs) {
                                    Modifier.clickable { onSelectVerse(line.verse) }
                                } else Modifier
                            )
                            .padding(
                                horizontal = if (isHighlighted) 8.dp else 2.dp,
                                vertical = if (isHighlighted) 5.dp else 3.dp
                            )
                            .testTag("bible_verse_row_${line.verse}")
                    ) {
                        Text(
                            text = annotated,
                            onTextLayout = { verseTextLayout = it },
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = readingFamily,
                                color = palette.text,
                                fontSize = fontSizeSp.sp,
                                lineHeight = lineHeightSp.sp,
                                textAlign = textAlign
                            ),
                            modifier = if (hasInlineStrongs) {
                                Modifier
                                    .fillMaxWidth()
                                    .pointerInput(annotated, line.verse, onSelectVerse, onStrongClick) {
                                        detectTapGestures { offset ->
                                            val layout = verseTextLayout
                                            if (layout != null && annotated.isNotEmpty()) {
                                                val charOffset = runCatching {
                                                    layout.getOffsetForPosition(offset)
                                                }.getOrNull()
                                                if (charOffset != null) {
                                                    val clamped = charOffset.coerceIn(0, annotated.length - 1)
                                                    val strongCode = annotated
                                                        .getStringAnnotations(tag = STRONG_TAG, start = clamped, end = clamped)
                                                        .firstOrNull()
                                                        ?.item
                                                        ?: if (clamped > 0) {
                                                            annotated
                                                                .getStringAnnotations(tag = STRONG_TAG, start = clamped - 1, end = clamped - 1)
                                                                .firstOrNull()
                                                                ?.item
                                                        } else null
                                                    if (!strongCode.isNullOrBlank()) {
                                                        onStrongClick(strongCode)
                                                        return@detectTapGestures
                                                    }
                                                }
                                            }
                                            onSelectVerse(line.verse)
                                        }
                                    }
                            } else {
                                Modifier
                            }
                        )
                    }
                }
            }

            // Nächster Leseplan-Abschnitt am Kapitelende
            if (planNextLabel != null && onOpenPlanNext != null) {
                item(key = "plan_next_reading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceFloating)
                            .clickable(onClick = onOpenPlanNext)
                            .padding(horizontal = 12.dp, vertical = 11.dp)
                            .testTag("plan_next_reading"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Nächstes im Leseplan: $planNextLabel",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = palette.text,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Zum nächsten Leseplan-Abschnitt",
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Compact Chapter Prev/Next Row
            item(key = "chapter_end_nav") {
                val prevCh = availableChapters.lastOrNull { it < currentChapter }
                val nextCh = availableChapters.firstOrNull { it > currentChapter }
                if (prevCh != null || nextCh != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (prevCh != null) {
                            SanctuaryGlassPill(containerColor = palette.surface, compact = true) {
                                SanctuaryPillTabItem(
                                    label = "Kap. $prevCh",
                                    icon = Icons.Outlined.ChevronLeft,
                                    selected = false,
                                    onClick = { onChangeChapter(prevCh) }
                                )
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        if (nextCh != null) {
                            SanctuaryGlassPill(containerColor = palette.surface, compact = true) {
                                SanctuaryPillTabItem(
                                    label = "Kap. $nextCh",
                                    icon = Icons.Outlined.ChevronRight,
                                    selected = false,
                                    onClick = { onChangeChapter(nextCh) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Paragraph block for Absatz (</pb>) mode using StringAnnotation + pointerInput hit-testing
 * instead of LinkAnnotation.Clickable (avoids Compose 1.7.0 TextLinkScope crashes with
 * BaselineShift.Superscript + dynamic font/theme recomposition).
 */
@Composable
private fun BibleParagraphBlock(
    paragraphVerses: List<BibleVerseLine>,
    selectedVerse: Int?,
    showStrongsInBible: Boolean,
    readingFamily: FontFamily,
    fontSizeSp: Float,
    lineHeightSp: Float,
    textAlign: TextAlign,
    onTapVerse: (Int) -> Unit,
    onStrongClick: (String) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val highlightBg = if (palette.isDark) {
        Color(0xFF4A3D1F).copy(alpha = 0.55f)
    } else {
        Color(0xFFF6E7BE).copy(alpha = 0.72f)
    }
    val supSize = (fontSizeSp * 0.66f).coerceIn(10f, 16f).sp

    val annotatedParagraph = remember(
        paragraphVerses,
        selectedVerse,
        showStrongsInBible,
        palette,
        fontSizeSp
    ) {
        buildAnnotatedString {
            paragraphVerses.forEachIndexed { vIdx, line ->
                if (vIdx > 0) append(" ")
                val isHighlighted = selectedVerse == line.verse
                val startOffset = length
                withStyle(
                    SpanStyle(
                        background = if (isHighlighted) highlightBg else Color.Transparent
                    )
                ) {
                    withStyle(
                        SpanStyle(
                            color = palette.verseText,
                            fontWeight = FontWeight.Bold,
                            fontSize = supSize,
                            baselineShift = BaselineShift.Superscript
                        )
                    ) {
                        append("${line.verse}")
                    }
                    append("\u00A0")
                    appendVerseWithInlineStrongs(
                        line = line,
                        showStrongs = showStrongsInBible && line.strongSpans.isNotEmpty(),
                        supSize = supSize,
                        strongColor = palette.symbolText
                    )
                }
                addStringAnnotation(
                    tag = VERSE_TAG,
                    annotation = line.verse.toString(),
                    start = startOffset,
                    end = length
                )
            }
        }
    }

    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    Text(
        text = annotatedParagraph,
        onTextLayout = { textLayoutResult = it },
        style = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = readingFamily,
            color = palette.text,
            fontSize = fontSizeSp.sp,
            lineHeight = lineHeightSp.sp,
            textAlign = textAlign
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .pointerInput(annotatedParagraph, onTapVerse, onStrongClick) {
                detectTapGestures { offset ->
                    val layout = textLayoutResult ?: return@detectTapGestures
                    val charOffset = runCatching {
                        layout.getOffsetForPosition(offset)
                    }.getOrNull() ?: return@detectTapGestures
                    val clamped = charOffset.coerceIn(0, (annotatedParagraph.length - 1).coerceAtLeast(0))
                    val strongCode = annotatedParagraph
                        .getStringAnnotations(tag = STRONG_TAG, start = clamped, end = clamped)
                        .firstOrNull()
                        ?.item
                        ?: if (clamped > 0) {
                            annotatedParagraph
                                .getStringAnnotations(tag = STRONG_TAG, start = clamped - 1, end = clamped - 1)
                                .firstOrNull()
                                ?.item
                        } else null
                    if (!strongCode.isNullOrBlank()) {
                        onStrongClick(strongCode)
                        return@detectTapGestures
                    }
                    val verseNum = annotatedParagraph
                        .getStringAnnotations(tag = VERSE_TAG, start = clamped, end = clamped)
                        .firstOrNull()
                        ?.item
                        ?.toIntOrNull()
                        ?: paragraphVerses.firstOrNull()?.verse
                    if (verseNum != null) {
                        onTapVerse(verseNum)
                    }
                }
            }
    )
}

private fun AnnotatedString.Builder.appendVerseWithInlineStrongs(
    line: BibleVerseLine,
    showStrongs: Boolean,
    supSize: TextUnit,
    strongColor: Color
) {
    if (!showStrongs || line.strongSpans.isEmpty()) {
        append(line.text)
        return
    }
    line.strongSpans.forEachIndexed { idx, span ->
        if (idx > 0) append(" ")
        append(span.word)
        if (span.strongs.isNotEmpty()) {
            span.strongs.forEach { code ->
                append("\u2009")
                val tagStart = length
                withStyle(
                    SpanStyle(
                        color = strongColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = supSize,
                        baselineShift = BaselineShift.Superscript
                    )
                ) {
                    append(code)
                }
                addStringAnnotation(
                    tag = STRONG_TAG,
                    annotation = code,
                    start = tagStart,
                    end = length
                )
            }
        }
    }
}

private const val VERSE_TAG = "BIBLE_VERSE"
private const val STRONG_TAG = "BIBLE_STRONG"

private fun groupVersesIntoParagraphs(verses: List<BibleVerseLine>): List<List<BibleVerseLine>> {
    if (verses.isEmpty()) return emptyList()
    val result = mutableListOf<List<BibleVerseLine>>()
    var current = mutableListOf<BibleVerseLine>()
    for (v in verses) {
        if (v.startsNewParagraph && current.isNotEmpty()) {
            result.add(current)
            current = mutableListOf()
        }
        current.add(v)
        if (v.endsParagraph) {
            result.add(current)
            current = mutableListOf()
        }
    }
    if (current.isNotEmpty()) result.add(current)
    return result
}

internal enum class BibleBreadcrumbSegment { BOOK, CHAPTER, VERSE }

@Composable
internal fun BibleBreadcrumbPill(
    bookLabel: String,
    chapter: Int,
    verseNumber: Int?,
    activeSegment: BibleBreadcrumbSegment?,
    onClickBook: () -> Unit,
    onClickChapter: () -> Unit,
    onClickVerse: () -> Unit,
    modifier: Modifier = Modifier,
    fillMaxWidth: Boolean = false,
    compact: Boolean = false,
    onPrev: (() -> Unit)? = null,
    prevEnabled: Boolean = true,
    prevContentDescription: String = "Zurück",
    prevTestTag: String? = null,
    onNext: (() -> Unit)? = null,
    nextEnabled: Boolean = true,
    nextContentDescription: String = "Weiter",
    nextTestTag: String? = null
) {
    val palette = LocalSanctuaryColors.current
    val hasStepper = onPrev != null && onNext != null

    SanctuaryGlassPill(
        containerColor = palette.surface,
        horizontalPadding = 3.dp,
        compact = compact,
        modifier = modifier
            .then(if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier)
            .testTag("bible_breadcrumb_pill")
    ) {
        Row(
            modifier = if (fillMaxWidth) Modifier.weight(1f) else Modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            BreadcrumbSegmentButton(
                text = bookLabel,
                isBookTitle = fillMaxWidth,
                active = activeSegment == BibleBreadcrumbSegment.BOOK,
                onClick = onClickBook,
                testTag = "bible_crumb_book",
                modifier = if (fillMaxWidth) Modifier.weight(1f, fill = false) else Modifier
            )
            Text(
                text = "›",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = palette.muted.copy(alpha = 0.65f),
                    fontSize = 13.sp
                )
            )
            BreadcrumbSegmentButton(
                text = "$chapter",
                isBookTitle = false,
                active = activeSegment == BibleBreadcrumbSegment.CHAPTER,
                onClick = onClickChapter,
                testTag = "bible_crumb_chapter"
            )
            Text(
                text = "›",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = palette.muted.copy(alpha = 0.65f),
                    fontSize = 13.sp
                )
            )
            BreadcrumbSegmentButton(
                text = verseNumber?.toString() ?: "V.",
                isBookTitle = false,
                active = activeSegment == BibleBreadcrumbSegment.VERSE,
                onClick = onClickVerse,
                testTag = "bible_crumb_verse"
            )
        }

        if (hasStepper) {
            SanctuaryPillDivider()
            SanctuaryGlassIconButton(
                icon = Icons.Outlined.ChevronLeft,
                contentDescription = prevContentDescription,
                standalone = false,
                enabled = prevEnabled,
                onClick = onPrev!!,
                modifier = if (prevTestTag != null) Modifier.testTag(prevTestTag) else Modifier
            )
            SanctuaryGlassIconButton(
                icon = Icons.Outlined.ChevronRight,
                contentDescription = nextContentDescription,
                standalone = false,
                enabled = nextEnabled,
                onClick = onNext!!,
                modifier = if (nextTestTag != null) Modifier.testTag(nextTestTag) else Modifier
            )
        }
    }
}

@Composable
private fun BreadcrumbSegmentButton(
    text: String,
    isBookTitle: Boolean,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = if (isBookTitle) Alignment.CenterStart else Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .height(30.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (active) palette.navActiveBg else Color.Transparent)
                .padding(horizontal = if (isBookTitle) 8.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = if (isBookTitle) {
                    MaterialTheme.typography.titleSmall.copy(
                        fontFamily = LoraFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active) palette.accent else palette.text
                    )
                } else {
                    MaterialTheme.typography.labelMedium.copy(
                        fontSize = 13.sp,
                        color = if (active) palette.accent else palette.text,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                    )
                }
            )
        }
    }
}

@Composable
internal fun BibleShortNameModuleDropdown(
    expanded: Boolean,
    modules: List<SqliteBibleModule>,
    activeFileName: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onImportSqlite: (() -> Unit)? = null,
    onSyncFolder: (() -> Unit)? = null
) {
    val palette = LocalSanctuaryColors.current
    val hairline = palette.border.copy(alpha = 0.6f)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(10.dp),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        containerColor = palette.surfaceFloating,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.widthIn(min = 176.dp, max = 224.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            modules.forEachIndexed { idx, mod ->
                val isCurrent = mod.fileName.equals(activeFileName, ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .background(if (isCurrent) palette.navActiveBg.copy(alpha = 0.55f) else Color.Transparent)
                        .clickable {
                            onDismiss()
                            onSelect(mod.fileName)
                        }
                        .padding(start = 12.dp, end = if (onDelete != null) 4.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = mod.shortBadge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (isCurrent) palette.accent else palette.text,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                            )
                        )
                        if (mod.hasStrongs) {
                            Text(
                                text = "S",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = palette.symbolText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            )
                        }
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Aktiv",
                                tint = palette.accent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    if (onDelete != null) {
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.DeleteOutline,
                            contentDescription = "${mod.shortBadge} entfernen",
                            standalone = false,
                            tint = palette.muted,
                            onClick = {
                                onDismiss()
                                onDelete(mod.fileName)
                            }
                        )
                    }
                }
                if (idx < modules.lastIndex) {
                    HorizontalDivider(color = hairline, thickness = 0.5.dp)
                }
            }

            if (onImportSqlite != null || onSyncFolder != null) {
                if (modules.isNotEmpty()) {
                    HorizontalDivider(color = hairline, thickness = 0.5.dp)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (onImportSqlite != null) {
                        CompactDropdownAction(
                            icon = Icons.Outlined.Add,
                            label = ".sqlite3",
                            onClick = {
                                onDismiss()
                                onImportSqlite()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bible_reader_import_sqlite")
                        )
                    }
                    if (onSyncFolder != null) {
                        CompactDropdownAction(
                            icon = Icons.Outlined.Sync,
                            label = "Prüfen",
                            onClick = {
                                onDismiss()
                                onSyncFolder()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bible_reader_sync_folder")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BibleReaderOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpenTypography: () -> Unit,
    onOpenCommentaries: () -> Unit,
    onOpenDictionaries: () -> Unit,
    onImportSqliteBible: () -> Unit,
    onSyncBibleFolder: () -> Unit,
    onOpenBibleExplorer: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val hairline = palette.border.copy(alpha = 0.6f)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(10.dp),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        containerColor = palette.surfaceFloating,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.widthIn(min = 204.dp, max = 236.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CompactMenuRow(
                icon = Icons.Outlined.FormatSize,
                label = "Schriftbild & Lesemodus",
                onClick = {
                    onDismiss()
                    onOpenTypography()
                }
            )
            HorizontalDivider(color = hairline, thickness = 0.5.dp)
            CompactMenuRow(
                icon = Icons.AutoMirrored.Outlined.Comment,
                label = "Kommentare",
                onClick = {
                    onDismiss()
                    onOpenCommentaries()
                }
            )
            HorizontalDivider(color = hairline, thickness = 0.5.dp)
            CompactMenuRow(
                icon = Icons.Outlined.Translate,
                label = "Wörterbücher & Strong's",
                onClick = {
                    onDismiss()
                    onOpenDictionaries()
                }
            )
            HorizontalDivider(color = hairline, thickness = 0.5.dp)
            CompactMenuRow(
                icon = Icons.Outlined.Explore,
                label = "Bibleraten-Explorer",
                onClick = {
                    onDismiss()
                    onOpenBibleExplorer()
                }
            )
            HorizontalDivider(color = hairline, thickness = 0.5.dp)
            CompactMenuRow(
                icon = Icons.Outlined.Add,
                label = ".sqlite3 hinzufügen",
                onClick = {
                    onDismiss()
                    onImportSqliteBible()
                }
            )
            HorizontalDivider(color = hairline, thickness = 0.5.dp)
            CompactMenuRow(
                icon = Icons.Outlined.Sync,
                label = "Ordner „Bibel“ prüfen",
                onClick = {
                    onDismiss()
                    onSyncBibleFolder()
                }
            )
        }
    }
}

@Composable
private fun CompactDropdownAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelMedium.copy(
                color = palette.text,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}

@Composable
internal fun CompactMenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall.copy(
                color = palette.text,
                fontWeight = FontWeight.Medium
            )
        )
    }
}
