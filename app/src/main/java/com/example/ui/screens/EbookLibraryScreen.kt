package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FiberNew
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CollectionItem
import com.example.data.DisplaySettings
import com.example.data.DomainType
import com.example.data.EntryReadingState
import com.example.data.JournalEntry
import com.example.data.LibraryViewMode
import com.example.domain.ChapterSplitter
import com.example.domain.MarkdownParser
import com.example.ui.components.EbookFolderEditDialog
import com.example.ui.components.EbookOrganizeDialog
import com.example.ui.components.IconDropdownOption
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Sort
import com.example.ui.components.DomainSectionConfig
import com.example.ui.components.LocalRightSidebarController
import com.example.ui.components.PageScopeKey
import com.example.ui.components.RightSidebarItem
import com.example.ui.components.RightSidebarSpec
import com.example.ui.components.PaginationBar
import com.example.ui.components.ReaderDisplaySheet
import com.example.ui.components.ResumeReadingCard
import com.example.ui.components.SanctuaryCard
import com.example.ui.components.SanctuaryGlassCard
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryIconDropdown
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.ScopedViewSwitcher
import com.example.ui.components.SearchAndFilterBar
import com.example.ui.components.ebookFolderIcon
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.parseHexColor

private const val EBOOK_PAGE_SIZE = 24
private const val EBOOK_FOLDER_UNASSIGNED = "__ebook_unassigned__"

private enum class EbookReadFilter(val id: String, val label: String) {
    ALL("all", "Alle"),
    READING("reading", "Am Lesen"),
    UNREAD("unread", "Neu"),
    FINISHED("finished", "Gelesen"),
    FAVORITES("favorites", "Favoriten"),
    ANNOTATED("annotated", "Notiert")
}

private enum class EbookSortMode(val id: String, val label: String) {
    RECENT_READ("recent", "Zuletzt gelesen"),
    FOLDER("folder", "Nach Ordner"),
    AUTHOR("author", "Autor A–Z"),
    PROGRESS("progress", "Lesefortschritt"),
    CHAPTERS_DESC("chapters", "Meiste Kapitel"),
    READING_TIME_DESC("length", "Längste Lesezeit"),
    NEWEST("newest", "Neueste zuerst"),
    TITLE("title", "Titel A–Z")
}

