package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ImportExport
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MenuOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CollectionItem
import com.example.data.DomainType
import com.example.data.EntryReadingState
import com.example.data.EntryStatus
import com.example.data.FolderSyncConfig
import com.example.data.JournalEntry
import com.example.data.LibraryViewMode
import com.example.data.ThemeMode
import com.example.domain.BibleParser
import com.example.domain.ChapterSplitter
import com.example.domain.MarkdownParser
import com.example.sync.FolderSyncPhase
import com.example.sync.FolderSyncState
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.parseHexColor
import com.example.ui.theme.rememberTonalPressColor
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PrimaryTab(
    val id: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Start", Icons.Outlined.Home),
    EBOOKS("ebooks", "eBook Reader", Icons.Outlined.AutoStories),
    AI_TEACHER("ai_teacher", "Bibellehrer", Icons.Outlined.Psychology),
    DREAMS("dreams", "Träume", Icons.Outlined.Bedtime),
    SERMONS("sermons", "Predigten", Icons.Outlined.RecordVoiceOver),
    VISIONS("visions", "Gesichte", Icons.Outlined.Visibility),
    JOURNAL("journal", "Journal", Icons.Outlined.EditNote)
}

@Composable
fun SanctuaryTopBar(
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    // Kein Hamburger mehr: Sidebars werden per Wisch vom linken (Haupt) bzw. rechten (Kontext) Rand geöffnet.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.bg)
    ) {
        androidx.compose.foundation.layout.Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(6.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(palette.border)
        )
    }
}

@Composable
private fun HeaderStatusIconButton(
    icon: ImageVector,
    isOk: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    isError: Boolean = false
) {
    val palette = LocalSanctuaryColors.current
    val interaction = remember { MutableInteractionSource() }
    val bgColor = rememberTonalPressColor(baseColor = palette.surface, interactionSource = interaction)
    val dotColor by animateColorAsState(
        targetValue = when {
            isError -> palette.danger
            isOk -> palette.success
            else -> palette.muted.copy(alpha = 0.45f)
        },
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "headerStatusDot"
    )

    val statusShape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(SanctuaryControlTokens.ControlHeight)
            .clip(statusShape)
            .background(bgColor)
            .border(1.dp, palette.border, statusShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = palette.text.copy(alpha = 0.86f),
            modifier = Modifier.size(SanctuaryControlTokens.StandaloneIconSize)
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 5.dp, end = 5.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
    }
}



/** Elegante gestrichelte/gepunktete Hairline-Trennlinie für Listen. */
@Composable
fun SanctuaryDashedDivider(
    modifier: Modifier = Modifier,
    color: Color = LocalSanctuaryColors.current.border,
    thickness: Dp = 0.75.dp
) {
    androidx.compose.foundation.Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
    ) {
        val y = size.height / 2f
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(0f, y),
            end = androidx.compose.ui.geometry.Offset(size.width, y),
            strokeWidth = size.height,
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f, 7f), 0f)
        )
    }
}

@Composable
fun SanctuaryCard(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") cornerRadius: Dp = 11.dp,
    containerColor: Color? = null,
    @Suppress("UNUSED_PARAMETER") borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    // Flat & Full-Width: keine Kastenrahmen, keine Rundungen, kein Schatten –
    // nur Inhalt auf der Fläche mit 1dp-Haarlinie darunter.
    val palette = LocalSanctuaryColors.current
    val interaction = remember { MutableInteractionSource() }
    val baseColor = containerColor ?: Color.Transparent
    val resolvedColor = if (onClick != null) {
        rememberTonalPressColor(baseColor = baseColor, interactionSource = interaction)
    } else {
        baseColor
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(resolvedColor)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                } else Modifier
            )
    ) {
        content()
        SanctuaryDashedDivider(color = palette.border)
    }
}

