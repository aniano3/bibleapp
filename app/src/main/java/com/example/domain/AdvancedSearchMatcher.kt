package com.example.domain

import java.util.Locale

enum class SearchTermSign {
    PLAIN,
    REQUIRED,
    EXCLUDED
}

data class SearchTermSpec(
    val sign: SearchTermSign,
    val rawText: String,
    val isPhrase: Boolean,
    val hasWildcard: Boolean,
    val regex: Regex,
    val sqlFragments: List<String>
)

data class ParsedSearchQuery(
    val rawQuery: String,
    val terms: List<SearchTermSpec>,
    val phraseForBoost: String
) {
    val plainTerms: List<SearchTermSpec> = terms.filter { it.sign == SearchTermSign.PLAIN }
    val requiredTerms: List<SearchTermSpec> = terms.filter { it.sign == SearchTermSign.REQUIRED }
    val excludedTerms: List<SearchTermSpec> = terms.filter { it.sign == SearchTermSign.EXCLUDED }

    val hasPositiveTerms: Boolean
        get() = requiredTerms.isNotEmpty() || plainTerms.isNotEmpty()

    val hasOperators: Boolean
        get() = terms.any { it.sign != SearchTermSign.PLAIN || it.isPhrase || it.hasWildcard }

    fun matches(text: String): Boolean {
        if (text.isBlank() || terms.isEmpty()) return false
        for (ex in excludedTerms) {
            if (ex.regex.containsMatchIn(text)) return false
        }
        for (req in requiredTerms) {
            if (!req.regex.containsMatchIn(text)) return false
        }
        if (plainTerms.isNotEmpty() && requiredTerms.isEmpty()) {
            // Per German search specification: without '+' or quotes, any plain term matches
            // and verses matching ALL terms or the exact phrase are ranked first.
            if (plainTerms.none { it.regex.containsMatchIn(text) }) return false
        } else if (!hasPositiveTerms) {
            // Excluded-only queries (e.g. "-Milch") require at least one positive criterion
            return false
        }
        return true
    }

    fun relevanceScore(text: String): Int {
        if (text.isEmpty()) return 0
        var score = 0
        if (phraseForBoost.length >= 2 && text.contains(phraseForBoost, ignoreCase = true)) {
            score += 500
        }
        var matchedRequired = 0
        for (req in requiredTerms) {
            if (req.regex.containsMatchIn(text)) {
                matchedRequired++
                score += if (req.isPhrase) 120 else 60
            }
        }
        var matchedPlain = 0
        for (plain in plainTerms) {
            if (plain.regex.containsMatchIn(text)) {
                matchedPlain++
                score += 45
            }
        }
        if (plainTerms.size > 1 && matchedPlain == plainTerms.size) {
            score += 220
        }
        if (matchedRequired + matchedPlain > 1) {
            // Bonus if positive terms appear in the same relative order as entered
            var cursor = 0
            var inOrder = true
            val positives = requiredTerms + plainTerms
            for (term in positives) {
                val m = term.regex.find(text, cursor)
                if (m == null) {
                    inOrder = false
                    break
                }
                cursor = m.range.last + 1
            }
            if (inOrder) score += 35
        }
        return score
    }

    /**
     * Produces FTS4 candidate query strings:
     * - Required terms -> ANDed (all must be present in FTS)
     * - Plain-only terms -> ORed (at least one must be present in FTS)
     */
    fun ftsCandidateQuery(): String? {
        val requiredFragments = requiredTerms
            .flatMap { it.sqlFragments }
            .map { sanitizeFtsToken(it) }
            .filter { it.length >= 2 }
            .distinct()
            .take(6)

        val plainFragments = plainTerms
            .flatMap { it.sqlFragments }
            .map { sanitizeFtsToken(it) }
            .filter { it.length >= 2 }
            .distinct()
            .take(8)

        return when {
            requiredFragments.isNotEmpty() -> requiredFragments.joinToString(" ") { "$it*" }
            plainFragments.isNotEmpty() -> plainFragments.joinToString(" OR ") { "$it*" }
            else -> null
        }
    }

    /**
     * Produces SQLite `LIKE` filter clause + args for Bible `verses` table:
     * - All REQUIRED fragments are ANDed
     * - If no REQUIRED fragments exist, PLAIN fragments are ORed
     */
    fun sqlWhereForColumn(columnName: String): Pair<String, Array<String>>? {
        val reqParts = requiredTerms
            .mapNotNull { term -> term.sqlFragments.maxByOrNull { it.length }?.takeIf { it.isNotEmpty() } }
            .distinct()
            .take(8)
        val plainParts = plainTerms
            .mapNotNull { term -> term.sqlFragments.maxByOrNull { it.length }?.takeIf { it.isNotEmpty() } }
            .distinct()
            .take(8)

        return when {
            reqParts.isNotEmpty() -> {
                val clause = reqParts.joinToString(" AND ") { "$columnName LIKE ?" }
                val args = reqParts.map { "%$it%" }.toTypedArray()
                clause to args
            }
            plainParts.isNotEmpty() -> {
                val clause = plainParts.joinToString(" OR ") { "$columnName LIKE ?" }
                val args = plainParts.map { "%$it%" }.toTypedArray()
                "($clause)" to args
            }
            else -> null
        }
    }

    fun firstMatchRange(text: String): IntRange? {
        val positives = requiredTerms + plainTerms
        var best: IntRange? = null
        for (term in positives) {
            val m = term.regex.find(text) ?: continue
            if (best == null || m.range.first < best.first) {
                best = m.range
            }
        }
        return best
    }

    companion object {
        private fun sanitizeFtsToken(raw: String): String =
            raw.replace(Regex("""[^\p{L}\p{Nd}]"""), "").trim()
    }
}

