package com.example.domain

import com.example.data.DomainType
import com.example.data.JournalEntry
import com.example.data.PersonItem
import kotlinx.coroutines.yield
import kotlin.math.min

data class RelatedEntryMatch(
    val entry: JournalEntry,
    val score: Double,
    val reasons: List<String>
)

object RelatedEntriesEngine {

    suspend fun findRelated(
        target: JournalEntry,
        allEntries: List<JournalEntry>,
        people: List<PersonItem>,
        limit: Int = 8
    ): List<RelatedEntryMatch> {
        val targetRefs = BibleParser.getEntryAllRefs(target)
        val targetBooks = targetRefs.map { it.book }.toSet()
        val targetChapters = targetRefs.mapNotNull { r -> r.chapter?.let { "${r.book}|$it" } }.toSet()
        val targetVerses = targetRefs.flatMap { r ->
            val ch = r.chapter ?: return@flatMap emptyList()
            val vs = r.verseStart ?: return@flatMap emptyList()
            val ve = min(r.verseEnd ?: vs, vs + 12)
            (vs..ve).map { v -> "${r.book}|$ch|$v" }
        }.toSet()

        val targetPeople = PersonMatcher.extractEntryPeople(target, people).map { it.id }.toSet()

        val matches = mutableListOf<RelatedEntryMatch>()

        for ((idx, other) in allEntries.withIndex()) {
            if ((idx and 3) == 0) yield()
            if (other.id == target.id) continue
            var score = 0.0
            val reasons = LinkedHashSet<String>()

            val otherRefs = BibleParser.getEntryAllRefs(other)
            if (targetRefs.isNotEmpty() && otherRefs.isNotEmpty()) {
                var verseHits = 0
                var chapterHits = 0
                var bookHits = 0
                for (r in otherRefs) {
                    val ch = r.chapter
                    val vs = r.verseStart
                    if (ch != null && vs != null) {
                        val ve = min(r.verseEnd ?: vs, vs + 12)
                        val hitVerse = (vs..ve).any { "${r.book}|$ch|$it" in targetVerses }
                        if (hitVerse) {
                            verseHits++
                            reasons.add(r.label)
                            continue
                        }
                    }
                    if (ch != null && "${r.book}|$ch" in targetChapters) {
                        chapterHits++
                        reasons.add("${BibleParser.shortNameFor(r.book)} $ch")
                        continue
                    }
                    if (r.book in targetBooks) {
                        bookHits++
                        reasons.add(BibleParser.shortNameFor(r.book))
                    }
                }
                score += min(verseHits, 3) * 6.0
                score += min(chapterHits, 3) * 3.5
                score += min(bookHits, 2) * 1.5
            }

            if (targetPeople.isNotEmpty() && PersonMatcher.allowsPeople(other.domain)) {
                val otherPeople = PersonMatcher.extractEntryPeople(other, people)
                for (p in otherPeople) {
                    if (p.id in targetPeople) {
                        score += 5.0
                        reasons.add(p.name)
                    }
                }
            }

            if (score >= 1.5) {
                matches.add(RelatedEntryMatch(other, score, reasons.take(4)))
            }
        }

        return matches
            .sortedWith(compareByDescending<RelatedEntryMatch> { it.score }.thenByDescending { it.entry.date })
            .take(limit)
    }
}
