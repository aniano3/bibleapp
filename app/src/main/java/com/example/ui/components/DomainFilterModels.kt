package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.DomainType
import com.example.data.EntryStatus
import com.example.data.JournalEntry
import com.example.data.LibraryViewMode
import com.example.data.NoteScopeType
import com.example.domain.BibleParser

object PageScopeKey {
    const val HOME = "home"
    const val EBOOKS = "ebooks"

    fun forDomain(domain: DomainType): String = "domain_${domain.id}"
}

enum class SermonDurationFilter(
    val id: String,
    val label: String,
    val shortLabel: String
) {
    SHORT("short", "Kurz (≤ 20 Min.)", "≤ 20 Min"),
    MEDIUM("medium", "Standard (21–40 Min.)", "21–40 Min"),
    LONG("long", "Ausführlich (> 40 Min.)", "> 40 Min"),
    UNSET("unset", "Ohne Zeitangabe", "Ohne Zeit");

    fun matches(minutes: Int): Boolean = when (this) {
        SHORT -> minutes in 1..20
        MEDIUM -> minutes in 21..40
        LONG -> minutes > 40
        UNSET -> minutes <= 0
    }
}

enum class SortOption(val id: String, val defaultLabel: String) {
    DATE_DESC("date_desc", "Neueste zuerst"),
    DATE_ASC("date_asc", "Älteste zuerst"),
    UPDATED_DESC("updated_desc", "Zuletzt bearbeitet"),
    TITLE_ASC("title_asc", "Titel A–Z"),
    DURATION_ASC("duration_asc", "Kürzeste zuerst"),
    DURATION_DESC("duration_desc", "Längste zuerst"),
    STATUS_ORDER("status_order", "Nach Prüfungsstatus"),
    BIBLE_CANON_ASC("bible_canon_asc", "Bibelreihenfolge (1Mo–Offb)");

    fun labelFor(domain: DomainType?): String = when (this) {
        DATE_ASC -> when (domain) {
            DomainType.JOURNAL -> "Chronologisch (älteste zuerst)"
            DomainType.TRAUM -> "Traum-Reihenfolge (älteste)"
            else -> defaultLabel
        }
        STATUS_ORDER -> when (domain) {
            DomainType.PREDIGT -> "Nach Predigtstatus"
            DomainType.GESICHT -> "Nach Prüfungsstatus"
            else -> defaultLabel
        }
        else -> defaultLabel
    }

    companion object {
        fun forScope(domain: DomainType?): List<SortOption> = when (domain) {
            null -> listOf(DATE_DESC, UPDATED_DESC, DATE_ASC, TITLE_ASC)
            DomainType.PREDIGT -> listOf(
                DATE_DESC,
                DURATION_DESC,
                DURATION_ASC,
                STATUS_ORDER,
                UPDATED_DESC,
                TITLE_ASC
            )
            DomainType.TRAUM -> listOf(
                DATE_DESC,
                DATE_ASC,
                UPDATED_DESC,
                TITLE_ASC
            )
            DomainType.GESICHT -> listOf(
                DATE_DESC,
                DATE_ASC,
                UPDATED_DESC,
                TITLE_ASC
            )
            DomainType.EINDRUCK -> listOf(
                DATE_DESC,
                UPDATED_DESC,
                DATE_ASC,
                TITLE_ASC
            )
            DomainType.BIBELNOTIZ -> listOf(
                BIBLE_CANON_ASC,
                DATE_DESC,
                UPDATED_DESC,
                TITLE_ASC
            )
            DomainType.JOURNAL -> listOf(
                DATE_DESC,
                DATE_ASC,
                UPDATED_DESC,
                TITLE_ASC
            )
            DomainType.EBOOK -> listOf(DATE_DESC, UPDATED_DESC, TITLE_ASC)
        }

        fun defaultFor(domain: DomainType?): SortOption = when (domain) {
            DomainType.BIBELNOTIZ -> BIBLE_CANON_ASC
            else -> DATE_DESC
        }
    }
}

