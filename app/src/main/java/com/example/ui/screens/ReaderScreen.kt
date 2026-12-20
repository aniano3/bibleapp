package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AttachmentStorageManager
import com.example.data.BibleRef
import com.example.data.CollectionItem
import com.example.data.CustomFontItem
import com.example.data.DisplaySettings
import com.example.data.DomainType
import com.example.data.EntryAttachment
import com.example.data.EntryEvent
import com.example.data.EntryReadingState
import com.example.data.EntryStatus
import com.example.data.JournalEntry
import com.example.data.PersonItem
import com.example.data.ReadingBookmark
import com.example.data.ReadingMode
import com.example.data.TextHighlight
import com.example.domain.BibleParser
import com.example.domain.ChapterSplitter
import com.example.domain.MarkdownBlock
import com.example.domain.MarkdownChapter
import com.example.domain.MarkdownParser
import com.example.domain.PersonMatcher
import com.example.domain.RelatedEntriesEngine
import com.example.ui.PulpitTimerState
import com.example.ui.components.AttachmentAddBar
import com.example.ui.components.AttachmentCardItem
import com.example.ui.components.AttachmentViewerHost
import com.example.ui.components.AttachmentsEmptyStateCard
import com.example.ui.components.LocalRightSidebarController
import com.example.ui.components.RightSidebarItem
import com.example.ui.components.RightSidebarSpec
import com.example.ui.components.BookmarksAndHighlightsSheet
import com.example.ui.components.DomainBadge
import com.example.ui.components.InBookSearchSheet
import com.example.ui.components.JournalBadge
import com.example.ui.components.ReaderDisplaySheet
import com.example.ui.components.ReaderNotesSheet
import com.example.ui.components.ReaderHighlightPopoverDialog
import com.example.ui.components.SanctuaryCard
import com.example.ui.components.SanctuaryControlTokens
import com.example.ui.components.SanctuaryDropdown
import com.example.ui.components.SanctuaryDropdownOption
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.StatusPill
import com.example.ui.components.buildEntryQuoteAttribution
import com.example.ui.components.extractSelectableSentences
import com.example.ui.components.formatGermanDate
import com.example.ui.components.rememberAttachmentStorage
import com.example.ui.components.rememberAttachmentViewerState
import com.example.ui.components.sanctuaryDropdownColor
import com.example.ui.components.sanctuaryMarkdownBlocks
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.resolveHeadingFontFamily
import com.example.ui.theme.resolveReadingFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private val READER_WHITESPACE_REGEX = Regex("""\s+""")

