package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.DomainType
import com.example.data.JournalEntry
import com.example.data.RssArticleEntity
import com.example.data.RssFeedEntity
import com.example.data.RssSyncManager
import com.example.data.SanctuaryDatabase
import com.example.ui.components.LocalRightSidebarController
import com.example.ui.components.RightSidebarItem
import com.example.ui.components.RightSidebarSpec
import com.example.ui.components.SanctuaryDashedDivider
import com.example.ui.components.SanctuaryMarkdownContent
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.formatGermanDate
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private enum class RssFilterStatus(val label: String) {
    ALL("Alle"),
    UNREAD("Ungelesen"),
    OFFLINE("Offline")
}

@Composable
fun RssReaderScreen(
    onBack: () -> Unit,
    onSaveAsEntry: (title: String, markdown: String, sourceUrl: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rssDao = remember(context) { SanctuaryDatabase.getInstance(context).rssDao() }
    val syncManager = remember(rssDao) { RssSyncManager(rssDao) }

    val feeds by rssDao.observeFeeds().collectAsState(initial = emptyList())
    val articles by rssDao.observeArticles().collectAsState(initial = emptyList())
    val feedsById = remember(feeds) { feeds.associateBy { it.id } }

    var selectedStatus by remember { mutableStateOf(RssFilterStatus.ALL) }
    var selectedFeedId by remember { mutableStateOf<String?>(null) }
    var openArticleId by remember { mutableStateOf<String?>(null) }
    var showManageDialog by remember { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val filteredArticles = remember(articles, selectedStatus, selectedFeedId) {
        articles.filter { a ->
            val matchFeed = selectedFeedId == null || a.feedId == selectedFeedId
            val matchStatus = when (selectedStatus) {
                RssFilterStatus.ALL -> true
                RssFilterStatus.UNREAD -> !a.isRead
                RssFilterStatus.OFFLINE -> a.isSavedOffline
            }
            matchFeed && matchStatus
        }
    }

    val openArticle = remember(articles, openArticleId) {
        openArticleId?.let { id -> articles.firstOrNull { it.id == id } }
    }

    fun triggerSync() {
        if (isSyncing) return
        scope.launch {
            isSyncing = true
            statusNotice = null
            val res = runCatching { syncManager.syncAllEnabled() }.getOrNull()
            isSyncing = false
            statusNotice = when {
                res == null -> "Aktualisierung fehlgeschlagen"
                res.newArticles > 0 -> "${res.newArticles} neue Artikel"
                else -> "Aktuell"
            }
        }
    }

    // Rechte Kontext-Sidebar (RightSidebarSpec)
    val rightSidebarController = LocalRightSidebarController.current
    val unreadTotal = remember(articles) { articles.count { !it.isRead } }
    val offlineTotal = remember(articles) { articles.count { it.isSavedOffline } }
    val rssSidebarSpec = RightSidebarSpec(
        title = "RSS Feeds",
        subtitle = "$unreadTotal ungelesen",
        sections = buildList {
            add(
                "STATUS" to RssFilterStatus.entries.map { st ->
                    val count = when (st) {
                        RssFilterStatus.ALL -> articles.size
                        RssFilterStatus.UNREAD -> unreadTotal
                        RssFilterStatus.OFFLINE -> offlineTotal
                    }
                    RightSidebarItem(
                        id = "rss_st_${st.name.lowercase()}",
                        label = st.label,
                        icon = Icons.Outlined.RssFeed,
                        badgeText = if (count > 0) count.toString() else null,
                        dotColor = if (selectedStatus == st) palette.accent else null,
                        onClick = { selectedStatus = st; openArticleId = null }
                    )
                }
            )
            if (feeds.isNotEmpty()) {
                add(
                    "FEEDS" to buildList {
                        add(
                            RightSidebarItem(
                                id = "rss_feed_all",
                                label = "Alle Feeds",
                                icon = Icons.Outlined.RssFeed,
                                badgeText = if (unreadTotal > 0) unreadTotal.toString() else null,
                                dotColor = if (selectedFeedId == null) palette.accent else null,
                                onClick = { selectedFeedId = null; openArticleId = null }
                            )
                        )
                        feeds.forEach { f ->
                            val cnt = articles.count { it.feedId == f.id && !it.isRead }
                            add(
                                RightSidebarItem(
                                    id = "rss_feed_${f.id}",
                                    label = f.title,
                                    icon = Icons.Outlined.RssFeed,
                                    badgeText = if (cnt > 0) cnt.toString() else null,
                                    dotColor = if (selectedFeedId == f.id) palette.accent else null,
                                    onClick = { selectedFeedId = f.id; openArticleId = null }
                                )
                            )
                        }
                    }
                )
            }
            add(
                "VERWALTUNG" to listOf(
                    RightSidebarItem(
                        id = "rss_manage",
                        label = "Feeds verwalten",
                        icon = Icons.Outlined.Tune,
                        onClick = { showManageDialog = true }
                    ),
                    RightSidebarItem(
                        id = "rss_sync",
                        label = "Alle aktualisieren",
                        icon = Icons.Outlined.Sync,
                        onClick = { triggerSync() }
                    ),
                    RightSidebarItem(
                        id = "rss_mark_all_read",
                        label = "Alle als gelesen",
                        icon = Icons.Outlined.DoneAll,
                        onClick = {
                            scope.launch(Dispatchers.IO) { rssDao.markAllRead(selectedFeedId) }
                        }
                    )
                )
            )
        }
    )
    LaunchedEffect(rightSidebarController, rssSidebarSpec) {
        rightSidebarController?.publish(rssSidebarSpec)
    }
    DisposableEffect(rightSidebarController) {
        onDispose {
            if (rightSidebarController?.spec?.title == "RSS Feeds") {
                rightSidebarController.publish(null)
            }
        }
    }

    if (openArticle != null) {
        RssArticleDetailView(
            article = openArticle,
            feedTitle = feedsById[openArticle.feedId]?.title ?: "RSS",
            onBack = { openArticleId = null },
            onToggleRead = {
                scope.launch(Dispatchers.IO) { rssDao.setArticleRead(openArticle.id, !openArticle.isRead) }
            },
            onSaveAsEntry = {
                onSaveAsEntry(openArticle.title, openArticle.markdownContent, openArticle.url)
                statusNotice = "In Sanctuary gespeichert"
            },
            onDelete = {
                scope.launch(Dispatchers.IO) { rssDao.deleteArticleById(openArticle.id) }
                openArticleId = null
            },
            modifier = modifier
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(palette.bg)
                .testTag("rss_reader_screen")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 8.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Zurück", tint = palette.text)
                }
                Column(modifier = Modifier.weight(1f)) {
                    SanctuaryPageHeader(
                        title = "RSS Feeds",
                        subtitle = statusNotice ?: "${filteredArticles.size} Artikel · $unreadTotal ungelesen"
                    )
                }
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp).padding(end = 4.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent
                    )
                } else {
                    IconButton(onClick = { triggerSync() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Outlined.Sync, contentDescription = "Aktualisieren", tint = palette.accent, modifier = Modifier.size(19.dp))
                    }
                }
                IconButton(onClick = { showManageDialog = true }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Outlined.Add, contentDescription = "Feed hinzufügen", tint = palette.text, modifier = Modifier.size(20.dp))
                }
            }

            SanctuaryDashedDivider(color = palette.border)

            if (filteredArticles.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (feeds.isEmpty()) "Keine Feeds." else "Keine Artikel.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 0.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    itemsIndexed(filteredArticles, key = { _, a -> a.id }) { idx, article ->
                        val feedName = feedsById[article.feedId]?.title.orEmpty()
                        val dateStr = remember(article.publishedAt) {
                            if (article.publishedAt <= 0L) "" else {
                                SimpleDateFormat("dd.MM.yyyy", Locale.GERMAN).format(Date(article.publishedAt))
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.zebraRowBackground(idx))
                                .clickable {
                                    openArticleId = article.id
                                    if (!article.isRead) {
                                        scope.launch(Dispatchers.IO) { rssDao.setArticleRead(article.id, true) }
                                    }
                                }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (!article.isRead) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(palette.accent)
                                            )
                                        }
                                        if (feedName.isNotBlank()) {
                                            Text(
                                                text = feedName,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = palette.accent,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 10.5.sp
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (dateStr.isNotBlank()) {
                                            Text(
                                                text = dateStr,
                                                style = MaterialTheme.typography.labelSmall.copy(color = palette.muted, fontSize = 10.sp),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = article.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = LoraFontFamily,
                                        fontWeight = if (article.isRead) FontWeight.Normal else FontWeight.SemiBold,
                                        color = if (article.isRead) palette.muted else palette.text
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (article.summary.isNotBlank()) {
                                    Text(
                                        text = article.summary,
                                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted, fontSize = 12.sp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            SanctuaryDashedDivider(color = palette.border)
                        }
                    }
                }
            }
        }
    }

    if (showManageDialog) {
        RssFeedManagementSheet(
            feeds = feeds,
            onAddFeed = { url, customTitle, category ->
                scope.launch {
                    val safeUrl = url.trim()
                    if (safeUrl.isNotBlank()) {
                        val title = customTitle.trim().ifBlank {
                            syncManager.discoverFeedTitle(safeUrl)
                        }
                        val feed = RssFeedEntity(
                            id = UUID.randomUUID().toString(),
                            title = title,
                            url = safeUrl,
                            category = category.trim(),
                            lastFetchedAt = 0L,
                            isEnabled = true
                        )
                        withContext(Dispatchers.IO) { rssDao.upsertFeed(feed) }
                        isSyncing = true
                        runCatching { syncManager.syncFeed(feed) }
                        isSyncing = false
                    }
                }
            },
            onToggleFeed = { feed, enabled ->
                scope.launch(Dispatchers.IO) { rssDao.upsertFeed(feed.copy(isEnabled = enabled)) }
            },
            onDeleteFeed = { feed ->
                scope.launch(Dispatchers.IO) {
                    rssDao.deleteArticlesByFeedId(feed.id)
                    rssDao.deleteFeedById(feed.id)
                }
            },
            onSyncNow = { triggerSync() },
            onDismiss = { showManageDialog = false }
        )
    }
}

