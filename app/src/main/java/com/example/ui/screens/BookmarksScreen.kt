package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BookmarkCategory
import com.example.data.DomainType
import com.example.data.EntryReadingState
import com.example.data.JournalEntry
import com.example.data.ReadingBookmark
import com.example.data.TextHighlight
import com.example.domain.ChapterSplitter
import com.example.domain.MarkdownParser
import androidx.compose.material.icons.outlined.Sort
import com.example.ui.components.DomainBadge
import com.example.ui.components.LocalRightSidebarController
import com.example.ui.components.RightSidebarItem
import com.example.ui.components.RightSidebarSpec
import com.example.ui.components.HighlightedText
import com.example.ui.components.ReaderHighlightPopoverDialog
import com.example.ui.components.SanctuaryCard
import com.example.ui.components.SanctuaryDropdown
import com.example.ui.components.SanctuaryDropdownOption
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryTonalTextField
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.SearchAndFilterBar
import com.example.ui.components.StatusPill
import com.example.ui.components.buildEntryQuoteAttribution
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.HighlightColorSwatches
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.parseHexColor
import kotlin.math.roundToInt

private enum class BookmarksSubTab(val id: String, val label: String, val icon: ImageVector) {
    BOOKMARKS("bookmarks", "Lesezeichen", Icons.Outlined.Bookmark),
    HIGHLIGHTS("highlights", "Farbmarker", Icons.Outlined.Palette),
    QUEUE("queue", "Lesefortschritt", Icons.Outlined.AutoStories)
}

private enum class BookmarkSortOrder(val id: String, val label: String) {
    NEWEST("newest", "Neueste zuerst"),
    PINNED_FIRST("pinned", "Favoriten zuerst"),
    TITLE_ASC("title", "Titel A–Z"),
    PROGRESS_DESC("progress", "Fortschritt %")
}

private data class BookmarkEntryRow(
    val entry: JournalEntry,
    val bookmark: ReadingBookmark
)

private data class HighlightEntryRow(
    val entry: JournalEntry,
    val highlight: TextHighlight
)

private data class ReadingQueueRow(
    val entry: JournalEntry,
    val readingState: EntryReadingState,
    val totalMinutes: Int,
    val remainingMinutes: Int
)

