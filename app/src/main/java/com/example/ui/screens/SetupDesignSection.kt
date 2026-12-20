package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CustomFontItem
import com.example.data.DisplaySettings
import com.example.data.ReadingFont
import com.example.data.ReadingMode
import com.example.data.ThemeMode
import com.example.ui.components.SanctuaryCard
import com.example.ui.components.SanctuaryDropdown
import com.example.ui.components.SanctuaryDropdownOption
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.customFontFamily
import com.example.ui.theme.readingFontFamily
import com.example.ui.theme.rememberTonalPressColor
import com.example.ui.theme.resolveReadingFontFamily
import kotlin.math.roundToInt

private data class FontDescriptor(
    val font: ReadingFont,
    val styleHint: String
)

private val SerifBookFonts = listOf(
    FontDescriptor(ReadingFont.SERIF, "Warm & klassisch"),
    FontDescriptor(ReadingFont.LITERATA, "E-Book-optimiert"),
    FontDescriptor(ReadingFont.GARAMOND, "Zeitlos & fein"),
    FontDescriptor(ReadingFont.MERRIWEATHER, "Kontrastreich"),
    FontDescriptor(ReadingFont.VOLLKORN, "Kräftig & satt"),
    FontDescriptor(ReadingFont.BITTER, "Slab-Serif")
)

private val ModernCleanFonts = listOf(
    FontDescriptor(ReadingFont.SANS, "Modern & klar"),
    FontDescriptor(ReadingFont.MONO, "Festbreite")
)