@Composable
private fun RssArticleDetailView(
    article: RssArticleEntity,
    feedTitle: String,
    onBack: () -> Unit,
    onToggleRead: () -> Unit,
    onSaveAsEntry: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Zurück", tint = palette.text)
            }
            Text(
                text = feedTitle,
                style = MaterialTheme.typography.labelMedium.copy(color = palette.accent, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onToggleRead, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Outlined.CheckCircle,
                    contentDescription = "Gelesen umschalten",
                    tint = if (article.isRead) palette.accent else palette.muted,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onSaveAsEntry, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Outlined.BookmarkAdd,
                    contentDescription = "Als Notiz in Sanctuary übernehmen",
                    tint = palette.accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "Löschen",
                    tint = palette.danger,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        SanctuaryDashedDivider(color = palette.border)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = article.title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = LoraFontFamily,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold
                )
            )
            if (article.author.isNotBlank()) {
                Text(
                    text = article.author,
                    style = MaterialTheme.typography.labelMedium.copy(color = palette.muted)
                )
            }
            SanctuaryDashedDivider(color = palette.border)
            SanctuaryMarkdownContent(
                markdown = article.markdownContent.ifBlank { article.summary },
                scopeBook = null,
                people = emptyList(),
                domain = DomainType.JOURNAL
            )
            Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
