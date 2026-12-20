package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CollectionItem
import com.example.data.DomainType
import com.example.data.EntryReadingState
import com.example.data.JournalEntry
import com.example.data.LibraryViewMode
import com.example.domain.MarkdownParser
import com.example.ui.components.IconDropdownOption
import com.example.ui.components.PageScopeKey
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
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.parseHexColor
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale

internal const val EBOOK_UNASSIGNED_KEY = "__ebook_unassigned__"
internal const val EBOOK_NO_AUTHOR_KEY = "__ebook_no_author__"

internal enum class EbookOverviewMode {
    LIBRARY,
    CATEGORIES,
    AUTHORS
}

private enum class AuthorNameFormat(val id: String, val label: String, val shortLabel: String) {
    LAST_FIRST("last_first", "Nachname, Vorname", "Nachn., Vorn."),
    FIRST_LAST("first_last", "Vorname Nachname", "Vorn. Nachn."),
    ORIGINAL("original", "Original-Schreibweise", "Original")
}

private enum class AuthorSortOption(val id: String, val label: String) {
    LAST_NAME_AZ("last_az", "Nachname A–Z"),
    LAST_NAME_ZA("last_za", "Nachname Z–A"),
    FIRST_NAME_AZ("first_az", "Vorname A–Z"),
    COUNT_DESC("count_desc", "Meiste Bücher"),
    COUNT_ASC("count_asc", "Wenigste Bücher"),
    RECENT_READ("recent", "Zuletzt gelesen"),
    READING_TIME_DESC("reading_time", "Längste Lesezeit")
}

private enum class CategorySortOption(val id: String, val label: String) {
    NAME_AZ("name_az", "Name A–Z"),
    NAME_ZA("name_za", "Name Z–A"),
    COUNT_DESC("count_desc", "Meiste Bücher"),
    COUNT_ASC("count_asc", "Wenigste Bücher"),
    RECENT_READ("recent", "Zuletzt gelesen"),
    PROGRESS_DESC("progress", "Lesefortschritt"),
    READING_TIME_DESC("reading_time", "Gesamtlesezeit")
}

private enum class CategorySourceTab(val id: String, val label: String) {
    FOLDERS("folders", "Kategorien"),
    TAGS("tags", "Schlagwörter")
}

@Immutable
private data class ParsedAuthorName(
    val raw: String,
    val givenName: String,
    val surname: String
) {
    val firstLast: String
        get() = when {
            givenName.isBlank() -> surname.ifBlank { raw }
            surname.isBlank() -> givenName
            else -> "$givenName $surname"
        }

    val lastFirst: String
        get() = when {
            surname.isBlank() -> givenName.ifBlank { raw }
            givenName.isBlank() -> surname
            else -> "$surname, $givenName"
        }

    fun formatted(format: AuthorNameFormat): String = when (format) {
        AuthorNameFormat.LAST_FIRST -> lastFirst
        AuthorNameFormat.FIRST_LAST -> firstLast
        AuthorNameFormat.ORIGINAL -> raw
    }

    val initials: String
        get() {
            val a = givenName.firstOrNull { it.isLetterOrDigit() }
            val b = surname.firstOrNull { it.isLetterOrDigit() }
            return when {
                a != null && b != null -> "${a.uppercaseChar()}${b.uppercaseChar()}"
                b != null -> surname.take(2).uppercase(Locale.GERMAN)
                else -> raw.take(2).uppercase(Locale.GERMAN).ifBlank { "?" }
            }
        }
}

private val NOBILIARY_PARTICLES = setOf(
    "von", "van", "vom", "zu", "zum", "zur", "de", "del", "della", "der", "den", "da", "di", "du", "la", "le", "st."
)

private fun parseAuthorName(rawInput: String): ParsedAuthorName {
    val clean = rawInput.trim().replace(Regex("\\s+"), " ")
    if (clean.isEmpty()) return ParsedAuthorName("", "", "")

    // Already formatted as "Nachname, Vorname"
    val commaIdx = clean.indexOf(',')
    if (commaIdx > 0) {
        val last = clean.substring(0, commaIdx).trim()
        val first = clean.substring(commaIdx + 1).trim()
        return ParsedAuthorName(raw = clean, givenName = first, surname = last)
    }

    val tokens = clean.split(' ').filter { it.isNotBlank() }
    if (tokens.size == 1) {
        return ParsedAuthorName(raw = clean, givenName = "", surname = tokens[0])
    }

    // Handle particles like "Dietrich von Hildebrand" or "Thomas von Kempen"
    var surnameStart = tokens.lastIndex
    while (surnameStart > 1 && tokens[surnameStart - 1].lowercase(Locale.GERMAN) in NOBILIARY_PARTICLES) {
        surnameStart--
    }
    val surname = tokens.subList(surnameStart, tokens.size).joinToString(" ")
    val given = tokens.subList(0, surnameStart).joinToString(" ")
    return ParsedAuthorName(raw = clean, givenName = given, surname = surname)
}

private fun leadingAlphabetBucket(text: String): String {
    val first = text.trim().firstOrNull { it.isLetterOrDigit() } ?: return "#"
    val upper = when (first.uppercaseChar()) {
        'Ä' -> 'A'
        'Ö' -> 'O'
        'Ü' -> 'U'
        else -> first.uppercaseChar()
    }
    return if (upper in 'A'..'Z') upper.toString() else "#"
}

@Immutable
private data class AuthorSummaryItem(
    val key: String,
    val isUnassigned: Boolean,
    val parsed: ParsedAuthorName,
    val books: List<JournalEntry>,
    val readingCount: Int,
    val finishedCount: Int,
    val lastReadAt: Long,
    val totalMinutes: Int
)

