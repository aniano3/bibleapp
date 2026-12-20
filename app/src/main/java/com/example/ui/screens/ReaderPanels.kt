package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BibleRef
import com.example.domain.BibleParser
import com.example.domain.OutlineHeading
import com.example.ui.components.SanctuaryGlassCard
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.SanctuaryColorPalette
import com.example.ui.theme.rememberTonalPressColor

@Immutable
internal data class OutlineTreeNode(
    val index: Int,
    val heading: OutlineHeading,
    val depth: Int,
    val numberLabel: String,
    val parentIndex: Int?,
    val descendantCount: Int
) {
    val hasChildren: Boolean get() = descendantCount > 0
}

internal fun buildOutlineTree(outline: List<OutlineHeading>): List<OutlineTreeNode> {
    if (outline.isEmpty()) return emptyList()
    val minLevel = outline.minOfOrNull { it.level.coerceIn(1, 6) } ?: 1
    val counters = IntArray(6)
    val parentIndices = IntArray(outline.size) { -1 }
    val descendantCounts = IntArray(outline.size)
    val numbers = Array(outline.size) { "" }
    val depths = IntArray(outline.size)

    val stack = ArrayDeque<Pair<Int, Int>>()
    for (i in outline.indices) {
        val level = outline[i].level.coerceIn(1, 6)
        val depth = (level - minLevel).coerceIn(0, 5)
        depths[i] = depth

        counters[depth]++
        for (d in (depth + 1) until 6) counters[d] = 0
        numbers[i] = (0..depth).joinToString(".") { d -> counters[d].coerceAtLeast(1).toString() }

        while (stack.isNotEmpty() && stack.last().second >= level) {
            stack.removeLast()
        }
        val parentIdx = stack.lastOrNull()?.first ?: -1
        parentIndices[i] = parentIdx
        stack.addLast(i to level)
    }

    for (i in outline.lastIndex downTo 0) {
        val p = parentIndices[i]
        if (p >= 0) {
            descendantCounts[p] += 1 + descendantCounts[i]
        }
    }

    return outline.indices.map { i ->
        OutlineTreeNode(
            index = i,
            heading = outline[i],
            depth = depths[i],
            numberLabel = numbers[i],
            parentIndex = parentIndices[i].takeIf { it >= 0 },
            descendantCount = descendantCounts[i]
        )
    }
}

internal fun filterVisibleOutlineNodes(
    nodes: List<OutlineTreeNode>,
    collapsedIndices: Map<Int, Boolean>
): List<OutlineTreeNode> {
    if (nodes.isEmpty()) return emptyList()
    if (collapsedIndices.isEmpty()) return nodes
    val hidden = BooleanArray(nodes.size)
    val visible = ArrayList<OutlineTreeNode>(nodes.size)
    for (node in nodes) {
        val p = node.parentIndex
        val isHidden = p != null && (hidden[p] || collapsedIndices[p] == true)
        hidden[node.index] = isHidden
        if (!isHidden) visible.add(node)
    }
    return visible
}

