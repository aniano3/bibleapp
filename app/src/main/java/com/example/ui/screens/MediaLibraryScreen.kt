package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AttachmentMediaKind
import com.example.data.AttachmentStorageManager
import com.example.data.DomainType
import com.example.data.EntryAttachment
import com.example.data.JournalEntry
import com.example.ui.components.AttachmentCardItem
import com.example.ui.components.AttachmentGridTile
import com.example.ui.components.AttachmentViewerHost
import com.example.ui.components.SanctuaryCompactInput
import com.example.ui.components.SanctuaryDropdown
import com.example.ui.components.SanctuaryDropdownOption
import com.example.ui.components.SanctuaryGlassCard
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.rememberAttachmentStorage
import com.example.ui.components.rememberAttachmentViewerState
import com.example.ui.theme.LocalSanctuaryColors

enum class MediaLibraryKindFilter(
    val id: String,
    val label: String,
    val icon: ImageVector
) {
    ALL("all", "Alle", Icons.Outlined.Apps),
    IMAGE("image", "Bilder", Icons.Outlined.Image),
    VIDEO("video", "Videos", Icons.Outlined.VideoFile),
    AUDIO("audio", "Audio", Icons.Outlined.AudioFile),
    PDF("pdf", "PDF", Icons.Outlined.PictureAsPdf),
    OTHER("other", "Dokumente", Icons.Outlined.Description)
}

enum class MediaLibrarySort(val label: String) {
    NEWEST("Neueste"),
    OLDEST("Älteste"),
    NAME_ASC("Name A–Z"),
    SIZE_DESC("Größte zuerst"),
    SIZE_ASC("Kleinste zuerst")
}