object AdvancedSearchMatcher {

    private val WORD_CHAR_PATTERN = """[\p{L}\p{Nd}]"""
    private val NON_WORD_START = """(?<!$WORD_CHAR_PATTERN)"""
    private val NON_WORD_END = """(?!$WORD_CHAR_PATTERN)"""

    fun parse(rawQuery: String): ParsedSearchQuery {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            return ParsedSearchQuery(rawQuery = "", terms = emptyList(), phraseForBoost = "")
        }

        val specs = mutableListOf<SearchTermSpec>()
        var i = 0
        val n = trimmed.length

        while (i < n) {
            while (i < n && trimmed[i].isWhitespace()) i++
            if (i >= n) break

            var sign = SearchTermSign.PLAIN
            var explicitSign = false
            if (trimmed[i] == '+' || trimmed[i] == '-') {
                val nextCh = trimmed.getOrNull(i + 1)
                if (nextCh != null && !nextCh.isWhitespace()) {
                    sign = if (trimmed[i] == '+') SearchTermSign.REQUIRED else SearchTermSign.EXCLUDED
                    explicitSign = true
                    i++
                }
            }

            if (i < n && trimmed[i] == '"') {
                val closeIdx = trimmed.indexOf('"', startIndex = i + 1)
                val phraseRaw = if (closeIdx >= 0) {
                    val content = trimmed.substring(i + 1, closeIdx)
                    i = closeIdx + 1
                    content
                } else {
                    val content = trimmed.substring(i + 1)
                    i = n
                    content
                }.trim()
                if (phraseRaw.isNotEmpty()) {
                    // Quoted phrases default to REQUIRED unless explicitly marked with '-'
                    val effectiveSign = if (explicitSign) sign else SearchTermSign.REQUIRED
                    buildPhraseSpec(effectiveSign, phraseRaw)?.let { specs.add(it) }
                }
            } else {
                val start = i
                while (i < n && !trimmed[i].isWhitespace()) i++
                val token = trimmed.substring(start, i).trim()
                if (token.isNotEmpty()) {
                    buildWordSpec(sign, token)?.let { specs.add(it) }
                }
            }
        }

