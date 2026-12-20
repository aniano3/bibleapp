package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.SanctuaryColorPalette
import com.example.ui.theme.rememberTonalPressColor

/**
 * Global unified control sizing tokens so every button, pill, dropdown, view switcher,
 * and single-line input across every screen shares the exact same visual height (36.dp),
 * corner radius (10.dp), icon scale (17–18.dp), and accessible touch target (48.dp).
 */
object SanctuaryControlTokens {
    val ControlHeight: Dp = 36.dp
    val TouchTargetSize: Dp = 48.dp
    val InnerSegmentSize: Dp = 32.dp
    val StandaloneIconSize: Dp = 18.dp
    val CompactIconSize: Dp = 17.dp
    val ControlCornerRadius: Dp = 10.dp
    val InnerCornerRadius: Dp = 7.dp
}

/**
 * Compresses the vertical layout footprint of an interactive child that uses
 * [minimumInteractiveComponentSize] so rows/columns stay narrow and seamless
 * without stripping the inner 48.dp minimum touch-target modifier.
 */
fun Modifier.compactTouchEnvelope(targetHeight: Dp): Modifier = layout { measurable, constraints ->
    val relaxed = constraints.copy(minHeight = 0)
    val placeable = measurable.measure(relaxed)
    val targetPx = targetHeight.roundToPx().coerceIn(0, constraints.maxHeight)
    val h = if (placeable.height <= targetPx) placeable.height else targetPx
    layout(placeable.width, h) {
        placeable.place(0, (h - placeable.height) / 2)
    }
}

/**
 * Retro-Paperism uses delicate 1dp warm-gray hairlines alongside matte tonal shifts.
 */
fun sanctuaryGlassBorder(
    palette: SanctuaryColorPalette,
    glassEnabled: Boolean,
    overrideColor: Color? = null
): BorderStroke = BorderStroke(1.dp, overrideColor ?: palette.border)

/**
 * Matte tonal surface fill brush (Pale Cotton Paper / Soft Charcoal / Editorial Parchment).
 */
fun sanctuaryGlassFillBrush(
    palette: SanctuaryColorPalette,
    glassEnabled: Boolean,
    overrideColor: Color? = null
): Brush = SolidColor(overrideColor ?: palette.surface)

/**
 * Matte tonal surface brush for modal sheets, dialogs, and popovers.
 */
fun sanctuaryModalGlassBrush(
    palette: SanctuaryColorPalette,
    glassEnabled: Boolean
): Brush = SolidColor(palette.surface)

fun sanctuaryDropdownColor(palette: SanctuaryColorPalette, glassEnabled: Boolean): Color =
    palette.surfaceFloating

fun Modifier.sanctuaryGlassSurface(
    palette: SanctuaryColorPalette,
    glassEnabled: Boolean,
    shape: Shape = RoundedCornerShape(11.dp),
    containerColor: Color? = null,
    borderColor: Color? = null,
    elevation: Dp = 0.dp
): Modifier = this
    .clip(shape)
    .background(containerColor ?: palette.surface)
            // kein Rahmen mehr – Flat-Design

/**
 * Central Retro-Paperism Card container (calm 10–12dp corner radius, matte tonal surface,
 * delicate 1dp warm-gray hairline, zero drop shadows, gentle tonal shift on press).
 */
@Composable
fun SanctuaryGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 11.dp,
    containerColor: Color? = null,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val shape = RoundedCornerShape(0.dp)  // Flat: keine Rundungen mehr
    val baseColor = containerColor ?: Color.Transparent
    val interaction = remember { MutableInteractionSource() }
    val resolvedColor = if (onClick != null) {
        rememberTonalPressColor(baseColor = baseColor, interactionSource = interaction)
    } else {
        baseColor
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(resolvedColor)
            // kein Rahmen mehr – Flat-Design
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                } else Modifier
            )
    ) {
        content()
    }
}