internal fun LazyListScope.readerCollapsibleOutlineItems(
    treeNodes: List<OutlineTreeNode>,
    visibleNodes: List<OutlineTreeNode>,
    chapterCount: Int,
    collapsedIndices: MutableMap<Int, Boolean>,
    palette: SanctuaryColorPalette,
    onJumpToHeading: (chapterIndex: Int, headingId: String) -> Unit
) {
    val parentNodeIndices = treeNodes.filter { it.hasChildren }.map { it.index }
    val allParentsCollapsed = parentNodeIndices.isNotEmpty() &&
        parentNodeIndices.all { collapsedIndices[it] == true }

    item(key = "reader_outline_header") {
        Surface(
            shape = RoundedCornerShape(topStart = 11.dp, topEnd = 11.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
            color = palette.surface,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reader_outline_header")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$chapterCount Kap. · ${treeNodes.size} Überschriften",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = palette.muted,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp
                    )
                )
                if (parentNodeIndices.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceFloating)
                            .clickable {
                                if (allParentsCollapsed) {
                                    collapsedIndices.clear()
                                } else {
                                    parentNodeIndices.forEach { collapsedIndices[it] = true }
                                }
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                            .testTag("reader_outline_toggle_all"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (allParentsCollapsed) Icons.Outlined.UnfoldMore else Icons.Outlined.UnfoldLess,
                            contentDescription = if (allParentsCollapsed) "Alle aufklappen" else "Alle zuklappen",
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (allParentsCollapsed) "Alle auf" else "Alle zu",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }
        }
    }

    itemsIndexed(
        items = visibleNodes,
        key = { _, node -> "toc_${node.index}_${node.heading.id}" }
    ) { idx, node ->
        val h = node.heading
        val spec = palette.headingBandSpec(h.level)
        val isCollapsed = collapsedIndices[node.index] == true
        val isLast = idx == visibleNodes.lastIndex
        val indentDp = (node.depth * 13).coerceAtMost(60).dp
        val rowShape = if (isLast) {
            RoundedCornerShape(bottomStart = 11.dp, bottomEnd = 11.dp)
        } else {
            RoundedCornerShape(0.dp)
        }

        Surface(
            shape = rowShape,
            color = palette.surface,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reader_outline_row_${node.index}")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onJumpToHeading(h.chapterIndex, h.id) }
                        .padding(
                            start = 10.dp + indentDp,
                            end = 12.dp,
                            top = if (node.depth == 0) 8.dp else 5.dp,
                            bottom = if (node.depth == 0) 8.dp else 5.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (node.hasChildren) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    if (isCollapsed) collapsedIndices.remove(node.index)
                                    else collapsedIndices[node.index] = true
                                }
                                .testTag("reader_outline_fold_${node.index}")
                        ) {
                            Icon(
                                imageVector = if (isCollapsed) {
                                    Icons.AutoMirrored.Outlined.KeyboardArrowRight
                                } else {
                                    Icons.Outlined.KeyboardArrowDown
                                },
                                contentDescription = if (isCollapsed) "Unterpunkte einblenden" else "Unterpunkte ausblenden",
                                tint = spec.fg,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.width(18.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (node.depth == 0) 6.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(spec.fg.copy(alpha = if (node.depth == 0) 0.72f else 0.45f))
                            )
                        }
                    }

                    Text(
                        text = node.numberLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = spec.fg,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )

                    Spacer(Modifier.width(2.dp))

                    Text(
                        text = h.text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = palette.text,
                            fontSize = if (node.depth == 0) 13.5.sp else 12.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = when (node.depth) {
                                0 -> FontWeight.SemiBold
                                1 -> FontWeight.Medium
                                else -> FontWeight.Normal
                            }
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (isCollapsed && node.descendantCount > 0) {
                        Text(
                            text = "+${node.descendantCount}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.navActiveBg)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }

                    Text(
                        text = "H${h.level.coerceIn(1, 6)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.muted.copy(alpha = 0.6f),
                            fontWeight = FontWeight.Medium,
                            fontSize = 9.5.sp
                        )
                    )
                }
            }
        }
    }
}

@Immutable
internal data class CompactBookRefGroup(
    val book: String,
    val shortName: String,
    val refs: List<BibleRef>
)

internal fun buildCompactBookRefGroups(
    allRefs: List<BibleRef>,
    bibleFilter: String
): List<CompactBookRefGroup> {
    val filtered = if (bibleFilter == "all") allRefs
    else allRefs.filter { BibleParser.BOOK_BY_NAME[it.book]?.testament == bibleFilter }
    if (filtered.isEmpty()) return emptyList()

    return filtered
        .groupBy { it.book }
        .entries
        .sortedBy { (book, _) -> BibleParser.BOOK_BY_NAME[book]?.index ?: 999 }
        .map { (book, refs) ->
            val uniqueSorted = refs
                .distinctBy { it.key }
                .sortedWith(
                    compareBy<BibleRef>(
                        { it.chapter ?: 0 },
                        { it.verseStart ?: 0 },
                        { it.chapterEnd ?: 0 },
                        { it.verseEnd ?: 0 }
                    )
                )
            CompactBookRefGroup(
                book = book,
                shortName = BibleParser.shortNameFor(book),
                refs = uniqueSorted
            )
        }
}

