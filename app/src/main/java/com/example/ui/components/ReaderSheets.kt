package com.example.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BookmarkCategory
import com.example.data.CustomFontItem
import com.example.data.DisplaySettings
import com.example.data.EntryReadingState
import com.example.data.ReadingBookmark
import com.example.data.ReadingFont
import com.example.data.ReadingMode
import com.example.data.TextHighlight
import com.example.data.ThemeMode
import com.example.domain.ChapterSplitter
import com.example.domain.MarkdownChapter
import com.example.domain.MarkdownParser
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.HighlightColorSwatches
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.customFontFamily
import com.example.ui.theme.parseHexColor
import com.example.ui.theme.readingFontFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReaderDisplaySheet(
    settings: DisplaySettings,
    onUpdateSettings: ((DisplaySettings) -> DisplaySettings) -> Unit,
    onUploadCustomFont: (() -> Unit)? = null,
    onDeleteCustomFont: ((CustomFontItem) -> Unit)? = null,
    onExportMarkdown: (() -> Unit)? = null,
    onResetPosition: (() -> Unit)? = null,
    isBibleReader: Boolean = false,
    activeModuleHasStrongs: Boolean = false,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val context = LocalContext.current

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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Leseansicht (Aa)",
                    style = MaterialTheme.typography.headlineSmall.copy(color = palette.text)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (onExportMarkdown != null) {
                        IconButton(
                            onClick = {
                                onDismiss()
                                onExportMarkdown()
                            }
                        ) {
                            Icon(Icons.Outlined.Description, "Als Markdown exportieren", tint = palette.accent)
                        }
                    }
                    if (onResetPosition != null) {
                        IconButton(
                            onClick = {
                                onResetPosition()
                                onDismiss()
                            }
                        ) {
                            Icon(Icons.Outlined.Refresh, "Leseposition zurücksetzen", tint = palette.muted)
                        }
                    }
                }
            }

            if (isBibleReader) {
                // Bible Reading Layout: Vers für Vers vs. Absatz (</pb>)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Bibel-Lesemodus",
                        style = MaterialTheme.typography.labelLarge.copy(color = palette.muted)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isParagraph = settings.bibleParagraphMode
                        Surface(
                            onClick = { onUpdateSettings { it.copy(bibleParagraphMode = false) } },
                            shape = RoundedCornerShape(10.dp),
                            color = if (!isParagraph) palette.navActiveBg else palette.surfaceFloating,
                            border = BorderStroke(
                                1.dp,
                                if (!isParagraph) palette.accent else palette.border
                            ),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("bible_mode_verse_by_verse")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Vers für Vers",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (!isParagraph) palette.accent else palette.text,
                                        fontWeight = if (!isParagraph) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            }
                        }
                        Surface(
                            onClick = { onUpdateSettings { it.copy(bibleParagraphMode = true) } },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isParagraph) palette.navActiveBg else palette.surfaceFloating,
                            border = BorderStroke(
                                1.dp,
                                if (isParagraph) palette.accent else palette.border
                            ),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("bible_mode_paragraph")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Absatz (</pb>)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (isParagraph) palette.accent else palette.text,
                                        fontWeight = if (isParagraph) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }
                }
            } else {
                // Reading Mode & Chapter Split Level (clean 2-column dropdown row)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Lesemodus",
                        selected = settings.readingMode,
                        options = ReadingMode.entries.map { mode ->
                            SanctuaryDropdownOption(mode, mode.label)
                        },
                        onSelect = { mode -> onUpdateSettings { it.copy(readingMode = mode) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reader_mode_dropdown")
                    )
                    SanctuaryDropdown(
                        label = "Kapitel-Trennung",
                        selected = settings.chapterSplitLevel,
                        options = listOf(
                            SanctuaryDropdownOption(0, "Auto"),
                            SanctuaryDropdownOption(1, "H1"),
                            SanctuaryDropdownOption(2, "H2"),
                            SanctuaryDropdownOption(3, "H3"),
                            SanctuaryDropdownOption(4, "H4"),
                            SanctuaryDropdownOption(5, "H5"),
                            SanctuaryDropdownOption(6, "H6")
                        ),
                        onSelect = { lvl -> onUpdateSettings { it.copy(chapterSplitLevel = lvl) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3 Theme Swatches (Hell / Sepia / Dunkel)
            Text("Design", style = MaterialTheme.typography.labelLarge.copy(color = palette.muted))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeSwatchCard(
                    label = "Hell",
                    bg = Color(0xFFFAF9F6),
                    fg = Color(0xFF1F1E1B),
                    selected = settings.themeMode == ThemeMode.LIGHT,
                    onClick = { onUpdateSettings { it.copy(themeMode = ThemeMode.LIGHT) } },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_swatch_light")
                )
                ThemeSwatchCard(
                    label = "Sepia",
                    bg = Color(0xFFF6EFE1),
                    fg = Color(0xFF221B14),
                    selected = settings.themeMode == ThemeMode.SEPIA,
                    onClick = { onUpdateSettings { it.copy(themeMode = ThemeMode.SEPIA) } },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_swatch_sepia")
                )
                ThemeSwatchCard(
                    label = "Dunkel",
                    bg = Color(0xFF1A1917),
                    fg = Color(0xFFEBE8E1),
                    selected = settings.themeMode == ThemeMode.DARK,
                    onClick = { onUpdateSettings { it.copy(themeMode = ThemeMode.DARK) } },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_swatch_dark")
                )
            }

            // Built-in & User-Uploaded Fonts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Schriftart", style = MaterialTheme.typography.labelLarge.copy(color = palette.muted))
                Text(
                    text = settings.activeFontLabel,
                    style = MaterialTheme.typography.labelMedium.copy(color = palette.accent, fontWeight = FontWeight.Bold)
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReadingFont.entries.forEach { rf ->
                    FontChoiceCard(
                        label = rf.label,
                        family = readingFontFamily(rf),
                        selected = settings.customFontId == null && settings.readingFont == rf,
                        onClick = { onUpdateSettings { it.copy(readingFont = rf, customFontId = null) } },
                        modifier = Modifier
                            .widthIn(min = 96.dp)
                            .testTag("font_choice_${rf.id}")
                    )
                }
            }

            if (settings.customFonts.isNotEmpty()) {
                Text("Eigene Schriftarten", style = MaterialTheme.typography.labelMedium.copy(color = palette.muted))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    settings.customFonts.forEach { cf ->
                        val family = remember(cf.id, cf.fileName) {
                            customFontFamily(context, cf) ?: readingFontFamily(settings.readingFont)
                        }
                        FontChoiceCard(
                            label = cf.name,
                            family = family,
                            selected = settings.customFontId == cf.id,
                            onClick = { onUpdateSettings { it.copy(customFontId = cf.id) } },
                            onDelete = onDeleteCustomFont?.let { del -> { del(cf) } },
                            modifier = Modifier
                                .widthIn(min = 112.dp)
                                .testTag("custom_font_choice_${cf.id}")
                        )
                    }
                }
            }

            if (onUploadCustomFont != null) {
                Button(
                    onClick = onUploadCustomFont,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.surfaceFloating,
                        contentColor = palette.text
                    ),
                    border = BorderStroke(1.dp, palette.border),
                    shape = RoundedCornerShape(10.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("reader_upload_custom_font")
                ) {
                    Icon(Icons.Outlined.UploadFile, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Eigene Schriftart hochladen (.ttf / .otf)")
                }
            }

            // Font size slider (safe bounds + local drag state to avoid rapid DataStore/recomposition races)
            val safeScale = settings.scale.takeIf { it.isFinite() }?.coerceIn(0.85f, 1.35f) ?: 1.0f
            var sliderScale by remember(safeScale) { mutableFloatStateOf(safeScale) }
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Schriftgröße", style = MaterialTheme.typography.labelLarge.copy(color = palette.muted))
                    Text("${(sliderScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge.copy(color = palette.accent))
                }
                Slider(
                    value = sliderScale.coerceIn(0.85f, 1.35f),
                    onValueChange = { v ->
                        val clamped = v.takeIf { it.isFinite() }?.coerceIn(0.85f, 1.35f) ?: 1.0f
                        sliderScale = clamped
                    },
                    onValueChangeFinished = {
                        val finalScale = sliderScale.coerceIn(0.85f, 1.35f)
                        onUpdateSettings { it.copy(scale = finalScale) }
                    },
                    valueRange = 0.85f..1.35f,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.surfaceFloating
                    )
                )
            }

            // Line height & Text width (clean 2-column dropdown row)
            val currentLineHeightPreset = when {
                settings.lineHeight <= 1.50f -> 1.45f
                settings.lineHeight > 1.80f -> 1.95f
                else -> 1.68f
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SanctuaryDropdown(
                    label = "Zeilenabstand",
                    selected = currentLineHeightPreset,
                    options = listOf(
                        SanctuaryDropdownOption(1.45f, "Kompakt"),
                        SanctuaryDropdownOption(1.68f, "Standard"),
                        SanctuaryDropdownOption(1.95f, "Luftig")
                    ),
                    onSelect = { lh -> onUpdateSettings { it.copy(lineHeight = lh) } },
                    modifier = Modifier.weight(1f)
                )
                SanctuaryDropdown(
                    label = "Textbreite",
                    selected = settings.textWidthLevel,
                    options = listOf(
                        SanctuaryDropdownOption(0, "Schmal"),
                        SanctuaryDropdownOption(1, "Normal"),
                        SanctuaryDropdownOption(2, "Breit")
                    ),
                    onSelect = { lvl -> onUpdateSettings { it.copy(textWidthLevel = lvl) } },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Blocksatz", style = MaterialTheme.typography.titleSmall.copy(color = palette.text))
                Switch(
                    checked = settings.justifyText,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(justifyText = checked) } }
                )
            }
        }
    }
}

