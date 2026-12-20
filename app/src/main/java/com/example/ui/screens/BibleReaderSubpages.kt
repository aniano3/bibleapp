package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Subject
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiTeacherSettings
import com.example.ai.DeepSeekStreamResult
import com.example.data.BibleComparisonItem
import com.example.data.BibleRef
import com.example.data.BibleVerseLine
import com.example.data.CommentaryEntry
import com.example.data.DictionaryEntry
import com.example.data.DomainType
import com.example.data.JournalEntry
import com.example.data.SqliteBibleModule
import com.example.data.SqliteCommentaryModule
import com.example.domain.BibleParser
import com.example.domain.MarkdownParser
import com.example.ui.components.MyBibleRichText
import com.example.ui.components.SanctuaryCompactInput
import com.example.ui.components.SanctuaryControlTokens
import com.example.ui.components.SanctuaryGlassCard
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.compactTouchEnvelope
import com.example.ui.components.formatGermanDate
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class LinkedTypeFilter(val label: String, val icon: ImageVector) {
    ALL("Alle", Icons.Outlined.GridView),
    BIBELNOTIZ("Bibelnotizen", Icons.AutoMirrored.Outlined.Notes),
    JOURNAL("Journal", Icons.Outlined.EditNote),
    EBOOK("eBooks", Icons.Outlined.AutoStories),
    PREDIGT("Predigten", Icons.Outlined.RecordVoiceOver)
}

private fun JournalEntry.matchesLinkedFilter(filter: LinkedTypeFilter): Boolean = when (filter) {
    LinkedTypeFilter.ALL -> domain != DomainType.TRAUM && domain != DomainType.GESICHT && domain != DomainType.EINDRUCK
    LinkedTypeFilter.BIBELNOTIZ -> domain == DomainType.BIBELNOTIZ
    LinkedTypeFilter.JOURNAL -> domain == DomainType.JOURNAL
    LinkedTypeFilter.EBOOK -> domain == DomainType.EBOOK
    LinkedTypeFilter.PREDIGT -> domain == DomainType.PREDIGT
}

private fun formatCleanNotePlainText(rawMarkdown: String): String {
    if (rawMarkdown.isBlank()) return ""
    return rawMarkdown
        .lines()
        .map { line ->
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> ""
                trimmed.startsWith("#") -> MarkdownParser.stripInlineFormatting(trimmed.trimStart('#').trim())
                trimmed.startsWith(">") -> MarkdownParser.stripInlineFormatting(trimmed.trimStart('>').trim())
                trimmed.startsWith("- ") || trimmed.startsWith("* ") ->
                    "• " + MarkdownParser.stripInlineFormatting(trimmed.drop(2).trim())
                else -> MarkdownParser.stripInlineFormatting(trimmed)
            }
        }
        .joinToString("\n")
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()
}

/**
 * Compact hairline row for linked Sanctuary entries (Journal, eBook, Predigt, Traum, Gesicht).
 */
@Composable
internal fun CompactLinkedEntryRow(
    entry: JournalEntry,
    onClick: () -> Unit,
    onTogglePin: (() -> Unit)? = null
) {
    val palette = LocalSanctuaryColors.current
    val domainSpec = palette.domainColors(entry.domain)

    Box(modifier = Modifier.fillMaxWidth().compactTouchEnvelope(44.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(onClick = onClick)
                .padding(start = 12.dp, end = if (onTogglePin != null) 6.dp else 12.dp, top = 7.dp, bottom = 7.dp)
                .testTag("bible_linked_entry_${entry.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(domainSpec.fg)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Text(
                    text = entry.title.ifBlank { "Ohne Titel" },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text,
                        fontSize = 13.5.sp
                    )
                )
                val meta = buildString {
                    append(entry.domain.label)
                    if (entry.date.isNotBlank()) {
                        append(" · ")
                        append(formatGermanDate(entry.date))
                    }
                }
                Text(
                    text = meta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.muted,
                        fontSize = 10.5.sp
                    )
                )
            }
            if (onTogglePin != null) {
                SanctuaryGlassIconButton(
                    icon = if (entry.pinned) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                    contentDescription = "Anheften",
                    standalone = false,
                    size = 28.dp,
                    iconSize = 15.dp,
                    tint = if (entry.pinned) palette.star else palette.muted.copy(alpha = 0.55f),
                    onClick = onTogglePin
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.muted.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Expandable Bibelnotiz Accordion Row: shows ONLY clean note body text when toggled + direct Edit button.
 */
@Composable
private fun BibleNoteAccordionRow(
    entry: JournalEntry,
    expanded: Boolean,
    loadFullEntry: suspend (String) -> JournalEntry?,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onOpenInReader: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val domainSpec = palette.domainColors(DomainType.BIBELNOTIZ)

    val resolvedText by produceState(
        initialValue = if (entry.isContentDeferred) "" else formatCleanNotePlainText(entry.content),
        entry.id,
        entry.updated,
        entry.isContentDeferred,
        expanded
    ) {
        if (!expanded) return@produceState
        val raw = if (entry.isContentDeferred) {
            runCatching { loadFullEntry(entry.id)?.content }.getOrNull() ?: entry.content
        } else {
            entry.content
        }
        value = withContext(Dispatchers.Default) {
            formatCleanNotePlainText(raw)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bible_note_accordion_${entry.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth().compactTouchEnvelope(44.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onToggleExpand)
                    .padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(domainSpec.fg)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Text(
                        text = entry.title.ifBlank { "Bibelnotiz" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = LoraFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.text,
                            fontSize = 13.5.sp
                        )
                    )
                    val sub = buildString {
                        append("Bibelnotiz")
                        if (entry.date.isNotBlank()) {
                            append(" · ")
                            append(formatGermanDate(entry.date))
                        }
                    }
                    Text(
                        text = sub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.muted,
                            fontSize = 10.5.sp
                        )
                    )
                }

                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.Edit,
                    contentDescription = "Bibelnotiz bearbeiten",
                    standalone = false,
                    size = 28.dp,
                    iconSize = 15.dp,
                    tint = palette.accent,
                    onClick = onEdit,
                    modifier = Modifier.testTag("bible_note_edit_${entry.id}")
                )
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Notiz zuklappen" else "Notiz aufklappen",
                    tint = palette.muted,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(16.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceFloating.copy(alpha = 0.55f))
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = resolvedText.ifBlank { "Kein Notiztext hinterlegt." },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (resolvedText.isBlank()) palette.muted else palette.text,
                        fontSize = 13.sp,
                        lineHeight = 18.5.sp
                    )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .compactTouchEnvelope(28.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenInReader)
                            .padding(horizontal = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = palette.muted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Öffnen",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.muted,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp
                            )
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.navActiveBg)
                            .clickable(onClick = onEdit)
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Bearbeiten",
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
}

