package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AttachmentStorageManager
import com.example.data.CollectionItem
import com.example.data.DomainType
import com.example.data.EntryReadingState
import com.example.data.JournalEntry
import com.example.data.LibraryViewMode
import com.example.data.PersonItem
import com.example.data.TextHighlight
import com.example.ui.components.ActiveFilterChipRow
import com.example.ui.components.BookCoverCard
import com.example.ui.components.BookShelfRail
import com.example.ui.components.SanctuaryGlassCard
import com.example.ui.components.CompactEntryRow
import com.example.ui.components.DomainBadge
import com.example.ui.components.DomainSectionConfig
import com.example.ui.components.EntryFilterState
import com.example.ui.components.EntryRowCard
import com.example.ui.components.HeroSpotlightCard
import androidx.compose.material.icons.outlined.FilterAltOff
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Sort
import com.example.ui.components.LocalRightSidebarController
import com.example.ui.components.PageScopeKey
import com.example.ui.components.RightSidebarItem
import com.example.ui.components.RightSidebarSpec
import com.example.ui.components.SortOption
import com.example.ui.components.PaginationBar
import com.example.ui.components.SanctuaryCard
import com.example.ui.components.ScopedSortButton
import com.example.ui.components.ScopedViewSwitcher
import com.example.ui.components.SearchAndFilterBar
import com.example.ui.components.formatGermanDate
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.parseHexColor
import kotlin.math.roundToInt

private const val PAGE_SIZE = 24

private data class DashboardHighlightItem(
    val entry: JournalEntry,
    val highlight: TextHighlight
)

