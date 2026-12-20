package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BibleRef
import com.example.data.DisplaySettings
import com.example.data.DomainType
import com.example.data.PersonItem
import com.example.data.ReadingFont
import com.example.data.TextHighlight
import com.example.domain.CalloutKind
import com.example.domain.InlineSegment
import com.example.domain.MarkdownBlock
import com.example.domain.MarkdownParser
import com.example.domain.TableAlign
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.SanctuaryColorPalette
import com.example.ui.theme.parseHexColor
import com.example.ui.theme.readingFontFamily
import com.example.ui.theme.resolveHeadingFontFamily
import com.example.ui.theme.resolveReadingFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Emits parsed Markdown blocks as virtualized LazyColumn items styled as one continuous
 * Sanctuary document card. Only visible paragraphs are composed/laid out -> smooth 60 FPS
 * even on 300 KB+ Markdown e-books.
 */
fun LazyListScope.sanctuaryMarkdownBlocks(
    blocks: List<MarkdownBlock>,
    keyPrefix: String,
    scopeBook: String?,
    people: List<PersonItem>,
    domain: DomainType,
    palette: SanctuaryColorPalette,
    display: DisplaySettings,
    isPulpitMode: Boolean = false,
    isBorderless: Boolean = true,
    highlights: List<TextHighlight> = emptyList(),
    searchQuery: String = "",
    highlightedBlockIndex: Int? = null,
    onVerseClick: (BibleRef) -> Unit = {},
    onPersonClick: (PersonItem) -> Unit = {},
    onHighlightClick: ((TextHighlight) -> Unit)? = null,
    onParagraphLongClick: ((String) -> Unit)? = null,
    onToggleChecklist: ((Int) -> Unit)? = null,
    onCanvasTap: (() -> Unit)? = null,
    customReadingFont: FontFamily? = null,
    customHeadingFont: FontFamily? = null
) {
    val bodyFont = customReadingFont ?: readingFontFamily(display.readingFont)
    val headingFont = customHeadingFont ?: if (display.readingFont != ReadingFont.SANS && display.readingFont != ReadingFont.MONO) {
        bodyFont
    } else {
        LoraFontFamily
    }
    val bodyAlign = if (display.justifyText && !isPulpitMode) TextAlign.Justify else TextAlign.Start
    val baseFontSize = if (isPulpitMode) 21f * display.scale else 15.5f * display.scale
    val lineHeightSp = (baseFontSize * (if (isPulpitMode) 1.75f else display.lineHeight)).sp
    val blockGapHalf = if (isPulpitMode) 7.5.dp else ((display.stackGapDp + 6) / 2f).dp
    val cardBg = palette.surface
    val lastIdx = blocks.lastIndex

    itemsIndexed(
        items = blocks,
        key = { idx, b -> "${keyPrefix}_${idx}_${b::class.simpleName}" },
        contentType = { _, b -> b::class.simpleName }
    ) { idx, block ->
        val isFirst = idx == 0
        val isLast = idx == lastIdx
        val isJumpHighlighted = highlightedBlockIndex == idx
        val shape = if (isBorderless) {
            RoundedCornerShape(0.dp)
        } else {
            when {
                isFirst && isLast -> RoundedCornerShape(11.dp)
                isFirst -> RoundedCornerShape(topStart = 11.dp, topEnd = 11.dp)
                isLast -> RoundedCornerShape(bottomStart = 11.dp, bottomEnd = 11.dp)
                else -> RoundedCornerShape(0.dp)
            }
        }
        val isHeading = block is MarkdownBlock.Heading
        val blockBg = when {
            isJumpHighlighted -> palette.navActiveBg
            isBorderless -> Color.Transparent
            else -> cardBg
        }
        val textHorizontalPad = if (isBorderless) 14.dp else 16.dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isBorderless) Modifier else Modifier.clip(shape))
                .background(blockBg)
                .padding(
                    start = if (isHeading) 0.dp else textHorizontalPad,
                    end = if (isHeading) 0.dp else textHorizontalPad,
                    top = if (isFirst) (if (isBorderless) 8.dp else 16.dp) else blockGapHalf,
                    bottom = if (isLast) (if (isBorderless) 12.dp else 16.dp) else blockGapHalf
                )
        ) {
            SanctuaryMarkdownBlockItem(
                block = block,
                scopeBook = scopeBook,
                people = people,
                domain = domain,
                palette = palette,
                bodyFont = bodyFont,
                headingFont = headingFont,
                bodyAlign = bodyAlign,
                baseFontSize = baseFontSize,
                lineHeightSp = lineHeightSp,
                stackGapDp = display.stackGapDp,
                highlights = highlights,
                searchQuery = searchQuery,
                onVerseClick = onVerseClick,
                onPersonClick = onPersonClick,
                onHighlightClick = onHighlightClick,
                onParagraphLongClick = onParagraphLongClick,
                onToggleChecklist = onToggleChecklist,
                onHeadingPositioned = null,
                onCanvasTap = onCanvasTap,
                headingHorizontalPadding = textHorizontalPad,
                headingBleedOut = 0.dp
            )
        }
    }
}

