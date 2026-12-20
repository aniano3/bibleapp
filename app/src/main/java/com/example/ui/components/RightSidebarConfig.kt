package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.DomainType
import com.example.ui.NavDestination

val LocalRightSidebarController = staticCompositionLocalOf<RightSidebarController?> { null }

/**
 * true = die Sidebar rendert alle veröffentlichten Leisten als vertikale Liste
 * (Icon + Label + Badge-Zeile), nicht als horizontale Pillen.
 */
val LocalSidebarListMode = staticCompositionLocalOf { false }

/** Kontextabhängiges Icon für den Sidebar-Button im MainHeader. */
fun contextIconForDestination(destination: NavDestination): ImageVector? = when (destination) {
    is NavDestination.BibleReader -> Icons.Outlined.MenuBook
    is NavDestination.Reader -> Icons.Outlined.Info
    is NavDestination.Section ->
        if (destination.domain == DomainType.EBOOK) Icons.Outlined.AutoStories else Icons.Outlined.Tune
    NavDestination.EbookLibrary -> Icons.Outlined.AutoStories
    NavDestination.AiTeacher -> Icons.Outlined.Psychology
    NavDestination.RssFeeds -> Icons.Outlined.RssFeed
    NavDestination.Home -> Icons.Outlined.Tune
    NavDestination.Bookmarks -> Icons.Outlined.BookmarkBorder
    NavDestination.MediaLibrary -> Icons.Outlined.PermMedia
    is NavDestination.GlobalSearch -> Icons.Outlined.Search
    else -> Icons.Outlined.Tune
}

fun contextLabelForDestination(destination: NavDestination): String = when (destination) {
    is NavDestination.BibleReader -> "Bibel-Werkzeuge"
    is NavDestination.Reader -> "Lese-Werkzeuge"
    NavDestination.EbookLibrary -> "eBook-Werkzeuge"
    is NavDestination.Section ->
        if (destination.domain == DomainType.EBOOK) "eBook-Werkzeuge" else "Filter & Werkzeuge"
    NavDestination.AiTeacher -> "Bibellehrer-Werkzeuge"
    NavDestination.RssFeeds -> "RSS-Filter & Feeds"
    NavDestination.Home -> "Filter & Werkzeuge"
    NavDestination.Bookmarks -> "Lesezeichen-Filter"
    NavDestination.MediaLibrary -> "Medien-Filter"
    is NavDestination.GlobalSearch -> "Such-Filter"
    else -> "Filter & Werkzeuge"
}
