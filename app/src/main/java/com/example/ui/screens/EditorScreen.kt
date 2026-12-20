package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AttachmentStorageManager
import com.example.data.BibleRef
import com.example.data.BibleVerseLine
import com.example.data.CollectionItem
import com.example.data.DomainType
import com.example.data.EntryAttachment
import com.example.data.EntryStatus
import com.example.data.EntryTitleDefaults
import com.example.data.JournalEntry
import com.example.data.NoteScopeType
import com.example.data.PersonItem
import com.example.domain.BibleParser
import com.example.domain.MarkdownBlock
import com.example.domain.MarkdownParser
import com.example.domain.PersonMatcher
import com.example.ui.components.AttachmentAddBar
import com.example.ui.components.AttachmentCardItem
import com.example.ui.components.AttachmentViewerHost
import com.example.ui.components.AttachmentsEmptyStateCard
import com.example.ui.components.JournalCollectionEditDialog
import com.example.ui.components.PersonInsertSheet
import com.example.ui.components.SanctuaryCard
import com.example.ui.components.SanctuaryCompactInput
import com.example.ui.components.SanctuaryDropdown
import com.example.ui.components.SanctuaryDropdownOption
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.StatusPill
import com.example.ui.components.VerseInsertSheet
import com.example.ui.components.rememberAttachmentStorage
import com.example.ui.components.rememberAttachmentViewerState
import com.example.ui.components.sanctuaryMarkdownBlocks
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.parseHexColor
import com.example.ui.theme.rememberTonalPressColor
import com.example.ui.theme.resolveHeadingFontFamily
import com.example.ui.theme.resolveReadingFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    existingEntry: JournalEntry?,
    initialDomain: DomainType,
    initialRef: BibleRef?,
    initialCollectionId: String?,
    initialTitle: String? = null,
    initialContent: String? = null,
    collections: List<CollectionItem>,
    people: List<PersonItem>,
    attachments: List<EntryAttachment> = emptyList(),
    translation: String,
    lookupBible: suspend (BibleRef) -> List<BibleVerseLine>,
    onBack: () -> Unit,
    onSave: (JournalEntry) -> Unit,
    onCreateCollection: (CollectionItem) -> Unit = {},
    onPickImagesVideos: (entryId: String, domain: DomainType, date: String) -> Unit = { _, _, _ -> },
    onPickAudio: (entryId: String, domain: DomainType, date: String) -> Unit = { _, _, _ -> },
    onAttachLocalAudio: (entryId: String, domain: DomainType, date: String, file: java.io.File) -> Unit = { _, _, _, _ -> },
    onPickPdf: (entryId: String, domain: DomainType, date: String) -> Unit = { _, _, _ -> },
    onPickAnyFiles: (entryId: String, domain: DomainType, date: String) -> Unit = { _, _, _ -> },
    onExportAttachment: (EntryAttachment) -> Unit = {},
    onRenameAttachment: (EntryAttachment, String) -> Unit = { _, _ -> },
    onDeleteAttachment: (EntryAttachment) -> Unit = {},
    onDiscardUnsavedAttachments: (String) -> Unit = {}
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    val context = LocalContext.current
    val attachmentStorage = rememberAttachmentStorage()
    val viewerState = rememberAttachmentViewerState()
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val compactTimestamp = remember { SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) }
    val stableEntryId = remember(existingEntry?.id) {
        existingEntry?.id ?: "e-${System.currentTimeMillis()}"
    }
    val entryAttachments = remember(attachments, stableEntryId) {
        attachments.filter { it.entryId == stableEntryId }
    }

    var domain by remember(existingEntry?.id, initialDomain) {
        mutableStateOf(existingEntry?.domain ?: initialDomain)
    }
    var status by remember(existingEntry?.id, initialDomain) {
        mutableStateOf(existingEntry?.status ?: EntryStatus.defaultForDomain(initialDomain))
    }
    var pinned by remember(existingEntry?.id) { mutableStateOf(existingEntry?.pinned ?: false) }
    var date by remember(existingEntry?.id) { mutableStateOf(existingEntry?.date?.ifBlank { today } ?: today) }
    var title by remember(existingEntry?.id, initialDomain, initialTitle) {
        mutableStateOf(
            existingEntry?.title
                ?: initialTitle?.takeIf { it.isNotBlank() }
                ?: EntryTitleDefaults.defaultTitleFor(initialDomain, today, compactTimestamp)
        )
    }
    var targetMinutesStr by remember(existingEntry?.id) {
        mutableStateOf(existingEntry?.targetMinutes?.takeIf { it > 0 }?.toString() ?: "")
    }
    var noteType by remember(existingEntry?.id) {
        mutableStateOf(
            existingEntry?.noteType ?: when {
                initialRef?.verseStart != null -> NoteScopeType.VERSE
                initialRef?.chapter != null -> NoteScopeType.CHAPTER
                initialRef != null -> NoteScopeType.BOOK
                else -> NoteScopeType.GENERAL
            }
        )
    }
    var bibleRefInput by remember(existingEntry?.id) {
        mutableStateOf(
            if (existingEntry != null) {
                BibleParser.formatDisplayRef(existingEntry.bibleRef, existingEntry.primaryText)
            } else {
                initialRef?.label ?: ""
            }
        )
    }
    var selectedCollectionId by remember(existingEntry?.id) {
        val initDom = existingEntry?.domain ?: initialDomain
        mutableStateOf(
            if (initDom == DomainType.JOURNAL || initDom == DomainType.EBOOK) {
                existingEntry?.collectionId ?: initialCollectionId
            } else null
        )
    }
    var author by remember(existingEntry?.id) {
        mutableStateOf(
            if ((existingEntry?.domain ?: initialDomain) == DomainType.EBOOK) {
                existingEntry?.subtitle ?: ""
            } else ""
        )
    }
    var content by remember(existingEntry?.id, initialContent) {
        mutableStateOf(existingEntry?.content ?: initialContent.orEmpty())
    }

    var editorTab by remember { mutableStateOf("write") } // write, preview, links
    var showVerseSheet by remember { mutableStateOf(false) }
    var showPersonSheet by remember { mutableStateOf(false) }
    var showCreateJournalDialog by remember { mutableStateOf(false) }
    var showCreateEbookFolderDialog by remember { mutableStateOf(false) }

    val allowsBibleRef = domain == DomainType.BIBELNOTIZ || domain == DomainType.GESICHT || domain == DomainType.EINDRUCK
    val parsedScope = remember(domain, bibleRefInput) {
        if (!allowsBibleRef) null
        else BibleParser.parseSingleRef(bibleRefInput)
    }

    val journalCollections = remember(collections) {
        collections.filter { it.isJournal }.sortedBy { it.name.lowercase() }
    }
    val ebookFolders = remember(collections) {
        collections.filter { it.isEbookFolder }.sortedBy { it.name.lowercase() }
    }

    val draftEntry = remember(
        stableEntryId, existingEntry, domain, status, pinned, date, title, author,
        bibleRefInput, targetMinutesStr, noteType, parsedScope,
        selectedCollectionId, content
    ) {
        val domainStatuses = EntryStatus.forDomain(domain)
        val effectiveStatus = if (domainStatuses.isEmpty()) EntryStatus.defaultForDomain(domain)
        else if (status in domainStatuses) status else EntryStatus.defaultForDomain(domain)
        JournalEntry(
            id = stableEntryId,
            domain = domain,
            status = effectiveStatus,
            pinned = pinned,
            date = date.trim().ifBlank { today },
            timeOfDay = "",
            title = title.trim(),
            subtitle = if (domain == DomainType.EBOOK) author.trim() else "",
            essence = "",
            primaryText = if (allowsBibleRef) {
                val trimmedRef = bibleRefInput.trim()
                if (trimmedRef.isNotBlank() && parsedScope != null) {
                    BibleParser.formatDisplayRef(parsedScope, trimmedRef)
                } else {
                    trimmedRef
                }
            } else "",
            targetMinutes = if (domain == DomainType.PREDIGT) (targetMinutesStr.trim().toIntOrNull() ?: 0) else 0,
            collectionId = if (domain == DomainType.JOURNAL || domain == DomainType.EBOOK) selectedCollectionId else null,
            noteType = if (domain == DomainType.BIBELNOTIZ) noteType else NoteScopeType.GENERAL,
            bibleRef = if (allowsBibleRef) parsedScope else null,
            symbols = emptyList(),
            tags = emptyList(),
            events = emptyList(),
            content = content,
            created = existingEntry?.created ?: "",
            updated = existingEntry?.updated ?: ""
        )
    }

    var liveRefs by remember { mutableStateOf<List<BibleRef>>(emptyList()) }
    var livePeople by remember { mutableStateOf<List<PersonItem>>(emptyList()) }
    var linksEvaluated by remember(existingEntry?.id) { mutableStateOf(false) }
    val isLargeDraft = content.length > 16_000
    LaunchedEffect(draftEntry, people, editorTab, isLargeDraft) {
        if (isLargeDraft && editorTab != "links") return@LaunchedEffect
        if (editorTab != "links") {
            delay(650)
        }
        val (refs, ppl) = withContext(Dispatchers.Default) {
            BibleParser.getEntryAllRefs(draftEntry) to PersonMatcher.extractEntryPeople(draftEntry, people)
        }
        liveRefs = refs
        livePeople = ppl
        linksEvaluated = true
    }

    val canSave = title.isNotBlank() || content.isNotBlank() || entryAttachments.isNotEmpty()
    val handleBack: () -> Unit = {
        if (existingEntry == null && entryAttachments.isNotEmpty()) {
            onDiscardUnsavedAttachments(stableEntryId)
        }
        onBack()
    }
    BackHandler(enabled = existingEntry == null && entryAttachments.isNotEmpty()) {
        handleBack()
    }
    val triggerSave: () -> Unit = {
        // Full-Markdown: Der erste H1 im Notizfeld ist der Titel.
        val h1Title = com.example.domain.MarkdownTitles.firstH1(content)
        val finalTitle = h1Title
            ?: title.trim().ifBlank {
                content.lines().firstOrNull { it.isNotBlank() }
                    ?.removePrefix("#")?.trim()?.take(60)
                    ?: entryAttachments.firstOrNull()?.fileName?.substringBeforeLast('.')?.take(60)
                    ?: "Neuer Eintrag"
            }
        onSave(draftEntry.copy(title = finalTitle))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom))
            .padding(start = 0.dp, end = 0.dp, top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Standalone left-aligned page title
        SanctuaryPageHeader(
            title = if (existingEntry == null) "Neuer Eintrag" else "Bearbeiten"
        )

        // Unified horizontal action & tab bar with grouped pills
        SanctuaryUnifiedActionBar(
            onBack = handleBack,
            backTestTag = "editor_back_button",
            scrollableCenter = true
        ) {
            // Group 1: Editor Mode Tabs
            SanctuaryGlassPill(containerColor = palette.surfaceFloating) {
                SanctuaryPillTabItem(
                    label = "Schreiben",
                    icon = Icons.Outlined.Edit,
                    iconOnly = true,
                    selected = editorTab == "write",
                    onClick = { editorTab = "write" }
                )
                SanctuaryPillTabItem(
                    label = "Vorschau",
                    icon = Icons.Outlined.Visibility,
                    iconOnly = true,
                    selected = editorTab == "preview",
                    onClick = { editorTab = "preview" }
                )
                SanctuaryPillTabItem(
                    label = "Anhänge",
                    icon = Icons.Outlined.AttachFile,
                    iconOnly = true,
                    count = entryAttachments.size,
                    showZeroCount = true,
                    selected = editorTab == "attachments",
                    onClick = { editorTab = "attachments" },
                    modifier = Modifier.testTag("editor_tab_attachments")
                )
                SanctuaryPillTabItem(
                    label = "Erkannte Bezüge",
                    icon = Icons.Outlined.Link,
                    iconOnly = true,
                    count = if (!isLargeDraft || linksEvaluated) liveRefs.size + livePeople.size else null,
                    showZeroCount = true,
                    selected = editorTab == "links",
                    onClick = { editorTab = "links" }
                )
            }

            // Group 2: Pin & Save Actions
            SanctuaryGlassPill(containerColor = palette.surface) {
                SanctuaryGlassIconButton(
                    icon = if (pinned) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                    contentDescription = "Anheften",
                    onClick = { pinned = !pinned },
                    active = pinned,
                    tint = if (pinned) palette.star else palette.text,
                    size = 34.dp,
                    iconSize = 17.dp,
                    standalone = false
                )
                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.Check,
                    contentDescription = "Speichern",
                    onClick = triggerSave,
                    active = canSave,
                    tint = if (canSave) palette.accent else palette.muted.copy(alpha = 0.4f),
                    size = 34.dp,
                    iconSize = 18.dp,
                    standalone = false,
                    enabled = canSave,
                    modifier = Modifier.testTag("editor_save_button")
                )
            }
        }

        when (editorTab) {
            "write" -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Compact Single-Line Metadata Card
                    SanctuaryCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val domainStatuses = EntryStatus.forDomain(domain)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SanctuaryDropdown(
                                    label = "Bereich",
                                    selected = domain,
                                    options = DomainType.entries.map { d ->
                                        SanctuaryDropdownOption(
                                            value = d,
                                            label = d.label,
                                            dotColor = palette.domainColors(d).bar
                                        )
                                    },
                                    onSelect = { d ->
                                        if (existingEntry == null || EntryTitleDefaults.isAutoGeneratedTitle(title)) {
                                            title = EntryTitleDefaults.titleWhenSwitchingDomain(
                                                currentTitle = title,
                                                targetDomain = d,
                                                dateIso = date.ifBlank { today },
                                                compactTimestamp = compactTimestamp
                                            )
                                        }
                                        if (d != domain) {
                                            selectedCollectionId = null
                                        }
                                        domain = d
                                        val valid = EntryStatus.forDomain(d)
                                        if (status !in valid) status = EntryStatus.defaultForDomain(d)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("editor_domain_dropdown")
                                )

                                if (domainStatuses.isNotEmpty()) {
                                    SanctuaryDropdown(
                                        label = "Status",
                                        selected = status,
                                        options = domainStatuses.map { st ->
                                            SanctuaryDropdownOption(
                                                value = st,
                                                label = st.label,
                                                dotColor = palette.statusColors(st).second
                                            )
                                        },
                                        onSelect = { status = it },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("editor_status_dropdown")
                                    )
                                } else if (domain == DomainType.BIBELNOTIZ) {
                                    SanctuaryDropdown(
                                        label = "Ebene",
                                        selected = noteType,
                                        options = NoteScopeType.entries.map { nt ->
                                            SanctuaryDropdownOption(
                                                value = nt,
                                                label = nt.label,
                                                dotColor = palette.verseText
                                            )
                                        },
                                        onSelect = { noteType = it },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("editor_notetype_dropdown")
                                    )
                                } else if (domain == DomainType.JOURNAL) {
                                    SanctuaryDropdown(
                                        label = "Journal",
                                        selected = selectedCollectionId,
                                        options = buildList {
                                            add(
                                                SanctuaryDropdownOption(
                                                    value = null,
                                                    label = "Ohne Zuordnung",
                                                    dotColor = palette.muted
                                                )
                                            )
                                            journalCollections.forEach { col ->
                                                add(
                                                    SanctuaryDropdownOption(
                                                        value = col.id,
                                                        label = col.name,
                                                        dotColor = parseHexColor(col.color, palette.accent)
                                                    )
                                                )
                                            }
                                        },
                                        onSelect = { selectedCollectionId = it },
                                        actionLabel = "Neues Unter-Journal",
                                        onActionClick = { showCreateJournalDialog = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("editor_journal_dropdown")
                                    )
                                } else if (domain == DomainType.EBOOK) {
                                    SanctuaryDropdown(
                                        label = "Ordner",
                                        selected = selectedCollectionId,
                                        options = buildList {
                                            add(
                                                SanctuaryDropdownOption(
                                                    value = null,
                                                    label = "Ohne Ordner",
                                                    dotColor = palette.muted
                                                )
                                            )
                                            ebookFolders.forEach { col ->
                                                add(
                                                    SanctuaryDropdownOption(
                                                        value = col.id,
                                                        label = col.name,
                                                        dotColor = parseHexColor(col.color, palette.accent)
                                                    )
                                                )
                                            }
                                        },
                                        onSelect = { selectedCollectionId = it },
                                        actionLabel = "Neuer eBook-Ordner",
                                        onActionClick = { showCreateEbookFolderDialog = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("editor_ebook_folder_dropdown")
                                    )
                                }
                            }

                            val showDateField = !EntryTitleDefaults.hidesDateField(domain)
                            if (showDateField || domain == DomainType.PREDIGT) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (showDateField) {
                                        SanctuaryCompactInput(
                                            value = date,
                                            onValueChange = { date = it },
                                            inlineLabel = "Datum:",
                                            placeholder = "JJJJ-MM-TT",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (domain == DomainType.PREDIGT) {
                                        SanctuaryCompactInput(
                                            value = targetMinutesStr,
                                            onValueChange = { targetMinutesStr = it.filter(Char::isDigit) },
                                            inlineLabel = "Min:",
                                            placeholder = "30",
                                            keyboardType = KeyboardType.Number,
                                            modifier = Modifier.weight(0.7f)
                                        )
                                    }
                                }
                            }

                            if (domain == DomainType.EBOOK) {
                                SanctuaryCompactInput(
                                    value = author,
                                    onValueChange = { author = it },
                                    inlineLabel = "Autor:",
                                    placeholder = "z. B. C. H. Spurgeon, Dietrich Bonhoeffer…",
                                    clearable = true,
                                    testTag = "editor_ebook_author_input"
                                )
                            }

                            if (allowsBibleRef) {
                                SanctuaryCompactInput(
                                    value = bibleRefInput,
                                    onValueChange = { bibleRefInput = it },
                                    inlineLabel = if (domain == DomainType.BIBELNOTIZ) "Stelle:" else "Anker:",
                                    placeholder = if (domain == DomainType.BIBELNOTIZ) {
                                        "z. B. Joh 3,16 oder Röm 8"
                                    } else {
                                        "optional, z. B. Jes 6,1"
                                    }
                                )
                            }
                        }
                    }

                    // Markdown Toolbar + Borderless Tonal Editor Body
                    val editorReadingFont = remember(display.readingFont, display.customFontId, display.customFonts) {
                        resolveReadingFontFamily(context, display)
                    }
                    SanctuaryCard(cornerRadius = 11.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SanctuaryGlassPill(
                                horizontalPadding = 6.dp,
                                verticalPadding = 4.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MdToolChip("H1") { content = appendSnippet(content, "\n# ") }
                                    MdToolChip("H2") { content = appendSnippet(content, "\n## ") }
                                    MdIconToolChip(Icons.Outlined.FormatBold, "Fett") { content = appendSnippet(content, "**Text**") }
                                    MdIconToolChip(Icons.Outlined.FormatItalic, "Kursiv") { content = appendSnippet(content, "*Text*") }
                                    MdIconToolChip(Icons.AutoMirrored.Outlined.FormatListBulleted, "Liste") { content = appendSnippet(content, "\n- ") }
                                    MdIconToolChip(Icons.Outlined.CheckBox, "Checkliste") { content = appendSnippet(content, "\n- [ ] ") }
                                    MdIconToolChip(Icons.Outlined.FormatQuote, "Zitat") { content = appendSnippet(content, "\n> ") }
                                    MdIconToolChip(Icons.Outlined.TableChart, "Tabelle") {
                                        content = appendSnippet(
                                            content,
                                            "\n| Spalte 1 | Spalte 2 |\n| --- | --- |\n| Wert A | Wert B |\n"
                                        )
                                    }
                                    MdIconToolChip(
                                        icon = Icons.Outlined.MenuBook,
                                        contentDescription = "Bibelstelle einfügen",
                                        tint = palette.verseText
                                    ) { showVerseSheet = true }
                                    if (PersonMatcher.allowsPeople(domain)) {
                                        MdIconToolChip(
                                            icon = Icons.Outlined.PersonAdd,
                                            contentDescription = "Person einfügen",
                                            tint = palette.personText
                                        ) { showPersonSheet = true }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = if (display.editorGrow) 340.dp else 240.dp)
                                    .padding(horizontal = 2.dp, vertical = 4.dp)
                            ) {
                                val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = editorReadingFont,
                                    fontSize = 16.sp,
                                    lineHeight = 25.5.sp,
                                    color = palette.text
                                )
                                if (content.isEmpty()) {
                                    Text(
                                        text = "Inhalt…",
                                        style = bodyStyle.copy(
                                            color = palette.muted.copy(alpha = 0.65f)
                                        )
                                    )
                                }
                                BasicTextField(
                                    value = content,
                                    onValueChange = { content = it },
                                    textStyle = bodyStyle,
                                    cursorBrush = SolidColor(palette.accent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = if (display.editorGrow) 340.dp else 240.dp)
                                        .testTag("editor_content_input")
                                )
                            }
                        }
                    }
                }
            }

            "preview" -> {
                val previewMd = content.ifBlank { "*Noch kein Text eingegeben …*" }
                val previewBlocks by produceState<List<MarkdownBlock>>(
                    initialValue = if (previewMd.length <= 4000) {
                        MarkdownParser.parseBlocks(previewMd, display.keepLineBreaks)
                    } else emptyList(),
                    previewMd,
                    display.keepLineBreaks
                ) {
                    value = withContext(Dispatchers.Default) {
                        MarkdownParser.parseBlocks(previewMd, display.keepLineBreaks)
                    }
                }
                val readingFontFamily = remember(display.readingFont, display.customFontId, display.customFonts) {
                    resolveReadingFontFamily(context, display)
                }
                val headingFontFamily = remember(display.readingFont, display.customFontId, display.customFonts) {
                    resolveHeadingFontFamily(context, display)
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    item(key = "editor_preview_title") {
                        Text(
                            text = title.ifBlank { "Vorschau" },
                            style = MaterialTheme.typography.headlineMedium.copy(color = palette.text),
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }
                    sanctuaryMarkdownBlocks(
                        blocks = previewBlocks,
                        keyPrefix = "editor_prev_${existingEntry?.id ?: "new"}",
                        scopeBook = parsedScope?.book,
                        people = people,
                        domain = domain,
                        palette = palette,
                        display = display,
                        isBorderless = true,
                        customReadingFont = readingFontFamily,
                        customHeadingFont = headingFontFamily
                    )
                }
            }

            "links" -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SanctuaryCard(cornerRadius = 11.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "Erkannte Bibelstellen (${liveRefs.size})",
                                style = MaterialTheme.typography.titleSmall.copy(color = palette.text)
                            )
                            if (liveRefs.isEmpty()) {
                                Text("Keine Bibelstellen im Text erkannt.", style = MaterialTheme.typography.bodySmall.copy(color = palette.muted))
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    liveRefs.forEach { ref ->
                                        StatusPill(ref.label, palette.verseBg, palette.verseText)
                                    }
                                }
                            }
                        }
                    }

                    if (PersonMatcher.allowsPeople(domain)) {
                        SanctuaryCard(cornerRadius = 11.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Erkannte Personen (${livePeople.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(color = palette.text)
                                )
                                if (livePeople.isEmpty()) {
                                    Text("Keine gespeicherten Personen erkannt.", style = MaterialTheme.typography.bodySmall.copy(color = palette.muted))
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        livePeople.forEach { p ->
                                            StatusPill(p.name, palette.personBg, palette.personText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "attachments" -> {
                val effectiveDate = date.trim().ifBlank { today }
                val totalBytes = remember(entryAttachments) { entryAttachments.sumOf { it.sizeBytes } }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "editor_attach_bar") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Sprachnachricht direkt aufnehmen (v. a. für plötzliche Predigt-Gedanken)
                            if (domain == DomainType.PREDIGT) {
                                VoiceNoteRecorderRow(
                                    onRecorded = { file ->
                                        onAttachLocalAudio(stableEntryId, domain, effectiveDate, file)
                                    }
                                )
                            }
                            AttachmentAddBar(
                                onPickImagesVideos = { onPickImagesVideos(stableEntryId, domain, effectiveDate) },
                                onPickAudio = { onPickAudio(stableEntryId, domain, effectiveDate) },
                                onPickPdf = { onPickPdf(stableEntryId, domain, effectiveDate) },
                                onPickAnyFiles = { onPickAnyFiles(stableEntryId, domain, effectiveDate) }
                            )
                            if (entryAttachments.isNotEmpty()) {
                                Text(
                                    text = "${entryAttachments.size} Anhänge · ${AttachmentStorageManager.formatFileSize(totalBytes)} lokal gespeichert",
                                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                                )
                            }
                        }
                    }
                    if (entryAttachments.isEmpty()) {
                        item(key = "editor_attach_empty") {
                            AttachmentsEmptyStateCard()
                        }
                    } else {
                        items(entryAttachments, key = { it.id }) { att ->
                            AttachmentCardItem(
                                attachment = att,
                                storage = attachmentStorage,
                                viewerState = viewerState,
                                onExportAttachment = onExportAttachment
                            )
                        }
                    }
                }
            }
        }
    }

    AttachmentViewerHost(
        state = viewerState,
        storage = attachmentStorage,
        onExportAttachment = onExportAttachment,
        onRenameAttachment = onRenameAttachment,
        onDeleteAttachment = onDeleteAttachment
    )

    if (showVerseSheet) {
        VerseInsertSheet(
            lookup = lookupBible,
            translation = translation,
            onInsertText = { snippet -> content = appendSnippet(content, snippet) },
            onDismiss = { showVerseSheet = false }
        )
    }

    if (showPersonSheet) {
        PersonInsertSheet(
            people = people,
            onSelect = { person -> content = appendSnippet(content, person.name) },
            onDismiss = { showPersonSheet = false }
        )
    }

    if (showCreateJournalDialog) {
        JournalCollectionEditDialog(
            initial = null,
            onSave = { col ->
                onCreateCollection(col)
                selectedCollectionId = col.id
            },
            onDismiss = { showCreateJournalDialog = false }
        )
    }

    if (showCreateEbookFolderDialog) {
        com.example.ui.components.EbookFolderEditDialog(
            initial = null,
            onSave = { col ->
                onCreateCollection(col)
                selectedCollectionId = col.id
            },
            onDismiss = { showCreateEbookFolderDialog = false }
        )
    }
}

