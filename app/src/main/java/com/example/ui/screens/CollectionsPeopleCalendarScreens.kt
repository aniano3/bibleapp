package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CollectionItem
import com.example.data.JournalEntry
import com.example.data.PersonItem
import com.example.domain.PersonMatcher
import com.example.ui.components.EntryRowCard
import com.example.ui.components.PersonEditDialog
import com.example.ui.components.SanctuaryCard
import com.example.ui.components.SanctuaryCompactInput
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalSanctuaryColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PeopleAndSymbolsScreen(
    people: List<PersonItem>,
    entries: List<JournalEntry>,
    onBack: (() -> Unit)? = null,
    onOpenPerson: (String) -> Unit,
    onSavePerson: (PersonItem) -> Unit,
    onDeletePerson: (PersonItem) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var q by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var editingPerson by remember { mutableStateOf<PersonItem?>(null) }

    val uniqueGroups = remember(people) {
        people.mapNotNull { it.group.trim().takeIf { g -> g.isNotBlank() } }.distinct().sorted()
    }

    // Rechte Kontext-Sidebar (RightSidebarSpec)
    val pplSidebarController = com.example.ui.components.LocalRightSidebarController.current
    val pplSidebarSpec = com.example.ui.components.RightSidebarSpec(
        title = "Personen",
        subtitle = "${people.size} Personen",
        sections = listOf(
            "GRUPPEN" to buildList {
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "ppl_group_all",
                        label = "Alle",
                        icon = Icons.Outlined.Person,
                        badgeText = if (people.isNotEmpty()) people.size.toString() else null,
                        dotColor = if (selectedGroup == null) palette.accent else null,
                        onClick = { selectedGroup = null }
                    )
                )
                uniqueGroups.forEach { grp ->
                    val grpCount = people.count { it.group.trim() == grp }
                    add(
                        com.example.ui.components.RightSidebarItem(
                            id = "ppl_group_${grp.hashCode()}",
                            label = grp,
                            icon = Icons.Outlined.Person,
                            badgeText = grpCount.toString(),
                            dotColor = if (selectedGroup == grp) palette.accent else null,
                            onClick = { selectedGroup = grp }
                        )
                    )
                }
            }
        )
    )
    androidx.compose.runtime.LaunchedEffect(pplSidebarController, pplSidebarSpec) {
        pplSidebarController?.publish(pplSidebarSpec)
    }
    androidx.compose.runtime.DisposableEffect(pplSidebarController) {
        onDispose {
            if (pplSidebarController?.spec?.title == "Personen") {
                pplSidebarController.publish(null)
            }
        }
    }

    val personCounts by produceState<Map<String, Int>>(initialValue = emptyMap(), entries, people) {
        value = withContext(Dispatchers.Default) {
            val map = mutableMapOf<String, Int>()
            entries.filter { PersonMatcher.allowsPeople(it.domain) }.forEach { e ->
                PersonMatcher.extractEntryPeople(e, people).forEach { p ->
                    map[p.id] = (map[p.id] ?: 0) + 1
                }
            }
            map
        }
    }

    val filteredPeople = remember(people, q, selectedGroup) {
        people.filter {
            val matchGroup = selectedGroup == null || it.group.trim() == selectedGroup
            val matchQ = q.isBlank() || it.name.contains(q, true) || it.group.contains(q, true) || it.aliases.any { a -> a.contains(q, true) }
            matchGroup && matchQ
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item(key = "ps_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SanctuaryPageHeader(
                    title = "Personen",
                    subtitle = "Automatische Erkennung in Träumen & Gesichten"
                )
                SanctuaryUnifiedActionBar(
                    onBack = onBack,
                    backTestTag = "people_back_button",
                    scrollableCenter = true
                ) {
                    // Group 1: People Counter
                    SanctuaryGlassPill(containerColor = palette.surfaceFloating) {
                        SanctuaryPillTabItem(
                            label = "Personen",
                            count = people.size,
                            selected = true,
                            onClick = {}
                        )
                    }

                    // Group 2: Create Person Action
                    SanctuaryGlassPill(containerColor = palette.surface) {
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.Add,
                            contentDescription = "Neue Person",
                            onClick = { showCreate = true },
                            tint = palette.accent,
                            size = 34.dp,
                            iconSize = 18.dp,
                            standalone = false,
                            modifier = Modifier.testTag("new_person_button")
                        )
                    }
                }
            }
        }

        item(key = "ps_search") {
            SanctuaryCompactInput(
                value = q,
                onValueChange = { q = it },
                leadingIcon = Icons.Outlined.Search,
                placeholder = "Person suchen …",
                clearable = true
            )
        }

        if (filteredPeople.isEmpty()) {
            item(key = "ps_empty") {
                SanctuaryCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (people.isEmpty()) "Keine Personen" else "Keine Treffer",
                            style = MaterialTheme.typography.titleMedium.copy(color = palette.text)
                        )
                    }
                }
            }
        } else {
            itemsIndexed(filteredPeople, key = { _, it -> it.id }) { idx, person ->
                val count = personCounts[person.id] ?: 0
                SanctuaryCard(
                    onClick = { onOpenPerson(person.id) },
                    containerColor = palette.zebraRowBackground(idx),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.personBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Person, null, tint = palette.personText, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(person.name, style = MaterialTheme.typography.titleSmall.copy(color = palette.text))
                                StatusPill("$count", palette.personBg, palette.personText)
                            }
                            if (person.group.isNotBlank()) {
                                Text(person.group, style = MaterialTheme.typography.bodySmall.copy(color = palette.muted))
                            }
                            if (person.aliases.isNotEmpty()) {
                                Text(
                                    "Aliase: ${person.aliases.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                                )
                            }
                        }
                        IconButton(onClick = { editingPerson = person }) {
                            Icon(Icons.Outlined.Edit, "Bearbeiten", tint = palette.muted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeletePerson(person) }) {
                            Icon(Icons.Outlined.DeleteOutline, "Löschen", tint = palette.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        PersonEditDialog(initial = null, onSave = onSavePerson, onDismiss = { showCreate = false })
    }
    editingPerson?.let { p ->
        PersonEditDialog(initial = p, onSave = onSavePerson, onDismiss = { editingPerson = null })
    }
}

@Composable
fun PersonDetailScreen(
    person: PersonItem,
    allPeople: List<PersonItem>,
    entries: List<JournalEntry>,
    collectionsById: Map<String, CollectionItem>,
    onBack: () -> Unit,
    onOpenEntry: (JournalEntry, List<String>) -> Unit,
    onTogglePin: (JournalEntry) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val related by produceState<List<JournalEntry>>(initialValue = emptyList(), entries, person, allPeople) {
        value = withContext(Dispatchers.Default) {
            entries.filter { e ->
                PersonMatcher.allowsPeople(e.domain) &&
                    PersonMatcher.extractEntryPeople(e, allPeople).any { it.id == person.id }
            }
        }
    }
    val contextIds = remember(related) { related.map { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item(key = "pd_top") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SanctuaryPageHeader(
                    title = person.name,
                    subtitle = "${related.size} Erwähnungen in Träumen & Gesichten"
                )
                SanctuaryUnifiedActionBar(onBack = onBack) {
                    SanctuaryGlassPill {
                        SanctuaryPillTabItem(
                            label = person.group.ifBlank { "Person" },
                            count = related.size,
                            selected = true,
                            onClick = {}
                        )
                    }
                }
            }
        }

        if (person.notes.isNotBlank() || person.aliases.isNotEmpty() || person.group.isNotBlank()) {
            item(key = "pd_info") {
                SanctuaryCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (person.group.isNotBlank()) {
                            Text("Gruppe: ${person.group}", style = MaterialTheme.typography.labelLarge.copy(color = palette.personText))
                        }
                        if (person.aliases.isNotEmpty()) {
                            Text("Aliase: ${person.aliases.joinToString(", ")}", style = MaterialTheme.typography.bodySmall.copy(color = palette.muted))
                        }
                        if (person.notes.isNotBlank()) {
                            Text(person.notes, style = MaterialTheme.typography.bodyMedium.copy(color = palette.text))
                        }
                    }
                }
            }
        }

        itemsIndexed(related, key = { _, e -> e.id }) { idx, entry ->
            EntryRowCard(
                entry = entry,
                collection = entry.collectionId?.let { collectionsById[it] },
                zebraAlternate = idx % 2 == 1,
                searchHighlight = person.name,
                onClick = { onOpenEntry(entry, contextIds) },
                onTogglePin = { onTogglePin(entry) }
            )
        }
    }
}
