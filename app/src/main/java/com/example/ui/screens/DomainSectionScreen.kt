package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch
import com.example.data.CollectionItem
import com.example.data.DomainType
import com.example.data.EntryReadingState
import com.example.data.EntryStatus
import com.example.data.JournalEntry
import com.example.data.LibraryViewMode
import com.example.data.NoteScopeType
import com.example.data.PersonItem
import com.example.domain.BibleParser
import com.example.domain.PersonMatcher
import com.example.ui.components.ActiveFilterChipRow
import com.example.ui.components.BibleIndexCompactRow
import com.example.ui.components.BibleStudyCard
import com.example.ui.components.BibleStudyGridCard
import com.example.ui.components.BookCoverCard
import com.example.ui.components.CompactEntryRow
import com.example.ui.components.DomainSectionConfig
import com.example.ui.components.DreamChronicleCard
import com.example.ui.components.DreamCompactRow
import com.example.ui.components.DreamSymbolGridCard
import com.example.ui.components.EntryFilterState
import com.example.ui.components.EntryRowCard
import com.example.ui.components.ImpressionChronicleCard
import com.example.ui.components.ImpressionCompactRow
import com.example.ui.components.ImpressionGridCard
import com.example.ui.components.JournalCollectionEditDialog
import com.example.ui.components.JournalCompactRow
import com.example.ui.components.JournalEditorialCard
import com.example.ui.components.JournalGridCard
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FilterAltOff
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.ViewList
import com.example.ui.components.LocalRightSidebarController
import com.example.ui.components.PageScopeKey
import com.example.ui.components.PaginationBar
import com.example.ui.components.RightSidebarItem
import com.example.ui.components.RightSidebarSpec
import com.example.ui.components.SortOption
import com.example.ui.components.SanctuaryCard
import com.example.ui.components.SanctuaryCompactInput
import com.example.ui.components.SanctuaryDropdown
import com.example.ui.components.SanctuaryDropdownOption
import com.example.ui.components.SanctuaryGlassCard
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.ScopedSortButton
import com.example.ui.components.ScopedViewSwitcher
import com.example.ui.components.SearchAndFilterBar
import com.example.ui.components.SermonArchiveCompactRow
import com.example.ui.components.SermonDurationFilter
import com.example.ui.components.SermonGridCard
import com.example.ui.components.SermonListCard
import com.example.ui.components.VisionCompactRow
import com.example.ui.components.VisionDiscernmentCard
import com.example.ui.components.VisionGridCard
import com.example.ui.components.extractCanonicalBibleBook
import com.example.ui.components.extractEntryMonthKey
import com.example.ui.components.formatGermanDate
import com.example.ui.components.formatGermanMonthLabel
import com.example.ui.components.hasEntryBibleAnchor
import com.example.ui.components.sanctuaryDropdownColor
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.parseHexColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val SECTION_PAGE_SIZE = 24

private data class DomainKpi(
    val value: String,
    val label: String,
    val accent: Boolean = false
)