fun RssFeedManagementSheet(
    feeds: List<RssFeedEntity>,
    onAddFeed: (url: String, title: String, category: String) -> Unit,
    onToggleFeed: (RssFeedEntity, Boolean) -> Unit,
    onDeleteFeed: (RssFeedEntity) -> Unit,
    onSyncNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var urlInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }
    var categoryInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("RSS-Feeds verwalten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Feed-URL (https://…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Titel (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = categoryInput,
                    onValueChange = { categoryInput = it },
                    label = { Text("Kategorie (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onSyncNow) { Text("Aktualisieren") }
                    TextButton(
                        onClick = {
                            if (urlInput.trim().startsWith("http")) {
                                onAddFeed(urlInput, titleInput, categoryInput)
                                urlInput = ""
                                titleInput = ""
                                categoryInput = ""
                            }
                        }
                    ) { Text("Hinzufügen") }
                }
                if (feeds.isNotEmpty()) {
                    SanctuaryDashedDivider(color = palette.border)
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(180.dp)) {
                        itemsIndexed(feeds, key = { _, f -> f.id }) { idx, feed ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.zebraRowBackground(idx, insideCard = true))
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(feed.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall.copy(color = palette.text, fontWeight = FontWeight.SemiBold))
                                    Text(feed.url, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall.copy(color = palette.muted, fontSize = 10.sp))
                                }
                                Switch(checked = feed.isEnabled, onCheckedChange = { onToggleFeed(feed, it) })
                                IconButton(onClick = { onDeleteFeed(feed) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Löschen", tint = palette.danger, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fertig") } }
    )
}
