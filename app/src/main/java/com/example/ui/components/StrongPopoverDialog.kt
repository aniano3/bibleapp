package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BibleRef
import com.example.data.BibleResourcesManager
import com.example.data.DictionaryEntry
import com.example.ui.StrongPopoverTarget
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.resolveReadingFontFamily

@Composable
fun StrongPopoverDialog(
    target: StrongPopoverTarget,
    lookupAcrossDictionaries: suspend (topic: String, preferStrongs: Boolean) -> List<DictionaryEntry>,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
    onOpenInDictionary: (topic: String, preferStrongs: Boolean, moduleFile: String?) -> Unit,
    onBibleRefClick: (BibleRef) -> Unit,
    onStrongNavigate: (String) -> Unit,
    onDictionaryTopicNavigate: (String) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    val context = LocalContext.current
    val readingFamily = remember(display.readingFont, display.customFontId, display.customFonts) {
        resolveReadingFontFamily(context, display)
    }

    val loadState by produceState<Pair<Boolean, List<DictionaryEntry>>>(
        initialValue = true to emptyList(),
        target.code,
        target.preferStrongs
    ) {
        value = true to value.second
        val found = runCatching {
            lookupAcrossDictionaries(target.code, target.preferStrongs)
        }.getOrDefault(emptyList())
        value = false to found
    }

    val isLoading = loadState.first
    val entries = loadState.second

    var selectedIndex by remember(target.code, target.preferredModuleFile, entries) {
        val preferredIdx = target.preferredModuleFile?.let { pref ->
            entries.indexOfFirst { it.moduleFileName.equals(pref, ignoreCase = true) }
        } ?: -1
        mutableIntStateOf(if (preferredIdx >= 0) preferredIdx else 0)
    }
    LaunchedEffect(entries.size) {
        if (selectedIndex >= entries.size) selectedIndex = 0
    }

    val activeEntry = entries.getOrNull(selectedIndex) ?: entries.firstOrNull()
    var showModuleMenu by remember { mutableStateOf(false) }

    val dialogShape = RoundedCornerShape(14.dp)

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
                .testTag("strong_popover_dialog")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header Row: Code + Module Switcher | Copy + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = entries.size > 1) { showModuleMenu = true }
                                .padding(end = 6.dp, top = 2.dp, bottom = 2.dp)
                                .testTag("strong_popover_module_switcher")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(palette.symbolText)
                            )
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = activeEntry?.topic ?: target.code,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = LoraFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = palette.symbolText
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (entries.size > 1) {
                                        Icon(
                                            imageVector = Icons.Outlined.KeyboardArrowDown,
                                            contentDescription = "Wörterbuch wechseln",
                                            tint = palette.muted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append(activeEntry?.moduleShortBadge ?: if (target.preferStrongs) "Strong's" else "Wörterbuch")
                                        if (entries.size > 1) {
                                            append(" · ${selectedIndex + 1}/${entries.size} Wörterbücher")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = palette.muted,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showModuleMenu,
                            onDismissRequest = { showModuleMenu = false },
                            containerColor = palette.surfaceFloating
                        ) {
                            entries.forEachIndexed { idx, candidate ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = candidate.moduleShortBadge,
                                                color = if (idx == selectedIndex) palette.accent else palette.text,
                                                fontWeight = if (idx == selectedIndex) FontWeight.SemiBold else FontWeight.Medium
                                            )
                                            val subtitle = candidate.shortDefinition.ifBlank {
                                                if (candidate.isStrongs) "Strong's" else "Wörterbuch"
                                            }
                                            if (subtitle.isNotBlank()) {
                                                Text(
                                                    text = subtitle,
                                                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    },
                                    trailingIcon = if (idx == selectedIndex) {
                                        {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        selectedIndex = idx
                                        showModuleMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (activeEntry != null) {
                            IconButton(
                                onClick = {
                                    val plain = BibleResourcesManager.stripHtmlQuick(activeEntry.rawHtml)
                                    onCopy("${activeEntry.topic} (${activeEntry.moduleShortBadge})\n$plain")
                                },
                                modifier = Modifier.testTag("strong_popover_copy")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Eintrag kopieren",
                                    tint = palette.muted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("strong_popover_close")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Schließen",
                                tint = palette.muted,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 0.6.dp, color = palette.border)

                // Body
                if (isLoading && entries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = palette.accent
                        )
                    }
                } else if (activeEntry == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Translate,
                                contentDescription = null,
                                tint = palette.muted,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Kein Eintrag für „${target.code}“ gefunden",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StrongPopoverLexicalMeta(entry = activeEntry)
                        val defaultBookNum = if (activeEntry.topic.startsWith("H", ignoreCase = true)) 10 else 470
                        MyBibleRichText(
                            rawHtml = activeEntry.rawHtml,
                            defaultBookNumber = defaultBookNum,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = readingFamily,
                                fontSize = (15f * display.scale).coerceIn(13f, 22f).sp,
                                lineHeight = (22.5f * display.scale).coerceIn(19f, 34f).sp,
                                color = palette.text
                            ),
                            onBibleRefClick = onBibleRefClick,
                            onStrongClick = onStrongNavigate,
                            onDictionaryTopicClick = onDictionaryTopicNavigate
                        )
                    }
                }

                HorizontalDivider(thickness = 0.6.dp, color = palette.border)

                // Footer Action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(9.dp))
                            .background(palette.accent.copy(alpha = 0.12f))
                            .border(0.6.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                            .clickable {
                                val topicToOpen = activeEntry?.topic ?: target.code
                                val moduleToOpen = activeEntry?.moduleFileName ?: target.preferredModuleFile
                                onDismiss()
                                onOpenInDictionary(topicToOpen, target.preferStrongs, moduleToOpen)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("strong_popover_open_dictionary"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Im Wörterbuch öffnen",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StrongPopoverLexicalMeta(entry: DictionaryEntry) {
    val palette = LocalSanctuaryColors.current
    val cleanLex = remember(entry.lexeme) { BibleResourcesManager.stripHtmlQuick(entry.lexeme) }
    val cleanTrans = remember(entry.transliteration) { BibleResourcesManager.stripHtmlQuick(entry.transliteration) }
    val cleanPron = remember(entry.pronunciation) { BibleResourcesManager.stripHtmlQuick(entry.pronunciation) }
    val cleanShort = remember(entry.shortDefinition) { BibleResourcesManager.stripHtmlQuick(entry.shortDefinition) }
    val cleanDefStart = remember(entry.rawHtml) { BibleResourcesManager.stripHtmlQuick(entry.rawHtml) }
    val showShort = cleanShort.isNotBlank() && !cleanDefStart.equals(cleanShort, ignoreCase = true)
    val hasHeaderLine = cleanLex.isNotBlank() || cleanTrans.isNotBlank() || cleanPron.isNotBlank()
    if (!hasHeaderLine && !showShort) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(palette.surfaceFloating)
            .border(0.6.dp, palette.border, RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (hasHeaderLine) {
            val metaLine = buildString {
                if (cleanLex.isNotBlank()) append(cleanLex)
                if (cleanTrans.isNotBlank() && !cleanTrans.equals(cleanLex, ignoreCase = true)) {
                    if (isNotEmpty()) append(" · ")
                    append(cleanTrans)
                }
                if (cleanPron.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append("[$cleanPron]")
                }
            }
            Text(
                text = metaLine,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = LoraFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    color = palette.symbolText
                )
            )
        }
        if (showShort) {
            Text(
                text = cleanShort,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = palette.text,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            )
        }
    }
}
