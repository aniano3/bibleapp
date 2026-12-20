package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Sync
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BibleRef
import com.example.data.CommentaryEntry
import com.example.data.DisplaySettings
import com.example.data.SqliteCommentaryModule
import com.example.domain.BibleParser
import com.example.ui.components.MyBibleRichText
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.compactTouchEnvelope
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.resolveReadingFontFamily

private enum class CommentaryPageTab { READ, MODULES }

@Composable
fun BibleCommentariesScreen(
    modules: List<SqliteCommentaryModule>,
    display: DisplaySettings,
    initialBookName: String? = null,
    initialChapter: Int? = null,
    initialVerse: Int? = null,
    initialModuleFile: String? = null,
    onLoadChapterCommentaries: suspend (String, Int, String?) -> List<CommentaryEntry>,
    onLoadVerseCommentaries: suspend (String, Int, Int, String?) -> List<CommentaryEntry>,
    onImportCommentaryClick: () -> Unit,
    onDeleteCommentaryModule: (String) -> Unit,
    onSyncNow: () -> Unit,
    onOpenInBibleReader: (String, Int, Int?) -> Unit,
    onBibleRefClick: (BibleRef) -> Unit,
    onStrongClick: (String) -> Unit,
    onDictionaryTopicClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val context = LocalContext.current
    val readingFamily = remember(display.readingFont, display.customFontId, display.customFonts) {
        resolveReadingFontFamily(context, display)
    }

    var activeTab by remember(modules.isEmpty()) {
        mutableStateOf(if (modules.isEmpty()) CommentaryPageTab.MODULES else CommentaryPageTab.READ)
    }
    var selectedModuleFile by remember(initialModuleFile, modules) {
        mutableStateOf(
            initialModuleFile?.takeIf { f -> modules.any { it.fileName.equals(f, true) } }
        )
    }
    var selectedBook by remember(initialBookName) {
        mutableStateOf(
            initialBookName?.let { BibleParser.resolveBookName(it) } ?: "Matthäus"
        )
    }
    var selectedChapter by remember(initialChapter) { mutableIntStateOf((initialChapter ?: 1).coerceAtLeast(1)) }
    var selectedVerseFilter by remember(initialVerse) { mutableStateOf(initialVerse) }

    var entries by remember { mutableStateOf<List<CommentaryEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }

    var moduleMenuOpen by remember { mutableStateOf(false) }
    var bookMenuOpen by remember { mutableStateOf(false) }
    var chapterMenuOpen by remember { mutableStateOf(false) }

    val handleBack: () -> Unit = {
        when {
            activeTab == CommentaryPageTab.MODULES && modules.isNotEmpty() -> {
                activeTab = CommentaryPageTab.READ
            }
            else -> onBack()
        }
    }
    BackHandler(onBack = handleBack)

    LaunchedEffect(modules, selectedModuleFile, selectedBook, selectedChapter, selectedVerseFilter) {
        if (modules.isEmpty()) {
            entries = emptyList()
            return@LaunchedEffect
        }
        isLoading = true
        entries = runCatching {
            val v = selectedVerseFilter
            if (v != null && v > 0) {
                onLoadVerseCommentaries(selectedBook, selectedChapter, v, selectedModuleFile)
            } else {
                onLoadChapterCommentaries(selectedBook, selectedChapter, selectedModuleFile)
            }
        }.getOrDefault(emptyList())
        isLoading = false
    }

    val activeModuleObj = remember(modules, selectedModuleFile) {
        selectedModuleFile?.let { f -> modules.firstOrNull { it.fileName.equals(f, true) } }
    }
    val bookInfo = remember(selectedBook) { BibleParser.BOOK_BY_NAME[selectedBook] }
    val maxChapters = (bookInfo?.maxChapter ?: 50).coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        SanctuaryPageHeader(
            title = "Kommentare",
            subtitle = buildString {
                append(activeModuleObj?.shortBadge ?: "Alle (${modules.size})")
                append(" · ")
                append(bookInfo?.shortName ?: selectedBook)
                append(" $selectedChapter")
                selectedVerseFilter?.let { append(",$it") }
            },
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 2.dp),
            testTag = "commentaries_page_header"
        )

        SanctuaryUnifiedActionBar(
            onBack = handleBack,
            backTestTag = "commentaries_back_button",
            compact = true,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            trailing = {
                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.MenuBook,
                    contentDescription = "Im Bibelreader öffnen",
                    size = 34.dp,
                    onClick = { onOpenInBibleReader(selectedBook, selectedChapter, selectedVerseFilter) },
                    modifier = Modifier.compactTouchEnvelope(34.dp).testTag("commentaries_open_bible_button")
                )
                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.Add,
                    contentDescription = "Kommentar (.sqlite3) hinzufügen",
                    size = 34.dp,
                    onClick = onImportCommentaryClick,
                    modifier = Modifier.compactTouchEnvelope(34.dp).testTag("commentaries_import_button")
                )
            }
        ) {
            SanctuaryGlassPill(compact = true) {
                SanctuaryPillTabItem(
                    label = "Kommentare",
                    icon = Icons.AutoMirrored.Outlined.Comment,
                    count = entries.size,
                    iconOnly = true,
                    showZeroCount = true,
                    selected = activeTab == CommentaryPageTab.READ,
                    onClick = { activeTab = CommentaryPageTab.READ },
                    modifier = Modifier.testTag("commentaries_tab_read")
                )
                SanctuaryPillTabItem(
                    label = "Module",
                    icon = Icons.Outlined.Folder,
                    count = modules.size,
                    iconOnly = true,
                    showZeroCount = true,
                    selected = activeTab == CommentaryPageTab.MODULES,
                    onClick = { activeTab = CommentaryPageTab.MODULES },
                    modifier = Modifier.testTag("commentaries_tab_modules")
                )
            }

            if (modules.isNotEmpty() && activeTab == CommentaryPageTab.READ) {
                // Module switcher dropdown (Short Name or Alle/Vergleich)
                Box(modifier = Modifier.compactTouchEnvelope(34.dp)) {
                    Row(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceFloating)
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            .clickable { moduleMenuOpen = true }
                            .padding(horizontal = 10.dp)
                            .testTag("commentaries_module_dropdown"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = activeModuleObj?.shortBadge ?: "Alle (${modules.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.text
                            ),
                            maxLines = 1
                        )
                        Icon(Icons.Outlined.ExpandMore, null, tint = palette.muted, modifier = Modifier.size(14.dp))
                    }
                    DropdownMenu(
                        expanded = moduleMenuOpen,
                        onDismissRequest = { moduleMenuOpen = false },
                        containerColor = palette.surfaceFloating
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Vergleich: Alle (${modules.size})",
                                    fontSize = 13.sp,
                                    fontWeight = if (selectedModuleFile == null) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                selectedModuleFile = null
                                moduleMenuOpen = false
                            }
                        )
                        HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                        modules.forEach { mod ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "${mod.shortBadge} · ${mod.displayName}",
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (selectedModuleFile.equals(mod.fileName, true)) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    selectedModuleFile = mod.fileName
                                    moduleMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }
        }

        if (activeTab == CommentaryPageTab.READ && modules.isNotEmpty()) {
            // Compact Book > Chapter > optional Verse filter row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .compactTouchEnvelope(36.dp)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.compactTouchEnvelope(30.dp)) {
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(palette.surface)
                            .border(0.75.dp, palette.border, RoundedCornerShape(7.dp))
                            .clickable { bookMenuOpen = true }
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = bookInfo?.shortName ?: selectedBook,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, color = palette.text)
                        )
                        Icon(Icons.Outlined.ExpandMore, null, tint = palette.muted, modifier = Modifier.size(14.dp))
                    }
                    DropdownMenu(
                        expanded = bookMenuOpen,
                        onDismissRequest = { bookMenuOpen = false },
                        containerColor = palette.surfaceFloating
                    ) {
                        BibleParser.BOOKS.forEach { b ->
                            DropdownMenuItem(
                                text = { Text(b.name, fontSize = 13.sp) },
                                onClick = {
                                    selectedBook = b.name
                                    selectedChapter = 1
                                    selectedVerseFilter = null
                                    bookMenuOpen = false
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.compactTouchEnvelope(30.dp)) {
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(palette.surface)
                            .border(0.75.dp, palette.border, RoundedCornerShape(7.dp))
                            .clickable { chapterMenuOpen = true }
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Kap. $selectedChapter",
                            style = MaterialTheme.typography.labelMedium.copy(color = palette.text)
                        )
                        Icon(Icons.Outlined.ExpandMore, null, tint = palette.muted, modifier = Modifier.size(14.dp))
                    }
                    DropdownMenu(
                        expanded = chapterMenuOpen,
                        onDismissRequest = { chapterMenuOpen = false },
                        containerColor = palette.surfaceFloating
                    ) {
                        (1..maxChapters).forEach { ch ->
                            DropdownMenuItem(
                                text = { Text("Kapitel $ch", fontSize = 13.sp) },
                                onClick = {
                                    selectedChapter = ch
                                    selectedVerseFilter = null
                                    chapterMenuOpen = false
                                }
                            )
                        }
                    }
                }

                if (selectedVerseFilter != null) {
                    Box(modifier = Modifier.compactTouchEnvelope(30.dp)) {
                        Row(
                            modifier = Modifier
                                .height(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(palette.navActiveBg)
                                .clickable { selectedVerseFilter = null }
                                .padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "V. $selectedVerseFilter ×",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.navActiveFg
                                )
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                Box(modifier = Modifier.compactTouchEnvelope(30.dp)) {
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.ChevronLeft,
                        contentDescription = "Vorheriges Kapitel",
                        standalone = false,
                        size = 30.dp,
                        enabled = selectedChapter > 1,
                        onClick = {
                            if (selectedChapter > 1) {
                                selectedChapter--
                                selectedVerseFilter = null
                            }
                        }
                    )
                }
                Box(modifier = Modifier.compactTouchEnvelope(30.dp)) {
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.ChevronRight,
                        contentDescription = "Nächstes Kapitel",
                        standalone = false,
                        size = 30.dp,
                        enabled = selectedChapter < maxChapters,
                        onClick = {
                            if (selectedChapter < maxChapters) {
                                selectedChapter++
                                selectedVerseFilter = null
                            }
                        }
                    )
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = palette.border)

        when (activeTab) {
            CommentaryPageTab.MODULES -> {
                CommentaryModulesList(
                    modules = modules,
                    selectedModuleFile = selectedModuleFile,
                    onSelectModule = { mod ->
                        selectedModuleFile = mod.fileName
                        activeTab = CommentaryPageTab.READ
                    },
                    onImportClick = onImportCommentaryClick,
                    onSyncNow = onSyncNow,
                    onDeleteModule = onDeleteCommentaryModule,
                    modifier = Modifier.weight(1f)
                )
            }

            CommentaryPageTab.READ -> {
                if (modules.isEmpty()) {
                    EmptyResourcePlaceholder(
                        title = "Keine Kommentare",
                        subtitle = "",
                        onImportClick = onImportCommentaryClick,
                        modifier = Modifier.weight(1f)
                    )
                } else if (isLoading) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("Lade Kommentare…", style = MaterialTheme.typography.bodySmall.copy(color = palette.muted))
                    }
                } else if (entries.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Kein Kommentar für ${bookInfo?.shortName ?: selectedBook} $selectedChapter${selectedVerseFilter?.let { ",$it" }.orEmpty()} vorhanden.",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 24.dp)
                    ) {
                        itemsIndexed(
                            items = entries,
                            key = { idx, e -> "cm_${e.moduleFileName}_${e.bookNumber}_${e.chapterFrom}_${e.verseFrom}_$idx" }
                        ) { idx, entry ->
                            val showMarker = entry.marker.isNotBlank() && !entry.marker.equals(entry.rangeLabel, ignoreCase = true)
                            val isShortMarker = showMarker && entry.marker.length <= 10
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.zebraRowBackground(idx, insideCard = false))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .compactTouchEnvelope(26.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = entry.rangeLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = palette.accent,
                                                fontSize = 12.sp
                                            )
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(palette.verseBg)
                                                .border(0.6.dp, palette.accent.copy(alpha = 0.22f), RoundedCornerShape(5.dp))
                                                .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                        ) {
                                            Text(
                                                text = entry.moduleShortBadge,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.verseText
                                                )
                                            )
                                        }
                                        if (isShortMarker) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(palette.surfaceFloating)
                                                    .border(0.6.dp, palette.border, RoundedCornerShape(5.dp))
                                                    .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                            ) {
                                                Text(
                                                    text = entry.marker,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = palette.text
                                                    )
                                                )
                                            }
                                        }
                                    }
                                    Box(modifier = Modifier.compactTouchEnvelope(24.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .height(24.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(palette.navActiveBg)
                                                .clickable {
                                                    onOpenInBibleReader(
                                                        entry.bookName,
                                                        entry.chapterFrom.coerceAtLeast(1),
                                                        entry.verseFrom.takeIf { it > 0 }
                                                    )
                                                }
                                                .padding(horizontal = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Vers öffnen",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = palette.navActiveFg
                                                )
                                            )
                                        }
                                    }
                                }
                                if (showMarker && !isShortMarker) {
                                    Text(
                                        text = entry.marker,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = LoraFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = palette.text
                                        )
                                    )
                                }
                                MyBibleRichText(
                                    rawHtml = entry.rawHtml,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = readingFamily,
                                        fontSize = (14.5f * display.scale).coerceIn(13f, 22f).sp,
                                        lineHeight = (14.5f * display.scale * display.lineHeight).coerceIn(18f, 34f).sp,
                                        color = palette.text
                                    ),
                                    defaultBookNumber = entry.bookNumber,
                                    onBibleRefClick = onBibleRefClick,
                                    onStrongClick = onStrongClick,
                                    onDictionaryTopicClick = onDictionaryTopicClick
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentaryModulesList(
    modules: List<SqliteCommentaryModule>,
    selectedModuleFile: String?,
    onSelectModule: (SqliteCommentaryModule) -> Unit,
    onImportClick: () -> Unit,
    onSyncNow: () -> Unit,
    onDeleteModule: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "cm_folder_hint") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ordner: Kommentare/",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, color = palette.text)
                    )
                    Text(
                        text = "MyBible .commentaries.SQLite3 Module",
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.Sync,
                        contentDescription = "Ordner synchronisieren",
                        standalone = false,
                        onClick = onSyncNow
                    )
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.Add,
                        contentDescription = "Kommentar hinzufügen",
                        standalone = false,
                        onClick = onImportClick
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = palette.border)
        }

        if (modules.isEmpty()) {
            item(key = "cm_empty") {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Noch keine Kommentare installiert.",
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                    )
                }
            }
        } else {
            itemsIndexed(
                items = modules,
                key = { idx, mod -> "cmod_${mod.fileName}_$idx" }
            ) { _, mod ->
                val isSelected = selectedModuleFile.equals(mod.fileName, true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectModule(mod) }
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (isSelected) palette.navActiveBg else palette.surfaceFloating)
                            .border(0.75.dp, palette.border, RoundedCornerShape(7.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = mod.shortBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) palette.navActiveFg else palette.accent
                            )
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mod.displayName,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium, color = palette.text),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${mod.entryCount} Einträge · ${mod.fileName}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, color = palette.muted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.Delete,
                        contentDescription = "Modul entfernen",
                        tint = palette.danger,
                        standalone = false,
                        onClick = { onDeleteModule(mod.fileName) }
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = palette.border)
            }
        }
    }
}

@Composable
internal fun EmptyResourcePlaceholder(
    title: String,
    subtitle: String,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = null,
                tint = palette.muted.copy(alpha = 0.6f),
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = LoraFontFamily, color = palette.text)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
            )
            Row(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .minimumInteractiveComponentSize()
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.navActiveBg)
                    .clickable(onClick = onImportClick)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.Add, null, tint = palette.navActiveFg, modifier = Modifier.size(16.dp))
                Text(
                    text = "SQLite3 importieren",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, color = palette.navActiveFg)
                )
            }
        }
    }
}
