package com.example

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.AiTeacherFileFormat
import com.example.ai.CustomAiTeacher
import com.example.data.BibleRef
import com.example.data.BibleVerseLine
import com.example.data.DomainType
import com.example.data.EntryAttachment
import com.example.data.ImportMode
import com.example.data.JournalEntry
import com.example.data.PrayerStatus
import com.example.ui.NavDestination
import com.example.ui.SanctuaryUiState
import com.example.ui.SanctuaryViewModel
import com.example.ui.components.DeviceSyncBottomSheet
import com.example.ui.components.DomainSectionConfig
import com.example.ui.components.EntryFilterState
import com.example.ui.components.FilterModalSheet
import com.example.ui.components.ImportExportBottomSheet
import com.example.ui.components.PageScopeKey
import com.example.ui.components.PrimaryTab
import com.example.ui.components.LocalRightSidebarController
import com.example.ui.components.RightSidebarController
import com.example.ui.components.SanctuaryRightDrawerOverlay
import com.example.ui.components.SanctuaryRightSidebarContent
import com.example.ui.components.SanctuarySidebarContent
import com.example.ui.components.contextIconForDestination
import com.example.ui.components.contextLabelForDestination
import com.example.ui.components.SanctuaryTopBar
import com.example.ui.components.SmartVersePopoverDialog
import com.example.ui.components.StrongPopoverDialog
import com.example.ui.screens.AiBibleTeacherScreen
import com.example.ui.screens.BibleCommentariesScreen
import com.example.ui.screens.BibleDictionariesScreen
import com.example.ui.screens.BibleExplorerScreen
import com.example.ui.screens.BibleReaderScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.DomainSectionScreen
import com.example.ui.screens.EbookLibraryScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.screens.MediaLibraryScreen
import com.example.ui.screens.PeopleAndSymbolsScreen
import com.example.ui.screens.PrayersScreen
import com.example.ui.screens.PersonDetailScreen
import com.example.ui.screens.ReadingPlanScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.SetupLibraryStats
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.WidgetsHubScreen
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.SanctuaryTheme
import com.example.ui.theme.sanctuaryMeshBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val widgetIntentFlow = MutableStateFlow<Intent?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        widgetIntentFlow.value = intent
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.ai.DeepSeekKeyStore.init(this)
        com.example.sync.RssSyncScheduler.schedulePeriodic(this)
        widgetIntentFlow.value = intent
        enableEdgeToEdge()
        setContent {
            val vm: SanctuaryViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            val pendingWidgetIntent by widgetIntentFlow.collectAsStateWithLifecycle()

            LaunchedEffect(pendingWidgetIntent) {
                pendingWidgetIntent?.let { incoming ->
                    vm.handleWidgetIntent(incoming)
                    widgetIntentFlow.value = null
                }
            }

            LaunchedEffect(state.display.isDark) {
                runCatching {
                    if (state.display.isDark) {
                        enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        )
                    } else {
                        enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            ),
                            navigationBarStyle = SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        )
                    }
                }
            }

            // Keep screen on during Pulpit / Kanzel mode (uses distinct isActive flow -> 0 recompositions on timer tick)
            val isPulpitActive by vm.isPulpitActive.collectAsStateWithLifecycle()
            DisposableEffect(isPulpitActive) {
                if (isPulpitActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            // Observe foreground/background lifecycle for live SAF / Syncthing folder detection
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, vm) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> vm.setAppInForeground(true)
                        Lifecycle.Event.ON_PAUSE -> vm.setAppInForeground(false)
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    vm.setAppInForeground(true)
                }
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    vm.setAppInForeground(false)
                }
            }

            SanctuaryTheme(displaySettings = state.display) {
                SanctuaryAppRoot(vm = vm, state = state, activity = this@MainActivity)
            }
        }
    }
}

