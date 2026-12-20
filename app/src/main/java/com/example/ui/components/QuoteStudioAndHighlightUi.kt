package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CropPortrait
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DomainType
import com.example.data.JournalEntry
import com.example.data.TextHighlight
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.parseHexColor
import com.example.ui.theme.rememberTonalPressColor

/**
 * Helper to build an editorial attribution string from a Sanctuary entry
 * (e.g., "Andrew Murray — Die Schule des Gebetes").
 */
fun buildDefaultQuoteAttribution(title: String, subtitle: String): String {
    val cleanTitle = title.trim()
    val cleanSub = subtitle.trim()
    return when {
        cleanSub.isNotBlank() && cleanTitle.isNotBlank() -> "$cleanSub — $cleanTitle"
        cleanTitle.isNotBlank() -> cleanTitle
        else -> cleanSub
    }
}

/**
 * Domain-aware editorial attribution for all Sanctuary entry types
 * (eBook, Bibelnotiz, Predigt, Journal, Traum, Gesicht, Eindruck).
 */
fun buildEntryQuoteAttribution(entry: JournalEntry): String {
    val title = entry.title.trim().ifBlank { entry.domain.label }
    val sub = entry.subtitle.trim()
    val ref = entry.bibleRef?.label.orEmpty().trim().ifBlank { entry.primaryText.trim() }
    val dateLabel = if (entry.date.isNotBlank()) formatGermanDate(entry.date) else ""
    return when (entry.domain) {
        DomainType.EBOOK -> buildDefaultQuoteAttribution(title, sub)
        DomainType.BIBELNOTIZ -> when {
            ref.isNotBlank() && !title.contains(ref, ignoreCase = true) -> "$title · $ref"
            sub.isNotBlank() -> "$sub — $title"
            else -> "$title — Bibelnotiz"
        }
        DomainType.PREDIGT -> when {
            sub.isNotBlank() -> "$title — $sub"
            ref.isNotBlank() -> "$title · $ref"
            dateLabel.isNotBlank() -> "$title · $dateLabel"
            else -> "$title — Predigt"
        }
        DomainType.JOURNAL,
        DomainType.TRAUM,
        DomainType.GESICHT,
        DomainType.EINDRUCK -> when {
            sub.isNotBlank() -> "$sub — $title"
            dateLabel.isNotBlank() -> "$title · $dateLabel"
            else -> "$title — ${entry.domain.label}"
        }
    }
}

private val PopoverSwatches = listOf(
    "#FDE68A" to "Gelb",
    "#FECACA" to "Rosé",
    "#BFDBFE" to "Blau",
    "#E9D5FF" to "Violett",
    "#BBF7D0" to "Salbei"
)

