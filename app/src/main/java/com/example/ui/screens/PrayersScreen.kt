package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BibleRef
import com.example.data.PrayerItem
import com.example.data.PrayerOutcome
import com.example.data.PrayerStatus
import com.example.domain.BibleParser
import com.example.ui.components.SanctuaryCompactInput
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.SanctuaryColorPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PrayerFilterTab(val label: String, val icon: ImageVector, val status: PrayerStatus?) {
    ALL("Alle", Icons.Outlined.FormatListBulleted, null),
    IN_PRAYER("Im Gebet", Icons.Outlined.HourglassEmpty, PrayerStatus.IN_PRAYER),
    ANSWERED("Erhört", Icons.Outlined.CheckCircle, PrayerStatus.ANSWERED),
    GOD_REPLIED("Gott hat geantwortet", Icons.Outlined.AutoAwesome, PrayerStatus.GOD_REPLIED),
    ABORTED("Abgebrochen", Icons.Outlined.Cancel, PrayerStatus.ABORTED)
}

@Composable
fun PrayersScreen(
    prayers: List<PrayerItem>,
    onBack: () -> Unit,
    onSavePrayer: (PrayerItem) -> Unit,
    onUpdateStatus: (PrayerItem, PrayerStatus) -> Unit,
    onUpdateOutcome: (PrayerItem, PrayerOutcome) -> Unit,
    onTogglePin: (PrayerItem) -> Unit,
    onDeletePrayer: (PrayerItem) -> Unit,
    onBibleRefClick: (BibleRef) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var activeTab by remember { mutableStateOf(PrayerFilterTab.ALL) }
    var outcomeFilter by remember { mutableStateOf<PrayerOutcome?>(null) }
    var outcomeMenuOpen by remember { mutableStateOf(false) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var editingPrayer by remember { mutableStateOf<PrayerItem?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val countsByStatus = remember(prayers) {
        mapOf(
            PrayerFilterTab.ALL to prayers.size,
            PrayerFilterTab.IN_PRAYER to prayers.count { it.status == PrayerStatus.IN_PRAYER },
            PrayerFilterTab.ANSWERED to prayers.count { it.status == PrayerStatus.ANSWERED },
            PrayerFilterTab.GOD_REPLIED to prayers.count { it.status == PrayerStatus.GOD_REPLIED },
            PrayerFilterTab.ABORTED to prayers.count { it.status == PrayerStatus.ABORTED }
        )
    }

    val filtered = remember(prayers, activeTab, outcomeFilter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.GERMAN)
        prayers.filter { item ->
            val matchStatus = activeTab.status == null || item.status == activeTab.status
            val matchOutcome = outcomeFilter == null || item.outcome == outcomeFilter
            val matchQuery = q.isEmpty() ||
                item.title.lowercase(Locale.GERMAN).contains(q) ||
                item.reason.lowercase(Locale.GERMAN).contains(q) ||
                item.answerNote.lowercase(Locale.GERMAN).contains(q) ||
                item.bibleRefText.lowercase(Locale.GERMAN).contains(q)
            matchStatus && matchOutcome && matchQuery
        }
    }

    val activeSubtitle = buildString {
        append(activeTab.label)
        append(" · ")
        append(filtered.size)
        if (outcomeFilter != null) {
            append(" · ")
            append(outcomeFilter!!.label)
        }
    }

    // Rechte Kontext-Sidebar (RightSidebarSpec)
    val prSidebarController = com.example.ui.components.LocalRightSidebarController.current
    val prSidebarSpec = com.example.ui.components.RightSidebarSpec(
        title = "Gebete",
        subtitle = "${prayers.size} gesamt",
        sections = listOf(
            "STATUS" to PrayerFilterTab.entries.map { tab ->
                val count = countsByStatus[tab] ?: 0
                com.example.ui.components.RightSidebarItem(
                    id = "prayer_tab_${tab.name.lowercase()}",
                    label = tab.label,
                    icon = tab.icon,
                    badgeText = if (count > 0) count.toString() else null,
                    dotColor = if (activeTab == tab) palette.accent else null,
                    onClick = { activeTab = tab }
                )
            }
        )
    )
    androidx.compose.runtime.LaunchedEffect(prSidebarController, prSidebarSpec) {
        prSidebarController?.publish(prSidebarSpec)
    }
    androidx.compose.runtime.DisposableEffect(prSidebarController) {
        onDispose {
            if (prSidebarController?.spec?.title == "Gebete") {
                prSidebarController.publish(null)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        SanctuaryPageHeader(
            title = "Gebete",
            subtitle = activeSubtitle,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 2.dp),
            testTag = "prayers_page_header"
        )

        SanctuaryUnifiedActionBar(
            onBack = onBack,
            backTestTag = "prayers_back_button",
            modifier = Modifier.padding(horizontal = 10.dp),
            trailing = {
                Box {
                    val outcomeActive = outcomeFilter != null
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (outcomeActive) palette.navActiveBg else palette.surfaceFloating)
                            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                            .clickable { outcomeMenuOpen = true }
                            .padding(horizontal = 8.dp)
                            .testTag("prayers_outcome_filter_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = when (outcomeFilter) {
                                PrayerOutcome.POSITIVE -> Icons.Outlined.ThumbUp
                                PrayerOutcome.NEGATIVE -> Icons.Outlined.ThumbDown
                                else -> Icons.Outlined.ExpandMore
                            },
                            contentDescription = "Wertung filtern",
                            tint = if (outcomeActive) palette.navActiveFg else palette.muted,
                            modifier = Modifier.size(15.dp)
                        )
                        if (outcomeActive) {
                            Text(
                                text = outcomeFilter!!.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.navActiveFg
                                )
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = outcomeMenuOpen,
                        onDismissRequest = { outcomeMenuOpen = false },
                        containerColor = palette.surfaceFloating
                    ) {
                        DropdownMenuItem(
                            text = { Text("Alle Wertungen", fontSize = 13.sp) },
                            onClick = {
                                outcomeFilter = null
                                outcomeMenuOpen = false
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.ThumbUp, null, tint = palette.success, modifier = Modifier.size(16.dp)) },
                            text = { Text("Positiv", fontSize = 13.sp) },
                            onClick = {
                                outcomeFilter = PrayerOutcome.POSITIVE
                                outcomeMenuOpen = false
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.ThumbDown, null, tint = palette.danger, modifier = Modifier.size(16.dp)) },
                            text = { Text("Negativ", fontSize = 13.sp) },
                            onClick = {
                                outcomeFilter = PrayerOutcome.NEGATIVE
                                outcomeMenuOpen = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Neutral", fontSize = 13.sp) },
                            onClick = {
                                outcomeFilter = PrayerOutcome.NONE
                                outcomeMenuOpen = false
                            }
                        )
                    }
                }
                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.Search,
                    contentDescription = "Gebete durchsuchen",
                    active = searchVisible,
                    onClick = {
                        searchVisible = !searchVisible
                        if (!searchVisible) searchQuery = ""
                    },
                    modifier = Modifier.testTag("prayers_search_toggle")
                )
                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.Add,
                    contentDescription = "Neues Gebet",
                    active = true,
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("prayers_add_button")
                )
            }
        ) {
            SanctuaryGlassPill {
                PrayerFilterTab.entries.forEach { tab ->
                    SanctuaryPillTabItem(
                        label = tab.label,
                        icon = tab.icon,
                        count = countsByStatus[tab] ?: 0,
                        iconOnly = true,
                        showZeroCount = false,
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        modifier = Modifier.testTag("prayers_tab_${tab.name.lowercase(Locale.ROOT)}")
                    )
                }
            }
        }

        if (searchVisible) {
            SanctuaryCompactInput(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Gebete, Gründe oder Bibelstellen suchen…",
                leadingIcon = Icons.Outlined.Search,
                clearable = true,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                testTag = "prayers_search_input"
            )
        }

        HorizontalDivider(thickness = 0.5.dp, color = palette.border)

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = palette.muted.copy(alpha = 0.6f),
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = "Keine Gebete",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = LoraFontFamily,
                            color = palette.text
                        )
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = navBarBottom + 24.dp)
            ) {
                itemsIndexed(
                    items = filtered,
                    key = { idx, item -> "pr_${item.id}_$idx" }
                ) { idx, item ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.zebraRowBackground(idx, insideCard = false))
                    ) {
                        PrayerCompactRow(
                            item = item,
                            onEdit = { editingPrayer = item },
                            onStatusChange = { st -> onUpdateStatus(item, st) },
                            onOutcomeChange = { out -> onUpdateOutcome(item, out) },
                            onTogglePin = { onTogglePin(item) },
                            onDelete = { onDeletePrayer(item) },
                            onBibleRefClick = onBibleRefClick
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                }
            }
        }
    }

    if (showCreateDialog) {
        PrayerEditorDialog(
            initial = null,
            onDismiss = { showCreateDialog = false },
            onSave = { item ->
                onSavePrayer(item)
                showCreateDialog = false
            }
        )
    }

    editingPrayer?.let { current ->
        PrayerEditorDialog(
            initial = current,
            onDismiss = { editingPrayer = null },
            onSave = { updated ->
                onSavePrayer(updated)
                editingPrayer = null
            }
        )
    }
}