private fun fontCategoryLabel(display: DisplaySettings): String {
    if (display.activeCustomFont != null) return "Eigene Schrift"
    return when (display.readingFont) {
        ReadingFont.SANS -> "Modern · Sans"
        ReadingFont.MONO -> "Festbreite · Mono"
        else -> "Buchschrift · Serif"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SetupDesignTab(
    display: DisplaySettings,
    onUpdateDisplay: ((DisplaySettings) -> DisplaySettings) -> Unit,
    onUploadCustomFont: () -> Unit,
    onDeleteCustomFont: (CustomFontItem) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val context = LocalContext.current
    val previewFont = remember(display.readingFont, display.customFontId, display.customFonts) {
        resolveReadingFontFamily(context, display)
    }
    val scalePct = (display.scale * 100f).roundToInt()
    val appZoom = DisplaySettings.snapAppZoom(display.appZoom)
    val appZoomPct = (appZoom * 100f).roundToInt()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Compact Live Preview right at top so every tweak gives instant feedback
        SetupLivePreviewCard(
            display = display,
            previewFont = previewFont,
            scalePct = scalePct,
            appZoomPct = appZoomPct
        )

        // 1. Erscheinungsbild (Farbschema + Oberfläche)
        SanctuaryCard(modifier = Modifier.testTag("setup_appearance_card")) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SetupSectionHeader(
                    icon = Icons.Outlined.Palette,
                    title = "Erscheinungsbild",
                    badge = display.themeMode.label
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactThemeSwatch(
                        label = "Hell",
                        bg = Color(0xFFFAF9F6),
                        fg = Color(0xFF1F1E1B),
                        selected = display.themeMode == ThemeMode.LIGHT,
                        onClick = { onUpdateDisplay { it.copy(themeMode = ThemeMode.LIGHT) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setup_theme_light")
                    )
                    CompactThemeSwatch(
                        label = "Sepia",
                        bg = Color(0xFFF6EFE1),
                        fg = Color(0xFF221B14),
                        selected = display.themeMode == ThemeMode.SEPIA,
                        onClick = { onUpdateDisplay { it.copy(themeMode = ThemeMode.SEPIA) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setup_theme_sepia")
                    )
                    CompactThemeSwatch(
                        label = "Dunkel",
                        bg = Color(0xFF1A1917),
                        fg = Color(0xFFEBE8E1),
                        selected = display.themeMode == ThemeMode.DARK,
                        onClick = { onUpdateDisplay { it.copy(themeMode = ThemeMode.DARK) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setup_theme_dark")
                    )
                }

                Spacer(Modifier.height(2.dp))

                SetupToggleRow(
                    title = "Glaseffekte & Hintergrund-Glow",
                    subtitle = "Sanfte Transparenz und Lichtakzente",
                    checked = display.glassEnabled,
                    onCheckedChange = { g -> onUpdateDisplay { it.copy(glassEnabled = g) } },
                    testTag = "setup_toggle_glass"
                )
            }
        }

        // 1b. App-Darstellung (Zoom: 50% - 150% für die gesamte App-Oberfläche)
        SanctuaryCard(modifier = Modifier.testTag("setup_app_zoom_card")) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SetupSectionHeader(
                    icon = Icons.Outlined.ZoomIn,
                    title = "App-Darstellung (Zoom)",
                    badge = "$appZoomPct %"
                )

                Text(
                    text = "Skaliert die gesamte App-Oberfläche (Menüs, Karten, Icons & App-Schrift) – unabhängig von der Lesetext-Größe.",
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                )

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val splitTwoRows = maxWidth < 255.dp
                    if (!splitTwoRows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DisplaySettings.APP_ZOOM_STEPS.forEach { step ->
                                AppZoomChipButton(
                                    step = step,
                                    appZoom = appZoom,
                                    onSelect = { onUpdateDisplay { it.copy(appZoom = step) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DisplaySettings.APP_ZOOM_STEPS.take(3).forEach { step ->
                                    AppZoomChipButton(
                                        step = step,
                                        appZoom = appZoom,
                                        onSelect = { onUpdateDisplay { it.copy(appZoom = step) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DisplaySettings.APP_ZOOM_STEPS.drop(3).forEach { step ->
                                    AppZoomChipButton(
                                        step = step,
                                        appZoom = appZoom,
                                        onSelect = { onUpdateDisplay { it.copy(appZoom = step) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Schrift & Typografie (Categorized Font Dropdown + Scale Slider)
        SanctuaryCard(modifier = Modifier.testTag("setup_typography_card")) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SetupSectionHeader(
                    icon = Icons.Outlined.TextFields,
                    title = "Schrift & Typografie",
                    badge = "$scalePct %"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FontPickerDropdown(
                        display = display,
                        activeFontFamily = previewFont,
                        onSelectBuiltIn = { rf ->
                            onUpdateDisplay { it.copy(readingFont = rf, customFontId = null) }
                        },
                        onSelectCustom = { cf ->
                            onUpdateDisplay { it.copy(customFontId = cf.id) }
                        },
                        onUploadCustomFont = onUploadCustomFont,
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        onClick = onUploadCustomFont,
                        shape = RoundedCornerShape(10.dp),
                        color = palette.surfaceFloating,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("setup_upload_custom_font")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.UploadFile,
                                contentDescription = "Eigene Schriftart hochladen",
                                tint = palette.accent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                if (display.customFonts.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Eigene Schriften (${display.customFonts.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.muted,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            display.customFonts.forEach { cf ->
                                val active = display.customFontId == cf.id
                                val cfFamily = remember(cf.id, cf.fileName) {
                                    customFontFamily(context, cf) ?: readingFontFamily(display.readingFont)
                                }
                                CustomFontPill(
                                    item = cf,
                                    family = cfFamily,
                                    selected = active,
                                    onSelect = { onUpdateDisplay { it.copy(customFontId = cf.id) } },
                                    onDelete = { onDeleteCustomFont(cf) }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                // Compact Font Size Slider with small/large A anchors
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lesetext-Größe",
                            style = MaterialTheme.typography.labelLarge.copy(color = palette.text)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = palette.navActiveBg
                        ) {
                            Text(
                                text = "$scalePct %",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = palette.accent,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "A",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.muted,
                                fontFamily = previewFont
                            )
                        )
                        Slider(
                            value = display.scale,
                            onValueChange = { v -> onUpdateDisplay { it.copy(scale = v) } },
                            valueRange = 0.85f..1.35f,
                            steps = 9,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = palette.surfaceFloating
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("setup_font_scale_slider")
                        )
                        Text(
                            text = "A",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = palette.text,
                                fontFamily = previewFont,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }

        // 3. Lesen & Layout (2x2 Compact Dropdown Grid + Reader/Editor Switches)
        SanctuaryCard(modifier = Modifier.testTag("setup_layout_card")) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SetupSectionHeader(
                    icon = Icons.Outlined.AutoStories,
                    title = "Lesen & Layout"
                )

                val selectedLineHeight = when {
                    display.lineHeight <= 1.50f -> 1.45f
                    display.lineHeight > 1.80f -> 1.95f
                    else -> 1.68f
                }
                val selectedStackGap = when {
                    display.stackGapDp <= 4 -> 3
                    display.stackGapDp >= 10 -> 12
                    else -> 6
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Lesemodus",
                        selected = display.readingMode,
                        options = ReadingMode.entries.map { rm ->
                            SanctuaryDropdownOption(rm, rm.label)
                        },
                        onSelect = { rm -> onUpdateDisplay { it.copy(readingMode = rm) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setup_dropdown_reading_mode")
                    )
                    SanctuaryDropdown(
                        label = "Textbreite",
                        selected = display.textWidthLevel.coerceIn(0, 2),
                        options = listOf(
                            SanctuaryDropdownOption(0, "Schmal"),
                            SanctuaryDropdownOption(1, "Normal"),
                            SanctuaryDropdownOption(2, "Breit")
                        ),
                        onSelect = { lvl -> onUpdateDisplay { it.copy(textWidthLevel = lvl) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setup_dropdown_text_width")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Zeilenabstand",
                        selected = selectedLineHeight,
                        options = listOf(
                            SanctuaryDropdownOption(1.45f, "Kompakt"),
                            SanctuaryDropdownOption(1.68f, "Normal"),
                            SanctuaryDropdownOption(1.95f, "Weit")
                        ),
                        onSelect = { lh -> onUpdateDisplay { it.copy(lineHeight = lh) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setup_dropdown_line_height")
                    )
                    SanctuaryDropdown(
                        label = "Blockabstand",
                        selected = selectedStackGap,
                        options = listOf(
                            SanctuaryDropdownOption(3, "Eng"),
                            SanctuaryDropdownOption(6, "Normal"),
                            SanctuaryDropdownOption(12, "Luftig")
                        ),
                        onSelect = { gap -> onUpdateDisplay { it.copy(stackGapDp = gap) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setup_dropdown_stack_gap")
                    )
                }

                Spacer(Modifier.height(2.dp))

                SetupToggleRow(
                    title = "Blocksatz im Reader",
                    subtitle = "Gleichmäßiger Rand in Bibel & Texten",
                    checked = display.justifyText,
                    onCheckedChange = { j -> onUpdateDisplay { it.copy(justifyText = j) } },
                    testTag = "setup_toggle_justify"
                )
                SetupToggleRow(
                    title = "Großes Editor-Textfeld",
                    subtitle = "Mehr Schreibfläche beim Erstellen",
                    checked = display.editorGrow,
                    onCheckedChange = { eg -> onUpdateDisplay { it.copy(editorGrow = eg) } },
                    testTag = "setup_toggle_editor_grow"
                )
            }
        }
    }
}

@Composable
private fun SetupLivePreviewCard(
    display: DisplaySettings,
    previewFont: FontFamily,
    scalePct: Int,
    appZoomPct: Int
) {
    val palette = LocalSanctuaryColors.current
    val bodySp = (14.5f * display.scale.coerceIn(0.85f, 1.35f)).sp
    val lineSp = (14.5f * display.scale.coerceIn(0.85f, 1.35f) * display.lineHeight).sp

    SanctuaryCard(
        containerColor = palette.surface,
        modifier = Modifier.testTag("setup_live_preview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE-VORSCHAU",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.accent,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                )
                Text(
                    text = buildString {
                        append(display.themeMode.label)
                        append(" · ")
                        append(display.activeFontLabel)
                        append(" · ")
                        append("$scalePct %")
                        if (appZoomPct != 100) {
                            append(" · App $appZoomPct %")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Denn so sehr hat Gott die Welt geliebt",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = palette.text,
                    fontFamily = previewFont,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "So wirken Bibelverse, Predigten und Notizen mit deinem aktuellen Lesestil und Zeilenabstand.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = palette.muted,
                    fontFamily = previewFont,
                    fontSize = bodySp,
                    lineHeight = lineSp
                ),
                textAlign = if (display.justifyText) TextAlign.Justify else TextAlign.Start,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactThemeSwatch(
    label: String,
    bg: Color,
    fg: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val interaction = remember { MutableInteractionSource() }
    val fill = rememberTonalPressColor(baseColor = bg, interactionSource = interaction)

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(10.dp),
        color = fill,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = fg,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FontPickerDropdown(
    display: DisplaySettings,
    activeFontFamily: FontFamily,
    onSelectBuiltIn: (ReadingFont) -> Unit,
    onSelectCustom: (CustomFontItem) -> Unit,
    onUploadCustomFont: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "fontDropdownChevron"
    )

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(10.dp),
            color = palette.surfaceFloating,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("setup_font_picker_dropdown")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.navActiveBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Aa",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = activeFontFamily,
                            color = palette.accent,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Leseschrift · ${fontCategoryLabel(display)}",
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = display.activeFontLabel,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = palette.text,
                            fontFamily = activeFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = "Schriftart wählen",
                    tint = if (expanded) palette.accent else palette.muted,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(11.dp),
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            containerColor = com.example.ui.components.sanctuaryDropdownColor(palette, display.glassEnabled),
            modifier = Modifier.heightIn(max = 400.dp)
        ) {
            FontMenuCategoryHeader("Buchschriften (Serif)")
            SerifBookFonts.forEach { desc ->
                val isSelected = display.customFontId == null && display.readingFont == desc.font
                FontMenuOptionRow(
                    title = desc.font.label,
                    hint = desc.styleHint,
                    family = readingFontFamily(desc.font),
                    selected = isSelected,
                    onClick = {
                        expanded = false
                        onSelectBuiltIn(desc.font)
                    }
                )
            }

            Spacer(Modifier.height(6.dp))
            FontMenuCategoryHeader("Modern & Klar")
            ModernCleanFonts.forEach { desc ->
                val isSelected = display.customFontId == null && display.readingFont == desc.font
                FontMenuOptionRow(
                    title = desc.font.label,
                    hint = desc.styleHint,
                    family = readingFontFamily(desc.font),
                    selected = isSelected,
                    onClick = {
                        expanded = false
                        onSelectBuiltIn(desc.font)
                    }
                )
            }

            if (display.customFonts.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                FontMenuCategoryHeader("Eigene Schriftarten")
                display.customFonts.forEach { cf ->
                    val isSelected = display.customFontId == cf.id
                    val cfFamily = remember(cf.id, cf.fileName) {
                        customFontFamily(context, cf) ?: readingFontFamily(display.readingFont)
                    }
                    FontMenuOptionRow(
                        title = cf.name,
                        hint = "Importierte Schrift",
                        family = cfFamily,
                        selected = isSelected,
                        onClick = {
                            expanded = false
                            onSelectCustom(cf)
                        }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.UploadFile,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                },
                text = {
                    Text(
                        text = "Eigene Schrift laden (.ttf / .otf)",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = palette.accent,
                            fontWeight = FontWeight.Bold
                        )
                    )
                },
                onClick = {
                    expanded = false
                    onUploadCustomFont()
                }
            )
        }
    }
}

@Composable
private fun FontMenuCategoryHeader(title: String) {
    val palette = LocalSanctuaryColors.current
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            color = palette.muted,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        ),
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
    )
}

@Composable
private fun FontMenuOptionRow(
    title: String,
    hint: String,
    family: FontFamily,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    DropdownMenuItem(
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) palette.navActiveBg else palette.surfaceSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Aa",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = family,
                        color = if (selected) palette.accent else palette.text,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        },
        text = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = family,
                        color = if (selected) palette.accent else palette.text,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        trailingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Aktiv",
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else null,
        onClick = onClick
    )
}

@Composable
private fun CustomFontPill(
    item: CustomFontItem,
    family: FontFamily,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) palette.pillDark else palette.surfaceFloating,
        border = BorderStroke(1.dp, if (selected) palette.pillDark else palette.border),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = family,
                    color = if (selected) palette.pillDarkText else palette.text,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Schriftart entfernen",
                    tint = if (selected) palette.pillDarkText.copy(alpha = 0.85f) else palette.muted,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
internal fun SetupSectionHeader(
    icon: ImageVector,
    title: String,
    badge: String? = null
) {
    val palette = LocalSanctuaryColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.navActiveBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(17.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = palette.text,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        if (!badge.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = palette.surfaceFloating
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.muted,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun SetupToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalSanctuaryColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = palette.text,
                    fontWeight = FontWeight.Medium
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun AppZoomChipButton(
    step: Float,
    appZoom: Float,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val pct = (step * 100f).roundToInt()
    val selected = kotlin.math.abs(appZoom - step) < 0.01f
    val interaction = remember(pct) { MutableInteractionSource() }
    val baseBg = if (selected) palette.pillDark else palette.surfaceFloating
    val fill = rememberTonalPressColor(baseColor = baseBg, interactionSource = interaction)
    Surface(
        onClick = onSelect,
        interactionSource = interaction,
        shape = RoundedCornerShape(10.dp),
        color = fill,
        border = BorderStroke(
            1.dp,
            if (selected) palette.accent else palette.border
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("setup_app_zoom_$pct")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 10.dp)
        ) {
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (selected) palette.pillDarkText else palette.text,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