@Composable
private fun MdToolChip(label: String, onClick: () -> Unit) {
    val palette = LocalSanctuaryColors.current
    val interaction = remember { MutableInteractionSource() }
    val bgColor = rememberTonalPressColor(baseColor = palette.surface, interactionSource = interaction)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp
            )
        )
    }
}

@Composable
private fun MdIconToolChip(
    icon: ImageVector,
    contentDescription: String,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val interaction = remember { MutableInteractionSource() }
    val bgColor = rememberTonalPressColor(baseColor = palette.surface, interactionSource = interaction)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: palette.text,
            modifier = Modifier.size(17.dp)
        )
    }
}

private fun appendSnippet(current: String, snippet: String): String {
    if (current.isEmpty()) return snippet.trimStart('\n')
    val spacer = if (current.endsWith(" ") || current.endsWith("\n") || snippet.startsWith("\n")) "" else " "
    return current + spacer + snippet
}

/**
 * Kompakte Aufnahme-Zeile für Sprachnachrichten (Predigt): tippen startet/stoppt die Aufnahme,
 * die Datei wird danach als Audio-Anhang an den Eintrag gehängt.
 */
@Composable
private fun VoiceNoteRecorderRow(
    onRecorded: (java.io.File) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var recorder by remember { mutableStateOf<android.media.MediaRecorder?>(null) }
    var recordFile by remember { mutableStateOf<java.io.File?>(null) }
    var isRecording by remember { mutableStateOf(false) }

    fun startRecording() {
        runCatching {
            val file = java.io.File(context.cacheDir, "sprachnachricht_${System.currentTimeMillis()}.m4a")
            val rec = if (android.os.Build.VERSION.SDK_INT >= 31) {
                android.media.MediaRecorder(context)
            } else {
                android.media.MediaRecorder()
            }
            rec.setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
            rec.setOutputFile(file.absolutePath)
            rec.prepare()
            rec.start()
            recorder = rec
            recordFile = file
            isRecording = true
        }
    }

    fun stopRecording() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        isRecording = false
        val file = recordFile
        recordFile = null
        if (file != null && file.exists() && file.length() > 0L) onRecorded(file)
    }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecording()
    }

    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(if (isRecording) palette.navActiveBg else palette.surfaceFloating)
            .clickable {
                if (isRecording) {
                    stopRecording()
                } else {
                    permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("editor_voice_note_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic,
            contentDescription = if (isRecording) "Aufnahme stoppen" else "Sprachnachricht aufnehmen",
            tint = if (isRecording) palette.accent else palette.text,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = if (isRecording) "Aufnahme läuft – tippen zum Stoppen" else "Sprachnachricht aufnehmen",
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (isRecording) palette.accent else palette.text,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