        val boostPhrase = specs
            .filter { it.sign != SearchTermSign.EXCLUDED && !it.hasWildcard }
            .joinToString(" ") { it.rawText }
            .trim()

        return ParsedSearchQuery(
            rawQuery = trimmed,
            terms = specs,
            phraseForBoost = boostPhrase
        )
    }

    private fun buildWordSpec(sign: SearchTermSign, token: String): SearchTermSpec? {
        val cleaned = token.trim(',', '.', ';', ':', '!', '?', '(', ')', '[', ']')
        if (cleaned.isEmpty()) return null
        val hasWildcard = cleaned.contains('*')
        val regex = buildWordRegex(cleaned) ?: return null
        val fragments = cleaned.split('*')
            .map { it.trim() }
            .filter { it.length >= 2 }
        val fallbackFragments = if (fragments.isEmpty()) {
            listOf(cleaned.replace("*", "")).filter { it.isNotEmpty() }
        } else fragments

        return SearchTermSpec(
            sign = sign,
            rawText = cleaned,
            isPhrase = false,
            hasWildcard = hasWildcard,
            regex = regex,
            sqlFragments = fallbackFragments
        )
    }

    private fun buildPhraseSpec(sign: SearchTermSign, phraseRaw: String): SearchTermSpec? {
        val words = phraseRaw.split(Regex("""\s+""")).map { it.trim() }.filter { it.isNotEmpty() }
        if (words.isEmpty()) return null
        val hasWildcard = phraseRaw.contains('*')
        val partPatterns = words.mapNotNull { w ->
            buildTokenInnerPattern(w)?.let { inner ->
                val prefixBound = if (w.startsWith("*")) "" else NON_WORD_START
                val suffixBound = if (w.endsWith("*")) "" else NON_WORD_END
                "$prefixBound$inner$suffixBound"
            }
        }
        if (partPatterns.isEmpty()) return null
        val joinedPattern = partPatterns.joinToString("""[\s,;:'"»«„“\-]+""")
        val regex = runCatching { Regex(joinedPattern, RegexOption.IGNORE_CASE) }.getOrNull() ?: return null
        val fragments = words
            .flatMap { it.split('*') }
            .map { it.trim(',', '.', ';', ':', '!', '?') }
            .filter { it.length >= 2 }

        return SearchTermSpec(
            sign = sign,
            rawText = phraseRaw,
            isPhrase = true,
            hasWildcard = hasWildcard,
            regex = regex,
            sqlFragments = fragments
        )
    }

    private fun buildWordRegex(token: String): Regex? {
        val inner = buildTokenInnerPattern(token) ?: return null
        val prefixBound = if (token.startsWith("*")) "" else NON_WORD_START
        val suffixBound = if (token.endsWith("*")) "" else NON_WORD_END
        return runCatching {
            Regex("$prefixBound$inner$suffixBound", RegexOption.IGNORE_CASE)
        }.getOrNull()
    }

    private fun buildTokenInnerPattern(token: String): String? {
        if (token.isEmpty()) return null
        val segments = token.split('*')
        if (segments.all { it.isEmpty() }) return null
        val sb = StringBuilder()
        for (idx in segments.indices) {
            if (idx > 0) sb.append("$WORD_CHAR_PATTERN*")
            val seg = segments[idx]
            if (seg.isNotEmpty()) {
                sb.append(Regex.escape(seg))
            }
        }
        return sb.toString().takeIf { it.isNotEmpty() }
    }

    fun extractSnippetAround(rawText: String, parsed: ParsedSearchQuery, fallbackMax: Int = 130): String {
        val clean = rawText
            .replace(Regex("[#*`_>\\-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isEmpty()) return ""
        val range = parsed.firstMatchRange(clean) ?: return clean.take(fallbackMax)
        val start = (range.first - 32).coerceAtLeast(0)
        val end = (range.last + 1 + 80).coerceAtMost(clean.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < clean.length) "…" else ""
        return prefix + clean.substring(start, end).trim() + suffix
    }
}