@Composable
fun EbookLibraryScreen(
    allEntries: List<JournalEntry>,
    collections: List<CollectionItem>,
    collectionsById: Map<String, CollectionItem>,
    readingStates: Map<String, EntryReadingState>,
    libraryView: LibraryViewMode,
    listState: LazyListState,
    onLibraryViewChange: (LibraryViewMode) -> Unit,
    onUpdateDisplay: ((DisplaySettings) -> DisplaySettings) -> Unit,
    onImportMarkdownEbooks: () -> Unit,
    onCreateNewEbook: (collectionId: String?) -> Unit,
    onOpenEntry: (JournalEntry, List<String>) -> Unit,
    onTogglePin: (JournalEntry) -> Unit,
    onSaveFolder: (CollectionItem) -> Unit,
    onDeleteFolder: (CollectionItem) -> Unit,
    onOrganizeEbook: (entry: JournalEntry, collectionId: String?, author: String) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    val ebookColors = palette.domainColors(DomainType.EBOOK)

    val scopedEntries = remember(allEntries) {
        allEntries.filter { it.domain == DomainType.EBOOK }
    }
    val ebookFolders = remember(collections) {
        collections.filter { it.isEbookFolder }.sortedBy { it.name.lowercase() }
    }
    val folderCounts = remember(scopedEntries) {
        scopedEntries.mapNotNull { it.collectionId?.takeIf(String::isNotBlank) }
            .groupingBy { it }
            .eachCount()
    }
    val unassignedCount = remember(scopedEntries, collectionsById) {
        scopedEntries.count { e ->
            val cid = e.collectionId
            cid.isNullOrBlank() || collectionsById[cid]?.isEbookFolder != true
        }
    }
    val distinctAuthors = remember(scopedEntries) {
        scopedEntries.map { it.subtitle.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var overviewModeName by rememberSaveable { mutableStateOf(EbookOverviewMode.LIBRARY.name) }
    var openedCategoryKey by rememberSaveable { mutableStateOf<String?>(null) }
    var openedAuthorKey by rememberSaveable { mutableStateOf<String?>(null) }

    val overviewMode = remember(overviewModeName) {
        runCatching { EbookOverviewMode.valueOf(overviewModeName) }.getOrDefault(EbookOverviewMode.LIBRARY)
    }
    fun setOverviewMode(mode: EbookOverviewMode) {
        overviewModeName = mode.name
        if (mode != EbookOverviewMode.CATEGORIES) openedCategoryKey = null
        if (mode != EbookOverviewMode.AUTHORS) openedAuthorKey = null
    }

    var readFilterId by rememberSaveable { mutableStateOf(EbookReadFilter.ALL.id) }
    var sortModeId by rememberSaveable { mutableStateOf(EbookSortMode.RECENT_READ.id) }
    var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedAuthor by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showDisplaySheet by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<CollectionItem?>(null) }
    var organizeTarget by remember { mutableStateOf<JournalEntry?>(null) }

    val handleOverviewBack: () -> Unit = {
        when {
            showDisplaySheet -> showDisplaySheet = false
            overviewMode == EbookOverviewMode.CATEGORIES && openedCategoryKey != null -> {
                openedCategoryKey = null
            }
            overviewMode == EbookOverviewMode.AUTHORS && openedAuthorKey != null -> {
                openedAuthorKey = null
            }
            overviewMode != EbookOverviewMode.LIBRARY -> {
                setOverviewMode(EbookOverviewMode.LIBRARY)
            }
        }
    }

    BackHandler(enabled = showDisplaySheet || overviewMode != EbookOverviewMode.LIBRARY) {
        handleOverviewBack()
    }

    // Clear stale selected folder if it was deleted
    LaunchedEffect(ebookFolders, selectedFolderId) {
        val sel = selectedFolderId
        if (sel != null && sel != EBOOK_FOLDER_UNASSIGNED && ebookFolders.none { it.id == sel }) {
            selectedFolderId = null
        }
    }

    val activeFilter = EbookReadFilter.entries.firstOrNull { it.id == readFilterId } ?: EbookReadFilter.ALL
    val activeSort = EbookSortMode.entries.firstOrNull { it.id == sortModeId } ?: EbookSortMode.RECENT_READ
    val activeFolder = remember(selectedFolderId, ebookFolders) {
        selectedFolderId?.let { id -> ebookFolders.firstOrNull { it.id == id } }
    }

    val stats = remember(scopedEntries, readingStates) {
        var readingCount = 0
        var finishedCount = 0
        var bookmarksTotal = 0
        var highlightsTotal = 0
        scopedEntries.forEach { e ->
            val rs = readingStates[e.id]
            val p = rs?.progress ?: 0f
            if (p >= 0.98f) finishedCount++
            else if (p > 0.01f) readingCount++
            bookmarksTotal += rs?.bookmarks?.size ?: 0
            highlightsTotal += rs?.highlights?.size ?: 0
        }
        intArrayOf(readingCount, finishedCount, bookmarksTotal, highlightsTotal)
    }

    val resumeTarget = remember(scopedEntries, readingStates) {
        scopedEntries
            .mapNotNull { entry -> readingStates[entry.id]?.takeIf { it.lastReadAt > 0L }?.let { entry to it } }
            .maxByOrNull { it.second.lastReadAt }
    }

    val filteredBooks = remember(
        scopedEntries,
        readingStates,
        collectionsById,
        activeFilter,
        selectedFolderId,
        selectedAuthor,
        searchQuery,
        activeSort
    ) {
        val q = searchQuery.trim().lowercase()
        val filtered = scopedEntries.filter { entry ->
            val rs = readingStates[entry.id]
            val progress = rs?.progress ?: 0f
            val matchesStatus = when (activeFilter) {
                EbookReadFilter.ALL -> true
                EbookReadFilter.READING -> progress > 0.01f && progress < 0.98f
                EbookReadFilter.UNREAD -> progress <= 0.01f
                EbookReadFilter.FINISHED -> progress >= 0.98f
                EbookReadFilter.FAVORITES -> entry.pinned
                EbookReadFilter.ANNOTATED -> (rs?.bookmarks?.isNotEmpty() == true) || (rs?.highlights?.isNotEmpty() == true)
            }
            if (!matchesStatus) return@filter false

            val matchesFolder = when (selectedFolderId) {
                null -> true
                EBOOK_FOLDER_UNASSIGNED -> entry.collectionId.isNullOrBlank() ||
                    collectionsById[entry.collectionId]?.isEbookFolder != true
                else -> entry.collectionId == selectedFolderId
            }
            if (!matchesFolder) return@filter false

            if (!selectedAuthor.isNullOrBlank()) {
                if (!entry.subtitle.trim().equals(selectedAuthor!!.trim(), ignoreCase = true)) {
                    return@filter false
                }
            }

            if (q.isNotEmpty()) {
                val folderName = entry.collectionId?.let { collectionsById[it]?.name }.orEmpty()
                val matched = entry.title.contains(q, ignoreCase = true) ||
                    entry.subtitle.contains(q, ignoreCase = true) ||
                    folderName.contains(q, ignoreCase = true) ||
                    entry.content.contains(q, ignoreCase = true)
                if (!matched) return@filter false
            }
            true
        }

        when (activeSort) {
            EbookSortMode.RECENT_READ -> filtered.sortedWith(
                compareByDescending<JournalEntry> { readingStates[it.id]?.lastReadAt ?: 0L }
                    .thenByDescending { it.pinned }
                    .thenByDescending { it.updated }
            )
            EbookSortMode.FOLDER -> filtered.sortedWith(
                compareBy<JournalEntry> { e ->
                    val folder = e.collectionId?.let { collectionsById[it]?.takeIf { c -> c.isEbookFolder } }
                    if (folder != null) "0_${folder.name.lowercase()}" else "1_zzz"
                }.thenBy { it.title.lowercase() }
            )
            EbookSortMode.AUTHOR -> filtered.sortedWith(
                compareBy<JournalEntry> { e ->
                    val a = e.subtitle.trim().lowercase()
                    if (a.isNotEmpty()) "0_$a" else "1_zzz"
                }.thenBy { it.title.lowercase() }
            )
            EbookSortMode.NEWEST -> filtered.sortedWith(
                compareByDescending<JournalEntry> { it.pinned }
                    .thenByDescending { it.date }
                    .thenByDescending { it.updated }
            )
            EbookSortMode.TITLE -> filtered.sortedBy { it.title.lowercase() }
            EbookSortMode.PROGRESS -> filtered.sortedWith(
                compareByDescending<JournalEntry> { readingStates[it.id]?.progress ?: 0f }
                    .thenByDescending { readingStates[it.id]?.lastReadAt ?: 0L }
            )
            EbookSortMode.CHAPTERS_DESC -> filtered.sortedWith(
                compareByDescending<JournalEntry> { e ->
                    ChapterSplitter.countChaptersFast("${e.id}|${e.updated}|${e.content.length}", e.content)
                }.thenBy { it.title.lowercase() }
            )
            EbookSortMode.READING_TIME_DESC -> filtered.sortedWith(
                compareByDescending<JournalEntry> { e ->
                    MarkdownParser.estimateReadingMinutes(e.content)
                }.thenBy { it.title.lowercase() }
            )
        }
    }

    val contextIds = remember(filteredBooks) { filteredBooks.map { it.id } }
    var page by remember { mutableIntStateOf(1) }

    LaunchedEffect(activeFilter, selectedFolderId, selectedAuthor, searchQuery, activeSort, filteredBooks.size) {
        page = 1
    }

    val totalPages = ((filteredBooks.size + EBOOK_PAGE_SIZE - 1) / EBOOK_PAGE_SIZE).coerceAtLeast(1)
    val safePage = page.coerceIn(1, totalPages)
    val pageItems = remember(filteredBooks, safePage) {
        val from = (safePage - 1) * EBOOK_PAGE_SIZE
        val to = (from + EBOOK_PAGE_SIZE).coerceAtMost(filteredBooks.size)
        if (from < filteredBooks.size) filteredBooks.subList(from, to) else emptyList()
    }

    val subtitleText = buildString {
        append("${scopedEntries.size} ${if (scopedEntries.size == 1) "Buch" else "Bücher"}")
        if (ebookFolders.isNotEmpty()) {
            append(" · ${ebookFolders.size} Ordner")
        }
        append(" · ${stats[0]} aktiv · ${stats[2]} Lesezeichen")
    }

    when (overviewMode) {
        EbookOverviewMode.CATEGORIES -> {
            EbookCategoriesOverviewSubpage(
                books = scopedEntries,
                ebookFolders = ebookFolders,
                collectionsById = collectionsById,
                readingStates = readingStates,
                authorCount = distinctAuthors.size,
                libraryView = libraryView,
                openedCategoryKey = openedCategoryKey,
                onOpenCategoryKey = { openedCategoryKey = it },
                onSwitchToAuthors = { setOverviewMode(EbookOverviewMode.AUTHORS) },
                onLibraryViewChange = onLibraryViewChange,
                onCreateCategory = { showCreateFolderDialog = true },
                onEditCategory = { editingFolder = it },
                onDeleteCategory = { folder ->
                    onDeleteFolder(folder)
                    if (selectedFolderId == folder.id) selectedFolderId = null
                },
                onCreateBookInCategory = onCreateNewEbook,
                onOpenEntry = onOpenEntry,
                onTogglePin = onTogglePin,
                onOrganizeEntry = { organizeTarget = it },
                onBack = handleOverviewBack
            )
        }

        EbookOverviewMode.AUTHORS -> {
            EbookAuthorsOverviewSubpage(
                books = scopedEntries,
                collectionsById = collectionsById,
                readingStates = readingStates,
                categoryCount = ebookFolders.size,
                libraryView = libraryView,
                openedAuthorKey = openedAuthorKey,
                onOpenAuthorKey = { openedAuthorKey = it },
                onSwitchToCategories = { setOverviewMode(EbookOverviewMode.CATEGORIES) },
                onLibraryViewChange = onLibraryViewChange,
                onOpenEntry = onOpenEntry,
                onTogglePin = onTogglePin,
                onOrganizeEntry = { organizeTarget = it },
                onBack = handleOverviewBack
            )
        }

        EbookOverviewMode.LIBRARY -> {
    // Kontext-Sidebar (RightSidebarSpec wie BibleReader) für Filter, Sortierung & Ansicht
    val rightSidebarController = LocalRightSidebarController.current
    val ebookViewOptions = remember {
        DomainSectionConfig.viewOptionsFor(PageScopeKey.EBOOKS, DomainType.EBOOK)
    }
    val ebookSidebarSpec = RightSidebarSpec(
        title = "eBooks",
        subtitle = "${allEntries.size} Bücher",
        sections = listOf(
            "ÜBERSICHT" to EbookOverviewMode.entries.map { mode ->
                val modeLabel = when (mode) {
                    EbookOverviewMode.LIBRARY -> "Bücher"
                    EbookOverviewMode.CATEGORIES -> "Kategorien"
                    EbookOverviewMode.AUTHORS -> "Autoren"
                }
                val modeCount = when (mode) {
                    EbookOverviewMode.LIBRARY -> allEntries.size
                    else -> null
                }
                RightSidebarItem(
                    id = "overview_${mode.name.lowercase()}",
                    label = modeLabel,
                    icon = Icons.Outlined.FilterList,
                    badgeText = modeCount?.takeIf { it > 0 }?.toString(),
                    dotColor = if (overviewMode == mode) palette.accent else null,
                    onClick = { setOverviewMode(mode) }
                )
            },
            "LESESTATUS" to EbookReadFilter.entries.map { rf ->
                RightSidebarItem(
                    id = "read_${rf.id}",
                    label = rf.label,
                    icon = Icons.Outlined.FilterList,
                    dotColor = if (readFilterId == rf.id) palette.accent else null,
                    onClick = { readFilterId = rf.id }
                )
            },
            "SORTIERUNG" to EbookSortMode.entries.map { sm ->
                RightSidebarItem(
                    id = "sort_${sm.id}",
                    label = sm.label,
                    icon = Icons.Outlined.Sort,
                    dotColor = if (sortModeId == sm.id) palette.accent else null,
                    onClick = { sortModeId = sm.id }
                )
            },
            "ANSICHT" to ebookViewOptions.map { vo ->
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
    androidx.compose.runtime.LaunchedEffect(rightSidebarController, ebookSidebarSpec) {
        rightSidebarController?.publish(ebookSidebarSpec)
    }
    androidx.compose.runtime.DisposableEffect(rightSidebarController) {
        onDispose {
            if (rightSidebarController?.spec?.title == "eBooks") {
                rightSidebarController.publish(null)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("ebook_library_screen"),
        contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 4.dp, bottom = navBarBottom + 88.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // 1. Standalone eBook Reader Header + Unified Action Bar
        item(key = "ebook_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SanctuaryPageHeader(
                    title = "eBook Reader",
                    subtitle = subtitleText
                )
                SanctuaryUnifiedActionBar(scrollableCenter = true) {
                    // Group 1: Read Status Filter Tabs
                    SanctuaryGlassPill(containerColor = palette.surfaceFloating) {
                        SanctuaryPillTabItem(
                            label = "Alle",
                            icon = Icons.Outlined.LibraryBooks,
                            iconOnly = true,
                            count = scopedEntries.size,
                            showZeroCount = true,
                            selected = activeFilter == EbookReadFilter.ALL,
                            onClick = { readFilterId = EbookReadFilter.ALL.id }
                        )
                        SanctuaryPillTabItem(
                            label = "Am Lesen",
                            icon = Icons.Outlined.AutoStories,
                            iconOnly = true,
                            count = stats[0],
                            showZeroCount = true,
                            selected = activeFilter == EbookReadFilter.READING,
                            onClick = { readFilterId = EbookReadFilter.READING.id }
                        )
                        SanctuaryPillTabItem(
                            label = "Gelesen",
                            icon = Icons.Outlined.CheckCircleOutline,
                            iconOnly = true,
                            count = stats[1],
                            showZeroCount = true,
                            selected = activeFilter == EbookReadFilter.FINISHED,
                            onClick = { readFilterId = EbookReadFilter.FINISHED.id }
                        )
                    }

                    // Group 1b: Overview Subpages (Kategorien & Autoren)
                    SanctuaryGlassPill(containerColor = palette.surfaceFloating) {
                        SanctuaryPillTabItem(
                            label = "Kategorien",
                            icon = Icons.Outlined.Category,
                            iconOnly = true,
                            count = ebookFolders.size,
                            showZeroCount = true,
                            selected = false,
                            onClick = { setOverviewMode(EbookOverviewMode.CATEGORIES) },
                            modifier = Modifier.testTag("ebook_open_categories_overview")
                        )
                        SanctuaryPillTabItem(
                            label = "Autoren",
                            icon = Icons.Outlined.Person,
                            iconOnly = true,
                            count = distinctAuthors.size,
                            showZeroCount = true,
                            selected = false,
                            onClick = { setOverviewMode(EbookOverviewMode.AUTHORS) },
                            modifier = Modifier.testTag("ebook_open_authors_overview")
                        )
                    }

                    // Group 2: Library & Import Actions
                    SanctuaryGlassPill(containerColor = palette.surface) {
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.CreateNewFolder,
                            contentDescription = "Neuen eBook-Ordner erstellen",
                            onClick = { showCreateFolderDialog = true },
                            size = 34.dp,
                            iconSize = 17.dp,
                            standalone = false,
                            modifier = Modifier.testTag("ebook_create_folder_button")
                        )
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.UploadFile,
                            contentDescription = "Markdown eBooks importieren",
                            onClick = onImportMarkdownEbooks,
                            tint = palette.accent,
                            size = 34.dp,
                            iconSize = 17.dp,
                            standalone = false,
                            modifier = Modifier.testTag("ebook_import_md_button")
                        )
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.Add,
                            contentDescription = "Neues eBook erstellen",
                            onClick = { onCreateNewEbook(activeFolder?.id) },
                            size = 34.dp,
                            iconSize = 18.dp,
                            standalone = false,
                            modifier = Modifier.testTag("ebook_create_button")
                        )
                    }

                    // Group 3: Reading Display Settings
                    SanctuaryGlassPill(containerColor = palette.surface) {
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.TextFields,
                            contentDescription = "Leseansicht (Aa)",
                            onClick = { showDisplaySheet = true },
                            size = 34.dp,
                            iconSize = 17.dp,
                            standalone = false,
                            modifier = Modifier.testTag("ebook_aa_settings_button")
                        )
                    }
                }
            }
        }

        // 2. Frosted Folder & Topic Shelf (Ordner nach Autor, Thema, Studium, Theologie…)
        item(key = "ebook_folders_shelf") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EbookFolderPill(
                        label = "Alle",
                        count = scopedEntries.size,
                        dotColor = null,
                        icon = Icons.Outlined.LibraryBooks,
                        selected = selectedFolderId == null,
                        onClick = { selectedFolderId = null },
                        testTag = "ebook_folder_chip_all"
                    )
                    ebookFolders.forEach { folder ->
                        EbookFolderPill(
                            label = folder.name,
                            count = folderCounts[folder.id] ?: 0,
                            dotColor = parseHexColor(folder.color, palette.accent),
                            icon = ebookFolderIcon(folder.description, folder.name),
                            selected = selectedFolderId == folder.id,
                            onClick = {
                                selectedFolderId = if (selectedFolderId == folder.id) null else folder.id
                            },
                            testTag = "ebook_folder_chip_${folder.id}"
                        )
                    }
                    if (ebookFolders.isNotEmpty() && unassignedCount > 0) {
                        EbookFolderPill(
                            label = "Ohne Ordner",
                            count = unassignedCount,
                            dotColor = palette.muted,
                            icon = Icons.Outlined.FolderOff,
                            selected = selectedFolderId == EBOOK_FOLDER_UNASSIGNED,
                            onClick = {
                                selectedFolderId = if (selectedFolderId == EBOOK_FOLDER_UNASSIGNED) null else EBOOK_FOLDER_UNASSIGNED
                            },
                            testTag = "ebook_folder_chip_unassigned"
                        )
                    }
                    // Quick "+ Ordner" tonal pill
                    val addShape = RoundedCornerShape(8.dp)
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(addShape)
                            .background(palette.surfaceFloating)
                            .clickable { showCreateFolderDialog = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("ebook_folder_chip_add"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = "Neuer Ordner",
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Ordner",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.accent,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                // Compact Active Folder Management Bar (rename / delete / clear)
                if (activeFolder != null) {
                    val fColor = parseHexColor(activeFolder.color, palette.accent)
                    SanctuaryCard() {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(fColor)
                            )
                            Icon(
                                imageVector = ebookFolderIcon(activeFolder.description, activeFolder.name),
                                contentDescription = null,
                                tint = fColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeFolder.name,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = palette.text,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val descLine = buildString {
                                    if (activeFolder.description.isNotBlank()) {
                                        append(activeFolder.description)
                                        append(" · ")
                                    }
                                    val c = folderCounts[activeFolder.id] ?: 0
                                    append("$c ${if (c == 1) "Buch" else "Bücher"}")
                                }
                                Text(
                                    text = descLine,
                                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            SanctuaryGlassIconButton(
                                icon = Icons.Outlined.Edit,
                                contentDescription = "Ordner bearbeiten",
                                onClick = { editingFolder = activeFolder },
                                size = 32.dp,
                                iconSize = 15.dp,
                                modifier = Modifier.testTag("ebook_active_folder_edit")
                            )
                            SanctuaryGlassIconButton(
                                icon = Icons.Outlined.DeleteOutline,
                                contentDescription = "Ordner löschen",
                                onClick = {
                                    onDeleteFolder(activeFolder)
                                    selectedFolderId = null
                                },
                                tint = palette.danger,
                                size = 32.dp,
                                iconSize = 15.dp,
                                modifier = Modifier.testTag("ebook_active_folder_delete")
                            )
                            SanctuaryGlassIconButton(
                                icon = Icons.Outlined.Close,
                                contentDescription = "Filter aufheben",
                                onClick = { selectedFolderId = null },
                                size = 32.dp,
                                iconSize = 15.dp
                            )
                        }
                    }
                }

                // Author quick filter strip (shown automatically once at least 1 author exists)
                if (distinctAuthors.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        distinctAuthors.forEach { authorName ->
                            val isSel = selectedAuthor.equals(authorName, ignoreCase = true)
                            val pillShape = RoundedCornerShape(8.dp)
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(pillShape)
                                    .background(
                                        if (isSel) palette.navActiveBg else palette.surfaceFloating
                                    )
                                    .clickable {
                                        selectedAuthor = if (isSel) null else authorName
                                    }
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = if (isSel) palette.accent else palette.muted,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = authorName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isSel) palette.accent else palette.text,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Continue Reading Hero Card
        if (resumeTarget != null && searchQuery.isBlank() && activeFilter == EbookReadFilter.ALL && selectedFolderId == null && selectedAuthor == null) {
            item(key = "ebook_resume_card") {
                ResumeReadingCard(
                    entry = resumeTarget.first,
                    readingState = resumeTarget.second,
                    onResume = { onOpenEntry(resumeTarget.first, contextIds) }
                )
            }
        }


        // 5. Book List / Cover Grid / Bookshelf / Compact or Empty State
        if (filteredBooks.isEmpty()) {
            item(key = "ebook_empty") {
                SanctuaryCard(containerColor = palette.surface) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ebookColors.bg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LibraryBooks,
                                contentDescription = null,
                                tint = ebookColors.fg,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Text(
                            text = if (scopedEntries.isEmpty()) {
                                "Dein eBook Reader ist bereit"
                            } else if (activeFolder != null) {
                                "Noch keine Bücher in „${activeFolder.name}“"
                            } else {
                                "Keine passenden Bücher gefunden"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = palette.text
                            ),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (scopedEntries.isEmpty()) {
                                "Importiere Markdown-Dateien (.md) als eBooks mit automatischer Kapitelerkennung oder erstelle ein neues Buch."
                            } else if (activeFolder != null) {
                                "Tippe bei einem Buch auf das Ordner-Symbol, um es in „${activeFolder.name}“ einzusortieren."
                            } else {
                                "Passe Suchbegriff, Ordner oder Lesestatus-Filter an, um weitere Bücher anzuzeigen."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                            textAlign = TextAlign.Center
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onImportMarkdownEbooks,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.ctaBg,
                                    contentColor = palette.ctaText
                                ),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.UploadFile, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(".md importieren", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { onCreateNewEbook(activeFolder?.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.surfaceFloating,
                                    contentColor = palette.text
                                ),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Neu schreiben", fontWeight = FontWeight.SemiBold)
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
                searchHighlight = searchQuery,
                onOpenEntry = { e -> onOpenEntry(e, contextIds) },
                onTogglePin = onTogglePin,
                onOrganizeEntry = { organizeTarget = it }
            )
            if (totalPages > 1) {
                item(key = "ebook_pagination") {
                    PaginationBar(
                        currentPage = safePage,
                        totalPages = totalPages,
                        totalCount = filteredBooks.size,
                        onPageChange = { page = it }
                    )
                }
            }
        }
    }
        }
    }

    if (showDisplaySheet) {
        ReaderDisplaySheet(
            settings = display,
            onUpdateSettings = onUpdateDisplay,
            onDismiss = { showDisplaySheet = false }
        )
    }

    if (showCreateFolderDialog) {
        EbookFolderEditDialog(
            initial = null,
            onSave = { created ->
                onSaveFolder(created)
                selectedFolderId = created.id
            },
            onDismiss = { showCreateFolderDialog = false }
        )
    }

    editingFolder?.let { folder ->
        EbookFolderEditDialog(
            initial = folder,
            onSave = { updated -> onSaveFolder(updated) },
            onDelete = { toDelete ->
                onDeleteFolder(toDelete)
                if (selectedFolderId == toDelete.id) selectedFolderId = null
            },
            onDismiss = { editingFolder = null }
        )
    }

    organizeTarget?.let { target ->
        EbookOrganizeDialog(
            entry = target,
            ebookFolders = ebookFolders,
            existingAuthors = distinctAuthors,
            onSave = { folderId, author -> onOrganizeEbook(target, folderId, author) },
            onCreateFolder = onSaveFolder,
            onDismiss = { organizeTarget = null }
        )
    }
}

@Composable
private fun EbookFolderPill(
    label: String,
    count: Int,
    dotColor: Color?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalSanctuaryColors.current
    val shape = RoundedCornerShape(8.dp)
    val bg = if (selected) palette.navActiveBg else palette.surfaceFloating

    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) palette.accent else palette.muted,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (selected) palette.text else palette.text.copy(alpha = 0.85f),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(
                    if (selected) palette.accent.copy(alpha = if (palette.isDark) 0.22f else 0.14f)
                    else palette.surface
                )
                .padding(horizontal = 6.dp, vertical = 1.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) palette.accent else palette.muted
                )
            )
        }
    }
}