internal fun LazyListScope.libraryItems(
    entries: List<JournalEntry>,
    viewMode: LibraryViewMode,
    collectionsById: Map<String, CollectionItem>,
    readingStates: Map<String, EntryReadingState>,
    searchHighlight: String,
    onOpenEntry: (JournalEntry) -> Unit,
    onTogglePin: (JournalEntry) -> Unit,
    onOrganizeEntry: ((JournalEntry) -> Unit)? = null
) {
    when (viewMode) {
        LibraryViewMode.LIST -> {
            itemsIndexed(entries, key = { _, e -> "list_${e.id}" }) { idx, entry ->
                EntryRowCard(
                    entry = entry,
                    collection = entry.collectionId?.let { collectionsById[it] },
                    zebraAlternate = idx % 2 == 1,
                    searchHighlight = searchHighlight,
                    readingState = readingStates[entry.id],
                    onClick = { onOpenEntry(entry) },
                    onTogglePin = { onTogglePin(entry) },
                    onOrganize = onOrganizeEntry?.let { cb -> { cb(entry) } }
                )
            }
        }
        LibraryViewMode.GRID -> {
            val rows = entries.chunked(2)
            itemsIndexed(rows, key = { idx, pair -> "grid_${idx}_${pair.first().id}" }) { _, pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { e ->
                        BookCoverCard(
                            entry = e,
                            readingState = readingStates[e.id],
                            onClick = { onOpenEntry(e) },
                            onTogglePin = { onTogglePin(e) },
                            collection = e.collectionId?.let { collectionsById[it] },
                            onOrganize = onOrganizeEntry?.let { cb -> { cb(e) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        LibraryViewMode.SHELF -> {
            val shelves = entries.chunked(6)
            itemsIndexed(shelves, key = { idx, group -> "shelf_${idx}_${group.first().id}" }) { _, group ->
                BookShelfRail(
                    entries = group,
                    readingStates = readingStates,
                    onOpenEntry = onOpenEntry
                )
            }
        }
        LibraryViewMode.COMPACT -> {
            itemsIndexed(entries, key = { _, e -> "compact_${e.id}" }) { idx, entry ->
                CompactEntryRow(
                    entry = entry,
                    zebraAlternate = idx % 2 == 1,
                    searchHighlight = searchHighlight,
                    readingState = readingStates[entry.id],
                    onClick = { onOpenEntry(entry) },
                    onTogglePin = { onTogglePin(entry) },
                    collection = entry.collectionId?.let { collectionsById[it] },
                    onOrganize = onOrganizeEntry?.let { cb -> { cb(entry) } }
                )
            }
        }
    }
}

@Composable
fun HomeFeedScreen(
    allEntries: List<JournalEntry>,
    filteredEntries: List<JournalEntry>,
    collectionsById: Map<String, CollectionItem>,
    people: List<PersonItem>,
    readingStates: Map<String, EntryReadingState>,
    libraryView: LibraryViewMode,
    query: String,
    filterState: EntryFilterState,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (EntryFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onLibraryViewChange: (LibraryViewMode) -> Unit,
    onOpenFilters: () -> Unit,
    onOpenDomainSection: (DomainType) -> Unit,
    onJumpToReadingTarget: (entryId: String, chapterIndex: Int?, progress: Float?, quote: String?) -> Unit,
    onOpenEntry: (JournalEntry, List<String>) -> Unit,
    onTogglePin: (JournalEntry) -> Unit,
    attachmentsCount: Int = 0,
    attachmentsTotalBytes: Long = 0L,
    onOpenMediaLibrary: () -> Unit = {}
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    var page by remember { mutableIntStateOf(1) }
    var showAllHighlights by remember { mutableStateOf(false) }

    val activeFilterCount = filterState.activeCount(fixedDomain = null)
    val isDashboardMode = query.isBlank() && activeFilterCount == 0

    LaunchedEffect(query, filterState, filteredEntries.size) {
        page = 1
    }

    val domainCounts = remember(allEntries) {
        DomainType.entries.associateWith { d ->
            if (d == DomainType.GESICHT) {
                allEntries.count { it.domain == DomainType.GESICHT || it.domain == DomainType.EINDRUCK }
            } else {
                allEntries.count { it.domain == d }
            }
        }
    }
    val dashboardDomains = remember {
        DomainType.entries.filter { it != DomainType.EINDRUCK }
    }
    val entriesById = remember(allEntries) { allEntries.associateBy { it.id } }

    val recentlyViewed = remember(allEntries, readingStates) {
        allEntries
            .mapNotNull { entry -> readingStates[entry.id]?.takeIf { it.lastReadAt > 0L }?.let { entry to it } }
            .sortedByDescending { it.second.lastReadAt }
            .take(8)
    }

    val allHighlights = remember(entriesById, readingStates) {
        readingStates.values
            .flatMap { rs ->
                val entry = entriesById[rs.entryId] ?: return@flatMap emptyList()
                rs.highlights.map { hl -> DashboardHighlightItem(entry, hl) }
            }
            .sortedByDescending { it.highlight.createdAt }
    }

    val spotlight = remember(filteredEntries, isDashboardMode) {
        if (isDashboardMode) {
            filteredEntries.firstOrNull { it.pinned } ?: filteredEntries.firstOrNull()
        } else null
    }

    val feedItems = remember(filteredEntries, spotlight) {
        if (spotlight != null) filteredEntries.filterNot { it.id == spotlight.id }
        else filteredEntries
    }

    val totalPages = ((feedItems.size + PAGE_SIZE - 1) / PAGE_SIZE).coerceAtLeast(1)
    val safePage = page.coerceIn(1, totalPages)
    val pageItems = remember(feedItems, safePage) {
        val from = (safePage - 1) * PAGE_SIZE
        val to = (from + PAGE_SIZE).coerceAtMost(feedItems.size)
        if (from < feedItems.size) feedItems.subList(from, to) else emptyList()
    }
    val contextIds = remember(filteredEntries) { filteredEntries.map { it.id } }

    // Kontext-Sidebar (RightSidebarSpec wie BibleReader) für Filter, Sortierung & Ansicht
    val rightSidebarController = LocalRightSidebarController.current
    val homeSortOptions = remember { SortOption.forScope(null) }
    val homeViewOptions = remember { DomainSectionConfig.viewOptionsFor(PageScopeKey.HOME, null) }
    val homeSidebarSpec = RightSidebarSpec(
        title = "Übersicht",
        subtitle = "${filteredEntries.size} Einträge",
        sections = listOf(
            "FILTER & SUCHE" to buildList {
                add(
                    RightSidebarItem(
                        id = "open_filters",
                        label = "Filter öffnen",
                        icon = Icons.Outlined.FilterList,
                        badgeText = if (activeFilterCount > 0) activeFilterCount.toString() else null,
                        dotColor = if (activeFilterCount > 0) palette.accent else null,
                        onClick = onOpenFilters
                    )
                )
                if (activeFilterCount > 0 || query.isNotBlank()) {
                    add(
                        RightSidebarItem(
                            id = "reset_filters",
                            label = "Filter zurücksetzen",
                            icon = Icons.Outlined.FilterAltOff,
                            onClick = {
                                onQueryChange("")
                                onResetFilters()
                            }
                        )
                    )
                }
            },
            "SORTIERUNG" to homeSortOptions.map { opt ->
                RightSidebarItem(
                    id = "sort_${opt.id}",
                    label = opt.labelFor(null),
                    icon = Icons.Outlined.Sort,
                    dotColor = if (filterState.sortBy == opt) palette.accent else null,
                    onClick = { onFilterChange(filterState.copy(sortBy = opt)) }
                )
            },
            "ANSICHT" to homeViewOptions.map { vo ->
                RightSidebarItem(
                    id = "view_${vo.mode.name.lowercase()}",
                    label = vo.label,
                    icon = vo.icon,
                    dotColor = if (libraryView == vo.mode) palette.accent else null,
                    onClick = { onLibraryViewChange(vo.mode) }
                )
            }
        )
    )
    androidx.compose.runtime.LaunchedEffect(rightSidebarController, homeSidebarSpec) {
        rightSidebarController?.publish(homeSidebarSpec)
    }
    androidx.compose.runtime.DisposableEffect(rightSidebarController) {
        onDispose {
            if (rightSidebarController?.spec?.title == "Übersicht") {
                rightSidebarController.publish(null)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_feed_screen"),
        contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {

        // 2. Active Filter Chips (when filtering)
        if (activeFilterCount > 0) {
            item(key = "home_active_chips") {
                ActiveFilterChipRow(
                    filterState = filterState,
                    fixedDomain = null,
                    collectionsById = collectionsById,
                    people = people,
                    onUpdate = onFilterChange,
                    onResetAll = onResetFilters
                )
            }
        }

        // 3. Dashboard Overview Sections (shown in clean default state)
        if (isDashboardMode) {
            // 3a. Compact Editorial Domain Grid + Slim Media Shortcut
            item(key = "dashboard_categories") {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    DashboardSectionHeader(
                        title = "Bereiche",
                        trailingText = "${allEntries.size} Einträge"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        dashboardDomains.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                pair.forEach { d ->
                                    val spec = palette.domainColors(d)
                                    val count = domainCounts[d] ?: 0
                                    val tileLabel = if (d == DomainType.GESICHT) "Gesichte" else d.pluralLabel
                                    SanctuaryCard(
                                        onClick = { onOpenDomainSection(d) },
                                        cornerRadius = 10.dp,
                                        containerColor = spec.bg,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("dashboard_domain_${d.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 11.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = dashboardDomainIcon(d),
                                                contentDescription = tileLabel,
                                                tint = spec.fg,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = tileLabel,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontSize = 13.sp,
                                                    color = palette.text,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "$count",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.5.sp,
                                                    color = spec.fg,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }

                        // Compact single-line Medien & Anhänge Hub Shortcut
                        SanctuaryCard(
                            onClick = onOpenMediaLibrary,
                            cornerRadius = 10.dp,
                            containerColor = palette.mediaBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("dashboard_open_media")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 11.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PermMedia,
                                    contentDescription = "Medien & Anhänge",
                                    tint = palette.mediaFg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Medien & Anhänge",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 13.sp,
                                        color = palette.text,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                val sub = if (attachmentsCount > 0) {
                                    "$attachmentsCount · ${AttachmentStorageManager.formatFileSize(attachmentsTotalBytes)}"
                                } else {
                                    "Dateien"
                                }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        color = palette.mediaFg,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = palette.mediaFg.copy(alpha = 0.72f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3b. Recently Viewed ("Zuletzt angeschaut") — sleek compact horizontal cards
            if (recentlyViewed.isNotEmpty()) {
                item(key = "dashboard_recent_viewed") {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        DashboardSectionHeader(
                            title = "Zuletzt angeschaut",
                            trailingText = "${recentlyViewed.size} geöffnet",
                            icon = Icons.Outlined.History
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            contentPadding = PaddingValues(vertical = 1.dp)
                        ) {
                            items(recentlyViewed, key = { "recent_${it.first.id}" }) { (entry, rs) ->
                                val spec = palette.domainColors(entry.domain)
                                val pct = (rs.progress * 100f).roundToInt().coerceIn(0, 100)
                                SanctuaryCard(
                                    onClick = {
                                        onJumpToReadingTarget(
                                            entry.id,
                                            rs.chapterIndex,
                                            rs.progress.takeIf { it > 0.01f },
                                            null
                                        )
                                    },
                                    cornerRadius = 10.dp,
                                    modifier = Modifier
                                        .width(196.dp)
                                        .testTag("dashboard_recent_${entry.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(spec.bar)
                                                )
                                                Text(
                                                    text = entry.domain.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.5.sp,
                                                        color = spec.fg,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = formatRelativeTime(rs.lastReadAt),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    color = palette.muted
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                        Text(
                                            text = entry.title.ifBlank { "Ohne Titel" },
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = LoraFontFamily,
                                                fontSize = 13.5.sp,
                                                lineHeight = 17.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.text
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val detail = buildString {
                                            if (rs.lastChapterTitle.isNotBlank()) {
                                                append(rs.lastChapterTitle)
                                            } else if (entry.date.isNotBlank()) {
                                                append(formatGermanDate(entry.date))
                                            }
                                            if (pct > 0) {
                                                if (isNotEmpty()) append(" · ")
                                                append("$pct%")
                                            }
                                        }
                                        if (detail.isNotBlank()) {
                                            Text(
                                                text = detail,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.5.sp,
                                                    color = palette.muted
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (rs.progress > 0.01f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(palette.surfaceFloating)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(rs.progress.coerceIn(0.04f, 1f))
                                                        .fillMaxHeight()
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(spec.bar)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3c. Color Highlights ("Markierungen") — unified compact editorial notebook card
            if (allHighlights.isNotEmpty()) {
                item(key = "dashboard_highlights") {
                    val visible = if (showAllHighlights) allHighlights else allHighlights.take(2)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        DashboardSectionHeader(
                            title = "Markierungen",
                            trailingText = if (allHighlights.size <= 2) "${allHighlights.size}" else null,
                            icon = Icons.Outlined.Palette,
                            trailingAction = if (allHighlights.size > 2) {
                                {
                                    TextButton(
                                        onClick = { showAllHighlights = !showAllHighlights },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (showAllHighlights) "Weniger" else "Alle (${allHighlights.size})",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = palette.accent,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                    }
                                }
                            } else null
                        )
                        SanctuaryCard() {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                visible.forEachIndexed { idx, item ->
                                    val hl = item.highlight
                                    val swatch = parseHexColor(hl.colorHex, Color(0xFFFDE68A))
                                    val spec = palette.domainColors(item.entry.domain)
                                    if (idx > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp)
                                                .height(1.dp)
                                                .background(palette.border.copy(alpha = 0.75f))
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable {
                                                onJumpToReadingTarget(
                                                    item.entry.id,
                                                    hl.chapterIndex,
                                                    null,
                                                    hl.text
                                                )
                                            }
                                            .padding(horizontal = 12.dp, vertical = 9.dp)
                                            .testTag("dashboard_highlight_${hl.id}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(30.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(swatch)
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "„${hl.text}“",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = LoraFontFamily,
                                                    fontSize = 13.sp,
                                                    lineHeight = 18.sp,
                                                    color = palette.text,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = item.entry.domain.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.5.sp,
                                                        color = spec.fg,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "· ${item.entry.title.ifBlank { "Ohne Titel" }} · Kap. ${hl.chapterIndex + 1}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.5.sp,
                                                        color = palette.muted
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.Outlined.ChevronRight,
                                            contentDescription = "Zur Markierung springen",
                                            tint = palette.muted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Latest / Filtered Entries Header
        item(key = "home_feed_header_controls") {
            DashboardSectionHeader(
                title = if (isDashboardMode) "Neueste Einträge" else "Gefilterte Einträge",
                trailingText = "${filteredEntries.size}"
            )
        }

        // 5. Hero Spotlight Card
        if (spotlight != null) {
            item(key = "hero_${spotlight.id}") {
                HeroSpotlightCard(
                    entry = spotlight,
                    collection = spotlight.collectionId?.let { collectionsById[it] },
                    onClick = { onOpenEntry(spotlight, contextIds) },
                    onTogglePin = { onTogglePin(spotlight) }
                )
            }
        }

        // 6. Entries List / Grid / Shelf / Compact or Empty State
        if (filteredEntries.isEmpty()) {
            item(key = "home_empty") {
                SanctuaryCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (allEntries.isEmpty()) {
                                "Noch keine Einträge vorhanden"
                            } else {
                                "Keine passenden Einträge gefunden"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(color = palette.text),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (allEntries.isEmpty()) {
                                "Tippe oben rechts auf „+“, um deinen ersten Eintrag anzulegen, oder importiere dein Backup über „Import & Export“."
                            } else {
                                "Passe Suchbegriff oder Filter der Startseite an."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                            textAlign = TextAlign.Center
                        )
                        if (activeFilterCount > 0 || query.isNotBlank()) {
                            Button(
                                onClick = onResetFilters,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.ctaBg,
                                    contentColor = palette.ctaText
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Startseiten-Filter zurücksetzen")
                            }
                        }
                    }
                }
            }
        } else {
            libraryItems(
                entries = pageItems,
                viewMode = libraryView,
                collectionsById = collectionsById,
                readingStates = readingStates,
                searchHighlight = query,
                onOpenEntry = { e -> onOpenEntry(e, contextIds) },
                onTogglePin = onTogglePin
            )

            if (totalPages > 1) {
                item(key = "home_pagination") {
                    PaginationBar(
                        currentPage = safePage,
                        totalPages = totalPages,
                        totalCount = feedItems.size,
                        onPageChange = { page = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardSectionHeader(
    title: String,
    trailingText: String? = null,
    icon: ImageVector? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val palette = LocalSanctuaryColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surfaceFloating)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = LoraFontFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailingAction != null) {
                trailingAction()
            } else if (!trailingText.isNullOrBlank()) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        color = palette.muted,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }
        com.example.ui.components.SanctuaryDashedDivider(color = palette.border)
    }
}

private fun dashboardDomainIcon(domain: DomainType): ImageVector = when (domain) {
    DomainType.PREDIGT -> Icons.Outlined.RecordVoiceOver
    DomainType.TRAUM -> Icons.Outlined.Bedtime
    DomainType.GESICHT -> Icons.Outlined.Visibility
    DomainType.EINDRUCK -> Icons.Outlined.Bolt
    DomainType.BIBELNOTIZ -> Icons.Outlined.MenuBook
    DomainType.JOURNAL -> Icons.Outlined.EditNote
    DomainType.EBOOK -> Icons.Outlined.AutoStories
}