@Composable
private fun PrayerCompactRow(
    item: PrayerItem,
    onEdit: () -> Unit,
    onStatusChange: (PrayerStatus) -> Unit,
    onOutcomeChange: (PrayerOutcome) -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onBibleRefClick: (BibleRef) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var statusMenuOpen by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }
    val statusColor = prayerStatusColor(item.status, palette)
    val statusIcon = prayerStatusIcon(item.status)
    val parsedRef = remember(item.bibleRefText) {
        item.bibleRefText.takeIf { it.isNotBlank() }?.let { BibleParser.parseSingleRef(it) }
    }
    val dateLabel = remember(item.createdAt) {
        if (item.createdAt > 0L) {
            runCatching { SimpleDateFormat("dd.MM.yy", Locale.GERMAN).format(Date(item.createdAt)) }.getOrDefault("")
        } else ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Quick status badge / dropdown anchor
        Box(modifier = Modifier.padding(top = 1.dp)) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.13f))
                    .border(0.75.dp, statusColor.copy(alpha = 0.42f), CircleShape)
                    .clickable { statusMenuOpen = true }
                    .testTag("prayer_status_btn_${item.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = item.status.label,
                    tint = statusColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            DropdownMenu(
                expanded = statusMenuOpen,
                onDismissRequest = { statusMenuOpen = false },
                containerColor = palette.surfaceFloating
            ) {
                PrayerStatus.entries.forEach { st ->
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = prayerStatusIcon(st),
                                contentDescription = null,
                                tint = prayerStatusColor(st, palette),
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        text = {
                            Text(
                                text = st.label,
                                fontSize = 13.sp,
                                fontWeight = if (st == item.status) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onStatusChange(st)
                            statusMenuOpen = false
                        }
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Outlined.ThumbUp, null, tint = palette.success, modifier = Modifier.size(15.dp)) },
                    text = { Text("Wertung: Positiv", fontSize = 12.5.sp) },
                    onClick = {
                        onOutcomeChange(if (item.outcome == PrayerOutcome.POSITIVE) PrayerOutcome.NONE else PrayerOutcome.POSITIVE)
                        statusMenuOpen = false
                    }
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Outlined.ThumbDown, null, tint = palette.danger, modifier = Modifier.size(15.dp)) },
                    text = { Text("Wertung: Negativ", fontSize = 12.5.sp) },
                    onClick = {
                        onOutcomeChange(if (item.outcome == PrayerOutcome.NEGATIVE) PrayerOutcome.NONE else PrayerOutcome.NEGATIVE)
                        statusMenuOpen = false
                    }
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (item.pinned) {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = "Angepinnt",
                        tint = palette.accent,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text,
                        lineHeight = 19.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }

            if (item.reason.isNotBlank()) {
                Text(
                    text = item.reason,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = palette.muted,
                        lineHeight = 16.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (item.answerNote.isNotBlank()) {
                Text(
                    text = "Antwort: ${item.answerNote}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = statusColor,
                        lineHeight = 15.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = item.status.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = statusColor
                    )
                )
                if (item.outcome != PrayerOutcome.NONE) {
                    val isPos = item.outcome == PrayerOutcome.POSITIVE
                    val ocColor = if (isPos) palette.success else palette.danger
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ocColor.copy(alpha = 0.12f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (isPos) Icons.Outlined.ThumbUp else Icons.Outlined.ThumbDown,
                            contentDescription = item.outcome.label,
                            tint = ocColor,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = item.outcome.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ocColor
                            )
                        )
                    }
                }
                if (parsedRef != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.accent.copy(alpha = 0.1f))
                            .clickable { onBibleRefClick(parsedRef) }
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MenuBook,
                            contentDescription = parsedRef.label,
                            tint = palette.accent,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = parsedRef.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.accent
                            )
                        )
                    }
                }
                if (dateLabel.isNotBlank()) {
                    Text(
                        text = "· $dateLabel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            color = palette.muted.copy(alpha = 0.75f)
                        )
                    )
                }
            }
        }

        Box {
            SanctuaryGlassIconButton(
                icon = Icons.Outlined.MoreVert,
                contentDescription = "Gebet-Optionen",
                standalone = false,
                onClick = { moreMenuOpen = true }
            )
            DropdownMenu(
                expanded = moreMenuOpen,
                onDismissRequest = { moreMenuOpen = false },
                containerColor = palette.surfaceFloating
            ) {
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(16.dp)) },
                    text = { Text("Bearbeiten", fontSize = 13.sp) },
                    onClick = {
                        moreMenuOpen = false
                        onEdit()
                    }
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Outlined.PushPin, null, modifier = Modifier.size(16.dp)) },
                    text = { Text(if (item.pinned) "Lösen" else "Anpinnen", fontSize = 13.sp) },
                    onClick = {
                        moreMenuOpen = false
                        onTogglePin()
                    }
                )
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = palette.danger, modifier = Modifier.size(16.dp)) },
                    text = { Text("Löschen", fontSize = 13.sp, color = palette.danger) },
                    onClick = {
                        moreMenuOpen = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun PrayerEditorDialog(
    initial: PrayerItem?,
    onDismiss: () -> Unit,
    onSave: (PrayerItem) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var reason by remember(initial) { mutableStateOf(initial?.reason.orEmpty()) }
    var status by remember(initial) { mutableStateOf(initial?.status ?: PrayerStatus.IN_PRAYER) }
    var outcome by remember(initial) { mutableStateOf(initial?.outcome ?: PrayerOutcome.NONE) }
    var answerNote by remember(initial) { mutableStateOf(initial?.answerNote.orEmpty()) }
    var bibleRefText by remember(initial) { mutableStateOf(initial?.bibleRefText.orEmpty()) }
    var statusExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Text(
                text = if (initial == null) "Neues Gebet" else "Gebet bearbeiten",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = LoraFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SanctuaryCompactInput(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = "Gebetstitel (Pflichtfeld)…",
                    clearable = true,
                    testTag = "prayer_editor_title_input"
                )
                SanctuaryCompactInput(
                    value = reason,
                    onValueChange = { reason = it },
                    placeholder = "Grund / Anliegen (optional)…",
                    singleLine = false,
                    testTag = "prayer_editor_reason_input"
                )

                // Status dropdown
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceFloating)
                            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                            .clickable { statusExpanded = true }
                            .padding(horizontal = 12.dp)
                            .testTag("prayer_editor_status_dropdown"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = prayerStatusIcon(status),
                                contentDescription = null,
                                tint = prayerStatusColor(status, palette),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = status.label,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    color = palette.text
                                )
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ExpandMore,
                            contentDescription = "Status wählen",
                            tint = palette.muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = statusExpanded,
                        onDismissRequest = { statusExpanded = false },
                        containerColor = palette.surfaceFloating
                    ) {
                        PrayerStatus.entries.forEach { st ->
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = prayerStatusIcon(st),
                                        contentDescription = null,
                                        tint = prayerStatusColor(st, palette),
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                text = { Text(st.label, fontSize = 13.sp) },
                                onClick = {
                                    status = st
                                    statusExpanded = false
                                }
                            )
                        }
                    }
                }

                // Outcome chips: Neutral / Positiv / Negativ
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PrayerOutcome.entries.forEach { opt ->
                        val selected = outcome == opt
                        val tint = when (opt) {
                            PrayerOutcome.POSITIVE -> palette.success
                            PrayerOutcome.NEGATIVE -> palette.danger
                            PrayerOutcome.NONE -> palette.muted
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) tint.copy(alpha = 0.14f) else palette.surfaceFloating)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) tint.copy(alpha = 0.55f) else palette.border,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { outcome = opt }
                                .padding(horizontal = 6.dp)
                                .testTag("prayer_outcome_${opt.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (opt == PrayerOutcome.POSITIVE || opt == PrayerOutcome.NEGATIVE) {
                                Icon(
                                    imageVector = if (opt == PrayerOutcome.POSITIVE) Icons.Outlined.ThumbUp else Icons.Outlined.ThumbDown,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = opt.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) tint else palette.muted
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                SanctuaryCompactInput(
                    value = answerNote,
                    onValueChange = { answerNote = it },
                    placeholder = "Antwort / Notiz (optional)…",
                    singleLine = false,
                    testTag = "prayer_editor_answer_input"
                )
                SanctuaryCompactInput(
                    value = bibleRefText,
                    onValueChange = { bibleRefText = it },
                    placeholder = "Bibelstelle (z.B. Phil 4,6 — optional)",
                    leadingIcon = Icons.Outlined.MenuBook,
                    clearable = true,
                    testTag = "prayer_editor_ref_input"
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.trim().isNotEmpty(),
                onClick = {
                    val base = initial ?: PrayerItem(id = "", title = title.trim())
                    onSave(
                        base.copy(
                            title = title.trim(),
                            reason = reason.trim(),
                            status = status,
                            outcome = outcome,
                            answerNote = answerNote.trim(),
                            bibleRefText = bibleRefText.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("prayer_editor_save_button")
            ) {
                Text("Speichern", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen", color = palette.muted)
            }
        }
    )
}

private fun prayerStatusIcon(status: PrayerStatus): ImageVector = when (status) {
    PrayerStatus.IN_PRAYER -> Icons.Outlined.HourglassEmpty
    PrayerStatus.ANSWERED -> Icons.Outlined.CheckCircle
    PrayerStatus.GOD_REPLIED -> Icons.Outlined.AutoAwesome
    PrayerStatus.ABORTED -> Icons.Outlined.Cancel
}

private fun prayerStatusColor(status: PrayerStatus, palette: SanctuaryColorPalette): Color = when (status) {
    PrayerStatus.IN_PRAYER -> palette.symbolText
    PrayerStatus.ANSWERED -> palette.success
    PrayerStatus.GOD_REPLIED -> palette.personText
    PrayerStatus.ABORTED -> palette.danger
}