@Composable
fun SanctuaryMarkdownContent(
    markdown: String,
    scopeBook: String?,
    people: List<PersonItem>,
    domain: DomainType,
    isPulpitMode: Boolean = false,
    highlights: List<TextHighlight> = emptyList(),
    searchQuery: String = "",
    onVerseClick: (BibleRef) -> Unit = {},
    onPersonClick: (PersonItem) -> Unit = {},
    onHighlightClick: ((TextHighlight) -> Unit)? = null,
    onParagraphLongClick: ((String) -> Unit)? = null,
    onToggleChecklist: ((Int) -> Unit)? = null,
    onHeadingPositioned: ((String, Float) -> Unit)? = null,
    onCanvasTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    val initialBlocks = remember(markdown, display.keepLineBreaks) {
        if (markdown.length <= 4000) MarkdownParser.parseBlocks(markdown, keepLineBreaks = display.keepLineBreaks)
        else emptyList()
    }
    val blocks by produceState(initialValue = initialBlocks, markdown, display.keepLineBreaks) {
        value = if (markdown.length <= 4000) {
            initialBlocks
        } else {
            withContext(Dispatchers.Default) {
                MarkdownParser.parseBlocks(markdown, keepLineBreaks = display.keepLineBreaks)
            }
        }
    }

    val context = LocalContext.current
    val bodyFont = remember(display.readingFont, display.customFontId, display.customFonts) {
        resolveReadingFontFamily(context, display)
    }
    val headingFont = remember(display.readingFont, display.customFontId, display.customFonts) {
        resolveHeadingFontFamily(context, display)
    }
    val bodyAlign = if (display.justifyText && !isPulpitMode) TextAlign.Justify else TextAlign.Start

    val baseFontSize = if (isPulpitMode) 21f * display.scale else 15.5f * display.scale
    val lineHeightSp = (baseFontSize * (if (isPulpitMode) 1.75f else display.lineHeight)).sp
    val blockGap = if (isPulpitMode) 15.dp else (display.stackGapDp + 6).dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(blockGap)
    ) {
        blocks.forEach { block ->
            SanctuaryMarkdownBlockItem(
                block = block,
                scopeBook = scopeBook,
                people = people,
                domain = domain,
                palette = palette,
                bodyFont = bodyFont,
                headingFont = headingFont,
                bodyAlign = bodyAlign,
                baseFontSize = baseFontSize,
                lineHeightSp = lineHeightSp,
                stackGapDp = display.stackGapDp,
                highlights = highlights,
                searchQuery = searchQuery,
                onVerseClick = onVerseClick,
                onPersonClick = onPersonClick,
                onHighlightClick = onHighlightClick,
                onParagraphLongClick = onParagraphLongClick,
                onToggleChecklist = onToggleChecklist,
                onHeadingPositioned = onHeadingPositioned,
                onCanvasTap = onCanvasTap,
                headingHorizontalPadding = 0.dp,
                headingBleedOut = 16.dp
            )
        }
    }
}

