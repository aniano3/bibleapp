package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CollectionItem
import com.example.data.DomainType
import com.example.data.JournalEntry
import com.example.data.PersonItem
import com.example.domain.BibleParser
import com.example.domain.MarkdownParser
import com.example.domain.PersonMatcher
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.rememberTonalPressColor

private val cardHeadingStripRegex = Regex("""^#+\s+""", RegexOption.MULTILINE)
private val cardSpaceRegex = Regex("""\s+""")

private fun excerptForCard(primary: String, fallback: String, maxChars: Int = 155): String {
    val src = primary.ifBlank { fallback }
    if (src.isBlank()) return ""
    val head = if (src.length > 360) src.substring(0, 360) else src
    return MarkdownParser.stripInlineFormatting(head)
        .replace(cardHeadingStripRegex, "")
        .replace(cardSpaceRegex, " ")
        .trim()
        .take(maxChars)
}

@Composable
private fun PinStarButton(
    pinned: Boolean,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onTogglePin),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (pinned) Icons.Rounded.Star else Icons.Outlined.StarOutline,
            contentDescription = if (pinned) "Anheftung entfernen" else "Anheften",
            tint = if (pinned) palette.star else palette.muted.copy(alpha = 0.55f),
            modifier = Modifier.size(16.dp)
        )
    }
}

// =============================================================================
// 1. PREDIGTEN — Kanzel-Karten, Archiv-Tabelle & Raster
// =============================================================================

@Composable
fun SermonListCard(
    entry: JournalEntry,
    collection: CollectionItem?,
    zebraAlternate: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.PREDIGT)
    val (stBg, stFg) = palette.statusColors(entry.status)
    val contentPreview = remember(entry.id, entry.updated, entry.content) {
        excerptForCard("", entry.content, 150)
    }
    val interaction = remember { MutableInteractionSource() }
    val cardBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(0.dp))
            .background(cardBg)
            // kein Rahmen (Flat)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("sermon_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(entry.status.label, stBg, stFg)
                    if (entry.targetMinutes > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(spec.bg)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = spec.fg,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${entry.targetMinutes} Min.",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = spec.fg,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                    if (entry.date.isNotBlank()) {
                        Text(
                            text = formatGermanDate(entry.date),
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                            maxLines = 1
                        )
                    }
                }
                PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
            }

            HighlightedText(
                text = entry.title.ifBlank { "Ohne Titel" },
                query = searchHighlight,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = LoraFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text
                ),
                maxLines = 2
            )

            if (contentPreview.isNotBlank()) {
                HighlightedText(
                    text = contentPreview,
                    query = searchHighlight,
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
fun SermonArchiveCompactRow(
    entry: JournalEntry,
    collection: CollectionItem?,
    zebraAlternate: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.PREDIGT)
    val (stBg, stFg) = palette.statusColors(entry.status)
    val interaction = remember { MutableInteractionSource() }
    val rowBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("sermon_compact_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(spec.bg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (entry.targetMinutes > 0) "${entry.targetMinutes}'" else "—",
                    style = TextStyle(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = spec.fg
                    )
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HighlightedText(
                    text = entry.title.ifBlank { "Ohne Titel" },
                    query = searchHighlight,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    ),
                    maxLines = 1
                )
                if (entry.date.isNotBlank()) {
                    Text(
                        text = formatGermanDate(entry.date),
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            StatusPill(entry.status.label, stBg, stFg)
            PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
        }
    }
}

@Composable
fun SermonGridCard(
    entry: JournalEntry,
    collection: CollectionItem?,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.PREDIGT)
    val (stBg, stFg) = palette.statusColors(entry.status)
    val contentPreview = remember(entry.id, entry.updated, entry.content) {
        excerptForCard("", entry.content, 80)
    }
    val interaction = remember { MutableInteractionSource() }
    val cardBg = rememberTonalPressColor(palette.surface, interaction)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(196.dp)
            .clip(RoundedCornerShape(0.dp))
            .background(cardBg)
            // kein Rahmen (Flat)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("sermon_grid_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(entry.status.label, stBg, stFg, modifier = Modifier.weight(1f, fill = false))
                PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title.ifBlank { "Ohne Titel" },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (contentPreview.isNotBlank()) {
                    Text(
                        text = contentPreview,
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatGermanDate(entry.date),
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.targetMinutes > 0) {
                    StatusPill("${entry.targetMinutes} Min.", spec.bg, spec.fg)
                }
            }
        }
    }
}