@Composable
fun MediaLibraryScreen(
    attachments: List<EntryAttachment>,
    entries: List<JournalEntry>,
    listState: LazyListState = rememberLazyListState(),
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onExportAttachment: (EntryAttachment) -> Unit,
    onRenameAttachment: (EntryAttachment, String) -> Unit,
    onDeleteAttachment: (EntryAttachment) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val storage = rememberAttachmentStorage()
    val viewerState = rememberAttachmentViewerState()

    var kindFilterId by rememberSaveable { mutableStateOf(MediaLibraryKindFilter.ALL.id) }
    var domainFilterId by rememberSaveable { mutableStateOf("all") }
    var sortName by rememberSaveable { mutableStateOf(MediaLibrarySort.NEWEST.name) }
    var query by rememberSaveable { mutableStateOf("") }
    var isGridView by rememberSaveable { mutableStateOf(false) }

    val kindFilter = remember(kindFilterId) {
        MediaLibraryKindFilter.entries.firstOrNull { it.id == kindFilterId } ?: MediaLibraryKindFilter.ALL
    }
    val sortOption = remember(sortName) {
        MediaLibrarySort.entries.firstOrNull { it.name == sortName } ?: MediaLibrarySort.NEWEST
    }

    val entriesById = remember(entries) { entries.associateBy { it.id } }

    val countsByKind = remember(attachments) {
        mapOf(
            MediaLibraryKindFilter.ALL to attachments.size,
            MediaLibraryKindFilter.IMAGE to attachments.count { it.mediaKind == AttachmentMediaKind.IMAGE },
            MediaLibraryKindFilter.VIDEO to attachments.count { it.mediaKind == AttachmentMediaKind.VIDEO },
            MediaLibraryKindFilter.AUDIO to attachments.count { it.mediaKind == AttachmentMediaKind.AUDIO },
            MediaLibraryKindFilter.PDF to attachments.count { it.mediaKind == AttachmentMediaKind.PDF },
            MediaLibraryKindFilter.OTHER to attachments.count {
                it.mediaKind == AttachmentMediaKind.DOCUMENT || it.mediaKind == AttachmentMediaKind.OTHER
            }
        )
    }

    val filtered = remember(attachments, entriesById, kindFilter, domainFilterId, sortOption, query) {
        val q = query.trim().lowercase()
        val base = attachments.filter { att ->
            val matchesKind = when (kindFilter) {
                MediaLibraryKindFilter.ALL -> true
                MediaLibraryKindFilter.IMAGE -> att.mediaKind == AttachmentMediaKind.IMAGE
                MediaLibraryKindFilter.VIDEO -> att.mediaKind == AttachmentMediaKind.VIDEO
                MediaLibraryKindFilter.AUDIO -> att.mediaKind == AttachmentMediaKind.AUDIO
                MediaLibraryKindFilter.PDF -> att.mediaKind == AttachmentMediaKind.PDF
                MediaLibraryKindFilter.OTHER ->
                    att.mediaKind == AttachmentMediaKind.DOCUMENT || att.mediaKind == AttachmentMediaKind.OTHER
            }
            if (!matchesKind) return@filter false

            val parentEntry = entriesById[att.entryId]
            if (domainFilterId != "all") {
                val targetDomain = DomainType.fromId(domainFilterId)
                if (parentEntry?.domain != targetDomain) return@filter false
            }

            if (q.isNotEmpty()) {
                val entryTitle = parentEntry?.title.orEmpty()
                val matchesQ = att.fileName.contains(q, ignoreCase = true) ||
                    att.mimeType.contains(q, ignoreCase = true) ||
                    entryTitle.contains(q, ignoreCase = true)
                if (!matchesQ) return@filter false
            }
            true
        }
        when (sortOption) {
            MediaLibrarySort.NEWEST -> base.sortedByDescending { it.createdAt }
            MediaLibrarySort.OLDEST -> base.sortedBy { it.createdAt }
            MediaLibrarySort.NAME_ASC -> base.sortedBy { it.fileName.lowercase() }
            MediaLibrarySort.SIZE_DESC -> base.sortedByDescending { it.sizeBytes }
            MediaLibrarySort.SIZE_ASC -> base.sortedBy { it.sizeBytes }
        }
    }

    val totalBytes = remember(filtered) { filtered.sumOf { it.sizeBytes } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("media_library_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
    // Kontext-Sidebar (RightSidebarSpec wie BibleReader) für Dateityp, Sortierung & Ansicht
    val rightSidebarController = com.example.ui.components.LocalRightSidebarController.current
    val mediaSidebarSpec = com.example.ui.components.RightSidebarSpec(
        title = "Medien",
        subtitle = "${filtered.size} Dateien",
        sections = listOf(
            "DATEITYP" to MediaLibraryKindFilter.entries.map { filterTab ->
                val count = countsByKind[filterTab] ?: 0
                com.example.ui.components.RightSidebarItem(
                    id = "media_kind_${filterTab.id}",
                    label = filterTab.label,
                    icon = filterTab.icon,
                    badgeText = if (count > 0) count.toString() else null,
                    dotColor = if (kindFilter == filterTab) palette.accent else null,
                    onClick = { kindFilterId = filterTab.id }
                )
            },
            "BEREICH" to buildList {
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "media_dom_all",
                        label = "Alle Bereiche",
                        icon = Icons.AutoMirrored.Outlined.ViewList,
                        dotColor = if (domainFilterId == "all") palette.accent else null,
                        onClick = { domainFilterId = "all" }
                    )
                )
                DomainType.entries.forEach { d ->
                    add(
                        com.example.ui.components.RightSidebarItem(
                            id = "media_dom_${d.id}",
                            label = d.pluralLabel,
                            icon = Icons.AutoMirrored.Outlined.ViewList,
                            dotColor = if (domainFilterId == d.id) palette.domainColors(d).bar else null,
                            onClick = { domainFilterId = d.id }
                        )
                    )
                }
            },
            "SORTIERUNG" to MediaLibrarySort.entries.map { sortOpt ->
                com.example.ui.components.RightSidebarItem(
                    id = "media_sort_${sortOpt.name.lowercase()}",
                    label = sortOpt.label,
                    icon = Icons.AutoMirrored.Outlined.ViewList,
                    dotColor = if (sortName == sortOpt.name) palette.accent else null,
                    onClick = { sortName = sortOpt.name }
                )
            },
            "ANSICHT" to listOf(
                com.example.ui.components.RightSidebarItem(
                    id = "media_view_list",
                    label = "Liste",
                    icon = Icons.AutoMirrored.Outlined.ViewList,
                    dotColor = if (!isGridView) palette.accent else null,
                    onClick = { isGridView = false }
                ),
                com.example.ui.components.RightSidebarItem(
                    id = "media_view_grid",
                    label = "Raster",
                    icon = Icons.Outlined.GridView,
                    dotColor = if (isGridView) palette.accent else null,
                    onClick = { isGridView = true }
                )
            )
        )
    )
    androidx.compose.runtime.LaunchedEffect(rightSidebarController, mediaSidebarSpec) {
        rightSidebarController?.publish(mediaSidebarSpec)
    }
    androidx.compose.runtime.DisposableEffect(rightSidebarController) {
        onDispose {
            if (rightSidebarController?.spec?.title == "Medien") {
                rightSidebarController.publish(null)
            }
        }
    }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 4.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item(key = "media_header") {
                SanctuaryPageHeader(
                    title = "Medien",
                    subtitle = "${filtered.size} Dateien · ${AttachmentStorageManager.formatFileSize(totalBytes)}",
                    testTag = "media_page_header"
                )
            }

            if (filtered.isEmpty()) {
                item(key = "media_empty") {
                    SanctuaryGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 11.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PermMedia,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = if (attachments.isEmpty()) "Keine Anhänge" else "Keine Treffer",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            } else if (isGridView) {
                val rows = filtered.chunked(2)
                items(rows, key = { pair -> "grid_${pair.first().id}" }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { att ->
                            val parent = entriesById[att.entryId]
                            AttachmentGridTile(
                                attachment = att,
                                storage = storage,
                                viewerState = viewerState,
                                entryTitle = parent?.title?.ifBlank { "Ohne Titel" },
                                entryDomain = parent?.domain,
                                showSourceBadge = true,
                                onOpenEntry = parent?.let { { onOpenEntry(it.id) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            } else {
                itemsIndexed(filtered, key = { _, it -> it.id }) { idx, att ->
                    val parent = entriesById[att.entryId]
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.zebraRowBackground(idx))
                    ) {
                        AttachmentCardItem(
                            attachment = att,
                            storage = storage,
                            viewerState = viewerState,
                            onExportAttachment = onExportAttachment,
                            entryTitle = parent?.title?.ifBlank { "Ohne Titel" },
                            entryDomain = parent?.domain,
                            showSourceBadge = true,
                            onOpenEntry = parent?.let { { onOpenEntry(it.id) } }
                        )
                    }
                }
            }
        }
    }

    AttachmentViewerHost(
        state = viewerState,
        storage = storage,
        onExportAttachment = onExportAttachment,
        onRenameAttachment = onRenameAttachment,
        onDeleteAttachment = onDeleteAttachment,
        entryInfoFor = { att ->
            entriesById[att.entryId]?.let { parent ->
                parent.title.ifBlank { "Ohne Titel" } to parent.domain
            }
        },
        onOpenEntry = onOpenEntry
    )
}