@Immutable
data class EntryFilterState(
    val domain: DomainType? = null,
    val collectionId: String? = null, // Supports sub-journals (e.g. Gedichte) and "__none__"
    val status: EntryStatus? = null,
    val year: String? = null,
    val month: String? = null, // "YYYY-MM"
    val personId: String? = null,
    val tag: String? = null,
    val timeOfDay: String? = null,
    val durationBucket: SermonDurationFilter? = null,
    val noteScope: NoteScopeType? = null,
    val testament: String? = null, // "at" or "nt"
    val bibleBook: String? = null,
    val hasBibleRef: Boolean? = null,
    val pinnedOnly: Boolean = false,
    val sortBy: SortOption = SortOption.DATE_DESC
) {
    fun activeCount(fixedDomain: DomainType? = null): Int {
        var c = 0
        if ((fixedDomain == null || fixedDomain == DomainType.GESICHT) && domain != null) c++
        if (fixedDomain == null && collectionId != null) c++
        if (status != null) c++
        if (year != null) c++
        if (month != null) c++
        if (personId != null) c++
        if (timeOfDay != null && fixedDomain != DomainType.TRAUM) c++
        if (durationBucket != null) c++
        if (noteScope != null) c++
        if (testament != null) c++
        if (bibleBook != null) c++
        if (hasBibleRef != null) c++
        if (pinnedOnly) c++
        return c
    }

    companion object {
        const val UNASSIGNED_COLLECTION_ID = "__unassigned__"

        fun defaultFor(domain: DomainType?): EntryFilterState =
            EntryFilterState(sortBy = SortOption.defaultFor(domain))
    }
}

@Immutable
data class DomainViewOption(
    val mode: LibraryViewMode,
    val label: String,
    val icon: ImageVector
)

object DomainSectionConfig {

    fun defaultViewFor(scopeKey: String, domain: DomainType?): LibraryViewMode = when {
        else -> LibraryViewMode.LIST
    }

    fun viewOptionsFor(scopeKey: String, domain: DomainType?): List<DomainViewOption> = when {
        scopeKey == PageScopeKey.EBOOKS || domain == DomainType.EBOOK -> listOf(
            DomainViewOption(LibraryViewMode.LIST, "Liste", Icons.Outlined.ViewAgenda),
            DomainViewOption(LibraryViewMode.COMPACT, "Kompakt", Icons.Outlined.ViewHeadline)
        )
        domain == DomainType.PREDIGT -> listOf(
            DomainViewOption(LibraryViewMode.LIST, "Kanzel-Karten", Icons.Outlined.RecordVoiceOver),
            DomainViewOption(LibraryViewMode.COMPACT, "Archiv-Tabelle", Icons.Outlined.TableRows),
            DomainViewOption(LibraryViewMode.GRID, "Karten-Raster", Icons.Outlined.GridView)
        )
        domain == DomainType.TRAUM -> listOf(
            DomainViewOption(LibraryViewMode.LIST, "Traum-Liste", Icons.Outlined.ViewAgenda),
            DomainViewOption(LibraryViewMode.GRID, "Traum-Karten", Icons.Outlined.AutoAwesome),
            DomainViewOption(LibraryViewMode.COMPACT, "Kompakt", Icons.Outlined.ViewHeadline)
        )
        domain == DomainType.GESICHT -> listOf(
            DomainViewOption(LibraryViewMode.LIST, "Liste", Icons.Outlined.FactCheck),
            DomainViewOption(LibraryViewMode.GRID, "Karten-Raster", Icons.Outlined.GridView),
            DomainViewOption(LibraryViewMode.COMPACT, "Kompakt", Icons.Outlined.ViewHeadline)
        )
        domain == DomainType.EINDRUCK -> listOf(
            DomainViewOption(LibraryViewMode.LIST, "Eindrücke-Liste", Icons.Outlined.Bolt),
            DomainViewOption(LibraryViewMode.GRID, "Karten-Raster", Icons.Outlined.GridView),
            DomainViewOption(LibraryViewMode.COMPACT, "Kompakt", Icons.Outlined.ViewHeadline)
        )
        domain == DomainType.BIBELNOTIZ -> listOf(
            DomainViewOption(LibraryViewMode.LIST, "Exegese-Liste", Icons.Outlined.MenuBook),
            DomainViewOption(LibraryViewMode.COMPACT, "Bibel-Index", Icons.AutoMirrored.Outlined.FormatListBulleted),
            DomainViewOption(LibraryViewMode.GRID, "Karten-Raster", Icons.Outlined.GridView)
        )
        domain == DomainType.JOURNAL -> listOf(
            DomainViewOption(LibraryViewMode.LIST, "Tagebuch", Icons.Outlined.CalendarMonth),
            DomainViewOption(LibraryViewMode.COMPACT, "Kompakt", Icons.Outlined.ViewHeadline),
            DomainViewOption(LibraryViewMode.GRID, "Karten-Raster", Icons.Outlined.GridView)
        )
        else -> listOf(
            DomainViewOption(LibraryViewMode.LIST, "Feed", Icons.Outlined.ViewAgenda),
            DomainViewOption(LibraryViewMode.GRID, "Buch-Cover", Icons.Outlined.GridView),
            DomainViewOption(LibraryViewMode.SHELF, "Regal", Icons.Outlined.ViewColumn),
            DomainViewOption(LibraryViewMode.COMPACT, "Kompakt", Icons.Outlined.ViewHeadline)
        )
    }

