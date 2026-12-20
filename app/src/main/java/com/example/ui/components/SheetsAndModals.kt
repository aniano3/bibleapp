package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Html
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.roundToInt
import com.example.data.BibleRef
import com.example.data.BibleVerseLine
import com.example.data.CollectionItem
import com.example.data.ImportMode
import com.example.data.PersonItem
import com.example.data.SqliteBibleModule
import com.example.data.ThemeMode
import com.example.domain.BibleParser
import com.example.ui.theme.CollectionColorSwatches
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.parseHexColor
import com.example.ui.theme.resolveReadingFontFamily

// EntryFilterState, SortOption, and FilterModalSheet now live in DomainFilterModels.kt and DomainFilterSheet.kt

@Composable
fun SmartVersePopoverDialog(
    ref: BibleRef,
    verses: List<BibleVerseLine>,
    translation: String,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
    onOpenInBibleReader: ((BibleRef) -> Unit)? = null,
    onNavigateRef: ((BibleRef) -> Unit)? = null,
    loadChapterVerses: (suspend (String, Int) -> List<BibleVerseLine>)? = null,
    fontSizeSp: Float = 16f,
    onFontSizeChange: ((Float) -> Unit)? = null,
    bibleModules: List<SqliteBibleModule> = emptyList(),
    activeBibleFileName: String? = null,
    onSelectBibleModule: ((String) -> Unit)? = null
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    val curChapter = ref.chapter ?: 1
    val canonicalBook = remember(ref.book) { BibleParser.resolveBookName(ref.book) ?: ref.book }
    val bookMeta = remember(canonicalBook) { BibleParser.BOOK_BY_NAME[canonicalBook] }
    val isOldTestament = (bookMeta?.index ?: 0) < 39
    val testamentBadge = if (isOldTestament) "AT" else "NT"
    val testamentFg = if (isOldTestament) palette.accent else palette.verseText

    // Remember original verse ref so tapping "Kap. X" can toggle between verse and whole chapter
    var savedVerseRef by remember(ref.book, curChapter) {
        mutableStateOf(if (ref.verseStart != null) ref else null)
    }
    LaunchedEffect(ref) {
        if (ref.verseStart != null) {
            savedVerseRef = ref
        }
    }

    var localFontSizeSp by remember { mutableFloatStateOf(fontSizeSp) }
    val activeFontSizeSp = if (onFontSizeChange != null) fontSizeSp else localFontSizeSp
    val updateFontSize: (Float) -> Unit = { newSize ->
        val clamped = newSize.coerceIn(13f, 30f)
        if (onFontSizeChange != null) {
            onFontSizeChange(clamped)
        } else {
            localFontSizeSp = clamped
        }
    }

    var contextRadius by remember(ref) { mutableIntStateOf(0) }
    val canShowContext = ref.verseStart != null &&
        loadChapterVerses != null &&
        verses.isNotEmpty() &&
        (ref.chapterEnd == null || ref.chapterEnd == curChapter)
    val chapterVerses by produceState(
        initialValue = emptyList<BibleVerseLine>(),
        canonicalBook,
        curChapter,
        contextRadius > 0
    ) {
        value = if (contextRadius > 0 && canShowContext && loadChapterVerses != null) {
            loadChapterVerses(canonicalBook, curChapter)
        } else {
            emptyList()
        }
    }
    val targetStart = ref.verseStart
    val targetEnd = if (targetStart != null) (ref.verseEnd ?: targetStart).coerceAtLeast(targetStart) else null
    val displayVerses = remember(verses, chapterVerses, contextRadius, targetStart, targetEnd) {
        if (contextRadius > 0 && chapterVerses.isNotEmpty() && targetStart != null) {
            val vEnd = targetEnd ?: targetStart
            val minV = (targetStart - contextRadius).coerceAtLeast(1)
            val maxV = vEnd + contextRadius
            chapterVerses.filter { it.verse in minV..maxV }.ifEmpty { verses }
        } else {
            verses
        }
    }
    val hasMoreContext = contextRadius > 0 &&
        chapterVerses.isNotEmpty() &&
        targetStart != null &&
        displayVerses.size < chapterVerses.size
    val contextActive = contextRadius > 0 && chapterVerses.isNotEmpty() && targetStart != null

    val showingWholeChapter = ref.verseStart == null
    var showControlsMenu by remember { mutableStateOf(false) }

    val dialogShape = RoundedCornerShape(14.dp)
    val context = LocalContext.current
    val readingFamily = remember(display.readingFont, display.customFontId, display.customFonts) {
        resolveReadingFontFamily(context, display)
    }

    val headerMetaLabel = remember(testamentBadge, translation, contextActive, contextRadius, showingWholeChapter) {
        buildString {
            append(testamentBadge)
            if (translation.isNotBlank()) {
                append(" · ")
                append(translation)
            }
            when {
                contextActive -> append(" · ±$contextRadius")
                showingWholeChapter -> append(" · Ganzes Kap.")
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(dialogShape)
                .background(palette.surface)
                .border(1.dp, palette.border, dialogShape)
                .testTag("verse_popover_dialog")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Single Ultra-Compact Header Row: [ • Joh 4,2–3 ▾ / NT · SLT2000 ]   [ Copy | ⋮ | × ]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showControlsMenu = true }
                            .padding(end = 6.dp, top = 2.dp, bottom = 2.dp)
                            .testTag("verse_popover_header_dropdown")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(testamentFg)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = ref.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = LoraFontFamily,
                                        color = palette.text,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Ansicht & Kapitel öffnen",
                                    tint = palette.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = headerMetaLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (contextActive || showingWholeChapter) palette.accent else palette.muted,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp
                                )
                            )
                        }
                    }

                    SanctuaryGlassPill {
                        if (displayVerses.isNotEmpty()) {
                            SanctuaryGlassIconButton(
                                icon = Icons.Outlined.ContentCopy,
                                contentDescription = "Bibelstelle kopieren",
                                onClick = {
                                    val copyHeader = if (contextActive && displayVerses.isNotEmpty()) {
                                        "${ref.label} (Kontext V. ${displayVerses.first().verse}–${displayVerses.last().verse}, $translation)"
                                    } else {
                                        "${ref.label} ($translation)"
                                    }
                                    val text = "$copyHeader\n" +
                                        displayVerses.joinToString(" ") { "${it.verse} ${it.text}" }
                                    onCopy(text)
                                },
                                standalone = false,
                                modifier = Modifier.testTag("verse_popover_copy_button")
                            )
                        }

                        Box {
                            SanctuaryGlassIconButton(
                                icon = Icons.Outlined.MoreVert,
                                contentDescription = "Kapitel, Kontext & Schrift",
                                active = showControlsMenu || contextActive || showingWholeChapter,
                                onClick = { showControlsMenu = true },
                                standalone = false,
                                modifier = Modifier.testTag("verse_popover_menu_button")
                            )

                            DropdownMenu(
                                expanded = showControlsMenu,
                                onDismissRequest = { showControlsMenu = false },
                                shape = RoundedCornerShape(12.dp),
                                shadowElevation = 0.dp,
                                containerColor = palette.surfaceFloating,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.widthIn(min = 236.dp, max = 264.dp)
                            ) {
                                val hairline = palette.border.copy(alpha = 0.6f)
                                val canSwitchVerse = savedVerseRef != null
                                val canSwitchContext = canShowContext || (showingWholeChapter && savedVerseRef != null && loadChapterVerses != null)
                                val canSwitchChapter = onNavigateRef != null

                                Column(modifier = Modifier.fillMaxWidth()) {
                                    // 1. Seamless Scope Segment Strip: Vers | Kontext | Kap. X
                                    if (canSwitchContext || canSwitchChapter) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val segShape = RoundedCornerShape(8.dp)
                                            if (canSwitchVerse) {
                                                val isVerseTab = !showingWholeChapter && !contextActive
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .minimumInteractiveComponentSize()
                                                        .height(34.dp)
                                                        .clip(segShape)
                                                        .background(if (isVerseTab) palette.navActiveBg else Color.Transparent)
                                                        .clickable {
                                                            contextRadius = 0
                                                            if (showingWholeChapter && savedVerseRef != null && onNavigateRef != null) {
                                                                onNavigateRef(savedVerseRef!!)
                                                            }
                                                        }
                                                        .testTag("verse_popover_tab_verse"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "Vers",
                                                        maxLines = 1,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            color = if (isVerseTab) palette.navActiveFg else palette.muted,
                                                            fontWeight = if (isVerseTab) FontWeight.Bold else FontWeight.Medium
                                                        )
                                                    )
                                                }
                                            }
                                            if (canSwitchContext) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .minimumInteractiveComponentSize()
                                                        .height(34.dp)
                                                        .clip(segShape)
                                                        .background(if (contextActive) palette.navActiveBg else Color.Transparent)
                                                        .clickable {
                                                            if (showingWholeChapter && savedVerseRef != null && onNavigateRef != null) {
                                                                onNavigateRef(savedVerseRef!!)
                                                                contextRadius = 4
                                                            } else {
                                                                contextRadius = if (contextRadius == 0) 4 else 0
                                                            }
                                                        }
                                                        .testTag("verse_popover_context_button"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = if (contextActive) "±$contextRadius" else "Kontext",
                                                        maxLines = 1,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            color = if (contextActive) palette.navActiveFg else palette.muted,
                                                            fontWeight = if (contextActive) FontWeight.Bold else FontWeight.Medium
                                                        )
                                                    )
                                                }
                                            }
                                            if (canSwitchChapter) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .minimumInteractiveComponentSize()
                                                        .height(34.dp)
                                                        .clip(segShape)
                                                        .background(if (showingWholeChapter) palette.navActiveBg else Color.Transparent)
                                                        .clickable {
                                                            contextRadius = 0
                                                            if (!showingWholeChapter) {
                                                                onNavigateRef(BibleRef(book = ref.book, chapter = curChapter))
                                                            } else if (savedVerseRef != null) {
                                                                onNavigateRef(savedVerseRef!!)
                                                            }
                                                        }
                                                        .testTag("verse_popover_chapter_toggle"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "Kap. $curChapter",
                                                        maxLines = 1,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            color = if (showingWholeChapter) palette.navActiveFg else palette.muted,
                                                            fontWeight = if (showingWholeChapter) FontWeight.Bold else FontWeight.Medium
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                        if (hasMoreContext) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .height(32.dp)
                                                    .clickable { contextRadius += 4 }
                                                    .testTag("verse_popover_context_more"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "+4 weitere Kontextverse",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = palette.accent,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                    }

                                    // 2. Seamless Chapter Stepper: < Kap. 4  ·  Kap. 5  ·  Kap. 6 >
                                    if (onNavigateRef != null) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .height(36.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable(enabled = curChapter > 1) {
                                                        if (curChapter > 1) {
                                                            contextRadius = 0
                                                            onNavigateRef(BibleRef(book = ref.book, chapter = curChapter - 1))
                                                        }
                                                    }
                                                    .padding(horizontal = 6.dp)
                                                    .testTag("verse_popover_prev_chapter")
                                            ) {
                                                Icon(
                                                    Icons.Outlined.ChevronLeft,
                                                    contentDescription = "Vorheriges Kapitel",
                                                    tint = if (curChapter > 1) palette.text else palette.muted.copy(alpha = 0.35f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                if (curChapter > 1) {
                                                    Text(
                                                        text = "${curChapter - 1}",
                                                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                                                    )
                                                }
                                            }

                                            Text(
                                                text = "Kapitel $curChapter",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    color = palette.text,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            )

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .height(36.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        contextRadius = 0
                                                        onNavigateRef(BibleRef(book = ref.book, chapter = curChapter + 1))
                                                    }
                                                    .padding(horizontal = 6.dp)
                                                    .testTag("verse_popover_next_chapter")
                                            ) {
                                                Text(
                                                    text = "${curChapter + 1}",
                                                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                                                )
                                                Icon(
                                                    Icons.Outlined.ChevronRight,
                                                    contentDescription = "Nächstes Kapitel",
                                                    tint = palette.text,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                    }

                                    // 3. Seamless Inline Font Row: Schrift   A−  16  A+
                                    if (verses.isNotEmpty()) {
                                        val canDec = activeFontSizeSp > 13f
                                        val canInc = activeFontSizeSp < 30f
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Schrift",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    color = palette.muted,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .widthIn(min = 34.dp)
                                                        .height(36.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable(enabled = canDec) {
                                                            updateFontSize(activeFontSizeSp - 2f)
                                                        }
                                                        .padding(horizontal = 8.dp)
                                                        .semantics { contentDescription = "Schrift verkleinern" }
                                                        .testTag("verse_popover_font_decrease"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "A−",
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            color = if (canDec) palette.text else palette.muted.copy(alpha = 0.35f),
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    )
                                                }
                                                Text(
                                                    text = "${activeFontSizeSp.roundToInt()}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = palette.muted,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 4.dp)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .widthIn(min = 34.dp)
                                                        .height(36.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable(enabled = canInc) {
                                                            updateFontSize(activeFontSizeSp + 2f)
                                                        }
                                                        .padding(horizontal = 8.dp)
                                                        .semantics { contentDescription = "Schrift vergrößern" }
                                                        .testTag("verse_popover_font_increase"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "A+",
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            color = if (canInc) palette.text else palette.muted.copy(alpha = 0.35f),
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                    }

                                    // 4. Compact SQLite3 Translation Switcher (when 2+ Bibles live in Bibel/)
                                    if (bibleModules.size > 1 && onSelectBibleModule != null) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            bibleModules.forEach { mod ->
                                                val isActive = mod.fileName.equals(activeBibleFileName, ignoreCase = true)
                                                val pillShape = RoundedCornerShape(8.dp)
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .height(30.dp)
                                                        .clip(pillShape)
                                                        .background(if (isActive) palette.navActiveBg else Color.Transparent)
                                                        .clickable {
                                                            onSelectBibleModule(mod.fileName)
                                                        }
                                                        .padding(horizontal = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = mod.shortBadge,
                                                        maxLines = 1,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            color = if (isActive) palette.navActiveFg else palette.muted,
                                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = hairline, thickness = 0.5.dp)
                                    }

                                    // 5. Compact Bottom Action: Im Bibelreader öffnen
                                    if (onOpenInBibleReader != null) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .height(36.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        showControlsMenu = false
                                                        onDismiss()
                                                        onOpenInBibleReader(ref)
                                                    }
                                                    .padding(horizontal = 8.dp)
                                                    .testTag("verse_popover_bible_reader_button"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                                    contentDescription = null,
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "Im Bibelreader öffnen",
                                                    maxLines = 1,
                                                    style = MaterialTheme.typography.labelMedium.copy(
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

                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.Close,
                            contentDescription = "Schließen",
                            onClick = onDismiss,
                            tint = palette.muted,
                            standalone = false,
                            modifier = Modifier.testTag("verse_popover_close_button")
                        )
                    }
                }

                HorizontalDivider(color = palette.border.copy(alpha = 0.65f))

                // Scrollable Verse Text
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp, max = if (contextRadius > 0 || ref.verseStart == null) 440.dp else 380.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 2.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (verses.isEmpty()) {
                        val modName = translation.ifBlank { "keine Bibel geladen" }
                        Text(
                            text = "Kein lokaler Bibeltext für „${ref.label}“ ($modName) gefunden.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted)
                        )
                    } else {
                        val annotated = remember(displayVerses, palette, activeFontSizeSp, contextActive, targetStart, targetEnd) {
                            val supSize = (activeFontSizeSp * 0.70f).coerceIn(10f, 18f).sp
                            val contextDimColor = palette.text.copy(alpha = if (palette.isDark) 0.78f else 0.72f)
                            val highlightBg = palette.verseText.copy(alpha = if (palette.isDark) 0.16f else 0.10f)
                            buildAnnotatedString {
                                displayVerses.forEachIndexed { idx, line ->
                                    val isHighlightedTarget = contextActive &&
                                        targetStart != null &&
                                        line.verse in targetStart..(targetEnd ?: targetStart)
                                    withStyle(
                                        SpanStyle(
                                            color = if (contextActive && !isHighlightedTarget) palette.muted else palette.verseText,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = supSize,
                                            baselineShift = BaselineShift.Superscript
                                        )
                                    ) {
                                        append("${line.verse}")
                                    }
                                    append("\u00A0")
                                    withStyle(
                                        SpanStyle(
                                            color = if (contextActive && !isHighlightedTarget) contextDimColor else palette.text,
                                            fontWeight = if (isHighlightedTarget) FontWeight.SemiBold else FontWeight.Normal,
                                            background = if (isHighlightedTarget) highlightBg else Color.Unspecified
                                        )
                                    ) {
                                        append(line.text)
                                    }
                                    if (idx < displayVerses.lastIndex) append(" ")
                                }
                            }
                        }
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = readingFamily,
                                color = palette.text,
                                fontSize = activeFontSizeSp.sp,
                                lineHeight = (activeFontSizeSp * 1.60f).sp
                            ),
                            modifier = Modifier.testTag("verse_popover_text")
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportExportBottomSheet(
    entriesCount: Int,
    collectionsCount: Int,
    peopleCount: Int,
    biblePassagesCount: Int,
    activeTranslation: String,
    onExportJson: () -> Unit,
    onImportJsonOrHtml: (ImportMode) -> Unit,
    onImportMarkdownFiles: () -> Unit,
    onImportSqliteBible: (ImportMode) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var importMode by remember { mutableStateOf(ImportMode.MERGE) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = palette.surface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Import & Export",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = LoraFontFamily,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = "$entriesCount Einträge · $peopleCount Personen · $biblePassagesCount ${if (biblePassagesCount == 1) "Bibel" else "Bibeln"} (${activeTranslation.ifBlank { "Keine Bibel" }})",
                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = "EXPORTIEREN",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.accent,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            )

            ImportExportActionRow(
                icon = Icons.Outlined.Download,
                title = "Sanctuary JSON-Backup exportieren",
                subtitle = "",
                accentBg = palette.navActiveBg,
                accentFg = palette.accent,
                onClick = {
                    onDismiss()
                    onExportJson()
                },
                testTag = "export_json_button"
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "IMPORTIEREN",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.accent,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            )

            SanctuaryDropdown(
                label = "Import-Modus",
                selected = importMode,
                options = listOf(
                    SanctuaryDropdownOption(ImportMode.MERGE, "Zusammenführen"),
                    SanctuaryDropdownOption(ImportMode.REPLACE, "Vollständig ersetzen")
                ),
                onSelect = { importMode = it },
                modifier = Modifier.fillMaxWidth()
            )

            ImportExportActionRow(
                icon = Icons.Outlined.Description,
                title = "Markdown-Dateien importieren (.md / .txt)",
                subtitle = "",
                accentBg = palette.navActiveBg,
                accentFg = palette.accent,
                onClick = {
                    onDismiss()
                    onImportMarkdownFiles()
                },
                testTag = "import_markdown_button"
            )

            ImportExportActionRow(
                icon = Icons.Outlined.UploadFile,
                title = "Sanctuary / Lesesaal JSON oder HTML importieren",
                subtitle = "",
                accentBg = palette.personBg,
                accentFg = palette.personText,
                onClick = {
                    onDismiss()
                    onImportJsonOrHtml(importMode)
                },
                testTag = "import_json_html_button"
            )

            ImportExportActionRow(
                icon = Icons.Outlined.Storage,
                title = "SQLite Bibel laden (.SQLite3 / .db)",
                subtitle = "Importiert deine Bibel als Offline-Datenbank in Sanctuary",
                accentBg = palette.verseBg,
                accentFg = palette.verseText,
                onClick = {
                    onDismiss()
                    onImportSqliteBible(importMode)
                },
                testTag = "import_sqlite_bible_button"
            )
        }
    }
}

@Composable
private fun ImportExportActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentBg: Color,
    accentFg: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalSanctuaryColors.current
    SanctuaryCard(
        onClick = onClick,
        containerColor = palette.surfaceFloating,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentFg, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(color = palette.text)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VerseInsertSheet(
    lookup: suspend (BibleRef) -> List<BibleVerseLine>,
    translation: String,
    onInsertText: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var query by remember { mutableStateOf("") }
    val parsedRef = remember(query) { BibleParser.parseSingleRef(query) }
    val verses by produceState(initialValue = emptyList<BibleVerseLine>(), parsedRef) {
        value = if (parsedRef != null) lookup(parsedRef) else emptyList()
    }
    val quickRefs = listOf("1Mo 1,1", "Ps 23,1-3", "Joh 3,16", "Röm 8,28", "1Joh 5,6-9", "5Mo 8,11")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = palette.surface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Bibelstelle einfügen (${translation.ifBlank { "Keine Bibel" }})",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = LoraFontFamily,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold
                )
            )
            SanctuaryTonalTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("z. B. Joh 3,16; 1Kor 13,4-7 oder Gen 1:1") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )
            SanctuaryDropdown(
                label = "Schnellauswahl",
                selected = quickRefs.firstOrNull { it == query } ?: "",
                options = buildList {
                    add(SanctuaryDropdownOption("", "Beispielstelle wählen …"))
                    quickRefs.forEach { q ->
                        add(SanctuaryDropdownOption(q, q))
                    }
                },
                onSelect = { picked -> if (picked.isNotEmpty()) query = picked },
                modifier = Modifier.fillMaxWidth()
            )

            if (parsedRef != null) {
                SanctuaryCard(containerColor = palette.surfaceFloating) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = parsedRef.label,
                            style = MaterialTheme.typography.titleSmall.copy(color = palette.verseText)
                        )
                        Spacer(Modifier.height(6.dp))
                        if (verses.isNotEmpty()) {
                            Text(
                                text = verses.joinToString(" ") { "${it.verse} ${it.text}" },
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.text),
                                maxLines = 6
                            )
                        } else {
                            Text(
                                text = "Verweis erkannt (kein Offline-Text für diese Stelle gespeichert).",
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onInsertText(parsedRef.label)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.surfaceFloating,
                            contentColor = palette.text
                        ),
                        border = BorderStroke(1.dp, palette.border),
                        shape = RoundedCornerShape(10.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Nur Stelle")
                    }
                    Button(
                        onClick = {
                            val snippet = if (verses.isNotEmpty()) {
                                val quote = verses.joinToString(" ") { "${it.verse} ${it.text}" }
                                "\n> **${parsedRef.label} ($translation):** $quote\n"
                            } else {
                                parsedRef.label
                            }
                            onInsertText(snippet)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.ctaBg,
                            contentColor = palette.ctaText
                        ),
                        shape = RoundedCornerShape(10.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Als Zitat einfügen")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonInsertSheet(
    people: List<PersonItem>,
    onSelect: (PersonItem) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var q by remember { mutableStateOf("") }
    val filtered = remember(people, q) {
        if (q.isBlank()) people
        else people.filter {
            it.name.contains(q, true) || it.aliases.any { a -> a.contains(q, true) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = palette.surface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Person einfügen",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = LoraFontFamily,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold
                )
            )
            SanctuaryTonalTextField(
                value = q,
                onValueChange = { q = it },
                label = { Text("Person suchen …") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                filtered.forEach { person ->
                    SanctuaryCard(
                        onClick = {
                            onSelect(person)
                            onDismiss()
                        },
                        containerColor = palette.surfaceFloating
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Person, null, tint = palette.personText)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(person.name, style = MaterialTheme.typography.titleSmall.copy(color = palette.text))
                                if (person.group.isNotBlank()) {
                                    Text(person.group, style = MaterialTheme.typography.bodySmall.copy(color = palette.muted))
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
fun PersonEditDialog(
    initial: PersonItem?,
    onSave: (PersonItem) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var group by remember { mutableStateOf(initial?.group ?: "Freunde & Gemeinde") }
    var aliasesStr by remember { mutableStateOf(initial?.aliases?.joinToString(", ") ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (initial == null) "Neue Person" else "Person bearbeiten",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = LoraFontFamily,
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                SanctuaryTonalTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                SanctuaryTonalTextField(
                    value = group,
                    onValueChange = { group = it },
                    label = { Text("Gruppe (z. B. Familie, Freunde & Gemeinde)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                SanctuaryTonalTextField(
                    value = aliasesStr,
                    onValueChange = { aliasesStr = it },
                    label = { Text("Spitznamen / Aliase (kommagetrennt)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                SanctuaryTonalTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notizen") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Abbrechen", color = palette.muted) }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        enabled = name.isNotBlank(),
                        onClick = {
                            val aliases = aliasesStr.split(",")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                            onSave(
                                PersonItem(
                                    id = initial?.id ?: "per-${System.currentTimeMillis()}",
                                    name = name.trim(),
                                    group = group.trim(),
                                    aliases = aliases,
                                    notes = notes.trim()
                                )
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.ctaBg,
                            contentColor = palette.ctaText
                        ),
                        shape = RoundedCornerShape(10.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
                    ) {
                        Text("Speichern", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalCollectionEditDialog(
    initial: CollectionItem?,
    onSave: (CollectionItem) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var color by remember { mutableStateOf(initial?.color?.ifBlank { CollectionColorSwatches.first() } ?: CollectionColorSwatches.first()) }
    var description by remember { mutableStateOf(initial?.description ?: "") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (initial == null) "Neues Unter-Journal" else "Journal bearbeiten",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = LoraFontFamily,
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                SanctuaryTonalTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (z. B. Gedichte, Gebete, Alltag)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_collection_name_input")
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Farbe",
                        style = MaterialTheme.typography.labelLarge.copy(color = palette.muted)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CollectionColorSwatches.forEach { hex ->
                            val active = color.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(parseHexColor(hex))
                                    .clickable { color = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Icon(
                                        Icons.Outlined.Check,
                                        contentDescription = "Gewählt",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                SanctuaryTonalTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Kurze Beschreibung (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Abbrechen", color = palette.muted) }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        enabled = name.isNotBlank(),
                        onClick = {
                            onSave(
                                CollectionItem(
                                    id = initial?.id ?: "col-${System.currentTimeMillis()}",
                                    name = name.trim(),
                                    kind = "journal",
                                    color = color,
                                    description = description.trim()
                                )
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.ctaBg,
                            contentColor = palette.ctaText
                        ),
                        shape = RoundedCornerShape(10.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                        modifier = Modifier.testTag("journal_collection_save_button")
                    ) {
                        Text("Speichern", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

