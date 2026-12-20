package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FirstPage
import androidx.compose.material.icons.outlined.LastPage
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BibleRef
import com.example.data.BibleSearchHit
import com.example.data.DomainType
import com.example.data.JournalEntry
import com.example.data.PersonItem
import com.example.data.SqliteBibleModule
import com.example.domain.AdvancedSearchMatcher
import com.example.domain.BibleParser
import com.example.domain.ParsedSearchQuery
import com.example.ui.components.SanctuaryCompactInput
import com.example.ui.components.SanctuaryGlassCard
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil

enum class GlobalSearchScope(val label: String, val testKey: String) {
    ALL("Alle", "all"),
    BIBLE("Bibel", "bible"),
    BIBELNOTIZ("Bibelnotizen", "bibelnotiz"),
    JOURNAL("Journal", "journal"),
    EBOOK("eBooks", "ebook"),
    PREDIGT("Predigten", "predigt"),
    TRAUM("Träume", "traum"),
    GESICHT("Gesichte", "gesicht"),
    PEOPLE("Personen", "people");

    val includesBible: Boolean
        get() = this == ALL || this == BIBLE

    val includesEntries: Boolean
        get() = this != BIBLE && this != PEOPLE

    val includesPeople: Boolean
        get() = this == ALL || this == PEOPLE

    fun matchesDomain(domain: DomainType): Boolean = when (this) {
        ALL -> true
        BIBELNOTIZ -> domain == DomainType.BIBELNOTIZ
        JOURNAL -> domain == DomainType.JOURNAL
        EBOOK -> domain == DomainType.EBOOK
        PREDIGT -> domain == DomainType.PREDIGT
        TRAUM -> domain == DomainType.TRAUM
        GESICHT -> domain == DomainType.GESICHT || domain == DomainType.EINDRUCK
        BIBLE, PEOPLE -> false
    }
}

enum class GlobalSearchTarget(val label: String, val testKey: String) {
    ALL("Alles", "all"),
    TITLE("Titel", "title"),
    CONTENT("Inhalt", "content"),
    TAGS("Tags", "tags")
}

enum class SearchPageSize(val shortLabel: String, val menuLabel: String, val pageSize: Int?) {
    TEN("10 / Seite", "10 pro Seite", 10),
    TWENTY_FIVE("25 / Seite", "25 pro Seite", 25),
    FIFTY("50 / Seite", "50 pro Seite", 50),
    HUNDRED("100 / Seite", "100 pro Seite", 100),
    ALL("Alle", "Alle Ergebnisse anzeigen", null)
}

private enum class ResultSectionKind {
    BIBLE,
    ENTRIES,
    PEOPLE
}

private sealed interface GlobalSearchResultItem {
    val kind: ResultSectionKind
    val stableKey: String

    data class BibleHitItem(val hit: BibleSearchHit) : GlobalSearchResultItem {
        override val kind = ResultSectionKind.BIBLE
        override val stableKey = "b_${hit.bookName}_${hit.chapter}_${hit.verse}"
    }

    data class EntryItem(val entry: JournalEntry) : GlobalSearchResultItem {
        override val kind = ResultSectionKind.ENTRIES
        override val stableKey = "e_${entry.id}"
    }

    data class PersonSearchItem(val person: PersonItem) : GlobalSearchResultItem {
        override val kind = ResultSectionKind.PEOPLE
        override val stableKey = "p_${person.id}"
    }
}

private data class PagedSectionGroup(
    val kind: ResultSectionKind,
    val totalCountInSection: Int,
    val items: List<GlobalSearchResultItem>
)