// =============================================================================
// 2. TRÄUME — Traum-Chronik, Symbol-Karten & Kompakt
// =============================================================================

@Composable
fun DreamChronicleCard(
    entry: JournalEntry,
    people: List<PersonItem>,
    zebraAlternate: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.TRAUM)
    val matchedPeople = remember(entry.id, entry.updated, people) {
        PersonMatcher.extractEntryPeople(entry, people)
    }
    val excerpt = remember(entry.id, entry.updated, entry.content) {
        excerptForCard("", entry.content, 165)
    }
    val interaction = remember { MutableInteractionSource() }
    val cardBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(0.dp))
            .background(cardBg)
            // kein Rahmen (Flat)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("dream_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(spec.bg)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Bedtime,
                                contentDescription = null,
                                tint = spec.fg,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Traum",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = spec.fg,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                    if (entry.date.isNotBlank()) {
                        Text(
                            text = formatGermanDate(entry.date),
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                            maxLines = 1
                        )
                    }
                }
                PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
            }

            HighlightedText(
                text = entry.title.ifBlank { "Traum ohne Titel" },
                query = searchHighlight,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = LoraFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text
                ),
                maxLines = 2
            )

            if (excerpt.isNotBlank()) {
                HighlightedText(
                    text = excerpt,
                    query = searchHighlight,
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                    maxLines = 2
                )
            }

            if (matchedPeople.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    matchedPeople.take(4).forEach { p ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.surfaceFloating)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = palette.muted,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.labelSmall.copy(color = palette.text),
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

@Composable
fun DreamSymbolGridCard(
    entry: JournalEntry,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.TRAUM)
    val interaction = remember { MutableInteractionSource() }
    val cardBg = rememberTonalPressColor(palette.surface, interaction)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(206.dp)
            .clip(RoundedCornerShape(0.dp))
            .background(cardBg)
            // kein Rahmen (Flat)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("dream_symbol_grid_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(6.dp))
                        .background(spec.bg)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Bedtime,
                            contentDescription = null,
                            tint = spec.fg,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = formatGermanDate(entry.date).ifBlank { "Traum" },
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = spec.fg,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title.ifBlank { "Traum" },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = excerptForCard("", entry.content, 85),
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun DreamCompactRow(
    entry: JournalEntry,
    zebraAlternate: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.TRAUM)
    val interaction = remember { MutableInteractionSource() }
    val rowBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("dream_compact_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(spec.bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Bedtime, null, tint = spec.fg, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HighlightedText(
                    text = entry.title.ifBlank { "Traum" },
                    query = searchHighlight,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    ),
                    maxLines = 1
                )
                val meta = if (entry.date.isNotBlank()) formatGermanDate(entry.date) else "Traum"
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
        }
    }
}

// =============================================================================
// 3. GESICHTE — Prüfungs-Karten, Raster & Kompakt
// =============================================================================

@Composable
fun VisionDiscernmentCard(
    entry: JournalEntry,
    people: List<PersonItem>,
    zebraAlternate: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.GESICHT)
    val bibleLabel = BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText)
    val matchedPeople = remember(entry.id, entry.updated, people) {
        PersonMatcher.extractEntryPeople(entry, people)
    }
    val bodyExcerpt = remember(entry.id, entry.updated, entry.content) {
        excerptForCard("", entry.content, 150)
    }
    val interaction = remember { MutableInteractionSource() }
    val cardBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(0.dp))
            .background(cardBg)
            // kein Rahmen (Flat)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("vision_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(spec.bg)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Visibility,
                                contentDescription = null,
                                tint = spec.fg,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Gesicht",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = spec.fg,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                    if (entry.date.isNotBlank()) {
                        Text(
                            text = formatGermanDate(entry.date),
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                            maxLines = 1
                        )
                    }
                }
                PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
            }

            HighlightedText(
                text = entry.title.ifBlank { "Gesicht" },
                query = searchHighlight,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = LoraFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text
                ),
                maxLines = 2
            )

            if (bodyExcerpt.isNotBlank()) {
                HighlightedText(
                    text = bodyExcerpt,
                    query = searchHighlight,
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                    maxLines = 2
                )
            }

            if (bibleLabel.isNotBlank() || matchedPeople.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (bibleLabel.isNotBlank()) {
                        StatusPill("📖 $bibleLabel", palette.verseBg, palette.verseText)
                    }
                    matchedPeople.take(3).forEach { p ->
                        StatusPill(p.name, palette.surfaceFloating, palette.text)
                    }
                }
            }
        }
    }
}