@Composable
fun SanctuaryMarkdownBlockItem(
    block: MarkdownBlock,
    scopeBook: String?,
    people: List<PersonItem>,
    domain: DomainType,
    palette: SanctuaryColorPalette,
    bodyFont: FontFamily,
    headingFont: FontFamily,
    bodyAlign: TextAlign,
    baseFontSize: Float,
    lineHeightSp: TextUnit,
    stackGapDp: Int = 6,
    highlights: List<TextHighlight> = emptyList(),
    searchQuery: String = "",
    onVerseClick: (BibleRef) -> Unit = {},
    onPersonClick: (PersonItem) -> Unit = {},
    onHighlightClick: ((TextHighlight) -> Unit)? = null,
    onParagraphLongClick: ((String) -> Unit)? = null,
    onToggleChecklist: ((Int) -> Unit)? = null,
    onHeadingPositioned: ((String, Float) -> Unit)? = null,
    onCanvasTap: (() -> Unit)? = null,
    headingHorizontalPadding: Dp = 0.dp,
    headingBleedOut: Dp = 16.dp
) {
    when (block) {
                is MarkdownBlock.Heading -> {
                    val hSize = when (block.level) {
                        1 -> baseFontSize * 1.35f
                        2 -> baseFontSize * 1.20f
                        3 -> baseFontSize * 1.10f
                        4 -> baseFontSize * 1.03f
                        else -> baseFontSize * 0.98f
                    }
                    val bandSpec = palette.headingBandSpec(block.level)
                    val headingTextColor = if (palette.isDark) bandSpec.fg else palette.text
                    val annotated = remember(block.text, scopeBook, people, domain, palette, highlights, searchQuery, headingTextColor) {
                        buildInlineAnnotated(
                            text = block.text,
                            scopeBook = scopeBook,
                            people = people,
                            domain = domain,
                            palette = palette,
                            baseColor = headingTextColor,
                            highlights = highlights,
                            searchQuery = searchQuery
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                onHeadingPositioned?.invoke(block.id, coords.positionInParent().y)
                            }
                            .padding(
                                horizontal = headingHorizontalPadding,
                                vertical = if (block.level <= 2) 10.dp else 6.dp
                            )
                    ) {
                        InteractiveInlineText(
                            annotated = annotated,
                            style = TextStyle(
                                fontFamily = headingFont,
                                fontWeight = if (block.level <= 2) FontWeight.ExtraBold else FontWeight.Bold,
                                fontSize = hSize.sp,
                                lineHeight = (hSize * 1.32f).sp,
                                color = headingTextColor
                            ),
                            onVerseClick = onVerseClick,
                            onPersonClick = onPersonClick,
                            onHighlightClick = onHighlightClick,
                            onBlankClick = onCanvasTap
                        )
                    }
                }

                is MarkdownBlock.Paragraph -> {
                    val annotated = remember(block.text, scopeBook, people, domain, palette, highlights, searchQuery) {
                        buildInlineAnnotated(
                            text = block.text,
                            scopeBook = scopeBook,
                            people = people,
                            domain = domain,
                            palette = palette,
                            highlights = highlights,
                            searchQuery = searchQuery
                        )
                    }
                    InteractiveInlineText(
                        annotated = annotated,
                        style = TextStyle(
                            fontFamily = bodyFont,
                            fontWeight = FontWeight.Normal,
                            fontSize = baseFontSize.sp,
                            lineHeight = lineHeightSp,
                            color = palette.text,
                            textAlign = bodyAlign
                        ),
                        onVerseClick = onVerseClick,
                        onPersonClick = onPersonClick,
                        onHighlightClick = onHighlightClick,
                        onLongClick = onParagraphLongClick,
                        onBlankClick = onCanvasTap
                    )
                }

                is MarkdownBlock.Blockquote -> {
                    val joined = block.lines.joinToString("\n")
                    val annotated = remember(joined, scopeBook, people, domain, palette, highlights, searchQuery) {
                        buildInlineAnnotated(
                            text = joined,
                            scopeBook = scopeBook,
                            people = people,
                            domain = domain,
                            palette = palette,
                            highlights = highlights,
                            searchQuery = searchQuery
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.quoteBg)
                            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.accent.copy(alpha = 0.13f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FormatQuote,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        InteractiveInlineText(
                            annotated = annotated,
                            style = TextStyle(
                                fontFamily = bodyFont,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Medium,
                                fontSize = baseFontSize.sp,
                                lineHeight = lineHeightSp,
                                color = palette.text,
                                textAlign = bodyAlign
                            ),
                            onVerseClick = onVerseClick,
                            onPersonClick = onPersonClick,
                            onHighlightClick = onHighlightClick,
                            onLongClick = onParagraphLongClick,
                            onBlankClick = onCanvasTap,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.Callout -> {
                    val (accentColor, bgColor, icon) = when (block.kind) {
                        CalloutKind.TIP -> Triple(
                            if (palette.isDark) Color(0xFF84BE9F) else Color(0xFF214235),
                            if (palette.isDark) Color(0xFF212B26) else Color(0xFFE9F0EC),
                            Icons.Outlined.Lightbulb
                        )
                        CalloutKind.INFO -> Triple(
                            if (palette.isDark) Color(0xFF88B2D6) else Color(0xFF2D557A),
                            if (palette.isDark) Color(0xFF202730) else Color(0xFFE8EFF5),
                            Icons.Outlined.Info
                        )
                        CalloutKind.WARNING -> Triple(
                            if (palette.isDark) Color(0xFFD6B074) else Color(0xFF825B24),
                            if (palette.isDark) Color(0xFF2D271E) else Color(0xFFF5EFE3),
                            Icons.Outlined.WarningAmber
                        )
                        CalloutKind.DANGER -> Triple(
                            if (palette.isDark) Color(0xFFD99586) else Color(0xFF914636),
                            if (palette.isDark) Color(0xFF302320) else Color(0xFFF6EBE8),
                            Icons.Outlined.ErrorOutline
                        )
                        CalloutKind.QUOTE -> Triple(
                            if (palette.isDark) Color(0xFFB4A3D9) else Color(0xFF56427E),
                            if (palette.isDark) Color(0xFF272230) else Color(0xFFEFEBF5),
                            Icons.Outlined.FormatQuote
                        )
                    }
                    val joined = block.lines.joinToString("\n")
                    val annotated = remember(joined, scopeBook, people, domain, palette, highlights, searchQuery) {
                        buildInlineAnnotated(
                            text = joined,
                            scopeBook = scopeBook,
                            people = people,
                            domain = domain,
                            palette = palette,
                            highlights = highlights,
                            searchQuery = searchQuery
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(bgColor)
                            .border(1.dp, accentColor.copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accentColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = block.title,
                                    tint = accentColor,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = block.title,
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = (baseFontSize * 0.92f).sp,
                                    color = accentColor
                                )
                            )
                        }
                        if (joined.isNotBlank()) {
                            InteractiveInlineText(
                                annotated = annotated,
                                style = TextStyle(
                                    fontFamily = bodyFont,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = baseFontSize.sp,
                                    lineHeight = lineHeightSp,
                                    color = palette.text,
                                    textAlign = bodyAlign
                                ),
                                onVerseClick = onVerseClick,
                                onPersonClick = onPersonClick,
                                onHighlightClick = onHighlightClick,
                                onLongClick = onParagraphLongClick,
                                onBlankClick = onCanvasTap
                            )
                        }
                    }
                }

                is MarkdownBlock.ListBlock -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy((stackGapDp + 1).coerceAtLeast(5).dp)
                    ) {
                        block.items.forEach { item ->
                            val annotated = remember(item.text, scopeBook, people, domain, palette, highlights, searchQuery) {
                                buildInlineAnnotated(
                                    text = item.text,
                                    scopeBook = scopeBook,
                                    people = people,
                                    domain = domain,
                                    palette = palette,
                                    highlights = highlights,
                                    searchQuery = searchQuery
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = (item.level * 16).dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                if (item.isChecklist) {
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(enabled = onToggleChecklist != null) {
                                                onToggleChecklist?.invoke(item.checklistIndex)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (item.checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                            contentDescription = if (item.checked) "Abgehakt" else "Offen",
                                            tint = if (item.checked) palette.success else palette.accent,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(5.dp))
                                } else if (item.ordered) {
                                    Text(
                                        text = "${item.orderNumber}.",
                                        style = TextStyle(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = baseFontSize.sp,
                                            lineHeight = lineHeightSp,
                                            color = palette.accent
                                        ),
                                        modifier = Modifier.widthIn(min = 24.dp)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = (baseFontSize * 0.54f).dp, end = 9.dp)
                                            .width(12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when (item.level) {
                                            0 -> Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(palette.accent)
                                            )
                                            1 -> Box(
                                                modifier = Modifier
                                                    .width(9.dp)
                                                    .height(2.5.dp)
                                                    .background(palette.text.copy(alpha = 0.7f))
                                            )
                                            else -> Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(palette.accent.copy(alpha = 0.55f))
                                            )
                                        }
                                    }
                                }

                                InteractiveInlineText(
                                    annotated = annotated,
                                    style = TextStyle(
                                        fontFamily = bodyFont,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = baseFontSize.sp,
                                        lineHeight = lineHeightSp,
                                        color = if (item.isChecklist && item.checked) palette.muted else palette.text,
                                        textDecoration = if (item.isChecklist && item.checked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    onVerseClick = onVerseClick,
                                    onPersonClick = onPersonClick,
                                    onHighlightClick = onHighlightClick,
                                    onLongClick = onParagraphLongClick,
                                    onBlankClick = onCanvasTap,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.TableBlock -> {
                    MarkdownTableBlock(
                        block = block,
                        scopeBook = scopeBook,
                        people = people,
                        domain = domain,
                        palette = palette,
                        glassEnabled = LocalDisplaySettings.current.glassEnabled,
                        bodyFont = bodyFont,
                        baseFontSize = baseFontSize,
                        highlights = highlights,
                        searchQuery = searchQuery,
                        onVerseClick = onVerseClick,
                        onPersonClick = onPersonClick,
                        onHighlightClick = onHighlightClick,
                        onCanvasTap = onCanvasTap
                    )
                }

                is MarkdownBlock.CodeBlock -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.codeBg)
                            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                            .horizontalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        Text(
                            text = block.code,
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                                fontSize = (baseFontSize * 0.86f).sp,
                                lineHeight = (baseFontSize * 1.32f).sp,
                                color = palette.text
                            )
                        )
                    }
                }

                MarkdownBlock.OrnamentalRule -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✦   ✦   ✦",
                            style = TextStyle(
                                fontSize = (baseFontSize * 0.9f).sp,
                                letterSpacing = 4.sp,
                                color = palette.accent.copy(alpha = 0.72f),
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                MarkdownBlock.HorizontalRule -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(24.dp)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(palette.muted.copy(alpha = 0.25f))
                        )
                    }
                }
            }
}

@Composable
private fun MarkdownTableBlock(
    block: MarkdownBlock.TableBlock,
    scopeBook: String?,
    people: List<PersonItem>,
    domain: DomainType,
    palette: SanctuaryColorPalette,
    glassEnabled: Boolean,
    bodyFont: FontFamily,
    baseFontSize: Float,
    highlights: List<TextHighlight>,
    searchQuery: String,
    onVerseClick: (BibleRef) -> Unit,
    onPersonClick: (PersonItem) -> Unit,
    onHighlightClick: ((TextHighlight) -> Unit)?,
    onCanvasTap: (() -> Unit)?
) {
    val colCount = maxOf(
        block.headers.size,
        block.rows.maxOfOrNull { it.size } ?: 0
    ).coerceAtLeast(1)
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val tableHeaderTextColor = if (palette.isDark) palette.navActiveFg else palette.text
    val headerStyle = remember(baseFontSize, tableHeaderTextColor) {
        TextStyle(
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (baseFontSize * 0.9f).sp,
            lineHeight = (baseFontSize * 1.28f).sp,
            color = tableHeaderTextColor
        )
    }
    val cellStyle = remember(bodyFont, baseFontSize, palette.text) {
        TextStyle(
            fontFamily = bodyFont,
            fontSize = (baseFontSize * 0.9f).sp,
            lineHeight = (baseFontSize * 1.38f).sp,
            color = palette.text
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val availableWidth = maxWidth
        val dividerTotalDp = 0f
        val borderTotalDp = 0f
        val contentAvailableDp = availableWidth.value.coerceAtLeast(180f)

        val colWidths: List<Dp> = remember(block, colCount, contentAvailableDp, density, headerStyle, cellStyle) {
            val minColDp = when {
                colCount == 1 -> contentAvailableDp
                colCount == 2 -> (contentAvailableDp * 0.24f).coerceIn(78f, 130f)
                else -> 84f
            }
            val maxSingleColDp = when {
                colCount == 1 -> contentAvailableDp
                colCount == 2 -> (contentAvailableDp * 0.76f).coerceAtLeast(180f)
                else -> 240f
            }

            val naturalWidths = FloatArray(colCount) { c ->
                val headClean = MarkdownParser.stripInlineFormatting(block.headers.getOrNull(c) ?: "")
                var maxPx = textMeasurer.measure(headClean.ifEmpty { " " }, style = headerStyle, maxLines = 1).size.width
                val sampleLimit = minOf(block.rows.size, 40)
                for (r in 0 until sampleLimit) {
                    val raw = block.rows[r].getOrNull(c) ?: ""
                    val clean = MarkdownParser.stripInlineFormatting(raw)
                    if (clean.isNotEmpty()) {
                        val w = textMeasurer.measure(clean, style = cellStyle, maxLines = 1).size.width
                        if (w > maxPx) maxPx = w
                    }
                }
                val measuredDp = with(density) { maxPx.toDp().value } + 22f
                measuredDp.coerceIn(minColDp, maxSingleColDp)
            }

            val rawSum = naturalWidths.sum()
            val adjusted = when {
                colCount == 1 -> floatArrayOf(contentAvailableDp)
                rawSum < contentAvailableDp -> {
                    val extra = contentAvailableDp - rawSum
                    val weightSum = naturalWidths.sum().coerceAtLeast(1f)
                    FloatArray(colCount) { c ->
                        naturalWidths[c] + extra * (naturalWidths[c] / weightSum)
                    }
                }
                colCount == 2 || (colCount == 3 && contentAvailableDp >= 420f) -> {
                    // Fit 2-column (and wide 3-column) tables cleanly inside container width without clipped scrolling
                    val weights = FloatArray(colCount) { c ->
                        naturalWidths[c].coerceAtLeast(minColDp)
                    }
                    val totalW = weights.sum().coerceAtLeast(1f)
                    val remaining = (contentAvailableDp - minColDp * colCount).coerceAtLeast(0f)
                    val excessWeights = FloatArray(colCount) { c -> (weights[c] - minColDp).coerceAtLeast(1f) }
                    val excessSum = excessWeights.sum().coerceAtLeast(1f)
                    if (totalW <= contentAvailableDp) {
                        naturalWidths
                    } else {
                        FloatArray(colCount) { c ->
                            minColDp + remaining * (excessWeights[c] / excessSum)
                        }
                    }
                }
                else -> naturalWidths
            }
            adjusted.map { it.dp }
        }

        val totalTableWidth = remember(colWidths, dividerTotalDp) {
            colWidths.fold(0f) { acc, w -> acc + w.value }.dp + dividerTotalDp.dp
        }
        val needsHorizontalScroll = totalTableWidth.value > contentAvailableDp + 1.5f
        val tableShape = RoundedCornerShape(10.dp)
        val tableBg = palette.surface
        val headerBg = palette.navActiveBg
        val zebraBg = palette.surfaceFloating
        val evenBg = palette.surface

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(tableShape)
                .background(tableBg)
                .border(1.dp, palette.border, tableShape)
                .then(if (needsHorizontalScroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
        ) {
            Column(
                modifier = if (needsHorizontalScroll) {
                    Modifier.width(totalTableWidth)
                } else {
                    Modifier.fillMaxWidth()
                }
            ) {
                // Header Row — all cells share exact colWidths[c]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .background(headerBg)
                ) {
                    for (c in 0 until colCount) {
                        val cell = block.headers.getOrNull(c) ?: ""
                        val align = when (block.alignments.getOrNull(c)) {
                            TableAlign.CENTER -> TextAlign.Center
                            TableAlign.RIGHT -> TextAlign.End
                            else -> TextAlign.Start
                        }
                        Box(
                            modifier = Modifier
                                .width(colWidths[c])
                                .fillMaxHeight()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = when (align) {
                                TextAlign.Center -> Alignment.Center
                                TextAlign.End -> Alignment.CenterEnd
                                else -> Alignment.CenterStart
                            }
                        ) {
                            Text(
                                text = MarkdownParser.stripInlineFormatting(cell),
                                style = headerStyle.copy(textAlign = align),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Body Rows — every cell aligned strictly under colWidths[c]
                block.rows.forEachIndexed { rIdx, row ->
                    val rowBg = if (rIdx % 2 == 1) zebraBg else evenBg
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.border)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .background(rowBg)
                    ) {
                        for (c in 0 until colCount) {
                            val cell = row.getOrNull(c) ?: ""
                            val align = when (block.alignments.getOrNull(c)) {
                                TableAlign.CENTER -> TextAlign.Center
                                TableAlign.RIGHT -> TextAlign.End
                                else -> TextAlign.Start
                            }
                            val annotated = remember(cell, scopeBook, people, domain, palette, highlights, searchQuery) {
                                buildInlineAnnotated(
                                    text = cell,
                                    scopeBook = scopeBook,
                                    people = people,
                                    domain = domain,
                                    palette = palette,
                                    highlights = highlights,
                                    searchQuery = searchQuery
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(colWidths[c])
                                    .fillMaxHeight()
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                InteractiveInlineText(
                                    annotated = annotated,
                                    style = cellStyle.copy(textAlign = align),
                                    onVerseClick = onVerseClick,
                                    onPersonClick = onPersonClick,
                                    onHighlightClick = onHighlightClick,
                                    onBlankClick = onCanvasTap,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val TAG_VERSE = "SANCTUARY_VERSE"
private const val TAG_PERSON = "SANCTUARY_PERSON"
private const val TAG_HIGHLIGHT = "SANCTUARY_HIGHLIGHT"

private data class BuiltAnnotatedInline(
    val text: AnnotatedString,
    val verseMap: Map<String, BibleRef>,
    val personMap: Map<String, PersonItem>,
    val highlightMap: Map<String, TextHighlight>
)

private val inlineAnnotatedCache = android.util.LruCache<String, BuiltAnnotatedInline>(256)

private fun buildInlineAnnotated(
    text: String,
    scopeBook: String?,
    people: List<PersonItem>,
    domain: DomainType,
    palette: SanctuaryColorPalette,
    baseColor: Color = palette.text,
    highlights: List<TextHighlight> = emptyList(),
    searchQuery: String = ""
): BuiltAnnotatedInline {
    val canCache = highlights.isEmpty() && searchQuery.isBlank() && text.length <= 4096
    val cacheKey = if (canCache) {
        val peopleTag = if (com.example.domain.PersonMatcher.allowsPeople(domain)) {
            "${people.size}:${people.firstOrNull()?.id.orEmpty()}"
        } else "0"
        "${palette.themeMode.name}|${palette.isDark}|${palette.accent.value}|${baseColor.value}|${domain.id}|${scopeBook.orEmpty()}|$peopleTag|$text"
    } else null
    if (cacheKey != null) {
        inlineAnnotatedCache.get(cacheKey)?.let { return it }
    }

    val segments = MarkdownParser.parseInline(text, scopeBook, people, domain, enableChips = true)
    val verseMap = mutableMapOf<String, BibleRef>()
    val personMap = mutableMapOf<String, PersonItem>()
    val highlightMap = mutableMapOf<String, TextHighlight>()
    var idx = 0

    val annotated = buildAnnotatedString {
        segments.forEach { seg ->
            when (seg) {
                is InlineSegment.Plain -> append(seg.text)
                is InlineSegment.Bold -> {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor))
                    append(seg.text)
                    pop()
                }
                is InlineSegment.Italic -> {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium, color = baseColor))
                    append(seg.text)
                    pop()
                }
                is InlineSegment.BoldItalic -> {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, color = baseColor))
                    append(seg.text)
                    pop()
                }
                is InlineSegment.Strike -> {
                    pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = palette.muted))
                    append(seg.text)
                    pop()
                }
                is InlineSegment.Highlight -> {
                    pushStyle(
                        SpanStyle(
                            background = palette.highlightBg,
                            color = if (palette.isDark) Color.White else Color(0xFF1F160B),
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    append(seg.text)
                    pop()
                }
                is InlineSegment.Code -> {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            background = palette.codeBg,
                            color = palette.codeFg
                        )
                    )
                    append(" ${seg.text} ")
                    pop()
                }
                is InlineSegment.Link -> {
                    pushStyle(
                        SpanStyle(
                            color = palette.accent,
                            textDecoration = TextDecoration.Underline,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    append(seg.label)
                    pop()
                }
                is InlineSegment.VerseChip -> {
                    val key = "v${idx++}"
                    verseMap[key] = seg.ref
                    pushStringAnnotation(tag = TAG_VERSE, annotation = key)
                    pushStyle(
                        SpanStyle(
                            color = palette.verseText,
                            fontWeight = if (seg.isBold) FontWeight.Bold else FontWeight.SemiBold,
                            fontStyle = if (seg.isItalic) FontStyle.Italic else null,
                            background = if (seg.isHighlight) palette.highlightBg else Color.Unspecified,
                            textDecoration = if (seg.isStrike) TextDecoration.LineThrough else null
                        )
                    )
                    append(seg.displayText)
                    pop()
                    pop()
                }
                is InlineSegment.PersonChip -> {
                    val key = "p${idx++}"
                    personMap[key] = seg.person
                    pushStringAnnotation(tag = TAG_PERSON, annotation = key)
                    pushStyle(
                        SpanStyle(
                            color = palette.personText,
                            background = if (seg.isHighlight) palette.highlightBg else palette.personBg,
                            fontWeight = FontWeight.Bold,
                            fontStyle = if (seg.isItalic) FontStyle.Italic else null,
                            textDecoration = if (seg.isStrike) TextDecoration.LineThrough else null
                        )
                    )
                    append(" ${seg.displayText} ")
                    pop()
                    pop()
                }
            }
        }

        // Overlay user color highlights & search hits only when needed (avoids copying AnnotatedString per paragraph)
        val q = searchQuery.trim()
        val needOverlay = highlights.isNotEmpty() || q.length >= 2
        if (needOverlay) {
            val fullPlain = toAnnotatedString().text
            if (fullPlain.isNotEmpty()) {
                val lowerFull = fullPlain.lowercase()
                if (highlights.isNotEmpty()) {
                    highlights.forEach { hl ->
                        val needle = hl.text.trim()
                        if (needle.length >= 2) {
                            val lowerNeedle = needle.lowercase()
                            var start = lowerFull.indexOf(lowerNeedle)
                            while (start >= 0) {
                                val end = (start + needle.length).coerceAtMost(fullPlain.length)
                                val key = "hl-${hl.id}-${idx++}"
                                highlightMap[key] = hl
                                val bgColor = parseHexColor(hl.colorHex, Color(0xFFFDE68A))
                                addStyle(
                                    style = SpanStyle(
                                        background = if (palette.isDark) bgColor.copy(alpha = 0.42f) else bgColor,
                                        color = if (palette.isDark) Color.White else Color(0xFF1A140B)
                                    ),
                                    start = start,
                                    end = end
                                )
                                addStringAnnotation(
                                    tag = TAG_HIGHLIGHT,
                                    annotation = key,
                                    start = start,
                                    end = end
                                )
                                start = lowerFull.indexOf(lowerNeedle, startIndex = end)
                            }
                        }
                    }
                }
                if (q.length >= 2) {
                    val lowerQ = q.lowercase()
                    var start = lowerFull.indexOf(lowerQ)
                    while (start >= 0) {
                        val end = (start + q.length).coerceAtMost(fullPlain.length)
                        addStyle(
                            style = SpanStyle(
                                background = palette.ctaBg,
                                color = palette.ctaText,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            start = start,
                            end = end
                        )
                        start = lowerFull.indexOf(lowerQ, startIndex = end)
                    }
                }
            }
        }
    }

    val result = BuiltAnnotatedInline(annotated, verseMap, personMap, highlightMap)
    if (cacheKey != null) {
        inlineAnnotatedCache.put(cacheKey, result)
    }
    return result
}

@Composable
private fun InteractiveInlineText(
    annotated: BuiltAnnotatedInline,
    style: TextStyle,
    onVerseClick: (BibleRef) -> Unit,
    onPersonClick: (PersonItem) -> Unit,
    onHighlightClick: ((TextHighlight) -> Unit)? = null,
    onLongClick: ((String) -> Unit)? = null,
    onBlankClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var layoutResult by remember(annotated.text) { mutableStateOf<TextLayoutResult?>(null) }
    val gestureModifier = Modifier.pointerInput(annotated, onHighlightClick, onLongClick, onBlankClick) {
        detectTapGestures(
            onTap = { pos ->
                val layout = layoutResult
                if (layout == null) {
                    onBlankClick?.invoke()
                    return@detectTapGestures
                }
                val offset = layout.getOffsetForPosition(pos).coerceIn(0, annotated.text.length)
                annotated.text.getStringAnnotations(TAG_VERSE, offset, offset).firstOrNull()?.let { ann ->
                    annotated.verseMap[ann.item]?.let(onVerseClick)
                    return@detectTapGestures
                }
                annotated.text.getStringAnnotations(TAG_PERSON, offset, offset).firstOrNull()?.let { ann ->
                    annotated.personMap[ann.item]?.let(onPersonClick)
                    return@detectTapGestures
                }
                if (onHighlightClick != null) {
                    annotated.text.getStringAnnotations(TAG_HIGHLIGHT, offset, offset).firstOrNull()?.let { ann ->
                        annotated.highlightMap[ann.item]?.let(onHighlightClick)
                        return@detectTapGestures
                    }
                }
                onBlankClick?.invoke()
            },
            onLongPress = if (onLongClick != null) {
                { pos ->
                    val layout = layoutResult
                    if (layout != null && onHighlightClick != null) {
                        val offset = layout.getOffsetForPosition(pos).coerceIn(0, annotated.text.length)
                        val existing = annotated.text
                            .getStringAnnotations(TAG_HIGHLIGHT, offset, offset)
                            .firstOrNull()
                            ?.let { annotated.highlightMap[it.item] }
                        if (existing != null) {
                            onHighlightClick(existing)
                            return@detectTapGestures
                        }
                    }
                    val plain = annotated.text.text.trim()
                    if (plain.length >= 12) {
                        onLongClick(plain)
                    }
                }
            } else null
        )
    }

    BasicText(
        text = annotated.text,
        style = style,
        onTextLayout = { layoutResult = it },
        modifier = modifier.then(gestureModifier)
    )
}