/**
 * Floating Retro-Paperism highlight popover bar with color dots, inline Notiz editor,
 * and Tag picker.
 * Works both for editing an existing [TextHighlight] AND for creating a new highlight
 * from a long-pressed paragraph in the eBook/entry Reader.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderHighlightPopoverDialog(
    existingHighlight: TextHighlight?,
    initialText: String,
    paragraphSentences: List<String> = emptyList(),
    availableTags: List<String> = emptyList(),
    onSaveNew: (text: String, colorHex: String, note: String, tags: List<String>) -> Unit,
    onUpdateExisting: (TextHighlight) -> Unit,
    onDeleteExisting: ((TextHighlight) -> Unit)? = null,
    onCopyQuote: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val isCreating = existingHighlight == null

    var activeQuote by remember(existingHighlight?.id, initialText) {
        mutableStateOf((existingHighlight?.text ?: initialText).trim())
    }
    var selectedColor by remember(existingHighlight?.id) {
        mutableStateOf(existingHighlight?.colorHex ?: PopoverSwatches.first().first)
    }
    var noteText by remember(existingHighlight?.id) {
        mutableStateOf(existingHighlight?.note.orEmpty())
    }
    var selectedTags by remember(existingHighlight?.id) {
        mutableStateOf(existingHighlight?.tags ?: emptyList())
    }
    var customTagInput by remember { mutableStateOf("") }
    var activePanel by remember { mutableStateOf<String?>(null) } // null | "note" | "tag"

    val swatchColor = parseHexColor(selectedColor, Color(0xFFFDE68A))
    val highlightWash = swatchColor.copy(alpha = if (palette.isDark) 0.30f else 0.52f)

    fun persistExistingUpdate(
        colorHex: String = selectedColor,
        note: String = noteText,
        tags: List<String> = selectedTags
    ) {
        val current = existingHighlight ?: return
        onUpdateExisting(
            current.copy(
                colorHex = colorHex,
                note = note.trim(),
                tags = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Floating Editorial Action Popover Bar (with color dots + Notiz | Tag | Zitat-Karte)
                val barShape = RoundedCornerShape(14.dp)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = barShape,
                        color = palette.surfaceFloating,
                        border = BorderStroke(1.dp, palette.border),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("highlight_floating_popover")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            // Color dots with double-ring active indicator
                            PopoverSwatches.forEach { (hex, name) ->
                                val dotColor = parseHexColor(hex)
                                val isSelected = selectedColor.equals(hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            selectedColor = hex
                                            if (!isCreating) {
                                                persistExistingUpdate(colorHex = hex)
                                            }
                                        }
                                        .testTag("popover_color_$name"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (isSelected) 28.dp else 24.dp)
                                            .clip(CircleShape)
                                            .then(
                                                if (isSelected) {
                                                    Modifier
                                                        .border(1.5.dp, palette.text.copy(alpha = 0.58f), CircleShape)
                                                        .padding(3.dp)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clip(CircleShape)
                                            .background(dotColor)
                                            .border(0.8.dp, palette.border, CircleShape)
                                    )
                                }
                            }

                            // Delicate 1dp hairline divider
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .width(1.dp)
                                    .height(28.dp)
                                    .background(palette.borderStrong)
                            )

                            PopoverActionItem(
                                icon = Icons.Outlined.Edit,
                                label = "Notiz",
                                active = activePanel == "note",
                                hasBadgeDot = noteText.isNotBlank(),
                                onClick = { activePanel = if (activePanel == "note") null else "note" },
                                testTag = "popover_action_note"
                            )

                            PopoverActionItem(
                                icon = Icons.Outlined.LocalOffer,
                                label = if (selectedTags.isNotEmpty()) "Tag (${selectedTags.size})" else "Tag",
                                active = activePanel == "tag",
                                hasBadgeDot = selectedTags.isNotEmpty(),
                                onClick = { activePanel = if (activePanel == "tag") null else "tag" },
                                testTag = "popover_action_tag"
                            )
                        }
                    }

                    // Crisp speech-bubble pointer triangle connecting popover to highlighted passage
                    val pointerFill = palette.surfaceFloating
                    val pointerStroke = palette.border
                    Canvas(modifier = Modifier.size(width = 18.dp, height = 8.dp)) {
                        val path = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(size.width * 0.5f, size.height)
                            lineTo(size.width, 0f)
                            close()
                        }
                        drawPath(path, color = pointerFill)
                        drawLine(
                            color = pointerStroke,
                            start = Offset(0f, 0f),
                            end = Offset(size.width * 0.5f, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawLine(
                            color = pointerStroke,
                            start = Offset(size.width * 0.5f, size.height),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }

                // 2. Highlighted Passage & Inline Note / Tag Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.bg,
                    border = BorderStroke(1.dp, palette.border),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Optional sentence picker when creating from a multi-sentence paragraph
                        if (isCreating && paragraphSentences.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val fullClean = initialText.trim()
                                FilterPillChip(
                                    label = "Ganzer Absatz",
                                    selected = activeQuote == fullClean,
                                    onClick = { activeQuote = fullClean }
                                )
                                paragraphSentences.forEachIndexed { idx, sent ->
                                    FilterPillChip(
                                        label = "Satz ${idx + 1}",
                                        selected = activeQuote == sent,
                                        onClick = { activeQuote = sent }
                                    )
                                }
                            }
                        }

                        // Highlighted quote preview (warm editorial serif on translucent highlighter paper wash)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(highlightWash)
                                .padding(horizontal = 13.dp, vertical = 11.dp)
                        ) {
                            Text(
                                text = activeQuote,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = LoraFontFamily,
                                    color = palette.text,
                                    lineHeight = 25.sp
                                ),
                                maxLines = 7,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Existing note & tag summary pills when panels are collapsed
                        if (activePanel == null && (noteText.isNotBlank() || selectedTags.isNotEmpty())) {
                            if (noteText.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.surface)
                                        .clickable { activePanel = "note" }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.StickyNote2,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(15.dp)
                                    )
                                    Text(
                                        text = noteText,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = palette.text,
                                            lineHeight = 19.sp
                                        ),
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (selectedTags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    selectedTags.forEach { tag ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(palette.navActiveBg)
                                                .border(1.dp, palette.border, RoundedCornerShape(7.dp))
                                                .clickable { activePanel = "tag" }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = "#$tag",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = palette.navActiveFg,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Expandable inline Note editor
                        AnimatedVisibility(
                            visible = activePanel == "note",
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Persönliche Notiz zur Stelle",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = palette.muted,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                SanctuaryCompactInput(
                                    value = noteText,
                                    onValueChange = { noteText = it },
                                    placeholder = "Gedanken, Gebet oder Querverweis festhalten …",
                                    singleLine = false,
                                    testTag = "highlight_note_input"
                                )
                                if (!isCreating) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Button(
                                            onClick = {
                                                persistExistingUpdate()
                                                activePanel = null
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.ctaBg,
                                                contentColor = palette.ctaText
                                            ),
                                            shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius),
                                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .height(SanctuaryControlTokens.ControlHeight)
                                                .testTag("highlight_note_save_button")
                                        ) {
                                            Text("Notiz speichern", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }

                        // Expandable inline Tag editor
                        AnimatedVisibility(
                            visible = activePanel == "tag",
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Tags für diese Markierung",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = palette.muted,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SanctuaryCompactInput(
                                        value = customTagInput,
                                        onValueChange = { customTagInput = it },
                                        placeholder = "Neues Tag (z. B. Gebet, Gnade)…",
                                        leadingIcon = Icons.Outlined.LocalOffer,
                                        singleLine = true,
                                        testTag = "highlight_tag_input",
                                        modifier = Modifier.weight(1f)
                                    )
                                    SanctuaryGlassIconButton(
                                        icon = Icons.Outlined.Add,
                                        contentDescription = "Tag hinzufügen",
                                        active = customTagInput.trim().isNotBlank(),
                                        enabled = customTagInput.trim().isNotBlank(),
                                        onClick = {
                                            val clean = customTagInput.trim().trimStart('#')
                                            if (clean.isNotBlank() && selectedTags.none { it.equals(clean, ignoreCase = true) }) {
                                                val next = selectedTags + clean
                                                selectedTags = next
                                                customTagInput = ""
                                                if (!isCreating) persistExistingUpdate(tags = next)
                                            }
                                        },
                                        modifier = Modifier.testTag("highlight_tag_add_button")
                                    )
                                }

                                val quickSuggestions = remember(availableTags, selectedTags) {
                                    (selectedTags + listOf("Gebet", "Glaube", "Gnade", "Weisheit", "Trost", "Zitat") + availableTags)
                                        .map { it.trim() }
                                        .filter { it.isNotBlank() }
                                        .distinctBy { it.lowercase() }
                                        .take(12)
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    quickSuggestions.forEach { tag ->
                                        val active = selectedTags.any { it.equals(tag, ignoreCase = true) }
                                        FilterPillChip(
                                            label = "#$tag",
                                            selected = active,
                                            onClick = {
                                                val next = if (active) {
                                                    selectedTags.filterNot { it.equals(tag, ignoreCase = true) }
                                                } else {
                                                    selectedTags + tag
                                                }
                                                selectedTags = next
                                                if (!isCreating) persistExistingUpdate(tags = next)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom compact utility row (Copy / Save or Delete / Close)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SanctuaryGlassIconButton(
                                    icon = Icons.Outlined.ContentCopy,
                                    contentDescription = "Zitat kopieren",
                                    onClick = { onCopyQuote(activeQuote) },
                                    modifier = Modifier.testTag("popover_copy_quote")
                                )
                                if (!isCreating && onDeleteExisting != null) {
                                    SanctuaryGlassIconButton(
                                        icon = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Markierung entfernen",
                                        tint = palette.danger,
                                        onClick = {
                                            onDeleteExisting(existingHighlight)
                                            onDismiss()
                                        },
                                        modifier = Modifier.testTag("popover_delete_highlight")
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isCreating) {
                                    Button(
                                        onClick = {
                                            if (activeQuote.isNotBlank()) {
                                                onSaveNew(activeQuote, selectedColor, noteText.trim(), selectedTags)
                                                onDismiss()
                                            }
                                        },
                                        enabled = activeQuote.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.ctaBg,
                                            contentColor = palette.ctaText
                                        ),
                                        shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius),
                                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(SanctuaryControlTokens.ControlHeight)
                                            .testTag("popover_save_new_highlight")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "Markieren",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                } else {
                                    SanctuaryGlassIconButton(
                                        icon = Icons.Outlined.Close,
                                        contentDescription = "Schließen",
                                        onClick = {
                                            persistExistingUpdate()
                                            onDismiss()
                                        },
                                        modifier = Modifier.testTag("popover_close_button")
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
private fun PopoverActionItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    hasBadgeDot: Boolean = false,
    accentTint: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalSanctuaryColors.current
    val interaction = remember { MutableInteractionSource() }
    val baseBg = if (active) palette.navActiveBg else Color.Transparent
    val bgColor = rememberTonalPressColor(baseBg, interaction)
    val fg = when {
        active -> palette.navActiveFg
        accentTint -> palette.accent
        else -> palette.text
    }
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(SanctuaryControlTokens.InnerCornerRadius))
            .background(bgColor)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            if (hasBadgeDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                lineHeight = 12.sp,
                color = fg,
                fontWeight = if (active || accentTint) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}


/**
 * Splits a Markdown/plain paragraph into clean selectable sentences for quick highlighting.
 */
fun extractSelectableSentences(paragraphText: String): List<String> {
    val clean = paragraphText.replace(Regex("""\s+"""), " ").trim()
    if (clean.length < 24) return listOfNotNull(clean.takeIf { it.isNotBlank() })
    val parts = clean
        .split(Regex("""(?<=[.!?»"“])\s+"""))
        .map { it.trim() }
        .filter { it.length >= 10 }
    return if (parts.size >= 2) parts.take(8) else listOf(clean)
}
