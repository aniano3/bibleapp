package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BibleExplorerPrefs
import com.example.data.BibleExplorerSavedVerse
import com.example.data.BibleExplorerState
import com.example.data.BibleExplorerVerse
import com.example.data.BibleVerseLine
import com.example.data.DomainType
import com.example.domain.BibleParser
import com.example.ui.components.FilterPillChip
import com.example.ui.components.SanctuaryCard
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.sanctuaryDropdownColor
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.rememberTonalPressColor
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private enum class ExplorerSubTab(val label: String, val icon: ImageVector) {
    EXPLORE("Entdecken", Icons.Outlined.Casino),
    FILTER("Filter", Icons.Outlined.Tune),
    SAVED("Merkliste", Icons.Outlined.Bookmark)
}

private data class ExplorerModeOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val hint: String
)

private val EXPLORER_MODES = listOf(
    ExplorerModeOption(
        key = "verse",
        label = "Zufallsvers",
        icon = Icons.Outlined.Casino,
        hint = "Ein einzelner Vers – ideal zum Innehalten."
    ),
    ExplorerModeOption(
        key = "chapter",
        label = "Kapitel",
        icon = Icons.Outlined.Layers,
        hint = "Das ganze Kapitel der Zufallsstelle."
    ),
    ExplorerModeOption(
        key = "blind",
        label = "Blind raten",
        icon = Icons.Outlined.VisibilityOff,
        hint = "Erst nur der Text – Stelle per Auge-Symbol aufdecken."
    )
)

private data class ExplorerOption(
    val key: String,
    val label: String,
    val hint: String = ""
)

private val TESTAMENT_OPTIONS = listOf(
    ExplorerOption("all", "Ganze Bibel"),
    ExplorerOption("at", "Altes Testament"),
    ExplorerOption("nt", "Neues Testament")
)

private val LENGTH_OPTIONS = listOf(
    ExplorerOption("any", "Alle", "Alle Verslängen gemischt."),
    ExplorerOption("short", "Kurz", "Unter 90 Zeichen – knapp und prägnant."),
    ExplorerOption("medium", "Mittel", "90–200 Zeichen – die übliche Verslänge."),
    ExplorerOption("long", "Lang", "Über 200 Zeichen – ausführliche Abschnitte.")
)

private val BOOK_SCOPE_OPTIONS = listOf(
    ExplorerOption("all", "Alle Bücher"),
    ExplorerOption("at", "Nur AT"),
    ExplorerOption("nt", "Nur NT"),
    ExplorerOption("single", "Ein Buch")
)