@Composable
fun DomainBadge(
    domain: DomainType,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val spec = palette.domainColors(domain)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(spec.bg)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(spec.fg)
        )
        Text(
            text = domain.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                color = spec.fg
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                color = fg
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun JournalBadge(
    collection: CollectionItem,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val dotColor = parseHexColor(collection.color, palette.accent)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(palette.surfaceFloating)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = collection.name,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                color = palette.text
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SearchAndFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    activeFilterCount: Int,
    onOpenFilters: () -> Unit,
    placeholder: String = "Suchen (Text, Bibelstelle, Person …)",
    showFilterButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SanctuaryCompactInput(
            value = query,
            onValueChange = onQueryChange,
            placeholder = placeholder,
            leadingIcon = Icons.Outlined.Search,
            clearable = true,
            testTag = "search_input",
            modifier = Modifier.weight(1f)
        )

        if (showFilterButton) {
            Box(contentAlignment = Alignment.TopEnd) {
                val filterInteraction = remember { MutableInteractionSource() }
                val baseFill = if (activeFilterCount > 0) palette.navActiveBg else palette.surface
                val filterFill = rememberTonalPressColor(baseFill, filterInteraction)
                val filterShape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(SanctuaryControlTokens.ControlHeight)
                        .clip(filterShape)
                        .background(filterFill)
                        .border(1.dp, palette.border, filterShape)
                        .clickable(interactionSource = filterInteraction, indication = null, onClick = onOpenFilters)
                        .testTag("open_filters_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FilterList,
                        contentDescription = if (activeFilterCount > 0) "Filter ($activeFilterCount aktiv)" else "Filter öffnen",
                        tint = if (activeFilterCount > 0) palette.accent else palette.text,
                        modifier = Modifier.size(SanctuaryControlTokens.StandaloneIconSize)
                    )
                }
                if (activeFilterCount > 0) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp, end = 4.dp)
                            .size(16.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(palette.ctaBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = activeFilterCount.toString(),
                            style = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = palette.ctaText
                            )
                        )
                    }
                }
            }
        }
    }
}

private val previewHeadingStripRegex = Regex("""^#+\s+""", RegexOption.MULTILINE)
private val previewWhitespaceRegex = Regex("""\s+""")

private fun fastEntrySnippet(primary: String, fallback: String, maxChars: Int): String {
    val source = primary.ifBlank { fallback }
    if (source.isBlank()) return ""
    val head = if (source.length > 420) source.substring(0, 420) else source
    return MarkdownParser.stripInlineFormatting(head)
        .replace(previewHeadingStripRegex, "")
        .replace(previewWhitespaceRegex, " ")
        .trim()
        .take(maxChars)
}

@Composable
fun HeroSpotlightCard(
    entry: JournalEntry,
    collection: CollectionItem?,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val domainSpec = palette.domainColors(entry.domain)
    val snippet = remember(entry.id, entry.updated, entry.content) {
        fastEntrySnippet("", entry.content, 190)
    }

    SanctuaryGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hero_spotlight_card"),
        cornerRadius = 11.dp,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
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
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (entry.pinned) "ANGEHEFTET" else "IM FOKUS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            color = palette.accent,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        )
                    )
                    DomainBadge(entry.domain)
                }
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.testTag("hero_pin_button")
                ) {
                    Icon(
                        imageVector = if (entry.pinned) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Anheften umschalten",
                        tint = if (entry.pinned) palette.star else palette.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = entry.title.ifBlank { "Ohne Titel" },
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = LoraFontFamily,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (snippet.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = snippet,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        color = palette.muted,
                        lineHeight = 19.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(7.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (entry.date.isNotBlank()) {
                    Text(
                        text = formatGermanDate(entry.date),
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                    )
                }
                val featuredRef = BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText)
                if ((entry.domain == DomainType.BIBELNOTIZ || entry.domain == DomainType.GESICHT || entry.domain == DomainType.EINDRUCK) &&
                    featuredRef.isNotBlank()
                ) {
                    StatusPill(
                        label = featuredRef,
                        bg = palette.verseBg,
                        fg = palette.verseText
                    )
                }
                if (entry.domain == DomainType.PREDIGT && domainSpec.fg != Color.Unspecified && entry.targetMinutes > 0) {
                    StatusPill(
                        label = "${entry.targetMinutes} Min",
                        bg = palette.surfaceFloating,
                        fg = palette.muted
                    )
                }
            }
        }
    }
}

