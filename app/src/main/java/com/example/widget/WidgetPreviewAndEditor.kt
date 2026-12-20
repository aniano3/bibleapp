package com.example.widget

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.NightlightRound
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DisplaySettings
import com.example.data.DomainType
import com.example.data.SqliteBibleModule
import com.example.ui.components.SanctuaryGlassCard
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import kotlin.math.roundToInt

@Composable
fun WidgetLivePreviewCard(
    config: SanctuaryWidgetConfig,
    appDisplay: DisplaySettings,
    bibleModules: List<SqliteBibleModule> = emptyList(),
    modifier: Modifier = Modifier
) {
    val systemDark = isSystemInDarkTheme()
    val resolved = WidgetThemeResolver.resolve(config, appDisplay)
    val useDarkColors = resolved.isSystemDayNight && systemDark

    val bgColor = if (useDarkColors) resolved.darkBg else resolved.lightBg
    val textColor = if (useDarkColors) resolved.darkText else resolved.lightText
    val mutedColor = if (useDarkColors) resolved.darkMuted else resolved.lightMuted
    val accentColor = if (useDarkColors) resolved.darkAccent else resolved.lightAccent
    val pillColor = if (useDarkColors) resolved.darkPillBg else resolved.lightPillBg
    val borderColor = if (config.showGlassBorder) {
        when {
            resolved.isSystemDayNight && systemDark -> Color(0x42FFFFFF)
            resolved.isSystemDayNight -> Color(0xBFFFFFFF)
            config.themeChoice == WidgetThemeChoice.DARK ||
                (config.themeChoice == WidgetThemeChoice.FOLLOW_APP && appDisplay.isDark) -> Color(0x42FFFFFF)
            else -> Color(0xBFFFFFFF)
        }
    } else Color.Transparent

    val fontFamily = if (config.fontStyle == WidgetFontStyle.SERIF) LoraFontFamily else InterFontFamily
    val cornerRadius = config.cornerStyle.radiusDp.dp

    // Realistic wallpaper backdrop so Opacity changes are immediately obvious
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1F3A52),
                        Color(0xFF3E566E),
                        Color(0xFF6B5B53),
                        Color(0xFF283747)
                    )
                )
            )
            .padding(16.dp)
            .testTag("widget_live_preview")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(cornerRadius))
                .background(bgColor)
                .then(
                    if (config.showGlassBorder) {
                        Modifier.border(1.dp, borderColor, RoundedCornerShape(cornerRadius))
                    } else Modifier
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (config.kind) {
                SanctuaryWidgetKind.VERSE -> {
                    if (config.showHeader) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MenuBook,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (config.verseSource == VerseWidgetSource.DAILY_ALL) "Tagesvers" else config.verseSource.label,
                                    color = mutedColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (config.showActions) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PreviewMiniCircleIcon(Icons.Outlined.Refresh, textColor, pillColor)
                                    PreviewMiniCircleIcon(Icons.Outlined.Tune, mutedColor, pillColor)
                                }
                            }
                        }
                    }

                    val previewTranslationBadge = config.translationOverride.takeIf { it.isNotBlank() }?.let { ov ->
                        bibleModules.firstOrNull {
                            it.fileName.equals(ov, ignoreCase = true) || it.abbreviation.equals(ov, ignoreCase = true)
                        }?.shortBadge ?: ov
                    } ?: bibleModules.firstOrNull {
                        it.fileName.equals(appDisplay.activeTranslation, ignoreCase = true) ||
                            it.abbreviation.equals(appDisplay.activeTranslation, ignoreCase = true)
                    }?.shortBadge ?: "LUT"

                    val previewText = when (config.verseLength) {
                        WidgetVerseLength.SINGLE -> if (config.showVerseNumbers) {
                            "105 Dein Wort ist meines Fußes Leuchte und ein Licht auf meinem Wege."
                        } else {
                            "„Dein Wort ist meines Fußes Leuchte und ein Licht auf meinem Wege.“"
                        }
                        WidgetVerseLength.SHORT_SECTION -> if (config.showVerseNumbers) {
                            "105 Dein Wort ist meines Fußes Leuchte und ein Licht auf meinem Wege. 106 Ich habe geschworen und will es halten, die Rechte deiner Gerechtigkeit zu bewahren."
                        } else {
                            "Dein Wort ist meines Fußes Leuchte und ein Licht auf meinem Wege. Ich habe geschworen und will es halten, die Rechte deiner Gerechtigkeit zu bewahren."
                        }
                        WidgetVerseLength.LONG_SECTION -> if (config.showVerseNumbers) {
                            "105 Dein Wort ist meines Fußes Leuchte und ein Licht auf meinem Wege. 106 Ich habe geschworen und will es halten, die Rechte deiner Gerechtigkeit zu bewahren. 107 Ich bin sehr gebeugt; HERR, belebe mich nach deinem Wort! 108 Lass dir wohlgefallen, HERR, die freiwilligen Gaben meines Mundes, und lehre mich deine Rechte!"
                        } else {
                            "Dein Wort ist meines Fußes Leuchte und ein Licht auf meinem Wege. Ich habe geschworen und will es halten, die Rechte deiner Gerechtigkeit zu bewahren. Ich bin sehr gebeugt; HERR, belebe mich nach deinem Wort! Lass dir wohlgefallen, HERR, die freiwilligen Gaben meines Mundes!"
                        }
                    }
                    val previewRef = when (config.verseLength) {
                        WidgetVerseLength.SINGLE -> "Ps 119,105"
                        WidgetVerseLength.SHORT_SECTION -> "Ps 119,105–106"
                        WidgetVerseLength.LONG_SECTION -> "Ps 119,105–108"
                    }

                    Text(
                        text = previewText,
                        color = textColor,
                        fontSize = config.fontSizeSp.sp,
                        lineHeight = (config.fontSizeSp * 1.38f).sp,
                        fontFamily = fontFamily,
                        textAlign = if (config.centerAlignVerse) TextAlign.Center else TextAlign.Start,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(pillColor)
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (config.showMetadata) "$previewRef · $previewTranslationBadge" else previewRef,
                                color = accentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (config.showActions) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(pillColor)
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Merken",
                                    color = mutedColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                SanctuaryWidgetKind.QUICK_CAPTURE -> {
                    if (config.showHeader) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Sanctuary",
                                    color = textColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (config.showMetadata) {
                                    Text(
                                        text = "· Einträge",
                                        color = mutedColor,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            if (config.showActions) {
                                PreviewMiniCircleIcon(Icons.Outlined.Tune, mutedColor, pillColor)
                            }
                        }
                    }
                    val previewItems = when (config.quickPreset) {
                        QuickWidgetPreset.SPIRITUAL -> listOf(
                            Triple("+ Traum", Icons.Outlined.NightlightRound, DomainType.TRAUM),
                            Triple("+ Eindruck", Icons.Outlined.Bolt, DomainType.EINDRUCK),
                            Triple("+ Gesicht", Icons.Outlined.Visibility, DomainType.GESICHT),
                            Triple("+ Predigt", Icons.Outlined.Description, DomainType.PREDIGT)
                        )
                        QuickWidgetPreset.STUDY -> listOf(
                            Triple("+ Notiz", Icons.Outlined.Add, DomainType.BIBELNOTIZ),
                            Triple("Bibel", Icons.Outlined.MenuBook, DomainType.BIBELNOTIZ),
                            Triple("Bibleraten", Icons.Outlined.Casino, DomainType.BIBELNOTIZ),
                            Triple("Merker", Icons.Outlined.Bookmarks, DomainType.JOURNAL)
                        )
                        QuickWidgetPreset.ALL -> listOf(
                            Triple("+ Traum", Icons.Outlined.NightlightRound, DomainType.TRAUM),
                            Triple("+ Eindruck", Icons.Outlined.Bolt, DomainType.EINDRUCK),
                            Triple("+ Notiz", Icons.Outlined.Add, DomainType.BIBELNOTIZ),
                            Triple("+ Predigt", Icons.Outlined.Description, DomainType.PREDIGT)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        previewItems.forEach { (lbl, icon, dom) ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pillColor)
                                    .padding(horizontal = 6.dp, vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = lbl,
                                    tint = WidgetThemeResolver.domainDotColor(dom),
                                    modifier = Modifier.size(18.dp)
                                )
                                if (config.quickShowLabels) {
                                    Text(
                                        text = lbl,
                                        color = textColor,
                                        fontSize = config.fontSizeSp.coerceIn(10, 15).sp,
                                        fontFamily = fontFamily,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                SanctuaryWidgetKind.LIBRARY -> {
                    if (config.showHeader) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = config.libraryFilter.label,
                                color = textColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (config.showActions) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    PreviewMiniCircleIcon(Icons.Outlined.Add, accentColor, pillColor)
                                    PreviewMiniCircleIcon(Icons.Outlined.Refresh, mutedColor, pillColor)
                                }
                            }
                        }
                    }
                    val samples = listOf(
                        Triple("Glaube & Geduld im Alltag", DomainType.PREDIGT, 65),
                        Triple("Nacht-Traum: Offene Tür", DomainType.TRAUM, 0),
                        Triple("Römer 8 – Auslegung", DomainType.BIBELNOTIZ, 40)
                    ).take(config.libraryMaxItems.coerceAtMost(3))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        samples.forEachIndexed { i, (title, dom, pct) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(pillColor)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(WidgetThemeResolver.domainDotColor(dom))
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        color = textColor,
                                        fontSize = config.fontSizeSp.coerceIn(11, 20).sp,
                                        fontFamily = fontFamily,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (config.showMetadata) {
                                        Text(
                                            text = "${dom.label} · 2026-12-15",
                                            color = mutedColor,
                                            fontSize = (config.fontSizeSp - 3).coerceIn(10, 14).sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (i == 0) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                if (config.showMetadata && pct > 0) {
                                    Text(
                                        text = "$pct%",
                                        color = accentColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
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
private fun PreviewMiniCircleIcon(
    icon: ImageVector,
    tint: Color,
    bg: Color
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
    }
}

@Composable
fun WidgetConfigEditorControls(
    config: SanctuaryWidgetConfig,
    onChange: (SanctuaryWidgetConfig) -> Unit,
    bibleModules: List<SqliteBibleModule> = emptyList(),
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val opacityPct = (config.backgroundOpacity * 100f).roundToInt()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Inhalt & Quelle je nach Widget-Typ
        SanctuaryGlassCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Inhalt & Quelle",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = palette.text,
                        fontWeight = FontWeight.Bold
                    )
                )

                when (config.kind) {
                    SanctuaryWidgetKind.VERSE -> {
                        WidgetOptionChipRow(
                            options = VerseWidgetSource.entries.map { it to it.label },
                            selected = config.verseSource,
                            onSelect = { onChange(config.copy(verseSource = it, cachedVerseText = "")) }
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Abschnittslänge",
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                            )
                            WidgetOptionChipRow(
                                options = WidgetVerseLength.entries.map { it to it.label },
                                selected = config.verseLength,
                                onSelect = { onChange(config.copy(verseLength = it, cachedVerseText = "")) }
                            )
                        }

                        if (bibleModules.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Übersetzung",
                                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                                )
                                val translationOptions = listOf("" to "App-Standard") +
                                    bibleModules.map { it.fileName to it.shortBadge }
                                WidgetOptionChipRow(
                                    options = translationOptions,
                                    selected = config.translationOverride,
                                    onSelect = { onChange(config.copy(translationOverride = it, cachedVerseText = "")) }
                                )
                            }
                        }
                    }
                    SanctuaryWidgetKind.QUICK_CAPTURE -> {
                        WidgetOptionChipRow(
                            options = QuickWidgetPreset.entries.map { it to it.label },
                            selected = config.quickPreset,
                            onSelect = { onChange(config.copy(quickPreset = it)) }
                        )
                    }
                    SanctuaryWidgetKind.LIBRARY -> {
                        WidgetOptionChipRow(
                            options = LibraryWidgetFilter.entries.map { it to it.label },
                            selected = config.libraryFilter,
                            onSelect = { onChange(config.copy(libraryFilter = it)) }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Einträge in Liste: ${config.libraryMaxItems}",
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(4, 6, 8, 12).forEach { count ->
                                    CompactOptionPill(
                                        label = "$count",
                                        selected = config.libraryMaxItems == count,
                                        onClick = { onChange(config.copy(libraryMaxItems = count)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Design, Deckkraft & Milchglas
        SanctuaryGlassCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Design & Deckkraft",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = palette.text,
                        fontWeight = FontWeight.Bold
                    )
                )

                WidgetOptionChipRow(
                    options = WidgetThemeChoice.entries.map { it to it.label },
                    selected = config.themeChoice,
                    onSelect = { onChange(config.copy(themeChoice = it)) }
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hintergrund-Deckkraft",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.text, fontWeight = FontWeight.Medium)
                        )
                        Text(
                            text = "$opacityPct %",
                            style = MaterialTheme.typography.labelMedium.copy(color = palette.accent, fontWeight = FontWeight.Bold)
                        )
                    }
                    Slider(
                        value = config.backgroundOpacity,
                        onValueChange = { onChange(config.copy(backgroundOpacity = it.coerceIn(0f, 1f))) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.surfaceFloating
                        ),
                        modifier = Modifier.testTag("widget_opacity_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0f to "0 %", 0.35f to "35 %", 0.65f to "65 %", 0.85f to "85 %", 1f to "100 %").forEach { (alpha, lbl) ->
                            CompactOptionPill(
                                label = lbl,
                                selected = kotlin.math.abs(config.backgroundOpacity - alpha) < 0.05f,
                                onClick = { onChange(config.copy(backgroundOpacity = alpha)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Eckenradius",
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                    )
                    WidgetOptionChipRow(
                        options = WidgetCornerStyle.entries.map { it to it.label },
                        selected = config.cornerStyle,
                        onSelect = { onChange(config.copy(cornerStyle = it)) }
                    )
                }

                WidgetToggleRow(
                    title = "Feine Glaskante (Rahmen)",
                    checked = config.showGlassBorder,
                    onCheckedChange = { onChange(config.copy(showGlassBorder = it)) }
                )
            }
        }

        // 3. Schriftgröße, Schriftstil & Elemente
        SanctuaryGlassCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Typografie & Elemente",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = palette.text,
                        fontWeight = FontWeight.Bold
                    )
                )

                val minFont = if (config.kind == SanctuaryWidgetKind.QUICK_CAPTURE) 10f else 11f
                val maxFont = when (config.kind) {
                    SanctuaryWidgetKind.VERSE -> 24f
                    SanctuaryWidgetKind.LIBRARY -> 20f
                    SanctuaryWidgetKind.QUICK_CAPTURE -> 15f
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Schriftgröße",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.text, fontWeight = FontWeight.Medium)
                        )
                        Text(
                            text = "${config.fontSizeSp} sp",
                            style = MaterialTheme.typography.labelMedium.copy(color = palette.accent, fontWeight = FontWeight.Bold)
                        )
                    }
                    Slider(
                        value = config.fontSizeSp.toFloat().coerceIn(minFont, maxFont),
                        onValueChange = { onChange(config.copy(fontSizeSp = it.roundToInt())) },
                        valueRange = minFont..maxFont,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.surfaceFloating
                        ),
                        modifier = Modifier.testTag("widget_font_size_slider")
                    )
                }

                WidgetOptionChipRow(
                    options = WidgetFontStyle.entries.map { it to it.label },
                    selected = config.fontStyle,
                    onSelect = { onChange(config.copy(fontStyle = it)) }
                )

                WidgetToggleRow(
                    title = "Kopfzeile anzeigen",
                    checked = config.showHeader,
                    onCheckedChange = { onChange(config.copy(showHeader = it)) }
                )
                WidgetToggleRow(
                    title = "Aktions-Buttons (Neu, Merken, Anpassen)",
                    checked = config.showActions,
                    onCheckedChange = { onChange(config.copy(showActions = it)) }
                )
                WidgetToggleRow(
                    title = "Metadaten & Übersetzung / Fortschritt",
                    checked = config.showMetadata,
                    onCheckedChange = { onChange(config.copy(showMetadata = it)) }
                )
                if (config.kind == SanctuaryWidgetKind.VERSE) {
                    WidgetToggleRow(
                        title = "Versnummern anzeigen",
                        checked = config.showVerseNumbers,
                        onCheckedChange = { onChange(config.copy(showVerseNumbers = it, cachedVerseText = "")) }
                    )
                    WidgetToggleRow(
                        title = "Bibelvers zentriert ausrichten",
                        checked = config.centerAlignVerse,
                        onCheckedChange = { onChange(config.copy(centerAlignVerse = it)) }
                    )
                }
                if (config.kind == SanctuaryWidgetKind.QUICK_CAPTURE) {
                    WidgetToggleRow(
                        title = "Text-Beschriftung unter Icons",
                        checked = config.quickShowLabels,
                        onCheckedChange = { onChange(config.copy(quickShowLabels = it)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> WidgetOptionChipRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        options.forEach { (value, label) ->
            CompactOptionPill(
                label = label,
                selected = value == selected,
                onClick = { onSelect(value) }
            )
        }
    }
}

@Composable
private fun CompactOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) palette.navActiveBg else palette.surfaceFloating,
        border = BorderStroke(1.dp, if (selected) palette.accent.copy(alpha = 0.35f) else palette.border),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (selected) palette.navActiveFg else palette.text,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WidgetToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(color = palette.text),
            modifier = Modifier.weight(1f).padding(end = 10.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