private val DIFFICULTY_OPTIONS = listOf(
    ExplorerOption("easy", "Vertraut", "Nur Psalmen, Sprüche, Evangelien, Römer, Hebräer & Co."),
    ExplorerOption("normal", "Ganze Bibel", "Alle 66 Bücher – Standard."),
    ExplorerOption("hard", "Alles", "Keine Einschränkung, auch kürzeste Verse.")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BibleExplorerScreen(
    explorerState: BibleExplorerState,
    activeBibleLabel: String,
    activeBibleVerseCount: Int,
    onBack: (() -> Unit)?,
    onRollVerse: suspend (BibleExplorerPrefs, String?) -> BibleExplorerVerse?,
    onFindVerse: suspend (String, Int, Int) -> BibleExplorerVerse?,
    onLoadChapterVerses: suspend (String, Int) -> List<BibleVerseLine>,
    onUpdatePrefs: ((BibleExplorerPrefs) -> BibleExplorerPrefs) -> Unit,
    onToggleSaved: (BibleExplorerVerse) -> Unit,
    onRemoveSaved: (String) -> Unit,
    onClearSaved: () -> Unit,
    onRecordSeen: (BibleExplorerVerse) -> Unit,
    onCopyText: (String) -> Unit,
    onCreateNoteForVerse: (bookName: String, chapter: Int, verse: Int) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    val scope = rememberCoroutineScope()
    val prefs = explorerState.prefs

    var activeTab by remember { mutableStateOf(ExplorerSubTab.EXPLORE) }
    var currentVerse by remember { mutableStateOf<BibleExplorerVerse?>(null) }
    var isReferenceHidden by remember { mutableStateOf(false) }
    var isRolling by remember { mutableStateOf(false) }
    var chapterVerses by remember { mutableStateOf<List<BibleVerseLine>>(emptyList()) }
    var isLoadingChapter by remember { mutableStateOf(false) }
    var showClearSavedDialog by remember { mutableStateOf(false) }
    val historyStack = remember { mutableStateListOf<BibleExplorerVerse>() }

    // Load full chapter whenever we're in "chapter" mode with an active verse
    LaunchedEffect(currentVerse?.bookName, currentVerse?.chapter, prefs.mode) {
        val v = currentVerse
        if (v != null && prefs.mode == "chapter") {
            isLoadingChapter = true
            chapterVerses = onLoadChapterVerses(v.bookName, v.chapter)
            isLoadingChapter = false
        } else {
            chapterVerses = emptyList()
            isLoadingChapter = false
        }
    }

    fun triggerRoll() {
        if (isRolling) return
        scope.launch {
            isRolling = true
            try {
                val rolled = onRollVerse(prefs, currentVerse?.refLabel)
                if (rolled == null) {
                    onShowMessage("Keine Verse in dieser Auswahl gefunden")
                } else {
                    currentVerse?.let { prev ->
                        historyStack.add(prev)
                        if (historyStack.size > 40) {
                            historyStack.removeAt(0)
                        }
                    }
                    currentVerse = rolled
                    isReferenceHidden = (prefs.mode == "blind")
                    onRecordSeen(rolled)
                }
            } finally {
                isRolling = false
            }
        }
    }

    fun stepBackInHistory() {
        if (historyStack.isEmpty()) return
        val prev = historyStack.removeAt(historyStack.lastIndex)
        currentVerse = prev
        isReferenceHidden = false
    }

    fun openSavedOrSeen(item: BibleExplorerSavedVerse) {
        scope.launch {
            val fresh = onFindVerse(item.bookName, item.chapter, item.verse) ?: item.toExplorerVerse()
            currentVerse?.let { prev ->
                if (prev.refLabel != fresh.refLabel) {
                    historyStack.add(prev)
                    if (historyStack.size > 40) historyStack.removeAt(0)
                }
            }
            currentVerse = fresh
            isReferenceHidden = false
            activeTab = ExplorerSubTab.EXPLORE
        }
    }

    fun copyCurrentVerse() {
        val v = currentVerse ?: return
        val textToCopy = if (prefs.mode == "chapter" && chapterVerses.isNotEmpty()) {
            val body = chapterVerses.joinToString(" ") { "${it.verse} ${it.text}" }
            "${v.bookName} ${v.chapter}\n\n$body"
        } else if (isReferenceHidden) {
            v.text
        } else {
            "${v.refLabel}\n${v.text}"
        }
        onCopyText(textToCopy)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 56.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Standalone Page Header
        SanctuaryPageHeader(
            title = "Bibleraten",
            subtitle = "Zufallsverse · ${activeBibleLabel.ifBlank { "Bibel" }}"
        )

        // Unified Action & Tab Bar
        SanctuaryUnifiedActionBar(
            onBack = onBack,
            backTestTag = "explorer_back_button",
            scrollableCenter = true
        ) {
            // Group 1: Explorer Tabs
            SanctuaryGlassPill(
                containerColor = palette.surfaceFloating,
                modifier = Modifier.testTag("explorer_tab_bar")
            ) {
                ExplorerSubTab.entries.forEach { tab ->
                    SanctuaryPillTabItem(
                        label = tab.label,
                        icon = tab.icon,
                        iconOnly = true,
                        count = if (tab == ExplorerSubTab.SAVED) explorerState.saved.size else null,
                        showZeroCount = tab == ExplorerSubTab.SAVED,
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        modifier = Modifier.testTag("explorer_tab_${tab.name.lowercase()}")
                    )
                }
            }

            // Group 2: Roll & Filter Actions
            SanctuaryGlassPill(containerColor = palette.surface) {
                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.Casino,
                    contentDescription = "Neuer Zufallsvers",
                    onClick = {
                        activeTab = ExplorerSubTab.EXPLORE
                        triggerRoll()
                    },
                    tint = palette.accent,
                    size = 34.dp,
                    iconSize = 17.dp,
                    standalone = false
                )
                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.Tune,
                    contentDescription = "Filter öffnen",
                    active = activeTab == ExplorerSubTab.FILTER,
                    onClick = {
                        activeTab = if (activeTab == ExplorerSubTab.FILTER) {
                            ExplorerSubTab.EXPLORE
                        } else {
                            ExplorerSubTab.FILTER
                        }
                    },
                    size = 34.dp,
                    iconSize = 17.dp,
                    standalone = false,
                    modifier = Modifier.testTag("explorer_header_filter_button")
                )
            }
        }

        // Main Tab Content
        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                fadeIn(ExpressiveMotion.fastEffects()) togetherWith
                    fadeOut(ExpressiveMotion.fastEffects())
            },
            label = "explorerTabContent"
        ) { tab ->
            when (tab) {
                ExplorerSubTab.EXPLORE -> {
                    ExplorerDiscoverContent(
                        prefs = prefs,
                        currentVerse = currentVerse,
                        chapterVerses = chapterVerses,
                        isLoadingChapter = isLoadingChapter,
                        isReferenceHidden = isReferenceHidden,
                        isRolling = isRolling,
                        canStepBack = historyStack.isNotEmpty(),
                        isSaved = currentVerse?.let { v ->
                            explorerState.saved.any { it.refLabel == v.refLabel }
                        } == true,
                        scale = display.scale,
                        onSelectMode = { newMode ->
                            onUpdatePrefs { it.copy(mode = newMode) }
                            isReferenceHidden = (newMode == "blind" && currentVerse != null)
                        },
                        onRoll = { triggerRoll() },
                        onStepBack = { stepBackInHistory() },
                        onReveal = { isReferenceHidden = false },
                        onCopy = { copyCurrentVerse() },
                        onToggleSave = { currentVerse?.let(onToggleSaved) },
                        onCreateNote = { v ->
                            onCreateNoteForVerse(v.bookName, v.chapter, v.verse)
                        },
                        onOpenFilter = { activeTab = ExplorerSubTab.FILTER }
                    )
                }

                ExplorerSubTab.FILTER -> {
                    ExplorerFilterContent(
                        prefs = prefs,
                        activeBibleLabel = activeBibleLabel,
                        activeBibleVerseCount = activeBibleVerseCount,
                        onUpdatePref = { clearsCurrent, transform ->
                            onUpdatePrefs(transform)
                            if (clearsCurrent) {
                                currentVerse = null
                                isReferenceHidden = false
                            }
                        },
                        onBackToExplore = { activeTab = ExplorerSubTab.EXPLORE }
                    )
                }

                ExplorerSubTab.SAVED -> {
                    ExplorerSavedContent(
                        saved = explorerState.saved,
                        seen = explorerState.seen,
                        onOpenItem = { openSavedOrSeen(it) },
                        onRemoveSaved = onRemoveSaved,
                        onRequestClearSaved = { showClearSavedDialog = true }
                    )
                }
            }
        }
    }

    if (showClearSavedDialog) {
        AlertDialog(
            onDismissRequest = { showClearSavedDialog = false },
            shape = RoundedCornerShape(14.dp),
            tonalElevation = 0.dp,
            containerColor = sanctuaryDropdownColor(palette, LocalDisplaySettings.current.glassEnabled),
            titleContentColor = palette.text,
            textContentColor = palette.muted,
            title = { Text("Merkliste leeren?", fontWeight = FontWeight.Bold) },
            text = { Text("Alle ${explorerState.saved.size} gemerkten Verse werden aus deiner Bibleraten-Merkliste entfernt.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearSavedDialog = false
                        onClearSaved()
                    },
                    modifier = Modifier.testTag("explorer_confirm_clear_saved")
                ) {
                    Text("Leeren", color = palette.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearSavedDialog = false }) {
                    Text("Abbrechen", color = palette.muted)
                }
            }
        )
    }
}