private const val CATEGORY_FILTER_ALL = "__all__"
private const val CATEGORY_FILTER_PINNED = "__pinned__"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookmarksScreen(
    allEntries: List<JournalEntry>,
    readingStates: Map<String, EntryReadingState>,
    listState: LazyListState,
    onBack: (() -> Unit)? = null,
    onJumpToReadingTarget: (entryId: String, chapterIndex: Int?, progress: Float?, quote: String?) -> Unit,
    onAddBookmark: (entryId: String, chapterIndex: Int, progress: Float, chapterTitle: String, snippet: String, label: String, note: String, category: String, pinned: Boolean) -> Unit,
    onUpdateBookmark: (entryId: String, bookmark: ReadingBookmark) -> Unit,
    onToggleBookmarkPinned: (entryId: String, bookmarkId: String) -> Unit,
    onRemoveBookmark: (entryId: String, bookmark: ReadingBookmark) -> Unit,
    onUpdateHighlight: (entryId: String, highlight: TextHighlight) -> Unit = { _, _ -> },
    onRemoveHighlight: (entryId: String, highlight: TextHighlight) -> Unit,
    onResetReadingProgress: (entryId: String) -> Unit,
    onCopyText: (String, String) -> Unit,
    onCreateNewEntry: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current

    var activeTab by remember { mutableStateOf(BookmarksSubTab.BOOKMARKS) }
    var bookmarkQuery by remember { mutableStateOf("") }
    var highlightQuery by remember { mutableStateOf("") }
    var selectedDomain by remember { mutableStateOf<DomainType?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf(CATEGORY_FILTER_ALL) }
    var sortOrder by remember { mutableStateOf(BookmarkSortOrder.PINNED_FIRST) }
    var groupByEntry by remember { mutableStateOf(false) }
    var selectedHighlightColor by remember { mutableStateOf<String?>(null) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf<BookmarkEntryRow?>(null) }
    var editingHighlightKey by remember { mutableStateOf<Pair<String, String>?>(null) }

    val entriesById = remember(allEntries) { allEntries.associateBy { it.id } }

    val allBookmarks = remember(entriesById, readingStates) {
        readingStates.values.flatMap { rs ->
            val entry = entriesById[rs.entryId] ?: return@flatMap emptyList()
            rs.bookmarks.map { bm -> BookmarkEntryRow(entry, bm) }
        }
    }

    val allHighlights = remember(entriesById, readingStates) {
        readingStates.values.flatMap { rs ->
            val entry = entriesById[rs.entryId] ?: return@flatMap emptyList()
            rs.highlights.map { hl -> HighlightEntryRow(entry, hl) }
        }
    }

    val readingQueue = remember(entriesById, readingStates) {
        readingStates.values
            .mapNotNull { rs ->
                val entry = entriesById[rs.entryId] ?: return@mapNotNull null
                if (rs.progress <= 0.01f && rs.lastReadAt <= 0L) return@mapNotNull null
                val totalMin = MarkdownParser.estimateReadingMinutes(entry.content)
                val leftMin = (totalMin * (1f - rs.progress.coerceIn(0f, 1f))).roundToInt().coerceAtLeast(1)
                ReadingQueueRow(entry, rs, totalMin, leftMin)
            }
            .sortedByDescending { it.readingState.lastReadAt }
    }

    val pinnedBookmarksCount = remember(allBookmarks) { allBookmarks.count { it.bookmark.pinned } }

    val filteredBookmarks = remember(
        allBookmarks,
        bookmarkQuery,
        selectedDomain,
        selectedCategoryFilter,
        sortOrder
    ) {
        val q = bookmarkQuery.trim().lowercase()
        val list = allBookmarks.filter { (entry, bm) ->
            val domainOk = selectedDomain == null || entry.domain == selectedDomain
            val catOk = when (selectedCategoryFilter) {
                CATEGORY_FILTER_ALL -> true
                CATEGORY_FILTER_PINNED -> bm.pinned
                else -> bm.category.equals(selectedCategoryFilter, ignoreCase = true)
            }
            val queryOk = q.isEmpty() ||
                entry.title.contains(q, ignoreCase = true) ||
                bm.chapterTitle.contains(q, ignoreCase = true) ||
                bm.label.contains(q, ignoreCase = true) ||
                bm.note.contains(q, ignoreCase = true) ||
                bm.snippet.contains(q, ignoreCase = true)
            domainOk && catOk && queryOk
        }
        when (sortOrder) {
            BookmarkSortOrder.NEWEST -> list.sortedByDescending { it.bookmark.createdAt }
            BookmarkSortOrder.PINNED_FIRST -> list.sortedWith(
                compareByDescending<BookmarkEntryRow> { it.bookmark.pinned }
                    .thenByDescending { it.bookmark.createdAt }
            )
            BookmarkSortOrder.TITLE_ASC -> list.sortedWith(
                compareBy<BookmarkEntryRow> { it.entry.title.lowercase() }
                    .thenBy { it.bookmark.chapterIndex }
            )
            BookmarkSortOrder.PROGRESS_DESC -> list.sortedByDescending { it.bookmark.progress }
        }
    }

    val groupedBookmarks = remember(filteredBookmarks) {
        filteredBookmarks.groupBy { it.entry.id }
            .values
            .map { group -> group.first().entry to group }
    }

    val filteredHighlights = remember(allHighlights, highlightQuery, selectedDomain, selectedHighlightColor) {
        val q = highlightQuery.trim().lowercase()
        allHighlights
            .filter { (entry, hl) ->
                val domainOk = selectedDomain == null || entry.domain == selectedDomain
                val colorOk = selectedHighlightColor == null || hl.colorHex.equals(selectedHighlightColor, ignoreCase = true)
                val queryOk = q.isEmpty() ||
                    hl.text.contains(q, ignoreCase = true) ||
                    hl.note.contains(q, ignoreCase = true) ||
                    hl.tags.any { it.contains(q, ignoreCase = true) } ||
                    entry.title.contains(q, ignoreCase = true)
                domainOk && colorOk && queryOk
            }
            .sortedByDescending { it.highlight.createdAt }
    }

    val domainOptions = remember {
        listOf(SanctuaryDropdownOption<DomainType?>(null, "Alle Bereiche")) +
            DomainType.entries.map { d -> SanctuaryDropdownOption<DomainType?>(d, d.pluralLabel) }
    }

    val categoryOptions = remember(pinnedBookmarksCount) {
        buildList {
            add(SanctuaryDropdownOption(CATEGORY_FILTER_ALL, "Alle Kategorien"))
            add(
                SanctuaryDropdownOption(
                    value = CATEGORY_FILTER_PINNED,
                    label = "Nur Favoriten ($pinnedBookmarksCount)",
                    icon = Icons.Rounded.Star
                )
            )
            BookmarkCategory.entries.forEach { cat ->
                add(SanctuaryDropdownOption(cat.id, cat.label))
            }
        }
    }

    val sortOptions = remember {
        BookmarkSortOrder.entries.map { SanctuaryDropdownOption(it, it.label) }
    }

    val highlightColorOptions = remember {
        listOf(SanctuaryDropdownOption<String?>(null, "Alle Farben")) +
            HighlightColorSwatches.map { (hex, name) ->
                SanctuaryDropdownOption<String?>(hex, name, dotColor = parseHexColor(hex))
            }
    }

    // Kontext-Sidebar (RightSidebarSpec wie BibleReader) für Tabs & Sortierung
    val rightSidebarController = LocalRightSidebarController.current
    val bookmarksSidebarSpec = RightSidebarSpec(
        title = "Lesezeichen",
        subtitle = "${allBookmarks.size} Lesezeichen · ${allHighlights.size} Marker",
        sections = listOf(
            "ANSICHT" to BookmarksSubTab.entries.map { tab ->
                val count = when (tab) {
                    BookmarksSubTab.BOOKMARKS -> allBookmarks.size
                    BookmarksSubTab.HIGHLIGHTS -> allHighlights.size
                    BookmarksSubTab.QUEUE -> readingQueue.size
                }
                RightSidebarItem(
                    id = "tab_${tab.id}",
                    label = tab.label,
                    icon = tab.icon,
                    badgeText = if (count > 0) count.toString() else null,
                    dotColor = if (activeTab == tab) palette.accent else null,
                    onClick = { activeTab = tab }
                )
            },
            "SORTIERUNG" to BookmarkSortOrder.entries.map { order ->
                RightSidebarItem(
                    id = "sort_${order.id}",
                    label = order.label,
                    icon = Icons.Outlined.Sort,
                    dotColor = if (sortOrder == order) palette.accent else null,
                    onClick = { sortOrder = order }
                )
            }
        )
    )
    androidx.compose.runtime.LaunchedEffect(rightSidebarController, bookmarksSidebarSpec) {
        rightSidebarController?.publish(bookmarksSidebarSpec)
    }
    androidx.compose.runtime.DisposableEffect(rightSidebarController) {
        onDispose {
            if (rightSidebarController?.spec?.title == "Lesezeichen") {
                rightSidebarController.publish(null)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("bookmarks_screen"),
        contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // 1. Standalone Header + Unified Action & Tab Bar
        item(key = "bm_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SanctuaryPageHeader(
                    title = "Lesezeichen",
                    subtitle = "${allBookmarks.size} Lesezeichen · ${allHighlights.size} Farbmarker"
                )
                SanctuaryUnifiedActionBar(
                    onBack = onBack,
                    backTestTag = "bookmarks_back_button",
                    scrollableCenter = true
                ) {
                    // Group 1: Section Tabs
                    SanctuaryGlassPill(containerColor = palette.surfaceFloating) {
                        BookmarksSubTab.entries.forEach { tab ->
                            val count = when (tab) {
                                BookmarksSubTab.BOOKMARKS -> allBookmarks.size
                                BookmarksSubTab.HIGHLIGHTS -> allHighlights.size
                                BookmarksSubTab.QUEUE -> readingQueue.size
                            }
                            SanctuaryPillTabItem(
                                label = tab.label,
                                icon = tab.icon,
                                iconOnly = true,
                                count = count,
                                showZeroCount = true,
                                selected = tab == activeTab,
                                onClick = { activeTab = tab },
                                modifier = Modifier.testTag("bookmarks_tab_${tab.id}")
                            )
                        }
                    }

                    // Group 2: View & Bookmark Actions
                    SanctuaryGlassPill(containerColor = palette.surface) {
                        if (activeTab == BookmarksSubTab.BOOKMARKS) {
                            SanctuaryGlassIconButton(
                                icon = if (groupByEntry) Icons.Outlined.FolderCopy else Icons.Outlined.ViewAgenda,
                                contentDescription = if (groupByEntry) "Chronologische Liste" else "Nach Eintrag gruppieren",
                                active = groupByEntry,
                                onClick = { groupByEntry = !groupByEntry },
                                size = 34.dp,
                                iconSize = 17.dp,
                                standalone = false,
                                modifier = Modifier.testTag("bookmarks_bar_group_toggle")
                            )
                        }
                        if (allBookmarks.isNotEmpty() || allHighlights.isNotEmpty()) {
                            SanctuaryGlassIconButton(
                                icon = Icons.Outlined.ContentCopy,
                                contentDescription = "Lesezeichen als Markdown kopieren",
                                onClick = {
                                    val md = buildBookmarksMarkdownExport(filteredBookmarks, filteredHighlights)
                                    onCopyText(md, "Lesezeichen als Markdown kopiert")
                                },
                                size = 34.dp,
                                iconSize = 17.dp,
                                standalone = false,
                                modifier = Modifier.testTag("bookmarks_export_button")
                            )
                        }
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.Add,
                            contentDescription = "Neues Lesezeichen",
                            onClick = { showCreateDialog = true },
                            tint = palette.accent,
                            size = 34.dp,
                            iconSize = 18.dp,
                            standalone = false,
                            modifier = Modifier.testTag("bookmarks_add_button")
                        )
                    }
                }
            }
        }

        // 2. KPI Summary Tiles
        item(key = "bm_kpis") {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 560.dp
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BookmarkKpiTile(
                            label = "Gesamt",
                            value = allBookmarks.size.toString(),
                            icon = Icons.Outlined.Bookmark,
                            active = activeTab == BookmarksSubTab.BOOKMARKS && selectedCategoryFilter == CATEGORY_FILTER_ALL,
                            onClick = {
                                activeTab = BookmarksSubTab.BOOKMARKS
                                selectedCategoryFilter = CATEGORY_FILTER_ALL
                            },
                            modifier = Modifier.weight(1f).testTag("bm_kpi_total")
                        )
                        BookmarkKpiTile(
                            label = "Favoriten",
                            value = pinnedBookmarksCount.toString(),
                            icon = Icons.Rounded.Star,
                            active = activeTab == BookmarksSubTab.BOOKMARKS && selectedCategoryFilter == CATEGORY_FILTER_PINNED,
                            onClick = {
                                activeTab = BookmarksSubTab.BOOKMARKS
                                selectedCategoryFilter = if (selectedCategoryFilter == CATEGORY_FILTER_PINNED) CATEGORY_FILTER_ALL else CATEGORY_FILTER_PINNED
                            },
                            modifier = Modifier.weight(1f).testTag("bm_kpi_pinned")
                        )
                        BookmarkKpiTile(
                            label = "Farbmarker",
                            value = allHighlights.size.toString(),
                            icon = Icons.Outlined.Palette,
                            active = activeTab == BookmarksSubTab.HIGHLIGHTS,
                            onClick = { activeTab = BookmarksSubTab.HIGHLIGHTS },
                            modifier = Modifier.weight(1f).testTag("bm_kpi_highlights")
                        )
                        BookmarkKpiTile(
                            label = "Aktiv lesen",
                            value = readingQueue.size.toString(),
                            icon = Icons.Outlined.AutoStories,
                            active = activeTab == BookmarksSubTab.QUEUE,
                            onClick = { activeTab = BookmarksSubTab.QUEUE },
                            modifier = Modifier.weight(1f).testTag("bm_kpi_queue")
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BookmarkKpiTile(
                                label = "Gesamt",
                                value = allBookmarks.size.toString(),
                                icon = Icons.Outlined.Bookmark,
                                active = activeTab == BookmarksSubTab.BOOKMARKS && selectedCategoryFilter == CATEGORY_FILTER_ALL,
                                onClick = {
                                    activeTab = BookmarksSubTab.BOOKMARKS
                                    selectedCategoryFilter = CATEGORY_FILTER_ALL
                                },
                                modifier = Modifier.weight(1f).testTag("bm_kpi_total")
                            )
                            BookmarkKpiTile(
                                label = "Favoriten",
                                value = pinnedBookmarksCount.toString(),
                                icon = Icons.Rounded.Star,
                                active = activeTab == BookmarksSubTab.BOOKMARKS && selectedCategoryFilter == CATEGORY_FILTER_PINNED,
                                onClick = {
                                    activeTab = BookmarksSubTab.BOOKMARKS
                                    selectedCategoryFilter = if (selectedCategoryFilter == CATEGORY_FILTER_PINNED) CATEGORY_FILTER_ALL else CATEGORY_FILTER_PINNED
                                },
                                modifier = Modifier.weight(1f).testTag("bm_kpi_pinned")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BookmarkKpiTile(
                                label = "Farbmarker",
                                value = allHighlights.size.toString(),
                                icon = Icons.Outlined.Palette,
                                active = activeTab == BookmarksSubTab.HIGHLIGHTS,
                                onClick = { activeTab = BookmarksSubTab.HIGHLIGHTS },
                                modifier = Modifier.weight(1f).testTag("bm_kpi_highlights")
                            )
                            BookmarkKpiTile(
                                label = "Aktiv lesen",
                                value = readingQueue.size.toString(),
                                icon = Icons.Outlined.AutoStories,
                                active = activeTab == BookmarksSubTab.QUEUE,
                                onClick = { activeTab = BookmarksSubTab.QUEUE },
                                modifier = Modifier.weight(1f).testTag("bm_kpi_queue")
                            )
                        }
                    }
                }
            }
        }

        // Tabs are now cleanly unified directly under the Page Header above.

        // 4. Tab Body
        when (activeTab) {
            BookmarksSubTab.BOOKMARKS -> {

                if (filteredBookmarks.isEmpty()) {
                    item(key = "bm_empty") {
                        BookmarksEmptyCard(
                            title = if (allBookmarks.isEmpty()) "Keine Lesezeichen" else "Keine Treffer",
                            body = "",
                            primaryActionLabel = when {
                                allBookmarks.isEmpty() && allEntries.isNotEmpty() -> "Lesezeichen anlegen"
                                allBookmarks.isEmpty() -> "Neuen Eintrag anlegen"
                                else -> "Filter zurücksetzen"
                            },
                            onPrimaryAction = {
                                when {
                                    allBookmarks.isEmpty() && allEntries.isNotEmpty() -> showCreateDialog = true
                                    allBookmarks.isEmpty() -> onCreateNewEntry()
                                    else -> {
                                        bookmarkQuery = ""
                                        selectedDomain = null
                                        selectedCategoryFilter = CATEGORY_FILTER_ALL
                                    }
                                }
                            }
                        )
                    }
                } else if (groupByEntry) {
                    groupedBookmarks.forEach { (entry, rows) ->
                        item(key = "bm_group_hdr_${entry.id}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, start = 2.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DomainBadge(entry.domain)
                                Text(
                                    text = entry.title.ifBlank { "Ohne Titel" },
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = palette.text
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(
                                    label = "${rows.size}",
                                    bg = palette.navActiveBg,
                                    fg = palette.accent
                                )
                            }
                        }
                        itemsIndexed(rows, key = { _, it -> "bm_grp_${entry.id}_${it.bookmark.id}" }) { idx, row ->
                            BookmarkItemCard(
                                row = row,
                                query = bookmarkQuery,
                                showEntryHeader = false,
                                zebraIndex = idx,
                                onJump = {
                                    onJumpToReadingTarget(
                                        row.entry.id,
                                        row.bookmark.chapterIndex,
                                        row.bookmark.progress,
                                        row.bookmark.snippet.ifBlank { null }
                                    )
                                },
                                onTogglePin = { onToggleBookmarkPinned(row.entry.id, row.bookmark.id) },
                                onEdit = { editingTarget = row },
                                onCopy = {
                                    onCopyText(formatBookmarkCitation(row.entry, row.bookmark), "Zitat & Lesezeichen kopiert")
                                },
                                onDelete = { onRemoveBookmark(row.entry.id, row.bookmark) }
                            )
                        }
                    }
                } else {
                    itemsIndexed(filteredBookmarks, key = { _, it -> "bm_flat_${it.entry.id}_${it.bookmark.id}" }) { idx, row ->
                        BookmarkItemCard(
                            row = row,
                            query = bookmarkQuery,
                            showEntryHeader = true,
                            zebraIndex = idx,
                            onJump = {
                                onJumpToReadingTarget(
                                    row.entry.id,
                                    row.bookmark.chapterIndex,
                                    row.bookmark.progress,
                                    row.bookmark.snippet.ifBlank { null }
                                )
                            },
                            onTogglePin = { onToggleBookmarkPinned(row.entry.id, row.bookmark.id) },
                            onEdit = { editingTarget = row },
                            onCopy = {
                                onCopyText(formatBookmarkCitation(row.entry, row.bookmark), "Zitat & Lesezeichen kopiert")
                            },
                            onDelete = { onRemoveBookmark(row.entry.id, row.bookmark) }
                        )
                    }
                }
            }

            BookmarksSubTab.HIGHLIGHTS -> {

                if (filteredHighlights.isEmpty()) {
                    item(key = "hl_empty") {
                        BookmarksEmptyCard(
                            title = if (allHighlights.isEmpty()) "Keine Farbmarker" else "Keine Treffer",
                            body = "",
                            primaryActionLabel = if (allHighlights.isEmpty()) null else "Filter zurücksetzen",
                            onPrimaryAction = {
                                highlightQuery = ""
                                selectedDomain = null
                                selectedHighlightColor = null
                            }
                        )
                    }
                } else {
                    itemsIndexed(filteredHighlights, key = { _, it -> "hl_${it.entry.id}_${it.highlight.id}" }) { idx, row ->
                        HighlightItemCard(
                            row = row,
                            query = highlightQuery,
                            zebraIndex = idx,
                            onJump = {
                                onJumpToReadingTarget(
                                    row.entry.id,
                                    row.highlight.chapterIndex,
                                    null,
                                    row.highlight.text
                                )
                            },
                            onEdit = {
                                editingHighlightKey = row.entry.id to row.highlight.id
                            },
                            onCopy = {
                                val citation = "„${row.highlight.text}“\n— ${buildEntryQuoteAttribution(row.entry)}"
                                onCopyText(citation, "Farbmarker kopiert")
                            },
                            onDelete = { onRemoveHighlight(row.entry.id, row.highlight) }
                        )
                    }
                }
            }

            BookmarksSubTab.QUEUE -> {
                if (readingQueue.isEmpty()) {
                    item(key = "queue_empty") {
                        BookmarksEmptyCard(
                            title = "Keine aktiven Lese-Stände",
                            body = "Sobald du einen Eintrag oder ein eBook öffnest, erscheint hier dein aktueller Fortschritt zum nahtlosen Weiterlesen.",
                            primaryActionLabel = null,
                            onPrimaryAction = {}
                        )
                    }
                } else {
                    items(readingQueue, key = { "queue_${it.entry.id}" }) { row ->
                        ReadingQueueCard(
                            row = row,
                            onResume = {
                                onJumpToReadingTarget(
                                    row.entry.id,
                                    row.readingState.chapterIndex,
                                    row.readingState.progress.takeIf { it > 0.01f },
                                    null
                                )
                            },
                            onReset = { onResetReadingProgress(row.entry.id) }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateBookmarkDialog(
            entries = allEntries,
            onDismiss = { showCreateDialog = false },
            onSave = { entry, chapterIdx, progress, chapterTitle, snippet, label, note, category, pinned ->
                onAddBookmark(entry.id, chapterIdx, progress, chapterTitle, snippet, label, note, category, pinned)
                showCreateDialog = false
            }
        )
    }

    editingTarget?.let { target ->
        EditBookmarkDialog(
            entry = target.entry,
            bookmark = target.bookmark,
            onDismiss = { editingTarget = null },
            onSave = { updated ->
                onUpdateBookmark(target.entry.id, updated)
                editingTarget = null
            }
        )
    }

    val editingHighlightRow = editingHighlightKey?.let { (entryId, hlId) ->
        allHighlights.firstOrNull { it.entry.id == entryId && it.highlight.id == hlId }
    }
    if (editingHighlightRow != null) {
        val availableTags = remember(allEntries, allHighlights) {
            buildSet {
                allHighlights.forEach { addAll(it.highlight.tags) }
                allEntries.take(80).forEach { addAll(it.tags) }
            }.filter { it.isNotBlank() }.take(18)
        }
        val attribution = remember(editingHighlightRow.entry) {
            buildEntryQuoteAttribution(editingHighlightRow.entry)
        }
        ReaderHighlightPopoverDialog(
            existingHighlight = editingHighlightRow.highlight,
            initialText = editingHighlightRow.highlight.text,
            availableTags = availableTags,
            onSaveNew = { _, _, _, _ -> },
            onUpdateExisting = { updated ->
                onUpdateHighlight(editingHighlightRow.entry.id, updated)
            },
            onDeleteExisting = { hl ->
                onRemoveHighlight(editingHighlightRow.entry.id, hl)
                editingHighlightKey = null
            },
            onCopyQuote = { quote ->
                onCopyText("„$quote“\n— $attribution", "Zitat kopiert")
            },
            onDismiss = { editingHighlightKey = null }
        )
    }
}

@Composable
private fun BookmarkKpiTile(
    label: String,
    value: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (active) palette.navActiveBg else palette.surface,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) palette.surface else palette.surfaceFloating),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) palette.accent else palette.muted,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.text
                    ),
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (active) palette.accent else palette.muted,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GroupToggleButton(
    grouped: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(10.dp),
        color = if (grouped) palette.navActiveBg else palette.surfaceFloating,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (grouped) Icons.Outlined.FolderCopy else Icons.Outlined.ViewAgenda,
                contentDescription = if (grouped) "Nach Eintrag gruppiert" else "Chronologische Liste",
                tint = if (grouped) palette.accent else palette.muted,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = if (grouped) "Gruppiert" else "Liste",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (grouped) palette.accent else palette.text,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookmarkItemCard(
    row: BookmarkEntryRow,
    query: String,
    showEntryHeader: Boolean,
    zebraIndex: Int = 0,
    onJump: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val bm = row.bookmark
    val category = BookmarkCategory.fromId(bm.category)
    val pct = (bm.progress * 100f).roundToInt().coerceIn(0, 100)
    val relTime = remember(bm.createdAt) { formatRelativeTime(bm.createdAt) }

    SanctuaryCard(
        onClick = onJump,
        containerColor = palette.zebraRowBackground(zebraIndex),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bookmark_card_${bm.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showEntryHeader) {
                        DomainBadge(row.entry.domain)
                    }
                    StatusPill(
                        label = category.label,
                        bg = palette.navActiveBg,
                        fg = palette.accent
                    )
                    Text(
                        text = "$pct%",
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.muted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    if (relTime.isNotBlank()) {
                        Text(
                            text = relTime,
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted, fontSize = 10.sp),
                            maxLines = 1
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.size(28.dp).testTag("bookmark_pin_${bm.id}")
                    ) {
                        Icon(
                            imageVector = if (bm.pinned) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                            contentDescription = if (bm.pinned) "Aus Favoriten entfernen" else "Als Favorit markieren",
                            tint = if (bm.pinned) palette.star else palette.muted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(28.dp).testTag("bookmark_edit_${bm.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Lesezeichen bearbeiten",
                            tint = palette.muted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.size(28.dp).testTag("bookmark_copy_${bm.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Zitat kopieren",
                            tint = palette.muted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(28.dp).testTag("bookmark_delete_${bm.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Lesezeichen löschen",
                            tint = palette.danger,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (bm.label.isNotBlank()) {
                HighlightedText(
                    text = bm.label,
                    query = query,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    ),
                    maxLines = 2
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bookmark,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(15.dp)
                )
                val locationLabel = buildString {
                    if (showEntryHeader) {
                        append(row.entry.title.ifBlank { "Ohne Titel" })
                        append(" · ")
                    }
                    append(bm.chapterTitle.ifBlank { "Kapitel ${bm.chapterIndex + 1}" })
                }
                HighlightedText(
                    text = locationLabel,
                    query = query,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (bm.label.isBlank()) palette.text else palette.accent,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = "Zur Stelle springen",
                    tint = palette.muted,
                    modifier = Modifier.size(17.dp)
                )
            }

            if (bm.note.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surfaceFloating,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HighlightedText(
                        text = bm.note,
                        query = query,
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.text),
                        maxLines = 4,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            if (bm.snippet.isNotBlank()) {
                HighlightedText(
                    text = "„${bm.snippet}“",
                    query = query,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = LoraFontFamily,
                        color = palette.muted,
                        fontStyle = FontStyle.Italic,
                        lineHeight = 20.sp
                    ),
                    maxLines = 3
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HighlightItemCard(
    row: HighlightEntryRow,
    query: String,
    zebraIndex: Int = 0,
    onJump: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val hl = row.highlight
    val swatch = parseHexColor(hl.colorHex, Color(0xFFFDE68A))
    val relTime = remember(hl.createdAt) { formatRelativeTime(hl.createdAt) }

    SanctuaryCard(
        onClick = onJump,
        containerColor = palette.zebraRowBackground(zebraIndex),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("highlight_card_${hl.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(swatch)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    HighlightedText(
                        text = "„${hl.text}“",
                        query = query,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = LoraFontFamily,
                            color = palette.text,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 22.sp
                        ),
                        maxLines = 4
                    )
                    if (hl.note.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.surfaceFloating,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            HighlightedText(
                                text = hl.note,
                                query = query,
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.text),
                                maxLines = 3,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    if (hl.tags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            hl.tags.forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = palette.surfaceFloating,
                                    border = BorderStroke(1.dp, palette.border)
                                ) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelSmall.copy(color = palette.accent),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DomainBadge(row.entry.domain)
                    Text(
                        text = buildString {
                            append(row.entry.title.ifBlank { "Ohne Titel" })
                            append(" · Kap. ${hl.chapterIndex + 1}")
                            if (relTime.isNotBlank()) append(" · $relTime")
                        },
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("highlight_edit_${hl.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Markierung bearbeiten",
                            tint = palette.muted,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Markierung kopieren",
                            tint = palette.muted,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Markierung löschen",
                            tint = palette.danger,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingQueueCard(
    row: ReadingQueueRow,
    onResume: () -> Unit,
    onReset: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(row.entry.domain)
    val rs = row.readingState
    val pct = (rs.progress * 100f).roundToInt().coerceIn(0, 100)
    val relTime = remember(rs.lastReadAt) { formatRelativeTime(rs.lastReadAt) }

    SanctuaryCard(
        onClick = onResume,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("queue_card_${row.entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DomainBadge(row.entry.domain)
                    if (relTime.isNotBlank()) {
                        Text(
                            text = relTime,
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                        )
                    }
                }
                Text(
                    text = "$pct% · noch ca. ${row.remainingMinutes} Min.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.accent,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Text(
                text = row.entry.title.ifBlank { "Ohne Titel" },
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = palette.text
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (rs.lastChapterTitle.isNotBlank()) {
                Text(
                    text = rs.lastChapterTitle,
                    style = MaterialTheme.typography.labelMedium.copy(color = palette.muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.surfaceFloating)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(rs.progress.coerceIn(0.03f, 1f))
                        .fillMaxHeight()
                        .background(spec.bar)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("queue_reset_${row.entry.id}")
                ) {
                    Icon(Icons.Outlined.Refresh, null, tint = palette.muted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Zurücksetzen", color = palette.muted)
                }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.ctaBg,
                        contentColor = palette.ctaText
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("queue_resume_${row.entry.id}")
                ) {
                    Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Weiterlesen", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BookmarksEmptyCard(
    title: String,
    body: String,
    primaryActionLabel: String?,
    onPrimaryAction: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    SanctuaryCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Bookmarks,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(color = palette.text),
                textAlign = TextAlign.Center
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                textAlign = TextAlign.Center
            )
            if (!primaryActionLabel.isNullOrBlank()) {
                Button(
                    onClick = onPrimaryAction,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.surfaceFloating,
                        contentColor = palette.text
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
                ) {
                    Text(primaryActionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun CreateBookmarkDialog(
    entries: List<JournalEntry>,
    onDismiss: () -> Unit,
    onSave: (
        entry: JournalEntry,
        chapterIndex: Int,
        progress: Float,
        chapterTitle: String,
        snippet: String,
        label: String,
        note: String,
        category: String,
        pinned: Boolean
    ) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val sortedEntries = remember(entries) {
        entries.sortedByDescending { it.updated.ifBlank { it.date } }
    }
    var selectedEntryId by remember(sortedEntries) { mutableStateOf(sortedEntries.firstOrNull()?.id.orEmpty()) }
    val selectedEntry = sortedEntries.firstOrNull { it.id == selectedEntryId }

    val chapters = remember(selectedEntry?.id, selectedEntry?.content) {
        if (selectedEntry == null) emptyList()
        else ChapterSplitter.splitIntoChapters(selectedEntry.content, selectedEntry.title)
    }
    var selectedChapterIdx by remember(selectedEntry?.id) { mutableIntStateOf(0) }
    var label by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(BookmarkCategory.STUDY) }
    var pinned by remember { mutableStateOf(false) }

    val entryOptions = remember(sortedEntries) {
        sortedEntries.map { e ->
            SanctuaryDropdownOption(
                value = e.id,
                label = "${e.title.ifBlank { "Ohne Titel" }} (${e.domain.label})"
            )
        }
    }
    val chapterOptions = remember(chapters) {
        chapters.mapIndexed { idx, ch ->
            SanctuaryDropdownOption(
                value = idx,
                label = ch.title.ifBlank { "Kapitel ${idx + 1}" }
            )
        }
    }
    val categoryOptions = remember {
        BookmarkCategory.entries.map { SanctuaryDropdownOption(it, it.label) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 0.dp,
        containerColor = com.example.ui.components.sanctuaryDropdownColor(palette, LocalDisplaySettings.current.glassEnabled),
        title = {
            Text(
                text = "Neues Lesezeichen",
                style = MaterialTheme.typography.headlineSmall.copy(color = palette.text)
            )
        },
        text = {
            if (sortedEntries.isEmpty()) {
                Text(
                    text = "Es sind noch keine Einträge vorhanden, auf die ein Lesezeichen gesetzt werden kann.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Eintrag",
                        selected = selectedEntryId,
                        options = entryOptions,
                        onSelect = { selectedEntryId = it }
                    )
                    if (chapterOptions.isNotEmpty()) {
                        SanctuaryDropdown(
                            label = "Kapitel / Abschnitt",
                            selected = selectedChapterIdx.coerceIn(0, chapterOptions.lastIndex),
                            options = chapterOptions,
                            onSelect = { selectedChapterIdx = it }
                        )
                    }
                    SanctuaryDropdown(
                        label = "Kategorie",
                        selected = category,
                        options = categoryOptions,
                        onSelect = { category = it }
                    )
                    SanctuaryTonalTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Kurztitel / Bezeichnung (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    SanctuaryTonalTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Notiz zum Lesezeichen (optional)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { pinned = !pinned },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Als Favorit anheften",
                            style = MaterialTheme.typography.bodyMedium.copy(color = palette.text)
                        )
                        Switch(checked = pinned, onCheckedChange = { pinned = it })
                    }
                }
            }
        },
        confirmButton = {
            if (selectedEntry != null) {
                Button(
                    onClick = {
                        val safeIdx = selectedChapterIdx.coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
                        val ch = chapters.getOrNull(safeIdx)
                        val progress = if (chapters.size <= 1) 0f else safeIdx.toFloat() / chapters.size.toFloat()
                        val snippet = ch?.let {
                            ChapterSplitter.extractSnippetSentences(it.markdown, maxItems = 1).firstOrNull().orEmpty()
                        }.orEmpty()
                        onSave(
                            selectedEntry,
                            safeIdx,
                            progress,
                            ch?.title ?: selectedEntry.title,
                            snippet,
                            label.trim(),
                            note.trim(),
                            category.id,
                            pinned
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.ctaBg,
                        contentColor = palette.ctaText
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                    modifier = Modifier.testTag("create_bookmark_save_button")
                ) {
                    Text("Speichern", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

@Composable
private fun EditBookmarkDialog(
    entry: JournalEntry,
    bookmark: ReadingBookmark,
    onDismiss: () -> Unit,
    onSave: (ReadingBookmark) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var label by remember(bookmark.id) { mutableStateOf(bookmark.label) }
    var note by remember(bookmark.id) { mutableStateOf(bookmark.note) }
    var category by remember(bookmark.id) { mutableStateOf(BookmarkCategory.fromId(bookmark.category)) }
    var pinned by remember(bookmark.id) { mutableStateOf(bookmark.pinned) }

    val categoryOptions = remember {
        BookmarkCategory.entries.map { SanctuaryDropdownOption(it, it.label) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 0.dp,
        containerColor = com.example.ui.components.sanctuaryDropdownColor(palette, LocalDisplaySettings.current.glassEnabled),
        title = {
            Text(
                text = "Lesezeichen bearbeiten",
                style = MaterialTheme.typography.headlineSmall.copy(color = palette.text)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${entry.title.ifBlank { "Ohne Titel" }} · ${bookmark.chapterTitle.ifBlank { "Kapitel ${bookmark.chapterIndex + 1}" }}",
                    style = MaterialTheme.typography.labelMedium.copy(color = palette.accent, fontWeight = FontWeight.SemiBold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                SanctuaryDropdown(
                    label = "Kategorie",
                    selected = category,
                    options = categoryOptions,
                    onSelect = { category = it }
                )
                SanctuaryTonalTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Bezeichnung") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                SanctuaryTonalTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Notiz") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { pinned = !pinned },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Favorit",
                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.text)
                    )
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        bookmark.copy(
                            label = label.trim(),
                            note = note.trim(),
                            category = category.id,
                            pinned = pinned
                        )
                    )
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.ctaBg,
                    contentColor = palette.ctaText
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                modifier = Modifier.testTag("edit_bookmark_save_button")
            ) {
                Text("Speichern", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

private fun formatBookmarkCitation(entry: JournalEntry, bm: ReadingBookmark): String = buildString {
    if (bm.label.isNotBlank()) {
        append(bm.label)
        append("\n")
    }
    if (bm.snippet.isNotBlank()) {
        append("„${bm.snippet}“\n")
    }
    if (bm.note.isNotBlank()) {
        append("Notiz: ${bm.note}\n")
    }
    append("— ${entry.title.ifBlank { "Ohne Titel" }} · ${bm.chapterTitle.ifBlank { "Kapitel ${bm.chapterIndex + 1}" }} (${(bm.progress * 100f).roundToInt()}%)")
}

private fun buildBookmarksMarkdownExport(
    bookmarks: List<BookmarkEntryRow>,
    highlights: List<HighlightEntryRow>
): String = buildString {
    append("# Sanctuary Lesezeichen & Markierungen\n\n")
    if (bookmarks.isNotEmpty()) {
        append("## Lesezeichen (${bookmarks.size})\n\n")
        bookmarks.forEach { (entry, bm) ->
            val titlePart = bm.label.ifBlank { bm.chapterTitle.ifBlank { "Kapitel ${bm.chapterIndex + 1}" } }
            val cat = BookmarkCategory.fromId(bm.category).label
            val star = if (bm.pinned) "★ " else ""
            append("- **$star$titlePart** _(${entry.title.ifBlank { "Ohne Titel" }} · $cat · ${(bm.progress * 100f).roundToInt()}%)_\n")
            if (bm.note.isNotBlank()) append("  - Notiz: ${bm.note}\n")
            if (bm.snippet.isNotBlank()) append("  > ${bm.snippet}\n")
        }
        append("\n")
    }
    if (highlights.isNotEmpty()) {
        append("## Farbmarker (${highlights.size})\n\n")
        highlights.forEach { (entry, hl) ->
            append("- „${hl.text}“ — _${entry.title.ifBlank { "Ohne Titel" }} (Kap. ${hl.chapterIndex + 1})_\n")
        }
    }
}.trim()