/**
 * Ultra-compact Bible reference collection using lightweight Box+clickable pills
 * (avoids Material 3 Surface's forced 48dp minimum height expansion so pills pack tightly & cleanly).
 */
@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.readerCompactBibleRefsItems(
    allRefs: List<BibleRef>,
    groups: List<CompactBookRefGroup>,
    bibleFilter: String,
    atCount: Int,
    ntCount: Int,
    palette: SanctuaryColorPalette,
    onFilterChange: (String) -> Unit,
    onVerseClick: (BibleRef) -> Unit
) {
    item(key = "reader_bible_filter_bar") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val options = listOf(
                Triple("all", "Alle", allRefs.size),
                Triple("at", "AT", atCount),
                Triple("nt", "NT", ntCount)
            )
            options.forEach { (id, label, count) ->
                val active = bibleFilter == id
                val shape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(shape)
                        .background(if (active) palette.ctaBg else palette.surfaceFloating)
                        .clickable { onFilterChange(id) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("reader_bible_filter_$id")
                ) {
                    Text(
                        text = "$label $count",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (active) palette.ctaText else palette.muted,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp
                        )
                    )
                }
            }
        }
    }

    if (groups.isEmpty()) {
        item(key = "reader_bible_empty") {
            SanctuaryGlassCard {
                Text(
                    "Keine Bibelstellen erkannt.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted),
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    } else {
        itemsIndexed(
            items = groups,
            key = { _, grp -> "bgrp_${grp.book}" }
        ) { idx, grp ->
            val isFirst = idx == 0
            val isLast = idx == groups.lastIndex
            val shape = RoundedCornerShape(
                topStart = if (isFirst) 11.dp else 0.dp,
                topEnd = if (isFirst) 11.dp else 0.dp,
                bottomStart = if (isLast) 11.dp else 0.dp,
                bottomEnd = if (isLast) 11.dp else 0.dp
            )
            Surface(
                shape = shape,
                color = palette.surface,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reader_bible_group_${grp.shortName}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(min = 42.dp)
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${grp.shortName}:",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = palette.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            ),
                            maxLines = 1
                        )
                    }

                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        grp.refs.forEach { ref ->
                            val compactText = ref.compactChapterVerseLabel.ifBlank { "Buch" }
                            val pillShape = RoundedCornerShape(6.dp)
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(palette.verseBg)
                                    .clickable { onVerseClick(ref) }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = compactText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = palette.verseText,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        lineHeight = 14.sp
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean, non-intrusive sticky floating header in Scroll Mode:
 * Uses a matching frosted-solid backdrop (`palette.bg` at 96% opacity + bottom hairline)
 * so scrolled text/pills never clash behind it, with zero saturated accent blocks.
 */
@Composable
internal fun ReaderFloatingScrollBar(
    activeTab: String,
    isPinned: Boolean,
    hasMarks: Boolean,
    hasSearch: Boolean,
    metaSummary: String? = null,
    prevId: String? = null,
    nextId: String? = null,
    onOpenOtherEntry: ((String) -> Unit)? = null,
    onBack: () -> Unit,
    onSelectTab: (String) -> Unit,
    onScrollToTop: () -> Unit,
    onEdit: () -> Unit,
    onCopyMarkdown: () -> Unit,
    onExportMarkdown: () -> Unit,
    onExportPdf: () -> Unit,
    onExportPng: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMarks: () -> Unit,
    onOpenDisplay: () -> Unit,
    onToggleZen: () -> Unit,
    onTogglePulpit: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    var showOverflowMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.bg.copy(alpha = 0.96f))
            .testTag("reader_floating_scroll_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SanctuaryGlassIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Zurück",
                onClick = onBack,
                size = 36.dp,
                iconSize = 18.dp,
                modifier = Modifier.testTag("reader_sticky_back")
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.CenterStart
            ) {
                SanctuaryGlassPill(
                    horizontalPadding = 2.dp,
                    verticalPadding = 2.dp,
                    scrollable = false,
                    containerColor = palette.surfaceFloating
                ) {
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.Article,
                        contentDescription = "Text",
                        active = activeTab == "content",
                        size = 32.dp,
                        iconSize = 17.dp,
                        standalone = false,
                        onClick = { onSelectTab("content") },
                        modifier = Modifier.testTag("reader_sticky_tab_content")
                    )
                    // Kontextfunktionen öffnen die rechte Sidebar (ersetzt die frühere Tab-Leiste)
                    Box {
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.Tune,
                            contentDescription = "Kontextfunktionen (rechte Sidebar)",
                            active = activeTab != "content",
                            size = 32.dp,
                            iconSize = 17.dp,
                            standalone = false,
                            onClick = {
                                onSelectTab("context")
                            },
                            modifier = Modifier.testTag("reader_sticky_context")
                        )
                    }
                }
            }

            // Pinned quick scroll-to-top + More overflow menu
            SanctuaryGlassPill(
                horizontalPadding = 2.dp,
                verticalPadding = 2.dp,
                containerColor = palette.surface
            ) {
                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.KeyboardArrowUp,
                    contentDescription = "Ganz nach oben",
                    onClick = onScrollToTop,
                    tint = palette.accent,
                    size = 32.dp,
                    iconSize = 17.dp,
                    standalone = false,
                    modifier = Modifier.testTag("reader_sticky_top")
                )
                Box {
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.MoreHoriz,
                        contentDescription = "Export & weitere Aktionen",
                        active = showOverflowMenu,
                        onClick = { showOverflowMenu = true },
                        size = 32.dp,
                        iconSize = 17.dp,
                        standalone = false,
                        modifier = Modifier.testTag("reader_sticky_more")
                    )
                    ReaderOverflowActionsMenu(
                        expanded = showOverflowMenu,
                        isPinned = isPinned,
                        hasMarks = hasMarks,
                        hasSearch = hasSearch,
                        showScrollToTop = true,
                        metaSummary = metaSummary,
                        prevId = prevId,
                        nextId = nextId,
                        onOpenOtherEntry = onOpenOtherEntry,
                        onDismiss = { showOverflowMenu = false },
                        onScrollToTop = onScrollToTop,
                        onEdit = onEdit,
                        onCopyMarkdown = onCopyMarkdown,
                        onExportMarkdown = onExportMarkdown,
                        onExportPdf = onExportPdf,
                        onExportPng = onExportPng,
                        onOpenSearch = onOpenSearch,
                        onOpenMarks = onOpenMarks,
                        onOpenDisplay = onOpenDisplay,
                        onToggleZen = onToggleZen,
                        onTogglePulpit = onTogglePulpit,
                        onTogglePin = onTogglePin,
                        onDelete = onDelete
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.border)
        )
    }
}