@Composable
private fun ExplorerDiscoverContent(
    prefs: BibleExplorerPrefs,
    currentVerse: BibleExplorerVerse?,
    chapterVerses: List<BibleVerseLine>,
    isLoadingChapter: Boolean,
    isReferenceHidden: Boolean,
    isRolling: Boolean,
    canStepBack: Boolean,
    isSaved: Boolean,
    scale: Float,
    onSelectMode: (String) -> Unit,
    onRoll: () -> Unit,
    onStepBack: () -> Unit,
    onReveal: () -> Unit,
    onCopy: () -> Unit,
    onToggleSave: () -> Unit,
    onCreateNote: (BibleExplorerVerse) -> Unit,
    onOpenFilter: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val modeMeta = EXPLORER_MODES.firstOrNull { it.key == prefs.mode } ?: EXPLORER_MODES.first()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Mode Selector Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EXPLORER_MODES.forEach { m ->
                val selected = prefs.mode == m.key
                val interaction = remember { MutableInteractionSource() }
                val baseBg by animateColorAsState(
                    targetValue = if (selected) palette.navActiveBg else palette.surface,
                    animationSpec = ExpressiveMotion.fastEffects(),
                    label = "modeChipBg"
                )
                val bg = rememberTonalPressColor(baseColor = baseBg, interactionSource = interaction)
                val fg by animateColorAsState(
                    targetValue = if (selected) palette.navActiveFg else palette.text,
                    animationSpec = ExpressiveMotion.fastEffects(),
                    label = "modeChipFg"
                )
                Surface(
                    onClick = { onSelectMode(m.key) },
                    interactionSource = interaction,
                    shape = RoundedCornerShape(8.dp),
                    color = bg,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("explorer_mode_${m.key}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 13.dp)
                    ) {
                        Icon(
                            imageVector = m.icon,
                            contentDescription = null,
                            tint = if (selected) palette.accent else palette.muted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = m.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = fg,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }

        // Verse Card
        SanctuaryCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("explorer_verse_card")
        ) {
            AnimatedContent(
                targetState = Triple(currentVerse?.refLabel, prefs.mode, isReferenceHidden),
                transitionSpec = {
                    fadeIn(ExpressiveMotion.fastEffects()) togetherWith fadeOut(ExpressiveMotion.fastEffects())
                },
                label = "explorerVerseCardTransition"
            ) { _ ->
                if (currentVerse == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.surfaceSoft
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = modeMeta.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = palette.text,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }

                        Text(
                            text = "—",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = palette.muted,
                                fontFamily = LoraFontFamily,
                                textAlign = TextAlign.Center
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp)
                        )

                        Spacer(Modifier.height(2.dp))

                        Text(
                            text = modeMeta.hint,
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                        )
                    }
                } else {
                    val isAt = currentVerse.testament.equals("at", ignoreCase = true)
                    val ntColors = palette.domainColors(DomainType.PREDIGT)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Top Meta Badges Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isReferenceHidden) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = palette.surfaceFloating
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.VisibilityOff,
                                            contentDescription = null,
                                            tint = palette.muted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Stelle verdeckt",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = palette.muted,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = palette.navActiveBg
                                ) {
                                    Text(
                                        text = "Rate die Stelle",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = palette.accent,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            } else {
                                // AT / NT badge
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isAt) palette.navActiveBg else ntColors.bg
                                ) {
                                    Text(
                                        text = if (isAt) "AT" else "NT",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (isAt) palette.accent else ntColors.fg,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }

                                // Reference Pill
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = palette.verseBg
                                ) {
                                    Text(
                                        text = if (prefs.mode == "chapter") {
                                            "${currentVerse.bookName} ${currentVerse.chapter}"
                                        } else {
                                            currentVerse.refLabel
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = palette.verseText,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }

                                Spacer(Modifier.weight(1f))

                                // Book Label Pill
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = palette.surfaceSoft
                                ) {
                                    Text(
                                        text = currentVerse.bookName,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = palette.muted,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Verse or Chapter Text Body
                        val bodyFontSize = (18f * scale).sp
                        val bodyLineHeight = (30f * scale).sp

                        if (prefs.mode == "chapter") {
                            if (isLoadingChapter) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = palette.accent,
                                        modifier = Modifier.size(26.dp),
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            } else {
                                val chapterText = remember(chapterVerses, currentVerse, palette) {
                                    buildAnnotatedString {
                                        val list = if (chapterVerses.isNotEmpty()) {
                                            chapterVerses
                                        } else {
                                            listOf(
                                                BibleVerseLine(
                                                    chapter = currentVerse.chapter,
                                                    verse = currentVerse.verse,
                                                    text = currentVerse.text
                                                )
                                            )
                                        }
                                        list.forEachIndexed { idx, line ->
                                            val isTarget = line.verse == currentVerse.verse
                                            withStyle(
                                                SpanStyle(
                                                    color = if (isTarget) palette.accent else palette.verseText,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = (12f * scale).sp,
                                                    baselineShift = BaselineShift.Superscript
                                                )
                                            ) {
                                                append("${line.verse}")
                                            }
                                            append("\u00A0")
                                            if (isTarget) {
                                                withStyle(
                                                    SpanStyle(
                                                        background = palette.highlightBg,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                ) {
                                                    append(line.text)
                                                }
                                            } else {
                                                append(line.text)
                                            }
                                            if (idx < list.lastIndex) append(" ")
                                        }
                                    }
                                }
                                Text(
                                    text = chapterText,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = LoraFontFamily,
                                        fontSize = bodyFontSize,
                                        lineHeight = bodyLineHeight,
                                        color = palette.text
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            val singleAnnotated = remember(currentVerse, isReferenceHidden, palette, scale) {
                                buildAnnotatedString {
                                    if (!isReferenceHidden) {
                                        withStyle(
                                            SpanStyle(
                                                color = palette.verseText,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = (12.5f * scale).sp,
                                                baselineShift = BaselineShift.Superscript
                                            )
                                        ) {
                                            append("${currentVerse.verse}")
                                        }
                                        append("\u00A0")
                                    }
                                    append(currentVerse.text)
                                }
                            }
                            Text(
                                text = singleAnnotated,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = LoraFontFamily,
                                    fontSize = bodyFontSize,
                                    lineHeight = bodyLineHeight,
                                    color = palette.text
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            )

                            // Prominent Reveal Pill in Blind Mode
                            if (isReferenceHidden) {
                                Surface(
                                    onClick = onReveal,
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.navActiveBg,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("explorer_reveal_button")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Visibility,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Stelle aufdecken",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = palette.navActiveFg,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(2.dp))

                        // Card Footer: Mode label + Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (prefs.mode == "chapter" && chapterVerses.isNotEmpty()) {
                                    "${modeMeta.label} · ${chapterVerses.size} Verse"
                                } else {
                                    modeMeta.label
                                },
                                style = MaterialTheme.typography.labelMedium.copy(color = palette.muted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isReferenceHidden) {
                                    IconButton(
                                        onClick = onReveal,
                                        modifier = Modifier.testTag("explorer_action_reveal")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Visibility,
                                            contentDescription = "Stelle aufdecken",
                                            tint = palette.accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = { onCreateNote(currentVerse) },
                                        modifier = Modifier.testTag("explorer_action_create_note")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.EditNote,
                                            contentDescription = "Bibelnotiz erstellen",
                                            tint = palette.muted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = onCopy,
                                    modifier = Modifier.testTag("explorer_action_copy")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = "Kopieren",
                                        tint = palette.muted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onToggleSave,
                                    modifier = Modifier.testTag("explorer_action_bookmark")
                                ) {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = if (isSaved) "Aus Merkliste entfernen" else "Merken",
                                        tint = if (isSaved) palette.star else palette.muted,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Primary Controls Row: Back + Dice CTA
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentVerse != null) {
                Surface(
                    onClick = onStepBack,
                    enabled = canStepBack,
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surfaceFloating,
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("explorer_history_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Vorheriger Vers",
                            tint = if (canStepBack) palette.text else palette.muted.copy(alpha = 0.35f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Button(
                onClick = onRoll,
                enabled = !isRolling,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.ctaBg,
                    contentColor = palette.ctaText,
                    disabledContainerColor = palette.ctaBg.copy(alpha = 0.6f),
                    disabledContentColor = palette.ctaText.copy(alpha = 0.6f)
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                contentPadding = PaddingValues(horizontal = 20.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("explorer_roll_button")
            ) {
                if (isRolling) {
                    CircularProgressIndicator(
                        color = palette.ctaText,
                        strokeWidth = 2.2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Casino,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (currentVerse == null) "Verse aufschlagen" else "Nächster Vers",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold
                    )
                )
            }
        }

        // Active Filter Summary Line + Quick "Ändern" Pill
        val scopeLabel = when {
            prefs.bookScope == "single" -> BibleParser.BOOK_BY_MYBIBLE_NUMBER[prefs.bookNumber]?.name ?: "Ein Buch"
            prefs.bookScope == "at" -> "Altes Testament"
            prefs.bookScope == "nt" -> "Neues Testament"
            prefs.testament == "at" -> "Altes Testament"
            prefs.testament == "nt" -> "Neues Testament"
            else -> "Ganze Bibel"
        }
        val lenLabel = when (prefs.length) {
            "short" -> "kurze Verse"
            "medium" -> "mittlere Verse"
            "long" -> "lange Verse"
            else -> "alle Längen"
        }
        val diffLabel = when (prefs.difficulty) {
            "easy" -> "vertraute Bücher"
            "hard" -> "alle Verse"
            else -> "alle Bücher"
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$scopeLabel · $lenLabel · $diffLabel",
                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = onOpenFilter,
                shape = RoundedCornerShape(8.dp),
                color = palette.surfaceFloating,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("explorer_change_filter_button")
            ) {
                Text(
                    text = "Ändern",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.text,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExplorerFilterContent(
    prefs: BibleExplorerPrefs,
    activeBibleLabel: String,
    activeBibleVerseCount: Int,
    onUpdatePref: (clearsCurrent: Boolean, (BibleExplorerPrefs) -> BibleExplorerPrefs) -> Unit,
    onBackToExplore: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val formattedCount = remember(activeBibleVerseCount) {
        NumberFormat.getIntegerInstance(Locale.GERMAN).format(activeBibleVerseCount)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Bereich (Testament)
        SanctuaryCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "BEREICH",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = palette.muted,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TESTAMENT_OPTIONS.forEach { opt ->
                        FilterPillChip(
                            label = opt.label,
                            selected = prefs.testament == opt.key,
                            onClick = {
                                onUpdatePref(true) { it.copy(testament = opt.key) }
                            },
                            modifier = Modifier.testTag("explorer_filter_testament_${opt.key}")
                        )
                    }
                }
            }
        }

        // Verslänge
        val activeLenMeta = LENGTH_OPTIONS.firstOrNull { it.key == prefs.length } ?: LENGTH_OPTIONS.first()
        SanctuaryCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "VERSLÄNGE",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = palette.muted,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LENGTH_OPTIONS.forEach { opt ->
                        FilterPillChip(
                            label = opt.label,
                            selected = prefs.length == opt.key,
                            onClick = {
                                onUpdatePref(false) { it.copy(length = opt.key) }
                            },
                            modifier = Modifier.testTag("explorer_filter_length_${opt.key}")
                        )
                    }
                }
                Text(
                    text = activeLenMeta.hint,
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                )
            }
        }

        // Buch-Auswahl
        SanctuaryCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "BUCH-AUSWAHL",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = palette.muted,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BOOK_SCOPE_OPTIONS.forEach { opt ->
                        FilterPillChip(
                            label = opt.label,
                            selected = prefs.bookScope == opt.key,
                            onClick = {
                                onUpdatePref(true) { it.copy(bookScope = opt.key) }
                            },
                            modifier = Modifier.testTag("explorer_filter_scope_${opt.key}")
                        )
                    }
                }

                AnimatedVisibility(
                    visible = prefs.bookScope == "single",
                    enter = fadeIn(ExpressiveMotion.fastEffects()) + expandVertically(ExpressiveMotion.defaultSpatial()),
                    exit = fadeOut(ExpressiveMotion.fastEffects()) + shrinkVertically(ExpressiveMotion.fastSpatial())
                ) {
                    Column(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Wähle ein Bibelbuch (66 Bücher)",
                            style = MaterialTheme.typography.labelMedium.copy(color = palette.muted)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BibleParser.BOOKS.forEach { book ->
                                FilterPillChip(
                                    label = book.name,
                                    selected = prefs.bookNumber == book.myBibleNumber,
                                    onClick = {
                                        onUpdatePref(true) { it.copy(bookNumber = book.myBibleNumber) }
                                    },
                                    modifier = Modifier.testTag("explorer_book_${book.myBibleNumber}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bekanntheit
        val activeDiffMeta = DIFFICULTY_OPTIONS.firstOrNull { it.key == prefs.difficulty } ?: DIFFICULTY_OPTIONS[1]
        SanctuaryCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "BEKANNTHEIT",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = palette.muted,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DIFFICULTY_OPTIONS.forEach { opt ->
                        FilterPillChip(
                            label = opt.label,
                            selected = prefs.difficulty == opt.key,
                            onClick = {
                                onUpdatePref(false) { it.copy(difficulty = opt.key) }
                            },
                            modifier = Modifier.testTag("explorer_filter_diff_${opt.key}")
                        )
                    }
                }
                Text(
                    text = activeDiffMeta.hint,
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                )
            }
        }

        // Back to Explorer CTA
        Button(
            onClick = onBackToExplore,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.ctaBg,
                contentColor = palette.ctaText
            ),
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("explorer_back_to_discover_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Zurück zum Explorer",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
            )
        }

        Text(
            text = "${activeBibleLabel.ifBlank { "Interne Bibel" }} · $formattedCount Verse · offline verfügbar",
            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
        )
    }
}

@Composable
private fun ExplorerSavedContent(
    saved: List<BibleExplorerSavedVerse>,
    seen: List<BibleExplorerSavedVerse>,
    onOpenItem: (BibleExplorerSavedVerse) -> Unit,
    onRemoveSaved: (String) -> Unit,
    onRequestClearSaved: () -> Unit
) {
    val palette = LocalSanctuaryColors.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (saved.isEmpty()) {
            SanctuaryCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            tint = palette.muted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "Noch nichts gemerkt",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = palette.text,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Tippe beim Lesen auf das Lesezeichen, um Verse zu sammeln.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = palette.muted,
                            textAlign = TextAlign.Center
                        )
                    )
                }
            }
        } else {
            SanctuaryCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "GEMERKT · ${saved.size}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = palette.muted,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        ),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )

                    saved.forEachIndexed { idx, item ->
                        ExplorerVerseListRow(
                            item = item,
                            onOpen = { onOpenItem(item) },
                            onDelete = { onRemoveSaved(item.refLabel) }
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onRequestClearSaved,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.surfaceFloating,
                            contentColor = palette.text
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("explorer_clear_saved_button")
                    ) {
                        Text(
                            text = "Merkliste leeren",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = palette.text,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }

        if (seen.isNotEmpty()) {
            SanctuaryCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ZULETZT GESEHEN",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = palette.muted,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        ),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )

                    val recentItems = seen.take(15)
                    recentItems.forEach { item ->
                        ExplorerVerseListRow(
                            item = item,
                            onOpen = { onOpenItem(item) },
                            onDelete = null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExplorerVerseListRow(
    item: BibleExplorerSavedVerse,
    onOpen: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val palette = LocalSanctuaryColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpen)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.refLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = palette.verseText,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.text,
                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(onClick = onOpen) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = "Vers öffnen",
                tint = palette.muted,
                modifier = Modifier.size(18.dp)
            )
        }

        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Entfernen",
                    tint = palette.danger,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