/**
 * Compact full-height Versviewdetail:
 * - Breadcrumb header + prev/next verse stepper
 * - Verknüpft tab with entry-type sub-tabs + inline Bibelnotizen accordion
 * - Ultra-compact Vergleichbibeln tab (minimal padding & margin, Short Names only)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BibleVerseStudySubpage(
    ref: BibleRef,
    bookShortName: String,
    verseLine: BibleVerseLine,
    activeModule: SqliteBibleModule,
    activeTab: VerseSubpageTab,
    onSelectTab: (VerseSubpageTab) -> Unit,
    linkedEntries: List<JournalEntry>,
    comparisons: List<BibleComparisonItem>,
    commentaries: List<CommentaryEntry>,
    commentaryModules: List<SqliteCommentaryModule>,
    selectedCommentaryModuleFile: String?,
    onSelectCommentaryModuleFile: (String?) -> Unit,
    hasStrongsDictionaries: Boolean,
    readingFamily: FontFamily,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    prevVerse: Int?,
    nextVerse: Int?,
    loadFullEntry: suspend (String) -> JournalEntry?,
    onLookupStrongEntries: suspend (String) -> List<DictionaryEntry>,
    onStepVerse: (Int) -> Unit,
    onOpenBooksBreadcrumb: () -> Unit,
    onOpenChaptersBreadcrumb: () -> Unit,
    onOpenVersesBreadcrumb: () -> Unit,
    onOpenTypography: () -> Unit,
    onBack: () -> Unit,
    onOpenEntry: (JournalEntry) -> Unit,
    onEditEntry: (JournalEntry) -> Unit,
    onTogglePin: (JournalEntry) -> Unit,
    onCreateNote: () -> Unit,
    onCopy: (String) -> Unit,
    onImportSqliteBible: () -> Unit,
    onImportCommentary: () -> Unit,
    onImportDictionary: () -> Unit,
    onOpenCommentariesSubpage: (String?) -> Unit,
    onBibleRefClick: (BibleRef) -> Unit,
    onStrongClick: (String, String?) -> Unit,
    onDictionaryTopicClick: (String) -> Unit,
    chapterVerses: List<BibleVerseLine> = emptyList(),
    showStrongsInBible: Boolean = false,
    aiSettings: AiTeacherSettings = AiTeacherSettings(),
    isAiApiKeyConfigured: Boolean = false,
    onJumpToVerse: (Int) -> Unit = onStepVerse,
    onInsertIntoSermon: (BibleRef, String, String) -> Unit = { _, _, _ -> },
    onStreamVerseAi: suspend (
        systemPrompt: String,
        userPrompt: String,
        model: String,
        thinkingEnabled: Boolean,
        temperature: Float,
        onDelta: (String, String) -> Unit
    ) -> DeepSeekStreamResult = { _, _, _, _, _, _ -> DeepSeekStreamResult("", "") },
    onSaveAiBibleNote: (BibleRef, String, String, String) -> Unit = { _, _, _, _ -> }
) {
    val palette = LocalSanctuaryColors.current
    val hairline = palette.border.copy(alpha = 0.65f)
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val rightSidebarController = com.example.ui.components.LocalRightSidebarController.current

    var selectedTypeFilter by remember(ref) { mutableStateOf(LinkedTypeFilter.ALL) }

    var commentaryDropdownOpen by remember { mutableStateOf(false) }

    // Strong's flattened word-code items & multi-dictionary inline lookup
    val strongItems = remember(verseLine.strongSpans) {
        buildList {
            verseLine.strongSpans.forEach { span ->
                span.strongs.forEach { code ->
                    add(span.word.trim() to code)
                }
            }
        }
    }
    val totalStrongCodes = strongItems.size
    var selectedStrongIndex by remember(ref, strongItems) {
        mutableStateOf(if (strongItems.isNotEmpty()) 0 else -1)
    }
    val selectedStrongCode = strongItems.getOrNull(selectedStrongIndex)?.second
    var selectedStrongModuleFile by remember(ref) { mutableStateOf<String?>(null) }
    var strongModuleDropdownOpen by remember { mutableStateOf(false) }

    var strongPreviewEntries by remember(ref) { mutableStateOf<List<DictionaryEntry>>(emptyList()) }
    var strongLoadedCode by remember(ref) { mutableStateOf<String?>(null) }
    var isLoadingStrong by remember(ref) { mutableStateOf(false) }

    LaunchedEffect(selectedStrongCode, activeTab == VerseSubpageTab.STRONGS) {
        val code = selectedStrongCode
        if (activeTab == VerseSubpageTab.STRONGS && !code.isNullOrBlank()) {
            if (!strongLoadedCode.equals(code, ignoreCase = true)) {
                isLoadingStrong = true
                strongPreviewEntries = emptyList()
            }
            val loaded = runCatching { onLookupStrongEntries(code) }.getOrDefault(emptyList())
            strongPreviewEntries = loaded
            strongLoadedCode = code
            isLoadingStrong = false
        } else {
            strongPreviewEntries = emptyList()
            strongLoadedCode = null
            isLoadingStrong = false
        }
    }
    val filteredStrongEntries = remember(strongPreviewEntries, selectedStrongModuleFile) {
        val mod = selectedStrongModuleFile
        if (mod == null) strongPreviewEntries
        else strongPreviewEntries.filter { it.moduleFileName.equals(mod, ignoreCase = true) }
            .ifEmpty { strongPreviewEntries }
    }

    val filteredCommentaries = remember(commentaries, selectedCommentaryModuleFile) {
        val mod = selectedCommentaryModuleFile
        if (mod == null) commentaries
        else commentaries.filter { it.moduleFileName.equals(mod, ignoreCase = true) }
    }
    val commentaryModulesWithEntries = remember(commentaryModules, commentaries) {
        val grouped = commentaries.groupBy { it.moduleFileName.lowercase() }
        val matched = commentaryModules.mapNotNull { mod ->
            val countInMod = grouped[mod.fileName.lowercase()]?.size ?: 0
            if (countInMod > 0) mod to countInMod else null
        }
        if (matched.isNotEmpty()) {
            matched
        } else {
            // Fallback in case entries came from a module not yet matched in commentaryModules
            commentaries.groupBy { it.moduleFileName }.mapNotNull { (fileName, items) ->
                val first = items.firstOrNull() ?: return@mapNotNull null
                SqliteCommentaryModule(
                    fileName = fileName,
                    abbreviation = first.moduleShortBadge,
                    displayName = first.moduleShortBadge,
                    fileSizeBytes = 0L,
                    lastModified = 0L
                ) to items.size
            }
        }
    }
    val selectedCommentaryBadge = remember(commentaryModules, selectedCommentaryModuleFile, commentaries) {
        val mod = selectedCommentaryModuleFile
        if (mod == null) "Alle (${commentaries.size})"
        else commentaryModules.firstOrNull { it.fileName.equals(mod, true) }?.shortBadge
            ?: commentaries.firstOrNull { it.moduleFileName.equals(mod, true) }?.moduleShortBadge
            ?: "Modul"
    }

    val visibleLinkedEntries = remember(linkedEntries) {
        linkedEntries.filter {
            it.domain != DomainType.TRAUM &&
                it.domain != DomainType.GESICHT &&
                it.domain != DomainType.EINDRUCK
        }
    }
    val countsByFilter = remember(visibleLinkedEntries) {
        LinkedTypeFilter.entries.associateWith { filter ->
            visibleLinkedEntries.count { it.matchesLinkedFilter(filter) }
        }
    }
    val filteredLinked = remember(visibleLinkedEntries, selectedTypeFilter) {
        val base = visibleLinkedEntries.filter { it.matchesLinkedFilter(selectedTypeFilter) }
        if (selectedTypeFilter == LinkedTypeFilter.ALL) {
            base.sortedWith(
                compareBy<JournalEntry> { if (it.domain == DomainType.BIBELNOTIZ) 0 else 1 }
                    .thenByDescending { it.pinned }
                    .thenByDescending { it.date }
            )
        } else {
            base
        }
    }

    // Kontextfunktionen des Verses für die rechte Sidebar (ersetzt die Tab-Leiste)
    val verseSidebarSpec = com.example.ui.components.RightSidebarSpec(
        title = ref.label,
        subtitle = activeModule.shortBadge,
        sections = listOf(
            "VERSSEITE" to buildList {
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "linked",
                        label = "Verknüpft",
                        icon = Icons.Outlined.Hub,
                        badgeText = visibleLinkedEntries.size.toString(),
                        showZeroBadge = true,
                        onClick = { onSelectTab(VerseSubpageTab.LINKED) }
                    )
                )
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "context",
                        label = "Kontext",
                        icon = Icons.Outlined.Subject,
                        onClick = { onSelectTab(VerseSubpageTab.CONTEXT) }
                    )
                )
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "ai",
                        label = "KI-Auslegung",
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = { onSelectTab(VerseSubpageTab.AI) }
                    )
                )
            },
            "FILTER" to LinkedTypeFilter.entries.map { filter ->
                com.example.ui.components.RightSidebarItem(
                    id = "filter_${filter.name.lowercase()}",
                    label = filter.label,
                    icon = filter.icon,
                    badgeText = (countsByFilter[filter] ?: 0).toString(),
                    showZeroBadge = true,
                    dotColor = if (selectedTypeFilter == filter) palette.accent else null,
                    onClick = { selectedTypeFilter = filter }
                )
            },
            "AKTIONEN" to listOf(
                com.example.ui.components.RightSidebarItem(
                    id = "note",
                    label = "Neue Bibelnotiz",
                    icon = Icons.Outlined.EditNote,
                    onClick = onCreateNote
                ),
                com.example.ui.components.RightSidebarItem(
                    id = "sermon",
                    label = "In Predigt einfügen",
                    icon = Icons.Outlined.PostAdd,
                    onClick = { onInsertIntoSermon(ref, verseLine.text, activeModule.shortBadge) }
                ),
                com.example.ui.components.RightSidebarItem(
                    id = "copy",
                    label = "Vers kopieren",
                    icon = Icons.Outlined.ContentCopy,
                    onClick = {
                        onCopy("${ref.label} (${activeModule.shortBadge})\n${verseLine.verse} ${verseLine.text}")
                    }
                ),
                com.example.ui.components.RightSidebarItem(
                    id = "typography",
                    label = "Schriftbild",
                    icon = Icons.Outlined.FormatSize,
                    onClick = onOpenTypography
                )
            )
        )
    )

    androidx.compose.runtime.SideEffect {
        rightSidebarController?.publish(verseSidebarSpec)
    }
    androidx.compose.runtime.DisposableEffect(rightSidebarController) {
        onDispose { rightSidebarController?.publish(null) }
    }
    val expandedNoteIds = remember(ref) { mutableStateMapOf<String, Boolean>() }

    var contextRadius by remember(ref) { mutableIntStateOf(5) }
    val selectedCommentIdxByModule = remember(ref) { mutableStateMapOf<String, Int>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .testTag("bible_verse_study_subpage")
    ) {
        // Clean balanced Header + Action Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BibleBreadcrumbPill(
                bookLabel = ref.book.ifBlank { bookShortName },
                chapter = ref.chapter ?: 1,
                verseNumber = verseLine.verse,
                activeSegment = BibleBreadcrumbSegment.VERSE,
                onClickBook = onOpenBooksBreadcrumb,
                onClickChapter = onOpenChaptersBreadcrumb,
                onClickVerse = onOpenVersesBreadcrumb,
                fillMaxWidth = true,
                compact = true,
                onPrev = { prevVerse?.let(onStepVerse) },
                prevEnabled = prevVerse != null,
                prevContentDescription = "Vorheriger Vers",
                prevTestTag = "bible_verse_prev",
                onNext = { nextVerse?.let(onStepVerse) },
                nextEnabled = nextVerse != null,
                nextContentDescription = "Nächster Vers",
                nextTestTag = "bible_verse_next"
            )

            // Keine Tab-Leiste mehr: alle Werkzeuge liegen in der rechten Kontext-Sidebar
        }

        // Pinned Active Verse Card with subtle editorial padding
        SanctuaryGlassCard(
            containerColor = palette.surface,
            cornerRadius = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("selected_verse_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = activeModule.shortBadge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.verseText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        letterSpacing = 0.35.sp
                    )
                )
                val showCardStrongs = activeModule.hasStrongs && showStrongsInBible && verseLine.strongSpans.isNotEmpty()
                val cardAnnotated = remember(verseLine, palette, fontSizeSp, showCardStrongs) {
                    val codeSize = (fontSizeSp * 0.64f).coerceIn(10f, 15f).sp
                    buildAnnotatedString {
                        if (!showCardStrongs) {
                            append(verseLine.text)
                        } else {
                            verseLine.strongSpans.forEachIndexed { idx, span ->
                                if (idx > 0) append(" ")
                                append(span.word)
                                span.strongs.forEach { code ->
                                    append("\u2009")
                                    val start = length
                                    withStyle(
                                        SpanStyle(
                                            color = palette.symbolText,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = codeSize,
                                            baselineShift = BaselineShift.Superscript
                                        )
                                    ) {
                                        append(code)
                                    }
                                    addStringAnnotation(
                                        tag = "CARD_STRONG",
                                        annotation = code,
                                        start = start,
                                        end = length
                                    )
                                }
                            }
                        }
                    }
                }
                var cardLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
                Text(
                    text = cardAnnotated,
                    onTextLayout = { cardLayout = it },
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = readingFamily,
                        color = palette.text,
                        fontSize = (fontSizeSp - 1.0f).coerceAtLeast(13.5f).sp,
                        lineHeight = ((fontSizeSp - 1.0f).coerceAtLeast(13.5f) * (lineHeightMultiplier - 0.10f).coerceAtLeast(1.22f)).sp
                    ),
                    modifier = if (showCardStrongs) {
                        Modifier
                            .fillMaxWidth()
                            .pointerInput(cardAnnotated, onStrongClick) {
                                detectTapGestures { offset ->
                                    val layout = cardLayout ?: return@detectTapGestures
                                    if (cardAnnotated.isEmpty()) return@detectTapGestures
                                    val charOff = runCatching { layout.getOffsetForPosition(offset) }.getOrNull()
                                        ?: return@detectTapGestures
                                    val clamped = charOff.coerceIn(0, cardAnnotated.length - 1)
                                    val code = cardAnnotated
                                        .getStringAnnotations("CARD_STRONG", clamped, clamped)
                                        .firstOrNull()?.item
                                        ?: if (clamped > 0) {
                                            cardAnnotated.getStringAnnotations("CARD_STRONG", clamped - 1, clamped - 1)
                                                .firstOrNull()?.item
                                        } else null
                                    if (!code.isNullOrBlank()) {
                                        onStrongClick(code, null)
                                    }
                                }
                            }
                    } else {
                        Modifier.fillMaxWidth()
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 2.dp,
                bottom = navBarBottom + 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (activeTab) {
                VerseSubpageTab.LINKED -> {
                    item(key = "verse_linked_group") {
                        SanctuaryGlassCard(containerColor = palette.surface, cornerRadius = 9.dp) {
                            if (filteredLinked.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    val emptyText = if (selectedTypeFilter == LinkedTypeFilter.ALL) {
                                        "Keine verknüpften Einträge zu ${ref.label}."
                                    } else {
                                        "Keine Einträge in „${selectedTypeFilter.label}“ zu ${ref.label}."
                                    }
                                    Text(
                                        text = emptyText,
                                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                                    )
                                    if (selectedTypeFilter == LinkedTypeFilter.ALL || selectedTypeFilter == LinkedTypeFilter.BIBELNOTIZ) {
                                        Button(
                                            onClick = onCreateNote,
                                            shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.accent,
                                                contentColor = palette.pillDarkText
                                            )
                                        ) {
                                            Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Bibelnotiz zu ${ref.label}")
                                        }
                                    }
                                }
                            } else {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    filteredLinked.forEachIndexed { idx, entry ->
                                        if (entry.domain == DomainType.BIBELNOTIZ) {
                                            val isExpanded = expandedNoteIds[entry.id] == true
                                            BibleNoteAccordionRow(
                                                entry = entry,
                                                expanded = isExpanded,
                                                loadFullEntry = loadFullEntry,
                                                onToggleExpand = { expandedNoteIds[entry.id] = !isExpanded },
                                                onEdit = { onEditEntry(entry) },
                                                onOpenInReader = { onOpenEntry(entry) }
                                            )
                                        } else {
                                            CompactLinkedEntryRow(
                                                entry = entry,
                                                onClick = { onOpenEntry(entry) },
                                                onTogglePin = { onTogglePin(entry) }
                                            )
                                        }
                                        if (idx < filteredLinked.lastIndex) {
                                            HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                VerseSubpageTab.COMPARE -> {
                    // Balanced Vergleichbibeln: subtle padding & margin, Short Names only
                    item(key = "verse_compare_group") {
                        SanctuaryGlassCard(containerColor = palette.surface, cornerRadius = 10.dp) {
                            if (comparisons.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onImportSqliteBible,
                                        shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(".sqlite3 hinzufügen")
                                    }
                                }
                            } else {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    comparisons.forEachIndexed { idx, item ->
                                        val combinedText = item.verses.joinToString(" ") { it.text }
                                        val rowBg = palette.zebraRowBackground(idx, insideCard = true)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(rowBg)
                                                .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .compactTouchEnvelope(26.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(palette.verseBg)
                                                        .border(0.6.dp, palette.accent.copy(alpha = 0.22f), RoundedCornerShape(5.dp))
                                                        .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                                ) {
                                                    Text(
                                                        text = item.module.shortBadge,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            color = palette.verseText,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 10.sp,
                                                            letterSpacing = 0.3.sp
                                                        )
                                                    )
                                                }
                                                Box(modifier = Modifier.compactTouchEnvelope(24.dp)) {
                                                    SanctuaryGlassIconButton(
                                                        icon = Icons.Outlined.ContentCopy,
                                                        contentDescription = "${item.module.shortBadge} kopieren",
                                                        standalone = false,
                                                        size = 24.dp,
                                                        iconSize = 14.dp,
                                                        tint = palette.muted,
                                                        onClick = {
                                                            onCopy("${ref.label} (${item.module.shortBadge})\n${verseLine.verse} $combinedText")
                                                        }
                                                    )
                                                }
                                            }
                                            Text(
                                                text = combinedText,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = readingFamily,
                                                    color = palette.text,
                                                    fontSize = (fontSizeSp - 1.2f).coerceAtLeast(13.5f).sp,
                                                    lineHeight = ((fontSizeSp - 1.2f).coerceAtLeast(13.5f) * 1.40f).sp
                                                ),
                                                modifier = Modifier.padding(end = 4.dp)
                                            )
                                        }
                                        if (idx < comparisons.lastIndex) {
                                            HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                VerseSubpageTab.COMMENTARY -> {
                    // Compact Commentary Filter Bar: Module Dropdown (Alle = Vergleich | Einzelmodul = Vertiefen) + Open Full Subpage
                    if (commentaryModules.isNotEmpty()) {
                        item(key = "verse_commentary_toolbar") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .compactTouchEnvelope(30.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (commentaryModulesWithEntries.isNotEmpty()) {
                                    Box(modifier = Modifier.compactTouchEnvelope(30.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .height(28.dp)
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(palette.surfaceFloating)
                                                .border(0.8.dp, palette.border, RoundedCornerShape(7.dp))
                                                .clickable { commentaryDropdownOpen = true }
                                                .padding(horizontal = 10.dp)
                                                .testTag("verse_commentary_module_dropdown"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = selectedCommentaryBadge,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = palette.accent
                                                ),
                                                maxLines = 1
                                            )
                                            Icon(
                                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                                contentDescription = "Kommentar wählen",
                                                tint = palette.accent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = commentaryDropdownOpen,
                                            onDismissRequest = { commentaryDropdownOpen = false },
                                            containerColor = palette.surfaceFloating
                                        ) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "Vergleich: Alle (${commentaries.size})",
                                                        fontSize = 13.sp,
                                                        fontWeight = if (selectedCommentaryModuleFile == null) FontWeight.SemiBold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    onSelectCommentaryModuleFile(null)
                                                    commentaryDropdownOpen = false
                                                }
                                            )
                                            HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                            commentaryModulesWithEntries.forEach { (mod, countInMod) ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = "${mod.shortBadge} ($countInMod)",
                                                            fontSize = 13.sp,
                                                            fontWeight = if (selectedCommentaryModuleFile.equals(mod.fileName, true)) FontWeight.SemiBold else FontWeight.Normal
                                                        )
                                                    },
                                                    onClick = {
                                                        onSelectCommentaryModuleFile(mod.fileName)
                                                        commentaryDropdownOpen = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.width(1.dp))
                                }

                                Box(modifier = Modifier.compactTouchEnvelope(30.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(palette.navActiveBg)
                                            .clickable { onOpenCommentariesSubpage(selectedCommentaryModuleFile) }
                                            .padding(horizontal = 10.dp)
                                            .testTag("verse_commentary_deep_open"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                            contentDescription = null,
                                            tint = palette.navActiveFg,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Vertiefen",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.navActiveFg
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "verse_commentary_group") {
                        SanctuaryGlassCard(containerColor = palette.surface, cornerRadius = 10.dp) {
                            if (commentaryModules.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onImportCommentary,
                                        shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Kommentar (.sqlite3) hinzufügen")
                                    }
                                }
                            } else if (filteredCommentaries.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "Kein Kommentar-Eintrag deckt ${ref.label} ab.",
                                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                                    )
                                    if (selectedCommentaryModuleFile != null && commentaries.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = { onSelectCommentaryModuleFile(null) },
                                            shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
                                        ) {
                                            Text("Alle Kommentare anzeigen (${commentaries.size})")
                                        }
                                    }
                                }
                            } else {
                                val groupedCommentaries = remember(filteredCommentaries) {
                                    filteredCommentaries.groupBy { it.moduleFileName.lowercase() }.values.toList()
                                }
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    groupedCommentaries.forEachIndexed { idx, entriesInMod ->
                                        val rowBg = palette.zebraRowBackground(idx, insideCard = true)
                                        val firstEntry = entriesInMod.first()
                                        val modKey = firstEntry.moduleFileName.lowercase()
                                        val activeIdx = (selectedCommentIdxByModule[modKey] ?: 0)
                                            .coerceIn(0, entriesInMod.lastIndex)
                                        val cm = entriesInMod[activeIdx]

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(rowBg)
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
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .horizontalScroll(rememberScrollState())
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(5.dp))
                                                            .background(palette.verseBg)
                                                            .border(0.6.dp, palette.accent.copy(alpha = 0.22f), RoundedCornerShape(5.dp))
                                                            .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                                    ) {
                                                        Text(
                                                            text = cm.moduleShortBadge,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                color = palette.verseText,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 10.sp
                                                            )
                                                        )
                                                    }
                                                    if (entriesInMod.size > 1) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            entriesInMod.forEachIndexed { tabIdx, _ ->
                                                                val isSelected = tabIdx == activeIdx
                                                                Box(modifier = Modifier.compactTouchEnvelope(24.dp)) {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .height(24.dp)
                                                                            .clip(RoundedCornerShape(5.dp))
                                                                            .background(
                                                                                if (isSelected) palette.accent
                                                                                else palette.surfaceFloating
                                                                            )
                                                                            .border(
                                                                                0.6.dp,
                                                                                if (isSelected) palette.accent else palette.border,
                                                                                RoundedCornerShape(5.dp)
                                                                            )
                                                                            .clickable { selectedCommentIdxByModule[modKey] = tabIdx }
                                                                            .padding(horizontal = 7.dp)
                                                                            .testTag("verse_commentary_mini_tab_${cm.moduleShortBadge}_${tabIdx + 1}"),
                                                                        contentAlignment = Alignment.Center
                                                                    ) {
                                                                        Text(
                                                                            text = "${tabIdx + 1}",
                                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                                color = if (isSelected) palette.pillDarkText else palette.text,
                                                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                                                fontSize = 10.5.sp
                                                                            )
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                if (selectedCommentaryModuleFile == null && commentaryModulesWithEntries.size > 1) {
                                                    Box(modifier = Modifier.compactTouchEnvelope(24.dp)) {
                                                        Box(
                                                            modifier = Modifier
                                                                .height(24.dp)
                                                                .clip(RoundedCornerShape(5.dp))
                                                                .background(palette.navActiveBg)
                                                                .clickable { onSelectCommentaryModuleFile(cm.moduleFileName) }
                                                                .padding(horizontal = 8.dp),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = "Fokus",
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    color = palette.accent,
                                                                    fontSize = 10.5.sp,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            MyBibleRichText(
                                                rawHtml = cm.rawHtml,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = readingFamily,
                                                    color = palette.text,
                                                    fontSize = (fontSizeSp - 1.2f).coerceAtLeast(13.5f).sp,
                                                    lineHeight = ((fontSizeSp - 1.2f).coerceAtLeast(13.5f) * 1.40f).sp
                                                ),
                                                defaultBookNumber = cm.bookNumber,
                                                onBibleRefClick = onBibleRefClick,
                                                onStrongClick = { code -> onStrongClick(code, null) },
                                                onDictionaryTopicClick = onDictionaryTopicClick
                                            )
                                        }
                                        if (idx < groupedCommentaries.lastIndex) {
                                            HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                VerseSubpageTab.STRONGS -> {
                    // Compact Strong's Dictionary Switcher / Compare Toolbar (matches Commentary toolbar)
                    if (strongPreviewEntries.size > 1) {
                        item(key = "verse_strongs_toolbar") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .compactTouchEnvelope(30.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(modifier = Modifier.compactTouchEnvelope(30.dp)) {
                                    val activeStrongBadge = remember(strongPreviewEntries, selectedStrongModuleFile) {
                                        val mod = selectedStrongModuleFile
                                        if (mod == null) "Alle (${strongPreviewEntries.size})"
                                        else strongPreviewEntries.firstOrNull { it.moduleFileName.equals(mod, true) }?.moduleShortBadge
                                            ?: "Alle (${strongPreviewEntries.size})"
                                    }
                                    Row(
                                        modifier = Modifier
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(palette.surfaceFloating)
                                            .border(0.8.dp, palette.border, RoundedCornerShape(7.dp))
                                            .clickable { strongModuleDropdownOpen = true }
                                            .padding(horizontal = 10.dp)
                                            .testTag("verse_strongs_module_dropdown"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = activeStrongBadge,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.accent
                                            ),
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = Icons.Outlined.KeyboardArrowDown,
                                            contentDescription = "Strong's-Wörterbuch wählen",
                                            tint = palette.accent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = strongModuleDropdownOpen,
                                        onDismissRequest = { strongModuleDropdownOpen = false },
                                        containerColor = palette.surfaceFloating
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Vergleich: Alle (${strongPreviewEntries.size})",
                                                    fontSize = 13.sp,
                                                    fontWeight = if (selectedStrongModuleFile == null) FontWeight.SemiBold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                selectedStrongModuleFile = null
                                                strongModuleDropdownOpen = false
                                            }
                                        )
                                        HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                        strongPreviewEntries.forEach { entry ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "${entry.moduleShortBadge} · ${entry.topic}",
                                                        fontSize = 13.sp,
                                                        fontWeight = if (selectedStrongModuleFile.equals(entry.moduleFileName, true)) FontWeight.SemiBold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    selectedStrongModuleFile = entry.moduleFileName
                                                    strongModuleDropdownOpen = false
                                                }
                                            )
                                        }
                                    }
                                }

                                selectedStrongCode?.let { activeCode ->
                                    Box(modifier = Modifier.compactTouchEnvelope(30.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .height(28.dp)
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(palette.navActiveBg)
                                                .clickable { onStrongClick(activeCode, selectedStrongModuleFile) }
                                                .padding(horizontal = 10.dp)
                                                .testTag("verse_strong_open_dict"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                                contentDescription = null,
                                                tint = palette.navActiveFg,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Wörterbuch",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = palette.navActiveFg
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Unified Zebra-Striped Expandable Strong's Word List
                    item(key = "verse_strongs_list") {
                        SanctuaryGlassCard(containerColor = palette.surface, cornerRadius = 10.dp) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                strongItems.forEachIndexed { idx, (word, code) ->
                                    val isExpanded = selectedStrongIndex == idx
                                    val rowBg = palette.zebraRowBackground(idx, insideCard = true)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(rowBg)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedStrongIndex = if (isExpanded) -1 else idx
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                                .testTag("verse_strong_chip_$code"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(modifier = Modifier.compactTouchEnvelope(24.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .height(24.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(if (isExpanded) palette.symbolBg else palette.verseBg)
                                                        .border(
                                                            width = 0.6.dp,
                                                            color = if (isExpanded) palette.symbolText.copy(alpha = 0.45f) else palette.accent.copy(alpha = 0.22f),
                                                            shape = RoundedCornerShape(6.dp)
                                                        )
                                                        .clickable { onStrongClick(code, selectedStrongModuleFile) }
                                                        .padding(horizontal = 7.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = code,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            color = if (isExpanded) palette.symbolText else palette.verseText,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 10.5.sp
                                                        ),
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                            Text(
                                                text = word.ifBlank { code },
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = LoraFontFamily,
                                                    fontWeight = if (isExpanded) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = palette.text,
                                                    fontSize = 14.5.sp
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                                contentDescription = if (isExpanded) "Einklappen" else "Ausklappen",
                                                tint = if (isExpanded) palette.accent else palette.muted,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = isExpanded,
                                            enter = expandVertically() + fadeIn(),
                                            exit = shrinkVertically() + fadeOut()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(palette.bg.copy(alpha = 0.55f))
                                            ) {
                                                HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                                if (filteredStrongEntries.isNotEmpty()) {
                                                    filteredStrongEntries.forEachIndexed { eIdx, entry ->
                                                        Column(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .background(palette.zebraRowBackground(eIdx, insideCard = true))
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
                                                                                color = palette.verseText,
                                                                                fontWeight = FontWeight.Bold,
                                                                                fontSize = 10.sp
                                                                            )
                                                                        )
                                                                    }
                                                                    Text(
                                                                        text = entry.topic,
                                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                                            color = palette.muted,
                                                                            fontWeight = FontWeight.Medium,
                                                                            fontSize = 11.sp
                                                                        )
                                                                    )
                                                                }
                                                                Box(modifier = Modifier.compactTouchEnvelope(24.dp)) {
                                                                    Row(
                                                                        modifier = Modifier
                                                                            .height(24.dp)
                                                                            .clip(RoundedCornerShape(5.dp))
                                                                            .background(palette.navActiveBg)
                                                                            .clickable { onStrongClick(code, entry.moduleFileName) }
                                                                            .padding(horizontal = 8.dp),
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                                                            contentDescription = null,
                                                                            tint = palette.navActiveFg,
                                                                            modifier = Modifier.size(12.dp)
                                                                        )
                                                                        Text(
                                                                            text = "Wörterbuch",
                                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                                color = palette.navActiveFg,
                                                                                fontWeight = FontWeight.SemiBold,
                                                                                fontSize = 10.5.sp
                                                                            )
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                            DictionaryLexicalMetaBlock(
                                                                entry = entry,
                                                                modifier = Modifier.fillMaxWidth()
                                                            )
                                                            if (entry.rawHtml.isNotBlank()) {
                                                                MyBibleRichText(
                                                                    rawHtml = entry.rawHtml,
                                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                                        fontFamily = readingFamily,
                                                                        color = palette.text,
                                                                        fontSize = (fontSizeSp - 1.2f).coerceAtLeast(13.5f).sp,
                                                                        lineHeight = ((fontSizeSp - 1.2f).coerceAtLeast(13.5f) * 1.40f).sp
                                                                    ),
                                                                    defaultBookNumber = if (entry.topic.startsWith("H", ignoreCase = true)) 10 else 470,
                                                                    onBibleRefClick = onBibleRefClick,
                                                                    onStrongClick = { targetCode -> onStrongClick(targetCode, entry.moduleFileName) },
                                                                    onDictionaryTopicClick = onDictionaryTopicClick
                                                                )
                                                            }
                                                        }
                                                        if (eIdx < filteredStrongEntries.lastIndex) {
                                                            HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                                        }
                                                    }
                                                } else if (isLoadingStrong || !strongLoadedCode.equals(code, ignoreCase = true)) {
                                                    Text(
                                                        text = "Lade $code…",
                                                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                                    )
                                                } else if (!hasStrongsDictionaries) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 9.dp, vertical = 6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Text(
                                                            text = "Noch kein Strong's-Wörterbuch im Ordner „Wörterbücher“ installiert.",
                                                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                                                        )
                                                        OutlinedButton(
                                                            onClick = onImportDictionary,
                                                            shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
                                                        ) {
                                                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(5.dp))
                                                            Text("Wörterbuch (.sqlite3) hinzufügen")
                                                        }
                                                    }
                                                } else {
                                                    Text(
                                                        text = "Kein Eintrag für $code in den installierten Strong's-Wörterbüchern gefunden.",
                                                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (idx < strongItems.lastIndex) {
                                        HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                    }
                                }
                            }
                        }
                    }
                }

                VerseSubpageTab.CONTEXT -> {
                    item(key = "verse_context_radius_bar") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .compactTouchEnvelope(30.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Umfeld:",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = palette.muted,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp
                                )
                            )
                            val radiusOptions = listOf(
                                3 to "±3",
                                5 to "±5",
                                10 to "±10",
                                Int.MAX_VALUE to "Kapitel"
                            )
                            radiusOptions.forEach { (rad, label) ->
                                val selected = contextRadius == rad
                                Box(modifier = Modifier.compactTouchEnvelope(28.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(if (selected) palette.navActiveBg else palette.surfaceFloating)
                                            .border(
                                                0.7.dp,
                                                if (selected) palette.accent else palette.border,
                                                RoundedCornerShape(7.dp)
                                            )
                                            .clickable { contextRadius = rad }
                                            .padding(horizontal = 10.dp)
                                            .testTag("verse_context_radius_$rad"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (selected) palette.accent else palette.text,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 11.5.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "verse_context_list") {
                        val centerVerse = ref.verseStart ?: verseLine.verse
                        val contextVerses = remember(chapterVerses, centerVerse, contextRadius) {
                            if (contextRadius == Int.MAX_VALUE) chapterVerses
                            else chapterVerses.filter { v ->
                                v.verse in (centerVerse - contextRadius)..(centerVerse + contextRadius)
                            }
                        }
                        SanctuaryGlassCard(containerColor = palette.surface, cornerRadius = 10.dp) {
                            if (contextVerses.isEmpty()) {
                                Text(
                                    text = "Kein Kapitelkontext geladen.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                                    modifier = Modifier.padding(12.dp)
                                )
                            } else {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    contextVerses.forEachIndexed { idx, ctxVerse ->
                                        val isCurrent = ctxVerse.verse == centerVerse
                                        val rowBg = if (isCurrent) {
                                            palette.navActiveBg.copy(alpha = 0.7f)
                                        } else {
                                            palette.zebraRowBackground(idx, insideCard = true)
                                        }
                                        val lineAnnotated = remember(ctxVerse, palette, fontSizeSp, isCurrent) {
                                            val supSize = (fontSizeSp * 0.64f).coerceIn(10f, 15f).sp
                                            buildAnnotatedString {
                                                withStyle(
                                                    SpanStyle(
                                                        color = if (isCurrent) palette.accent else palette.verseText,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = supSize,
                                                        baselineShift = BaselineShift.Superscript
                                                    )
                                                ) {
                                                    append("${ctxVerse.verse}")
                                                }
                                                append("\u00A0")
                                                append(ctxVerse.text)
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(rowBg)
                                                .clickable(enabled = !isCurrent) { onJumpToVerse(ctxVerse.verse) }
                                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                                .testTag("verse_context_row_${ctxVerse.verse}"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = lineAnnotated,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = readingFamily,
                                                    color = palette.text,
                                                    fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Normal,
                                                    fontSize = (fontSizeSp - 1.0f).coerceAtLeast(13.5f).sp,
                                                    lineHeight = ((fontSizeSp - 1.0f).coerceAtLeast(13.5f) * 1.40f).sp
                                                )
                                            )
                                        }
                                        if (idx < contextVerses.lastIndex) {
                                            HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                VerseSubpageTab.AI -> {
                    item(key = "verse_ai_study_content") {
                        VerseAiStudyTabContent(
                            ref = ref,
                            verseText = verseLine.text,
                            translationBadge = activeModule.shortBadge,
                            aiSettings = aiSettings,
                            isApiKeyConfigured = isAiApiKeyConfigured,
                            onStreamVerseAi = onStreamVerseAi,
                            onSaveAsBibleNote = onSaveAiBibleNote,
                            onCopyText = onCopy,
                            onBibleRefClick = onBibleRefClick
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tight Parallel 2-Translation Split View (inline short-name pickers + integrated Swap icon).
 */