@Composable
fun ThemeSwatchCard(
    label: String,
    bg: Color,
    fg: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
        shadowElevation = 0.dp,
        modifier = modifier.height(54.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Gewählt",
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = fg,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                )
            )
        }
    }
}

@Composable
fun FontChoiceCard(
    label: String,
    family: FontFamily,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null
) {
    val palette = LocalSanctuaryColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) palette.ctaBg else palette.surfaceFloating,
        border = BorderStroke(1.dp, if (selected) palette.ctaBg else palette.border),
        shadowElevation = 0.dp,
        modifier = modifier.height(58.dp)
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Aa",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = family,
                        color = if (selected) palette.ctaText else palette.text
                    )
                )
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (selected) palette.ctaText.copy(alpha = 0.85f) else palette.muted
                    )
                )
            }
            if (onDelete != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onDelete() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "Schriftart entfernen",
                        tint = if (selected) palette.ctaText.copy(alpha = 0.85f) else palette.muted,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InBookSearchSheet(
    chapters: List<MarkdownChapter>,
    initialQuery: String,
    onQueryChange: (String) -> Unit,
    onJumpToHit: (chapterIndex: Int, quote: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var q by remember(initialQuery) { mutableStateOf(initialQuery) }

    data class SearchHit(val chapterIndex: Int, val chapterTitle: String, val snippet: String, val jumpQuote: String)

    val hits = remember(chapters, q) {
        val needle = q.trim()
        if (needle.length < 2) emptyList()
        else {
            val out = mutableListOf<SearchHit>()
            val lowerNeedle = needle.lowercase()
            chapters.forEach { ch ->
                val plain = MarkdownParser.stripInlineFormatting(ch.markdown)
                    .replace(Regex("""\s+"""), " ")
                val lowerPlain = plain.lowercase()
                var pos = lowerPlain.indexOf(lowerNeedle)
                while (pos >= 0 && out.size < 40) {
                    val start = (pos - 45).coerceAtLeast(0)
                    val end = (pos + needle.length + 65).coerceAtMost(plain.length)
                    val core = plain.substring(start, end)
                    val snip = (if (start > 0) "…" else "") + core + (if (end < plain.length) "…" else "")
                    val jumpEnd = (pos + needle.length + 28).coerceAtMost(plain.length)
                    val jumpStart = (pos - 16).coerceAtLeast(0)
                    val jumpQuote = plain.substring(jumpStart, jumpEnd).trim()
                    out.add(SearchHit(ch.index, ch.title, snip, jumpQuote))
                    pos = lowerPlain.indexOf(lowerNeedle, startIndex = pos + needle.length)
                }
            }
            out
        }
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Im Text suchen", style = MaterialTheme.typography.headlineSmall.copy(color = palette.text))
                if (q.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            q = ""
                            onQueryChange("")
                        }
                    ) {
                        Icon(Icons.Outlined.Close, "Suche leeren", tint = palette.muted)
                    }
                }
            }

            SanctuaryTonalTextField(
                value = q,
                onValueChange = {
                    q = it
                    onQueryChange(it)
                },
                leadingIcon = { Icon(Icons.Outlined.Search, null, tint = palette.muted) },
                placeholder = { Text("Begriff im Eintrag suchen …") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("in_book_search_input")
            )

            if (q.trim().length >= 2) {
                Text(
                    text = "${hits.size} Treffer",
                    style = MaterialTheme.typography.labelMedium.copy(color = palette.accent)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (q.trim().length >= 2 && hits.isEmpty()) {
                    Text(
                        text = "Keine Treffer für „$q“ gefunden.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted)
                    )
                } else {
                    hits.forEach { hit ->
                        SanctuaryCard(
                            onClick = {
                                onJumpToHit(hit.chapterIndex, hit.jumpQuote)
                                onDismiss()
                            },
                            containerColor = palette.surfaceFloating,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = hit.chapterTitle,
                                    style = MaterialTheme.typography.labelLarge.copy(color = palette.accent)
                                )
                                HighlightedText(
                                    text = hit.snippet,
                                    query = q,
                                    style = MaterialTheme.typography.bodySmall.copy(color = palette.text),
                                    maxLines = 3
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookmarksAndHighlightsSheet(
    readingState: EntryReadingState?,
    currentChapterIndex: Int,
    currentChapterTitle: String,
    currentChapterMarkdown: String,
    currentProgress: Float,
    onAddBookmark: () -> Unit,
    onRemoveBookmark: (ReadingBookmark) -> Unit,
    onJumpToBookmark: (ReadingBookmark) -> Unit,
    onUpdateBookmark: (ReadingBookmark) -> Unit = {},
    onToggleBookmarkPinned: (ReadingBookmark) -> Unit = {},
    onAddHighlight: (String, String) -> Unit,
    onRemoveHighlight: (TextHighlight) -> Unit,
    onJumpToHighlight: (TextHighlight) -> Unit,
    onEditHighlight: ((TextHighlight) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var tab by remember { mutableStateOf("bookmarks") } // bookmarks | highlights
    var selectedColor by remember { mutableStateOf(HighlightColorSwatches.first().first) }
    var customQuote by remember { mutableStateOf("") }
    var editingBookmark by remember { mutableStateOf<ReadingBookmark?>(null) }

    val bookmarks = readingState?.bookmarks ?: emptyList()
    val highlights = readingState?.highlights ?: emptyList()
    val suggestions = remember(currentChapterMarkdown) {
        ChapterSplitter.extractSnippetSentences(currentChapterMarkdown, maxItems = 14)
    }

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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceFloating)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "bookmarks" to "Lesezeichen (${bookmarks.size})",
                    "highlights" to "Farbmarker (${highlights.size})"
                ).forEach { (key, label) ->
                    val selected = tab == key
                    Surface(
                        onClick = { tab = key },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) palette.navActiveBg else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (selected) palette.navActiveFg else palette.muted,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (tab == "bookmarks") {
                Button(
                    onClick = onAddBookmark,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.ctaBg,
                        contentColor = palette.ctaText
                    ),
                    shape = RoundedCornerShape(10.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_bookmark_button")
                ) {
                    Icon(Icons.Outlined.Bookmark, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Aktuelle Stelle merken (${(currentProgress * 100f).roundToInt()}%)",
                        fontWeight = FontWeight.Bold
                    )
                }

                if (bookmarks.isEmpty()) {
                    Text(
                        text = "Noch keine Lesezeichen in diesem Eintrag gesetzt.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted)
                    )
                } else {
                    bookmarks.forEach { bm ->
                        val cat = BookmarkCategory.fromId(bm.category)
                        SanctuaryCard(
                            onClick = {
                                onJumpToBookmark(bm)
                                onDismiss()
                            },
                            containerColor = if (bm.pinned) palette.navActiveBg else palette.surfaceFloating,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Bookmark, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = bm.label.ifBlank { bm.chapterTitle.ifBlank { "Kapitel ${bm.chapterIndex + 1}" } },
                                        style = MaterialTheme.typography.titleSmall.copy(color = palette.text),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${cat.label} · ${(bm.progress * 100f).roundToInt()}% · ${formatRelativeTime(bm.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                                    )
                                    if (bm.note.isNotBlank()) {
                                        Text(
                                            text = bm.note,
                                            style = MaterialTheme.typography.bodySmall.copy(color = palette.text),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (bm.snippet.isNotBlank()) {
                                        Text(
                                            text = bm.snippet,
                                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onToggleBookmarkPinned(bm) }
                                ) {
                                    Icon(
                                        imageVector = if (bm.pinned) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                        contentDescription = "Favorit umschalten",
                                        tint = if (bm.pinned) palette.star else palette.muted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { editingBookmark = bm }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Lesezeichen bearbeiten",
                                        tint = palette.muted,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveBookmark(bm) }
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, "Lesezeichen entfernen", tint = palette.danger)
                                }
                            }
                        }
                    }
                }
            } else {
                // 5-Color Highlight Swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.BorderColor, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                    HighlightColorSwatches.forEach { (hex, name) ->
                        val c = parseHexColor(hex)
                        val active = selectedColor.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(c)
                                .clickable { selectedColor = hex }
                                .testTag("highlight_color_$name"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (active) {
                                Icon(Icons.Outlined.Check, name, tint = Color(0xFF1A140B), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Custom text highlight input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryTonalTextField(
                        value = customQuote,
                        onValueChange = { customQuote = it },
                        placeholder = { Text("Textstelle zum Markieren eingeben …") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = {
                            val clean = customQuote.trim()
                            if (clean.length >= 2) {
                                onAddHighlight(clean, selectedColor)
                                customQuote = ""
                            }
                        },
                        enabled = customQuote.trim().length >= 2,
                        shape = RoundedCornerShape(10.dp),
                        color = palette.ctaBg,
                        shadowElevation = 0.dp,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Add, "Markierung hinzufügen", tint = palette.ctaText)
                        }
                    }
                }

                if (highlights.isNotEmpty()) {
                    Text("Gespeicherte Markierungen", style = MaterialTheme.typography.labelLarge.copy(color = palette.muted))
                    highlights.forEach { hl ->
                        val swatchColor = parseHexColor(hl.colorHex, Color(0xFFFDE68A))
                        SanctuaryCard(
                            onClick = {
                                onJumpToHighlight(hl)
                                onDismiss()
                            },
                            containerColor = palette.surfaceFloating,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 3.dp)
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "„${hl.text}“",
                                            style = MaterialTheme.typography.bodySmall.copy(color = palette.text),
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (hl.note.isNotBlank()) {
                                            Text(
                                                text = hl.note,
                                                style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (hl.tags.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                hl.tags.forEach { tag ->
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = palette.surface,
                                                        border = BorderStroke(1.dp, palette.border)
                                                    ) {
                                                        Text(
                                                            text = "#$tag",
                                                            style = MaterialTheme.typography.labelSmall.copy(color = palette.accent),
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (onEditHighlight != null) {
                                        IconButton(onClick = { onEditHighlight(hl) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = "Markierung bearbeiten",
                                                tint = palette.muted,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onRemoveHighlight(hl) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Markierung entfernen",
                                            tint = palette.danger,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (suggestions.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Sätze aus „${currentChapterTitle.ifBlank { "Kapitel ${currentChapterIndex + 1}" }}“ antippbar markieren",
                        style = MaterialTheme.typography.labelLarge.copy(color = palette.muted)
                    )
                    suggestions.forEach { sentence ->
                        val alreadyMarked = highlights.any { it.text.equals(sentence, ignoreCase = true) }
                        SanctuaryCard(
                            onClick = {
                                if (!alreadyMarked) {
                                    onAddHighlight(sentence, selectedColor)
                                }
                            },
                            containerColor = if (alreadyMarked) parseHexColor(selectedColor).copy(alpha = 0.28f) else palette.surfaceFloating,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = sentence,
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.text),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    editingBookmark?.let { bm ->
        var editLabel by remember(bm.id) { mutableStateOf(bm.label) }
        var editNote by remember(bm.id) { mutableStateOf(bm.note) }
        var editCat by remember(bm.id) { mutableStateOf(BookmarkCategory.fromId(bm.category)) }
        var editPinned by remember(bm.id) { mutableStateOf(bm.pinned) }
        AlertDialog(
            onDismissRequest = { editingBookmark = null },
            shape = RoundedCornerShape(14.dp),
            containerColor = palette.surface,
            tonalElevation = 0.dp,
            title = { Text("Lesezeichen bearbeiten", color = palette.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SanctuaryDropdown(
                        label = "Kategorie",
                        selected = editCat,
                        options = BookmarkCategory.entries.map { SanctuaryDropdownOption(it, it.label) },
                        onSelect = { editCat = it }
                    )
                    SanctuaryTonalTextField(
                        value = editLabel,
                        onValueChange = { editLabel = it },
                        label = { Text("Bezeichnung") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    SanctuaryTonalTextField(
                        value = editNote,
                        onValueChange = { editNote = it },
                        label = { Text("Notiz") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Favorit", style = MaterialTheme.typography.bodyMedium.copy(color = palette.text))
                        Switch(checked = editPinned, onCheckedChange = { editPinned = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateBookmark(
                            bm.copy(
                                label = editLabel.trim(),
                                note = editNote.trim(),
                                category = editCat.id,
                                pinned = editPinned
                            )
                        )
                        editingBookmark = null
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
            },
            dismissButton = {
                TextButton(onClick = { editingBookmark = null }) {
                    Text("Abbrechen", color = palette.muted)
                }
            }
        )
    }
}

/**
 * Notizen-Sheet für den Lesemodus: listet alle Textmarker MIT Notiz (plus reine Notizen),
 * tippen springt zur Stelle, Papierkorb löscht den Eintrag.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderNotesSheet(
    highlights: List<com.example.data.TextHighlight>,
    onJumpTo: (com.example.data.TextHighlight) -> Unit,
    onDelete: (com.example.data.TextHighlight) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val notes = remember(highlights) { highlights.filter { it.note.isNotBlank() } }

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Notizen (${notes.size})",
                style = MaterialTheme.typography.headlineSmall.copy(color = palette.text)
            )
            if (notes.isEmpty()) {
                Text(
                    text = "Keine Notizen.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    notes.forEach { hl ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(palette.surfaceFloating)
                                .clickable { onJumpTo(hl) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "„" + hl.text.take(70) + if (hl.text.length > 70) "…" else "" + "“",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = palette.muted,
                                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                                    ),
                                    maxLines = 2,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onDelete(hl) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Notiz löschen",
                                        tint = palette.danger
                                    )
                                }
                            }
                            Text(
                                text = hl.note,
                                style = MaterialTheme.typography.bodyMedium.copy(color = palette.text)
                            )
                        }
                    }
                }
            }
        }
    }
}
