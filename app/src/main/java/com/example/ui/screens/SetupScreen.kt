package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.data.AttachmentStorageManager
import com.example.data.CustomFontItem
import com.example.data.DisplaySettings
import com.example.data.FolderSyncConfig
import com.example.data.ImportMode
import com.example.sync.FolderSyncPhase
import com.example.sync.FolderSyncState
import com.example.ui.components.SanctuaryCard
import com.example.ui.components.SanctuaryDropdown
import com.example.ui.components.SanctuaryDropdownOption
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.folderSyncStatusColor
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors

private enum class SetupTab(
    val label: String,
    val subtitle: String,
    val icon: ImageVector
) {
    TOOLS("Bereiche", "Werkzeuge & ausgelagerte Ansichten", Icons.Outlined.GridView),
    DESIGN("Gestaltung", "Farben, Schriftarten & Leselayout", Icons.Outlined.Palette),
    DATA("Daten", "Lokaler Ordner-Sync & Sicherung", Icons.Outlined.Sync)
}

private enum class SetupImportSource(val label: String, val icon: ImageVector, val supportsMode: Boolean) {
    JSON_OR_HTML("JSON / HTML Backup", Icons.Outlined.UploadFile, true),
    SQLITE_BIBLE("SQLite Bibel", Icons.Outlined.Storage, true),
    MARKDOWN("Markdown (.md)", Icons.Outlined.Description, false)
}

@Immutable
data class SetupLibraryStats(
    val entriesCount: Int = 0,
    val bibleNotesCount: Int = 0,
    val ebooksCount: Int = 0,
    val ebookAuthorsCount: Int = 0,
    val ebookCategoriesCount: Int = 0,
    val sermonsCount: Int = 0,
    val dreamsCount: Int = 0,
    val visionsCount: Int = 0,
    val journalCount: Int = 0,
    val collectionsCount: Int = 0,
    val peopleCount: Int = 0,
    val bookmarksCount: Int = 0,
    val attachmentsCount: Int = 0,
    val attachmentsTotalBytes: Long = 0L,
    val prayersCount: Int = 0,
    val activePrayersCount: Int = 0,
    val answeredPrayersCount: Int = 0,
    val bibleModulesCount: Int = 0,
    val commentaryModulesCount: Int = 0,
    val dictionaryModulesCount: Int = 0,
    val strongsDictionariesCount: Int = 0,
    val bibleExplorerSavedCount: Int = 0
)

