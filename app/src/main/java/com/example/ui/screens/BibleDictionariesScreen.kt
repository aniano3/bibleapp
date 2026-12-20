package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.data.BibleRef
import com.example.data.DictionaryEntry
import com.example.data.DictionaryTopicItem
import com.example.data.DisplaySettings
import com.example.data.SqliteDictionaryModule
import com.example.ui.components.MyBibleRichText
import com.example.ui.components.SanctuaryCompactInput
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.compactTouchEnvelope
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.resolveReadingFontFamily

private enum class DictionaryPageTab { TOPICS, MODULES }
private enum class DictionaryDetailTab { ENTRY, COMPARE }
private enum class DictionaryFooterMode { SIMILAR, OTHER_MODULES }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BibleDictionariesScreen(
    modules: List<SqliteDictionaryModule>,
    display: DisplaySettings,
    initialTopic: String? = null,
    initialModuleFile: String? = null,
    preferStrongs: Boolean = false,
    onListTopics: suspend (String?, String, Int) -> List<DictionaryTopicItem>,
    onLookupEntry: suspend (String, String) -> DictionaryEntry?,
    onFindAcrossModules: suspend (String, Boolean) -> List<DictionaryEntry>,
    onFindSimilarTopics: suspend (String, String, Int) -> List<DictionaryTopicItem>,
    onImportDictionaryClick: () -> Unit,
    onDeleteDictionaryModule: (String) -> Unit,
    onSyncNow: () -> Unit,
    onBibleRefClick: (BibleRef) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val context = LocalContext.current
    val readingFamily = remember(display.readingFont, display.customFontId, display.customFonts) {
        resolveReadingFontFamily(context, display)
    }

    val defaultModuleFile = remember(modules, initialModuleFile, preferStrongs) {
        initialModuleFile?.takeIf { f -> modules.any { it.fileName.equals(f, true) } }
            ?: (if (preferStrongs) modules.firstOrNull { it.isStrongsDictionary }?.fileName else null)
            ?: modules.firstOrNull()?.fileName
    }

    var activeModuleFile by remember(defaultModuleFile) { mutableStateOf(defaultModuleFile) }
    var pageTab by remember(modules.isEmpty()) {
        mutableStateOf(if (modules.isEmpty()) DictionaryPageTab.MODULES else DictionaryPageTab.TOPICS)
    }
    var query by remember { mutableStateOf("") }
    var topics by remember { mutableStateOf<List<DictionaryTopicItem>>(emptyList()) }
    var isLoadingTopics by remember { mutableStateOf(false) }

    // Entry detail state (+ navigation history stack for smooth in-dictionary jumps!)
    var activeTopic by remember(initialTopic) { mutableStateOf(initialTopic?.takeIf { it.isNotBlank() }) }
    var topicHistory by remember { mutableStateOf<List<String>>(emptyList()) }
    var activeEntry by remember { mutableStateOf<DictionaryEntry?>(null) }
    var crossMatches by remember { mutableStateOf<List<DictionaryEntry>>(emptyList()) }
    var similarTopics by remember { mutableStateOf<List<DictionaryTopicItem>>(emptyList()) }
    var detailTab by remember { mutableStateOf(DictionaryDetailTab.ENTRY) }
    var footerMode by remember { mutableStateOf(DictionaryFooterMode.SIMILAR) }
    var isLoadingEntry by remember { mutableStateOf(false) }

    var moduleMenuOpen by remember { mutableStateOf(false) }
    var detailModuleMenuOpen by remember { mutableStateOf(false) }

    fun openTopic(newTopic: String, preferStrongsJump: Boolean = false) {
        var clean = newTopic.trim()
        if (clean.isEmpty()) return
        // Pure-digit cross-reference inside a G* or H* Strong's entry inherits the same prefix (e.g. "427" -> "G427")
        if (clean.all { it.isDigit() }) {
            val curPrefix = activeTopic?.trim()?.firstOrNull()?.uppercaseChar()
            if (curPrefix == 'G' || curPrefix == 'H') {
                clean = "$curPrefix$clean"
            }
        }
        activeTopic?.let { prev ->
            if (!prev.equals(clean, true)) {
                topicHistory = (topicHistory + prev).takeLast(16)
            }
        }
        // Only auto-switch to a Strong's dictionary when jumping from a non-Strong's dictionary;
        // never override the user's currently chosen Strong's dictionary!
        val currentIsStrongs = modules.firstOrNull { it.fileName.equals(activeModuleFile, true) }?.isStrongsDictionary == true
        if (preferStrongsJump && !currentIsStrongs) {
            modules.firstOrNull { it.isStrongsDictionary }?.let { activeModuleFile = it.fileName }
        }
        activeTopic = clean
        detailTab = DictionaryDetailTab.ENTRY
    }

    fun navigateBackInternal() {
        when {
            activeTopic != null && detailTab == DictionaryDetailTab.COMPARE -> {
                detailTab = DictionaryDetailTab.ENTRY
            }
            activeTopic != null -> {
                if (topicHistory.isNotEmpty()) {
                    val prev = topicHistory.last()
                    topicHistory = topicHistory.dropLast(1)
                    activeTopic = prev
                } else {
                    activeTopic = null
                    activeEntry = null
                }
            }
            pageTab == DictionaryPageTab.MODULES && modules.isNotEmpty() -> {
                pageTab = DictionaryPageTab.TOPICS
            }
            else -> onBack()
        }
    }

    BackHandler(onBack = ::navigateBackInternal)

    // Load topic list for selected dictionary
    LaunchedEffect(modules, activeModuleFile, query, pageTab) {
        if (modules.isEmpty() || pageTab != DictionaryPageTab.TOPICS) return@LaunchedEffect
        isLoadingTopics = true
        topics = runCatching { onListTopics(activeModuleFile, query, 120) }.getOrDefault(emptyList())
        isLoadingTopics = false
    }

    // Load active entry immediately (< 1ms indexed), then enrich cross-dictionary matches & similar topics non-blockingly
    LaunchedEffect(activeTopic, activeModuleFile, modules) {
        val topic = activeTopic ?: return@LaunchedEffect
        if (modules.isEmpty()) return@LaunchedEffect
        val currentModFile = activeModuleFile
        val alreadyShowingExact = activeEntry != null &&
            activeEntry!!.topic.equals(topic, ignoreCase = true) &&
            (currentModFile == null || activeEntry!!.moduleFileName.equals(currentModFile, ignoreCase = true))

        if (!alreadyShowingExact) {
            isLoadingEntry = true
        }

        val looksLikeStrongs = com.example.data.BibleResourcesManager.STRONG_TOPIC_REGEX
            .matches(topic.trim().replace(" ", "").replace("-", ""))

        // Step 1: Fast direct lookup in the currently selected module first so content appears instantly!
        val direct = if (currentModFile != null) {
            runCatching { onLookupEntry(currentModFile, topic) }.getOrNull()
        } else null

        if (direct != null) {
            activeEntry = direct
            isLoadingEntry = false
        }

        // Step 2: Cross-dictionary matches (for switcher dropdown & comparison)
        val allMatches = runCatching { onFindAcrossModules(topic, looksLikeStrongs) }.getOrDefault(emptyList())
        val mergedMatches = if (direct != null && allMatches.none { it.moduleFileName.equals(direct.moduleFileName, true) }) {
            listOf(direct) + allMatches
        } else {
            allMatches
        }
        crossMatches = mergedMatches

        val resolved = direct ?: mergedMatches.firstOrNull()
        activeEntry = resolved
        isLoadingEntry = false

        if (resolved != null && !resolved.moduleFileName.equals(activeModuleFile, true)) {
            activeModuleFile = resolved.moduleFileName
        }

        // Step 3: Load cognate & neighboring entries non-blockingly (entry is already visible!)
        val simMod = resolved?.moduleFileName ?: activeModuleFile
        similarTopics = if (simMod != null) {
            runCatching { onFindSimilarTopics(simMod, resolved?.topic ?: topic, 12) }.getOrDefault(emptyList())
        } else emptyList()
    }

    val activeModuleObj = remember(modules, activeModuleFile) {
        modules.firstOrNull { it.fileName.equals(activeModuleFile, true) } ?: modules.firstOrNull()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        if (activeTopic != null) {
            // ── ENTRY DETAIL VIEW ────────────────────────────────────────────
            val displayTopic = activeEntry?.topic ?: activeTopic.orEmpty()
            SanctuaryPageHeader(
                title = displayTopic,
                subtitle = buildString {
                    append(activeEntry?.moduleShortBadge ?: activeModuleObj?.shortBadge ?: "Wörterbuch")
                    if (activeEntry?.isStrongs == true) append(" · Strong's")
                    if (crossMatches.size > 1) append(" · in ${crossMatches.size} Wörterbüchern")
                },
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 2.dp),
                testTag = "dictionary_detail_header"
            )

            SanctuaryUnifiedActionBar(
                onBack = ::navigateBackInternal,
                backTestTag = "dictionary_detail_back",
                compact = true,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                trailing = {
                    if (modules.size > 1) {
                        val matchedFileSet = remember(crossMatches) {
                            crossMatches.map { it.moduleFileName.lowercase() }.toHashSet()
                        }
                        val otherModulesWithoutMatch = remember(modules, matchedFileSet) {
                            modules.filterNot { it.fileName.lowercase() in matchedFileSet }
                        }
                        Box(modifier = Modifier.compactTouchEnvelope(34.dp)) {
                            Row(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surfaceFloating)
                                    .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                                    .clickable { detailModuleMenuOpen = true }
                                    .padding(horizontal = 10.dp)
                                    .testTag("dictionary_detail_module_dropdown"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = if (detailTab == DictionaryDetailTab.COMPARE && crossMatches.size > 1) {
                                        "Alle (${crossMatches.size})"
                                    } else {
                                        activeEntry?.moduleShortBadge ?: activeModuleObj?.shortBadge ?: "Modul"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accent
                                    ),
                                    maxLines = 1
                                )
                                if (detailTab != DictionaryDetailTab.COMPARE && crossMatches.size > 1) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(palette.verseBg)
                                            .padding(horizontal = 4.dp, vertical = 0.5.dp)
                                    ) {
                                        Text(
                                            text = "${crossMatches.size}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.verseText
                                            )
                                        )
                                    }
                                }
                                Icon(Icons.Outlined.ExpandMore, null, tint = palette.accent, modifier = Modifier.size(14.dp))
                            }
                            DropdownMenu(
                                expanded = detailModuleMenuOpen,
                                onDismissRequest = { detailModuleMenuOpen = false },
                                containerColor = palette.surfaceFloating
                            ) {
                                if (crossMatches.size > 1) {
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.CompareArrows,
                                                    contentDescription = null,
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Vergleich: Alle (${crossMatches.size})",
                                                    fontSize = 13.sp,
                                                    fontWeight = if (detailTab == DictionaryDetailTab.COMPARE) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = palette.accent
                                                )
                                            }
                                        },
                                        onClick = {
                                            detailTab = DictionaryDetailTab.COMPARE
                                            detailModuleMenuOpen = false
                                        }
                                    )
                                    HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                                }
                                crossMatches.forEach { match ->
                                    val isCurrent = detailTab == DictionaryDetailTab.ENTRY &&
                                        match.moduleFileName.equals(activeEntry?.moduleFileName, true)
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(palette.verseBg)
                                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        text = match.moduleShortBadge,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = palette.verseText
                                                    )
                                                }
                                                Text(
                                                    text = match.topic,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = palette.text
                                                )
                                            }
                                        },
                                        trailingIcon = if (isCurrent) {
                                            {
                                                Icon(
                                                    Icons.Outlined.Check,
                                                    contentDescription = "Aktiv",
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            activeModuleFile = match.moduleFileName
                                            activeEntry = match
                                            detailTab = DictionaryDetailTab.ENTRY
                                            detailModuleMenuOpen = false
                                        }
                                    )
                                }
                                if (otherModulesWithoutMatch.isNotEmpty()) {
                                    HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                                    otherModulesWithoutMatch.forEach { mod ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "${mod.shortBadge} (kein Eintrag)",
                                                    fontSize = 12.sp,
                                                    color = palette.muted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            onClick = {
                                                activeModuleFile = mod.fileName
                                                activeTopic = null
                                                activeEntry = null
                                                detailModuleMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) {
                SanctuaryGlassPill(compact = true) {
                    SanctuaryPillTabItem(
                        label = "Eintrag",
                        icon = Icons.Outlined.MenuBook,
                        iconOnly = true,
                        selected = detailTab == DictionaryDetailTab.ENTRY,
                        onClick = { detailTab = DictionaryDetailTab.ENTRY },
                        modifier = Modifier.testTag("dictionary_detail_tab_entry")
                    )
                    if (crossMatches.size > 1) {
                        SanctuaryPillTabItem(
                            label = "Vergleich",
                            icon = Icons.Outlined.CompareArrows,
                            count = crossMatches.size,
                            iconOnly = true,
                            showZeroCount = false,
                            selected = detailTab == DictionaryDetailTab.COMPARE,
                            onClick = { detailTab = DictionaryDetailTab.COMPARE },
                            modifier = Modifier.testTag("dictionary_detail_tab_compare")
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = palette.border)

            if (isLoadingEntry) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Lade Eintrag…", style = MaterialTheme.typography.bodySmall.copy(color = palette.muted))
                }
            } else if (activeEntry == null && crossMatches.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "„$displayTopic“ nicht in den installierten Wörterbüchern gefunden.",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = navBarBottom + 28.dp)
                ) {
                    if (detailTab == DictionaryDetailTab.COMPARE && crossMatches.size > 1) {
                        itemsIndexed(
                            items = crossMatches,
                            key = { idx, item -> "dcmp_${item.moduleFileName}_$idx" }
                        ) { idx, match ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.zebraRowBackground(idx, insideCard = false))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .compactTouchEnvelope(26.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(palette.verseBg)
                                                .border(0.6.dp, palette.accent.copy(alpha = 0.22f), RoundedCornerShape(5.dp))
                                                .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                        ) {
                                            Text(
                                                text = match.moduleShortBadge,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.verseText
                                                )
                                            )
                                        }
                                        Text(
                                            text = match.topic,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = LoraFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.text
                                            )
                                        )
                                    }
                                    Box(modifier = Modifier.compactTouchEnvelope(24.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .height(24.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(palette.navActiveBg)
                                                .clickable {
                                                    activeModuleFile = match.moduleFileName
                                                    activeEntry = match
                                                    detailTab = DictionaryDetailTab.ENTRY
                                                }
                                                .padding(horizontal = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Fokus",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = palette.accent,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            )
                                        }
                                    }
                                }
                                DictionaryLexicalMetaBlock(
                                    entry = match,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (match.rawHtml.isNotBlank()) {
                                    MyBibleRichText(
                                        rawHtml = match.rawHtml,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = readingFamily,
                                            fontSize = (14.5f * display.scale).coerceIn(13f, 21f).sp,
                                            lineHeight = (14.5f * display.scale * display.lineHeight).coerceIn(18f, 32f).sp,
                                            color = palette.text
                                        ),
                                        defaultBookNumber = if (match.topic.startsWith("H", ignoreCase = true)) 10 else 470,
                                        onBibleRefClick = onBibleRefClick,
                                        onStrongClick = { code -> openTopic(code, preferStrongsJump = true) },
                                        onDictionaryTopicClick = { t -> openTopic(t) }
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                        }
                    } else {
                        activeEntry?.let { entry ->
                            item(key = "dict_entry_body") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DictionaryLexicalMetaBlock(
                                        entry = entry,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (entry.rawHtml.isNotBlank()) {
                                        MyBibleRichText(
                                            rawHtml = entry.rawHtml,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = readingFamily,
                                                fontSize = (15f * display.scale).coerceIn(13.5f, 22f).sp,
                                                lineHeight = (15f * display.scale * display.lineHeight).coerceIn(19f, 34f).sp,
                                                color = palette.text
                                            ),
                                            defaultBookNumber = if (entry.topic.startsWith("H", ignoreCase = true)) 10 else 470,
                                            onBibleRefClick = onBibleRefClick,
                                            onStrongClick = { code -> openTopic(code, preferStrongsJump = true) },
                                            onDictionaryTopicClick = { t -> openTopic(t) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom section: Unified zebra-striped editorial list for Similar & Cross-Dictionary entries
                    if (similarTopics.isNotEmpty() || crossMatches.size > 1) {
                        item(key = "dict_related_header") {
                            HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.surface)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (footerMode == DictionaryFooterMode.SIMILAR) {
                                        "Ähnliche & weitere Einträge"
                                    } else {
                                        "In anderen Wörterbüchern (${crossMatches.size})"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.muted,
                                        fontSize = 11.5.sp
                                    )
                                )
                                if (crossMatches.size > 1) {
                                    SanctuaryGlassPill(compact = true) {
                                        SanctuaryPillTabItem(
                                            label = "Ähnliche",
                                            icon = Icons.Outlined.FormatListBulleted,
                                            count = similarTopics.size,
                                            iconOnly = true,
                                            selected = footerMode == DictionaryFooterMode.SIMILAR,
                                            onClick = { footerMode = DictionaryFooterMode.SIMILAR }
                                        )
                                        SanctuaryPillTabItem(
                                            label = "Wörterbücher",
                                            icon = Icons.Outlined.CompareArrows,
                                            count = crossMatches.size,
                                            iconOnly = true,
                                            selected = footerMode == DictionaryFooterMode.OTHER_MODULES,
                                            onClick = { footerMode = DictionaryFooterMode.OTHER_MODULES }
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = palette.border.copy(alpha = 0.7f))
                        }

                        if (footerMode == DictionaryFooterMode.OTHER_MODULES && crossMatches.size > 1) {
                            itemsIndexed(
                                items = crossMatches,
                                key = { idx, m -> "dict_other_mod_${m.moduleFileName}_$idx" }
                            ) { idx, m ->
                                val isCur = m.moduleFileName.equals(activeEntry?.moduleFileName, true)
                                val preview = remember(m) { m.previewText }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(palette.zebraRowBackground(idx, insideCard = false))
                                        .clickable {
                                            activeModuleFile = m.moduleFileName
                                            activeEntry = m
                                            detailTab = DictionaryDetailTab.ENTRY
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(if (isCur) palette.navActiveBg else palette.verseBg)
                                                    .border(0.6.dp, palette.accent.copy(alpha = 0.22f), RoundedCornerShape(5.dp))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = m.moduleShortBadge,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isCur) palette.navActiveFg else palette.verseText
                                                    )
                                                )
                                            }
                                            Text(
                                                text = m.topic,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = LoraFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = palette.text,
                                                    fontSize = 13.5.sp
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (preview.isNotBlank()) {
                                            Text(
                                                text = preview,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = palette.muted,
                                                    fontSize = 11.5.sp
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = if (isCur) Icons.Outlined.Check else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = if (isCur) palette.accent else palette.muted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = palette.border.copy(alpha = 0.55f))
                            }
                        } else {
                            itemsIndexed(
                                items = similarTopics,
                                key = { idx, sim -> "dict_sim_${sim.topic}_$idx" }
                            ) { idx, sim ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(palette.zebraRowBackground(idx, insideCard = false))
                                        .clickable { openTopic(sim.topic, preferStrongsJump = false) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("dict_similar_row_$idx"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Text(
                                            text = sim.topic,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = LoraFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (sim.isStrongs) palette.symbolText else palette.text,
                                                fontSize = 13.5.sp
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (sim.preview.isNotBlank()) {
                                            Text(
                                                text = sim.preview,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = palette.muted,
                                                    fontSize = 11.5.sp
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = palette.muted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = palette.border.copy(alpha = 0.55f))
                            }
                        }
                    }
                }
            }
        } else {
            // ── TOPIC LIST & MODULE COLLECTION VIEW ──────────────────────────
            SanctuaryPageHeader(
                title = "Wörterbücher",
                subtitle = activeModuleObj?.let { mod ->
                    buildString {
                        append(mod.shortBadge)
                        if (mod.isStrongsDictionary) append(" · Strong's")
                        append(" · ${mod.entryCount} Einträge")
                    }
                } ?: "Ordner: Wörterbücher/",
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 2.dp),
                testTag = "dictionaries_page_header"
            )

            SanctuaryUnifiedActionBar(
                onBack = ::navigateBackInternal,
                backTestTag = "dictionaries_back_button",
                compact = true,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                trailing = {
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.Add,
                        contentDescription = "Wörterbuch (.sqlite3) hinzufügen",
                        size = 34.dp,
                        onClick = onImportDictionaryClick,
                        modifier = Modifier.compactTouchEnvelope(34.dp).testTag("dictionaries_import_button")
                    )
                }
            ) {
                SanctuaryGlassPill(compact = true) {
                    SanctuaryPillTabItem(
                        label = "Einträge",
                        icon = Icons.Outlined.FormatListBulleted,
                        iconOnly = true,
                        selected = pageTab == DictionaryPageTab.TOPICS,
                        onClick = { pageTab = DictionaryPageTab.TOPICS },
                        modifier = Modifier.testTag("dictionaries_tab_topics")
                    )
                    SanctuaryPillTabItem(
                        label = "Module",
                        icon = Icons.Outlined.Folder,
                        count = modules.size,
                        iconOnly = true,
                        showZeroCount = true,
                        selected = pageTab == DictionaryPageTab.MODULES,
                        onClick = { pageTab = DictionaryPageTab.MODULES },
                        modifier = Modifier.testTag("dictionaries_tab_modules")
                    )
                }

                if (modules.isNotEmpty() && pageTab == DictionaryPageTab.TOPICS) {
                    Box(modifier = Modifier.compactTouchEnvelope(34.dp)) {
                        Row(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.surfaceFloating)
                                .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                                .clickable { moduleMenuOpen = true }
                                .padding(horizontal = 10.dp)
                                .testTag("dictionaries_module_dropdown"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (activeModuleObj?.isStrongsDictionary == true) {
                                Icon(Icons.Outlined.Translate, null, tint = palette.symbolText, modifier = Modifier.size(13.dp))
                            }
                            Text(
                                text = activeModuleObj?.shortBadge ?: "Modul",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.text
                                ),
                                maxLines = 1
                            )
                            Icon(Icons.Outlined.ExpandMore, null, tint = palette.muted, modifier = Modifier.size(14.dp))
                        }
                        DropdownMenu(
                            expanded = moduleMenuOpen,
                            onDismissRequest = { moduleMenuOpen = false },
                            containerColor = palette.surfaceFloating
                        ) {
                            modules.forEach { mod ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = buildString {
                                                append(mod.shortBadge)
                                                if (mod.isStrongsDictionary) append(" [Strong's]")
                                                if (mod.displayName != mod.shortBadge) append(" · ${mod.displayName}")
                                            },
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (mod.fileName.equals(activeModuleFile, true)) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        activeModuleFile = mod.fileName
                                        moduleMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (pageTab == DictionaryPageTab.TOPICS && modules.isNotEmpty()) {
                SanctuaryCompactInput(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Begriff oder Strong-Nr. (z.B. G3056, Gnade)…",
                    leadingIcon = Icons.Outlined.Search,
                    clearable = true,
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .compactTouchEnvelope(40.dp),
                    testTag = "dictionaries_search_input"
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = palette.border)

            when (pageTab) {
                DictionaryPageTab.MODULES -> {
                    DictionaryModulesList(
                        modules = modules,
                        activeModuleFile = activeModuleFile,
                        onSelectModule = { mod ->
                            activeModuleFile = mod.fileName
                            pageTab = DictionaryPageTab.TOPICS
                        },
                        onImportClick = onImportDictionaryClick,
                        onSyncNow = onSyncNow,
                        onDeleteModule = onDeleteDictionaryModule,
                        modifier = Modifier.weight(1f)
                    )
                }

                DictionaryPageTab.TOPICS -> {
                    if (modules.isEmpty()) {
                        EmptyResourcePlaceholder(
                            title = "Keine Wörterbücher",
                            subtitle = "",
                            onImportClick = onImportDictionaryClick,
                            modifier = Modifier.weight(1f)
                        )
                    } else if (isLoadingTopics && topics.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("Lade Einträge…", style = MaterialTheme.typography.bodySmall.copy(color = palette.muted))
                        }
                    } else if (topics.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Keine passenden Einträge für „$query“.",
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(bottom = navBarBottom + 24.dp)
                        ) {
                            itemsIndexed(
                                items = topics,
                                key = { idx, item -> "dt_${item.topic}_$idx" }
                            ) { idx, item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(palette.zebraRowBackground(idx, insideCard = false))
                                        .clickable { openTopic(item.topic, preferStrongsJump = false) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Text(
                                            text = item.topic,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (item.isStrongs) palette.symbolText else palette.text
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.preview.isNotBlank()) {
                                            Text(
                                                text = item.preview,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = palette.muted,
                                                    lineHeight = 16.sp
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DictionaryModulesList(
    modules: List<SqliteDictionaryModule>,
    activeModuleFile: String?,
    onSelectModule: (SqliteDictionaryModule) -> Unit,
    onImportClick: () -> Unit,
    onSyncNow: () -> Unit,
    onDeleteModule: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "dm_folder_hint") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ordner: Wörterbücher/",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, color = palette.text)
                    )
                    Text(
                        text = "MyBible .dictionary.SQLite3 & Strong's-Module",
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.Sync,
                        contentDescription = "Ordner synchronisieren",
                        standalone = false,
                        onClick = onSyncNow
                    )
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.Add,
                        contentDescription = "Wörterbuch hinzufügen",
                        standalone = false,
                        onClick = onImportClick
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = palette.border)
        }

        if (modules.isEmpty()) {
            item(key = "dm_empty") {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Noch keine Wörterbücher installiert.",
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                    )
                }
            }
        } else {
            itemsIndexed(
                items = modules,
                key = { idx, mod -> "dmod_${mod.fileName}_$idx" }
            ) { _, mod ->
                val isSelected = activeModuleFile.equals(mod.fileName, true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectModule(mod) }
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (isSelected) palette.navActiveBg else palette.surfaceFloating)
                            .border(0.75.dp, palette.border, RoundedCornerShape(7.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = mod.shortBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) palette.navActiveFg else if (mod.isStrongsDictionary) palette.symbolText else palette.accent
                            )
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = mod.displayName,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium, color = palette.text),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (mod.isStrongsDictionary) {
                                Text(
                                    text = "Strong's",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.symbolText
                                    )
                                )
                            }
                        }
                        Text(
                            text = "${mod.entryCount} Einträge · ${mod.fileName}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, color = palette.muted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.Delete,
                        contentDescription = "Wörterbuch entfernen",
                        tint = palette.danger,
                        standalone = false,
                        onClick = { onDeleteModule(mod.fileName) }
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = palette.border)
            }
        }
    }
}

/**
 * Compact editorial lexical header for MyBibleZone Strong's / dictionary entries that carry
 * `lexeme`, `transliteration`, `pronunciation`, and/or `short_definition` columns.
 */
@Composable
internal fun DictionaryLexicalMetaBlock(
    entry: DictionaryEntry,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val cleanLex = remember(entry.lexeme) { com.example.data.BibleResourcesManager.stripHtmlQuick(entry.lexeme) }
    val cleanTrans = remember(entry.transliteration) { com.example.data.BibleResourcesManager.stripHtmlQuick(entry.transliteration) }
    val cleanPron = remember(entry.pronunciation) { com.example.data.BibleResourcesManager.stripHtmlQuick(entry.pronunciation) }
    val cleanShort = remember(entry.shortDefinition) { com.example.data.BibleResourcesManager.stripHtmlQuick(entry.shortDefinition) }
    val cleanDefStart = remember(entry.rawHtml) { com.example.data.BibleResourcesManager.stripHtmlQuick(entry.rawHtml) }
    val showShort = cleanShort.isNotBlank() && !cleanDefStart.equals(cleanShort, ignoreCase = true)
    val hasHeaderLine = cleanLex.isNotBlank() || cleanTrans.isNotBlank() || cleanPron.isNotBlank()
    if (!hasHeaderLine && !showShort) return

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(palette.surface)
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