@Composable
private fun SanctuaryAppRoot(
    vm: SanctuaryViewModel,
    state: SanctuaryUiState,
    activity: Activity
) {
    val palette = LocalSanctuaryColors.current
    val clipboard = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val homeListState = rememberLazyListState()
    val ebookListState = rememberLazyListState()
    val sectionListState = rememberLazyListState()
    val bookmarksListState = rememberLazyListState()
    val mediaListState = rememberLazyListState()

    val activeListState = when (state.currentDestination) {
        NavDestination.Home -> homeListState
        NavDestination.EbookLibrary -> ebookListState
        NavDestination.Bookmarks -> bookmarksListState
        NavDestination.MediaLibrary -> mediaListState
        is NavDestination.Section -> sectionListState
        else -> null
    }
    val isPulpitActive by vm.isPulpitActive.collectAsStateWithLifecycle()
    val folderSyncState by vm.folderSyncStateFlow.collectAsStateWithLifecycle()
    val savedBiblePosition by vm.savedBiblePosition.collectAsStateWithLifecycle()
    val totalBookmarks = remember(state.readingStates) {
        state.readingStates.values.sumOf { it.bookmarks.size }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var desktopSidebarOpen by rememberSaveable { mutableStateOf(true) }
    var mobileRightSidebarOpen by rememberSaveable { mutableStateOf(false) }
    val rightSidebarController = remember { RightSidebarController() }

    // Schließt die Kontext-Sidebar beim Wechsel der Ansicht
    LaunchedEffect(state.currentDestination) {
        mobileRightSidebarOpen = false
    }

    val showScrollTop by remember(activeListState) {
        derivedStateOf { (activeListState?.firstVisibleItemIndex ?: 0) >= 3 }
    }

    // Back handler for nested navigation stack
    BackHandler(enabled = state.canNavigateBack) {
        vm.navigateBack()
    }

    // Isolated Snackbar collector so posting/dismissing toasts never recomposes the root screen
    SanctuarySnackbarEffect(vm = vm, snackbarHostState = snackbarHostState)

    // Pending states for SAF Import/Export launchers
    var pendingImportMode by remember { mutableStateOf(ImportMode.MERGE) }
    var pendingMarkdownForceEbook by remember { mutableStateOf(false) }
    var pendingPngEntry by remember { mutableStateOf<JournalEntry?>(null) }
    var pendingMarkdownEntry by remember { mutableStateOf<JournalEntry?>(null) }
    var pendingAttachTarget by remember { mutableStateOf<Triple<String, DomainType, String>?>(null) }
    var pendingExportAttachment by remember { mutableStateOf<EntryAttachment?>(null) }
    var pendingExportAiTeacher by remember { mutableStateOf<CustomAiTeacher?>(null) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) vm.exportJsonBackup(uri)
    }

    val exportPngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val entry = pendingPngEntry
        if (uri != null && entry != null) {
            vm.exportEntryPng(uri, entry)
        }
        pendingPngEntry = null
    }

    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val entry = pendingMarkdownEntry
        if (uri != null && entry != null) {
            vm.exportEntryMarkdown(uri, entry)
        }
        pendingMarkdownEntry = null
    }

    val importJsonOrHtmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importJsonOrHtml(uri, pendingImportMode)
    }

    val importMarkdownLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) vm.importMarkdownFiles(uris, forceEbook = pendingMarkdownForceEbook)
        pendingMarkdownForceEbook = false
    }

    val importSqliteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importSqliteBible(uri, pendingImportMode)
    }

    val importCommentaryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importCommentaryModule(uri)
    }

    val importDictionaryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importDictionaryModule(uri)
    }

    val importCustomFontLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importCustomFont(uri)
    }

    // Eigene Leseplan-JSON (gleiches Schema wie horner_leseplan.json) importieren
    var readingPlanNonce by remember { mutableStateOf(0) }
    val importReadingPlanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                activity.contentResolver.openInputStream(uri)?.use { input ->
                    java.io.File(activity.filesDir, "horner_leseplan.json").outputStream().use { out ->
                        input.copyTo(out)
                    }
                } ?: error("no stream")
            }.isSuccess
            if (ok) {
                readingPlanNonce += 1
                vm.postMessage("Leseplan importiert")
            } else {
                vm.postMessage("Leseplan-Import fehlgeschlagen")
            }
        }
    }

    val importAiTeacherLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importCustomAiTeacherFromUri(uri)
    }

    val exportAiTeacherMdLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val teacher = pendingExportAiTeacher
        if (uri != null && teacher != null) {
            vm.exportCustomAiTeacherToUri(teacher, uri)
        }
        pendingExportAiTeacher = null
    }

    val exportAiTeacherJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val teacher = pendingExportAiTeacher
        if (uri != null && teacher != null) {
            vm.exportCustomAiTeacherToUri(teacher, uri)
        }
        pendingExportAiTeacher = null
    }

    val pickFolderSyncLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) vm.setFolderSyncTarget(uri)
    }

    val pickVisualMediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        val target = pendingAttachTarget
        if (uris.isNotEmpty() && target != null) {
            vm.attachUrisToEntry(target.first, target.second, target.third, uris)
        }
        pendingAttachTarget = null
    }

    val pickDocumentsAttachLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val target = pendingAttachTarget
        if (uris.isNotEmpty() && target != null) {
            vm.attachUrisToEntry(target.first, target.second, target.third, uris)
        }
        pendingAttachTarget = null
    }

    val exportAttachmentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val att = pendingExportAttachment
        if (uri != null && att != null) {
            vm.exportAttachmentToUri(uri, att)
        }
        pendingExportAttachment = null
    }

    val triggerPickImagesVideos: (String, DomainType, String) -> Unit = { eid, dom, dt ->
        pendingAttachTarget = Triple(eid, dom, dt)
        pickVisualMediaLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }
    val triggerPickAudio: (String, DomainType, String) -> Unit = { eid, dom, dt ->
        pendingAttachTarget = Triple(eid, dom, dt)
        pickDocumentsAttachLauncher.launch(arrayOf("audio/*"))
    }
    val triggerPickPdf: (String, DomainType, String) -> Unit = { eid, dom, dt ->
        pendingAttachTarget = Triple(eid, dom, dt)
        pickDocumentsAttachLauncher.launch(arrayOf("application/pdf"))
    }
    val triggerPickAnyFiles: (String, DomainType, String) -> Unit = { eid, dom, dt ->
        pendingAttachTarget = Triple(eid, dom, dt)
        pickDocumentsAttachLauncher.launch(arrayOf("*/*"))
    }
    val triggerExportAttachment: (EntryAttachment) -> Unit = { att ->
        pendingExportAttachment = att
        exportAttachmentLauncher.launch(att.fileName)
    }

    val todayTag = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    val triggerPickSyncFolder: () -> Unit = {
        pickFolderSyncLauncher.launch(null)
    }

    val triggerExportJson: () -> Unit = {
        exportJsonLauncher.launch("Sanctuary_Backup_$todayTag.json")
    }
    val triggerImportJsonOrHtml: (ImportMode) -> Unit = { mode ->
        pendingImportMode = mode
        importJsonOrHtmlLauncher.launch(arrayOf("application/json", "text/html", "text/plain", "*/*"))
    }
    val triggerImportMarkdown: () -> Unit = {
        pendingMarkdownForceEbook = false
        importMarkdownLauncher.launch(arrayOf("text/markdown", "text/plain", "text/*", "*/*"))
    }
    val triggerImportMarkdownEbooks: () -> Unit = {
        pendingMarkdownForceEbook = true
        importMarkdownLauncher.launch(arrayOf("text/markdown", "text/plain", "text/*", "*/*"))
    }
    val triggerImportSqlite: (ImportMode) -> Unit = { mode ->
        pendingImportMode = mode
        importSqliteLauncher.launch(arrayOf("application/octet-stream", "application/vnd.sqlite3", "*/*"))
    }
    val triggerImportCommentary: () -> Unit = {
        importCommentaryLauncher.launch(arrayOf("application/octet-stream", "application/vnd.sqlite3", "*/*"))
    }
    val triggerImportDictionary: () -> Unit = {
        importDictionaryLauncher.launch(arrayOf("application/octet-stream", "application/vnd.sqlite3", "*/*"))
    }
    val triggerUploadCustomFont: () -> Unit = {
        importCustomFontLauncher.launch(
            arrayOf(
                "font/ttf",
                "font/otf",
                "application/x-font-ttf",
                "application/x-font-opentype",
                "application/font-sfnt",
                "application/octet-stream",
                "*/*"
            )
        )
    }
    val triggerExportPng: (JournalEntry) -> Unit = { entry ->
        pendingPngEntry = entry
        val safeName = entry.title.ifBlank { "Sanctuary_Eintrag" }
            .replace(Regex("""[^A-Za-z0-9ÄÖÜäöüß_-]+"""), "_")
            .take(40)
        exportPngLauncher.launch("${safeName}_$todayTag.png")
    }
    val triggerExportMarkdown: (JournalEntry) -> Unit = { entry ->
        pendingMarkdownEntry = entry
        val safeName = entry.title.ifBlank { "Sanctuary_Eintrag" }
            .replace(Regex("""[^A-Za-z0-9ÄÖÜäöüß_-]+"""), "_")
            .take(40)
        exportMarkdownLauncher.launch("${safeName}_$todayTag.md")
    }

    val hideChrome = isPulpitActive || state.isZenMode || state.currentDestination is NavDestination.Editor

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .sanctuaryMeshBackground(palette, state.display.glassEnabled)
    ) {
        val isExpanded = maxWidth >= 840.dp

        // Kontextfunktionen der Leseansicht leben in der rechten Kontext-Sidebar (Wisch vom rechten Rand).
        LaunchedEffect(rightSidebarController.openRequestToken) {
            if (rightSidebarController.openRequestToken > 0) {
                mobileRightSidebarOpen = true
            }
        }

        BackHandler(enabled = !isExpanded && drawerState.isOpen) {
            coroutineScope.launch { drawerState.close() }
        }

        val triggerNewEntry: () -> Unit = {
            if (!isExpanded && drawerState.isOpen) {
                coroutineScope.launch { drawerState.close() }
            }
            val currentDest = state.currentDestination
            val defaultDom = when (currentDest) {
                NavDestination.EbookLibrary -> DomainType.EBOOK
                is NavDestination.Section -> {
                    if (currentDest.domain == DomainType.GESICHT) {
                        val activeSub = state.filterFor(
                            PageScopeKey.forDomain(DomainType.GESICHT),
                            DomainType.GESICHT
                        ).domain
                        if (activeSub == DomainType.EINDRUCK) DomainType.EINDRUCK else DomainType.GESICHT
                    } else {
                        currentDest.domain
                    }
                }
                else -> DomainType.BIBELNOTIZ
            }
            val activeJournalColId = if (currentDest is NavDestination.Section && currentDest.domain == DomainType.JOURNAL) {
                state.filterFor(PageScopeKey.forDomain(DomainType.JOURNAL), DomainType.JOURNAL)
                    .collectionId
                    ?.takeIf { it != EntryFilterState.UNASSIGNED_COLLECTION_ID }
            } else null
            vm.navigateTo(
                NavDestination.Editor(
                    initialDomain = defaultDom,
                    initialCollectionId = activeJournalColId
                )
            )
        }

        val toggleSidebar: () -> Unit = {
            if (isExpanded) {
                desktopSidebarOpen = !desktopSidebarOpen
            } else {
                coroutineScope.launch {
                    if (drawerState.isOpen) drawerState.close() else drawerState.open()
                }
            }
        }

        val navigateFromSidebar: (NavDestination) -> Unit = { target ->
            if (!isExpanded) {
                coroutineScope.launch { drawerState.close() }
            }
            when (target) {
                NavDestination.Home -> vm.selectPrimaryTab(PrimaryTab.HOME)
                NavDestination.EbookLibrary -> vm.selectPrimaryTab(PrimaryTab.EBOOKS)
                NavDestination.AiTeacher -> vm.selectPrimaryTab(PrimaryTab.AI_TEACHER)
                is NavDestination.BibleReader -> vm.openBibleReader()
                is NavDestination.Section -> when (target.domain) {
                    DomainType.TRAUM -> vm.selectPrimaryTab(PrimaryTab.DREAMS)
                    DomainType.PREDIGT -> vm.selectPrimaryTab(PrimaryTab.SERMONS)
                    DomainType.GESICHT, DomainType.EINDRUCK -> vm.selectPrimaryTab(PrimaryTab.VISIONS)
                    DomainType.JOURNAL -> vm.selectPrimaryTab(PrimaryTab.JOURNAL)
                    else -> vm.navigateTo(target)
                }
                else -> vm.navigateTo(target)
            }
        }

        // Sidebar-Breite: 274dp, bei hohem App-Zoom auf schmalen Screens aber nie breiter als der Bildschirm
        val sidebarPanelWidth = minOf(274.dp, maxWidth * 0.88f)

        val sidebarContent: @Composable () -> Unit = {
            SanctuarySidebarContent(
                currentDestination = state.currentDestination,
                entries = state.entries,
                peopleCount = state.people.size,
                bookmarksCount = totalBookmarks,
                attachmentsCount = state.attachments.size,
                activePrayersCount = remember(state.prayers) {
                    state.prayers.count { it.status == com.example.data.PrayerStatus.IN_PRAYER }
                },
                commentaryModulesCount = state.commentaryModules.size,
                dictionaryModulesCount = state.dictionaryModules.size,
                activeBibleShortName = if (state.hasBible) state.activeBibleDisplayLabel else "",
                themeMode = state.display.themeMode,
                folderSyncConfig = state.folderSyncConfig,
                folderSyncState = folderSyncState,
                onCollapse = {
                    if (isExpanded) {
                        desktopSidebarOpen = false
                    } else {
                        coroutineScope.launch { drawerState.close() }
                    }
                },
                onSelectDestination = navigateFromSidebar,
                onOpenEntry = { entry ->
                    if (!isExpanded) {
                        coroutineScope.launch { drawerState.close() }
                    }
                    vm.navigateTo(NavDestination.Reader(entry.id))
                },
                onNewEntry = triggerNewEntry,
                onOpenSync = {
                    if (!isExpanded) coroutineScope.launch { drawerState.close() }
                    vm.setShowSyncModal(true)
                },
                onOpenImportExport = {
                    if (!isExpanded) coroutineScope.launch { drawerState.close() }
                    vm.setShowImportExportSheet(true)
                },
                onToggleTheme = { vm.toggleTheme() },
                panelWidth = if (isExpanded) 274.dp else sidebarPanelWidth,
                contextSections = emptyList()
            )
        }

        val appScaffold: @Composable () -> Unit = {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                            .padding(bottom = 12.dp)
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            shape = RoundedCornerShape(11.dp),
                            containerColor = palette.pillDark,
                            contentColor = palette.pillDarkText,
                            actionColor = palette.accent
                        )
                    }
                },
                topBar = {
                    if (!isPulpitActive && !state.isZenMode) {
                        SanctuaryTopBar()
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                ) {
                    if (state.isLoading) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = palette.accent)
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (isExpanded) {
                                AnimatedVisibility(
                                    visible = desktopSidebarOpen && !hideChrome,
                                    enter = expandHorizontally(
                                        expandFrom = Alignment.Start,
                                        animationSpec = com.example.ui.theme.ExpressiveMotion.defaultSpatial()
                                    ) + fadeIn(com.example.ui.theme.ExpressiveMotion.fastEffects()),
                                    exit = shrinkHorizontally(
                                        shrinkTowards = Alignment.Start,
                                        animationSpec = com.example.ui.theme.ExpressiveMotion.defaultSpatial()
                                    ) + fadeOut(com.example.ui.theme.ExpressiveMotion.fastEffects())
                                ) {
                                    Row(modifier = Modifier.fillMaxHeight()) {
                                        sidebarContent()
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .width(1.dp)
                                                .background(palette.border)
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                            CompositionLocalProvider(LocalRightSidebarController provides rightSidebarController) {
                            AnimatedContent(
                                targetState = state.currentDestination,
                                transitionSpec = {
                                    (fadeIn(com.example.ui.theme.ExpressiveMotion.fastEffects()) +
                                        scaleIn(
                                            initialScale = 0.986f,
                                            animationSpec = com.example.ui.theme.ExpressiveMotion.fastSpatial()
                                        )) togetherWith
                                        fadeOut(com.example.ui.theme.ExpressiveMotion.fastEffects())
                                },
                                label = "destinationTransition",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (state.isZenMode) Modifier else Modifier.widthIn(max = 920.dp))
                                    .fillMaxHeight()
                            ) { dest ->
                                Column(modifier = Modifier.fillMaxSize()) {
                                    when (dest) {
                                    NavDestination.Home -> {
                                        val homeScope = PageScopeKey.HOME
                                        val homeQuery = state.searchQueryFor(homeScope)
                                        val homeFilter = state.filterFor(homeScope, domain = null)
                                        val homeView = state.display.viewModeFor(
                                            homeScope,
                                            DomainSectionConfig.defaultViewFor(homeScope, null)
                                        )
                                        val homeFtsIds by produceState(initialValue = emptySet<String>(), homeQuery) {
                                            val q = homeQuery.trim()
                                            if (q.length < 2) {
                                                value = emptySet()
                                            } else {
                                                delay(120)
                                                value = vm.searchEntriesFullText(q)
                                            }
                                        }
                                        val filtered = remember(
                                            state.entries, homeQuery, homeFilter, state.people, homeFtsIds
                                        ) {
                                            vm.filterEntries(
                                                state.entries,
                                                homeQuery,
                                                homeFilter,
                                                ftsMatchedIds = homeFtsIds
                                            )
                                        }
                                        HomeFeedScreen(
                                            allEntries = state.entries,
                                            filteredEntries = filtered,
                                            collectionsById = state.collectionsById,
                                            people = state.people,
                                            readingStates = state.readingStates,
                                            libraryView = homeView,
                                            query = homeQuery,
                                            filterState = homeFilter,
                                            listState = homeListState,
                                            onQueryChange = { vm.setSearchQuery(homeScope, it) },
                                            onFilterChange = { vm.setFilterState(homeScope, it) },
                                            onResetFilters = { vm.resetFilterState(homeScope, domain = null) },
                                            onLibraryViewChange = { v -> vm.setPageViewMode(homeScope, v) },
                                            onOpenFilters = { vm.openFilterSheet(homeScope) },
                                            onOpenDomainSection = { d ->
                                                val targetDest = if (d == DomainType.EBOOK) NavDestination.EbookLibrary else NavDestination.Section(d)
                                                vm.navigateTo(targetDest)
                                            },
                                            onJumpToReadingTarget = { entryId, chIdx, prog, quote ->
                                                vm.navigateTo(
                                                    NavDestination.Reader(
                                                        entryId = entryId,
                                                        targetChapterIndex = chIdx,
                                                        targetProgress = prog,
                                                        targetQuote = quote,
                                                        jumpNonce = System.nanoTime()
                                                    )
                                                )
                                            },
                                            onOpenEntry = { e, ctx -> vm.navigateTo(NavDestination.Reader(e.id, ctx)) },
                                            onTogglePin = { vm.togglePin(it) },
                                            attachmentsCount = state.attachments.size,
                                            attachmentsTotalBytes = remember(state.attachments) {
                                                state.attachments.sumOf { it.sizeBytes }
                                            },
                                            onOpenMediaLibrary = { vm.navigateTo(NavDestination.MediaLibrary) }
                                        )
                                    }

                                    NavDestination.EbookLibrary -> {
                                        val ebookScope = PageScopeKey.EBOOKS
                                        val ebookView = state.display.viewModeFor(
                                            ebookScope,
                                            DomainSectionConfig.defaultViewFor(ebookScope, DomainType.EBOOK)
                                        )
                                        EbookLibraryScreen(
                                            allEntries = state.entries,
                                            collections = state.collections,
                                            collectionsById = state.collectionsById,
                                            readingStates = state.readingStates,
                                            libraryView = ebookView,
                                            listState = ebookListState,
                                            onLibraryViewChange = { v -> vm.setPageViewMode(ebookScope, v) },
                                            onUpdateDisplay = { vm.updateDisplay(it) },
                                            onImportMarkdownEbooks = triggerImportMarkdownEbooks,
                                            onCreateNewEbook = { folderId ->
                                                vm.navigateTo(
                                                    NavDestination.Editor(
                                                        initialDomain = DomainType.EBOOK,
                                                        initialCollectionId = folderId
                                                    )
                                                )
                                            },
                                            onOpenEntry = { e, ctx -> vm.navigateTo(NavDestination.Reader(e.id, ctx)) },
                                            onTogglePin = { vm.togglePin(it) },
                                            onSaveFolder = { vm.saveCollection(it) },
                                            onDeleteFolder = { vm.deleteCollection(it) },
                                            onOrganizeEbook = { entry, colId, author ->
                                                vm.updateEbookOrganization(entry, colId, author)
                                            }
                                        )
                                    }

                                    NavDestination.AiTeacher -> {
                                        val aiState by vm.aiUiState.collectAsStateWithLifecycle()
                                        AiBibleTeacherScreen(
                                            isApiKeyConfigured = aiState.isApiKeyConfigured,
                                            settings = aiState.settings,
                                            sessions = aiState.sessions,
                                            activeSession = aiState.activeSession,
                                            messages = aiState.messages,
                                            isStreaming = aiState.isStreaming,
                                            streamingContent = aiState.streamingContent,
                                            streamingReasoning = aiState.streamingReasoning,
                                            errorMessage = aiState.errorMessage,
                                            allEntries = state.entries,
                                            collections = state.collections,
                                            people = state.people,
                                            bottomDockPaddingDp = 8,
                                            onSendMessage = { vm.sendAiMessage(it) },
                                            onStopStreaming = { vm.stopAiStreaming() },
                                            onRegenerateLast = { vm.regenerateLastAiResponse() },
                                            onSelectPreset = { vm.selectAiPreset(it) },
                                            onSaveSettings = { vm.saveAiTeacherSettings(it) },
                                            onSaveCustomTeacher = { vm.saveCustomAiTeacher(it, selectAfter = true) },
                                            onDeleteCustomTeacher = { vm.deleteCustomAiTeacher(it) },
                                            onExportCustomTeacher = { teacher ->
                                                pendingExportAiTeacher = teacher
                                                val fileName = teacher.resolvedFileName()
                                                if (teacher.fileFormat == AiTeacherFileFormat.JSON) {
                                                    exportAiTeacherJsonLauncher.launch(fileName)
                                                } else {
                                                    exportAiTeacherMdLauncher.launch(fileName)
                                                }
                                            },
                                            onImportCustomTeacher = {
                                                importAiTeacherLauncher.launch(
                                                    arrayOf("text/markdown", "text/plain", "application/json", "*/*")
                                                )
                                            },
                                            onNewChat = { vm.startNewAiChat() },
                                            onSelectSession = { vm.selectAiSession(it) },
                                            onTogglePinSession = { vm.togglePinAiSession(it) },
                                            onRenameSession = { id, t -> vm.renameAiSession(id, t) },
                                            onDeleteSession = { vm.deleteAiSession(it) },
                                            onCopyText = { txt ->
                                                clipboard.setText(AnnotatedString(txt))
                                                vm.postMessage("Antwort in Zwischenablage kopiert")
                                            },
                                            onCreateEntryFromAi = { payload, title, domain, colId, includeQ, openAfter ->
                                                vm.createEntryFromAi(payload, title, domain, colId, includeQ, openAfter)
                                            },
                                            onAppendToEntryFromAi = { payload, target, secTitle, includeQ, openAfter ->
                                                vm.appendToEntryFromAi(payload, target, secTitle, includeQ, openAfter)
                                            },
                                            onOpenSavedEntry = { entryId ->
                                                vm.navigateTo(NavDestination.Reader(entryId))
                                            },
                                            onVerseClick = { ref -> vm.showVersePopover(ref) },
                                            onPersonClick = { p -> vm.navigateTo(NavDestination.PersonDetail(p.id)) },
                                            onCreateCollection = { vm.saveCollection(it) }
                                        )
                                    }

                                    is NavDestination.Section -> {
                                        val domainScope = PageScopeKey.forDomain(dest.domain)
                                        val secQuery = state.searchQueryFor(domainScope)
                                        val secFilter = state.filterFor(domainScope, domain = dest.domain)
                                        val secView = state.display.viewModeFor(
                                            domainScope,
                                            DomainSectionConfig.defaultViewFor(domainScope, dest.domain)
                                        )
                                        val allInDomain = remember(state.entries, dest.domain) {
                                            if (dest.domain == DomainType.GESICHT) {
                                                state.entries.filter {
                                                    it.domain == DomainType.GESICHT || it.domain == DomainType.EINDRUCK
                                                }
                                            } else {
                                                state.entries.filter { it.domain == dest.domain }
                                            }
                                        }
                                        val secFtsIds by produceState(initialValue = emptySet<String>(), secQuery) {
                                            val q = secQuery.trim()
                                            if (q.length < 2) {
                                                value = emptySet()
                                            } else {
                                                delay(120)
                                                value = vm.searchEntriesFullText(q)
                                            }
                                        }
                                        val filtered = remember(
                                            allInDomain, secQuery, secFilter, state.people, dest.domain, secFtsIds
                                        ) {
                                            vm.filterEntries(
                                                allInDomain,
                                                secQuery,
                                                secFilter,
                                                fixedDomain = dest.domain,
                                                ftsMatchedIds = secFtsIds
                                            )
                                        }
                                        DomainSectionScreen(
                                            domain = dest.domain,
                                            allEntriesInDomain = allInDomain,
                                            filteredEntries = filtered,
                                            collections = state.collections,
                                            collectionsById = state.collectionsById,
                                            people = state.people,
                                            readingStates = state.readingStates,
                                            libraryView = secView,
                                            query = secQuery,
                                            filterState = secFilter,
                                            listState = sectionListState,
                                            onQueryChange = { vm.setSearchQuery(domainScope, it) },
                                            onFilterChange = { vm.setFilterState(domainScope, it) },
                                            onResetFilters = { vm.resetFilterState(domainScope, domain = dest.domain) },
                                            onLibraryViewChange = { v -> vm.setPageViewMode(domainScope, v) },
                                            onOpenFilters = { vm.openFilterSheet(domainScope) },
                                            onOpenEntry = { e, ctx -> vm.navigateTo(NavDestination.Reader(e.id, ctx)) },
                                            onTogglePin = { vm.togglePin(it) },
                                            onCreateCollection = { vm.saveCollection(it) },
                                            onDeleteCollection = { vm.deleteCollection(it) }
                                        )
                                    }

                                    is NavDestination.BibleReader -> {
                                        val aiState by vm.aiUiState.collectAsStateWithLifecycle()
                                        BibleReaderScreen(
                                            initialBookName = dest.bookName,
                                            initialChapter = dest.chapter,
                                            initialHighlightVerse = dest.highlightVerse,
                                            initialOpenVerseDetail = dest.openVerseDetail,
                                            initialVerseDetailTab = dest.verseDetailTab,
                                            initialFocusedCommentaryModuleFile = dest.focusedCommentaryModuleFile,
                                            savedPosition = savedBiblePosition,
                                            onSavePosition = { vm.saveBibleReaderPosition(it) },
                                            bibleModules = state.bibleModules,
                                            activeModule = state.activeBibleModule,
                                            commentaryModules = state.commentaryModules,
                                            dictionaryModules = state.dictionaryModules,
                                            entries = state.entries,
                                            hasFolderSync = state.folderSyncConfig.enabled,
                                            loadChapterInModule = { modFile, book, chapter ->
                                                vm.loadBibleChapterInModule(modFile, book, chapter)
                                            },
                                            compareVerseAcrossModules = { ref, excludeFile ->
                                                vm.compareBibleRef(ref, excludeFile)
                                            },
                                            loadCommentariesForVerse = { book, ch, v, mod ->
                                                vm.loadCommentariesForVerse(book, ch, v, mod)
                                            },
                                            lookupStrongEntries = { code ->
                                                vm.findTopicAcrossDictionaries(code, preferStrongs = true)
                                            },
                                            getAvailableBookNumbers = { modFile ->
                                                vm.getAvailableBibleBookNumbers(modFile)
                                            },
                                            getAvailableChapters = { book, modFile ->
                                                vm.getAvailableBibleChapters(book, modFile)
                                            },
                                            loadFullEntry = { id -> vm.loadFullEntry(id) },
                                            onSelectModule = { vm.selectBibleModule(it) },
                                            onDeleteModule = { vm.deleteBibleModule(it) },
                                            onImportSqliteBible = { triggerImportSqlite(ImportMode.MERGE) },
                                            onImportCommentary = triggerImportCommentary,
                                            onImportDictionary = triggerImportDictionary,
                                            onSyncBibleFolder = { vm.refreshBibleLibrary() },
                                            onUpdateDisplaySettings = { vm.updateDisplay(it) },
                                            onUploadCustomFont = triggerUploadCustomFont,
                                            onDeleteCustomFont = { vm.deleteCustomFont(it) },
                                            onBack = { vm.navigateBack() },
                                            onBeforeLeaveToChild = { book, ch, selVerse, openDetail, tab, focusMod ->
                                                vm.updateTopBibleReaderSnapshot(
                                                    bookName = book,
                                                    chapter = ch,
                                                    selectedVerse = selVerse,
                                                    openVerseDetail = openDetail,
                                                    verseDetailTab = tab,
                                                    focusedCommentaryModuleFile = focusMod
                                                )
                                            },
                                            onOpenEntryAtRef = { entry, book, chapter, verse ->
                                                vm.openEntryAtBibleRef(
                                                    entry = entry,
                                                    contextIds = listOf(entry.id),
                                                    bookName = book,
                                                    chapter = chapter,
                                                    verse = verse
                                                )
                                            },
                                            onEditEntry = { entry ->
                                                vm.navigateTo(
                                                    NavDestination.Editor(
                                                        entryId = entry.id,
                                                        initialDomain = entry.domain
                                                    )
                                                )
                                            },
                                            onTogglePin = { vm.togglePin(it) },
                                            onCreateNoteForRef = { ref ->
                                                vm.navigateTo(
                                                    NavDestination.Editor(
                                                        initialDomain = DomainType.BIBELNOTIZ,
                                                        initialRef = ref
                                                    )
                                                )
                                            },
                                            onCopyText = { txt ->
                                                clipboard.setText(AnnotatedString(txt))
                                                vm.postMessage("Bibelstelle kopiert")
                                            },
                                            onOpenBibleExplorer = { vm.navigateTo(NavDestination.BibleExplorer) },
                                            onOpenCommentaries = { book, ch, v, mod ->
                                                vm.openCommentaryFor(book, ch, v, mod)
                                            },
                                            onOpenDictionaries = { topic, preferStrongs, modFile ->
                                                if (topic.isNullOrBlank()) {
                                                    vm.navigateTo(
                                                        NavDestination.BibleDictionaries(
                                                            initialModuleFile = modFile,
                                                            preferStrongs = preferStrongs
                                                        )
                                                    )
                                                } else {
                                                    vm.openDictionaryTopic(
                                                        topic = topic,
                                                        preferStrongs = preferStrongs,
                                                        moduleFile = modFile
                                                    )
                                                }
                                            },
                                            onBibleRefClick = { ref -> vm.showVersePopover(ref) },
                                            aiSettings = aiState.settings,
                                            isAiApiKeyConfigured = aiState.isApiKeyConfigured,
                                            onStrongClick = { code, modFile ->
                                                vm.showStrongPopover(
                                                    code = code,
                                                    preferredModuleFile = modFile,
                                                    preferStrongs = true
                                                )
                                            },
                                            onInsertIntoSermon = { ref, verseText, modBadge ->
                                                vm.navigateTo(
                                                    NavDestination.Editor(
                                                        initialDomain = DomainType.PREDIGT,
                                                        initialRef = ref,
                                                        initialTitle = "Predigt zu ${ref.label}",
                                                        initialContent = "> **${ref.label} ($modBadge):**\n> $verseText\n\n"
                                                    )
                                                )
                                            },
                                            onStreamVerseAi = { sys, usr, model, think, temp, onDelta ->
                                                vm.streamVerseAiResponse(sys, usr, model, think, temp, onDelta)
                                            },
                                            onSaveAiBibleNote = { ref, q, ans, preset ->
                                                vm.saveVerseAiAsBibleNote(ref, q, ans, preset)
                                            }
                                        )
                                    }

                                    NavDestination.Prayers -> {
                                        PrayersScreen(
                                            prayers = state.prayers,
                                            onBack = { vm.navigateBack() },
                                            onSavePrayer = { vm.savePrayer(it) },
                                            onUpdateStatus = { item, st -> vm.updatePrayerStatus(item, st) },
                                            onUpdateOutcome = { item, oc -> vm.updatePrayerOutcome(item, oc) },
                                            onTogglePin = { vm.togglePrayerPinned(it) },
                                            onDeletePrayer = { vm.deletePrayer(it) },
                                            onBibleRefClick = { ref -> vm.showVersePopover(ref) }
                                        )
                                    }

                                    // Kommentare & Wörterbücher wurden vollständig entfernt
                                    is NavDestination.BibleCommentaries, is NavDestination.BibleDictionaries -> {
                                        LaunchedEffect(Unit) { vm.navigateBack() }
                                    }

                                    is NavDestination.GlobalSearch -> {
                                        GlobalSearchScreen(
                                            initialQuery = dest.initialQuery,
                                            entries = state.entries,
                                            people = state.people,
                                            activeBibleModule = state.activeBibleModule,
                                            searchEntriesAdvanced = { q, target -> vm.searchEntriesAdvanced(q, target) },
                                            searchInBible = { q, modFile -> vm.searchBible(q, modFile) },
                                            onBack = { vm.navigateBack() },
                                            onOpenEntry = { entry ->
                                                vm.navigateTo(NavDestination.Reader(entry.id))
                                            },
                                            onOpenBibleVerse = { book, ch, v ->
                                                vm.openBibleReader(
                                                    bookName = book,
                                                    chapter = ch,
                                                    highlightVerse = v,
                                                    openVerseDetail = false
                                                )
                                            },
                                            onOpenPerson = { person ->
                                                vm.navigateTo(NavDestination.PersonDetail(person.id))
                                            }
                                        )
                                    }

                                    NavDestination.ReadingPlan -> {
                                        key(readingPlanNonce) {
                                            ReadingPlanScreen(
                                                onBack = { vm.navigateBack() },
                                                onOpenChapter = { book, chapter ->
                                                    vm.openBibleReader(bookName = book, chapter = chapter)
                                                },
                                                onImportPlan = {
                                                    importReadingPlanLauncher.launch(
                                                        arrayOf("application/json", "text/plain", "*/*")
                                                    )
                                                }
                                            )
                                        }
                                    }

                                    NavDestination.RssFeeds -> {
                                        com.example.ui.screens.RssReaderScreen(
                                            onBack = { vm.navigateBack() },
                                            onSaveAsEntry = { title, markdown, sourceUrl ->
                                                val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                                                val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US).format(java.util.Date())
                                                val bodyWithSource = if (sourceUrl.isNotBlank()) {
                                                    "$markdown\n\n---\nQuelle: $sourceUrl"
                                                } else markdown
                                                vm.saveEntry(
                                                    entry = com.example.data.JournalEntry(
                                                        id = "rss_${System.currentTimeMillis()}",
                                                        domain = com.example.data.DomainType.JOURNAL,
                                                        date = today,
                                                        title = title,
                                                        content = bodyWithSource,
                                                        created = nowIso,
                                                        updated = nowIso
                                                    ),
                                                    openAfterSave = false
                                                )
                                            }
                                        )
                                    }

                                    NavDestination.BibleExplorer -> {
                                        val explorerState by vm.bibleExplorerState.collectAsStateWithLifecycle()
                                        val verseCount by produceState(
                                            initialValue = 0,
                                            state.biblePassagesCount,
                                            state.activeBibleModule?.fileName
                                        ) {
                                            value = if (state.hasBible) {
                                                vm.countTotalBibleVerses()
                                            } else 0
                                        }
                                        BibleExplorerScreen(
                                            explorerState = explorerState,
                                            activeBibleLabel = state.activeBibleDisplayLabel,
                                            activeBibleVerseCount = verseCount,
                                            onBack = if (state.canNavigateBack) ({ vm.navigateBack() }) else null,
                                            onRollVerse = { p, excludeRef -> vm.rollRandomBibleVerse(p, excludeRef) },
                                            onFindVerse = { b, c, v -> vm.findBibleExplorerVerse(b, c, v) },
                                            onLoadChapterVerses = { b, c ->
                                                vm.loadBibleChapterVerses(bookName = b, chapter = c)
                                            },
                                            onUpdatePrefs = { vm.updateBibleExplorerPrefs(it) },
                                            onToggleSaved = { vm.toggleBibleExplorerSaved(it) },
                                            onRemoveSaved = { vm.removeBibleExplorerSaved(it) },
                                            onClearSaved = { vm.clearBibleExplorerSaved() },
                                            onRecordSeen = { vm.recordBibleExplorerSeen(it) },
                                            onCopyText = { txt ->
                                                clipboard.setText(AnnotatedString(txt))
                                                vm.postMessage("In Zwischenablage kopiert")
                                            },
                                            onCreateNoteForVerse = { b, c, v ->
                                                vm.navigateTo(
                                                    NavDestination.Editor(
                                                        initialDomain = DomainType.BIBELNOTIZ,
                                                        initialRef = BibleRef(book = b, chapter = c, verseStart = v)
                                                    )
                                                )
                                            },
                                            onShowMessage = { vm.postMessage(it) }
                                        )
                                    }

                                    NavDestination.PeopleAndSymbols -> {
                                        PeopleAndSymbolsScreen(
                                            people = state.people,
                                            entries = state.entries,
                                            onBack = if (state.canNavigateBack) ({ vm.navigateBack() }) else null,
                                            onOpenPerson = { vm.navigateTo(NavDestination.PersonDetail(it)) },
                                            onSavePerson = { vm.savePerson(it) },
                                            onDeletePerson = { vm.deletePerson(it) }
                                        )
                                    }

                                    NavDestination.Bookmarks -> {
                                        BookmarksScreen(
                                            allEntries = state.entries,
                                            readingStates = state.readingStates,
                                            listState = bookmarksListState,
                                            onBack = if (state.canNavigateBack) ({ vm.navigateBack() }) else null,
                                            onJumpToReadingTarget = { entryId, chIdx, prog, quote ->
                                                vm.navigateTo(
                                                    NavDestination.Reader(
                                                        entryId = entryId,
                                                        targetChapterIndex = chIdx,
                                                        targetProgress = prog,
                                                        targetQuote = quote,
                                                        jumpNonce = System.nanoTime()
                                                    )
                                                )
                                            },
                                            onAddBookmark = { entryId, chIdx, prog, chTitle, snippet, label, note, cat, pinned ->
                                                vm.addBookmark(entryId, chIdx, prog, chTitle, snippet, label, note, cat, pinned)
                                            },
                                            onUpdateBookmark = { entryId, bm ->
                                                vm.updateBookmark(entryId, bm)
                                            },
                                            onToggleBookmarkPinned = { entryId, bmId ->
                                                vm.toggleBookmarkPinned(entryId, bmId)
                                            },
                                            onRemoveBookmark = { entryId, bm ->
                                                vm.removeBookmark(entryId, bm)
                                            },
                                            onUpdateHighlight = { entryId, hl ->
                                                vm.updateHighlight(entryId, hl)
                                            },
                                            onRemoveHighlight = { entryId, hl ->
                                                vm.removeHighlight(entryId, hl)
                                            },
                                            onResetReadingProgress = { entryId ->
                                                vm.resetReadingProgress(entryId)
                                            },
                                            onCopyText = { text, toastMsg ->
                                                clipboard.setText(AnnotatedString(text))
                                                vm.postMessage(toastMsg)
                                            },
                                            onCreateNewEntry = {
                                                vm.navigateTo(NavDestination.Editor(initialDomain = DomainType.BIBELNOTIZ))
                                            }
                                        )
                                    }

                                    is NavDestination.PersonDetail -> {
                                        val person = state.people.firstOrNull { it.id == dest.personId }
                                        if (person != null) {
                                            PersonDetailScreen(
                                                person = person,
                                                allPeople = state.people,
                                                entries = state.entries,
                                                collectionsById = state.collectionsById,
                                                onBack = { vm.navigateBack() },
                                                onOpenEntry = { e, ctx -> vm.navigateTo(NavDestination.Reader(e.id, ctx)) },
                                                onTogglePin = { vm.togglePin(it) }
                                            )
                                        } else {
                                            LaunchedEffect(Unit) { vm.navigateBack() }
                                        }
                                    }

                                    is NavDestination.Reader -> {
                                        val listEntry = state.entries.firstOrNull { it.id == dest.entryId }
                                        if (listEntry != null) {
                                            val fullEntry by produceState<JournalEntry?>(
                                                initialValue = listEntry.takeIf { !it.isContentDeferred },
                                                listEntry.id,
                                                listEntry.updated,
                                                listEntry.isContentDeferred
                                            ) {
                                                value = if (!listEntry.isContentDeferred) {
                                                    listEntry
                                                } else {
                                                    vm.loadFullEntry(listEntry.id) ?: listEntry
                                                }
                                            }
                                            val entry = fullEntry
                                            if (entry == null) {
                                                Box(
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(color = palette.accent)
                                                }
                                            } else {
                                                val pulpitTimer by vm.pulpitTimerState.collectAsStateWithLifecycle()
                                                ReaderScreen(
                                                    entry = entry,
                                                    allEntries = state.entries,
                                                    collectionsById = state.collectionsById,
                                                    people = state.people,
                                                    readingState = state.readingStates[entry.id],
                                                    contextIds = dest.contextIds,
                                                    targetChapterIndex = dest.targetChapterIndex,
                                                    targetProgress = dest.targetProgress,
                                                    targetQuote = dest.targetQuote,
                                                    jumpNonce = dest.jumpNonce,
                                                    pulpitTimer = pulpitTimer,
                                                    isZenMode = state.isZenMode,
                                                    onToggleZenMode = { vm.toggleZenMode() },
                                                    onUpdateDisplaySettings = { vm.updateDisplay(it) },
                                                    onSaveReadingProgress = { pct, chIdx, chTitle ->
                                                        vm.saveReadingProgress(entry.id, pct, chIdx, chTitle)
                                                    },
                                                    onAddBookmark = { chIdx, pct, chTitle, snippet ->
                                                        vm.addBookmark(entry.id, chIdx, pct, chTitle, snippet)
                                                    },
                                                    onRemoveBookmark = { bm -> vm.removeBookmark(entry.id, bm) },
                                                    onUpdateBookmark = { bm -> vm.updateBookmark(entry.id, bm) },
                                                    onToggleBookmarkPinned = { bm -> vm.toggleBookmarkPinned(entry.id, bm.id) },
                                                    onAddHighlight = { chIdx, txt, colorHex, note, tags ->
                                                        vm.addHighlight(entry.id, chIdx, txt, colorHex, note, tags)
                                                    },
                                                    onUpdateHighlight = { hl ->
                                                        vm.updateHighlight(entry.id, hl)
                                                    },
                                                    onRemoveHighlight = { hl -> vm.removeHighlight(entry.id, hl) },
                                                    onPostMessage = { vm.postMessage(it) },
                                                    onResetReadingProgress = { vm.resetReadingProgress(entry.id) },
                                                    onBack = { vm.navigateBack() },
                                                    onOpenOtherEntry = { otherId ->
                                                        vm.replaceTop(NavDestination.Reader(otherId, dest.contextIds))
                                                    },
                                                    onTogglePin = { vm.togglePin(entry) },
                                                    onEdit = {
                                                        vm.navigateTo(
                                                            NavDestination.Editor(
                                                                entryId = entry.id,
                                                                initialDomain = entry.domain
                                                            )
                                                        )
                                                    },
                                                    onDelete = { vm.deleteEntry(entry) },
                                                    onCopyMarkdown = {
                                                        val text = "# ${entry.title}\n\n${entry.content}"
                                                        clipboard.setText(AnnotatedString(text))
                                                        vm.postMessage("Inhalt in Zwischenablage kopiert")
                                                    },
                                                    onExportMarkdown = { triggerExportMarkdown(entry) },
                                                    onExportPdf = {
                                                        val colName = entry.collectionId?.let { state.collectionsById[it]?.name }
                                                        vm.importExportManager.printEntryAsPdf(
                                                            activity,
                                                            entry,
                                                            colName,
                                                            state.display,
                                                            state.people
                                                        )
                                                    },
                                                    onExportPng = { triggerExportPng(entry) },
                                                    onTogglePulpitMode = { vm.togglePulpitMode() },
                                                    onTogglePulpitTimer = { vm.togglePulpitTimerRunning() },
                                                    onResetPulpitTimer = { vm.resetPulpitTimer() },
                                                    onVerseClick = { ref -> vm.showVersePopover(ref) },
                                                    onPersonClick = { p -> vm.navigateTo(NavDestination.PersonDetail(p.id)) },
                                                    onToggleChecklist = { idx -> vm.toggleChecklistInEntry(entry, idx) },
                                                    onUploadCustomFont = triggerUploadCustomFont,
                                                    onDeleteCustomFont = { vm.deleteCustomFont(it) },
                                                    attachments = remember(state.attachments, entry.id) {
                                                        state.attachments.filter { it.entryId == entry.id }
                                                    },
                                                    onPickImagesVideos = { triggerPickImagesVideos(entry.id, entry.domain, entry.date) },
                                                    onPickAudio = { triggerPickAudio(entry.id, entry.domain, entry.date) },
                                                    onPickPdf = { triggerPickPdf(entry.id, entry.domain, entry.date) },
                                                    onPickAnyFiles = { triggerPickAnyFiles(entry.id, entry.domain, entry.date) },
                                                    onExportAttachment = triggerExportAttachment,
                                                    onRenameAttachment = { att, name -> vm.renameAttachment(att, name) },
                                                    onDeleteAttachment = { att -> vm.deleteAttachment(att) },
                                                    bottomDockInsetDp = 0.dp
                                                )
                                            }
                                        } else {
                                            LaunchedEffect(Unit) { vm.navigateBack() }
                                        }
                                    }

                                    is NavDestination.Editor -> {
                                        val listExisting = dest.entryId?.let { id ->
                                            state.entries.firstOrNull { it.id == id }
                                        }
                                        val loadedExisting by produceState<Pair<Boolean, JournalEntry?>>(
                                            initialValue = (listExisting == null || !listExisting.isContentDeferred) to listExisting,
                                            dest.entryId,
                                            listExisting?.updated,
                                            listExisting?.isContentDeferred
                                        ) {
                                            value = if (listExisting == null || !listExisting.isContentDeferred) {
                                                true to listExisting
                                            } else {
                                                true to (vm.loadFullEntry(listExisting.id) ?: listExisting)
                                            }
                                        }
                                        if (!loadedExisting.first) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator(color = palette.accent)
                                            }
                                        } else {
                                            EditorScreen(
                                                existingEntry = loadedExisting.second,
                                                initialDomain = dest.initialDomain,
                                                initialRef = dest.initialRef,
                                                initialCollectionId = dest.initialCollectionId,
                                                initialTitle = dest.initialTitle,
                                                initialContent = dest.initialContent,
                                                collections = state.collections,
                                                people = state.people,
                                                attachments = state.attachments,
                                                translation = state.activeBibleDisplayLabel,
                                                lookupBible = { vm.lookupBible(it) },
                                                onBack = { vm.navigateBack() },
                                                onSave = { saved -> vm.saveEntry(saved, openAfterSave = true) },
                                                onCreateCollection = { vm.saveCollection(it) },
                                                onPickImagesVideos = triggerPickImagesVideos,
                                                onPickAudio = triggerPickAudio,
                                                    onAttachLocalAudio = { eid, dom, date, file -> vm.attachUrisToEntry(eid, dom, date, listOf(android.net.Uri.fromFile(file))) },
                                                onPickPdf = triggerPickPdf,
                                                onPickAnyFiles = triggerPickAnyFiles,
                                                onExportAttachment = triggerExportAttachment,
                                                onRenameAttachment = { att, name -> vm.renameAttachment(att, name) },
                                                onDeleteAttachment = { att -> vm.deleteAttachment(att) },
                                                onDiscardUnsavedAttachments = { eid -> vm.discardUnsavedDraftAttachments(eid) }
                                            )
                                        }
                                    }

                                    NavDestination.MediaLibrary -> {
                                        MediaLibraryScreen(
                                            attachments = state.attachments,
                                            entries = state.entries,
                                            listState = mediaListState,
                                            onBack = { vm.navigateBack() },
                                            onOpenEntry = { entryId ->
                                                vm.navigateTo(NavDestination.Reader(entryId))
                                            },
                                            onExportAttachment = triggerExportAttachment,
                                            onRenameAttachment = { att, name -> vm.renameAttachment(att, name) },
                                            onDeleteAttachment = { att -> vm.deleteAttachment(att) }
                                        )
                                    }

                                    NavDestination.WidgetsHub -> {
                                        WidgetsHubScreen(
                                            display = state.display,
                                            bibleModules = state.bibleModules,
                                            onBack = { vm.navigateBack() },
                                            onShowMessage = { msg -> vm.postMessage(msg) }
                                        )
                                    }

                                    NavDestination.Setup -> {
                                        val explorerState by vm.bibleExplorerState.collectAsStateWithLifecycle()
                                        val folderSyncState by vm.folderSyncStateFlow.collectAsStateWithLifecycle()
                                        val setupStats = remember(
                                            state.entries,
                                            state.collections,
                                            state.people,
                                            state.readingStates,
                                            state.attachments,
                                            state.prayers,
                                            state.bibleModules,
                                            state.commentaryModules,
                                            state.dictionaryModules,
                                            explorerState.saved.size
                                        ) {
                                            val ebooks = state.entries.filter { it.domain == DomainType.EBOOK }
                                            val ebookAuthors = ebooks
                                                .map { it.subtitle.trim() }
                                                .filter { it.isNotEmpty() }
                                                .map { it.lowercase() }
                                                .toSet()
                                            val ebookCollectionIds = state.collections
                                                .filter { it.isEbookFolder }
                                                .map { it.id }
                                                .toSet()
                                            val ebookTagCategories = ebooks
                                                .filter { it.collectionId.isNullOrBlank() }
                                                .flatMap { it.tags }
                                                .map { it.trim().lowercase() }
                                                .filter { it.isNotEmpty() }
                                                .toSet()
                                            SetupLibraryStats(
                                                entriesCount = state.entries.size,
                                                bibleNotesCount = state.entries.count { it.domain == DomainType.BIBELNOTIZ },
                                                ebooksCount = ebooks.size,
                                                ebookAuthorsCount = ebookAuthors.size,
                                                ebookCategoriesCount = ebookCollectionIds.size + ebookTagCategories.size,
                                                sermonsCount = state.entries.count { it.domain == DomainType.PREDIGT },
                                                dreamsCount = state.entries.count { it.domain == DomainType.TRAUM },
                                                visionsCount = state.entries.count {
                                                    it.domain == DomainType.GESICHT || it.domain == DomainType.EINDRUCK
                                                },
                                                journalCount = state.entries.count { it.domain == DomainType.JOURNAL },
                                                collectionsCount = state.collections.size,
                                                peopleCount = state.people.size,
                                                bookmarksCount = state.readingStates.values.sumOf { it.bookmarks.size },
                                                attachmentsCount = state.attachments.size,
                                                attachmentsTotalBytes = state.attachments.sumOf { it.sizeBytes },
                                                prayersCount = state.prayers.size,
                                                activePrayersCount = state.prayers.count { it.status == PrayerStatus.IN_PRAYER },
                                                answeredPrayersCount = state.prayers.count {
                                                    it.status == PrayerStatus.ANSWERED || it.status == PrayerStatus.GOD_REPLIED
                                                },
                                                bibleModulesCount = state.bibleModules.size,
                                                commentaryModulesCount = state.commentaryModules.size,
                                                dictionaryModulesCount = state.dictionaryModules.size,
                                                strongsDictionariesCount = state.dictionaryModules.count { it.isStrongsDictionary },
                                                bibleExplorerSavedCount = explorerState.saved.size
                                            )
                                        }
                                        SetupScreen(
                                            display = state.display,
                                            folderSyncConfig = state.folderSyncConfig,
                                            folderSyncState = folderSyncState,
                                            stats = setupStats,
                                            onBack = { vm.navigateBack() },
                                            onOpenBibleReader = { vm.openBibleReader() },
                                            onOpenCommentaries = { vm.navigateTo(NavDestination.BibleCommentaries()) },
                                            onOpenDictionaries = { vm.navigateTo(NavDestination.BibleDictionaries()) },
                                            onOpenPrayers = { vm.navigateTo(NavDestination.Prayers) },
                                            onOpenEbooks = { vm.navigateTo(NavDestination.EbookLibrary) },
                                            onOpenBibleExplorer = { vm.navigateTo(NavDestination.BibleExplorer) },
                                            onOpenPeople = { vm.navigateTo(NavDestination.PeopleAndSymbols) },
                                            onOpenBookmarks = { vm.navigateTo(NavDestination.Bookmarks) },
                                            onOpenMediaLibrary = { vm.navigateTo(NavDestination.MediaLibrary) },
                                            onOpenWidgetsHub = { vm.navigateTo(NavDestination.WidgetsHub) },
                                            onOpenDeviceSync = { vm.setShowSyncModal(true) },
                                            onPickSyncFolder = triggerPickSyncFolder,
                                            onForceFolderSyncNow = { vm.forceFolderSyncNow() },
                                            onUpdateDisplay = { vm.updateDisplay(it) },
                                            onResetDisplay = { vm.resetDisplayDefaults() },
                                            onUploadCustomFont = triggerUploadCustomFont,
                                            onDeleteCustomFont = { vm.deleteCustomFont(it) },
                                            onExportJson = triggerExportJson,
                                            onImportJsonOrHtml = triggerImportJsonOrHtml,
                                            onImportMarkdownFiles = triggerImportMarkdown,
                                            onImportSqliteBible = triggerImportSqlite
                                        )
                                    }
                                    }
                                }
                            }
                            }

                        }
                    }
                }

                // Scroll-to-Top Floating Button (Material 3 Expressive Squircle)
                AnimatedVisibility(
                    visible = showScrollTop && !hideChrome,
                    enter = fadeIn(com.example.ui.theme.ExpressiveMotion.fastEffects()) +
                        scaleIn(initialScale = 0.8f, animationSpec = com.example.ui.theme.ExpressiveMotion.fastSpatial()),
                    exit = fadeOut(com.example.ui.theme.ExpressiveMotion.fastEffects()) +
                        scaleOut(targetScale = 0.8f, animationSpec = com.example.ui.theme.ExpressiveMotion.fastSpatial()),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                        .padding(end = 14.dp, bottom = 80.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            coroutineScope.launch { activeListState?.animateScrollToItem(0) }
                        },
                        shape = RoundedCornerShape(12.dp),
                        containerColor = palette.pillDark,
                        contentColor = palette.pillDarkText,
                        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("scroll_to_top_fab")
                    ) {
                        Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Nach oben scrollen")
                    }
                }

                // Einzige primäre Erstell-Aktion: runder 54-dp-FAB unten rechts (Terrakotta)
                AnimatedVisibility(
                    visible = !hideChrome,
                    enter = fadeIn(com.example.ui.theme.ExpressiveMotion.fastEffects()) +
                        scaleIn(initialScale = 0.86f, animationSpec = com.example.ui.theme.ExpressiveMotion.fastSpatial()),
                    exit = fadeOut(com.example.ui.theme.ExpressiveMotion.fastEffects()) +
                        scaleOut(targetScale = 0.86f, animationSpec = com.example.ui.theme.ExpressiveMotion.fastSpatial()),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                        .padding(end = 14.dp, bottom = 18.dp)
                ) {
                    androidx.compose.material3.FloatingActionButton(
                        onClick = triggerNewEntry,
                        shape = androidx.compose.foundation.shape.CircleShape,
                        containerColor = palette.ctaBg,
                        contentColor = palette.ctaText,
                        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("new_entry_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Neuer Eintrag",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
        }

        if (isExpanded) {
            // Breit: beide Sidebars als persistente, einklappbare Spalten
            appScaffold()
        } else {
            // Schmal: linke Sidebar als Standard-Drawer, rechte Sidebar als gespiegeltes Overlay
            // appScaffold wird GENAU EINMAL komponiert
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = !hideChrome,
                scrimColor = Color.Black.copy(alpha = if (palette.isDark) 0.54f else 0.28f),
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(sidebarPanelWidth),
                        drawerContainerColor = palette.surface,
                        drawerTonalElevation = 0.dp,
                        drawerShape = RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp),
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        sidebarContent()
                    }
                }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    appScaffold()

                    // Wisch vom rechten Rand öffnet die Kontext-Sidebar
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(22.dp)
                            .pointerInput(mobileRightSidebarOpen, hideChrome) {
                                if (hideChrome || mobileRightSidebarOpen) return@pointerInput
                                detectHorizontalDragGestures { change, dragAmount ->
                                    if (dragAmount < -6f) {
                                        change.consume()
                                        mobileRightSidebarOpen = true
                                    }
                                }
                            }
                            .testTag("right_edge_swipe_area")
                    )

                    SanctuaryRightDrawerOverlay(
                        visible = mobileRightSidebarOpen && !hideChrome && rightSidebarController.hasSpec,
                        controller = rightSidebarController,
                        onDismiss = { mobileRightSidebarOpen = false },
                        panelWidth = sidebarPanelWidth
                    )
                }
            }
        }
    }

    // Smart Bible Verse Popover (direct SQLite3 lookup from Bibel/)
    state.activeVersePopover?.let { ref ->
        val verses by produceState(
            initialValue = emptyList<BibleVerseLine>(),
            ref,
            state.biblePassagesCount,
            state.activeBibleModule?.fileName
        ) {
            value = vm.lookupBible(ref)
        }
        val defaultPopoverSizeSp = (16f * state.display.scale).coerceIn(14f, 24f)
        val popoverFontSizeSp = state.versePopoverFontSizeSp ?: defaultPopoverSizeSp
        SmartVersePopoverDialog(
            ref = ref,
            verses = verses,
            translation = state.activeBibleDisplayLabel,
            onDismiss = { vm.showVersePopover(null) },
            onCopy = { txt ->
                clipboard.setText(AnnotatedString(txt))
                vm.postMessage("Bibelstelle kopiert")
            },
            onOpenInBibleReader = { targetRef ->
                vm.openBibleReader(
                    bookName = targetRef.book,
                    chapter = targetRef.chapter ?: 1,
                    highlightVerse = targetRef.verseStart
                )
            },
            onNavigateRef = { vm.showVersePopover(it) },
            loadChapterVerses = { book, chapter -> vm.loadBibleChapterVerses(book, chapter) },
            fontSizeSp = popoverFontSizeSp,
            onFontSizeChange = { vm.setVersePopoverFontSize(it) },
            bibleModules = state.bibleModules,
            activeBibleFileName = state.activeBibleModule?.fileName,
            onSelectBibleModule = { vm.selectBibleModule(it) }
        )
    }

    // Strong's & Dictionary Popover (opened first before navigating to BibleDictionariesScreen)
    state.activeStrongPopover?.let { target ->
        StrongPopoverDialog(
            target = target,
            lookupAcrossDictionaries = { topic, preferStrongs ->
                vm.findTopicAcrossDictionaries(topic, preferStrongs)
            },
            onDismiss = { vm.dismissStrongPopover() },
            onCopy = { txt ->
                clipboard.setText(AnnotatedString(txt))
                vm.postMessage("Wörterbuch-Eintrag kopiert")
            },
            onOpenInDictionary = { topic, preferStrongs, modFile ->
                vm.openDictionaryTopic(
                    topic = topic,
                    preferStrongs = preferStrongs,
                    moduleFile = modFile
                )
            },
            onBibleRefClick = { ref -> vm.showVersePopover(ref) },
            onStrongNavigate = { code ->
                vm.showStrongPopover(code = code, preferredModuleFile = null, preferStrongs = true)
            },
            onDictionaryTopicNavigate = { topic ->
                vm.showStrongPopover(code = topic, preferredModuleFile = null, preferStrongs = false)
            }
        )
    }

    // Scoped Filter Bottom Sheet
    val filterScopeKey = state.activeFilterScopeKey
    if (filterScopeKey != null) {
        val fixedDomain = (state.currentDestination as? NavDestination.Section)?.domain
        val currentFilter = state.filterFor(filterScopeKey, fixedDomain)
        val scopedEntries = remember(state.entries, fixedDomain, currentFilter.collectionId) {
            if (fixedDomain == DomainType.JOURNAL && currentFilter.collectionId != null) {
                val cid = currentFilter.collectionId
                state.entries.filter { e ->
                    e.domain == DomainType.JOURNAL && if (cid == EntryFilterState.UNASSIGNED_COLLECTION_ID) {
                        e.collectionId.isNullOrBlank()
                    } else {
                        e.collectionId == cid
                    }
                }
            } else if (fixedDomain == DomainType.GESICHT) {
                state.entries.filter {
                    it.domain == DomainType.GESICHT || it.domain == DomainType.EINDRUCK
                }
            } else if (fixedDomain != null) {
                state.entries.filter { it.domain == fixedDomain }
            } else {
                state.entries
            }
        }
        FilterModalSheet(
            state = currentFilter,
            scopedEntries = scopedEntries,
            collections = state.collections,
            people = state.people,
            fixedDomain = fixedDomain,
            onApply = { vm.setFilterState(filterScopeKey, it) },
            onDismiss = { vm.closeFilterSheet() }
        )
    }

    // Import & Export Bottom Sheet
    if (state.showImportExportSheet) {
        ImportExportBottomSheet(
            entriesCount = state.entries.size,
            collectionsCount = state.collections.size,
            peopleCount = state.people.size,
            biblePassagesCount = state.biblePassagesCount,
            activeTranslation = state.activeBibleDisplayLabel,
            onExportJson = triggerExportJson,
            onImportJsonOrHtml = triggerImportJsonOrHtml,
            onImportMarkdownFiles = triggerImportMarkdown,
            onImportSqliteBible = triggerImportSqlite,
            onDismiss = { vm.setShowImportExportSheet(false) }
        )
    }

    // Local Folder Sync & JSON Backup Modal Sheet
    if (state.showSyncModal) {
        val folderSyncState by vm.folderSyncStateFlow.collectAsStateWithLifecycle()
        DeviceSyncBottomSheet(
            folderConfig = state.folderSyncConfig,
            folderState = folderSyncState,
            onPickSyncFolder = triggerPickSyncFolder,
            onToggleFolderSyncEnabled = { vm.setFolderSyncEnabled(it) },
            onToggleFolderSyncBidirectional = { vm.setFolderSyncBidirectional(it) },
            onForceFolderSyncNow = { vm.forceFolderSyncNow() },
            onDisconnectFolderSync = { vm.disconnectFolderSync() },
            onExportJsonBackup = triggerExportJson,
            onImportJsonBackup = { triggerImportJsonOrHtml(ImportMode.MERGE) },
            onDismiss = { vm.setShowSyncModal(false) }
        )
    }
}

@Composable
private fun SanctuarySnackbarEffect(
    vm: SanctuaryViewModel,
    snackbarHostState: SnackbarHostState
) {
    val snackbar by vm.snackbarEvent.collectAsStateWithLifecycle()
    LaunchedEffect(snackbar?.id) {
        val ev = snackbar ?: return@LaunchedEffect
        val res = snackbarHostState.showSnackbar(
            message = ev.message,
            actionLabel = ev.actionLabel,
            duration = if (ev.onUndo != null) SnackbarDuration.Long else SnackbarDuration.Short
        )
        if (res == SnackbarResult.ActionPerformed) {
            ev.onUndo?.invoke()
        }
        vm.dismissSnackbar()
    }
}