@Composable
fun EntryRowCard(
    entry: JournalEntry,
    collection: CollectionItem?,
    zebraAlternate: Boolean = false,
    searchHighlight: String = "",
    readingState: EntryReadingState? = null,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onOrganize: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val domainSpec = palette.domainColors(entry.domain)
    val (statusBg, statusFg) = palette.statusColors(entry.status)
    val baseColor = palette.zebraRowBackground(if (zebraAlternate) 1 else 0)

    val previewText = remember(entry.id, entry.updated, entry.content) {
        fastEntrySnippet("", entry.content, 160)
    }

    val rowInteraction = remember { MutableInteractionSource() }
    val rowBg = rememberTonalPressColor(baseColor, rowInteraction)
    val rowShape = RoundedCornerShape(0.dp)  // Flat: volle Breite, keine Rundung
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(rowBg)

            .clickable(interactionSource = rowInteraction, indication = null, onClick = onClick)
            .testTag("entry_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 5.dp)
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
                        DomainBadge(entry.domain)
                        if (EntryStatus.forDomain(entry.domain).isNotEmpty()) {
                            StatusPill(entry.status.label, statusBg, statusFg)
                        }
                        if (entry.date.isNotBlank()) {
                            Text(
                                text = formatGermanDate(entry.date),
                                style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                                maxLines = 1
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onOrganize != null) {
                            IconButton(
                                onClick = onOrganize,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = "In Ordner einordnen",
                                    tint = if (collection != null) parseHexColor(collection.color, palette.accent) else palette.muted.copy(alpha = 0.65f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onTogglePin,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (entry.pinned) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Anheften",
                                tint = if (entry.pinned) palette.star else palette.muted.copy(alpha = 0.55f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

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

                if (entry.domain == DomainType.EBOOK && entry.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    HighlightedText(
                        text = entry.subtitle,
                        query = searchHighlight,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = palette.muted,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }

                if (previewText.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    HighlightedText(
                        text = previewText,
                        query = searchHighlight,
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                        maxLines = 1
                    )
                }

                val allowsBibleRef = entry.domain == DomainType.BIBELNOTIZ || entry.domain == DomainType.GESICHT || entry.domain == DomainType.EINDRUCK
                val refBadge = if (!allowsBibleRef) "" else BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText)
                val folderCol = if (entry.domain == DomainType.JOURNAL || entry.domain == DomainType.EBOOK) collection else null
                val hasMeta = refBadge.isNotBlank() ||
                    folderCol != null ||
                    (entry.domain == DomainType.PREDIGT && entry.targetMinutes > 0) ||
                    (readingState != null && readingState.bookmarks.isNotEmpty())

                if (hasMeta) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (folderCol != null) {
                            JournalBadge(folderCol)
                        }
                        if (refBadge.isNotBlank()) {
                            StatusPill(
                                label = refBadge,
                                bg = palette.verseBg,
                                fg = palette.verseText
                            )
                        }
                        if (entry.domain == DomainType.PREDIGT && entry.targetMinutes > 0) {
                            StatusPill(
                                label = "${entry.targetMinutes} Min",
                                bg = palette.surfaceFloating,
                                fg = palette.muted
                            )
                        }
                        if (readingState != null && readingState.bookmarks.isNotEmpty()) {
                            StatusPill(
                                label = "★ ${readingState.bookmarks.size}",
                                bg = palette.navActiveBg,
                                fg = palette.accent
                            )
                        }
                    }
                }

                if (readingState != null && readingState.progress > 0.01f) {
                    Spacer(Modifier.height(7.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.surfaceFloating)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(readingState.progress.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .background(domainSpec.bar)
                            )
                        }
                        Text(
                            text = "${(readingState.progress * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.muted,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }

@Composable
fun HighlightedText(
    text: String,
    query: String,
    style: TextStyle,
    maxLines: Int = Int.MAX_VALUE,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val trimmed = query.trim()
    if (trimmed.length < 2) {
        Text(
            text = text,
            style = style,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        return
    }
    val annotated = remember(text, trimmed, palette.highlightBg) {
        buildAnnotatedString {
            append(text)
            val lowerText = text.lowercase()
            val lowerQ = trimmed.lowercase()
            var start = 0
            while (true) {
                val idx = lowerText.indexOf(lowerQ, start)
                if (idx < 0) break
                addStyle(
                    SpanStyle(
                        background = palette.highlightBg,
                        fontWeight = FontWeight.Bold
                    ),
                    idx,
                    idx + lowerQ.length
                )
                start = idx + lowerQ.length
            }
        }
    }
    Text(
        text = annotated,
        style = style,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun PaginationBar(
    currentPage: Int,
    totalPages: Int,
    totalCount: Int,
    onPageChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (totalPages <= 1) return
    val palette = LocalSanctuaryColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SanctuaryGlassIconButton(
            icon = Icons.Outlined.ChevronLeft,
            contentDescription = "Vorherige Seite",
            enabled = currentPage > 1,
            onClick = { if (currentPage > 1) onPageChange(currentPage - 1) },
            size = SanctuaryControlTokens.ControlHeight,
            iconSize = SanctuaryControlTokens.StandaloneIconSize
        )

        Text(
            text = "$currentPage / $totalPages · $totalCount",
            style = MaterialTheme.typography.labelLarge.copy(color = palette.text)
        )

        SanctuaryGlassIconButton(
            icon = Icons.Outlined.ChevronRight,
            contentDescription = "Nächste Seite",
            enabled = currentPage < totalPages,
            onClick = { if (currentPage < totalPages) onPageChange(currentPage + 1) },
            size = SanctuaryControlTokens.ControlHeight,
            iconSize = SanctuaryControlTokens.StandaloneIconSize
        )
    }
}

@Immutable
data class SanctuaryDropdownOption<T>(
    val value: T,
    val label: String,
    val dotColor: Color? = null,
    val icon: ImageVector? = null
)

@Composable
fun <T> SanctuaryDropdown(
    selected: T,
    options: List<SanctuaryDropdownOption<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    activeHighlight: Boolean = false,
    placeholder: String = "Auswählen",
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val palette = LocalSanctuaryColors.current
    var expanded by remember { mutableStateOf(false) }

    val selectedOpt = remember(selected, options) {
        options.firstOrNull { it.value == selected }
    }
    val displayText = selectedOpt?.label ?: placeholder
    val triggerShape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
    val triggerInteraction = remember { MutableInteractionSource() }
    val baseFill = if (activeHighlight || expanded) palette.navActiveBg else palette.surface
    val triggerFill = rememberTonalPressColor(baseFill, triggerInteraction)

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .height(SanctuaryControlTokens.ControlHeight)
                .clip(triggerShape)
                .background(triggerFill)
                .border(1.dp, palette.border, triggerShape)
                .clickable(interactionSource = triggerInteraction, indication = null) { expanded = true },
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                selectedOpt?.dotColor?.let { dot ->
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dot)
                    )
                } ?: selectedOpt?.icon?.let { ic ->
                    Icon(
                        imageVector = ic,
                        contentDescription = null,
                        tint = if (activeHighlight) palette.accent else palette.muted,
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Inline single-line label: "• Bereich: eBook"
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (!label.isNullOrBlank()) {
                        Text(
                            text = "$label:",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = palette.muted,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = if (activeHighlight) palette.accent else palette.text,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = label ?: placeholder,
                    tint = if (expanded || activeHighlight) palette.accent else palette.muted,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = palette.surfaceFloating,
            border = BorderStroke(1.dp, palette.border),
            shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.heightIn(max = 360.dp)
        ) {
            options.forEach { opt ->
                val isSelected = opt.value == selected
                val leading: (@Composable () -> Unit)? = when {
                    opt.icon != null -> {
                        {
                            Icon(
                                imageVector = opt.icon,
                                contentDescription = null,
                                tint = if (isSelected) palette.accent else palette.muted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    opt.dotColor != null -> {
                        {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(opt.dotColor)
                            )
                        }
                    }
                    else -> null
                }

                DropdownMenuItem(
                    leadingIcon = leading,
                    text = {
                        Text(
                            text = opt.label,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) palette.accent else palette.text
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(opt.value)
                    }
                )
            }
            if (actionLabel != null && onActionClick != null) {
                Spacer(Modifier.height(4.dp))
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    text = {
                        Text(
                            text = actionLabel,
                            color = palette.accent,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    onClick = {
                        expanded = false
                        onActionClick()
                    }
                )
            }
        }
    }
}

@Composable
fun FilterPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val interaction = remember { MutableInteractionSource() }
    val targetBg by animateColorAsState(
        targetValue = if (selected) palette.ctaBg else palette.surface,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "chipBg"
    )
    val bgColor = rememberTonalPressColor(targetBg, interaction)
    val textColor by animateColorAsState(
        targetValue = if (selected) palette.ctaText else palette.text,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "chipFg"
    )
    val chipShape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(SanctuaryControlTokens.ControlHeight)
            .clip(chipShape)
            .background(bgColor)
            .border(1.dp, if (selected) Color.Transparent else palette.border, chipShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = textColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

fun formatGermanDate(iso: String): String {
    val clean = iso.trim()
    if (clean.length >= 10 && clean[4] == '-' && clean[7] == '-') {
        val y = clean.substring(0, 4)
        val m = clean.substring(5, 7)
        val d = clean.substring(8, 10)
        return "$d.$m.$y"
    }
    return clean
}

fun formatRelativeTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val diffSec = ((System.currentTimeMillis() - epochMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "gerade eben"
        diffSec < 3600 -> "vor ${diffSec / 60} Min."
        diffSec < 86400 -> "vor ${diffSec / 3600} Std."
        diffSec < 86400 * 7 -> "vor ${diffSec / 86400} T."
        else -> "vor ${diffSec / (86400 * 7)} Wo."
    }
}

private val BookCoverGradients = listOf(
    Color(0xFF2B4358) to Color(0xFF3E5C76),
    Color(0xFF6B3E2E) to Color(0xFF8C5642),
    Color(0xFF214235) to Color(0xFF325E4B),
    Color(0xFF473761) to Color(0xFF624F82),
    Color(0xFF693242) to Color(0xFF8A4B5C),
    Color(0xFF284B52) to Color(0xFF3A6770),
    Color(0xFF5C4728) to Color(0xFF7D633A),
    Color(0xFF373836) to Color(0xFF52504C)
)

private fun coverGradientForEntry(entry: JournalEntry): Pair<Color, Color> {
    val baseIdx = when (entry.domain) {
        DomainType.BIBELNOTIZ -> 2
        DomainType.PREDIGT -> 0
        DomainType.TRAUM -> 3
        DomainType.GESICHT -> 1
        DomainType.EINDRUCK -> 5
        DomainType.JOURNAL -> 6
        DomainType.EBOOK -> 4
    }
    val hashOffset = abs(entry.id.hashCode()) % BookCoverGradients.size
    return BookCoverGradients[(baseIdx + hashOffset) % BookCoverGradients.size]
}

@Composable
fun LibraryViewSwitcher(
    selected: LibraryViewMode,
    onSelect: (LibraryViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val switcherShape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
    val itemShape = RoundedCornerShape(SanctuaryControlTokens.InnerCornerRadius)
    Box(
        modifier = modifier.heightIn(min = SanctuaryControlTokens.TouchTargetSize),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .clip(switcherShape)
                .background(palette.surface)
                .border(1.dp, palette.border, switcherShape)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy((-14).dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val items = listOf(
                LibraryViewMode.LIST to Icons.Outlined.ViewAgenda,
                LibraryViewMode.GRID to Icons.Outlined.GridView,
                LibraryViewMode.SHELF to Icons.Outlined.ViewColumn,
                LibraryViewMode.COMPACT to Icons.Outlined.ViewHeadline
            )
            items.forEach { (mode, icon) ->
                val active = mode == selected
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(SanctuaryControlTokens.InnerSegmentSize)
                        .clip(itemShape)
                        .background(if (active) palette.ctaBg else Color.Transparent)
                        .clickable { onSelect(mode) }
                        .testTag("lib_view_${mode.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = mode.label,
                        tint = if (active) palette.ctaText else palette.muted,
                        modifier = Modifier.size(SanctuaryControlTokens.CompactIconSize)
                    )
                }
            }
        }
    }
}

@Composable
fun ResumeReadingCard(
    entry: JournalEntry,
    readingState: EntryReadingState,
    onResume: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val totalMin = remember(entry.id, entry.effectiveContentLength) {
        MarkdownParser.estimateReadingMinutesForLength(entry.effectiveContentLength)
    }
    val pct = (readingState.progress * 100f).roundToInt().coerceIn(0, 100)
    val leftMin = ((totalMin * (1f - readingState.progress.coerceIn(0f, 1f))).roundToInt()).coerceAtLeast(1)
    val relTime = remember(readingState.lastReadAt) { formatRelativeTime(readingState.lastReadAt) }

    SanctuaryGlassCard(
        onClick = onResume,
        cornerRadius = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("resume_reading_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoStories,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "WEITERLESEN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            )
                        )
                        if (relTime.isNotBlank()) {
                            Text(
                                text = "· $relTime",
                                style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                            )
                        }
                    }
                    Text(
                        text = entry.title.ifBlank { "Ohne Titel" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = LoraFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.text
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        if (readingState.lastChapterTitle.isNotBlank()) {
                            append(readingState.lastChapterTitle)
                            append(" · ")
                        }
                        append("$pct% · noch ca. $leftMin Min.")
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.surfaceFloating)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(readingState.progress.coerceIn(0.04f, 1f))
                                .fillMaxHeight()
                                .background(palette.accent)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.ctaBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = "Weiterlesen",
                        tint = palette.ctaText,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BookCoverCard(
    entry: JournalEntry,
    readingState: EntryReadingState?,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    collection: CollectionItem? = null,
    onOrganize: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val (c1, c2) = remember(entry.id, entry.domain) { coverGradientForEntry(entry) }
    val minutes = remember(entry.id, entry.effectiveContentLength) {
        MarkdownParser.estimateReadingMinutesForLength(entry.effectiveContentLength)
    }
    val chapterCount = remember(entry.id, entry.updated, entry.effectiveContentLength, entry.cachedChapterCount) {
        if (entry.cachedChapterCount > 0) entry.cachedChapterCount
        else ChapterSplitter.countChaptersFast(
            "${entry.id}|${entry.updated}|${entry.effectiveContentLength}",
            entry.content
        )
    }
    val progress = readingState?.progress ?: 0f
    val bookmarksCount = readingState?.bookmarks?.size ?: 0

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(216.dp)
            .testTag("book_cover_${entry.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(c1, c2)))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = (collection?.name?.takeIf { entry.domain == DomainType.EBOOK && it.isNotBlank() }
                            ?: entry.domain.label).uppercase(),
                        style = TextStyle(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 4.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (bookmarksCount > 0) {
                            Icon(
                                imageVector = Icons.Outlined.Bookmark,
                                contentDescription = "$bookmarksCount Lesezeichen",
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        if (onOrganize != null) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable(onClick = onOrganize),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = "In Ordner einordnen",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .clickable(onClick = onTogglePin),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (entry.pinned) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Anheften",
                                tint = if (entry.pinned) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = entry.title.ifBlank { "Ohne Titel" },
                        style = TextStyle(
                            fontFamily = LoraFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            color = Color.White
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entry.domain == DomainType.EBOOK && entry.subtitle.isNotBlank()) {
                        Text(
                            text = entry.subtitle,
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.82f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val coverRef = if (entry.domain == DomainType.BIBELNOTIZ || entry.domain == DomainType.GESICHT || entry.domain == DomainType.EINDRUCK) {
                        BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText)
                    } else ""
                    if (coverRef.isNotBlank()) {
                        Text(
                            text = coverRef,
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = Color(0xFFFDE68A)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (chapterCount > 1) "$chapterCount Kap." else formatGermanDate(entry.date),
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.5.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        )
                        Text(
                            text = "$minutes Min.",
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        )
                    }
                    if (progress > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White.copy(alpha = 0.25f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .background(Color(0xFFFBBF24))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BookShelfRail(
    entries: List<JournalEntry>,
    readingStates: Map<String, EntryReadingState>,
    onOpenEntry: (JournalEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
        ) {
            items(entries, key = { "spine_${it.id}" }) { entry ->
                val (c1, c2) = remember(entry.id, entry.domain) { coverGradientForEntry(entry) }
                val progress = readingStates[entry.id]?.progress ?: 0f
                Surface(
                    onClick = { onOpenEntry(entry) },
                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .width(64.dp)
                        .height(198.dp)
                        .testTag("book_spine_${entry.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(c1, c2)))
                            .padding(vertical = 10.dp, horizontal = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .align(Alignment.TopCenter)
                                .background(Color.White.copy(alpha = 0.35f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = entry.title.ifBlank { "Ohne Titel" },
                                style = TextStyle(
                                    fontFamily = LoraFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .width(156.dp)
                                    .rotate(-90f)
                            )
                        }
                        if (progress > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .align(Alignment.BottomCenter)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White.copy(alpha = 0.25f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .background(Color(0xFFFBBF24))
                                )
                            }
                        }
                    }
                }
            }
        }
        // Calm matte bookshelf ledge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(palette.surfaceFloating)
                .border(1.dp, palette.border, RoundedCornerShape(4.dp))
        )
    }
}

@Composable
fun CompactEntryRow(
    entry: JournalEntry,
    zebraAlternate: Boolean,
    searchHighlight: String,
    readingState: EntryReadingState?,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    collection: CollectionItem? = null,
    onOrganize: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val domainSpec = palette.domainColors(entry.domain)
    val minutes = remember(entry.id, entry.effectiveContentLength) {
        MarkdownParser.estimateReadingMinutesForLength(entry.effectiveContentLength)
    }
    val pct = ((readingState?.progress ?: 0f) * 100f).roundToInt()
    val interaction = remember { MutableInteractionSource() }
    val rowBg = rememberTonalPressColor(
        palette.zebraRowBackground(if (zebraAlternate) 1 else 0),
        interaction
    )
    val compactShape = RoundedCornerShape(10.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .testTag("compact_row_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(domainSpec.bg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = entry.domain.label.take(1).uppercase(),
                    style = TextStyle(
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = domainSpec.fg
                    )
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                HighlightedText(
                    text = entry.title.ifBlank { "Ohne Titel" },
                    query = searchHighlight,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text
                    ),
                    maxLines = 1
                )
                val sub = buildString {
                    if (entry.domain == DomainType.EBOOK && entry.subtitle.isNotBlank()) {
                        append(entry.subtitle)
                    }
                    if (entry.domain == DomainType.EBOOK && collection != null) {
                        if (isNotEmpty()) append(" · ")
                        append(collection.name)
                    }
                    if (entry.date.isNotBlank() && entry.domain != DomainType.EBOOK) {
                        if (isNotEmpty()) append(" · ")
                        append(formatGermanDate(entry.date))
                    }
                    val compactRef = if (entry.domain == DomainType.BIBELNOTIZ || entry.domain == DomainType.GESICHT || entry.domain == DomainType.EINDRUCK) {
                        BibleParser.formatDisplayRef(entry.bibleRef, entry.primaryText)
                    } else ""
                    if (compactRef.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(compactRef)
                    }
                    if (isNotEmpty()) append(" · ")
                    append("$minutes Min.")
                    if (pct > 0) append(" · $pct%")
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onOrganize != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOrganize),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = "In Ordner einordnen",
                        tint = if (collection != null) parseHexColor(collection.color, palette.accent) else palette.muted.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onTogglePin),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (entry.pinned) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                    contentDescription = "Anheften",
                    tint = if (entry.pinned) palette.star else palette.muted.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        SanctuaryDashedDivider(color = palette.border)
    }
}