@Composable
internal fun BibleParallelSubpage(
    activeModule: SqliteBibleModule,
    secondaryModule: SqliteBibleModule?,
    allModules: List<SqliteBibleModule>,
    primaryVerses: List<BibleVerseLine>,
    secondaryVerses: List<BibleVerseLine>,
    readingFamily: FontFamily,
    fontSizeSp: Float,
    onSelectPrimary: (String) -> Unit,
    onSelectSecondary: (String) -> Unit,
    onSwapModules: () -> Unit,
    onImportSqliteBible: () -> Unit,
    onTapVerse: (Int) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val hairline = palette.border.copy(alpha = 0.65f)
    var showPickerA by remember { mutableStateOf(false) }
    var showPickerB by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Translation Pane
        SanctuaryGlassCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            cornerRadius = 10.dp,
            containerColor = palette.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .compactTouchEnvelope(32.dp)
                        .padding(start = 10.dp, end = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.compactTouchEnvelope(28.dp)) {
                        Row(
                            modifier = Modifier
                                .height(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .clickable { showPickerA = true }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = activeModule.shortBadge,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = palette.accent,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = "Erste Übersetzung wählen",
                                tint = palette.accent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        BibleShortNameModuleDropdown(
                            expanded = showPickerA,
                            modules = allModules,
                            activeFileName = activeModule.fileName,
                            onDismiss = { showPickerA = false },
                            onSelect = onSelectPrimary
                        )
                    }

                    Box(modifier = Modifier.compactTouchEnvelope(28.dp)) {
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.SwapVert,
                            contentDescription = "Übersetzungen tauschen",
                            standalone = false,
                            size = 28.dp,
                            iconSize = 16.dp,
                            enabled = secondaryModule != null,
                            tint = palette.muted,
                            onClick = onSwapModules,
                            modifier = Modifier.testTag("bible_parallel_swap")
                        )
                    }
                }
                HorizontalDivider(color = hairline, thickness = 0.5.dp)
                ParallelVerseList(
                    verses = primaryVerses,
                    readingFamily = readingFamily,
                    fontSizeSp = (fontSizeSp - 1.2f).coerceAtLeast(13.5f),
                    onTapVerse = onTapVerse
                )
            }
        }

        // Bottom Translation Pane
        SanctuaryGlassCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            cornerRadius = 10.dp,
            containerColor = palette.surface
        ) {
            if (secondaryModule == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Zweite .sqlite3-Bibel fehlt",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = LoraFontFamily,
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onImportSqliteBible,
                        shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(".sqlite3 hinzufügen")
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .compactTouchEnvelope(32.dp)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.compactTouchEnvelope(28.dp)) {
                            Row(
                                modifier = Modifier
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { showPickerB = true }
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = secondaryModule.shortBadge,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = palette.text,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Zweite Übersetzung wählen",
                                    tint = palette.muted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            BibleShortNameModuleDropdown(
                                expanded = showPickerB,
                                modules = allModules,
                                activeFileName = secondaryModule.fileName,
                                onDismiss = { showPickerB = false },
                                onSelect = onSelectSecondary
                            )
                        }
                    }
                    HorizontalDivider(color = hairline, thickness = 0.5.dp)
                    ParallelVerseList(
                        verses = secondaryVerses,
                        readingFamily = readingFamily,
                        fontSizeSp = (fontSizeSp - 1.2f).coerceAtLeast(13.5f),
                        onTapVerse = onTapVerse
                    )
                }
            }
        }
    }
}