@Composable
fun DomainSectionScreen(
    domain: DomainType,
    allEntriesInDomain: List<JournalEntry>,
    filteredEntries: List<JournalEntry>,
    collections: List<CollectionItem>,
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
    onOpenEntry: (JournalEntry, List<String>) -> Unit,
    onTogglePin: (JournalEntry) -> Unit,
    onCreateCollection: (CollectionItem) -> Unit = {},
    onDeleteCollection: ((CollectionItem) -> Unit)? = null
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    val domainSpec = palette.domainColors(domain)
    val scopeKey = remember(domain) { PageScopeKey.forDomain(domain) }
    val effectiveView = remember(libraryView, scopeKey, domain) {
        DomainSectionConfig.effectiveViewMode(libraryView, scopeKey, domain)
    }

    var editingJournalCollection by remember { mutableStateOf<CollectionItem?>(null) }
    var showJournalDialog by remember { mutableStateOf(false) }
    var pendingDeleteJournal by remember { mutableStateOf<CollectionItem?>(null) }
    var directoryQuery by remember(domain) { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()

    val selectedJournalId = if (domain == DomainType.JOURNAL) filterState.collectionId else null
    val isJournalDirectoryMode = domain == DomainType.JOURNAL && selectedJournalId == null
    val selectedJournalItem = remember(selectedJournalId, collectionsById) {
        if (selectedJournalId != null && selectedJournalId != EntryFilterState.UNASSIGNED_COLLECTION_ID) {
            collectionsById[selectedJournalId]
        } else null
    }

    if (domain == DomainType.JOURNAL && selectedJournalId != null) {
        BackHandler {
            onQueryChange("")
            onFilterChange(
                filterState.copy(
                    collectionId = null,
                    month = null,
                    year = null,
                    hasBibleRef = null,
                    pinnedOnly = false
                )
            )
        }
    }

    var page by remember(domain) { mutableIntStateOf(1) }
    LaunchedEffect(domain, query, filterState, filteredEntries.size) { page = 1 }

    val totalPages = ((filteredEntries.size + SECTION_PAGE_SIZE - 1) / SECTION_PAGE_SIZE).coerceAtLeast(1)
    val safePage = page.coerceIn(1, totalPages)
    val pageItems = remember(filteredEntries, safePage) {
        val from = (safePage - 1) * SECTION_PAGE_SIZE
        val to = (from + SECTION_PAGE_SIZE).coerceAtMost(filteredEntries.size)
        if (from < filteredEntries.size) filteredEntries.subList(from, to) else emptyList()
    }
    val contextIds = remember(filteredEntries) { filteredEntries.map { it.id } }

    val journalCollections = remember(domain, collections) {
        if (domain == DomainType.JOURNAL) {
            collections.filter { it.isJournal }.sortedBy { it.name.lowercase() }
        } else emptyList()
    }
    val journalEntryCounts = remember(domain, allEntriesInDomain) {
        if (domain == DomainType.JOURNAL) {
            allEntriesInDomain.mapNotNull { it.collectionId?.takeIf(String::isNotBlank) }
                .groupingBy { it }
                .eachCount()
        } else emptyMap()
    }
    val journalLatestDates = remember(domain, allEntriesInDomain) {
        if (domain == DomainType.JOURNAL) {
            val map = HashMap<String, String>()
            allEntriesInDomain.forEach { e ->
                val key = e.collectionId?.takeIf(String::isNotBlank) ?: EntryFilterState.UNASSIGNED_COLLECTION_ID
                val existing = map[key]
                if (existing == null || e.date > existing) {
                    map[key] = e.date
                }
            }
            map
        } else emptyMap()
    }
    val unassignedJournalCount = remember(domain, allEntriesInDomain) {
        if (domain == DomainType.JOURNAL) allEntriesInDomain.count { it.collectionId.isNullOrBlank() } else 0
    }

    // Domain-specific KPI ribbon
    val kpis = remember(domain, allEntriesInDomain, readingStates, people, journalCollections.size) {
        computeDomainKpis(domain, allEntriesInDomain, readingStates, people, journalCollections.size)
    }

    val domainBibleBooks = remember(domain, allEntriesInDomain, filterState.testament) {
        if (domain == DomainType.BIBELNOTIZ) {
            allEntriesInDomain.mapNotNull { extractCanonicalBibleBook(it) }
                .distinct()
                .filter { book ->
                    val t = filterState.testament ?: return@filter true
                    BibleParser.BOOK_BY_NAME[book]?.testament == t
                }
                .sortedBy { BibleParser.BOOK_ORDER[it] ?: 999 }
        } else emptyList()
    }
    val domainMonths = remember(domain, allEntriesInDomain, selectedJournalId) {
        if (domain == DomainType.JOURNAL) {
            val base = if (selectedJournalId == null) allEntriesInDomain
            else if (selectedJournalId == EntryFilterState.UNASSIGNED_COLLECTION_ID) {
                allEntriesInDomain.filter { it.collectionId.isNullOrBlank() }
            } else {
                allEntriesInDomain.filter { it.collectionId == selectedJournalId }
            }
            base.mapNotNull { extractEntryMonthKey(it) }
                .distinct()
                .sortedDescending()
                .take(10)
        } else emptyList()
    }

    val filteredJournalCollections = remember(journalCollections, directoryQuery) {
        val q = directoryQuery.trim()
        if (q.isEmpty()) journalCollections
        else journalCollections.filter {
            it.name.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true)
        }
    }

    val activeFilterCount = filterState.activeCount(fixedDomain = domain)

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("section_screen_${domain.id}"),
        contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        if (isJournalDirectoryMode) {
            // STAGE 1: Geistliches Journal -> Overview of all Sub-Journals with entry counts
            item(key = "section_hero_journal_dir") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SanctuaryPageHeader(
                        title = domainTitle(domain),
                        subtitle = ""
                    )
                    SanctuaryUnifiedActionBar(scrollableCenter = true) {
                        // Group 1: Journal Metrics
                        SanctuaryGlassPill(containerColor = palette.surfaceFloating) {
                            kpis.forEach { kpi ->
                                SanctuaryPillTabItem(
                                    label = "${kpi.value} ${kpi.label}",
                                    accentDot = if (kpi.accent) domainSpec.bar else null,
                                    selected = false,
                                    onClick = {}
                                )
                            }
                        }

                        // Group 2: Create Sub-Journal Action
                        SanctuaryGlassPill(containerColor = palette.surface) {
                            SanctuaryGlassIconButton(
                                icon = Icons.Outlined.Add,
                                contentDescription = "Neues Unter-Journal",
                                onClick = {
                                    editingJournalCollection = null
                                    showJournalDialog = true
                                },
                                tint = palette.accent,
                                size = 34.dp,
                                iconSize = 18.dp,
                                standalone = false,
                                modifier = Modifier.testTag("journal_create_collection_button")
                            )
                        }
                    }
                }
            }

            item(key = "journal_dir_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (journalCollections.size >= 4 || directoryQuery.isNotBlank()) {
                        SanctuaryCompactInput(
                            value = directoryQuery,
                            onValueChange = { directoryQuery = it },
                            leadingIcon = Icons.Outlined.Search,
                            placeholder = "Unter-Journal suchen…",
                            clearable = true,
                            testTag = "journal_directory_search"
                        )
                    }
                    Text(
                        text = "Unter-Journals (${filteredJournalCollections.size})",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = palette.muted,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }

            if (filteredJournalCollections.isEmpty() && unassignedJournalCount == 0) {
                item(key = "journal_dir_empty") {
                    SanctuaryCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(domainSpec.bg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                    contentDescription = null,
                                    tint = domainSpec.fg,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = if (directoryQuery.isNotBlank()) {
                                    "Kein Unter-Journal"
                                } else {
                                    "Keine Unter-Journals"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold
                                ),
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = {
                                    editingJournalCollection = null
                                    showJournalDialog = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.ctaBg,
                                    contentColor = palette.ctaText
                                )
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Erstes Unter-Journal anlegen", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                items(
                    items = filteredJournalCollections,
                    key = { "jdir_${it.id}" }
                ) { col ->
                    val count = journalEntryCounts[col.id] ?: 0
                    val latestDate = journalLatestDates[col.id]
                    SubJournalDirectoryCard(
                        title = col.name,
                        subtitle = buildString {
                            if (col.description.isNotBlank()) {
                                append(col.description.trim())
                            } else if (!latestDate.isNullOrBlank()) {
                                append("Zuletzt: ${formatGermanDate(latestDate)}")
                            } else {
                                append("Noch keine Einträge")
                            }
                        },
                        accentColor = parseHexColor(col.color, domainSpec.bar),
                        count = count,
                        showActions = true,
                        onClick = {
                            directoryQuery = ""
                            onQueryChange("")
                            onFilterChange(
                                filterState.copy(
                                    collectionId = col.id,
                                    month = null,
                                    year = null,
                                    hasBibleRef = null,
                                    pinnedOnly = false
                                )
                            )
                            coroutineScope.launch { listState.scrollToItem(0) }
                        },
                        onEdit = {
                            editingJournalCollection = col
                            showJournalDialog = true
                        },
                        onDelete = { pendingDeleteJournal = col },
                        testTag = "journal_directory_card_${col.id}"
                    )
                }

                if (unassignedJournalCount > 0 && directoryQuery.isBlank()) {
                    item(key = "jdir_unassigned") {
                        val latestUnassigned = journalLatestDates[EntryFilterState.UNASSIGNED_COLLECTION_ID]
                        SubJournalDirectoryCard(
                            title = "Ohne Zuordnung",
                            subtitle = if (!latestUnassigned.isNullOrBlank()) {
                                "Allgemeine Einträge · Zuletzt ${formatGermanDate(latestUnassigned)}"
                            } else {
                                "Einträge ohne Unter-Journal"
                            },
                            accentColor = palette.muted,
                            count = unassignedJournalCount,
                            showActions = false,
                            onClick = {
                                directoryQuery = ""
                                onQueryChange("")
                                onFilterChange(
                                    filterState.copy(
                                        collectionId = EntryFilterState.UNASSIGNED_COLLECTION_ID,
                                        month = null,
                                        year = null,
                                        hasBibleRef = null,
                                        pinnedOnly = false
                                    )
                                )
                                coroutineScope.launch { listState.scrollToItem(0) }
                            },
                            onEdit = {},
                            onDelete = {},
                            testTag = "journal_directory_card_unassigned"
                        )
                    }
                }
            }
        } else {
            // STAGE 2 (Selected Sub-Journal for JOURNAL) OR standard DomainSectionScreen for all other domains
            if (domain == DomainType.JOURNAL) {
                val colColor = selectedJournalItem?.let { parseHexColor(it.color, domainSpec.bar) } ?: palette.muted
                val subTitle = selectedJournalItem?.name ?: "Ohne Zuordnung"
                val subTotalCount = if (selectedJournalId == EntryFilterState.UNASSIGNED_COLLECTION_ID) {
                    unassignedJournalCount
                } else {
                    journalEntryCounts[selectedJournalId] ?: 0
                }
                item(key = "section_hero_journal_sub_${selectedJournalId}") {
                    val desc = selectedJournalItem?.description?.trim().orEmpty()
                    val countLabel = if (subTotalCount == 1) "1 Eintrag" else "$subTotalCount Einträge"
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SanctuaryPageHeader(
                            title = subTitle,
                            subtitle = if (desc.isNotBlank()) "$countLabel · $desc" else countLabel
                        )
                        SanctuaryUnifiedActionBar(
                            onBack = {
                                onQueryChange("")
                                onFilterChange(
                                    filterState.copy(
                                        collectionId = null,
                                        month = null,
                                        year = null,
                                        hasBibleRef = null,
                                        pinnedOnly = false
                                    )
                                )
                            },
                            backTestTag = "journal_sub_back_button",
                            scrollableCenter = true
                        ) {
                            // Group 1: Active Sub-Journal Status
                            SanctuaryGlassPill(containerColor = palette.surfaceFloating) {
                                SanctuaryPillTabItem(
                                    label = "Journal",
                                    accentDot = colColor,
                                    count = subTotalCount,
                                    selected = true,
                                    onClick = {}
                                )
                            }

                            // Group 2: Sub-Journal Management
                            if (selectedJournalItem != null) {
                                SanctuaryGlassPill(containerColor = palette.surface) {
                                    SanctuaryGlassIconButton(
                                        icon = Icons.Outlined.Edit,
                                        contentDescription = "Unter-Journal bearbeiten",
                                        onClick = {
                                            editingJournalCollection = selectedJournalItem
                                            showJournalDialog = true
                                        },
                                        size = 34.dp,
                                        iconSize = 17.dp,
                                        standalone = false
                                    )
                                    SanctuaryGlassIconButton(
                                        icon = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Unter-Journal löschen",
                                        onClick = { pendingDeleteJournal = selectedJournalItem },
                                        tint = palette.danger,
                                        size = 34.dp,
                                        iconSize = 17.dp,
                                        standalone = false
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // 1. Neutral Frosted Domain Page Header + Compact KPI Pill Strip
                item(key = "section_hero_${domain.id}") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SanctuaryPageHeader(
                            title = domainTitle(domain),
                            subtitle = domainSubtitle(domain)
                        )
                        SanctuaryUnifiedActionBar(scrollableCenter = true) {
                            SanctuaryGlassPill(containerColor = palette.surfaceFloating) {
                                kpis.forEach { kpi ->
                                    SanctuaryPillTabItem(
                                        label = "${kpi.value} ${kpi.label}",
                                        accentDot = if (kpi.accent) domainSpec.bar else null,
                                        selected = false,
                                        onClick = {}
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2.+3. Suche, Filter, Sortierung & Ansicht → rechte Kontext-Sidebar (RightSidebarSpec wie BibleReader)
            item(key = "section_controls_${domain.id}") {
                val rightSidebarController = LocalRightSidebarController.current
                val sortOptions = remember(domain) { SortOption.forScope(domain) }
                val viewOptions = remember(scopeKey, domain) {
                    DomainSectionConfig.viewOptionsFor(scopeKey, domain)
                }
                val sidebarSpec = RightSidebarSpec(
                    title = domainTitle(domain),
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
                        "SORTIERUNG" to sortOptions.map { opt ->
                            RightSidebarItem(
                                id = "sort_${opt.id}",
                                label = opt.labelFor(domain),
                                icon = Icons.Outlined.Sort,
                                dotColor = if (filterState.sortBy == opt) palette.accent else null,
                                onClick = { onFilterChange(filterState.copy(sortBy = opt)) }
                            )
                        },
                        "ANSICHT" to viewOptions.map { vo ->
                            RightSidebarItem(
                                id = "view_${vo.mode.name.lowercase()}",
                                label = vo.label,
                                icon = vo.icon,
                                dotColor = if (effectiveView == vo.mode) palette.accent else null,
                                onClick = { onLibraryViewChange(vo.mode) }
                            )
                        }
                    )
                )
                androidx.compose.runtime.LaunchedEffect(rightSidebarController, sidebarSpec) {
                    rightSidebarController?.publish(sidebarSpec)
                }
                androidx.compose.runtime.DisposableEffect(rightSidebarController, domain.id) {
                    onDispose {
                        if (rightSidebarController?.spec?.title == domainTitle(domain)) {
                            rightSidebarController.publish(null)
                        }
                    }
                }
            }

            // 4. Active Filter Chips + Count Indicator
            if (activeFilterCount > 0 || query.isNotBlank()) {
                item(key = "section_active_chips_${domain.id}") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ActiveFilterChipRow(
                            filterState = filterState,
                            fixedDomain = domain,
                            collectionsById = collectionsById,
                            people = people,
                            onUpdate = onFilterChange,
                            onResetAll = onResetFilters
                        )
                        val scopeCount = if (domain == DomainType.JOURNAL) {
                            if (selectedJournalId == EntryFilterState.UNASSIGNED_COLLECTION_ID) unassignedJournalCount
                            else journalEntryCounts[selectedJournalId] ?: 0
                        } else allEntriesInDomain.size
                        Text(
                            text = "${filteredEntries.size} von $scopeCount Einträgen angezeigt",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.muted,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            // 5. Empty State or Bespoke Domain Cards
            if (filteredEntries.isEmpty()) {
                item(key = "section_empty_${domain.id}") {
                    val emptySubTotal = if (domain == DomainType.JOURNAL) {
                        if (selectedJournalId == EntryFilterState.UNASSIGNED_COLLECTION_ID) unassignedJournalCount
                        else journalEntryCounts[selectedJournalId] ?: 0
                    } else allEntriesInDomain.size
                    SanctuaryCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (emptySubTotal == 0) {
                                    if (domain == DomainType.JOURNAL && selectedJournalItem != null) {
                                        "Noch keine Einträge in „${selectedJournalItem.name}“"
                                    } else if (domain == DomainType.GESICHT) {
                                        "Noch keine Gesichte oder Eindrücke vorhanden"
                                    } else {
                                        "Noch keine ${domain.pluralLabel} vorhanden"
                                    }
                                } else {
                                    "Keine passenden Einträge gefunden"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold
                                ),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (emptySubTotal == 0) {
                                    "Erstelle deinen ersten Eintrag über „+“ oben rechts."
                                } else {
                                    "Passe deine Filter oder den Suchbegriff an."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                                textAlign = TextAlign.Center
                            )
                            if (activeFilterCount > 0 || query.isNotBlank()) {
                                Button(
                                    onClick = onResetFilters,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.surfaceFloating,
                                        contentColor = palette.text
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
                                ) {
                                    Text("Filter zurücksetzen", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            } else {
                domainEntriesItems(
                    domain = domain,
                    entries = pageItems,
                    viewMode = effectiveView,
                    collectionsById = collectionsById,
                    people = people,
                    readingStates = readingStates,
                    searchHighlight = query,
                    onOpenEntry = { e -> onOpenEntry(e, contextIds) },
                    onTogglePin = onTogglePin
                )

                if (totalPages > 1) {
                    item(key = "section_pagination_${domain.id}") {
                        PaginationBar(
                            currentPage = safePage,
                            totalPages = totalPages,
                            totalCount = filteredEntries.size,
                            onPageChange = { page = it }
                        )
                    }
                }
            }
        }
    }

    if (showJournalDialog) {
        JournalCollectionEditDialog(
            initial = editingJournalCollection,
            onSave = { saved -> onCreateCollection(saved) },
            onDismiss = {
                showJournalDialog = false
                editingJournalCollection = null
            }
        )
    }

    pendingDeleteJournal?.let { col ->
        AlertDialog(
            onDismissRequest = { pendingDeleteJournal = null },
            containerColor = sanctuaryDropdownColor(palette, LocalDisplaySettings.current.glassEnabled),
            title = { Text("Unter-Journal löschen?") },
            text = {
                Text("„${col.name}“ wird gelöscht. Zugehörige Einträge bleiben erhalten und verlieren nur die Zuordnung.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCollection?.invoke(col)
                        pendingDeleteJournal = null
                    }
                ) {
                    Text("Löschen", color = palette.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteJournal = null }) {
                    Text("Abbrechen")
                }
            }
        )
    }
}

@Composable
private fun SubJournalDirectoryCard(
    title: String,
    subtitle: String,
    accentColor: Color,
    count: Int,
    showActions: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    testTag: String
) {
    val palette = LocalSanctuaryColors.current
    SanctuaryGlassCard(
        onClick = onClick,
        cornerRadius = 11.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
                // Zeile 1: Icon, Titel, Eintragszähler & Pfeil
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentColor.copy(alpha = if (palette.isDark) 0.22f else 0.13f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (showActions) Icons.AutoMirrored.Outlined.MenuBook else Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = palette.text
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accentColor.copy(alpha = if (palette.isDark) 0.20f else 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = accentColor,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                            Text(
                                text = if (count == 1) "Eintrag" else "Einträge",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = accentColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Zeile 2: Beschreibung / Zuletzt aktualisiert + Bearbeiten & Löschen
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 2.dp)
                    )

                    if (showActions) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onEdit)
                                    .testTag("${testTag}_edit"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Unter-Journal bearbeiten",
                                    tint = palette.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onDelete)
                                    .testTag("${testTag}_delete"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Unter-Journal löschen",
                                    tint = palette.danger,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
private fun DomainInlineQuickFilters(
    domain: DomainType,
    filterState: EntryFilterState,
    bibleBooks: List<String>,
    months: List<String>,
    onFilterChange: (EntryFilterState) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (domain) {
            DomainType.PREDIGT -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Status",
                        selected = filterState.status,
                        activeHighlight = filterState.status != null,
                        options = buildList {
                            add(SanctuaryDropdownOption(null, "Alle Status", dotColor = palette.muted))
                            EntryStatus.forDomain(DomainType.PREDIGT).forEach { st ->
                                add(
                                    SanctuaryDropdownOption(
                                        value = st,
                                        label = st.label,
                                        dotColor = palette.statusColors(st).second
                                    )
                                )
                            }
                        },
                        onSelect = { onFilterChange(filterState.copy(status = it)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_filter_predigt_status")
                    )
                    SanctuaryDropdown(
                        label = "Predigtdauer",
                        selected = filterState.durationBucket,
                        activeHighlight = filterState.durationBucket != null,
                        options = buildList {
                            add(SanctuaryDropdownOption(null, "Alle Längen"))
                            SermonDurationFilter.entries.forEach { db ->
                                add(SanctuaryDropdownOption(db, db.label))
                            }
                        },
                        onSelect = { onFilterChange(filterState.copy(durationBucket = it)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_filter_predigt_duration")
                    )
                }
            }

            DomainType.TRAUM -> {
                SanctuaryDropdown(
                    label = "Ansicht",
                    selected = filterState.pinnedOnly,
                    activeHighlight = filterState.pinnedOnly,
                    options = listOf(
                        SanctuaryDropdownOption(false, "Alle Träume"),
                        SanctuaryDropdownOption(true, "★ Nur Favoriten")
                    ),
                    onSelect = { onFilterChange(filterState.copy(pinnedOnly = it)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_filter_traum_view")
                )
            }

            DomainType.GESICHT -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Typ",
                        selected = filterState.domain,
                        activeHighlight = filterState.domain != null,
                        options = listOf(
                            SanctuaryDropdownOption(null, "Alle", dotColor = palette.muted),
                            SanctuaryDropdownOption(
                                DomainType.GESICHT,
                                "Gesichte",
                                dotColor = palette.domainColors(DomainType.GESICHT).bar
                            ),
                            SanctuaryDropdownOption(
                                DomainType.EINDRUCK,
                                "Eindrücke",
                                dotColor = palette.domainColors(DomainType.EINDRUCK).bar
                            )
                        ),
                        onSelect = { onFilterChange(filterState.copy(domain = it)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_filter_gesicht_type")
                    )
                    SanctuaryDropdown(
                        label = "Bibelbezug",
                        selected = filterState.hasBibleRef,
                        activeHighlight = filterState.hasBibleRef != null,
                        options = listOf(
                            SanctuaryDropdownOption(null, "Alle"),
                            SanctuaryDropdownOption(true, "Mit Bibelanker"),
                            SanctuaryDropdownOption(false, "Ohne Bibelanker")
                        ),
                        onSelect = { onFilterChange(filterState.copy(hasBibleRef = it)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_filter_gesicht_bibleref")
                    )
                }
                SanctuaryDropdown(
                    label = "Ansicht",
                    selected = filterState.pinnedOnly,
                    activeHighlight = filterState.pinnedOnly,
                    options = listOf(
                        SanctuaryDropdownOption(false, "Alle Einträge"),
                        SanctuaryDropdownOption(true, "★ Nur Favoriten")
                    ),
                    onSelect = { onFilterChange(filterState.copy(pinnedOnly = it)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_filter_gesicht_favorites")
                )
            }

            DomainType.EINDRUCK -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Ansicht",
                        selected = filterState.pinnedOnly,
                        activeHighlight = filterState.pinnedOnly,
                        options = listOf(
                            SanctuaryDropdownOption(false, "Alle Eindrücke"),
                            SanctuaryDropdownOption(true, "★ Nur Favoriten")
                        ),
                        onSelect = { onFilterChange(filterState.copy(pinnedOnly = it)) },
                        modifier = Modifier.weight(1f)
                    )
                    SanctuaryDropdown(
                        label = "Bibelbezug",
                        selected = filterState.hasBibleRef,
                        activeHighlight = filterState.hasBibleRef != null,
                        options = listOf(
                            SanctuaryDropdownOption(null, "Alle"),
                            SanctuaryDropdownOption(true, "Mit Bibelstelle"),
                            SanctuaryDropdownOption(false, "Ohne Bibelstelle")
                        ),
                        onSelect = { onFilterChange(filterState.copy(hasBibleRef = it)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            DomainType.BIBELNOTIZ -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Testament",
                        selected = filterState.testament,
                        activeHighlight = filterState.testament != null,
                        options = listOf(
                            SanctuaryDropdownOption(null, "AT & NT"),
                            SanctuaryDropdownOption("at", "Altes Test. (AT)"),
                            SanctuaryDropdownOption("nt", "Neues Test. (NT)")
                        ),
                        onSelect = { onFilterChange(filterState.copy(testament = it, bibleBook = null)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_filter_bibel_testament")
                    )
                    SanctuaryDropdown(
                        label = "Notiz-Ebene",
                        selected = filterState.noteScope,
                        activeHighlight = filterState.noteScope != null,
                        options = buildList {
                            add(SanctuaryDropdownOption(null, "Alle Ebenen"))
                            NoteScopeType.entries.forEach { ns ->
                                add(SanctuaryDropdownOption(ns, ns.label))
                            }
                        },
                        onSelect = { onFilterChange(filterState.copy(noteScope = it)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_filter_bibel_scope")
                    )
                }
                if (bibleBooks.isNotEmpty()) {
                    SanctuaryDropdown(
                        label = "Bibelbuch",
                        selected = filterState.bibleBook,
                        activeHighlight = filterState.bibleBook != null,
                        options = buildList {
                            add(SanctuaryDropdownOption(null, "Alle Bücher (${bibleBooks.size})"))
                            bibleBooks.forEach { book ->
                                add(SanctuaryDropdownOption(book, BibleParser.shortNameFor(book)))
                            }
                        },
                        onSelect = { onFilterChange(filterState.copy(bibleBook = it)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_filter_bibel_book")
                    )
                }
            }

            DomainType.JOURNAL -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Bibelbezug",
                        selected = filterState.hasBibleRef,
                        activeHighlight = filterState.hasBibleRef != null,
                        options = listOf(
                            SanctuaryDropdownOption(null, "Alle"),
                            SanctuaryDropdownOption(true, "Mit Bibelstelle"),
                            SanctuaryDropdownOption(false, "Freie Reflexion")
                        ),
                        onSelect = { onFilterChange(filterState.copy(hasBibleRef = it)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_filter_journal_bibleref")
                    )
                    if (months.isNotEmpty()) {
                        SanctuaryDropdown(
                            label = "Monat",
                            selected = filterState.month,
                            activeHighlight = filterState.month != null,
                            options = buildList {
                                add(SanctuaryDropdownOption(null, "Alle Monate"))
                                months.forEach { ym ->
                                    add(SanctuaryDropdownOption(ym, formatGermanMonthLabel(ym)))
                                }
                            },
                            onSelect = { onFilterChange(filterState.copy(month = it)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_filter_journal_month")
                        )
                    }
                }
            }

            DomainType.EBOOK -> {
                SanctuaryDropdown(
                    label = "Ansicht",
                    selected = filterState.pinnedOnly,
                    activeHighlight = filterState.pinnedOnly,
                    options = listOf(
                        SanctuaryDropdownOption(false, "Alle eBooks"),
                        SanctuaryDropdownOption(true, "★ Nur Favoriten")
                    ),
                    onSelect = { onFilterChange(filterState.copy(pinnedOnly = it)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_filter_ebook_view")
                )
            }
        }
    }
}

private fun LazyListScope.domainEntriesItems(
    domain: DomainType,
    entries: List<JournalEntry>,
    viewMode: LibraryViewMode,
    collectionsById: Map<String, CollectionItem>,
    people: List<PersonItem>,
    readingStates: Map<String, EntryReadingState>,
    searchHighlight: String,
    onOpenEntry: (JournalEntry) -> Unit,
    onTogglePin: (JournalEntry) -> Unit
) {
    when (viewMode) {
        LibraryViewMode.GRID -> {
            val rows = entries.chunked(2)
            itemsIndexed(rows, key = { idx, pair -> "dgrid_${domain.id}_${idx}_${pair.first().id}" }) { _, pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { e ->
                        val col = e.collectionId?.let { collectionsById[it] }
                        when (e.domain) {
                            DomainType.PREDIGT -> SermonGridCard(
                                entry = e,
                                collection = col,
                                onClick = { onOpenEntry(e) },
                                onTogglePin = { onTogglePin(e) },
                                modifier = Modifier.weight(1f)
                            )
                            DomainType.TRAUM -> DreamSymbolGridCard(
                                entry = e,
                                onClick = { onOpenEntry(e) },
                                onTogglePin = { onTogglePin(e) },
                                modifier = Modifier.weight(1f)
                            )
                            DomainType.GESICHT -> VisionGridCard(
                                entry = e,
                                onClick = { onOpenEntry(e) },
                                onTogglePin = { onTogglePin(e) },
                                modifier = Modifier.weight(1f)
                            )
                            DomainType.EINDRUCK -> ImpressionGridCard(
                                entry = e,
                                onClick = { onOpenEntry(e) },
                                onTogglePin = { onTogglePin(e) },
                                modifier = Modifier.weight(1f)
                            )
                            DomainType.BIBELNOTIZ -> BibleStudyGridCard(
                                entry = e,
                                onClick = { onOpenEntry(e) },
                                onTogglePin = { onTogglePin(e) },
                                modifier = Modifier.weight(1f)
                            )
                            DomainType.JOURNAL -> JournalGridCard(
                                entry = e,
                                collection = col,
                                onClick = { onOpenEntry(e) },
                                onTogglePin = { onTogglePin(e) },
                                modifier = Modifier.weight(1f)
                            )
                            DomainType.EBOOK -> BookCoverCard(
                                entry = e,
                                readingState = readingStates[e.id],
                                onClick = { onOpenEntry(e) },
                                onTogglePin = { onTogglePin(e) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        LibraryViewMode.COMPACT -> {
            itemsIndexed(entries, key = { _, e -> "dcompact_${domain.id}_${e.id}" }) { idx, e ->
                val col = e.collectionId?.let { collectionsById[it] }
                when (e.domain) {
                    DomainType.PREDIGT -> SermonArchiveCompactRow(
                        entry = e,
                        collection = col,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                    DomainType.TRAUM -> DreamCompactRow(
                        entry = e,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                    DomainType.GESICHT -> VisionCompactRow(
                        entry = e,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                    DomainType.EINDRUCK -> ImpressionCompactRow(
                        entry = e,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                    DomainType.BIBELNOTIZ -> BibleIndexCompactRow(
                        entry = e,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                    DomainType.JOURNAL -> JournalCompactRow(
                        entry = e,
                        collection = col,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                    DomainType.EBOOK -> CompactEntryRow(
                        entry = e,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        readingState = readingStates[e.id],
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                }
            }
        }

        else -> {
            itemsIndexed(entries, key = { _, e -> "dlist_${domain.id}_${e.id}" }) { idx, e ->
                val col = e.collectionId?.let { collectionsById[it] }
                when (e.domain) {
                    DomainType.PREDIGT -> SermonListCard(
                        entry = e,
                        collection = col,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                    DomainType.TRAUM -> DreamChronicleCard(
                        entry = e,
                        people = people,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                    DomainType.GESICHT -> VisionDiscernmentCard(
                        entry = e,
                        people = people,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                    DomainType.EINDRUCK -> ImpressionChronicleCard(
                        entry = e,
                        people = people,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                    DomainType.BIBELNOTIZ -> BibleStudyCard(
                        entry = e,
                        collection = col,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                    DomainType.JOURNAL -> JournalEditorialCard(
                        entry = e,
                        collection = col,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                    DomainType.EBOOK -> EntryRowCard(
                        entry = e,
                        collection = col,
                        zebraAlternate = idx % 2 == 1,
                        searchHighlight = searchHighlight,
                        readingState = readingStates[e.id],
                        onClick = { onOpenEntry(e) },
                        onTogglePin = { onTogglePin(e) }
                    )
                }
            }
        }
    }
}

private fun computeDomainKpis(
    domain: DomainType,
    entries: List<JournalEntry>,
    readingStates: Map<String, EntryReadingState>,
    people: List<PersonItem>,
    subJournalCount: Int = 0
): List<DomainKpi> {
    return when (domain) {
        DomainType.PREDIGT -> {
            val ready = entries.count { it.status == EntryStatus.BEREIT }
            val held = entries.count { it.status == EntryStatus.GEHALTEN }
            val withMinutes = entries.filter { it.targetMinutes > 0 }
            val avgMin = if (withMinutes.isNotEmpty()) {
                "${withMinutes.map { it.targetMinutes }.average().roundToInt()}'"
            } else "—"
            listOf(
                DomainKpi(entries.size.toString(), "Predigten", accent = true),
                DomainKpi(ready.toString(), "Bereit"),
                DomainKpi(held.toString(), "Gehalten"),
                DomainKpi(avgMin, "Ø Dauer")
            )
        }
        DomainType.TRAUM -> {
            val favs = entries.count { it.pinned }
            val currentYm = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
            val thisMonth = entries.count { it.date.startsWith(currentYm) }
            val withPeople = if (people.isEmpty()) 0 else entries.count {
                PersonMatcher.extractEntryPeople(it, people).isNotEmpty()
            }
            listOf(
                DomainKpi(entries.size.toString(), "Träume", accent = true),
                DomainKpi(favs.toString(), "Favoriten"),
                DomainKpi(thisMonth.toString(), "Monat"),
                DomainKpi(withPeople.toString(), "Personen")
            )
        }
        DomainType.GESICHT -> {
            val visionsCount = entries.count { it.domain == DomainType.GESICHT }
            val impressionsCount = entries.count { it.domain == DomainType.EINDRUCK }
            val favs = entries.count { it.pinned }
            val withBible = entries.count { hasEntryBibleAnchor(it) }
            listOf(
                DomainKpi(visionsCount.toString(), "Gesichte", accent = true),
                DomainKpi(impressionsCount.toString(), "Eindrücke"),
                DomainKpi(withBible.toString(), "Bibelanker"),
                DomainKpi(favs.toString(), "Favoriten")
            )
        }
        DomainType.EINDRUCK -> {
            val favs = entries.count { it.pinned }
            val currentYm = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
            val thisMonth = entries.count { it.date.startsWith(currentYm) }
            val withBible = entries.count { hasEntryBibleAnchor(it) }
            listOf(
                DomainKpi(entries.size.toString(), "Eindrücke", accent = true),
                DomainKpi(favs.toString(), "Favoriten"),
                DomainKpi(thisMonth.toString(), "Monat"),
                DomainKpi(withBible.toString(), "Bibelanker")
            )
        }
        DomainType.BIBELNOTIZ -> {
            val books = entries.mapNotNull { extractCanonicalBibleBook(it) }.distinct()
            val atCount = entries.count { e ->
                extractCanonicalBibleBook(e)?.let { BibleParser.BOOK_BY_NAME[it]?.testament == "at" } == true
            }
            val ntCount = entries.count { e ->
                extractCanonicalBibleBook(e)?.let { BibleParser.BOOK_BY_NAME[it]?.testament == "nt" } == true
            }
            listOf(
                DomainKpi(entries.size.toString(), "Notizen", accent = true),
                DomainKpi(books.size.toString(), "Bücher"),
                DomainKpi(atCount.toString(), "AT"),
                DomainKpi(ntCount.toString(), "NT")
            )
        }
        DomainType.JOURNAL -> {
            val currentYm = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
            val thisMonth = entries.count { it.date.startsWith(currentYm) }
            val pinned = entries.count { it.pinned }
            listOf(
                DomainKpi(subJournalCount.toString(), "Unter-Journals", accent = true),
                DomainKpi(entries.size.toString(), "Einträge"),
                DomainKpi(thisMonth.toString(), "Monat"),
                DomainKpi(pinned.toString(), "Favoriten")
            )
        }
        DomainType.EBOOK -> {
            val bookmarksTotal = entries.sumOf { readingStates[it.id]?.bookmarks?.size ?: 0 }
            val highlightsTotal = entries.sumOf { readingStates[it.id]?.highlights?.size ?: 0 }
            listOf(
                DomainKpi(entries.size.toString(), "eBooks", accent = true),
                DomainKpi(entries.count { it.pinned }.toString(), "Favoriten"),
                DomainKpi(bookmarksTotal.toString(), "Lesezeichen"),
                DomainKpi(highlightsTotal.toString(), "Farbmarker")
            )
        }
    }
}

private fun domainIcon(domain: DomainType): ImageVector = when (domain) {
    DomainType.PREDIGT -> Icons.Outlined.RecordVoiceOver
    DomainType.TRAUM -> Icons.Outlined.Bedtime
    DomainType.GESICHT -> Icons.Outlined.Visibility
    DomainType.EINDRUCK -> Icons.Outlined.Bolt
    DomainType.BIBELNOTIZ -> Icons.Outlined.MenuBook
    DomainType.JOURNAL -> Icons.Outlined.EditNote
    DomainType.EBOOK -> Icons.Outlined.AutoStories
}

private fun domainTitle(domain: DomainType): String = when (domain) {
    DomainType.PREDIGT -> "Predigtarchiv"
    DomainType.TRAUM -> "Traumtagebuch"
    DomainType.GESICHT -> "Gesichte & Eindrücke"
    DomainType.EINDRUCK -> "Eindrücke"
    DomainType.BIBELNOTIZ -> "Bibelstudium"
    DomainType.JOURNAL -> "Geistliches Journal"
    DomainType.EBOOK -> "eBook-Archiv"
}

private fun domainSubtitle(domain: DomainType): String = when (domain) {
    DomainType.PREDIGT -> "Predigtmanuskripte, Status & Zielzeit"
    DomainType.TRAUM -> "Nachtträume & Personen"
    DomainType.GESICHT -> "Gesichte, Eindrücke & biblische Anker"
    DomainType.EINDRUCK -> "Spontane geistliche Eindrücke & Impulse"
    DomainType.BIBELNOTIZ -> "Vers-, Kapitel- & Buchauslegungen in Bibelreihenfolge"
    DomainType.JOURNAL -> "Persönliche Notizen, Gebete & Reflexionen"
    DomainType.EBOOK -> "Digitale Bibliothek & Studienbücher"
}