/**
 * Standalone left-aligned Page Header (Classic Editorial Serif) in its own row below the Top App Bar,
 * strictly without adjacent buttons.
 */
@Composable
fun SanctuaryPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    maxLines: Int = 2,
    testTag: String? = null
) {
    val palette = LocalSanctuaryColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title.ifBlank { "Ohne Titel" },
            style = TextStyle(
                fontFamily = LoraFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                letterSpacing = (-0.25).sp,
                color = palette.text
            ),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Delicate 1dp vertical hairline inside a [SanctuaryGlassPill] to group tabs vs. direct actions.
 */
@Composable
fun SanctuaryPillDivider(modifier: Modifier = Modifier) {
    val palette = LocalSanctuaryColors.current
    Box(
        modifier = modifier
            .padding(horizontal = 3.dp)
            .width(1.dp)
            .height(18.dp)
            .background(palette.borderStrong)
    )
}

/**
 * Shared floating tonal Pill container used to group related tabs, counters, and action icons
 * neatly on one horizontal line inside [SanctuaryUnifiedActionBar].
 * When [scrollable] is true, scrolling happens INSIDE the outer pill clip so rounded ends never clip flat.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SanctuaryGlassPill(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius),
    containerColor: Color? = null,
    horizontalPadding: Dp = 3.dp,
    @Suppress("UNUSED_PARAMETER") verticalPadding: Dp = 2.dp,
    scrollable: Boolean = false,
    compact: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalSanctuaryColors.current
    if (LocalSidebarListMode.current) {
        androidx.compose.foundation.layout.FlowRow(
            modifier = modifier.fillMaxWidth(),
            maxItemsInEachRow = 1,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) { content() }
        return
    }
    val bgColor = containerColor ?: palette.surfaceFloating
    val innerHeight = if (compact) 36.dp else 36.dp

    Box(
        modifier = modifier
            .then(
                if (compact) Modifier.compactTouchEnvelope(38.dp)
                else Modifier.heightIn(min = SanctuaryControlTokens.TouchTargetSize)
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(vertical = if (compact) 2.dp else 6.dp)
                .clip(shape)
                .background(bgColor)
                .border(1.dp, palette.border, shape)
        )
        Row(
            modifier = Modifier
                .padding(horizontal = horizontalPadding)
                .then(
                    if (scrollable) {
                        Modifier
                            .clipToBounds()
                            .horizontalScroll(rememberScrollState())
                    } else {
                        Modifier
                    }
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            content = content
        )
    }
}

/**
 * Compact tonal IconButton with 48.dp minimum interactive target, uniform 36.dp visual box,
 * and subtle 1dp hairline when standalone.
 */
@Composable
fun SanctuaryGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    tint: Color? = null,
    size: Dp = SanctuaryControlTokens.ControlHeight,
    iconSize: Dp = SanctuaryControlTokens.StandaloneIconSize,
    standalone: Boolean = true,
    enabled: Boolean = true
) {
    val palette = LocalSanctuaryColors.current
    if (LocalSidebarListMode.current) {
        SidebarRowItem(
            icon = icon,
            label = contentDescription,
            selected = active,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled
        )
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val resolvedTint = tint ?: when {
        !enabled -> palette.muted.copy(alpha = 0.35f)
        active -> palette.navActiveFg
        else -> palette.text
    }
    val resolvedSize = if (standalone) {
        size
    } else {
        minOf(size, SanctuaryControlTokens.InnerSegmentSize)
    }
    val resolvedIconSize = if (standalone) {
        iconSize
    } else {
        minOf(iconSize, SanctuaryControlTokens.CompactIconSize)
    }
    val shape = RoundedCornerShape(
        if (standalone) SanctuaryControlTokens.ControlCornerRadius
        else SanctuaryControlTokens.InnerCornerRadius
    )
    val baseBg = when {
        active -> palette.navActiveBg
        standalone -> palette.surfaceFloating
        else -> Color.Transparent
    }
    val bgColor = if (enabled) {
        rememberTonalPressColor(baseColor = baseBg, interactionSource = interaction)
    } else {
        baseBg
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(resolvedSize)
            .clip(shape)
            .background(bgColor)
            .then(if (standalone || active) Modifier.border(1.dp, palette.border, shape) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedTint,
            modifier = Modifier.size(resolvedIconSize)
        )
    }
}

/**
 * Compact pill segment button for tabs or counters inside a [SanctuaryGlassPill].
 */
@Composable
fun SanctuaryPillTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    count: Int? = null,
    accentDot: Color? = null,
    iconOnly: Boolean = false,
    showZeroCount: Boolean = false
) {
    val palette = LocalSanctuaryColors.current
    if (LocalSidebarListMode.current) {
        SidebarRowItem(
            icon = icon,
            label = label,
            badge = count?.takeIf { it > 0 || showZeroCount }?.toString(),
            selected = selected,
            onClick = onClick,
            modifier = modifier
        )
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val pillShape = RoundedCornerShape(8.dp)
    val baseBg = if (selected) palette.surface else Color.Transparent
    val bgColor = rememberTonalPressColor(baseColor = baseBg, interactionSource = interaction)
    val fg = if (selected) palette.text else palette.muted
    val showBadge = count != null && (count > 0 || showZeroCount)
    val renderIconOnly = iconOnly && icon != null

    Row(
        modifier = modifier
            .height(30.dp)
            .clip(pillShape)
            .background(bgColor)
            .then(if (selected) Modifier.border(1.dp, palette.border, pillShape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(
                horizontal = when {
                    renderIconOnly && showBadge -> 5.dp
                    renderIconOnly -> 6.dp
                    else -> 8.dp
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (accentDot != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentDot)
            )
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = if (renderIconOnly) label else null,
                tint = if (selected) palette.accent else palette.text.copy(alpha = 0.72f),
                modifier = Modifier.size(if (renderIconOnly) 16.dp else 14.dp)
            )
        }
        if (!renderIconOnly) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showBadge) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) palette.navActiveBg else palette.surface)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) palette.navActiveFg else palette.muted
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Global Unified Action & Tab Bar placed directly below [SanctuaryPageHeader].
 * Clips the center slot to Pill shape so rounded pills inside never suffer flat square clipping.
 */