@Composable
private fun ParallelVerseList(
    verses: List<BibleVerseLine>,
    readingFamily: FontFamily,
    fontSizeSp: Float,
    onTapVerse: (Int) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 3.dp)
    ) {
        itemsIndexed(verses, key = { idx, line -> "pv_${idx}_${line.verse}" }) { idx, line ->
            val annotated = remember(line, palette, fontSizeSp) {
                val supSize = (fontSizeSp * 0.66f).coerceIn(10f, 14f).sp
                buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = palette.verseText,
                            fontWeight = FontWeight.Bold,
                            fontSize = supSize,
                            baselineShift = BaselineShift.Superscript
                        )
                    ) {
                        append("${line.verse}")
                    }
                    append("\u00A0")
                    append(line.text)
                }
            }
            Text(
                text = annotated,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = readingFamily,
                    color = palette.text,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * 1.40f).sp
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.zebraRowBackground(idx, insideCard = true))
                    .clickable { onTapVerse(line.verse) }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Compact Books Picker Subpage (opened from Bibelbuch breadcrumb segment).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BibleBooksSubpage(
    currentBook: String,
    availableBookNumbers: Set<Int>,
    onSelectBook: (String) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var testamentFilter by remember { mutableStateOf("all") }
    var bookQuery by remember { mutableStateOf("") }

    val filteredBooks = remember(testamentFilter, bookQuery, availableBookNumbers) {
        BibleParser.BOOKS.filter { info ->
            if (availableBookNumbers.isNotEmpty() && info.myBibleNumber !in availableBookNumbers) return@filter false
            if (testamentFilter != "all" && info.testament != testamentFilter) return@filter false
            if (bookQuery.isNotBlank()) {
                val q = bookQuery.trim()
                val match = info.shortName.contains(q, true) ||
                    info.name.contains(q, true) ||
                    info.aliases.any { it.contains(q, true) }
                if (!match) return@filter false
            }
            true
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("bible_books_subpage"),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = navBarBottom + 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "books_controls") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SanctuaryGlassPill(containerColor = palette.surfaceFloating, compact = true) {
                    SanctuaryPillTabItem(
                        label = "Alle",
                        selected = testamentFilter == "all",
                        onClick = { testamentFilter = "all" }
                    )
                    SanctuaryPillTabItem(
                        label = "AT",
                        selected = testamentFilter == "at",
                        onClick = { testamentFilter = "at" }
                    )
                    SanctuaryPillTabItem(
                        label = "NT",
                        selected = testamentFilter == "nt",
                        onClick = { testamentFilter = "nt" }
                    )
                }
                SanctuaryCompactInput(
                    value = bookQuery,
                    onValueChange = { bookQuery = it },
                    leadingIcon = Icons.Outlined.Search,
                    placeholder = "Buch …",
                    clearable = true,
                    modifier = Modifier.weight(1f).compactTouchEnvelope(38.dp)
                )
            }
        }

        item(key = "books_grid") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                maxItemsInEachRow = 2
            ) {
                filteredBooks.forEach { book ->
                    val isCurrent = book.name == currentBook
                    val shape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(0.488f)
                            .clip(shape)
                            .background(if (isCurrent) palette.navActiveBg else palette.surface)
                            .border(
                                1.dp,
                                if (isCurrent) palette.accent.copy(alpha = 0.35f) else palette.border,
                                shape
                            )
                            .clickable { onSelectBook(book.name) }
                            .padding(horizontal = 11.dp, vertical = 8.dp)
                            .testTag("bible_reader_book_${book.index}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent)
                                    )
                                }
                                Text(
                                    text = book.shortName,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (isCurrent) palette.navActiveFg else palette.text,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = "${book.name} · ${book.maxChapter}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = palette.muted,
                                    fontSize = 11.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact Chapters Grid Subpage (opened from Kapitel breadcrumb segment).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BibleChaptersSubpage(
    chapters: List<Int>,
    currentChapter: Int,
    onSelectChapter: (Int) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("bible_chapters_subpage"),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = navBarBottom + 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "chapters_grid") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chapters.forEach { ch ->
                    val isCurrent = ch == currentChapter
                    val tileShape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(tileShape)
                            .background(if (isCurrent) palette.accent else palette.surface)
                            .border(
                                1.dp,
                                if (isCurrent) palette.accent else palette.border,
                                tileShape
                            )
                            .clickable { onSelectChapter(ch) }
                            .testTag("bible_chapter_tile_$ch"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$ch",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (isCurrent) palette.pillDarkText else palette.text,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact Versnr Grid Subpage (opened from Versnr breadcrumb segment).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BibleVersesPickerSubpage(
    verses: List<BibleVerseLine>,
    selectedVerse: Int?,
    verseLinkCounts: Map<Int, Int>,
    onSelectVerse: (Int) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("bible_verses_subpage"),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = navBarBottom + 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (verses.isEmpty()) {
            item(key = "no_verses") {
                Text(
                    text = "Keine Verse in diesem Kapitel gefunden.",
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                )
            }
        } else {
            item(key = "verses_grid") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    verses.forEach { line ->
                        val isCurrent = line.verse == selectedVerse
                        val hasLinks = (verseLinkCounts[line.verse] ?: 0) > 0
                        val tileShape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(tileShape)
                                .background(if (isCurrent) palette.accent else palette.surface)
                                .border(
                                    1.dp,
                                    when {
                                        isCurrent -> palette.accent
                                        hasLinks -> palette.accent.copy(alpha = 0.45f)
                                        else -> palette.border
                                    },
                                    tileShape
                                )
                                .clickable { onSelectVerse(line.verse) }
                                .testTag("bible_verse_tile_${line.verse}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "${line.verse}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (isCurrent) palette.pillDarkText else palette.text,
                                        fontWeight = if (isCurrent || hasLinks) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                                if (hasLinks) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(if (isCurrent) palette.pillDarkText else palette.accent)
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

@Composable
internal fun BibleReaderEmptyState(
    hasFolderSync: Boolean,
    onBack: () -> Unit,
    onImportSqliteBible: () -> Unit,
    onSyncBibleFolder: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SanctuaryPageHeader(
            title = "Bibelreader",
            subtitle = "Ordner „Bibel“ (.sqlite3)"
        )

        SanctuaryUnifiedActionBar(
            onBack = onBack,
            backTestTag = "bible_reader_empty_back"
        ) {
            SanctuaryGlassPill(containerColor = palette.surface) {
                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.Add,
                    contentDescription = ".sqlite3-Bibel hinzufügen",
                    standalone = false,
                    onClick = onImportSqliteBible
                )
                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.Sync,
                    contentDescription = "Ordner Bibel prüfen",
                    standalone = false,
                    onClick = onSyncBibleFolder
                )
            }
        }

        SanctuaryGlassCard(containerColor = palette.surface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = "Noch keine SQLite3-Bibel im Ordner „Bibel“",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = LoraFontFamily,
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = if (hasFolderSync) {
                        "Lege .sqlite3-Bibeln in den Sync-Unterordner „Bibel“ oder füge hier eine Datei hinzu."
                    } else {
                        "Füge MyBible .sqlite3-Dateien hinzu, um Kapitel, Parallelansicht und Versvergleich zu nutzen."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = palette.muted,
                        lineHeight = 18.sp
                    )
                )
                Button(
                    onClick = onImportSqliteBible,
                    shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.pillDarkText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bible_empty_import_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(".sqlite3-Bibel hinzufügen")
                }
                OutlinedButton(
                    onClick = onSyncBibleFolder,
                    shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ordner „Bibel“ prüfen")
                }
            }
        }
    }
}
