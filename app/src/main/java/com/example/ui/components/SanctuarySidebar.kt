package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ImportExport
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DomainType
import com.example.data.FolderSyncConfig
import com.example.data.JournalEntry
import com.example.data.ThemeMode
import com.example.sync.FolderSyncPhase
import com.example.sync.FolderSyncState
import com.example.ui.NavDestination
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.rememberTonalPressColor

/**
 * Modern collapsible/hideable Sanctuary Workspace Sidebar.
 * Replaces the bottom dock with a calm, structured editorial navigation drawer that surfaces
 * all core areas, live entry counts, active Bible short-name, pinned quick-jumps, tools,
 * and sync/theme controls while giving every screen 100% full-height reading/writing canvas.
 */
@Composable
fun SanctuarySidebarContent(
    currentDestination: NavDestination,
    entries: List<JournalEntry>,
    peopleCount: Int,
    bookmarksCount: Int,
    attachmentsCount: Int,
    activePrayersCount: Int,
    commentaryModulesCount: Int,
    dictionaryModulesCount: Int,
    activeBibleShortName: String,
    themeMode: ThemeMode,
    folderSyncConfig: FolderSyncConfig,
    folderSyncState: FolderSyncState,
    onCollapse: () -> Unit,
    onSelectDestination: (NavDestination) -> Unit,
    onOpenEntry: (JournalEntry) -> Unit,
    onNewEntry: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenImportExport: () -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
    panelWidth: Dp = 274.dp,
    contextSections: List<Pair<String, List<RightSidebarItem>>> = emptyList()
) {
    val palette = LocalSanctuaryColors.current
    val hairline = palette.border.copy(alpha = 0.65f)

    val domainCounts = remember(entries) {
        val map = HashMap<DomainType, Int>(DomainType.entries.size)
        for (e in entries) {
            map[e.domain] = (map[e.domain] ?: 0) + 1
        }
        map
    }
    val pinnedEntries = remember(entries) {
        entries.filter { it.pinned }.take(5)
    }

    val dreamsCount = domainCounts[DomainType.TRAUM] ?: 0
    val sermonsCount = domainCounts[DomainType.PREDIGT] ?: 0
    val visionsCount = (domainCounts[DomainType.GESICHT] ?: 0) + (domainCounts[DomainType.EINDRUCK] ?: 0)
    val bibleNotesCount = domainCounts[DomainType.BIBELNOTIZ] ?: 0
    val journalCount = domainCounts[DomainType.JOURNAL] ?: 0
    val ebooksCount = domainCounts[DomainType.EBOOK] ?: 0

    val folderSynced = folderSyncConfig.isConfigured &&
        folderSyncConfig.enabled &&
        (folderSyncState.phase == FolderSyncPhase.SYNCED || folderSyncState.phase == FolderSyncPhase.IDLE)
    val hasSyncError = folderSyncState.phase == FolderSyncPhase.ERROR
    val syncDotColor = when {
        hasSyncError -> palette.danger
        folderSynced -> palette.success
        else -> palette.muted.copy(alpha = 0.45f)
    }

    Column(
        modifier = modifier
            .width(panelWidth)
            .fillMaxHeight()
            .background(palette.surface)
            .statusBarsPadding()
            .testTag("sanctuary_sidebar")
    ) {
        // 1. Compact Sidebar Brand Header + Theme + Collapse Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelectDestination(NavDestination.Home) }
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceFloating)
                        .border(1.dp, palette.border, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Bibel",
                    style = TextStyle(
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        letterSpacing = (-0.2).sp,
                        color = palette.text
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                SanctuaryGlassIconButton(
                    icon = when (themeMode) {
                        ThemeMode.LIGHT -> Icons.Outlined.LightMode
                        ThemeMode.SEPIA -> Icons.Outlined.AutoStories
                        ThemeMode.DARK -> Icons.Outlined.DarkMode
                    },
                    contentDescription = "Design wechseln (${themeMode.label})",
                    standalone = false,
                    tint = if (themeMode == ThemeMode.SEPIA) palette.accent else palette.muted,
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("sidebar_theme_toggle")
                )
                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.KeyboardDoubleArrowLeft,
                    contentDescription = "Sidebar ausblenden",
                    standalone = false,
                    tint = palette.muted,
                    onClick = onCollapse,
                    modifier = Modifier.testTag("sidebar_collapse_button")
                )
            }
        }

        // 2. Quick Create Action (uniform 36.dp height)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp)
        ) {
            val ctaInteraction = remember { MutableInteractionSource() }
            val ctaBg = rememberTonalPressColor(
                baseColor = palette.ctaBg,
                interactionSource = ctaInteraction,
                pressedTarget = palette.accent
            )
            val ctaShape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .height(SanctuaryControlTokens.ControlHeight)
                    .clip(ctaShape)
                    .background(ctaBg)
                    .clickable(interactionSource = ctaInteraction, indication = null, onClick = onNewEntry)
                    .padding(horizontal = 12.dp)
                    .testTag("sidebar_new_entry_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = palette.ctaText,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Neuer Eintrag",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = palette.ctaText,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        HorizontalDivider(color = hairline, thickness = 0.5.dp)

        // 3. Scrollable Structured Workspace Navigation
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            // Kontextfunktionen der aktuellen Leseansicht (früher rechte Sidebar) — ganz oben,
            // damit sie ohne Umweg über die Hauptnavigation erreichbar sind.
            if (contextSections.any { it.second.isNotEmpty() }) {
                contextSections.forEach { (sectionTitle, items) ->
                    if (items.isNotEmpty()) {
                        if (sectionTitle.isNotBlank()) SidebarSectionHeader(sectionTitle)
                        items.forEach { item ->
                            SidebarNavRow(
                                icon = item.icon,
                                label = item.label,
                                selected = false,
                                dotColor = item.dotColor,
                                badgeText = item.badgeText?.takeIf { it != "0" || item.showZeroBadge },
                                onClick = {
                                    item.onClick()
                                    onCollapse()
                                },
                                testTag = "sidebar_ctx_${item.id}"
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                HorizontalDivider(color = hairline, thickness = 0.5.dp)
                Spacer(Modifier.height(2.dp))
            }

            SidebarNavRow(
                icon = Icons.Outlined.Home,
                label = "Start",
                selected = currentDestination == NavDestination.Home,
                badgeText = if (entries.isNotEmpty()) "${entries.size}" else null,
                onClick = { onSelectDestination(NavDestination.Home) },
                testTag = "sidebar_nav_home"
            )
            SidebarNavRow(
                icon = Icons.Outlined.Search,
                label = "Globale Suche",
                selected = currentDestination is NavDestination.GlobalSearch,
                onClick = { onSelectDestination(NavDestination.GlobalSearch()) },
                testTag = "sidebar_nav_global_search"
            )
            SidebarNavRow(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                label = "Bibelreader",
                selected = currentDestination is NavDestination.BibleReader,
                badgeText = activeBibleShortName.ifBlank { null },
                badgeHighlighted = activeBibleShortName.isNotBlank(),
                onClick = { onSelectDestination(NavDestination.BibleReader()) },
                testTag = "sidebar_nav_bible_reader"
            )
            SidebarNavRow(
                icon = Icons.Outlined.CalendarMonth,
                label = "Leseplan",
                selected = currentDestination == NavDestination.ReadingPlan,
                onClick = { onSelectDestination(NavDestination.ReadingPlan) },
                testTag = "sidebar_nav_reading_plan"
            )
            SidebarNavRow(
                icon = Icons.Outlined.AutoStories,
                label = "eBook Reader",
                selected = currentDestination == NavDestination.EbookLibrary ||
                    (currentDestination is NavDestination.Section && currentDestination.domain == DomainType.EBOOK),
                badgeText = if (ebooksCount > 0) "$ebooksCount" else null,
                onClick = { onSelectDestination(NavDestination.EbookLibrary) },
                testTag = "sidebar_nav_ebooks"
            )
            SidebarNavRow(
                icon = Icons.Outlined.Psychology,
                label = "Bibellehrer",
                selected = currentDestination == NavDestination.AiTeacher,
                onClick = { onSelectDestination(NavDestination.AiTeacher) },
                testTag = "sidebar_nav_ai_teacher"
            )
            SidebarNavRow(
                icon = Icons.Outlined.RssFeed,
                label = "RSS Feeds",
                selected = currentDestination == NavDestination.RssFeeds,
                onClick = { onSelectDestination(NavDestination.RssFeeds) },
                testTag = "sidebar_nav_rss_feeds"
            )

            SidebarSectionHeader("BEREICHE")

            SidebarNavRow(
                icon = Icons.Outlined.Bedtime,
                label = "Träume",
                dotColor = palette.domainColors(DomainType.TRAUM).fg,
                selected = currentDestination is NavDestination.Section && currentDestination.domain == DomainType.TRAUM,
                badgeText = if (dreamsCount > 0) "$dreamsCount" else null,
                onClick = { onSelectDestination(NavDestination.Section(DomainType.TRAUM)) },
                testTag = "sidebar_nav_dreams"
            )
            SidebarNavRow(
                icon = Icons.Outlined.RecordVoiceOver,
                label = "Predigten",
                dotColor = palette.domainColors(DomainType.PREDIGT).fg,
                selected = currentDestination is NavDestination.Section && currentDestination.domain == DomainType.PREDIGT,
                badgeText = if (sermonsCount > 0) "$sermonsCount" else null,
                onClick = { onSelectDestination(NavDestination.Section(DomainType.PREDIGT)) },
                testTag = "sidebar_nav_sermons"
            )
            SidebarNavRow(
                icon = Icons.Outlined.Visibility,
                label = "Gesichte & Eindrücke",
                dotColor = palette.domainColors(DomainType.GESICHT).fg,
                selected = currentDestination is NavDestination.Section &&
                    (currentDestination.domain == DomainType.GESICHT || currentDestination.domain == DomainType.EINDRUCK),
                badgeText = if (visionsCount > 0) "$visionsCount" else null,
                onClick = { onSelectDestination(NavDestination.Section(DomainType.GESICHT)) },
                testTag = "sidebar_nav_visions"
            )
            SidebarNavRow(
                icon = Icons.AutoMirrored.Outlined.Notes,
                label = "Bibelnotizen",
                dotColor = palette.domainColors(DomainType.BIBELNOTIZ).fg,
                selected = currentDestination is NavDestination.Section && currentDestination.domain == DomainType.BIBELNOTIZ,
                badgeText = if (bibleNotesCount > 0) "$bibleNotesCount" else null,
                onClick = { onSelectDestination(NavDestination.Section(DomainType.BIBELNOTIZ)) },
                testTag = "sidebar_nav_bibelnotizen"
            )
            SidebarNavRow(
                icon = Icons.Outlined.EditNote,
                label = "Journal",
                dotColor = palette.domainColors(DomainType.JOURNAL).fg,
                selected = currentDestination is NavDestination.Section && currentDestination.domain == DomainType.JOURNAL,
                badgeText = if (journalCount > 0) "$journalCount" else null,
                onClick = { onSelectDestination(NavDestination.Section(DomainType.JOURNAL)) },
                testTag = "sidebar_nav_journal"
            )
            SidebarNavRow(
                icon = Icons.Outlined.VolunteerActivism,
                label = "Gebete",
                dotColor = palette.symbolText,
                selected = currentDestination == NavDestination.Prayers,
                badgeText = if (activePrayersCount > 0) "$activePrayersCount" else null,
                onClick = { onSelectDestination(NavDestination.Prayers) },
                testTag = "sidebar_nav_prayers"
            )

            // Pinned Quick-Jump Section (unlocks instant 1-tap access from anywhere)
            if (pinnedEntries.isNotEmpty()) {
                SidebarSectionHeader("ANGEHEFTET")
                pinnedEntries.forEach { entry ->
                    val domFg = palette.domainColors(entry.domain).fg
                    val isCurrent = currentDestination is NavDestination.Reader && currentDestination.entryId == entry.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isCurrent) palette.navActiveBg else Color.Transparent)
                            .clickable { onOpenEntry(entry) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("sidebar_pinned_${entry.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(domFg)
                        )
                        Text(
                            text = entry.title.ifBlank { "Ohne Titel" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = LoraFontFamily,
                                color = if (isCurrent) palette.navActiveFg else palette.text,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = palette.star.copy(alpha = 0.8f),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            SidebarSectionHeader("WERKZEUGE")

            SidebarNavRow(
                icon = Icons.Outlined.Explore,
                label = "Bibleraten-Explorer",
                selected = currentDestination == NavDestination.BibleExplorer,
                onClick = { onSelectDestination(NavDestination.BibleExplorer) },
                testTag = "sidebar_nav_bible_explorer"
            )
            SidebarNavRow(
                icon = Icons.Outlined.BookmarkBorder,
                label = "Lesezeichen",
                selected = currentDestination == NavDestination.Bookmarks,
                badgeText = if (bookmarksCount > 0) "$bookmarksCount" else null,
                onClick = { onSelectDestination(NavDestination.Bookmarks) },
                testTag = "sidebar_nav_bookmarks"
            )
            SidebarNavRow(
                icon = Icons.Outlined.Group,
                label = "Personen & Symbole",
                selected = currentDestination == NavDestination.PeopleAndSymbols,
                badgeText = if (peopleCount > 0) "$peopleCount" else null,
                onClick = { onSelectDestination(NavDestination.PeopleAndSymbols) },
                testTag = "sidebar_nav_people"
            )
            SidebarNavRow(
                icon = Icons.Outlined.PermMedia,
                label = "Mediathek",
                selected = currentDestination == NavDestination.MediaLibrary,
                badgeText = if (attachmentsCount > 0) "$attachmentsCount" else null,
                onClick = { onSelectDestination(NavDestination.MediaLibrary) },
                testTag = "sidebar_nav_media"
            )
        }

        // 4. Pinned Compact Footer (Sync status + Utilities)
        HorizontalDivider(color = hairline, thickness = 0.5.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenSync)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("sidebar_sync_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(syncDotColor)
                )
                Text(
                    text = when {
                        hasSyncError -> "Sync-Fehler"
                        folderSynced -> "Ordner-Sync aktiv"
                        else -> "Lokaler Speicher"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = palette.muted,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Outlined.Sync,
                    contentDescription = "Ordner-Sync öffnen",
                    tint = palette.muted,
                    modifier = Modifier.size(15.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SidebarFooterChip(
                    icon = Icons.Outlined.ImportExport,
                    label = "Daten",
                    onClick = onOpenImportExport,
                    modifier = Modifier.weight(1f),
                    testTag = "sidebar_import_export"
                )
                SidebarFooterChip(
                    icon = Icons.Outlined.Widgets,
                    label = "Widgets",
                    selected = currentDestination == NavDestination.WidgetsHub,
                    onClick = { onSelectDestination(NavDestination.WidgetsHub) },
                    modifier = Modifier.weight(1f),
                    testTag = "sidebar_widgets"
                )
                SidebarFooterChip(
                    icon = Icons.Outlined.Tune,
                    label = "Setup",
                    selected = currentDestination == NavDestination.Setup,
                    onClick = { onSelectDestination(NavDestination.Setup) },
                    modifier = Modifier.weight(1f),
                    testTag = "sidebar_setup"
                )
            }
        }
    }
}

@Composable
private fun SidebarSectionHeader(title: String) {
    val palette = LocalSanctuaryColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            color = palette.muted,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 0.7.sp
        ),
        modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 1.dp)
    )
}

@Composable
private fun SidebarNavRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    dotColor: Color? = null,
    badgeText: String? = null,
    badgeHighlighted: Boolean = false
) {
    val palette = LocalSanctuaryColors.current
    val interaction = remember { MutableInteractionSource() }
    val itemShape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
    val baseBg = if (selected) palette.navActiveBg else Color.Transparent
    val bgColor = rememberTonalPressColor(baseColor = baseBg, interactionSource = interaction)
    val fgColor by animateColorAsState(
        targetValue = if (selected) palette.navActiveFg else palette.text,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "sidebarRowFg"
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) palette.navActiveFg else (dotColor ?: palette.muted),
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "sidebarRowIcon"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(itemShape)
            .background(bgColor)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = fgColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 13.sp
            ),
            modifier = Modifier.weight(1f)
        )
        if (!badgeText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        when {
                            badgeHighlighted -> palette.verseBg
                            selected -> palette.surface
                            else -> palette.surfaceFloating
                        }
                    )
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    maxLines = 1,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (badgeHighlighted) palette.verseText else palette.muted,
                        fontWeight = if (badgeHighlighted) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun SidebarFooterChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    testTag: String = ""
) {
    val palette = LocalSanctuaryColors.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
    val baseBg = if (selected) palette.navActiveBg else palette.surfaceFloating
    val bgColor = rememberTonalPressColor(baseColor = baseBg, interactionSource = interaction)

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(SanctuaryControlTokens.ControlHeight)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, palette.border, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 6.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) palette.navActiveFg else palette.muted,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (selected) palette.navActiveFg else palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp
            )
        )
    }
}
