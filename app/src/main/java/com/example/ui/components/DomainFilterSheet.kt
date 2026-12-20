package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FilterAltOff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HourglassFull
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.ui.theme.LocalDisplaySettings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CollectionItem
import com.example.data.DomainType
import com.example.data.EntryStatus
import com.example.data.JournalEntry
import com.example.data.LibraryViewMode
import com.example.data.NoteScopeType
import com.example.data.PersonItem
import com.example.domain.BibleParser
import com.example.domain.PersonMatcher
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.rememberTonalPressColor

@Composable
fun ScopedViewSwitcher(
    scopeKey: String,
    domain: DomainType?,
    selected: LibraryViewMode,
    onSelect: (LibraryViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val options = remember(scopeKey, domain) { DomainSectionConfig.viewOptionsFor(scopeKey, domain) }
    val effectiveSelected = remember(selected, options) {
        if (options.any { it.mode == selected }) selected else options.first().mode
    }
    val pillShape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
    val itemShape = RoundedCornerShape(SanctuaryControlTokens.InnerCornerRadius)

    Box(
        modifier = modifier.heightIn(min = SanctuaryControlTokens.TouchTargetSize),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .clip(pillShape)
                .background(palette.surface)
                .border(1.dp, palette.border, pillShape)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy((-14).dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { opt ->
                val active = opt.mode == effectiveSelected
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(SanctuaryControlTokens.InnerSegmentSize)
                        .clip(itemShape)
                        .background(if (active) palette.ctaBg else Color.Transparent)
                        .clickable { onSelect(opt.mode) }
                        .testTag("scoped_view_${scopeKey}_${opt.mode.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = opt.icon,
                        contentDescription = opt.label,
                        tint = if (active) palette.ctaText else palette.muted,
                        modifier = Modifier.size(SanctuaryControlTokens.CompactIconSize)
                    )
                }
            }
        }
    }
}

data class IconDropdownOption<T>(
    val value: T,
    val icon: ImageVector,
    val contentDescription: String,
    val testTag: String? = null
)

@Composable
fun <T> SanctuaryIconDropdown(
    selected: T,
    options: List<IconDropdownOption<T>>,
    onSelect: (T) -> Unit,
    triggerContentDescription: String,
    activeHighlight: Boolean = false,
    triggerTestTag: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val effective = remember(selected, options) {
        options.firstOrNull { it.value == selected } ?: options.firstOrNull()
    } ?: return
    var expanded by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val baseFill = if (expanded || activeHighlight) palette.navActiveBg else palette.surface
    val triggerFill = rememberTonalPressColor(baseFill, interaction)
    val triggerShape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(SanctuaryControlTokens.ControlHeight)
                .clip(triggerShape)
                .background(triggerFill)
                .border(
                    1.dp,
                    if (expanded || activeHighlight) palette.accent.copy(alpha = 0.35f) else palette.border,
                    triggerShape
                )
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = "$triggerContentDescription: ${effective.contentDescription}"
                ) { expanded = true }
                .padding(start = 10.dp, end = 8.dp)
                .semantics { contentDescription = "$triggerContentDescription: ${effective.contentDescription}" }
                .then(if (triggerTestTag != null) Modifier.testTag(triggerTestTag) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = effective.icon,
                contentDescription = null,
                tint = if (expanded || activeHighlight) palette.accent else palette.text,
                modifier = Modifier.size(SanctuaryControlTokens.StandaloneIconSize)
            )
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = if (expanded || activeHighlight) palette.accent else palette.muted,
                modifier = Modifier.size(15.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius),
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            containerColor = palette.surfaceFloating
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((-10).dp)
            ) {
                options.forEach { opt ->
                    val active = opt.value == effective.value
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(SanctuaryControlTokens.ControlHeight)
                            .clip(RoundedCornerShape(SanctuaryControlTokens.InnerCornerRadius))
                            .background(if (active) palette.ctaBg else Color.Transparent)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = opt.contentDescription
                            ) {
                                onSelect(opt.value)
                                expanded = false
                            }
                            .then(if (opt.testTag != null) Modifier.testTag(opt.testTag) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = opt.icon,
                            contentDescription = opt.contentDescription,
                            tint = if (active) palette.ctaText else palette.muted,
                            modifier = Modifier.size(SanctuaryControlTokens.StandaloneIconSize)
                        )
                    }
                }
            }
        }
    }
}