@Composable
fun VisionGridCard(
    entry: JournalEntry,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.GESICHT)
    val bibleLabel = BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText)
    val interaction = remember { MutableInteractionSource() }
    val cardBg = rememberTonalPressColor(palette.surface, interaction)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(194.dp)
            .clip(RoundedCornerShape(0.dp))
            .background(cardBg)
            // kein Rahmen (Flat)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("vision_grid_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill("Gesicht", spec.bg, spec.fg, modifier = Modifier.weight(1f, fill = false))
                PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title.ifBlank { "Gesicht" },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (bibleLabel.isNotBlank()) {
                    Text(
                        text = bibleLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.verseText,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatGermanDate(entry.date),
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                )
            }
        }
    }
}

@Composable
fun VisionCompactRow(
    entry: JournalEntry,
    zebraAlternate: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.GESICHT)
    val bibleLabel = BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText)
    val interaction = remember { MutableInteractionSource() }
    val rowBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("vision_compact_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(spec.bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Visibility,
                    contentDescription = null,
                    tint = spec.fg,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HighlightedText(
                    text = entry.title.ifBlank { "Gesicht" },
                    query = searchHighlight,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    ),
                    maxLines = 1
                )
                val sub = buildString {
                    if (entry.date.isNotBlank()) append(formatGermanDate(entry.date))
                    if (bibleLabel.isNotBlank()) append(" · $bibleLabel")
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
        }
    }
}

// =============================================================================
// 3b. EINDRÜCKE — Schnelle Impuls-Karten, Raster & Kompakt
// =============================================================================

@Composable
fun ImpressionChronicleCard(
    entry: JournalEntry,
    people: List<PersonItem>,
    zebraAlternate: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.EINDRUCK)
    val bibleLabel = BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText)
    val matchedPeople = remember(entry.id, entry.updated, people) {
        PersonMatcher.extractEntryPeople(entry, people)
    }
    val bodyExcerpt = remember(entry.id, entry.updated, entry.content) {
        excerptForCard("", entry.content, 150)
    }
    val interaction = remember { MutableInteractionSource() }
    val cardBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(0.dp))
            .background(cardBg)
            // kein Rahmen (Flat)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("impression_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(spec.bg)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Bolt,
                                contentDescription = null,
                                tint = spec.fg,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Eindruck",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = spec.fg,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                    if (entry.date.isNotBlank()) {
                        Text(
                            text = formatGermanDate(entry.date),
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                            maxLines = 1
                        )
                    }
                }
                PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
            }

            HighlightedText(
                text = entry.title.ifBlank { "Eindruck" },
                query = searchHighlight,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = LoraFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text
                ),
                maxLines = 2
            )
            if (bodyExcerpt.isNotBlank()) {
                HighlightedText(
                    text = bodyExcerpt,
                    query = searchHighlight,
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                    maxLines = 2
                )
            }
            if (bibleLabel.isNotBlank() || matchedPeople.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (bibleLabel.isNotBlank()) {
                        StatusPill("📖 $bibleLabel", palette.verseBg, palette.verseText)
                    }
                    matchedPeople.take(3).forEach { p ->
                        StatusPill(p.name, palette.surfaceFloating, palette.text)
                    }
                }
            }
        }
    }
}

@Composable
fun ImpressionGridCard(
    entry: JournalEntry,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.EINDRUCK)
    val bibleLabel = BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText)
    val interaction = remember { MutableInteractionSource() }
    val cardBg = rememberTonalPressColor(palette.surface, interaction)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(194.dp)
            .clip(RoundedCornerShape(0.dp))
            .background(cardBg)
            // kein Rahmen (Flat)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("impression_grid_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill("Eindruck", spec.bg, spec.fg, modifier = Modifier.weight(1f, fill = false))
                PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title.ifBlank { "Eindruck" },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (bibleLabel.isNotBlank()) {
                    Text(
                        text = bibleLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.verseText,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = formatGermanDate(entry.date),
                style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
            )
        }
    }
}