@Immutable
private data class CategorySummaryItem(
    val key: String,
    val name: String,
    val description: String,
    val colorHex: String?,
    val folder: CollectionItem?,
    val isUnassigned: Boolean,
    val isTag: Boolean,
    val books: List<JournalEntry>,
    val readingCount: Int,
    val finishedCount: Int,
    val avgProgress: Float,
    val lastReadAt: Long,
    val totalMinutes: Int
)

private fun formatReadingMinutesCompact(minutes: Int): String {
    if (minutes <= 0) return ""
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h <= 0 -> "${m} Min."
        m == 0 -> "${h} Std."
        else -> "${h}h ${m}m"
    }
}

// =============================================================================
// 1. AUTOREN-ÜBERSICHTSSEITE
// =============================================================================

@Composable
internal fun EbookAuthorsOverviewSubpage(
    books: List<JournalEntry>,
    collectionsById: Map<String, CollectionItem>,
    readingStates: Map<String, EntryReadingState>,
    categoryCount: Int,
    libraryView: LibraryViewMode,
    openedAuthorKey: String?,
    onOpenAuthorKey: (String?) -> Unit,
    onSwitchToCategories: () -> Unit,
    onLibraryViewChange: (LibraryViewMode) -> Unit,
    onOpenEntry: (JournalEntry, List<String>) -> Unit,
    onTogglePin: (JournalEntry) -> Unit,
    onOrganizeEntry: (JournalEntry) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val ebookColors = palette.domainColors(DomainType.EBOOK)
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val collator = remember {
        Collator.getInstance(Locale.GERMAN).apply { strength = Collator.PRIMARY }
    }

    var nameFormatId by rememberSaveable { mutableStateOf(AuthorNameFormat.LAST_FIRST.id) }
    var sortOptionId by rememberSaveable { mutableStateOf(AuthorSortOption.LAST_NAME_AZ.id) }
    var query by rememberSaveable { mutableStateOf("") }
    var detailQuery by rememberSaveable { mutableStateOf("") }

    val nameFormat = AuthorNameFormat.entries.firstOrNull { it.id == nameFormatId } ?: AuthorNameFormat.LAST_FIRST
    val sortOption = AuthorSortOption.entries.firstOrNull { it.id == sortOptionId } ?: AuthorSortOption.LAST_NAME_AZ

    val allAuthors = remember(books, readingStates) {
        val grouped = LinkedHashMap<String, MutableList<JournalEntry>>()
        val canonicalRaw = HashMap<String, String>()
        val noAuthorBooks = mutableListOf<JournalEntry>()

        books.forEach { entry ->
            val raw = entry.subtitle.trim()
            if (raw.isEmpty()) {
                noAuthorBooks.add(entry)
            } else {
                val parsed = parseAuthorName(raw)
                // Group cleanly even if one book says "Spurgeon, Charles" and another "Charles Spurgeon"
                val normKey = "${parsed.surname.lowercase(Locale.GERMAN)}|${parsed.givenName.lowercase(Locale.GERMAN)}"
                grouped.getOrPut(normKey) { mutableListOf() }.add(entry)
                canonicalRaw.putIfAbsent(normKey, raw)
            }
        }

        val items = grouped.map { (key, list) ->
            val raw = canonicalRaw[key].orEmpty()
            val parsed = parseAuthorName(raw)
            var reading = 0
            var finished = 0
            var lastRead = 0L
            var mins = 0
            list.forEach { e ->
                val rs = readingStates[e.id]
                val p = rs?.progress ?: 0f
                if (p >= 0.98f) finished++ else if (p > 0.01f) reading++
                if ((rs?.lastReadAt ?: 0L) > lastRead) lastRead = rs?.lastReadAt ?: 0L
                mins += MarkdownParser.estimateReadingMinutes(e.content)
            }
            AuthorSummaryItem(
                key = key,
                isUnassigned = false,
                parsed = parsed,
                books = list,
                readingCount = reading,
                finishedCount = finished,
                lastReadAt = lastRead,
                totalMinutes = mins
            )
        }.toMutableList()

        if (noAuthorBooks.isNotEmpty()) {
            var reading = 0
            var finished = 0
            var lastRead = 0L
            var mins = 0
            noAuthorBooks.forEach { e ->
                val rs = readingStates[e.id]
                val p = rs?.progress ?: 0f
                if (p >= 0.98f) finished++ else if (p > 0.01f) reading++
                if ((rs?.lastReadAt ?: 0L) > lastRead) lastRead = rs?.lastReadAt ?: 0L
                mins += MarkdownParser.estimateReadingMinutes(e.content)
            }
            items.add(
                AuthorSummaryItem(
                    key = EBOOK_NO_AUTHOR_KEY,
                    isUnassigned = true,
                    parsed = ParsedAuthorName("Ohne Autor", "", "Ohne Autor"),
                    books = noAuthorBooks,
                    readingCount = reading,
                    finishedCount = finished,
                    lastReadAt = lastRead,
                    totalMinutes = mins
                )
            )
        }
        items
    }

    val namedAuthorCount = remember(allAuthors) { allAuthors.count { !it.isUnassigned } }

    // Opened Author Detail View
    val openedAuthor = remember(allAuthors, openedAuthorKey) {
        openedAuthorKey?.let { key -> allAuthors.firstOrNull { it.key == key } }
    }

    if (openedAuthor != null) {
        val filteredDetailBooks = remember(openedAuthor.books, detailQuery, readingStates) {
            val q = detailQuery.trim().lowercase()
            val base = if (q.isEmpty()) openedAuthor.books else {
                openedAuthor.books.filter { e ->
                    e.title.contains(q, ignoreCase = true) ||
                        e.content.contains(q, ignoreCase = true)
                }
            }
            base.sortedWith(
                compareByDescending<JournalEntry> { readingStates[it.id]?.lastReadAt ?: 0L }
                    .thenBy { it.title.lowercase(Locale.GERMAN) }
            )
        }
        val contextIds = remember(filteredDetailBooks) { filteredDetailBooks.map { it.id } }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bg)
                .testTag("ebook_author_detail_screen"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = navBarBottom + 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "author_detail_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SanctuaryPageHeader(
                        title = if (openedAuthor.isUnassigned) "Ohne Autor" else openedAuthor.parsed.formatted(nameFormat),
                        subtitle = buildString {
                            append("${openedAuthor.books.size} ${if (openedAuthor.books.size == 1) "Buch" else "Bücher"}")
                            if (openedAuthor.readingCount > 0) append(" · ${openedAuthor.readingCount} am Lesen")
                            if (openedAuthor.finishedCount > 0) append(" · ${openedAuthor.finishedCount} gelesen")
                            val dur = formatReadingMinutesCompact(openedAuthor.totalMinutes)
                            if (dur.isNotEmpty()) append(" · ~$dur")
                        }
                    )
                    SanctuaryUnifiedActionBar(
                        onBack = onBack,
                        backTestTag = "ebook_author_detail_back",
                        scrollableCenter = true
                    ) {
                        ScopedViewSwitcher(
                            scopeKey = PageScopeKey.EBOOKS,
                            domain = DomainType.EBOOK,
                            selected = libraryView,
                            onSelect = onLibraryViewChange
                        )
                    }
                    if (openedAuthor.books.size > 3) {
                        SearchAndFilterBar(
                            query = detailQuery,
                            onQueryChange = { detailQuery = it },
                            placeholder = "Bücher dieses Autors durchsuchen…",
                            activeFilterCount = 0,
                            onOpenFilters = {},
                            showFilterButton = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            libraryItems(
                entries = filteredDetailBooks,
                viewMode = libraryView,
                collectionsById = collectionsById,
                readingStates = readingStates,
                searchHighlight = detailQuery,
                onOpenEntry = { e -> onOpenEntry(e, contextIds) },
                onTogglePin = onTogglePin,
                onOrganizeEntry = onOrganizeEntry
            )
        }
        return
    }

    // Filter + Sort Authors List
    val sortedAuthors = remember(allAuthors, query, sortOption, nameFormat) {
        val q = query.trim().lowercase(Locale.GERMAN)
        val filtered = if (q.isEmpty()) allAuthors else {
            allAuthors.filter { item ->
                item.parsed.raw.contains(q, ignoreCase = true) ||
                    item.parsed.lastFirst.contains(q, ignoreCase = true) ||
                    item.parsed.firstLast.contains(q, ignoreCase = true)
            }
        }
        val named = filtered.filterNot { it.isUnassigned }
        val unassigned = filtered.filter { it.isUnassigned }

        val sortedNamed = when (sortOption) {
            AuthorSortOption.LAST_NAME_AZ -> named.sortedWith(
                Comparator { a, b ->
                    val cmp = collator.compare(a.parsed.surname, b.parsed.surname)
                    if (cmp != 0) cmp else collator.compare(a.parsed.givenName, b.parsed.givenName)
                }
            )
            AuthorSortOption.LAST_NAME_ZA -> named.sortedWith(
                Comparator { a, b ->
                    val cmp = collator.compare(b.parsed.surname, a.parsed.surname)
                    if (cmp != 0) cmp else collator.compare(b.parsed.givenName, a.parsed.givenName)
                }
            )
            AuthorSortOption.FIRST_NAME_AZ -> named.sortedWith(
                Comparator { a, b ->
                    collator.compare(a.parsed.firstLast, b.parsed.firstLast)
                }
            )
            AuthorSortOption.COUNT_DESC -> named.sortedWith(
                compareByDescending<AuthorSummaryItem> { it.books.size }
                    .thenComparator { a, b -> collator.compare(a.parsed.surname, b.parsed.surname) }
            )
            AuthorSortOption.COUNT_ASC -> named.sortedWith(
                compareBy<AuthorSummaryItem> { it.books.size }
                    .thenComparator { a, b -> collator.compare(a.parsed.surname, b.parsed.surname) }
            )
            AuthorSortOption.RECENT_READ -> named.sortedWith(
                compareByDescending<AuthorSummaryItem> { it.lastReadAt }
                    .thenByDescending { it.books.size }
                    .thenComparator { a, b -> collator.compare(a.parsed.surname, b.parsed.surname) }
            )
            AuthorSortOption.READING_TIME_DESC -> named.sortedWith(
                compareByDescending<AuthorSummaryItem> { it.totalMinutes }
                    .thenByDescending { it.books.size }
            )
        }
        sortedNamed + unassigned
    }

    val isAlphaGrouped = sortOption == AuthorSortOption.LAST_NAME_AZ ||
        sortOption == AuthorSortOption.LAST_NAME_ZA ||
        sortOption == AuthorSortOption.FIRST_NAME_AZ

    // Build flat display rows with optional alphabetical section headers & index map
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val (alphaBuckets, letterToItemIndex) = remember(sortedAuthors, isAlphaGrouped, sortOption) {
        if (!isAlphaGrouped) {
            emptyList<String>() to emptyMap<String, Int>()
        } else {
            val buckets = mutableListOf<String>()
            val indexMap = LinkedHashMap<String, Int>()
            // Offset 0 = header item inside LazyColumn; we build section-grouped flat items below
            var flatIdx = 0
            sortedAuthors.forEach { item ->
                val letter = if (item.isUnassigned) {
                    "Ohne Autor"
                } else {
                    val keyText = if (sortOption == AuthorSortOption.FIRST_NAME_AZ) {
                        item.parsed.firstLast
                    } else {
                        item.parsed.surname
                    }
                    leadingAlphabetBucket(keyText)
                }
                if (!indexMap.containsKey(letter)) {
                    if (!item.isUnassigned) buckets.add(letter)
                    indexMap[letter] = flatIdx
                    flatIdx++ // section header
                }
                flatIdx++ // author row
            }
            buckets to indexMap
        }
    }

    val formatOptions = remember {
        AuthorNameFormat.entries.map { fmt ->
            val ic = when (fmt) {
                AuthorNameFormat.LAST_FIRST -> Icons.Outlined.Badge
                AuthorNameFormat.FIRST_LAST -> Icons.Outlined.Person
                AuthorNameFormat.ORIGINAL -> Icons.Outlined.SortByAlpha
            }
            IconDropdownOption(fmt, ic, fmt.label, "ebook_author_format_${fmt.id}")
        }
    }
    val sortOptions = remember {
        AuthorSortOption.entries.map { opt ->
            val ic = when (opt) {
                AuthorSortOption.LAST_NAME_AZ -> Icons.Outlined.SortByAlpha
                AuthorSortOption.LAST_NAME_ZA -> Icons.Outlined.SwapVert
                AuthorSortOption.FIRST_NAME_AZ -> Icons.Outlined.Person
                AuthorSortOption.COUNT_DESC -> Icons.Outlined.ArrowDownward
                AuthorSortOption.COUNT_ASC -> Icons.Outlined.ArrowUpward
                AuthorSortOption.RECENT_READ -> Icons.Outlined.History
                AuthorSortOption.READING_TIME_DESC -> Icons.Outlined.Schedule
            }
            IconDropdownOption(opt, ic, opt.label, "ebook_author_sort_${opt.id}")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .testTag("ebook_authors_overview_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SanctuaryPageHeader(
                title = "Autoren",
                subtitle = "$namedAuthorCount ${if (namedAuthorCount == 1) "Autor" else "Autoren"} · ${books.size} ${if (books.size == 1) "Buch" else "Bücher"} · ${nameFormat.shortLabel}"
            )

            SanctuaryUnifiedActionBar(
                onBack = onBack,
                backTestTag = "ebook_authors_back",
                scrollableCenter = true
            ) {
                // Switch seamlessly between Kategorien & Autoren
                SanctuaryGlassPill(containerColor = palette.surfaceFloating) {
                    SanctuaryPillTabItem(
                        label = "Kategorien",
                        icon = Icons.Outlined.Category,
                        iconOnly = true,
                        count = categoryCount,
                        showZeroCount = true,
                        selected = false,
                        onClick = onSwitchToCategories,
                        modifier = Modifier.testTag("ebook_overview_switch_categories")
                    )
                    SanctuaryPillTabItem(
                        label = "Autoren",
                        icon = Icons.Outlined.Person,
                        iconOnly = true,
                        count = namedAuthorCount,
                        showZeroCount = true,
                        selected = true,
                        onClick = {},
                        modifier = Modifier.testTag("ebook_overview_switch_authors")
                    )
                }

                // Name Format Dropdown (Nachname, Vorname | Vorname Nachname | Original)
                SanctuaryIconDropdown(
                    selected = nameFormat,
                    options = formatOptions,
                    onSelect = { nameFormatId = it.id },
                    triggerContentDescription = "Namensformat wählen",
                    activeHighlight = nameFormat == AuthorNameFormat.LAST_FIRST,
                    triggerTestTag = "ebook_authors_format_dropdown"
                )

                // Sort Dropdown (Nachname A-Z, Z-A, Vorname A-Z, Anzahl, Zuletzt gelesen, Lesezeit)
                SanctuaryIconDropdown(
                    selected = sortOption,
                    options = sortOptions,
                    onSelect = { sortOptionId = it.id },
                    triggerContentDescription = "Autoren sortieren",
                    activeHighlight = sortOption != AuthorSortOption.LAST_NAME_AZ,
                    triggerTestTag = "ebook_authors_sort_dropdown"
                )
            }

            SearchAndFilterBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Autor suchen…",
                activeFilterCount = 0,
                onOpenFilters = {},
                showFilterButton = false,
                modifier = Modifier.fillMaxWidth()
            )

            // Quick A–Z Jump Index Bar when sorted alphabetically
            if (isAlphaGrouped && alphaBuckets.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    alphaBuckets.forEach { letter ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.surfaceFloating)
                                .border(0.6.dp, palette.border, RoundedCornerShape(8.dp))
                                .clickable {
                                    letterToItemIndex[letter]?.let { idx ->
                                        scope.launch { listState.animateScrollToItem(idx) }
                                    }
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                .testTag("ebook_author_az_$letter"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent,
                                    fontSize = 11.5.sp
                                )
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = palette.border, thickness = 0.5.dp)

        if (sortedAuthors.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                SanctuaryGlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Person,
                            contentDescription = null,
                            tint = ebookColors.fg,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = if (query.isBlank()) "Noch keine Autoren hinterlegt" else "Kein Autor zu „$query“ gefunden",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = palette.text
                            )
                        )
                        Text(
                            text = "Trage beim Bearbeiten oder Organisieren eines eBooks einen Autor ein, um hier nach A–Z, Nachname oder Anzahl zu stöbern.",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = navBarBottom + 28.dp)
            ) {
                if (isAlphaGrouped) {
                    var lastLetter: String? = null
                    var stripeIdx = 0
                    sortedAuthors.forEach { author ->
                        val letter = if (author.isUnassigned) {
                            "Ohne Autor"
                        } else {
                            val keyText = if (sortOption == AuthorSortOption.FIRST_NAME_AZ) {
                                author.parsed.firstLast
                            } else {
                                author.parsed.surname
                            }
                            leadingAlphabetBucket(keyText)
                        }
                        if (letter != lastLetter) {
                            lastLetter = letter
                            val groupCount = sortedAuthors.count { cand ->
                                val candLetter = if (cand.isUnassigned) "Ohne Autor" else {
                                    val kt = if (sortOption == AuthorSortOption.FIRST_NAME_AZ) cand.parsed.firstLast else cand.parsed.surname
                                    leadingAlphabetBucket(kt)
                                }
                                candLetter == letter
                            }
                            item(key = "author_letter_$letter") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(palette.surface)
                                        .padding(horizontal = 16.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = letter,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = LoraFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.accent,
                                            letterSpacing = 0.6.sp
                                        )
                                    )
                                    Text(
                                        text = "$groupCount",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = palette.muted,
                                            fontSize = 10.5.sp
                                        )
                                    )
                                }
                                HorizontalDivider(color = palette.border.copy(alpha = 0.5f), thickness = 0.5.dp)
                            }
                        }
                        val currentStripe = stripeIdx++
                        item(key = "author_row_${author.key}") {
                            AuthorOverviewZebraRow(
                                author = author,
                                formattedName = if (author.isUnassigned) "Ohne Autor" else author.parsed.formatted(nameFormat),
                                zebraBg = palette.zebraRowBackground(currentStripe, insideCard = false),
                                onClick = { onOpenAuthorKey(author.key) }
                            )
                            HorizontalDivider(color = palette.border.copy(alpha = 0.45f), thickness = 0.5.dp)
                        }
                    }
                } else {
                    itemsIndexed(
                        items = sortedAuthors,
                        key = { _, a -> "author_flat_${a.key}" }
                    ) { idx, author ->
                        AuthorOverviewZebraRow(
                            author = author,
                            formattedName = if (author.isUnassigned) "Ohne Autor" else author.parsed.formatted(nameFormat),
                            zebraBg = palette.zebraRowBackground(idx, insideCard = false),
                            onClick = { onOpenAuthorKey(author.key) }
                        )
                        HorizontalDivider(color = palette.border.copy(alpha = 0.45f), thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthorOverviewZebraRow(
    author: AuthorSummaryItem,
    formattedName: String,
    zebraBg: Color,
    onClick: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val ebookColors = palette.domainColors(DomainType.EBOOK)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(zebraBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("ebook_author_row_${author.key}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        // Monogram / Icon Avatar
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (author.isUnassigned) palette.surfaceFloating else ebookColors.bg)
                .border(
                    width = 0.7.dp,
                    color = if (author.isUnassigned) palette.border else ebookColors.fg.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(10.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (author.isUnassigned) {
                Icon(
                    imageVector = Icons.Outlined.PersonOff,
                    contentDescription = null,
                    tint = palette.muted,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Text(
                    text = author.parsed.initials,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = ebookColors.fg,
                        fontSize = 13.sp
                    )
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = formattedName,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = LoraFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = if (author.isUnassigned) palette.muted else palette.text,
                    fontSize = 15.5.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = buildString {
                append("${author.books.size} ${if (author.books.size == 1) "Buch" else "Bücher"}")
                if (author.readingCount > 0) append(" · ${author.readingCount} aktiv")
                if (author.finishedCount > 0) append(" · ${author.finishedCount} gelesen")
                val dur = formatReadingMinutesCompact(author.totalMinutes)
                if (dur.isNotEmpty()) append(" · ~$dur")
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.muted,
                    fontSize = 11.5.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Count Badge Pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(palette.verseBg)
                .border(0.6.dp, palette.accent.copy(alpha = 0.22f), RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = author.books.size.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.verseText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.muted,
            modifier = Modifier.size(18.dp)
        )
    }
}

// =============================================================================
// 2. KATEGORIEN-ÜBERSICHTSSEITE
// =============================================================================

@Composable
internal fun EbookCategoriesOverviewSubpage(
    books: List<JournalEntry>,
    ebookFolders: List<CollectionItem>,
    collectionsById: Map<String, CollectionItem>,
    readingStates: Map<String, EntryReadingState>,
    authorCount: Int,
    libraryView: LibraryViewMode,
    openedCategoryKey: String?,
    onOpenCategoryKey: (String?) -> Unit,
    onSwitchToAuthors: () -> Unit,
    onLibraryViewChange: (LibraryViewMode) -> Unit,
    onCreateCategory: () -> Unit,
    onEditCategory: (CollectionItem) -> Unit,
    onDeleteCategory: (CollectionItem) -> Unit,
    onCreateBookInCategory: (String?) -> Unit,
    onOpenEntry: (JournalEntry, List<String>) -> Unit,
    onTogglePin: (JournalEntry) -> Unit,
    onOrganizeEntry: (JournalEntry) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val ebookColors = palette.domainColors(DomainType.EBOOK)
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val collator = remember {
        Collator.getInstance(Locale.GERMAN).apply { strength = Collator.PRIMARY }
    }

    var sortOptionId by rememberSaveable { mutableStateOf(CategorySortOption.NAME_AZ.id) }
    var sourceTabId by rememberSaveable { mutableStateOf(CategorySourceTab.FOLDERS.id) }
    var query by rememberSaveable { mutableStateOf("") }
    var detailQuery by rememberSaveable { mutableStateOf("") }

    val sortOption = CategorySortOption.entries.firstOrNull { it.id == sortOptionId } ?: CategorySortOption.NAME_AZ

    val folderSummaries = remember(books, ebookFolders, collectionsById, readingStates) {
        val byFolder = HashMap<String, MutableList<JournalEntry>>()
        val unassigned = mutableListOf<JournalEntry>()

        books.forEach { entry ->
            val cid = entry.collectionId
            if (!cid.isNullOrBlank() && collectionsById[cid]?.isEbookFolder == true) {
                byFolder.getOrPut(cid) { mutableListOf() }.add(entry)
            } else {
                unassigned.add(entry)
            }
        }

        fun buildSummary(
            key: String,
            name: String,
            description: String,
            colorHex: String?,
            folder: CollectionItem?,
            isUnassigned: Boolean,
            list: List<JournalEntry>
        ): CategorySummaryItem {
            var reading = 0
            var finished = 0
            var progressSum = 0f
            var lastRead = 0L
            var mins = 0
            list.forEach { e ->
                val rs = readingStates[e.id]
                val p = (rs?.progress ?: 0f).coerceIn(0f, 1f)
                progressSum += p
                if (p >= 0.98f) finished++ else if (p > 0.01f) reading++
                if ((rs?.lastReadAt ?: 0L) > lastRead) lastRead = rs?.lastReadAt ?: 0L
                mins += MarkdownParser.estimateReadingMinutes(e.content)
            }
            val avgP = if (list.isEmpty()) 0f else progressSum / list.size.toFloat()
            return CategorySummaryItem(
                key = key,
                name = name,
                description = description,
                colorHex = colorHex,
                folder = folder,
                isUnassigned = isUnassigned,
                isTag = false,
                books = list,
                readingCount = reading,
                finishedCount = finished,
                avgProgress = avgP,
                lastReadAt = lastRead,
                totalMinutes = mins
            )
        }

        val items = ebookFolders.map { folder ->
            buildSummary(
                key = folder.id,
                name = folder.name,
                description = folder.description,
                colorHex = folder.color,
                folder = folder,
                isUnassigned = false,
                list = byFolder[folder.id].orEmpty()
            )
        }.toMutableList()

        if (unassigned.isNotEmpty()) {
            items.add(
                buildSummary(
                    key = EBOOK_UNASSIGNED_KEY,
                    name = "Ohne Kategorie",
                    description = "Noch keinem eBook-Ordner zugeordnet",
                    colorHex = null,
                    folder = null,
                    isUnassigned = true,
                    list = unassigned
                )
            )
        }
        items
    }

    val tagSummaries = remember(books, readingStates) {
        val byTag = LinkedHashMap<String, MutableList<JournalEntry>>()
        val canonicalTag = HashMap<String, String>()
        books.forEach { entry ->
            entry.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase(Locale.GERMAN) }.forEach { tag ->
                val k = "tag:${tag.lowercase(Locale.GERMAN)}"
                byTag.getOrPut(k) { mutableListOf() }.add(entry)
                canonicalTag.putIfAbsent(k, tag)
            }
        }
        byTag.map { (k, list) ->
            var reading = 0
            var finished = 0
            var progressSum = 0f
            var lastRead = 0L
            var mins = 0
            list.forEach { e ->
                val rs = readingStates[e.id]
                val p = (rs?.progress ?: 0f).coerceIn(0f, 1f)
                progressSum += p
                if (p >= 0.98f) finished++ else if (p > 0.01f) reading++
                if ((rs?.lastReadAt ?: 0L) > lastRead) lastRead = rs?.lastReadAt ?: 0L
                mins += MarkdownParser.estimateReadingMinutes(e.content)
            }
            CategorySummaryItem(
                key = k,
                name = canonicalTag[k].orEmpty(),
                description = "",
                colorHex = null,
                folder = null,
                isUnassigned = false,
                isTag = true,
                books = list,
                readingCount = reading,
                finishedCount = finished,
                avgProgress = if (list.isEmpty()) 0f else progressSum / list.size.toFloat(),
                lastReadAt = lastRead,
                totalMinutes = mins
            )
        }
    }

    val hasTags = tagSummaries.isNotEmpty()
    val activeSource = if (hasTags && sourceTabId == CategorySourceTab.TAGS.id) {
        CategorySourceTab.TAGS
    } else {
        CategorySourceTab.FOLDERS
    }

    val allCombined = remember(folderSummaries, tagSummaries) { folderSummaries + tagSummaries }
    val openedCategory = remember(allCombined, openedCategoryKey) {
        openedCategoryKey?.let { key -> allCombined.firstOrNull { it.key == key } }
    }

    // Opened Category Detail View
    if (openedCategory != null) {
        val filteredDetailBooks = remember(openedCategory.books, detailQuery, readingStates) {
            val q = detailQuery.trim().lowercase(Locale.GERMAN)
            val base = if (q.isEmpty()) openedCategory.books else {
                openedCategory.books.filter { e ->
                    e.title.contains(q, ignoreCase = true) ||
                        e.subtitle.contains(q, ignoreCase = true) ||
                        e.content.contains(q, ignoreCase = true)
                }
            }
            base.sortedWith(
                compareByDescending<JournalEntry> { readingStates[it.id]?.lastReadAt ?: 0L }
                    .thenBy { it.title.lowercase(Locale.GERMAN) }
            )
        }
        val contextIds = remember(filteredDetailBooks) { filteredDetailBooks.map { it.id } }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bg)
                .testTag("ebook_category_detail_screen"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = navBarBottom + 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "category_detail_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SanctuaryPageHeader(
                        title = openedCategory.name,
                        subtitle = buildString {
                            if (openedCategory.description.isNotBlank() && !openedCategory.isUnassigned) {
                                append(openedCategory.description)
                                append(" · ")
                            }
                            append("${openedCategory.books.size} ${if (openedCategory.books.size == 1) "Buch" else "Bücher"}")
                            if (openedCategory.readingCount > 0) append(" · ${openedCategory.readingCount} aktiv")
                            if (openedCategory.finishedCount > 0) append(" · ${openedCategory.finishedCount} gelesen")
                            val dur = formatReadingMinutesCompact(openedCategory.totalMinutes)
                            if (dur.isNotEmpty()) append(" · ~$dur")
                        }
                    )
                    SanctuaryUnifiedActionBar(
                        onBack = onBack,
                        backTestTag = "ebook_category_detail_back",
                        scrollableCenter = true
                    ) {
                        if (openedCategory.folder != null) {
                            SanctuaryGlassPill(containerColor = palette.surface) {
                                SanctuaryGlassIconButton(
                                    icon = Icons.Outlined.Add,
                                    contentDescription = "Neues eBook in dieser Kategorie",
                                    standalone = false,
                                    size = 34.dp,
                                    iconSize = 17.dp,
                                    onClick = { onCreateBookInCategory(openedCategory.folder.id) }
                                )
                                SanctuaryGlassIconButton(
                                    icon = Icons.Outlined.Edit,
                                    contentDescription = "Kategorie bearbeiten",
                                    standalone = false,
                                    size = 34.dp,
                                    iconSize = 16.dp,
                                    onClick = { onEditCategory(openedCategory.folder) }
                                )
                                SanctuaryGlassIconButton(
                                    icon = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Kategorie löschen",
                                    standalone = false,
                                    tint = palette.danger,
                                    size = 34.dp,
                                    iconSize = 16.dp,
                                    onClick = {
                                        onDeleteCategory(openedCategory.folder)
                                        onOpenCategoryKey(null)
                                    }
                                )
                            }
                        }
                        ScopedViewSwitcher(
                            scopeKey = PageScopeKey.EBOOKS,
                            domain = DomainType.EBOOK,
                            selected = libraryView,
                            onSelect = onLibraryViewChange
                        )
                    }
                    if (openedCategory.books.size > 3) {
                        SearchAndFilterBar(
                            query = detailQuery,
                            onQueryChange = { detailQuery = it },
                            placeholder = "In „${openedCategory.name}“ suchen…",
                            activeFilterCount = 0,
                            onOpenFilters = {},
                            showFilterButton = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (filteredDetailBooks.isEmpty()) {
                item(key = "category_detail_empty") {
                    SanctuaryGlassCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Noch keine Bücher in „${openedCategory.name}“",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = palette.text
                                )
                            )
                            Text(
                                text = "Ordne bestehende eBooks über das Ordner-Symbol zu oder erstelle oben ein neues Buch.",
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                            )
                        }
                    }
                }
            } else {
                libraryItems(
                    entries = filteredDetailBooks,
                    viewMode = libraryView,
                    collectionsById = collectionsById,
                    readingStates = readingStates,
                    searchHighlight = detailQuery,
                    onOpenEntry = { e -> onOpenEntry(e, contextIds) },
                    onTogglePin = onTogglePin,
                    onOrganizeEntry = onOrganizeEntry
                )
            }
        }
        return
    }

    val activeSourceList = if (activeSource == CategorySourceTab.TAGS) tagSummaries else folderSummaries

    val sortedCategories = remember(activeSourceList, query, sortOption) {
        val q = query.trim().lowercase(Locale.GERMAN)
        val filtered = if (q.isEmpty()) activeSourceList else {
            activeSourceList.filter { item ->
                item.name.contains(q, ignoreCase = true) ||
                    item.description.contains(q, ignoreCase = true)
            }
        }
        val primary = filtered.filterNot { it.isUnassigned }
        val unassigned = filtered.filter { it.isUnassigned }

        val sortedPrimary = when (sortOption) {
            CategorySortOption.NAME_AZ -> primary.sortedWith(
                Comparator { a, b -> collator.compare(a.name, b.name) }
            )
            CategorySortOption.NAME_ZA -> primary.sortedWith(
                Comparator { a, b -> collator.compare(b.name, a.name) }
            )
            CategorySortOption.COUNT_DESC -> primary.sortedWith(
                compareByDescending<CategorySummaryItem> { it.books.size }
                    .thenComparator { a, b -> collator.compare(a.name, b.name) }
            )
            CategorySortOption.COUNT_ASC -> primary.sortedWith(
                compareBy<CategorySummaryItem> { it.books.size }
                    .thenComparator { a, b -> collator.compare(a.name, b.name) }
            )
            CategorySortOption.RECENT_READ -> primary.sortedWith(
                compareByDescending<CategorySummaryItem> { it.lastReadAt }
                    .thenByDescending { it.books.size }
                    .thenComparator { a, b -> collator.compare(a.name, b.name) }
            )
            CategorySortOption.PROGRESS_DESC -> primary.sortedWith(
                compareByDescending<CategorySummaryItem> { it.avgProgress }
                    .thenByDescending { it.books.size }
            )
            CategorySortOption.READING_TIME_DESC -> primary.sortedWith(
                compareByDescending<CategorySummaryItem> { it.totalMinutes }
                    .thenByDescending { it.books.size }
            )
        }
        sortedPrimary + unassigned
    }

    val sortOptions = remember {
        CategorySortOption.entries.map { opt ->
            val ic = when (opt) {
                CategorySortOption.NAME_AZ -> Icons.Outlined.SortByAlpha
                CategorySortOption.NAME_ZA -> Icons.Outlined.SwapVert
                CategorySortOption.COUNT_DESC -> Icons.Outlined.ArrowDownward
                CategorySortOption.COUNT_ASC -> Icons.Outlined.ArrowUpward
                CategorySortOption.RECENT_READ -> Icons.Outlined.History
                CategorySortOption.PROGRESS_DESC -> Icons.Outlined.DonutLarge
                CategorySortOption.READING_TIME_DESC -> Icons.Outlined.Schedule
            }
            IconDropdownOption(opt, ic, opt.label, "ebook_cat_sort_${opt.id}")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .testTag("ebook_categories_overview_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SanctuaryPageHeader(
                title = "Kategorien",
                subtitle = "${ebookFolders.size} ${if (ebookFolders.size == 1) "Kategorie" else "Kategorien"} · ${books.size} ${if (books.size == 1) "Buch" else "Bücher"} · ${sortOption.label}"
            )

            SanctuaryUnifiedActionBar(
                onBack = onBack,
                backTestTag = "ebook_categories_back",
                scrollableCenter = true,
                trailing = {
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.CreateNewFolder,
                        contentDescription = "Neue Kategorie erstellen",
                        onClick = onCreateCategory,
                        modifier = Modifier.testTag("ebook_categories_add_button")
                    )
                }
            ) {
                // Switch seamlessly between Kategorien & Autoren
                SanctuaryGlassPill(containerColor = palette.surfaceFloating) {
                    SanctuaryPillTabItem(
                        label = "Kategorien",
                        icon = Icons.Outlined.Category,
                        iconOnly = true,
                        count = ebookFolders.size,
                        showZeroCount = true,
                        selected = true,
                        onClick = {},
                        modifier = Modifier.testTag("ebook_overview_switch_categories")
                    )
                    SanctuaryPillTabItem(
                        label = "Autoren",
                        icon = Icons.Outlined.Person,
                        iconOnly = true,
                        count = authorCount,
                        showZeroCount = true,
                        selected = false,
                        onClick = onSwitchToAuthors,
                        modifier = Modifier.testTag("ebook_overview_switch_authors")
                    )
                }

                // Optional Folders / Tags toggle if tags exist on eBooks
                if (hasTags) {
                    SanctuaryGlassPill(containerColor = palette.surface) {
                        SanctuaryPillTabItem(
                            label = "Ordner",
                            icon = Icons.Outlined.Folder,
                            iconOnly = true,
                            count = ebookFolders.size,
                            showZeroCount = true,
                            selected = activeSource == CategorySourceTab.FOLDERS,
                            onClick = { sourceTabId = CategorySourceTab.FOLDERS.id }
                        )
                        SanctuaryPillTabItem(
                            label = "Schlagwörter",
                            icon = Icons.Outlined.Label,
                            iconOnly = true,
                            count = tagSummaries.size,
                            showZeroCount = false,
                            selected = activeSource == CategorySourceTab.TAGS,
                            onClick = { sourceTabId = CategorySourceTab.TAGS.id }
                        )
                    }
                }

                // Sort Dropdown (Name A-Z, Z-A, Meiste/Wenigste Bücher, Zuletzt gelesen, Fortschritt, Lesezeit)
                SanctuaryIconDropdown(
                    selected = sortOption,
                    options = sortOptions,
                    onSelect = { sortOptionId = it.id },
                    triggerContentDescription = "Kategorien sortieren",
                    activeHighlight = sortOption != CategorySortOption.NAME_AZ,
                    triggerTestTag = "ebook_categories_sort_dropdown"
                )
            }

            SearchAndFilterBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Kategorie suchen…",
                activeFilterCount = 0,
                onOpenFilters = {},
                showFilterButton = false,
                modifier = Modifier.fillMaxWidth()
            )
        }

        HorizontalDivider(color = palette.border, thickness = 0.5.dp)

        if (sortedCategories.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                SanctuaryGlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Category,
                            contentDescription = null,
                            tint = ebookColors.fg,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = if (query.isBlank()) "Noch keine Kategorien angelegt" else "Keine Kategorie zu „$query“ gefunden",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = palette.text
                            )
                        )
                        Text(
                            text = "Erstelle oben rechts neue Kategorien (z. B. Theologie, Biografie, Gebet), um deine eBooks übersichtlich zu sortieren.",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = navBarBottom + 28.dp)
            ) {
                itemsIndexed(
                    items = sortedCategories,
                    key = { _, item -> "cat_row_${item.key}" }
                ) { idx, category ->
                    CategoryOverviewZebraRow(
                        category = category,
                        zebraBg = palette.zebraRowBackground(idx, insideCard = false),
                        onClick = { onOpenCategoryKey(category.key) },
                        onEdit = category.folder?.let { f -> { onEditCategory(f) } }
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.45f), thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
private fun CategoryOverviewZebraRow(
    category: CategorySummaryItem,
    zebraBg: Color,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?
) {
    val palette = LocalSanctuaryColors.current
    val accentColor = when {
        category.isUnassigned -> palette.muted
        category.colorHex != null -> parseHexColor(category.colorHex, palette.accent)
        else -> palette.accent
    }
    val icon = when {
        category.isUnassigned -> Icons.Outlined.FolderOff
        category.isTag -> Icons.Outlined.Label
        else -> ebookFolderIcon(category.description, category.name)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(zebraBg)
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
            .testTag("ebook_category_row_${category.key}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        // Color-coded Category Icon Tile
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (category.isUnassigned) palette.surfaceFloating
                    else accentColor.copy(alpha = if (palette.isDark) 0.22f else 0.13f)
                )
                .border(
                    width = 0.7.dp,
                    color = if (category.isUnassigned) palette.border else accentColor.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(10.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(19.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!category.isUnassigned && !category.isTag) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = if (category.isUnassigned) palette.muted else palette.text,
                        fontSize = 15.5.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (category.description.isNotBlank() && !category.isUnassigned) {
                Text(
                    text = category.description,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.muted,
                        fontSize = 11.5.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val meta = buildString {
                append("${category.books.size} ${if (category.books.size == 1) "Buch" else "Bücher"}")
                if (category.readingCount > 0) append(" · ${category.readingCount} aktiv")
                if (category.finishedCount > 0) append(" · ${category.finishedCount} gelesen")
                val pct = (category.avgProgress * 100f).toInt()
                if (pct > 0 && category.books.isNotEmpty()) append(" · $pct%")
                val dur = formatReadingMinutesCompact(category.totalMinutes)
                if (dur.isNotEmpty()) append(" · ~$dur")
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.muted,
                    fontSize = 11.5.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Count Badge Pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(palette.verseBg)
                .border(0.6.dp, palette.accent.copy(alpha = 0.22f), RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = category.books.size.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.verseText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            )
        }

        if (onEdit != null) {
            SanctuaryGlassIconButton(
                icon = Icons.Outlined.Edit,
                contentDescription = "${category.name} bearbeiten",
                standalone = false,
                size = 30.dp,
                iconSize = 15.dp,
                tint = palette.muted,
                onClick = onEdit
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.muted,
            modifier = Modifier.size(18.dp)
        )
    }
}