@Composable
fun SetupScreen(
    display: DisplaySettings,
    folderSyncConfig: FolderSyncConfig,
    folderSyncState: FolderSyncState,
    stats: SetupLibraryStats,
    onBack: () -> Unit,
    onOpenBibleReader: () -> Unit = {},
    onOpenCommentaries: () -> Unit = {},
    onOpenDictionaries: () -> Unit = {},
    onOpenPrayers: () -> Unit = {},
    onOpenEbooks: () -> Unit = {},
    onOpenBibleExplorer: () -> Unit = {},
    onOpenPeople: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenMediaLibrary: () -> Unit = {},
    onOpenWidgetsHub: () -> Unit = {},
    onOpenDeviceSync: () -> Unit,
    onPickSyncFolder: () -> Unit,
    onForceFolderSyncNow: () -> Unit,
    onUpdateDisplay: ((DisplaySettings) -> DisplaySettings) -> Unit,
    onResetDisplay: () -> Unit,
    onUploadCustomFont: () -> Unit,
    onDeleteCustomFont: (CustomFontItem) -> Unit,
    onExportJson: () -> Unit,
    onImportJsonOrHtml: (ImportMode) -> Unit,
    onImportMarkdownFiles: () -> Unit,
    onImportSqliteBible: (ImportMode) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var activeTabName by rememberSaveable { mutableStateOf(SetupTab.TOOLS.name) }
    val activeTab = remember(activeTabName) {
        SetupTab.entries.firstOrNull { it.name == activeTabName } ?: SetupTab.TOOLS
    }

    // Rechte Kontext-Sidebar (RightSidebarSpec)
    val setupSidebarController = com.example.ui.components.LocalRightSidebarController.current
    val setupSidebarSpec = com.example.ui.components.RightSidebarSpec(
        title = "Einstellungen",
        subtitle = activeTab.label,
        sections = listOf(
            "BEREICH" to SetupTab.entries.map { tab ->
                com.example.ui.components.RightSidebarItem(
                    id = "setup_sb_${tab.name.lowercase()}",
                    label = tab.label,
                    icon = tab.icon,
                    dotColor = if (activeTab == tab) palette.accent else null,
                    onClick = { activeTabName = tab.name }
                )
            }
        )
    )
    androidx.compose.runtime.LaunchedEffect(setupSidebarController, setupSidebarSpec) {
        setupSidebarController?.publish(setupSidebarSpec)
    }
    androidx.compose.runtime.DisposableEffect(setupSidebarController) {
        onDispose {
            if (setupSidebarController?.spec?.title == "Einstellungen") {
                setupSidebarController.publish(null)
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 0.dp, end = 0.dp, top = 4.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Standalone left-aligned page title
            SanctuaryPageHeader(
                title = "Einstellungen",
                subtitle = activeTab.subtitle
            )

            // Unified single-line action & tab bar with grouped pills
            SanctuaryUnifiedActionBar(
                onBack = onBack,
                backTestTag = "setup_back_button",
                scrollableCenter = true
            ) {
                // Group 1: Settings Sections
                SanctuaryGlassPill(
                    containerColor = palette.surfaceFloating,
                    modifier = Modifier.testTag("setup_tab_bar")
                ) {
                    SetupTab.entries.forEach { tab ->
                        SanctuaryPillTabItem(
                            label = tab.label,
                            icon = tab.icon,
                            iconOnly = true,
                            selected = tab == activeTab,
                            onClick = { activeTabName = tab.name },
                            modifier = Modifier.testTag("setup_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                // Group 2: Display Reset Action
                if (activeTab == SetupTab.DESIGN) {
                    SanctuaryGlassPill(containerColor = palette.surface) {
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.Refresh,
                            contentDescription = "Darstellung zurücksetzen",
                            onClick = onResetDisplay,
                            size = 34.dp,
                            iconSize = 17.dp,
                            standalone = false,
                            modifier = Modifier.testTag("setup_reset_display")
                        )
                    }
                }
            }

            // Tab Content
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn(ExpressiveMotion.defaultEffects()) togetherWith
                        fadeOut(ExpressiveMotion.fastEffects())
                },
                label = "setupTabContent"
            ) { tab ->
                when (tab) {
                    SetupTab.TOOLS -> SetupToolsTab(
                        stats = stats,
                        onOpenBibleReader = onOpenBibleReader,
                        onOpenCommentaries = onOpenCommentaries,
                        onOpenDictionaries = onOpenDictionaries,
                        onOpenPrayers = onOpenPrayers,
                        onOpenEbooks = onOpenEbooks,
                        onOpenBibleExplorer = onOpenBibleExplorer,
                        onOpenPeople = onOpenPeople,
                        onOpenBookmarks = onOpenBookmarks,
                        onOpenMediaLibrary = onOpenMediaLibrary,
                        onOpenWidgetsHub = onOpenWidgetsHub
                    )

                    SetupTab.DESIGN -> SetupDesignTab(
                        display = display,
                        onUpdateDisplay = onUpdateDisplay,
                        onUploadCustomFont = onUploadCustomFont,
                        onDeleteCustomFont = onDeleteCustomFont
                    )

                    SetupTab.DATA -> SetupDataAndSyncTab(
                        folderSyncConfig = folderSyncConfig,
                        folderSyncState = folderSyncState,
                        stats = stats,
                        onOpenDeviceSync = onOpenDeviceSync,
                        onPickSyncFolder = onPickSyncFolder,
                        onForceFolderSyncNow = onForceFolderSyncNow,
                        onExportJson = onExportJson,
                        onImportJsonOrHtml = onImportJsonOrHtml,
                        onImportMarkdownFiles = onImportMarkdownFiles,
                        onImportSqliteBible = onImportSqliteBible
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SetupToolsTab(
    stats: SetupLibraryStats,
    onOpenBibleReader: () -> Unit,
    onOpenCommentaries: () -> Unit,
    onOpenDictionaries: () -> Unit,
    onOpenPrayers: () -> Unit,
    onOpenEbooks: () -> Unit,
    onOpenBibleExplorer: () -> Unit,
    onOpenPeople: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenMediaLibrary: () -> Unit,
    onOpenWidgetsHub: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val hairline = palette.border.copy(alpha = 0.45f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("setup_tools_hub_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Row 1: Bibelreader & Kommentare
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SetupToolTile(
                icon = Icons.Outlined.CollectionsBookmark,
                iconTint = palette.verseText,
                title = "Bibelreader",
                subtitle = if (stats.bibleModulesCount == 1) "1 Übersetzung" else "${stats.bibleModulesCount} Übersetzungen",
                badge = "${stats.bibleModulesCount}",
                onClick = onOpenBibleReader,
                testTag = "setup_open_bible_reader",
                modifier = Modifier.weight(1f)
            )
            SetupToolTile(
                icon = Icons.Outlined.VolunteerActivism,
                iconTint = palette.accent,
                title = "Gebete",
                subtitle = if (stats.prayersCount > 0) {
                    "${stats.activePrayersCount} offen · ${stats.answeredPrayersCount} erhört"
                } else {
                    "Gebetssammlung"
                },
                badge = "${stats.prayersCount}",
                onClick = onOpenPrayers,
                testTag = "setup_open_prayers",
                modifier = Modifier.weight(1f)
            )
        }

        // Row 2: eBooks & Bibleraten
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SetupToolTile(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                iconTint = palette.text,
                title = "eBooks",
                subtitle = if (stats.ebooksCount > 0) {
                    "${stats.ebookAuthorsCount} Autoren · ${stats.ebookCategoriesCount} Kat."
                } else {
                    "Bücher & Autoren"
                },
                badge = "${stats.ebooksCount}",
                onClick = onOpenEbooks,
                testTag = "setup_open_ebooks",
                modifier = Modifier.weight(1f)
            )
            SetupToolTile(
                icon = Icons.Outlined.Casino,
                iconTint = palette.accent,
                title = "Bibleraten",
                subtitle = "Zufallsverse & Quiz",
                badge = if (stats.bibleExplorerSavedCount > 0) "${stats.bibleExplorerSavedCount}" else null,
                onClick = onOpenBibleExplorer,
                testTag = "setup_open_bible_explorer",
                modifier = Modifier.weight(1f)
            )
        }

        // Row 4: Personen & Lesezeichen
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SetupToolTile(
                icon = Icons.Outlined.Group,
                iconTint = palette.personText,
                title = "Personen",
                subtitle = "Traumerkennung",
                badge = "${stats.peopleCount}",
                onClick = onOpenPeople,
                testTag = "setup_open_people",
                modifier = Modifier.weight(1f)
            )
            SetupToolTile(
                icon = Icons.Outlined.Bookmarks,
                iconTint = palette.text,
                title = "Lesezeichen",
                subtitle = "Marker & Fortschritt",
                badge = "${stats.bookmarksCount}",
                onClick = onOpenBookmarks,
                testTag = "setup_open_bookmarks",
                modifier = Modifier.weight(1f)
            )
        }

        // Row 5: Medien & Anhänge & Widgets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SetupToolTile(
                icon = Icons.Outlined.PermMedia,
                iconTint = palette.accent,
                title = "Medien & Anhänge",
                subtitle = if (stats.attachmentsTotalBytes > 0L) {
                    AttachmentStorageManager.formatFileSize(stats.attachmentsTotalBytes)
                } else {
                    "Audio, Video, Bilder & PDF"
                },
                badge = "${stats.attachmentsCount}",
                onClick = onOpenMediaLibrary,
                testTag = "setup_open_media_library",
                modifier = Modifier.weight(1f)
            )
            SetupToolTile(
                icon = Icons.Outlined.Widgets,
                iconTint = palette.verseText,
                title = "Widgets",
                subtitle = "Homescreen & Design",
                badge = "3",
                onClick = onOpenWidgetsHub,
                testTag = "setup_open_widgets_hub",
                modifier = Modifier.weight(1f)
            )
        }

        // Expanded Library & Module Statistics Card
        val totalModules = stats.bibleModulesCount + stats.commentaryModulesCount + stats.dictionaryModulesCount
        SanctuaryCard(modifier = Modifier.testTag("setup_stats_card")) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SetupSectionHeader(
                    icon = Icons.Outlined.Analytics,
                    title = "Statistik & Bestand",
                    badge = "${stats.entriesCount + stats.prayersCount} gesamt"
                )

                // Top KPI Grid: Row 1 (Inhalte)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SetupMiniStat(value = "${stats.entriesCount}", label = "Einträge", modifier = Modifier.weight(1f))
                    SetupMiniStat(value = "${stats.bibleNotesCount}", label = "Bibelnotizen", modifier = Modifier.weight(1f))
                    SetupMiniStat(value = "${stats.ebooksCount}", label = "eBooks", modifier = Modifier.weight(1f))
                }

                com.example.ui.components.SanctuaryDashedDivider(color = hairline)

                // Top KPI Grid: Row 2 (Module & Struktur)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SetupMiniStat(value = "${stats.prayersCount}", label = "Gebete", modifier = Modifier.weight(1f))
                    SetupMiniStat(value = "${stats.bibleModulesCount}", label = "Bibeln", modifier = Modifier.weight(1f))
                    SetupMiniStat(value = "${stats.collectionsCount}", label = "Sammlungen", modifier = Modifier.weight(1f))
                }

                com.example.ui.components.SanctuaryDashedDivider(color = hairline)

                // Kompakt: nur eindeutige Detailwerte (keine Dopplungen zu den KPIs oben)
                val detailRows = remember(stats) {
                    listOf(
                        "Predigten" to "${stats.sermonsCount}",
                        "Träume · Gesichte" to "${stats.dreamsCount} · ${stats.visionsCount}",
                        "Journal" to "${stats.journalCount}",
                        "Autoren · Kategorien" to "${stats.ebookAuthorsCount} · ${stats.ebookCategoriesCount}",
                        "Lesezeichen · Personen" to "${stats.bookmarksCount} · ${stats.peopleCount}",
                        "Anhänge" to if (stats.attachmentsTotalBytes > 0L) {
                            "${stats.attachmentsCount} (${AttachmentStorageManager.formatFileSize(stats.attachmentsTotalBytes)})"
                        } else {
                            "${stats.attachmentsCount}"
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                ) {
                    detailRows.forEachIndexed { idx, (label, value) ->
                        val rowBg = palette.zebraRowBackground(idx, insideCard = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupToolTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    badge: String?,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    SanctuaryCard(
        onClick = onClick,
        modifier = modifier.testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = palette.surfaceFloating,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(19.dp)
                        )
                    }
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
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = palette.text,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SetupMiniStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                color = palette.text,
                fontWeight = FontWeight.ExtraBold
            ),
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SetupDataAndSyncTab(
    folderSyncConfig: FolderSyncConfig,
    folderSyncState: FolderSyncState,
    stats: SetupLibraryStats,
    onOpenDeviceSync: () -> Unit,
    onPickSyncFolder: () -> Unit,
    onForceFolderSyncNow: () -> Unit,
    onExportJson: () -> Unit,
    onImportJsonOrHtml: (ImportMode) -> Unit,
    onImportMarkdownFiles: () -> Unit,
    onImportSqliteBible: (ImportMode) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var deepSeekKey by remember { mutableStateOf(com.example.ai.DeepSeekKeyStore.get(context)) }
    var deepSeekSaved by remember { mutableStateOf(false) }
    var importSource by remember { mutableStateOf(SetupImportSource.JSON_OR_HTML) }
    var importMode by remember { mutableStateOf(ImportMode.MERGE) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // KI-Bibellehrer: DeepSeek API-Key Card
        SanctuaryCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SetupSectionHeader(
                    icon = Icons.Outlined.FolderOpen,
                    title = "DeepSeek API-Key (Bibellehrer)",
                    badge = if (deepSeekKey.isNotBlank()) "Gespeichert" else "Optional"
                )
                androidx.compose.material3.OutlinedTextField(
                    value = deepSeekKey,
                    onValueChange = {
                        deepSeekKey = it
                        deepSeekSaved = false
                    },
                    placeholder = { Text("sk-...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("setup_deepseek_key_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (deepSeekSaved) {
                        Text(
                            text = "Gespeichert",
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.accent),
                            modifier = Modifier.padding(end = 10.dp)
                        )
                    }
                    androidx.compose.material3.TextButton(
                        onClick = {
                            com.example.ai.DeepSeekKeyStore.set(context, deepSeekKey)
                            deepSeekSaved = true
                        },
                        modifier = Modifier.testTag("setup_deepseek_key_save")
                    ) {
                        Text("Speichern")
                    }
                }
            }
        }

        // Local Offline Folder Sync Card
        SanctuaryCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SetupSectionHeader(
                    icon = Icons.Outlined.FolderOpen,
                    title = "Lokaler Ordner-Sync",
                    badge = null
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenDeviceSync)
                        .padding(vertical = 4.dp)
                        .testTag("setup_folder_sync_card"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(folderSyncStatusColor(folderSyncState.phase, palette))
                            )
                            Text(
                                text = if (folderSyncConfig.isConfigured) {
                                    folderSyncConfig.folderLabel.ifBlank { "Verbundener Ordner" }
                                } else {
                                    "Kein Ordner verbunden"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (folderSyncConfig.isConfigured) {
                                folderSyncState.statusLabel
                            } else {
                                "Lokalen Ordner als .md-Dateien synchron halten"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (folderSyncConfig.isConfigured && folderSyncState.lastSummary.isNotBlank()) {
                            Text(
                                text = folderSyncState.lastSummary,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (folderSyncState.phase == FolderSyncPhase.ERROR) palette.danger else palette.accent
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    if (folderSyncConfig.isConfigured) {
                        Button(
                            onClick = onForceFolderSyncNow,
                            enabled = folderSyncState.phase != FolderSyncPhase.SYNCING,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.surfaceFloating,
                                contentColor = palette.text
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("setup_folder_sync_now_button")
                        ) {
                            Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Abgleich", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = onPickSyncFolder,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.ctaBg,
                                contentColor = palette.ctaText
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("setup_folder_sync_pick_button")
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Ordner", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Button(
                    onClick = onOpenDeviceSync,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.surfaceFloating,
                        contentColor = palette.text
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("setup_open_sync_button")
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ordner-Sync & lokale Sicherung öffnen", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Compact Export & Import Card with flat single-line Dropdowns
        SanctuaryCard(modifier = Modifier.testTag("setup_backup_card")) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SetupSectionHeader(
                    icon = Icons.Outlined.Backup,
                    title = "Sicherung & Import",
                    badge = "${stats.entriesCount} Einträge · ${stats.prayersCount} Gebete · ${stats.bibleModulesCount} ${if (stats.bibleModulesCount == 1) "Bibel" else "Bibeln"}"
                )

                // Direct JSON Backup Export Action
                Button(
                    onClick = onExportJson,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.ctaBg,
                        contentColor = palette.ctaText
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("setup_export_action")
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("JSON-Backup exportieren", fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(2.dp))

                // Compact Import Controls: Source Dropdown + Mode Dropdown + Action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Quelle",
                        selected = importSource,
                        options = SetupImportSource.entries.map { src ->
                            SanctuaryDropdownOption(src, src.label, icon = src.icon)
                        },
                        onSelect = { importSource = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setup_import_source_dropdown")
                    )

                    if (importSource.supportsMode) {
                        SanctuaryDropdown(
                            label = "Modus",
                            selected = importMode,
                            options = listOf(
                                SanctuaryDropdownOption(ImportMode.MERGE, "Zusammenführen"),
                                SanctuaryDropdownOption(ImportMode.REPLACE, "Ersetzen")
                            ),
                            onSelect = { importMode = it },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("setup_import_mode_dropdown")
                        )
                    }
                }

                Button(
                    onClick = {
                        when (importSource) {
                            SetupImportSource.JSON_OR_HTML -> onImportJsonOrHtml(importMode)
                            SetupImportSource.SQLITE_BIBLE -> onImportSqliteBible(importMode)
                            SetupImportSource.MARKDOWN -> onImportMarkdownFiles()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.surfaceFloating,
                        contentColor = palette.text
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("setup_import_action")
                ) {
                    Icon(importSource.icon, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = when (importSource) {
                            SetupImportSource.JSON_OR_HTML -> "JSON / HTML auswählen"
                            SetupImportSource.SQLITE_BIBLE -> "SQLite Bibel auswählen"
                            SetupImportSource.MARKDOWN -> "Markdown-Dateien (.md) auswählen"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