@Composable
fun GlobalSearchScreen(
    initialQuery: String = "",
    entries: List<JournalEntry>,
    people: List<PersonItem>,
    activeBibleModule: SqliteBibleModule?,
    searchEntriesAdvanced: suspend (String, String) -> Map<String, Int>,
    searchInBible: suspend (String, String?) -> List<BibleSearchHit>,
    onBack: () -> Unit,
    onOpenEntry: (JournalEntry) -> Unit,
    onOpenBibleVerse: (bookName: String, chapter: Int, verse: Int) -> Unit,
    onOpenPerson: (PersonItem) -> Unit
) {
    BackHandler(onBack = onBack)

    val palette = LocalSanctuaryColors.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyListState()
    val uiScope = rememberCoroutineScope()

    var query by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    var scope by rememberSaveable { mutableStateOf(GlobalSearchScope.ALL) }
    var target by rememberSaveable { mutableStateOf(GlobalSearchTarget.ALL) }
    var pageSize by rememberSaveable { mutableStateOf(SearchPageSize.TWENTY_FIVE) }
    var currentPage by rememberSaveable { mutableIntStateOf(1) }
    var showSyntaxHelp by rememberSaveable { mutableStateOf(false) }
    var showPageSizeMenu by remember { mutableStateOf(false) }

    val trimmedQuery = query.trim()
    val parsedQuery = remember(trimmedQuery) { AdvancedSearchMatcher.parse(trimmedQuery) }
    val hasSearchableQuery = trimmedQuery.length >= 2 && parsedQuery.hasPositiveTerms

    // Reset page to 1 when search parameters change
    LaunchedEffect(trimmedQuery, scope, target, pageSize) {
        currentPage = 1
    }

    // Direct Bible reference detection (e.g. "Joh 3,16" or "Ps 23")
    val directBibleRef: BibleRef? = remember(trimmedQuery, scope, activeBibleModule) {
        if (!scope.includesBible || activeBibleModule == null || trimmedQuery.length < 3) {
            null
        } else {
            BibleParser.parseSingleRef(trimmedQuery)?.takeIf { it.chapter != null }
        }
    }

    // Async SQLite3 Bible search (returns all matching verses without artificial 80-cap)
    val bibleSearchState by produceState(
        initialValue = Pair(false, emptyList<BibleSearchHit>()),
        trimmedQuery,
        scope,
        activeBibleModule?.fileName,
        hasSearchableQuery
    ) {
        if (!scope.includesBible || activeBibleModule == null || !hasSearchableQuery) {
            value = Pair(false, emptyList())
        } else {
            value = Pair(true, value.second)
            delay(170L)
            val hits = searchInBible(trimmedQuery, activeBibleModule.fileName)
            value = Pair(false, hits)
        }
    }

    // Async Room/FTS + full-blob extended search for Sanctuary entries
    val entrySearchState by produceState(
        initialValue = Pair(false, emptyMap<String, Int>()),
        trimmedQuery,
        scope,
        target,
        hasSearchableQuery
    ) {
        if (!scope.includesEntries || !hasSearchableQuery) {
            value = Pair(false, emptyMap())
        } else {
            value = Pair(true, value.second)
            delay(170L)
            val scoreMap = searchEntriesAdvanced(trimmedQuery, target.testKey)
            value = Pair(false, scoreMap)
        }
    }

    val matchedEntries = remember(entries, scope, hasSearchableQuery, entrySearchState.second) {
        if (!scope.includesEntries || !hasSearchableQuery) {
            emptyList()
        } else {
            val scoreMap = entrySearchState.second
            if (scoreMap.isEmpty()) {
                emptyList()
            } else {
                entries.asSequence()
                    .filter { scope.matchesDomain(it.domain) && it.id in scoreMap }
                    .sortedWith(
                        compareByDescending<JournalEntry> { scoreMap[it.id] ?: 0 }
                            .thenByDescending { it.updated.ifBlank { it.date } }
                    )
                    .toList()
            }
        }
    }

    val matchedPeople = remember(people, scope, hasSearchableQuery, parsedQuery) {
        if (!scope.includesPeople || !hasSearchableQuery) {
            emptyList()
        } else {
            people.asSequence()
                .mapNotNull { p ->
                    val haystack = buildString {
                        append(p.name).append(' ')
                        if (p.group.isNotBlank()) append(p.group).append(' ')
                        if (p.notes.isNotBlank()) append(p.notes).append(' ')
                        p.aliases.forEach { append(it).append(' ') }
                    }
                    if (parsedQuery.matches(haystack)) {
                        p to parsedQuery.relevanceScore(haystack)
                    } else null
                }
                .sortedWith(
                    compareByDescending<Pair<PersonItem, Int>> { it.second }
                        .thenBy { it.first.name.lowercase() }
                )
                .map { it.first }
                .toList()
        }
    }

    val bibleHits = bibleSearchState.second
    val isLoading = bibleSearchState.first || entrySearchState.first

    val allResultItems = remember(bibleHits, matchedEntries, matchedPeople, scope) {
        buildList<GlobalSearchResultItem>(bibleHits.size + matchedEntries.size + matchedPeople.size) {
            if (scope.includesBible) {
                bibleHits.forEach { add(GlobalSearchResultItem.BibleHitItem(it)) }
            }
            if (scope.includesEntries) {
                matchedEntries.forEach { add(GlobalSearchResultItem.EntryItem(it)) }
            }
            if (scope.includesPeople) {
                matchedPeople.forEach { add(GlobalSearchResultItem.PersonSearchItem(it)) }
            }
        }
    }

    val totalResultItems = allResultItems.size
    val totalHitsWithDirect = totalResultItems + (if (directBibleRef != null && bibleHits.isEmpty()) 1 else 0)
    val perPage = pageSize.pageSize
    val totalPages = remember(totalResultItems, perPage) {
        if (perPage == null || totalResultItems == 0) 1
        else ceil(totalResultItems / perPage.toDouble()).toInt().coerceAtLeast(1)
    }
    val safePage = currentPage.coerceIn(1, totalPages)
    if (safePage != currentPage) {
        currentPage = safePage
    }

    val pageRange = remember(totalResultItems, safePage, perPage) {
        if (totalResultItems == 0) 0 to 0
        else if (perPage == null) 1 to totalResultItems
        else {
            val start = (safePage - 1) * perPage
            val end = (start + perPage).coerceAtMost(totalResultItems)
            (start + 1) to end
        }
    }

    val pagedItems = remember(allResultItems, safePage, perPage) {
        if (perPage == null || allResultItems.isEmpty()) allResultItems
        else {
            val start = ((safePage - 1) * perPage).coerceAtLeast(0)
            val end = (start + perPage).coerceAtMost(allResultItems.size)
            if (start >= end) emptyList() else allResultItems.subList(start, end)
        }
    }

    val groupedPageSections = remember(pagedItems, bibleHits.size, matchedEntries.size, matchedPeople.size) {
        if (pagedItems.isEmpty()) emptyList()
        else {
            val groups = mutableListOf<PagedSectionGroup>()
            var currentKind = pagedItems.first().kind
            var bucket = mutableListOf<GlobalSearchResultItem>()
            fun flush() {
                if (bucket.isNotEmpty()) {
                    val count = when (currentKind) {
                        ResultSectionKind.BIBLE -> bibleHits.size
                        ResultSectionKind.ENTRIES -> matchedEntries.size
                        ResultSectionKind.PEOPLE -> matchedPeople.size
                    }
                    groups.add(PagedSectionGroup(currentKind, count, bucket.toList()))
                }
            }
            for (item in pagedItems) {
                if (item.kind != currentKind) {
                    flush()
                    currentKind = item.kind
                    bucket = mutableListOf()
                }
                bucket.add(item)
            }
            flush()
            groups
        }
    }

    fun jumpToPage(nextPage: Int) {
        val clamped = nextPage.coerceIn(1, totalPages)
        if (clamped != currentPage) {
            currentPage = clamped
            uiScope.launch { listState.animateScrollToItem(0) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        Spacer(Modifier.height(6.dp))

        // Compact header action bar
        SanctuaryUnifiedActionBar(
            onBack = onBack,
            backTestTag = "global_search_back_button",
            scrollableCenter = false,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SanctuaryGlassIconButton(
                        icon = Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = "Such-Syntax anzeigen",
                        active = showSyntaxHelp,
                        onClick = { showSyntaxHelp = !showSyntaxHelp },
                        modifier = Modifier.testTag("global_search_syntax_help_button")
                    )
                    if (trimmedQuery.length >= 2) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 1.8.dp,
                                color = palette.accent
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(palette.surface)
                                    .border(0.5.dp, palette.border, RoundedCornerShape(7.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "$totalHitsWithDirect Treffer",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = palette.muted,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) {
            Text(
                text = "Globale Suche",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = LoraFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        Spacer(Modifier.height(4.dp))

        // Search Input
        SanctuaryCompactInput(
            value = query,
            onValueChange = { query = it },
            placeholder = "\"Wortgruppe\", +Muss, -Ohne, Teil* oder Bibelstelle…",
            leadingIcon = Icons.Outlined.Search,
            clearable = true,
            testTag = "global_search_input"
        )

        AnimatedVisibility(visible = showSyntaxHelp) {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                ExtendedSearchSyntaxCard(onSelectExample = { query = it })
            }
        }

        Spacer(Modifier.height(4.dp))

        // Row 1: WO suchen?
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "Wo:",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.muted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                ),
                modifier = Modifier.padding(end = 2.dp)
            )
            GlobalSearchScope.entries.forEach { item ->
                val selected = scope == item
                val label = if (item == GlobalSearchScope.BIBLE && activeBibleModule != null) {
                    "Bibel · ${activeBibleModule.shortBadge}"
                } else {
                    item.label
                }
                SearchFilterPill(
                    label = label,
                    selected = selected,
                    onClick = { scope = item },
                    testTag = "global_search_scope_${item.testKey}"
                )
            }
        }

        // Row 2: WAS suchen? (for entry scopes)
        if (scope.includesEntries) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "Was:",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.muted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    ),
                    modifier = Modifier.padding(end = 2.dp)
                )
                GlobalSearchTarget.entries.forEach { item ->
                    SearchFilterPill(
                        label = item.label,
                        selected = target == item,
                        onClick = { target = item },
                        testTag = "global_search_target_${item.testKey}"
                    )
                }
            }
        }

        // Web-style Results Toolbar (Range + Per-Page Dropdown)
        if (hasSearchableQuery && (totalResultItems > 0 || !isLoading)) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.surface.copy(alpha = 0.72f))
                    .border(0.5.dp, palette.border, RoundedCornerShape(9.dp))
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (totalResultItems == 0) {
                        "0 Ergebnisse"
                    } else if (perPage == null) {
                        "Alle $totalResultItems Ergebnisse"
                    } else {
                        "Zeige ${pageRange.first}–${pageRange.second} von $totalResultItems"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.muted,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp
                    )
                )

                Box {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(palette.surfaceFloating)
                            .border(0.5.dp, palette.border, RoundedCornerShape(7.dp))
                            .clickable { showPageSizeMenu = true }
                            .padding(horizontal = 8.dp)
                            .testTag("global_search_page_size_dropdown"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = pageSize.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.text,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp
                            )
                        )
                        Icon(
                            imageVector = Icons.Outlined.ExpandMore,
                            contentDescription = "Ergebnisse pro Seite wählen",
                            tint = palette.muted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showPageSizeMenu,
                        onDismissRequest = { showPageSizeMenu = false },
                        containerColor = palette.surfaceFloating
                    ) {
                        SearchPageSize.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.menuLabel,
                                        color = if (option == pageSize) palette.accent else palette.text,
                                        fontWeight = if (option == pageSize) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                trailingIcon = if (option == pageSize) {
                                    {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    pageSize = option
                                    showPageSizeMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 2.dp, bottom = navBottom + 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (trimmedQuery.length < 2) {
                item(key = "hint") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SanctuaryGlassCard(cornerRadius = 11.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Schnell- & Vollsuche über dein gesamtes Sanctuary",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = palette.text,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                val bibleInfo = if (activeBibleModule != null) {
                                    "Aktive Bibel: ${activeBibleModule.shortBadge}"
                                } else {
                                    "Keine SQLite3-Bibel im Ordner Bibel/ aktiv"
                                }
                                Text(
                                    text = "${entries.size} Einträge · ${people.size} Personen & Symbole · $bibleInfo",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = palette.muted,
                                        fontSize = 12.sp
                                    )
                                )
                                Text(
                                    text = "Gib mindestens 2 Zeichen ein oder eine Bibelstelle wie „Joh 3,16“.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = palette.muted.copy(alpha = 0.85f),
                                        fontSize = 11.5.sp
                                    )
                                )
                            }
                        }
                        ExtendedSearchSyntaxCard(onSelectExample = { query = it })
                    }
                }
            } else if (!parsedQuery.hasPositiveTerms) {
                item(key = "need_positive_term") {
                    SanctuaryGlassCard(cornerRadius = 10.dp) {
                        Text(
                            text = "Bitte gib mindestens einen positiven Suchbegriff neben „-“ an (z. B. +Honig -Milch).",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            } else {
                // Direct Bible Reference quick-open row
                if (directBibleRef != null && activeBibleModule != null) {
                    val ch = directBibleRef.chapter ?: 1
                    val v = directBibleRef.verseStart ?: 1
                    item(key = "direct_bible_ref") {
                        SanctuaryGlassCard(
                            cornerRadius = 10.dp,
                            borderColor = palette.accent.copy(alpha = 0.45f),
                            onClick = { onOpenBibleVerse(directBibleRef.book, ch, v) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 11.dp, vertical = 9.dp)
                                    .testTag("global_search_direct_bible_ref"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Direkt im Bibelreader öffnen",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = palette.accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    Text(
                                        text = "${directBibleRef.longLabel} · ${activeBibleModule.shortBadge}",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = palette.text,
                                            fontWeight = FontWeight.Medium
                                        )
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = palette.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Missing Bible hint when user explicitly selects Bible scope
                if (scope == GlobalSearchScope.BIBLE && activeBibleModule == null) {
                    item(key = "no_bible_notice") {
                        SanctuaryGlassCard(cornerRadius = 10.dp) {
                            Text(
                                text = "Keine Bibel geladen.",
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Paginated result sections
                groupedPageSections.forEachIndexed { groupIdx, group ->
                    item(key = "page_${safePage}_grp_${groupIdx}_${group.kind.name}") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val headerTitle = when (group.kind) {
                                ResultSectionKind.BIBLE -> "Bibel (${activeBibleModule?.shortBadge ?: "SQLite"})"
                                ResultSectionKind.ENTRIES -> if (scope == GlobalSearchScope.ALL) "Einträge" else scope.label
                                ResultSectionKind.PEOPLE -> "Personen & Symbole"
                            }
                            SearchGroupHeader(
                                title = headerTitle,
                                count = group.totalCountInSection
                            )
                            SanctuaryGlassCard(cornerRadius = 10.dp) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    group.items.forEachIndexed { idx, item ->
                                        if (idx > 0) {
                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = palette.border.copy(alpha = 0.65f)
                                            )
                                        }
                                        when (item) {
                                            is GlobalSearchResultItem.BibleHitItem -> {
                                                val hit = item.hit
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .minimumInteractiveComponentSize()
                                                        .clickable {
                                                            onOpenBibleVerse(hit.bookName, hit.chapter, hit.verse)
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.Top,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = "${hit.shortBookName} ${hit.chapter},${hit.verse}",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            color = palette.accent,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = 11.sp
                                                        ),
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(5.dp))
                                                            .background(palette.accent.copy(alpha = 0.12f))
                                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                    Text(
                                                        text = hit.text,
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            color = palette.text,
                                                            fontSize = 13.sp,
                                                            lineHeight = 18.sp
                                                        ),
                                                        maxLines = 3,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                            is GlobalSearchResultItem.EntryItem -> {
                                                GlobalSearchEntryRow(
                                                    entry = item.entry,
                                                    parsedQuery = parsedQuery,
                                                    queryLower = trimmedQuery.lowercase(),
                                                    target = target,
                                                    onClick = { onOpenEntry(item.entry) }
                                                )
                                            }
                                            is GlobalSearchResultItem.PersonSearchItem -> {
                                                val person = item.person
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .minimumInteractiveComponentSize()
                                                        .clickable { onOpenPerson(person) }
                                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.PersonOutline,
                                                        contentDescription = null,
                                                        tint = palette.accent,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = person.name,
                                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                                color = palette.text,
                                                                fontWeight = FontWeight.Medium
                                                            ),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        val meta = listOfNotNull(
                                                            person.group.takeIf { it.isNotBlank() },
                                                            person.aliases.takeIf { it.isNotEmpty() }?.joinToString(", ")
                                                        ).joinToString(" · ")
                                                        if (meta.isNotBlank()) {
                                                            Text(
                                                                text = meta,
                                                                style = MaterialTheme.typography.bodySmall.copy(
                                                                    color = palette.muted,
                                                                    fontSize = 11.5.sp
                                                                ),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    Icon(
                                                        imageVector = Icons.Outlined.ChevronRight,
                                                        contentDescription = null,
                                                        tint = palette.muted,
                                                        modifier = Modifier.size(15.dp)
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

                // Pagination Bar (web-style page switcher)
                if (totalPages > 1) {
                    item(key = "pagination_controls") {
                        SearchPaginationBar(
                            currentPage = safePage,
                            totalPages = totalPages,
                            onSelectPage = ::jumpToPage
                        )
                    }
                }

                // Empty state when no hits found
                if (!isLoading && totalHitsWithDirect == 0) {
                    item(key = "empty_hits") {
                        SanctuaryGlassCard(cornerRadius = 10.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Keine Treffer für „$trimmedQuery“",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = palette.text,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtendedSearchSyntaxCard(
    onSelectExample: (String) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    SanctuaryGlassCard(cornerRadius = 11.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Erweiterte Such-Syntax",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = "• \"David König\"  exakte Wortgruppe\n" +
                    "• +Petrus +Schiff  beide Wörter erzwingen\n" +
                    "• +Honig -Milch  Wörter unterdrücken\n" +
                    "• rett*  Teilwortsuche mit Platzhalter *",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = palette.muted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "\"David König\"",
                    "+Petrus +Schiff",
                    "+Honig -Milch",
                    "+Blut* +Lamm* -Schuldopfer*"
                ).forEach { example ->
                    SearchFilterPill(
                        label = example,
                        selected = false,
                        onClick = { onSelectExample(example) },
                        testTag = "global_search_example_${example.hashCode()}"
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchPaginationBar(
    currentPage: Int,
    totalPages: Int,
    onSelectPage: (Int) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val pageNumbers = remember(currentPage, totalPages) {
        val windowStart = (currentPage - 2).coerceAtLeast(1)
        val windowEnd = (windowStart + 4).coerceAtMost(totalPages)
        val adjustedStart = (windowEnd - 4).coerceAtLeast(1)
        (adjustedStart..windowEnd).toList()
    }

    SanctuaryGlassCard(cornerRadius = 11.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    PaginationNavButton(
                        enabled = currentPage > 1,
                        onClick = { onSelectPage(1) },
                        contentDescription = "Erste Seite",
                        testTag = "global_search_page_first"
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FirstPage,
                            contentDescription = "Erste Seite",
                            tint = if (currentPage > 1) palette.text else palette.muted.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    PaginationNavButton(
                        enabled = currentPage > 1,
                        onClick = { onSelectPage(currentPage - 1) },
                        contentDescription = "Vorherige Seite",
                        testTag = "global_search_page_prev"
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronLeft,
                            contentDescription = "Vorherige Seite",
                            tint = if (currentPage > 1) palette.text else palette.muted.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    pageNumbers.forEach { num ->
                        val active = num == currentPage
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) palette.accent else palette.surfaceFloating)
                                .border(
                                    width = if (active) 1.dp else 0.5.dp,
                                    color = if (active) palette.accent else palette.border,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectPage(num) }
                                .testTag("global_search_page_$num"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$num",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (active) palette.surfaceFloating else palette.text,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp
                                )
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    PaginationNavButton(
                        enabled = currentPage < totalPages,
                        onClick = { onSelectPage(currentPage + 1) },
                        contentDescription = "Nächste Seite",
                        testTag = "global_search_page_next"
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Nächste Seite",
                            tint = if (currentPage < totalPages) palette.text else palette.muted.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    PaginationNavButton(
                        enabled = currentPage < totalPages,
                        onClick = { onSelectPage(totalPages) },
                        contentDescription = "Letzte Seite",
                        testTag = "global_search_page_last"
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LastPage,
                            contentDescription = "Letzte Seite",
                            tint = if (currentPage < totalPages) palette.text else palette.muted.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Text(
                text = "Seite $currentPage von $totalPages",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.muted,
                    fontSize = 10.5.sp
                )
            )
        }
    }
}

@Composable
private fun PaginationNavButton(
    enabled: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    testTag: String,
    content: @Composable () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.surfaceFloating)
            .border(0.5.dp, palette.border, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun SearchFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalSanctuaryColors.current
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(29.dp)
            .clip(shape)
            .background(if (selected) palette.accent.copy(alpha = 0.12f) else palette.surface)
            .border(
                width = if (selected) 1.dp else 0.5.dp,
                color = if (selected) palette.accent.copy(alpha = 0.55f) else palette.border,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (selected) palette.accent else palette.text.copy(alpha = 0.82f),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 11.5.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun SearchGroupHeader(
    title: String,
    count: Int
) {
    val palette = LocalSanctuaryColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                color = palette.muted,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                fontSize = 10.5.sp
            )
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall.copy(
                color = palette.muted,
                fontSize = 10.5.sp
            )
        )
    }
}

@Composable
private fun GlobalSearchEntryRow(
    entry: JournalEntry,
    parsedQuery: ParsedSearchQuery,
    queryLower: String,
    target: GlobalSearchTarget,
    onClick: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val domainColor = palette.domainColors(entry.domain)
    val matchingTags = remember(entry.tags, parsedQuery, queryLower) {
        entry.tags.filter { parsedQuery.matches(it) || it.lowercase().contains(queryLower) }.take(3)
    }
    val snippet = remember(entry.essence, entry.subtitle, entry.primaryText, entry.content, parsedQuery) {
        when {
            entry.content.isNotBlank() && parsedQuery.firstMatchRange(entry.content) != null ->
                AdvancedSearchMatcher.extractSnippetAround(entry.content, parsedQuery)
            entry.essence.isNotBlank() -> entry.essence
            entry.subtitle.isNotBlank() -> entry.subtitle
            entry.primaryText.isNotBlank() -> entry.primaryText
            entry.content.isNotBlank() -> AdvancedSearchMatcher.extractSnippetAround(entry.content, parsedQuery)
            else -> ""
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(domainColor.fg)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = entry.title.ifBlank { "Ohne Titel" },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = palette.text,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = entry.domain.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = domainColor.fg,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(domainColor.bg)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
            if (target == GlobalSearchTarget.TAGS && matchingTags.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tag,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = matchingTags.joinToString(" · ") { "#$it" },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = palette.accent,
                            fontSize = 11.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (snippet.isNotBlank()) {
                Text(
                    text = snippet,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = palette.muted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (entry.date.isNotBlank()) {
            Text(
                text = entry.date,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.muted.copy(alpha = 0.8f),
                    fontSize = 10.5.sp
                )
            )
        }
    }
}