@Composable
internal fun ReaderOverflowActionsMenu(
    expanded: Boolean,
    isPinned: Boolean,
    hasMarks: Boolean,
    hasSearch: Boolean,
    showScrollToTop: Boolean,
    metaSummary: String? = null,
    prevId: String? = null,
    nextId: String? = null,
    onOpenOtherEntry: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
    onScrollToTop: () -> Unit,
    onEdit: () -> Unit,
    onCopyMarkdown: () -> Unit,
    onExportMarkdown: () -> Unit,
    onExportPdf: () -> Unit,
    onExportPng: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMarks: () -> Unit,
    onOpenDisplay: () -> Unit,
    onToggleZen: () -> Unit,
    onTogglePulpit: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(11.dp),
        shadowElevation = 0.dp,
        containerColor = palette.surfaceFloating,
        border = BorderStroke(1.dp, palette.border)
    ) {
        if (!metaSummary.isNullOrBlank()) {
            Text(
                text = metaSummary,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.muted,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
        if (showScrollToTop) {
            DropdownMenuItem(
                text = { Text("Ganz nach oben") },
                leadingIcon = { Icon(Icons.Outlined.KeyboardArrowUp, null, tint = palette.accent) },
                onClick = { onDismiss(); onScrollToTop() }
            )
        }
        if (onOpenOtherEntry != null && (prevId != null || nextId != null)) {
            if (prevId != null) {
                DropdownMenuItem(
                    text = { Text("Vorheriger Eintrag") },
                    leadingIcon = { Icon(Icons.Outlined.ChevronLeft, null, tint = palette.text) },
                    onClick = { onDismiss(); onOpenOtherEntry(prevId) }
                )
            }
            if (nextId != null) {
                DropdownMenuItem(
                    text = { Text("Nächster Eintrag") },
                    leadingIcon = { Icon(Icons.Outlined.ChevronRight, null, tint = palette.text) },
                    onClick = { onDismiss(); onOpenOtherEntry(nextId) }
                )
            }
        }
        DropdownMenuItem(
            text = { Text("Im Text suchen") },
            leadingIcon = { Icon(Icons.Outlined.Search, null, tint = if (hasSearch) palette.accent else palette.text) },
            onClick = { onDismiss(); onOpenSearch() }
        )
        DropdownMenuItem(
            text = { Text("Lesezeichen & Marker") },
            leadingIcon = {
                Icon(
                    if (hasMarks) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    null,
                    tint = if (hasMarks) palette.accent else palette.text
                )
            },
            onClick = { onDismiss(); onOpenMarks() }
        )
        DropdownMenuItem(
            text = { Text("Leseansicht (Aa)") },
            leadingIcon = { Icon(Icons.Outlined.TextFields, null, tint = palette.text) },
            onClick = { onDismiss(); onOpenDisplay() }
        )
        DropdownMenuItem(
            text = { Text("Bearbeiten") },
            leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = palette.text) },
            onClick = { onDismiss(); onEdit() }
        )
        DropdownMenuItem(
            text = { Text("Als PDF exportieren") },
            leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, null, tint = palette.text) },
            onClick = { onDismiss(); onExportPdf() },
            modifier = Modifier.testTag("reader_pdf_button")
        )
        DropdownMenuItem(
            text = { Text("Als Bild (PNG) speichern") },
            leadingIcon = { Icon(Icons.Outlined.Image, null, tint = palette.text) },
            onClick = { onDismiss(); onExportPng() },
            modifier = Modifier.testTag("reader_png_button")
        )
        DropdownMenuItem(
            text = { Text("Als Markdown (.md)") },
            leadingIcon = { Icon(Icons.Outlined.Description, null, tint = palette.text) },
            onClick = { onDismiss(); onExportMarkdown() },
            modifier = Modifier.testTag("reader_md_button")
        )
        DropdownMenuItem(
            text = { Text("Text kopieren") },
            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, tint = palette.text) },
            onClick = { onDismiss(); onCopyMarkdown() },
            modifier = Modifier.testTag("reader_copy_button")
        )
        DropdownMenuItem(
            text = { Text("Zen-Modus") },
            leadingIcon = { Icon(Icons.Outlined.Fullscreen, null, tint = palette.text) },
            onClick = { onDismiss(); onToggleZen() }
        )
        DropdownMenuItem(
            text = { Text("Kanzelmodus") },
            leadingIcon = { Icon(Icons.Outlined.RecordVoiceOver, null, tint = palette.text) },
            onClick = { onDismiss(); onTogglePulpit() }
        )
        DropdownMenuItem(
            text = { Text(if (isPinned) "Anheften lösen" else "Anheften") },
            leadingIcon = {
                Icon(
                    if (isPinned) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                    null,
                    tint = if (isPinned) palette.star else palette.text
                )
            },
            onClick = { onDismiss(); onTogglePin() }
        )
        DropdownMenuItem(
            text = { Text("Löschen", color = palette.danger) },
            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = palette.danger) },
            onClick = { onDismiss(); onDelete() },
            modifier = Modifier.testTag("reader_delete_button")
        )
    }
}