private fun sortOptionIcon(opt: SortOption): ImageVector = when (opt) {
    SortOption.DATE_DESC -> Icons.Outlined.ArrowDownward
    SortOption.DATE_ASC -> Icons.Outlined.ArrowUpward
    SortOption.UPDATED_DESC -> Icons.Outlined.History
    SortOption.TITLE_ASC -> Icons.Outlined.SortByAlpha
    SortOption.DURATION_ASC -> Icons.Outlined.Timer
    SortOption.DURATION_DESC -> Icons.Outlined.HourglassFull
    SortOption.STATUS_ORDER -> Icons.Outlined.FactCheck
    SortOption.BIBLE_CANON_ASC -> Icons.Outlined.MenuBook
}

@Composable
fun ScopedSortButton(
    domain: DomainType?,
    selected: SortOption,
    onSelect: (SortOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = remember(domain) {
        SortOption.forScope(domain).map { opt ->
            IconDropdownOption(
                value = opt,
                icon = sortOptionIcon(opt),
                contentDescription = opt.labelFor(domain),
                testTag = "scoped_sort_opt_${opt.id}"
            )
        }
    }
    SanctuaryIconDropdown(
        selected = selected,
        options = options,
        onSelect = onSelect,
        triggerContentDescription = "Sortieren",
        triggerTestTag = "scoped_sort_${domain?.id ?: "home"}",
        modifier = modifier
    )
}

@Composable
fun ActiveFilterChipRow(
    filterState: EntryFilterState,
    fixedDomain: DomainType?,
    collectionsById: Map<String, CollectionItem>,
    people: List<PersonItem>,
    onUpdate: (EntryFilterState) -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val chips = remember(filterState, fixedDomain, collectionsById, people) {
        buildList<Pair<String, () -> EntryFilterState>> {
            if ((fixedDomain == null || fixedDomain == DomainType.GESICHT) && filterState.domain != null) {
                add(filterState.domain.pluralLabel to { filterState.copy(domain = null) })
            }
            if (fixedDomain == null) {
                filterState.collectionId?.let { cid ->
                    val label = if (cid == EntryFilterState.UNASSIGNED_COLLECTION_ID) {
                        "Ohne Journal"
                    } else {
                        "Journal: ${collectionsById[cid]?.name ?: "Journal"}"
                    }
                    add(label to { filterState.copy(collectionId = null) })
                }
            }
            filterState.status?.let { st ->
                add(st.label to { filterState.copy(status = null) })
            }
            if (filterState.pinnedOnly) {
                add("Angeheftet" to { filterState.copy(pinnedOnly = false) })
            }
            filterState.durationBucket?.let { db ->
                add(db.shortLabel to { filterState.copy(durationBucket = null) })
            }
            filterState.noteScope?.let { ns ->
                add("Ebene: ${ns.label}" to { filterState.copy(noteScope = null) })
            }
            filterState.testament?.let { t ->
                val lbl = if (t == "at") "Altes Testament" else "Neues Testament"
                add(lbl to { filterState.copy(testament = null, bibleBook = null) })
            }
            filterState.bibleBook?.let { b ->
                add("Buch: ${BibleParser.shortNameFor(b)}" to { filterState.copy(bibleBook = null) })
            }
            filterState.hasBibleRef?.let { has ->
                val lbl = if (has) "Mit Bibelstelle" else "Ohne Bibelstelle"
                add(lbl to { filterState.copy(hasBibleRef = null) })
            }
            filterState.personId?.let { pid ->
                val name = people.firstOrNull { it.id == pid }?.name ?: "Person"
                add("Person: $name" to { filterState.copy(personId = null) })
            }
            filterState.year?.let { y ->
                add("Jahr $y" to { filterState.copy(year = null) })
            }
            filterState.month?.let { m ->
                add(formatGermanMonthLabel(m) to { filterState.copy(month = null) })
            }
        }
    }

    if (chips.isEmpty()) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onResetAll,
            shape = RoundedCornerShape(8.dp),
            color = palette.dangerBg,
            shadowElevation = 0.dp,
            modifier = Modifier.testTag("reset_all_filters_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FilterAltOff,
                    contentDescription = "Filter zurücksetzen",
                    tint = palette.danger,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Zurücksetzen",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.danger,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        chips.forEach { (label, remover) ->
            Surface(
                onClick = { onUpdate(remover()) },
                shape = RoundedCornerShape(8.dp),
                color = palette.navActiveBg,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.accent,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "$label entfernen",
                        tint = palette.accent,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterModalSheet(
    state: EntryFilterState,
    scopedEntries: List<JournalEntry>,
    collections: List<CollectionItem>,
    people: List<PersonItem>,
    fixedDomain: DomainType?,
    onApply: (EntryFilterState) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(state, fixedDomain) { mutableStateOf(state) }

    // Derive all available filter facets strictly from THIS page's entries!
    val scopedYears = remember(scopedEntries) {
        scopedEntries.mapNotNull { it.date.takeIf { d -> d.length >= 4 }?.substring(0, 4) }
            .distinct()
            .sortedDescending()
    }
    val scopedMonths = remember(scopedEntries) {
        scopedEntries.mapNotNull { extractEntryMonthKey(it) }
            .distinct()
            .sortedDescending()
            .take(18)
    }
    val scopedBibleBooks = remember(scopedEntries, draft.testament) {
        scopedEntries.mapNotNull { extractCanonicalBibleBook(it) }
            .distinct()
            .filter { book ->
                val t = draft.testament ?: return@filter true
                BibleParser.BOOK_BY_NAME[book]?.testament == t
            }
            .sortedBy { BibleParser.BOOK_ORDER[it] ?: 999 }
    }
    val scopedPeople = remember(scopedEntries, people, fixedDomain) {
        if (fixedDomain == DomainType.TRAUM || fixedDomain == DomainType.GESICHT || fixedDomain == DomainType.EINDRUCK || fixedDomain == null) {
            val matchedIds = scopedEntries.flatMap { e ->
                PersonMatcher.extractEntryPeople(e, people).map { it.id }
            }.toSet()
            people.filter { it.id in matchedIds }
        } else {
            emptyList()
        }
    }

    val openSubJournalName = remember(fixedDomain, state.collectionId, collections) {
        if (fixedDomain == DomainType.JOURNAL && !state.collectionId.isNullOrBlank()) {
            if (state.collectionId == EntryFilterState.UNASSIGNED_COLLECTION_ID) "Ohne Zuordnung"
            else collections.firstOrNull { it.id == state.collectionId }?.name
        } else null
    }
    val sheetTitle = when (fixedDomain) {
        DomainType.PREDIGT -> "Predigten filtern & sortieren"
        DomainType.TRAUM -> "Träume filtern & sortieren"
        DomainType.GESICHT -> "Gesichte & Eindrücke filtern"
        DomainType.EINDRUCK -> "Eindrücke filtern & sortieren"
        DomainType.BIBELNOTIZ -> "Bibelnotizen filtern & sortieren"
        DomainType.JOURNAL -> if (!openSubJournalName.isNullOrBlank()) {
            "„$openSubJournalName“ filtern"
        } else {
            "Journal filtern & sortieren"
        }
        DomainType.EBOOK -> "eBooks filtern & sortieren"
        null -> "Übersicht filtern & sortieren"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = palette.surface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sheetTitle,
                        style = MaterialTheme.typography.titleLarge.copy(color = palette.text)
                    )
                    Text(
                        text = "Gilt nur für diesen Bereich (${scopedEntries.size} Einträge)",
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                    )
                }
                TextButton(
                    onClick = {
                        val keptCol = if (fixedDomain == DomainType.JOURNAL) draft.collectionId else null
                        draft = EntryFilterState.defaultFor(fixedDomain).copy(collectionId = keptCol)
                    },
                    modifier = Modifier.testTag("filter_reset_button")
                ) {
                    Text("Zurücksetzen", color = palette.accent, fontWeight = FontWeight.SemiBold)
                }
            }

            // 1. Sortierung + Bereich / Typ (clean 2-column dropdown row)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SanctuaryDropdown(
                    label = "Sortierung",
                    selected = draft.sortBy,
                    options = SortOption.forScope(fixedDomain).map { opt ->
                        SanctuaryDropdownOption(opt, opt.labelFor(fixedDomain))
                    },
                    onSelect = { draft = draft.copy(sortBy = it) },
                    modifier = Modifier.weight(1f)
                )

                if (fixedDomain == null) {
                    SanctuaryDropdown(
                        label = "Bereich",
                        selected = draft.domain,
                        activeHighlight = draft.domain != null,
                        options = buildList {
                            add(SanctuaryDropdownOption(null, "Alle Bereiche", dotColor = palette.muted))
                            DomainType.entries.forEach { d ->
                                add(
                                    SanctuaryDropdownOption(
                                        value = d,
                                        label = d.pluralLabel,
                                        dotColor = palette.domainColors(d).bar
                                    )
                                )
                            }
                        },
                        onSelect = { draft = draft.copy(domain = it, status = null) },
                        modifier = Modifier.weight(1f)
                    )
                } else if (fixedDomain == DomainType.GESICHT) {
                    SanctuaryDropdown(
                        label = "Typ",
                        selected = draft.domain,
                        activeHighlight = draft.domain != null,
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
                        onSelect = { draft = draft.copy(domain = it) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 2. Domain-specific Status & Duration
            val statuses = when {
                fixedDomain != null -> EntryStatus.forDomain(fixedDomain)
                draft.domain != null -> EntryStatus.forDomain(draft.domain!!)
                else -> EntryStatus.forDomain(DomainType.PREDIGT)
            }
            if (statuses.isNotEmpty() || fixedDomain == DomainType.PREDIGT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (statuses.isNotEmpty()) {
                        val statusHeader = if (fixedDomain == DomainType.PREDIGT) "Predigtstatus" else "Status"
                        SanctuaryDropdown(
                            label = statusHeader,
                            selected = draft.status,
                            activeHighlight = draft.status != null,
                            options = buildList {
                                add(SanctuaryDropdownOption(null, "Alle", dotColor = palette.muted))
                                statuses.forEach { st ->
                                    add(
                                        SanctuaryDropdownOption(
                                            value = st,
                                            label = st.label,
                                            dotColor = palette.statusColors(st).second
                                        )
                                    )
                                }
                            },
                            onSelect = { draft = draft.copy(status = it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (fixedDomain == DomainType.PREDIGT) {
                        SanctuaryDropdown(
                            label = "Predigtdauer",
                            selected = draft.durationBucket,
                            activeHighlight = draft.durationBucket != null,
                            options = buildList {
                                add(SanctuaryDropdownOption(null, "Alle Längen"))
                                SermonDurationFilter.entries.forEach { db ->
                                    add(SanctuaryDropdownOption(db, db.label))
                                }
                            },
                            onSelect = { draft = draft.copy(durationBucket = it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3. GESICHT / EINDRUCK / JOURNAL: Bibelbezug + Monat
            if (fixedDomain == DomainType.GESICHT || fixedDomain == DomainType.EINDRUCK || fixedDomain == DomainType.JOURNAL) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Bibelbezug",
                        selected = draft.hasBibleRef,
                        activeHighlight = draft.hasBibleRef != null,
                        options = listOf(
                            SanctuaryDropdownOption(null, "Alle"),
                            SanctuaryDropdownOption(true, "Mit Bibelstelle"),
                            SanctuaryDropdownOption(
                                false,
                                if (fixedDomain == DomainType.JOURNAL) "Freie Reflexion" else "Ohne Bibelstelle"
                            )
                        ),
                        onSelect = { draft = draft.copy(hasBibleRef = it) },
                        modifier = Modifier.weight(1f)
                    )
                    if (fixedDomain == DomainType.JOURNAL && scopedMonths.isNotEmpty()) {
                        SanctuaryDropdown(
                            label = "Monat",
                            selected = draft.month,
                            activeHighlight = draft.month != null,
                            options = buildList {
                                add(SanctuaryDropdownOption(null, "Alle Monate"))
                                scopedMonths.forEach { ym ->
                                    add(SanctuaryDropdownOption(ym, formatGermanMonthLabel(ym)))
                                }
                            },
                            onSelect = { draft = draft.copy(month = it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. BIBELNOTIZ-specific filters: Testament, Notiz-Ebene, Bibelbuch
            if (fixedDomain == DomainType.BIBELNOTIZ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Testament",
                        selected = draft.testament,
                        activeHighlight = draft.testament != null,
                        options = listOf(
                            SanctuaryDropdownOption(null, "AT & NT"),
                            SanctuaryDropdownOption("at", "Altes Testament (AT)"),
                            SanctuaryDropdownOption("nt", "Neues Testament (NT)")
                        ),
                        onSelect = { draft = draft.copy(testament = it, bibleBook = null) },
                        modifier = Modifier.weight(1f)
                    )
                    SanctuaryDropdown(
                        label = "Notiz-Ebene",
                        selected = draft.noteScope,
                        activeHighlight = draft.noteScope != null,
                        options = buildList {
                            add(SanctuaryDropdownOption(null, "Alle Ebenen"))
                            NoteScopeType.entries.forEach { ns ->
                                add(SanctuaryDropdownOption(ns, ns.label))
                            }
                        },
                        onSelect = { draft = draft.copy(noteScope = it) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (scopedBibleBooks.isNotEmpty()) {
                    SanctuaryDropdown(
                        label = "Bibelbuch",
                        selected = draft.bibleBook,
                        activeHighlight = draft.bibleBook != null,
                        options = buildList {
                            add(SanctuaryDropdownOption(null, "Alle Bücher (${scopedBibleBooks.size})"))
                            scopedBibleBooks.forEach { book ->
                                add(SanctuaryDropdownOption(book, BibleParser.shortNameFor(book)))
                            }
                        },
                        onSelect = { draft = draft.copy(bibleBook = it) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 5. Person & Jahr (2-column row where present)
            if (scopedPeople.isNotEmpty() || scopedYears.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (scopedPeople.isNotEmpty()) {
                        SanctuaryDropdown(
                            label = "Beteiligte Person",
                            selected = draft.personId,
                            activeHighlight = draft.personId != null,
                            options = buildList {
                                add(SanctuaryDropdownOption(null, "Alle Personen"))
                                scopedPeople.forEach { per ->
                                    add(SanctuaryDropdownOption(per.id, per.name))
                                }
                            },
                            onSelect = { draft = draft.copy(personId = it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (scopedYears.isNotEmpty()) {
                        SanctuaryDropdown(
                            label = "Jahr",
                            selected = draft.year,
                            activeHighlight = draft.year != null,
                            options = buildList {
                                add(SanctuaryDropdownOption(null, "Alle Jahre"))
                                scopedYears.forEach { y ->
                                    add(SanctuaryDropdownOption(y, y))
                                }
                            },
                            onSelect = { draft = draft.copy(year = it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 6. Clean Switch Row: Pinned Only
            Surface(
                onClick = { draft = draft.copy(pinnedOnly = !draft.pinnedOnly) },
                shape = RoundedCornerShape(10.dp),
                color = if (draft.pinnedOnly) palette.navActiveBg else palette.surfaceFloating,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "★ Nur angeheftete Einträge",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (draft.pinnedOnly) palette.accent else palette.text,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Switch(
                        checked = draft.pinnedOnly,
                        onCheckedChange = { draft = draft.copy(pinnedOnly = it) }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    onApply(draft)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.ctaBg,
                    contentColor = palette.ctaText
                ),
                shape = RoundedCornerShape(10.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("filter_apply_button")
            ) {
                val active = draft.activeCount(fixedDomain)
                Text(
                    text = if (active > 0) "Filter anwenden ($active aktiv)" else "Sortierung & Filter anwenden",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun FilterSectionTitle(title: String) {
    val palette = LocalSanctuaryColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(
            color = palette.muted,
            fontWeight = FontWeight.SemiBold
        )
    )
}
