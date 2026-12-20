package com.example.domain

import com.example.data.DomainType
import com.example.data.JournalEntry
import com.example.data.PersonItem

object PersonMatcher {

    data class PersonMatchSpan(
        val start: Int,
        val end: Int,
        val person: PersonItem,
        val matchedText: String
    )

    fun allowsPeople(domain: DomainType): Boolean =
        domain == DomainType.TRAUM || domain == DomainType.GESICHT || domain == DomainType.EINDRUCK

    @Volatile
    private var cachedPeopleKey: String = ""
    @Volatile
    private var cachedRegexPair: Pair<Regex?, Map<String, PersonItem>> = null to emptyMap()

    private val entryPeopleCache = java.util.concurrent.ConcurrentHashMap<String, List<PersonItem>>()

    private fun peopleSignature(people: List<PersonItem>): String {
        if (people.isEmpty()) return ""
        return buildString(people.size * 18) {
            for (p in people) {
                append(p.id).append(':').append(p.name).append(':').append(p.aliases.size).append(';')
            }
        }
    }

    fun buildPersonRegex(people: List<PersonItem>): Pair<Regex?, Map<String, PersonItem>> {
        if (people.isEmpty()) return null to emptyMap()
        val sig = peopleSignature(people)
        if (sig == cachedPeopleKey) return cachedRegexPair

        val tokenMap = LinkedHashMap<String, PersonItem>()
        val terms = mutableListOf<String>()
        for (p in people) {
            val candidates = (listOf(p.name) + p.aliases)
                .map { it.trim() }
                .filter { it.length >= 2 }
            for (c in candidates) {
                val lower = c.lowercase()
                if (!tokenMap.containsKey(lower)) {
                    tokenMap[lower] = p
                    terms.add(c)
                }
            }
        }
        if (terms.isEmpty()) return null to emptyMap()
        val sorted = terms.sortedByDescending { it.length }
        val pattern = sorted.joinToString("|") { Regex.escape(it) }
        val regex = Regex(
            """(?<![A-Za-zÄÖÜäöüß])($pattern)(?:['’]?s)?(?![A-Za-zÄÖÜäöüß])""",
            RegexOption.IGNORE_CASE
        )
        val pair = regex to tokenMap
        cachedPeopleKey = sig
        cachedRegexPair = pair
        return pair
    }

    fun findPersonSpans(
        text: String,
        people: List<PersonItem>,
        domain: DomainType
    ): List<PersonMatchSpan> {
        if (!allowsPeople(domain) || text.isBlank() || people.isEmpty()) return emptyList()
        val (regex, map) = buildPersonRegex(people)
        if (regex == null) return emptyList()
        return regex.findAll(text).mapNotNull { m ->
            val base = m.groupValues[1].lowercase()
            val person = map[base] ?: return@mapNotNull null
            PersonMatchSpan(m.range.first, m.range.last + 1, person, m.value)
        }.toList()
    }

    fun extractEntryPeople(entry: JournalEntry, people: List<PersonItem>): List<PersonItem> {
        if (!allowsPeople(entry.domain) || people.isEmpty()) return emptyList()
        val cacheKey = "${entry.id}|${entry.updated}|${entry.content.length}|${people.size}"
        entryPeopleCache[cacheKey]?.let { return it }

        val combined = buildString {
            append(entry.title).append('\n')
            append(entry.content)
        }
        val foundIds = LinkedHashSet<String>()
        val result = mutableListOf<PersonItem>()
        for (span in findPersonSpans(combined, people, entry.domain)) {
            if (foundIds.add(span.person.id)) {
                result.add(span.person)
            }
        }
        val sorted = result.sortedBy { it.name.lowercase() }
        if (entryPeopleCache.size > 512) entryPeopleCache.clear()
        entryPeopleCache[cacheKey] = sorted
        return sorted
    }
}