@Composable
fun SanctuaryUnifiedActionBar(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backTestTag: String? = null,
    scrollableCenter: Boolean = true,
    compact: Boolean = false,
    onMoreClick: (() -> Unit)? = null,
    moreTestTag: String? = null,
    moreMenuContent: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val controller = LocalRightSidebarController.current
    // Alle Aktionen wandern in die rechte Kontext-Sidebar (Wisch vom rechten Rand).
    val slot: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onBack != null) {
                    SanctuaryGlassIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Zurück",
                        size = 36.dp,
                        onClick = onBack,
                        modifier = if (backTestTag != null) Modifier.testTag(backTestTag) else Modifier
                    )
                }
                if (trailing != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        content = trailing
                    )
                }
                if (onMoreClick != null) {
                    Box {
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.MoreHoriz,
                            contentDescription = "Weitere Optionen",
                            size = 36.dp,
                            onClick = onMoreClick,
                            modifier = if (moreTestTag != null) Modifier.testTag(moreTestTag) else Modifier
                        )
                        moreMenuContent?.invoke()
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = content
            )
        }
    }
    androidx.compose.runtime.SideEffect { controller?.publishBar(slot) }
    androidx.compose.runtime.DisposableEffect(controller) {
        onDispose { controller?.publishBar(null) }
    }
    // Absichtlich nichts inline: die Leiste lebt in der rechten Kontext-Sidebar.
    if (false) {
        Row(modifier = modifier.fillMaxWidth()) { }
    }
}

/**
 * Retro-Paperism tonal pill input field (999dp Pill-Shape for single-line, 18dp for multi-line)
 * on delicate parchment surface (#F3F1EC / #23211E) with 1dp warm-gray hairline.
 */