@OptIn(ExperimentalLayoutApi::class, FlowPreview::class)
@Composable
fun ReaderScreen(
    entry: JournalEntry,
    allEntries: List<JournalEntry>,
    collectionsById: Map<String, CollectionItem>,
    people: List<PersonItem>,
    readingState: EntryReadingState?,
    contextIds: List<String>,
    targetChapterIndex: Int? = null,
    targetProgress: Float? = null,
    targetQuote: String? = null,
    jumpNonce: Long = 0L,
    pulpitTimer: PulpitTimerState,
    isZenMode: Boolean,
    onToggleZenMode: () -> Unit,
    onUpdateDisplaySettings: ((DisplaySettings) -> DisplaySettings) -> Unit,
    onSaveReadingProgress: (Float, Int, String) -> Unit,
    onAddBookmark: (Int, Float, String, String) -> Unit,
    onRemoveBookmark: (ReadingBookmark) -> Unit,
    onUpdateBookmark: (ReadingBookmark) -> Unit = {},
    onToggleBookmarkPinned: (ReadingBookmark) -> Unit = {},
    onAddHighlight: (Int, String, String, String, List<String>) -> Unit,
    onUpdateHighlight: (TextHighlight) -> Unit = {},
    onRemoveHighlight: (TextHighlight) -> Unit,
    onPostMessage: (String) -> Unit = {},
    onResetReadingProgress: () -> Unit,
    onBack: () -> Unit,
    onOpenOtherEntry: (String) -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopyMarkdown: () -> Unit,
    onExportMarkdown: () -> Unit,
    onExportPdf: () -> Unit,
    onExportPng: () -> Unit,
    onTogglePulpitMode: () -> Unit,
    onTogglePulpitTimer: () -> Unit,
    onResetPulpitTimer: () -> Unit,
    onVerseClick: (BibleRef) -> Unit,
    onPersonClick: (PersonItem) -> Unit,
    onToggleChecklist: (Int) -> Unit,
    onUploadCustomFont: () -> Unit = {},
    onDeleteCustomFont: (CustomFontItem) -> Unit = {},
    attachments: List<EntryAttachment> = emptyList(),
    onPickImagesVideos: () -> Unit = {},
    onPickAudio: () -> Unit = {},
    onPickPdf: () -> Unit = {},
    onPickAnyFiles: () -> Unit = {},
    onExportAttachment: (EntryAttachment) -> Unit = {},
    onRenameAttachment: (EntryAttachment, String) -> Unit = { _, _ -> },
    onDeleteAttachment: (EntryAttachment) -> Unit = {},
    bottomDockInsetDp: Dp = 0.dp
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val attachmentStorage = rememberAttachmentStorage()
    val viewerState = rememberAttachmentViewerState()
    val coroutineScope = rememberCoroutineScope()

    val readingFontFamily = remember(display.readingFont, display.customFontId, display.customFonts) {
        resolveReadingFontFamily(context, display)
    }
    val headingFontFamily = remember(display.readingFont, display.customFontId, display.customFonts) {
        resolveHeadingFontFamily(context, display)
    }

    var activePanel by remember(entry.id) { mutableStateOf("content") }
    val rightSidebarController = LocalRightSidebarController.current
    var bibleFilter by remember(entry.id) { mutableStateOf("all") }
    var showDisplaySheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showMarksSheet by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var inBookSearchQuery by remember(entry.id) { mutableStateOf("") }
    var activePopoverHighlightId by remember(entry.id) { mutableStateOf<String?>(null) }
    var pendingNewHighlightParagraph by remember(entry.id) { mutableStateOf<String?>(null) }

    val entryAttribution = remember(entry.id, entry.title, entry.subtitle, entry.domain, entry.bibleRef, entry.primaryText, entry.date) {
        buildEntryQuoteAttribution(entry)
    }
    val availableHighlightTags = remember(entry.tags, allEntries, readingState?.highlights) {
        buildSet {
            addAll(entry.tags)
            readingState?.highlights?.forEach { addAll(it.tags) }
            allEntries.take(80).forEach { addAll(it.tags) }
        }.filter { it.isNotBlank() }.take(18)
    }

    val collection: CollectionItem? = if (entry.domain == DomainType.JOURNAL || entry.domain == DomainType.EBOOK) {
        entry.collectionId?.let { collectionsById[it] }
    } else null
    val scope = remember(entry.id, entry.updated, entry.bibleRef, entry.primaryText) {
        BibleParser.getEntryScope(entry)
    }
    val totalMinutes = remember(entry.id, entry.content.length) {
        MarkdownParser.estimateReadingMinutes(entry.content)
    }

    val isPagedActive = display.readingMode == ReadingMode.PAGED && !pulpitTimer.isActive && activePanel == "content"

    // Off-main-thread cached async parsing for large .md books so opening & re-opening is instantaneous
    val fallbackChapters = remember(entry.id, entry.title, totalMinutes) {
        listOf(
            MarkdownChapter(
                index = 0,
                title = entry.title.ifBlank { "Eintrag" },
                level = 1,
                headId = "ch-0",
                markdown = entry.content,
                charCount = entry.content.length,
                readingMinutes = totalMinutes,
                headings = emptyList()
            )
        )
    }
    val chaptersState by produceState(
        initialValue = fallbackChapters to (entry.content.length <= 4000),
        entry.id,
        entry.updated,
        entry.content.length,
        display.chapterSplitLevel
    ) {
        val cacheKey = "${entry.id}|${entry.updated}|${entry.content.length}|${display.chapterSplitLevel}"
        value = withContext(Dispatchers.Default) {
            ChapterSplitter.splitIntoChaptersCached(
                cacheKey = cacheKey,
                markdown = entry.content,
                fallbackTitle = entry.title,
                forceLevel = display.chapterSplitLevel
            ) to true
        }
    }
    val chapters = chaptersState.first
    val chaptersReady = chaptersState.second

    val initialBlocks = remember(entry.id, entry.updated, display.keepLineBreaks, isPagedActive) {
        if (!isPagedActive && entry.content.length <= 4000) {
            MarkdownParser.parseBlocks(entry.content, display.keepLineBreaks)
        } else emptyList()
    }
    // Skip full-document block parsing completely while in PAGED e-book mode (saves 100% of full-doc parse!)
    val blocksState by produceState(
        initialValue = initialBlocks to (isPagedActive || entry.content.length <= 4000),
        entry.id,
        entry.updated,
        entry.content.length,
        display.keepLineBreaks,
        isPagedActive
    ) {
        value = when {
            isPagedActive -> emptyList<MarkdownBlock>() to false
            entry.content.length <= 4000 -> initialBlocks to true
            else -> withContext(Dispatchers.Default) {
                val cacheKey = "${entry.id}|${entry.updated}|${entry.content.length}|${display.keepLineBreaks}"
                MarkdownParser.parseBlocksCached(cacheKey, entry.content, display.keepLineBreaks) to true
            }
        }
    }
    val parsedBlocks = blocksState.first
    val blocksReady = blocksState.second
    val isBlocksLoading = !isPagedActive && entry.content.isNotBlank() && !blocksReady

    val headingBlockIndexMap = remember(parsedBlocks) {
        buildMap<String, Int> {
            parsedBlocks.forEachIndexed { idx, b ->
                if (b is MarkdownBlock.Heading) put(b.id, idx)
            }
        }
    }

    val allRefs by produceState(
        initialValue = emptyList<BibleRef>(),
        entry.id,
        entry.updated,
        entry.content.length
    ) {
        value = withContext(Dispatchers.Default) {
            BibleParser.getEntryAllRefs(entry)
        }
    }

    val allowsPeopleForEntry = PersonMatcher.allowsPeople(entry.domain)
    val recognizedPeople by produceState(
        initialValue = emptyList<PersonItem>(),
        entry.id,
        entry.updated,
        people,
        allowsPeopleForEntry
    ) {
        value = if (!allowsPeopleForEntry || people.isEmpty()) {
            emptyList()
        } else {
            withContext(Dispatchers.Default) {
                PersonMatcher.extractEntryPeople(entry, people)
            }
        }
    }

    // Only scan all entries for Related matches once the user actually opens the "Verwandt" tab
    val related by produceState(
        initialValue = emptyList<com.example.domain.RelatedEntryMatch>(),
        entry.id,
        allEntries.size,
        people.size,
        activePanel == "related"
    ) {
        if (activePanel != "related") return@produceState
        value = withContext(Dispatchers.Default) {
            RelatedEntriesEngine.findRelated(entry, allEntries, people)
        }
    }

    val outline = remember(chapters) {
        chapters.flatMap { ch ->
            if (ch.headings.isNotEmpty()) ch.headings
            else listOf(com.example.domain.OutlineHeading(1, ch.title, ch.headId, ch.index))
        }
    }
    val outlineTreeNodes = remember(outline) { buildOutlineTree(outline) }
    val collapsedOutlineIndices = remember(entry.id) { mutableStateMapOf<Int, Boolean>() }
    val visibleOutlineNodes = remember(outlineTreeNodes, collapsedOutlineIndices.toMap()) {
        filterVisibleOutlineNodes(outlineTreeNodes, collapsedOutlineIndices)
    }
    val (atBibleCount, ntBibleCount) = remember(allRefs) {
        var at = 0
        var nt = 0
        for (ref in allRefs) {
            when (BibleParser.BOOK_BY_NAME[ref.book]?.testament) {
                "at" -> at++
                "nt" -> nt++
            }
        }
        at to nt
    }
    val compactBibleGroups = remember(allRefs, bibleFilter) {
        buildCompactBookRefGroups(allRefs, bibleFilter)
    }
    val (_, statusFg) = palette.statusColors(entry.status)

    val currentIdx = remember(entry.id, contextIds) { contextIds.indexOf(entry.id) }
    val prevId = if (currentIdx > 0) contextIds[currentIdx - 1] else null
    val nextId = if (currentIdx >= 0 && currentIdx < contextIds.lastIndex) contextIds[currentIdx + 1] else null

    val initialChapter = (targetChapterIndex ?: readingState?.chapterIndex ?: 0)
        .coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
    var currentChapterIdx by remember(entry.id) { mutableIntStateOf(initialChapter) }
    var liveProgress by remember(entry.id) { mutableFloatStateOf(targetProgress ?: readingState?.progress ?: 0f) }
    val lastSavedPct = remember(entry.id) { mutableFloatStateOf(readingState?.progress ?: 0f) }
    val lastSavedCh = remember(entry.id) { mutableIntStateOf(readingState?.chapterIndex ?: 0) }

    val lazyListState = rememberLazyListState()
    var savedContentScrollIdx by remember(entry.id) { mutableIntStateOf(0) }
    var savedContentScrollOffset by remember(entry.id) { mutableIntStateOf(0) }
    val showFloatingScrollBar by remember(isPagedActive, isZenMode, pulpitTimer.isActive) {
        derivedStateOf {
            !isPagedActive && !isZenMode && !pulpitTimer.isActive && (
                lazyListState.firstVisibleItemIndex >= 1
                )
        }
    }
    val pagerState = rememberPagerState(
        initialPage = initialChapter,
        pageCount = { chapters.size.coerceAtLeast(1) }
    )
    val visibleSnippetByPage = remember(entry.id) { mutableStateMapOf<Int, String>() }
    val visibleProgressByPage = remember(entry.id) { mutableStateMapOf<Int, Float>() }

    var pendingJump by remember(entry.id, jumpNonce) {
        mutableStateOf(
            if (targetChapterIndex != null || targetProgress != null || !targetQuote.isNullOrBlank()) {
                JumpTarget(targetChapterIndex, targetProgress, targetQuote, jumpNonce)
            } else null
        )
    }
    var pendingPageBlockJump by remember(entry.id, jumpNonce) {
        mutableStateOf<Triple<Int, String?, Float?>?>(null)
    }
    var didApplyInitialRestore by remember(entry.id, jumpNonce) { mutableStateOf(false) }
    var jumpHighlightedScrollBlock by remember(entry.id, jumpNonce) { mutableStateOf<Int?>(null) }
    var jumpHighlightedPagedBlock by remember(entry.id, jumpNonce) { mutableStateOf<Pair<Int, Int>?>(null) }

    LaunchedEffect(jumpHighlightedScrollBlock) {
        if (jumpHighlightedScrollBlock != null) {
            kotlinx.coroutines.delay(3600L)
            jumpHighlightedScrollBlock = null
        }
    }
    LaunchedEffect(jumpHighlightedPagedBlock) {
        if (jumpHighlightedPagedBlock != null) {
            kotlinx.coroutines.delay(3600L)
            jumpHighlightedPagedBlock = null
        }
    }

    val maxWidthDp = when (display.textWidthLevel) {
        0 -> 540.dp
        2 -> 900.dp
        else -> 720.dp
    }

    val contentStartIndex = remember(isZenMode, pulpitTimer.isActive) {
        (if (!isZenMode) 1 else 0) +
            (if (pulpitTimer.isActive) 1 else 0)
    }

    val readerMetaSummary = remember(entry.domain, entry.subtitle, entry.date, entry.status, totalMinutes, chapters.size, collection?.name) {
        buildList {
            add(entry.domain.label)
            if (entry.domain == DomainType.EBOOK && entry.subtitle.isNotBlank()) add(entry.subtitle)
            collection?.name?.takeIf { it.isNotBlank() }?.let { add(it) }
            if (EntryStatus.forDomain(entry.domain).isNotEmpty()) add(entry.status.label)
            if (entry.date.isNotBlank()) add(formatGermanDate(entry.date))
            add("$totalMinutes Min.")
            if (chapters.size > 1) add("${chapters.size} Kap.")
        }.joinToString(" · ")
    }

    // Apply explicit jump OR initial saved-position restore once chapters & blocks finish parsing
    LaunchedEffect(
        entry.id,
        pendingJump,
        isPagedActive,
        chaptersReady,
        blocksReady,
        chapters.size,
        parsedBlocks.size,
        contentStartIndex
    ) {
        val jump = pendingJump
        if (jump != null) {
            if (!chaptersReady) return@LaunchedEffect
            if (isPagedActive) {
                val targetPage = resolveTargetChapterPage(jump, chapters)
                currentChapterIdx = targetPage
                if (pagerState.currentPage != targetPage) {
                    pagerState.scrollToPage(targetPage)
                }
                pendingPageBlockJump = if (!jump.quote.isNullOrBlank() || jump.progress != null) {
                    Triple(targetPage, jump.quote, jump.progress)
                } else null
                pendingJump = null
                didApplyInitialRestore = true
            } else {
                if (!blocksReady) return@LaunchedEffect
                if (parsedBlocks.isNotEmpty()) {
                    val startHint = jump.chapterIndex?.let { chIdx ->
                        val safeCh = chIdx.coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
                        chapters.getOrNull(safeCh)?.headings?.firstOrNull()?.id?.let { headingBlockIndexMap[it] }
                            ?: if (chapters.size <= 1) 0
                            else ((safeCh.toFloat() / chapters.size.toFloat()) * parsedBlocks.lastIndex).roundToInt()
                    } ?: jump.progress?.let { p ->
                        ((p.coerceIn(0f, 1f) * parsedBlocks.lastIndex).roundToInt() - 10)
                            .coerceIn(0, parsedBlocks.lastIndex)
                    } ?: 0
                    val blockIdx = findBlockIndex(parsedBlocks, jump.quote, jump.progress, startHint)
                    val chIdx = chapterIndexForBlock(blockIdx, chapters, headingBlockIndexMap, parsedBlocks.size)
                    currentChapterIdx = chIdx
                    val itemIdx = (contentStartIndex + blockIdx).coerceIn(0, contentStartIndex + parsedBlocks.lastIndex)
                    lazyListState.scrollToItem(itemIdx, scrollOffset = -96)
                    if (!jump.quote.isNullOrBlank()) {
                        jumpHighlightedScrollBlock = blockIdx
                    }
                }
                pendingJump = null
                didApplyInitialRestore = true
            }
        } else if (!didApplyInitialRestore && chaptersReady && (isPagedActive || blocksReady)) {
            val savedCh = (readingState?.chapterIndex ?: 0).coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
            val savedProg = readingState?.progress ?: 0f
            didApplyInitialRestore = true
            if (isPagedActive) {
                if (savedCh > 0 && chapters.size > 1) {
                    currentChapterIdx = savedCh
                    pagerState.scrollToPage(savedCh)
                }
                if (savedProg > 0.01f) {
                    pendingPageBlockJump = Triple(savedCh, null, savedProg)
                }
            } else if (parsedBlocks.isNotEmpty() && savedProg > 0.01f) {
                val targetBlock = (savedProg.coerceIn(0f, 1f) * parsedBlocks.lastIndex).roundToInt()
                val chIdx = chapterIndexForBlock(targetBlock, chapters, headingBlockIndexMap, parsedBlocks.size)
                currentChapterIdx = chIdx
                lazyListState.scrollToItem(
                    (contentStartIndex + targetBlock).coerceIn(0, contentStartIndex + parsedBlocks.lastIndex)
                )
            }
        }
    }

    // Track scroll progress in SCROLL mode (debounced 1200ms + delta check to prevent DB churn)
    LaunchedEffect(entry.id, isPagedActive, parsedBlocks.size, chapters.size, contentStartIndex) {
        if (!isPagedActive && parsedBlocks.isNotEmpty()) {
            snapshotFlow {
                val total = parsedBlocks.size
                val layoutInfo = lazyListState.layoutInfo
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                val firstVisible = lazyListState.firstVisibleItemIndex
                val blockPos = (firstVisible - contentStartIndex).coerceIn(0, (total - 1).coerceAtLeast(0))
                val pct = if (lastVisible >= contentStartIndex + total - 1 && !lazyListState.canScrollForward) {
                    1f
                } else {
                    (blockPos.toFloat() / (total - 1).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                }
                pct to blockPos
            }
                .debounce(1200)
                .collect { (pct, blockPos) ->
                    liveProgress = pct
                    val chIdx = chapterIndexForBlock(blockPos, chapters, headingBlockIndexMap, parsedBlocks.size)
                    currentChapterIdx = chIdx
                    if (didApplyInitialRestore && (abs(pct - lastSavedPct.floatValue) >= 0.015f || chIdx != lastSavedCh.intValue)) {
                        lastSavedPct.floatValue = pct
                        lastSavedCh.intValue = chIdx
                        val chTitle = chapters.getOrNull(chIdx)?.title ?: entry.title
                        onSaveReadingProgress(pct, chIdx, chTitle)
                    }
                }
        }
    }

    // Track page progress in PAGED mode
    LaunchedEffect(entry.id, isPagedActive, pagerState, chapters.size) {
        if (isPagedActive) {
            snapshotFlow {
                val pageIdx = pagerState.currentPage.coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
                val localPct = visibleProgressByPage[pageIdx] ?: 0f
                pageIdx to localPct
            }
                .debounce(400)
                .collect { (safeIdx, localPct) ->
                    currentChapterIdx = safeIdx
                    val pct = if (chapters.size <= 1) {
                        localPct.coerceIn(0f, 1f)
                    } else {
                        ((safeIdx + localPct) / chapters.size.toFloat()).coerceIn(0f, 1f)
                    }
                    liveProgress = pct
                    if (didApplyInitialRestore && (abs(pct - lastSavedPct.floatValue) >= 0.01f || safeIdx != lastSavedCh.intValue)) {
                        lastSavedPct.floatValue = pct
                        lastSavedCh.intValue = safeIdx
                        val chTitle = chapters.getOrNull(safeIdx)?.title ?: entry.title
                        onSaveReadingProgress(pct, safeIdx, chTitle)
                    }
                }
        }
    }

    val currentChapter = chapters.getOrNull(currentChapterIdx) ?: chapters.first()
    val hasBookmarksOrHighlights = (readingState?.bookmarks?.isNotEmpty() == true) || (readingState?.highlights?.isNotEmpty() == true)

    fun jumpToExact(chapterIdx: Int?, progress: Float?, quote: String?) {
        activePanel = "content"
        pendingJump = JumpTarget(chapterIdx, progress, quote, nonce = System.nanoTime())
    }

    fun jumpToHeading(targetIdx: Int, targetHeadingId: String? = null) {
        val safe = targetIdx.coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
        activePanel = "content"
        currentChapterIdx = safe
        coroutineScope.launch {
            if (display.readingMode == ReadingMode.PAGED) {
                pendingPageBlockJump = Triple(safe, null, 0f)
                pagerState.animateScrollToPage(safe)
            } else {
                val headingId = targetHeadingId ?: chapters.getOrNull(safe)?.headings?.firstOrNull()?.id
                val blockIdx = headingId?.let { headingBlockIndexMap[it] }
                if (blockIdx != null) {
                    lazyListState.animateScrollToItem(contentStartIndex + blockIdx)
                } else {
                    val ratio = if (chapters.size <= 1) 0f else safe.toFloat() / chapters.size.toFloat()
                    val approxIdx = contentStartIndex + (parsedBlocks.size * ratio).toInt()
                    lazyListState.animateScrollToItem(
                        approxIdx.coerceIn(0, (contentStartIndex + parsedBlocks.lastIndex).coerceAtLeast(0))
                    )
                }
            }
        }
    }

    fun switchReaderTab(targetTab: String) {
        if (targetTab == "context") {
            rightSidebarController?.requestOpen()
            return
        }
        if (activePanel == targetTab) return
        if (!isPagedActive) {
            if (activePanel == "content") {
                savedContentScrollIdx = lazyListState.firstVisibleItemIndex
                savedContentScrollOffset = lazyListState.firstVisibleItemScrollOffset
            }
            activePanel = targetTab
            coroutineScope.launch {
                if (targetTab == "content") {
                    if (savedContentScrollIdx > 0 || savedContentScrollOffset > 0) {
                        lazyListState.scrollToItem(savedContentScrollIdx, savedContentScrollOffset)
                    }
                } else {
                    lazyListState.scrollToItem(0)
                }
            }
        } else {
            activePanel = targetTab
        }
    }

    fun backToContent() {
        activePanel = "content"
    }

    // Kontextfunktionen für die rechte Sidebar (ersetzt die frühere Tab-Leiste im Lesemodus)
    val readerSidebarSpec = RightSidebarSpec(
        title = entry.title.ifBlank { "Ohne Titel" },
        subtitle = readerMetaSummary,
        sections = listOf(
            "LESEN" to buildList {
                add(
                    RightSidebarItem(
                        id = "content",
                        label = "Text",
                        icon = Icons.Outlined.Article,
                        onClick = { backToContent() }
                    )
                )
                add(
                    RightSidebarItem(
                        id = "outline",
                        label = "Inhaltsverzeichnis",
                        icon = Icons.Outlined.FormatListNumbered,
                        badgeText = outline.size.toString(),
                        onClick = { switchReaderTab("outline") }
                    )
                )
                add(
                    RightSidebarItem(
                        id = "bible",
                        label = "Bibelstellen",
                        icon = Icons.Outlined.MenuBook,
                        badgeText = allRefs.size.toString(),
                        showZeroBadge = true,
                        onClick = { switchReaderTab("bible") }
                    )
                )
                if (allowsPeopleForEntry) {
                    add(
                        RightSidebarItem(
                            id = "people",
                            label = "Personen",
                            icon = Icons.Outlined.Group,
                            badgeText = recognizedPeople.size.toString(),
                            showZeroBadge = true,
                            onClick = { switchReaderTab("people") }
                        )
                    )
                }
                add(
                    RightSidebarItem(
                        id = "related",
                        label = "Vernetzt",
                        icon = Icons.Outlined.Hub,
                        badgeText = related.size.toString(),
                        showZeroBadge = true,
                        onClick = { switchReaderTab("related") }
                    )
                )
                add(
                    RightSidebarItem(
                        id = "attachments",
                        label = "Anhänge",
                        icon = Icons.Outlined.AttachFile,
                        badgeText = attachments.size.toString(),
                        showZeroBadge = true,
                        onClick = { switchReaderTab("attachments") }
                    )
                )
            },
            "WERKZEUGE" to listOf(
                RightSidebarItem(
                    id = "notes",
                    label = "Notizen",
                    icon = Icons.Outlined.EditNote,
                    badgeText = readingState?.highlights?.count { it.note.isNotBlank() }?.toString(),
                    onClick = { showNotesSheet = true }
                ),
                RightSidebarItem(
                    id = "search",
                    label = "Im Text suchen",
                    icon = Icons.Outlined.Search,
                    onClick = { showSearchSheet = true }
                ),
                RightSidebarItem(
                    id = "marks",
                    label = "Lesezeichen & Marker",
                    icon = if (hasBookmarksOrHighlights) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    onClick = { showMarksSheet = true }
                ),
                RightSidebarItem(
                    id = "display",
                    label = "Schriftbild & Layout",
                    icon = Icons.Outlined.TextFields,
                    onClick = { showDisplaySheet = true }
                ),
                RightSidebarItem(
                    id = "edit",
                    label = "Bearbeiten",
                    icon = Icons.Outlined.Edit,
                    onClick = onEdit
                ),
                RightSidebarItem(
                    id = "pin",
                    label = if (entry.pinned) "Anheftung lösen" else "Anheften",
                    icon = if (entry.pinned) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                    dotColor = if (entry.pinned) palette.star else null,
                    onClick = onTogglePin
                ),
                RightSidebarItem(
                    id = "zen",
                    label = if (isZenMode) "Fokus-Modus beenden" else "Fokus-Modus",
                    icon = if (isZenMode) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                    onClick = onToggleZenMode
                ),
                RightSidebarItem(
                    id = "pulpit",
                    label = if (pulpitTimer.isActive) "Kanzelmodus beenden" else "Kanzelmodus",
                    icon = Icons.Outlined.RecordVoiceOver,
                    onClick = onTogglePulpitMode
                )
            ),
            "EXPORT" to listOf(
                RightSidebarItem(
                    id = "copy",
                    label = "Inhalt kopieren",
                    icon = Icons.Outlined.ContentCopy,
                    onClick = onCopyMarkdown
                ),
                RightSidebarItem(
                    id = "markdown",
                    label = "Als Markdown exportieren",
                    icon = Icons.Outlined.Description,
                    onClick = onExportMarkdown
                ),
                RightSidebarItem(
                    id = "pdf",
                    label = "Als PDF drucken",
                    icon = Icons.Outlined.PictureAsPdf,
                    onClick = onExportPdf
                ),
                RightSidebarItem(
                    id = "png",
                    label = "Als PNG speichern",
                    icon = Icons.Outlined.Image,
                    onClick = onExportPng
                ),
                RightSidebarItem(
                    id = "delete",
                    label = "Löschen",
                    icon = Icons.Outlined.DeleteOutline,
                    dotColor = palette.danger,
                    onClick = onDelete
                )
            )
        ),
        footerLabel = if (prevId != null || nextId != null) "Vorheriger / nächster Eintrag" else null,
        onFooterClick = if (prevId != null || nextId != null) {
            { prevId?.let(onOpenOtherEntry) }
        } else null
    )

    DisposableEffect(rightSidebarController) {
        onDispose { rightSidebarController?.publish(null) }
    }
    androidx.compose.runtime.SideEffect {
        rightSidebarController?.publish(readerSidebarSpec)
    }

    fun jumpToChapter(targetIdx: Int) = jumpToHeading(targetIdx, null)

    Box(modifier = Modifier.fillMaxSize()) {
        // Top reading progress indicator
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isZenMode) Modifier.statusBarsPadding() else Modifier)
                .height(3.dp)
                .background(palette.surfaceFloating)
                .align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(liveProgress.coerceIn(0.02f, 1f))
                    .fillMaxHeight()
                    .background(palette.accent)
            )
        }

        if (isPagedActive) {
            // PAGED E-Book Mode (HorizontalPager across chapters)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isZenMode) Modifier.statusBarsPadding() else Modifier)
                    .padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!isZenMode && activePanel == "content") {
                    Column(
                        modifier = Modifier
                            .widthIn(max = maxWidthDp)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SanctuaryPageHeader(
                            title = entry.title.ifBlank { "Ohne Titel" },
                            maxLines = 2,
                            testTag = "reader_page_title"
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    val ch = chapters.getOrNull(page) ?: chapters.first()
                    val pageListState = rememberLazyListState()
                    val initialChBlocks = remember(entry.id, page, ch.markdown.length, display.keepLineBreaks) {
                        if (ch.markdown.length <= 4000) MarkdownParser.parseBlocks(ch.markdown, display.keepLineBreaks)
                        else emptyList()
                    }
                    val chBlocksState by produceState(
                        initialValue = initialChBlocks to (ch.markdown.length <= 4000),
                        entry.id,
                        page,
                        ch.markdown.length,
                        display.keepLineBreaks
                    ) {
                        value = if (ch.markdown.length <= 4000) {
                            initialChBlocks to true
                        } else {
                            withContext(Dispatchers.Default) {
                                val chCacheKey = "${entry.id}|${entry.updated}|p$page|${ch.markdown.length}|${display.keepLineBreaks}"
                                MarkdownParser.parseBlocksCached(chCacheKey, ch.markdown, display.keepLineBreaks) to true
                            }
                        }
                    }
                    val chBlocks = chBlocksState.first
                    val chBlocksReady = chBlocksState.second

                    // Track visible snippet & local progress inside this chapter page (debounced, precompiled regex)
                    LaunchedEffect(entry.id, page, chBlocksReady, chBlocks.size) {
                        if (chBlocksReady) {
                            snapshotFlow {
                                val total = chBlocks.size
                                val firstVis = pageListState.firstVisibleItemIndex
                                val bIdx = (firstVis - 1).coerceIn(0, (total - 1).coerceAtLeast(0))
                                val lastVis = pageListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                val localPct = when {
                                    total <= 1 -> 1f
                                    lastVis >= total && !pageListState.canScrollForward -> 1f
                                    else -> (bIdx.toFloat() / (total - 1).toFloat()).coerceIn(0f, 1f)
                                }
                                localPct to bIdx
                            }
                                .debounce(250)
                                .collect { (localPct, bIdx) ->
                                    visibleProgressByPage[page] = localPct
                                    val raw = chBlocks.getOrNull(bIdx)?.let(::plainTextForBlock).orEmpty()
                                        .replace(READER_WHITESPACE_REGEX, " ").trim()
                                    if (raw.isNotBlank()) visibleSnippetByPage[page] = raw
                                }
                        }
                    }

                    // Execute exact block jump inside this chapter page once blocks finish parsing
                    LaunchedEffect(pendingPageBlockJump, page, chBlocksReady, chBlocks.size) {
                        val target = pendingPageBlockJump
                        if (target != null && target.first == page && chBlocksReady) {
                            val (_, quote, bookProg) = target
                            if (chBlocks.isNotEmpty()) {
                                val withinPct = bookProg?.let { p ->
                                    if (chapters.size <= 1) p.coerceIn(0f, 1f)
                                    else ((p * chapters.size) - page).coerceIn(0f, 1f)
                                }
                                val bIdx = findBlockIndex(chBlocks, quote, withinPct, startHint = 0)
                                pageListState.scrollToItem((1 + bIdx).coerceIn(0, chBlocks.size), scrollOffset = -96)
                                if (!quote.isNullOrBlank()) {
                                    jumpHighlightedPagedBlock = page to bIdx
                                }
                            }
                            pendingPageBlockJump = null
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyColumn(
                            state = pageListState,
                            modifier = Modifier
                                .then(if (isZenMode) Modifier else Modifier.widthIn(max = maxWidthDp))
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(
                                start = if (isZenMode) 0.dp else 16.dp,
                                end = if (isZenMode) 0.dp else 16.dp,
                                top = if (isZenMode) 12.dp else 8.dp,
                                bottom = if (isZenMode) 48.dp else 148.dp
                            )
                        ) {
                            item(key = "pg_hdr_$page") {
                                if (chapters.size > 1) {
                                    Text(
                                        text = "KAPITEL ${page + 1} VON ${chapters.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = palette.muted,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.7.sp
                                        ),
                                        modifier = Modifier.padding(horizontal = if (isZenMode) 14.dp else 0.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                            }

                            if (ch.markdown.isNotBlank() && chBlocks.isEmpty()) {
                                item(key = "pg_loading_$page") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = palette.accent,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            } else {
                                sanctuaryMarkdownBlocks(
                                    blocks = chBlocks,
                                    keyPrefix = "${entry.id}_p$page",
                                    scopeBook = scope?.book,
                                    people = people,
                                    domain = entry.domain,
                                    palette = palette,
                                    display = display,
                                    isPulpitMode = false,
                                    isBorderless = true,
                                    highlights = readingState?.highlights ?: emptyList(),
                                    searchQuery = inBookSearchQuery,
                                    highlightedBlockIndex = jumpHighlightedPagedBlock?.takeIf { it.first == page }?.second,
                                    onVerseClick = onVerseClick,
                                    onPersonClick = onPersonClick,
                                    onHighlightClick = { activePopoverHighlightId = it.id },
                                    onParagraphLongClick = { para ->
                                        currentChapterIdx = page
                                        pendingNewHighlightParagraph = para
                                    },
                                    onToggleChecklist = onToggleChecklist,
                                    onCanvasTap = onToggleZenMode,
                                    customReadingFont = readingFontFamily,
                                    customHeadingFont = headingFontFamily
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // SCROLL Mode (Virtualized LazyColumn — smooth 60 FPS even on 300 KB+ Markdown e-books)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isZenMode) Modifier.statusBarsPadding() else Modifier),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .then(if (isZenMode) Modifier else Modifier.widthIn(max = maxWidthDp))
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = if (isZenMode) 0.dp else 12.dp,
                        end = if (isZenMode) 0.dp else 12.dp,
                        top = if (isZenMode) 12.dp else 6.dp,
                        bottom = if (isZenMode) 48.dp else 156.dp
                    )
                ) {
                    if (!isZenMode && activePanel == "content") {
                        item(key = "reader_unified_header") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SanctuaryPageHeader(
                                    title = entry.title.ifBlank { "Ohne Titel" },
                                    maxLines = 3,
                                    testTag = "reader_page_title"
                                )
                                if (pulpitTimer.isActive) {
                                    SanctuaryUnifiedActionBar(
                                        onBack = onBack,
                                        backTestTag = "reader_back_button"
                                    ) {
                                        SanctuaryGlassIconButton(
                                            icon = Icons.Outlined.RecordVoiceOver,
                                            contentDescription = "Kanzelmodus beenden",
                                            active = true,
                                            onClick = onTogglePulpitMode
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }

                    // Pulpit Mode Live Timer Banner
                    if (pulpitTimer.isActive) {
                        item(key = "reader_pulpit_banner") {
                            val mins = pulpitTimer.elapsedSeconds / 60
                            val secs = pulpitTimer.elapsedSeconds % 60
                            val timeStr = "%02d:%02d".format(mins, secs)
                            val targetSec = entry.targetMinutes * 60
                            val isOvertime = targetSec > 0 && pulpitTimer.elapsedSeconds > targetSec

                        SanctuaryCard(
                            cornerRadius = 11.dp,
                            containerColor = if (isOvertime) palette.dangerBg else palette.navActiveBg
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (isOvertime) "ZEIT ÜBERSCHRITTEN" else "KANZELMODUS · DISPLAY AN",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (isOvertime) palette.danger else palette.accent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = timeStr,
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                color = if (isOvertime) palette.danger else palette.text
                                            )
                                        )
                                        if (entry.targetMinutes > 0) {
                                            Text(
                                                text = "/ ${entry.targetMinutes} Min Ziel",
                                                style = MaterialTheme.typography.labelMedium.copy(color = palette.muted),
                                                modifier = Modifier.padding(bottom = 4.dp)
                                            )
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        onClick = onTogglePulpitTimer,
                                        shape = RoundedCornerShape(10.dp),
                                        color = palette.ctaBg,
                                        shadowElevation = 0.dp,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                if (pulpitTimer.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                                contentDescription = if (pulpitTimer.isRunning) "Timer pausieren" else "Timer starten",
                                                tint = palette.ctaText,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = onResetPulpitTimer,
                                        shape = RoundedCornerShape(10.dp),
                                        color = palette.surfaceFloating,
                                        border = BorderStroke(1.dp, palette.border),
                                        shadowElevation = 0.dp,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Outlined.Refresh,
                                                contentDescription = "Timer zurücksetzen",
                                                tint = palette.text,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                            Spacer(Modifier.height(10.dp))
                        }
                    }

                    // Inhalt: reiner Text oder Sidebar-Panel (nie Tab-Leiste)
                    when (if (isZenMode || pulpitTimer.isActive) "content" else activePanel) {
                        "content" -> {
                            if (entry.content.isBlank()) {
                                item(key = "reader_empty_content") {
                                    SanctuaryCard {
                                        Box(modifier = Modifier.padding(16.dp)) {
                                            Text(
                                                "Dieser Eintrag hat noch keinen Textinhalt.",
                                                style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted)
                                            )
                                        }
                                    }
                                }
                            } else if (isBlocksLoading) {
                                item(key = "reader_loading_content") {
                                    SanctuaryCard {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 36.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(
                                                color = palette.accent,
                                                strokeWidth = 2.5.dp,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                sanctuaryMarkdownBlocks(
                                    blocks = parsedBlocks,
                                    keyPrefix = entry.id,
                                    scopeBook = scope?.book,
                                    people = people,
                                    domain = entry.domain,
                                    palette = palette,
                                    display = display,
                                    isPulpitMode = pulpitTimer.isActive,
                                    isBorderless = true,
                                    highlights = readingState?.highlights ?: emptyList(),
                                    searchQuery = inBookSearchQuery,
                                    highlightedBlockIndex = jumpHighlightedScrollBlock,
                                    onVerseClick = onVerseClick,
                                    onPersonClick = onPersonClick,
                                    onHighlightClick = { activePopoverHighlightId = it.id },
                                    onParagraphLongClick = { para -> pendingNewHighlightParagraph = para },
                                    onToggleChecklist = onToggleChecklist,
                                    onCanvasTap = if (pulpitTimer.isActive) null else onToggleZenMode,
                                    customReadingFont = readingFontFamily,
                                    customHeadingFont = headingFontFamily
                                )
                            }
                        }

                        "outline" -> {
                            item(key = "reader_panel_back") {
                                ReaderPanelBackRow(onBack = { backToContent() })
                            }
                            readerCollapsibleOutlineItems(
                                treeNodes = outlineTreeNodes,
                                visibleNodes = visibleOutlineNodes,
                                chapterCount = chapters.size,
                                collapsedIndices = collapsedOutlineIndices,
                                palette = palette,
                                onJumpToHeading = { chIdx, headId -> jumpToHeading(chIdx, headId) }
                            )
                        }

                        "bible" -> {
                            item(key = "reader_panel_back") {
                                ReaderPanelBackRow(onBack = { backToContent() })
                            }
                            readerCompactBibleRefsItems(
                                allRefs = allRefs,
                                groups = compactBibleGroups,
                                bibleFilter = bibleFilter,
                                atCount = atBibleCount,
                                ntCount = ntBibleCount,
                                palette = palette,
                                onFilterChange = { bibleFilter = it },
                                onVerseClick = onVerseClick
                            )
                        }

                        "people" -> {
                            item(key = "reader_panel_back") {
                                ReaderPanelBackRow(onBack = { backToContent() })
                            }
                            item(key = "reader_people_tab") {
                            SanctuaryCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (recognizedPeople.isEmpty()) {
                                        Text(
                                            "Keine gespeicherten Personen in diesem Eintrag erkannt.",
                                            style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted)
                                        )
                                    } else {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            recognizedPeople.forEach { p ->
                                                Surface(
                                                    onClick = { onPersonClick(p) },
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = palette.personBg,
                                                    shadowElevation = 0.dp,
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Text(
                                                        text = p.name,
                                                        style = MaterialTheme.typography.labelLarge.copy(color = palette.personText),
                                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            }
                        }

                        "related" -> {
                            item(key = "reader_panel_back") {
                                ReaderPanelBackRow(onBack = { backToContent() })
                            }
                            item(key = "reader_related_tab") {
                            if (related.isEmpty()) {
                                SanctuaryCard {
                                    Text(
                                        "Noch keine vernetzten Einträge über gemeinsame Bibelstellen oder Personen gefunden.",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted),
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    related.forEach { m ->
                                        SanctuaryCard(
                                            onClick = { onOpenOtherEntry(m.entry.id) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    DomainBadge(m.entry.domain)
                                                    if (m.entry.date.isNotBlank()) {
                                                        Text(
                                                            formatGermanDate(m.entry.date),
                                                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    m.entry.title.ifBlank { "Ohne Titel" },
                                                    style = MaterialTheme.typography.titleSmall.copy(color = palette.text)
                                                )
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    m.reasons.forEach { reason ->
                                                        StatusPill(reason, palette.navActiveBg, palette.accent)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            }
                        }

                        "attachments" -> {
                            item(key = "reader_panel_back") {
                                ReaderPanelBackRow(onBack = { backToContent() })
                            }
                            item(key = "reader_attachments_bar") {
                                val totalBytes = remember(attachments) { attachments.sumOf { it.sizeBytes } }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AttachmentAddBar(
                                        onPickImagesVideos = onPickImagesVideos,
                                        onPickAudio = onPickAudio,
                                        onPickPdf = onPickPdf,
                                        onPickAnyFiles = onPickAnyFiles
                                    )
                                    if (attachments.isNotEmpty()) {
                                        Text(
                                            text = "${attachments.size} Anhänge · ${AttachmentStorageManager.formatFileSize(totalBytes)} lokal",
                                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                }
                            }
                            if (attachments.isEmpty()) {
                                item(key = "reader_attachments_empty") {
                                    AttachmentsEmptyStateCard()
                                }
                            } else {
                                items(attachments, key = { it.id }) { att ->
                                    Box(modifier = Modifier.padding(bottom = 8.dp)) {
                                        AttachmentCardItem(
                                            attachment = att,
                                            storage = attachmentStorage,
                                            viewerState = viewerState,
                                            onExportAttachment = onExportAttachment
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Sticky Quick-Access Bar in Scroll Mode (kontextabhängig, ohne Tabs)
        AnimatedVisibility(
            visible = showFloatingScrollBar,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            ReaderFloatingScrollBar(
                activeTab = activePanel,
                isPinned = entry.pinned,
                hasMarks = hasBookmarksOrHighlights,
                hasSearch = inBookSearchQuery.isNotBlank(),
                metaSummary = readerMetaSummary,
                prevId = prevId,
                nextId = nextId,
                onOpenOtherEntry = onOpenOtherEntry,
                onBack = onBack,
                onSelectTab = { switchReaderTab(it) },
                onScrollToTop = {
                    coroutineScope.launch { lazyListState.animateScrollToItem(0) }
                },
                onEdit = onEdit,
                onCopyMarkdown = onCopyMarkdown,
                onExportMarkdown = onExportMarkdown,
                onExportPdf = onExportPdf,
                onExportPng = onExportPng,
                onOpenSearch = { showSearchSheet = true },
                onOpenMarks = { showMarksSheet = true },
                onOpenDisplay = { showDisplaySheet = true },
                onToggleZen = onToggleZenMode,
                onTogglePulpit = onTogglePulpitMode,
                onTogglePin = onTogglePin,
                onDelete = onDelete
            )
        }

        // Soft bottom paper gradient scrim so reading text gently fades behind chapter pill & bottom dock
        if (!isZenMode && !pulpitTimer.isActive) {
            val showChapterBar = activePanel == "content" && (isPagedActive || chapters.size > 1)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(bottomDockInsetDp + if (showChapterBar) 66.dp else 28.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    palette.bg.copy(alpha = 0.88f),
                                    palette.bg
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.bg)
                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                )
            }
        }

        // Floating Zen exit button (Neutral Paperism Pill)
        AnimatedVisibility(
            visible = isZenMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 10.dp, end = 10.dp)
        ) {
            SanctuaryGlassIconButton(
                icon = Icons.Outlined.FullscreenExit,
                contentDescription = "Fokus-Modus beenden",
                onClick = onToggleZenMode,
                size = 36.dp,
                iconSize = 18.dp,
                modifier = Modifier.testTag("zen_exit_button")
            )
        }

        // Bottom E-Book Chapter & Progress Navigation Bar (in Paged Mode or multi-chapter reading)
        AnimatedVisibility(
            visible = !isZenMode && !pulpitTimer.isActive && activePanel == "content" && (isPagedActive || chapters.size > 1),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(start = 12.dp, end = 12.dp, bottom = bottomDockInsetDp + 6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.surfaceFloating,
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        enabled = currentChapterIdx > 0,
                        onClick = { jumpToChapter(currentChapterIdx - 1) }
                    ) {
                        Icon(
                            Icons.Outlined.ChevronLeft,
                            contentDescription = "Vorheriges Kapitel",
                            tint = if (currentChapterIdx > 0) palette.text else palette.muted.copy(alpha = 0.35f)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.widthIn(min = 132.dp, max = 220.dp)
                    ) {
                        Text(
                            text = currentChapter.title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = palette.text,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Kap. ${currentChapterIdx + 1}/${chapters.size} · ${(liveProgress * 100f).roundToInt()}% · ${currentChapter.readingMinutes} Min.",
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                            maxLines = 1
                        )
                    }

                    IconButton(
                        enabled = currentChapterIdx < chapters.lastIndex,
                        onClick = { jumpToChapter(currentChapterIdx + 1) }
                    ) {
                        Icon(
                            Icons.Outlined.ChevronRight,
                            contentDescription = "Nächstes Kapitel",
                            tint = if (currentChapterIdx < chapters.lastIndex) palette.text else palette.muted.copy(alpha = 0.35f)
                        )
                    }
                }
            }
        }
    }

    // Sheets & Dialogs
    if (showDisplaySheet) {
        ReaderDisplaySheet(
            settings = display,
            onUpdateSettings = onUpdateDisplaySettings,
            onUploadCustomFont = onUploadCustomFont,
            onDeleteCustomFont = onDeleteCustomFont,
            onExportMarkdown = onExportMarkdown,
            onResetPosition = {
                liveProgress = 0f
                currentChapterIdx = 0
                onResetReadingProgress()
                coroutineScope.launch {
                    if (display.readingMode == ReadingMode.PAGED) {
                        pagerState.scrollToPage(0)
                    } else {
                        lazyListState.scrollToItem(0)
                    }
                }
            },
            onDismiss = { showDisplaySheet = false }
        )
    }

    if (showSearchSheet) {
        InBookSearchSheet(
            chapters = chapters,
            initialQuery = inBookSearchQuery,
            onQueryChange = { inBookSearchQuery = it },
            onJumpToHit = { ch, snip -> jumpToExact(ch, null, snip) },
            onDismiss = { showSearchSheet = false }
        )
    }

    if (showNotesSheet) {
        ReaderNotesSheet(
            highlights = readingState?.highlights.orEmpty(),
            onJumpTo = { hl ->
                showNotesSheet = false
                jumpToExact(hl.chapterIndex, null, hl.text)
            },
            onDelete = { hl -> onRemoveHighlight(hl) },
            onDismiss = { showNotesSheet = false }
        )
    }

    if (showMarksSheet) {
        BookmarksAndHighlightsSheet(
            readingState = readingState,
            currentChapterIndex = currentChapterIdx,
            currentChapterTitle = currentChapter.title,
            currentChapterMarkdown = currentChapter.markdown,
            currentProgress = liveProgress,
            onAddBookmark = {
                val visibleRaw = if (isPagedActive) {
                    visibleSnippetByPage[currentChapterIdx].orEmpty()
                } else {
                    val visIdx = (lazyListState.firstVisibleItemIndex - contentStartIndex)
                        .coerceIn(0, (parsedBlocks.size - 1).coerceAtLeast(0))
                    parsedBlocks.getOrNull(visIdx)?.let(::plainTextForBlock).orEmpty()
                }
                val fallbackHead = if (currentChapter.markdown.length > 320) {
                    currentChapter.markdown.substring(0, 320)
                } else {
                    currentChapter.markdown
                }
                val snippet = (visibleRaw.ifBlank { MarkdownParser.stripInlineFormatting(fallbackHead) })
                    .replace(Regex("""\s+"""), " ")
                    .trim()
                    .take(110)
                val exactPct = if (isPagedActive) {
                    val localPct = visibleProgressByPage[currentChapterIdx] ?: 0f
                    if (chapters.size <= 1) localPct.coerceIn(0f, 1f)
                    else ((currentChapterIdx + localPct) / chapters.size.toFloat()).coerceIn(0f, 1f)
                } else {
                    liveProgress
                }
                onAddBookmark(currentChapterIdx, exactPct, currentChapter.title, snippet)
            },
            onRemoveBookmark = onRemoveBookmark,
            onJumpToBookmark = { bm -> jumpToExact(bm.chapterIndex, bm.progress, bm.snippet.ifBlank { null }) },
            onUpdateBookmark = onUpdateBookmark,
            onToggleBookmarkPinned = onToggleBookmarkPinned,
            onAddHighlight = { quote, hex -> onAddHighlight(currentChapterIdx, quote, hex, "", emptyList()) },
            onRemoveHighlight = onRemoveHighlight,
            onJumpToHighlight = { hl -> jumpToExact(hl.chapterIndex, null, hl.text) },
            onEditHighlight = { hl ->
                showMarksSheet = false
                activePopoverHighlightId = hl.id
            },
            onDismiss = { showMarksSheet = false }
        )
    }

    AttachmentViewerHost(
        state = viewerState,
        storage = attachmentStorage,
        onExportAttachment = onExportAttachment,
        onRenameAttachment = onRenameAttachment,
        onDeleteAttachment = onDeleteAttachment
    )

    val activePopoverHighlight = activePopoverHighlightId?.let { id ->
        readingState?.highlights?.firstOrNull { it.id == id }
    }
    if (activePopoverHighlight != null || pendingNewHighlightParagraph != null) {
        val rawParagraph = pendingNewHighlightParagraph.orEmpty()
        val sentenceChoices = remember(rawParagraph) {
            if (rawParagraph.isNotBlank()) extractSelectableSentences(rawParagraph) else emptyList()
        }
        val initialSelection = activePopoverHighlight?.text
            ?: sentenceChoices.firstOrNull()
            ?: rawParagraph.take(280)

        ReaderHighlightPopoverDialog(
            existingHighlight = activePopoverHighlight,
            initialText = initialSelection,
            paragraphSentences = if (activePopoverHighlight == null) sentenceChoices else emptyList(),
            availableTags = availableHighlightTags,
            onSaveNew = { text, colorHex, note, tags ->
                onAddHighlight(currentChapterIdx, text, colorHex, note, tags)
                pendingNewHighlightParagraph = null
            },
            onUpdateExisting = { updated ->
                onUpdateHighlight(updated)
            },
            onDeleteExisting = { hl ->
                onRemoveHighlight(hl)
                activePopoverHighlightId = null
            },
            onCopyQuote = { quote ->
                clipboard.setText(AnnotatedString("„$quote“\n— $entryAttribution"))
                onPostMessage("Zitat in Zwischenablage kopiert")
            },
            onDismiss = {
                activePopoverHighlightId = null
                pendingNewHighlightParagraph = null
            }
        )
    }
}

/**
 * Zurück-Zeile für Sidebar-Panels (z. B. Inhaltsverzeichnis, Bibelstellen, Anhänge).
 */
@Composable
private fun ReaderPanelBackRow(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(9.dp))
                .clickable(onClick = onBack)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Zurück zum Text",
                tint = LocalSanctuaryColors.current.accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Zum Text",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = LocalSanctuaryColors.current.accent,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

private data class JumpTarget(
    val chapterIndex: Int?,
    val progress: Float?,
    val quote: String?,
    val nonce: Long
)

private fun resolveTargetChapterPage(
    jump: JumpTarget,
    chapters: List<MarkdownChapter>
): Int {
    if (chapters.size <= 1) return 0
    jump.chapterIndex?.let { chIdx ->
        return chIdx.coerceIn(0, chapters.lastIndex)
    }
    val approxCh = jump.progress?.let { p ->
        (p.coerceIn(0f, 1f) * chapters.size).toInt().coerceIn(0, chapters.lastIndex)
    }
    val q = jump.quote?.let {
        MarkdownParser.stripInlineFormatting(it).replace(Regex("""\s+"""), " ").trim().lowercase()
    }.orEmpty()
    if (q.length >= 4) {
        val normalizedChapters = chapters.map { ch ->
            ch.index to MarkdownParser.stripInlineFormatting(ch.markdown)
                .replace(Regex("""\s+"""), " ")
                .lowercase()
        }
        // 1. Exact substring match (if multiple chapters match, prefer the one closest to jump.progress)
        val exactHits = normalizedChapters.filter { (_, text) -> text.contains(q) }
        if (exactHits.isNotEmpty()) {
            val best = if (approxCh != null && exactHits.size > 1) {
                exactHits.minByOrNull { (idx, _) -> abs(idx - approxCh) } ?: exactHits.first()
            } else {
                exactHits.first()
            }
            return best.first.coerceIn(0, chapters.lastIndex)
        }
        // 2. Prefix match for longer snippets
        if (q.length >= 18) {
            val prefix = q.take(36)
            val prefixHits = normalizedChapters.filter { (_, text) -> text.contains(prefix) }
            if (prefixHits.isNotEmpty()) {
                val best = if (approxCh != null && prefixHits.size > 1) {
                    prefixHits.minByOrNull { (idx, _) -> abs(idx - approxCh) } ?: prefixHits.first()
                } else {
                    prefixHits.first()
                }
                return best.first.coerceIn(0, chapters.lastIndex)
            }
        }
        // 3. Multi-word overlap match
        val words = q.split(' ').filter { it.length >= 3 }.take(6)
        if (words.size >= 2) {
            val threshold = (words.size + 1) / 2
            var bestCh = -1
            var bestScore = 0
            for ((idx, text) in normalizedChapters) {
                val hits = words.count { text.contains(it) }
                if (hits >= threshold && hits > bestScore) {
                    bestScore = hits
                    bestCh = idx
                }
            }
            if (bestCh >= 0) return bestCh.coerceIn(0, chapters.lastIndex)
        }
    }
    if (approxCh != null) return approxCh
    return 0
}

private fun plainTextForBlock(block: MarkdownBlock): String = when (block) {
    is MarkdownBlock.Heading -> MarkdownParser.stripInlineFormatting(block.text)
    is MarkdownBlock.Paragraph -> MarkdownParser.stripInlineFormatting(block.text)
    is MarkdownBlock.Blockquote -> block.lines.joinToString(" ") { MarkdownParser.stripInlineFormatting(it) }
    is MarkdownBlock.ListBlock -> block.items.joinToString(" ") { MarkdownParser.stripInlineFormatting(it.text) }
    is MarkdownBlock.TableBlock -> (block.headers + block.rows.flatten()).joinToString(" ") {
        MarkdownParser.stripInlineFormatting(it)
    }
    is MarkdownBlock.CodeBlock -> block.code
    is MarkdownBlock.Callout -> (listOf(block.title) + block.lines).joinToString(" ") {
        MarkdownParser.stripInlineFormatting(it)
    }
    is MarkdownBlock.HorizontalRule, is MarkdownBlock.OrnamentalRule -> ""
}

private fun findBlockIndex(
    blocks: List<MarkdownBlock>,
    quote: String?,
    progress: Float?,
    startHint: Int = 0
): Int {
    if (blocks.isEmpty()) return 0
    val safeHint = startHint.coerceIn(0, blocks.lastIndex)
    val needle = quote?.let {
        MarkdownParser.stripInlineFormatting(it).replace(Regex("""\s+"""), " ").trim().lowercase()
    }.orEmpty()

    if (needle.length >= 3) {
        val plainBlocks = blocks.map {
            plainTextForBlock(it).replace(Regex("""\s+"""), " ").trim().lowercase()
        }
        for (i in safeHint..plainBlocks.lastIndex) {
            if (plainBlocks[i].contains(needle)) return i
        }
        for (i in 0 until safeHint) {
            if (plainBlocks[i].contains(needle)) return i
        }
        if (needle.length >= 18) {
            val prefix = needle.take(36)
            for (i in safeHint..plainBlocks.lastIndex) {
                if (plainBlocks[i].contains(prefix)) return i
            }
            for (i in 0 until safeHint) {
                if (plainBlocks[i].contains(prefix)) return i
            }
        }
        val words = needle.split(' ').filter { it.length >= 3 }.take(6)
        if (words.size >= 2) {
            val threshold = (words.size + 1) / 2
            var bestIdx = -1
            var bestHits = 0
            for (i in safeHint..plainBlocks.lastIndex) {
                val hits = words.count { plainBlocks[i].contains(it) }
                if (hits >= threshold && hits > bestHits) {
                    bestHits = hits
                    bestIdx = i
                }
            }
            if (bestIdx >= 0) return bestIdx
            for (i in 0 until safeHint) {
                val hits = words.count { plainBlocks[i].contains(it) }
                if (hits >= threshold && hits > bestHits) {
                    bestHits = hits
                    bestIdx = i
                }
            }
            if (bestIdx >= 0) return bestIdx
        }
    }

    if (progress != null) {
        return (progress.coerceIn(0f, 1f) * blocks.lastIndex).roundToInt().coerceIn(0, blocks.lastIndex)
    }
    return safeHint
}

private fun chapterIndexForBlock(
    blockIndex: Int,
    chapters: List<MarkdownChapter>,
    headingBlockIndexMap: Map<String, Int>,
    totalBlocks: Int
): Int {
    if (chapters.size <= 1) return 0
    val mapped = chapters.mapNotNull { ch ->
        val startIdx = ch.headings.firstOrNull()?.id?.let { headingBlockIndexMap[it] }
        startIdx?.let { ch.index to it }
    }
    if (mapped.isNotEmpty()) {
        var resolved = mapped.first().first
        for ((chIdx, startIdx) in mapped) {
            if (startIdx <= blockIndex) resolved = chIdx else break
        }
        return resolved.coerceIn(0, chapters.lastIndex)
    }
    val pct = (blockIndex.toFloat() / totalBlocks.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    return (pct * chapters.size).toInt().coerceIn(0, chapters.lastIndex)
}