@Composable
fun ImpressionCompactRow(
    entry: JournalEntry,
    zebraAlternate: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.EINDRUCK)
    val bibleLabel = BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText)
    val interaction = remember { MutableInteractionSource() }
    val rowBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("impression_compact_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(spec.bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = spec.fg,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HighlightedText(
                    text = entry.title.ifBlank { "Eindruck" },
                    query = searchHighlight,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    ),
                    maxLines = 1
                )
                val sub = buildString {
                    if (entry.date.isNotBlank()) append(formatGermanDate(entry.date))
                    if (bibleLabel.isNotBlank()) append(" · $bibleLabel")
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
        }
    }
}

// =============================================================================
// 4. BIBELNOTIZEN — Exegese-Liste, Bibel-Index & Raster
// =============================================================================

@Composable
fun BibleStudyCard(
    entry: JournalEntry,
    collection: CollectionItem?,
    zebraAlternate: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.BIBELNOTIZ)
    val bookName = remember(entry.bibleRef, entry.primaryText) { extractCanonicalBibleBook(entry) }
    val testament = remember(bookName) { bookName?.let { BibleParser.BOOK_BY_NAME[it]?.testament?.uppercase() } }
    val refLabel = BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText).ifBlank { "Allgemeine Notiz" }
    val excerpt = remember(entry.id, entry.updated, entry.content) {
        excerptForCard("", entry.content, 160)
    }
    val interaction = remember { MutableInteractionSource() }
    val cardBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(0.dp))
            .background(cardBg)
            // kein Rahmen (Flat)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("bible_note_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (testament != null) {
                        StatusPill(
                            label = testament,
                            bg = spec.bg,
                            fg = spec.fg
                        )
                    }
                    StatusPill(
                        label = refLabel,
                        bg = palette.verseBg,
                        fg = palette.verseText
                    )
                    StatusPill(
                        label = entry.noteType.label,
                        bg = palette.surfaceFloating,
                        fg = palette.muted
                    )
                }
                PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
            }

            HighlightedText(
                text = entry.title.ifBlank { refLabel },
                query = searchHighlight,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = LoraFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text
                ),
                maxLines = 2
            )

            if (excerpt.isNotBlank()) {
                HighlightedText(
                    text = excerpt,
                    query = searchHighlight,
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                    maxLines = 2
                )
            }

            if (entry.date.isNotBlank()) {
                Text(
                    text = formatGermanDate(entry.date),
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                )
            }
        }
    }
}

@Composable
fun BibleIndexCompactRow(
    entry: JournalEntry,
    zebraAlternate: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val refLabel = BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText).ifBlank { "Allg." }
    val interaction = remember { MutableInteractionSource() }
    val rowBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("bible_index_row_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(88.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(palette.verseBg)
            ) {
                Text(
                    text = refLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.verseText,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HighlightedText(
                    text = entry.title.ifBlank { refLabel },
                    query = searchHighlight,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    ),
                    maxLines = 1
                )
                Text(
                    text = "${entry.noteType.label} · ${formatGermanDate(entry.date)}",
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1
                )
            }
            PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
        }
    }
}

@Composable
fun BibleStudyGridCard(
    entry: JournalEntry,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.BIBELNOTIZ)
    val refLabel = BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText).ifBlank { "Notiz" }
    val excerpt = remember(entry.id, entry.updated, entry.content) {
        excerptForCard("", entry.content, 85)
    }
    val interaction = remember { MutableInteractionSource() }
    val cardBg = rememberTonalPressColor(palette.surface, interaction)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(192.dp)
            .clip(RoundedCornerShape(0.dp))
            .background(cardBg)
            // kein Rahmen (Flat)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("bible_grid_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(refLabel, palette.verseBg, palette.verseText, modifier = Modifier.weight(1f, fill = false))
                PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title.ifBlank { refLabel },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (excerpt.isNotBlank()) {
                    Text(
                        text = excerpt,
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(entry.noteType.label, spec.bg, spec.fg)
                Text(
                    text = formatGermanDate(entry.date),
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                )
            }
        }
    }
}