@Composable
fun SanctuaryCompactInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    inlineLabel: String? = null,
    placeholder: String = "",
    leadingIcon: ImageVector? = null,
    dotColor: Color? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    clearable: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle? = null,
    testTag: String? = null
) {
    val palette = LocalSanctuaryColors.current
    val shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SanctuaryControlTokens.TouchTargetSize),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (singleLine) Modifier.height(SanctuaryControlTokens.ControlHeight)
                    else Modifier.heightIn(min = SanctuaryControlTokens.ControlHeight)
                )
                .clip(shape)
                .background(palette.surface)
                .border(1.dp, palette.border, shape),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = if (singleLine) 0.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (dotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = palette.muted,
                        modifier = Modifier.size(SanctuaryControlTokens.CompactIconSize)
                    )
                }
                if (!inlineLabel.isNullOrBlank()) {
                    Text(
                        text = inlineLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = palette.muted,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val resolvedStyle = (textStyle ?: MaterialTheme.typography.bodyMedium).copy(
                        color = palette.text
                    )
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = resolvedStyle.copy(color = palette.muted.copy(alpha = 0.78f)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = singleLine,
                        readOnly = readOnly,
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        textStyle = resolvedStyle,
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                    )
                }

                if (clearable && value.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(26.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(palette.surfaceFloating)
                            .clickable { onValueChange("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Leeren",
                            tint = palette.muted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                trailingContent?.invoke()
            }
        }
    }
}

/**
 * Editorial Stationery M3 TextField replacement for OutlinedTextField across modals, sheets, and editors.
 */
@Composable
fun SanctuaryTonalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    readOnly: Boolean = false,
    enabled: Boolean = true,
    isError: Boolean = false,
    shape: Shape = RoundedCornerShape(10.dp),
    containerColor: Color? = null,
    textStyle: TextStyle? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    val palette = LocalSanctuaryColors.current
    val resolvedContainer = containerColor ?: palette.surface
    val resolvedTextStyle = (textStyle ?: MaterialTheme.typography.bodyMedium).copy(color = palette.text)
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.border(1.dp, palette.border, shape),
        enabled = enabled,
        readOnly = readOnly,
        textStyle = resolvedTextStyle,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        supportingText = supportingText,
        isError = isError,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = shape,
        keyboardOptions = keyboardOptions,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = resolvedContainer,
            unfocusedContainerColor = resolvedContainer,
            disabledContainerColor = resolvedContainer.copy(alpha = 0.65f),
            errorContainerColor = palette.dangerBg,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
            focusedTextColor = palette.text,
            unfocusedTextColor = palette.text,
            focusedLabelColor = palette.accent,
            unfocusedLabelColor = palette.muted,
            focusedPlaceholderColor = palette.muted.copy(alpha = 0.78f),
            unfocusedPlaceholderColor = palette.muted.copy(alpha = 0.78f),
            cursorColor = palette.accent
        )
    )
}


/**
 * Generische Listenzeile für die Kontext-Sidebar (Icon + Label + optionaler Badge),
 * genutzt wenn Pillen/Icon-Buttons im Sidebar-Listenmodus gerendert werden.
 */
@Composable
fun SidebarRowItem(
    icon: ImageVector?,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    selected: Boolean = false,
    enabled: Boolean = true
) {
    val palette = LocalSanctuaryColors.current
    val interaction = remember { MutableInteractionSource() }
    val bg = rememberTonalPressColor(
        baseColor = if (selected) palette.navActiveBg else Color.Transparent,
        interactionSource = interaction
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.navActiveFg else palette.muted,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = if (selected) palette.navActiveFg else palette.text,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            modifier = Modifier.weight(1f)
        )
        if (!badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.surfaceFloating)
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = badge,
                    maxLines = 1,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.muted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                )
            }
        }
    }
}