    fun effectiveViewMode(
        savedMode: LibraryViewMode,
        scopeKey: String,
        domain: DomainType?
    ): LibraryViewMode {
        val allowed = viewOptionsFor(scopeKey, domain)
        return if (allowed.any { it.mode == savedMode }) savedMode else allowed.first().mode
    }

    fun searchPlaceholderFor(domain: DomainType?): String = when (domain) {
        DomainType.PREDIGT -> "Predigttitel oder Inhalt suchen…"
        DomainType.TRAUM -> "Traum, Person oder Inhalt suchen…"
        DomainType.GESICHT -> "Gesicht, Eindruck, Bibelstelle oder Inhalt suchen…"
        DomainType.EINDRUCK -> "Eindruck, Zeitpunkt, Bibelstelle oder Inhalt suchen…"
        DomainType.BIBELNOTIZ -> "Bibelstelle, Buch, Titel oder Inhalt suchen…"
        DomainType.JOURNAL -> "Titel, Journal, Datum oder Inhalt suchen…"
        DomainType.EBOOK -> "Buchtitel oder Textinhalt suchen…"
        null -> "Überall suchen (Titel, Bibelstelle, Person, Inhalt…)"
    }
}

fun extractCanonicalBibleBook(entry: JournalEntry): String? {
    if (entry.domain != DomainType.BIBELNOTIZ && entry.domain != DomainType.GESICHT && entry.domain != DomainType.EINDRUCK) return null
    entry.bibleRef?.book?.takeIf { it.isNotBlank() }?.let { raw ->
        return BibleParser.resolveBookName(raw) ?: raw
    }
    if (entry.primaryText.isNotBlank()) {
        BibleParser.parseSingleRef(entry.primaryText)?.book?.let { return it }
    }
    return BibleParser.getEntryAllRefs(entry).firstOrNull()?.book
}

fun extractEntryMonthKey(entry: JournalEntry): String? {
    val clean = entry.date.trim()
    return if (clean.length >= 7 && clean[4] == '-') clean.substring(0, 7) else null
}

fun formatGermanMonthLabel(yearMonth: String): String {
    if (yearMonth.length < 7 || yearMonth[4] != '-') return yearMonth
    val year = yearMonth.substring(0, 4)
    val monthName = when (yearMonth.substring(5, 7)) {
        "01" -> "Jan"
        "02" -> "Feb"
        "03" -> "Mär"
        "04" -> "Apr"
        "05" -> "Mai"
        "06" -> "Jun"
        "07" -> "Jul"
        "08" -> "Aug"
        "09" -> "Sep"
        "10" -> "Okt"
        "11" -> "Nov"
        "12" -> "Dez"
        else -> yearMonth.substring(5, 7)
    }
    return "$monthName $year"
}

fun hasEntryBibleAnchor(entry: JournalEntry): Boolean =
    (entry.domain == DomainType.BIBELNOTIZ || entry.domain == DomainType.GESICHT || entry.domain == DomainType.EINDRUCK) &&
        (entry.bibleRef != null || entry.primaryText.isNotBlank() || BibleParser.getEntryAllRefs(entry).isNotEmpty())
