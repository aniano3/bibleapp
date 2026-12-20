package com.example.domain

/**
 * Full-Markdown-Titelregel: Der erste `# `-Header (H1) eines Eintrags ist sein Titel.
 * Weitere H1-Header im Verlauf werden für den Titel ignoriert, bleiben aber Teil des
 * Inhalts (und damit des Inhaltsverzeichnisses).
 */
object MarkdownTitles {

    private val H1_REGEX = Regex("""(?m)^[ \t]{0,3}#[ \t]+(.+?)[ \t]*#*[ \t]*$""")
    private val INLINE_MARKDOWN = Regex("""(\*\*|__|\*|_|`|~~)""")
    private val LINK = Regex("""\[([^\]]+)\]\([^)]*\)""")

    /** Erster H1-Header als reiner Text (ohne Markdown-Auszeichnung), oder null. */
    fun firstH1(markdown: String): String? {
        if (markdown.isBlank()) return null
        val match = H1_REGEX.find(markdown) ?: return null
        val raw = match.groupValues[1].trim()
        val cleaned = LINK.replace(raw, "$1").replace(INLINE_MARKDOWN, "").trim()
        return cleaned.ifBlank { null }
    }

    /** Titel eines Eintrags: erster H1, sonst der übergebene Fallback (z. B. alte Titel). */
    fun resolveTitle(markdown: String, fallback: String): String =
        firstH1(markdown) ?: fallback.trim().ifBlank { "Neuer Eintrag" }

    /** Stellt sicher, dass der Markdown mit dem Titel als H1 beginnt (nur wenn noch kein H1 da ist). */
    fun ensureTitleHeading(markdown: String, title: String): String {
        if (firstH1(markdown) != null) return markdown
        val cleanTitle = title.trim().ifBlank { return markdown }
        return "# $cleanTitle\n\n$markdown"
    }
}