// =============================================================================
// 5. JOURNAL — Tagebuch-Chronik mit Kalender-Kachel, Kompakt & Raster
// =============================================================================

private fun splitCalendarParts(isoDate: String): Triple<String, String, String> {
    val clean = isoDate.trim()
    if (clean.length >= 10 && clean[4] == '-' && clean[7] == '-') {
        val day = clean.substring(8, 10)
        val mon = when (clean.substring(5, 7)) {
            "01" -> "JAN"
            "02" -> "FEB"
            "03" -> "MÄR"
            "04" -> "APR"
            "05" -> "MAI"
            "06" -> "JUN"
            "07" -> "JUL"
            "08" -> "AUG"
            "09" -> "SEP"
            "10" -> "OKT"
            "11" -> "NOV"
            "12" -> "DEZ"
            else -> clean.substring(5, 7)
        }
        val year = clean.substring(0, 4)
        return Triple(day, mon, year)
    }
    return Triple("—", "TAG", "")
}

@Composable
fun JournalEditorialCard(
    entry: JournalEntry,
    collection: CollectionItem?,
    zebraAlternate: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.JOURNAL)
    val (day, mon, year) = remember(entry.date) { splitCalendarParts(entry.date) }
    val excerpt = remember(entry.id, entry.updated, entry.content) {
        excerptForCard("", entry.content, 155)
    }
    val interaction = remember { MutableInteractionSource() }
    val cardBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(0.dp))
            .background(cardBg)
            // kein Rahmen (Flat)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("journal_card_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(spec.bg)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = mon,
                        style = TextStyle(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.7.sp,
                            color = spec.fg
                        )
                    )
                    Text(
                        text = day,
                        style = TextStyle(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            color = palette.text
                        )
                    )
                    if (year.isNotBlank()) {
                        Text(
                            text = year,
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.sp,
                                color = palette.muted
                            )
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    HighlightedText(
                        text = entry.title.ifBlank { "Tagebucheintrag" },
                        query = searchHighlight,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = LoraFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.text
                        ),
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                    PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
                }

                if (collection != null) {
                    JournalBadge(collection = collection)
                }

                if (excerpt.isNotBlank()) {
                    HighlightedText(
                        text = excerpt,
                        query = searchHighlight,
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                        maxLines = 3
                    )
                }
            }
        }
    }
}

@Composable
fun JournalCompactRow(
    entry: JournalEntry,
    collection: CollectionItem?,
    zebraAlternate: Boolean,
    searchHighlight: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.JOURNAL)
    val (day, mon, _) = remember(entry.date) { splitCalendarParts(entry.date) }
    val sub = remember(entry.id, entry.updated, entry.content) {
        excerptForCard("", entry.content, 72)
    }
    val interaction = remember { MutableInteractionSource() }
    val rowBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("journal_compact_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(spec.bg)
            ) {
                Text(
                    text = "$day $mon",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = spec.fg,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HighlightedText(
                        text = entry.title.ifBlank { "Tagebuch" },
                        query = searchHighlight,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = palette.text
                        ),
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (collection != null) {
                        JournalBadge(collection = collection)
                    }
                }
                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
        }
    }
}

@Composable
fun JournalGridCard(
    entry: JournalEntry,
    collection: CollectionItem?,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(DomainType.JOURNAL)
    val excerpt = remember(entry.id, entry.updated, entry.content) {
        excerptForCard("", entry.content, 90)
    }
    val interaction = remember { MutableInteractionSource() }
    val cardBg = rememberTonalPressColor(palette.surface, interaction)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(0.dp))
            .background(cardBg)
            // kein Rahmen (Flat)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("journal_grid_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    formatGermanDate(entry.date).ifBlank { "Journal" },
                    spec.bg,
                    spec.fg,
                    modifier = Modifier.weight(1f, fill = false)
                )
                PinStarButton(pinned = entry.pinned, onTogglePin = onTogglePin)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title.ifBlank { "Tagebucheintrag" },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.text
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (excerpt.isNotBlank()) {
                    Text(
                        text = excerpt,
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${MarkdownParser.estimateReadingMinutesForLength(entry.effectiveContentLength)} Min.",
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1
                )
                if (collection != null) {
                    JournalBadge(collection = collection)
                }
            }
        }
    }
}

