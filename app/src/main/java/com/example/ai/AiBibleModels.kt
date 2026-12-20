package com.example.ai

import androidx.compose.runtime.Immutable
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

enum class AiTeacherFileFormat(val ext: String, val label: String, val mimeType: String) {
    MARKDOWN("md", "Markdown (.md)", "text/markdown"),
    JSON("json", "JSON (.json)", "application/json");

    companion object {
        fun fromExt(raw: String?): AiTeacherFileFormat =
            if (raw?.trim()?.lowercase(Locale.ROOT) == "json") JSON else MARKDOWN

        fun fromFileName(fileName: String?): AiTeacherFileFormat =
            if (fileName?.trim()?.lowercase(Locale.ROOT)?.endsWith(".json") == true) JSON else MARKDOWN
    }
}

fun sanitizeAiTeacherFileBase(raw: String, fallback: String = "ki_lehrer"): String {
    val cleaned = raw
        .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .trim('.', ' ')
    if (cleaned.isEmpty()) return fallback
    return if (cleaned.length <= 56) cleaned else cleaned.take(56).trimEnd('.', ' ').ifBlank { fallback }
}

@Immutable
data class CustomAiTeacher(
    val id: String,
    val name: String,
    val systemPrompt: String,
    val description: String = "",
    val fileFormat: AiTeacherFileFormat = AiTeacherFileFormat.MARKDOWN,
    val fileName: String = "",
    val updatedAt: Long = 0L
) {
    fun resolvedFileName(): String {
        val trimmed = fileName.trim()
        val expectedSuffix = ".${fileFormat.ext}"
        if (trimmed.isNotBlank() && trimmed.lowercase(Locale.ROOT).endsWith(expectedSuffix)) {
            return trimmed
        }
        val base = sanitizeAiTeacherFileBase(name.ifBlank { id })
        return "$base$expectedSuffix"
    }

    fun toPromptPreset(): AiPromptPreset {
        val cleanName = name.trim().ifBlank { "Eigener KI-Lehrer" }
        val short = cleanName.split(Regex("\\s+")).firstOrNull()
            ?.take(14)
            ?.ifBlank { cleanName.take(14) }
            ?: cleanName.take(14)
        return AiPromptPreset(
            id = id,
            title = cleanName,
            shortLabel = short,
            description = description.trim().ifBlank { "Eigener KI-Lehrer · ${resolvedFileName()}" },
            systemPrompt = systemPrompt.trim(),
            isCustom = true
        )
    }
}

object AiTeacherFileCodec {

    fun encode(teacher: CustomAiTeacher): String = when (teacher.fileFormat) {
        AiTeacherFileFormat.JSON -> encodeJson(teacher)
        AiTeacherFileFormat.MARKDOWN -> encodeMarkdown(teacher)
    }

    fun encodeJson(teacher: CustomAiTeacher): String = JSONObject().apply {
        put("id", teacher.id)
        put("name", teacher.name.trim())
        if (teacher.description.isNotBlank()) put("description", teacher.description.trim())
        put("systemPrompt", teacher.systemPrompt.trim())
        put("updatedAt", teacher.updatedAt)
    }.toString(2)

    fun encodeMarkdown(teacher: CustomAiTeacher): String = buildString {
        append("---\n")
        append("id: ").append(yamlScalar(teacher.id)).append('\n')
        append("name: ").append(yamlScalar(teacher.name.trim())).append('\n')
        if (teacher.description.isNotBlank()) {
            append("description: ").append(yamlScalar(teacher.description.trim())).append('\n')
        }
        if (teacher.updatedAt > 0L) {
            append("updatedAt: ").append(teacher.updatedAt).append('\n')
        }
        append("---\n\n")
        append(teacher.systemPrompt.trim())
        append('\n')
    }

    fun parse(fileName: String, rawText: String, fallbackUpdatedAt: Long = System.currentTimeMillis()): CustomAiTeacher? {
        val cleanName = fileName.trim()
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return null
        val format = AiTeacherFileFormat.fromFileName(cleanName)
        return when {
            format == AiTeacherFileFormat.JSON || trimmed.startsWith("{") ->
                parseJson(cleanName, trimmed, fallbackUpdatedAt)
            else -> parseMarkdown(cleanName, trimmed, fallbackUpdatedAt)
        }
    }

    private fun parseJson(fileName: String, rawText: String, fallbackUpdatedAt: Long): CustomAiTeacher? =
        runCatching {
            val obj = JSONObject(rawText)
            val prompt = obj.optString("systemPrompt", "").ifBlank { obj.optString("prompt", "") }.trim()
            if (prompt.isEmpty()) return null
            val fallbackTitle = fileName.substringBeforeLast('.').ifBlank { "Eigener KI-Lehrer" }
            val name = obj.optString("name", "").ifBlank { obj.optString("title", "") }.trim().ifBlank { fallbackTitle }
            val id = obj.optString("id", "").trim().ifBlank { deterministicIdForFileName(fileName.ifBlank { name }) }
            val desc = obj.optString("description", "").trim()
            val updatedAt = obj.optLong("updatedAt", 0L).takeIf { it > 0L } ?: fallbackUpdatedAt
            val resolvedFile = fileName.takeIf { it.lowercase(Locale.ROOT).endsWith(".json") }
                ?: "${sanitizeAiTeacherFileBase(name)}.json"
            CustomAiTeacher(
                id = id,
                name = name,
                systemPrompt = prompt,
                description = desc,
                fileFormat = AiTeacherFileFormat.JSON,
                fileName = resolvedFile,
                updatedAt = updatedAt
            )
        }.getOrNull()

    private fun parseMarkdown(fileName: String, rawText: String, fallbackUpdatedAt: Long): CustomAiTeacher? {
        val lines = rawText.replace("\r\n", "\n").split("\n")
        val meta = LinkedHashMap<String, String>()
        var bodyStart = 0
        if (lines.firstOrNull()?.trim() == "---") {
            val endIdx = lines.drop(1).indexOfFirst { it.trim() == "---" }
            if (endIdx >= 0) {
                for (i in 1..endIdx) {
                    val line = lines[i]
                    val sep = line.indexOf(':')
                    if (sep > 0) {
                        val k = line.substring(0, sep).trim().lowercase(Locale.ROOT)
                        val v = unquoteYaml(line.substring(sep + 1).trim())
                        if (k.isNotEmpty() && v.isNotEmpty()) meta[k] = v
                    }
                }
                bodyStart = endIdx + 2
            }
        }
        val body = lines.drop(bodyStart).joinToString("\n").trim()
        if (body.isEmpty()) return null
        val fallbackTitle = fileName.substringBeforeLast('.').ifBlank { "Eigener KI-Lehrer" }
        val headingName = body.lineSequence()
            .firstOrNull { it.trimStart().startsWith("# ") }
            ?.trimStart()?.removePrefix("# ")?.trim()
            ?.takeIf { it.isNotBlank() }
        val name = meta["name"]?.takeIf { it.isNotBlank() }
            ?: meta["title"]?.takeIf { it.isNotBlank() }
            ?: headingName
            ?: fallbackTitle
        val id = meta["id"]?.takeIf { it.isNotBlank() }
            ?: deterministicIdForFileName(fileName.ifBlank { name })
        val desc = meta["description"].orEmpty().trim()
        val updatedAt = meta["updatedat"]?.toLongOrNull()?.takeIf { it > 0L } ?: fallbackUpdatedAt
        val resolvedFile = fileName.takeIf { it.lowercase(Locale.ROOT).endsWith(".md") }
            ?: "${sanitizeAiTeacherFileBase(name)}.md"
        return CustomAiTeacher(
            id = id,
            name = name,
            systemPrompt = body,
            description = desc,
            fileFormat = AiTeacherFileFormat.MARKDOWN,
            fileName = resolvedFile,
            updatedAt = updatedAt
        )
    }

    private fun deterministicIdForFileName(name: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(name.trim().lowercase(Locale.ROOT).toByteArray(Charsets.UTF_8))
        val hex = digest.take(6).joinToString("") { "%02x".format(it) }
        return "custom_$hex"
    }

    private fun yamlScalar(raw: String): String {
        val escaped = raw.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")
        return "\"$escaped\""
    }

    private fun unquoteYaml(raw: String): String {
        if (raw.length >= 2 && ((raw.startsWith("\"") && raw.endsWith("\"")) || (raw.startsWith("'") && raw.endsWith("'")))) {
            return raw.substring(1, raw.length - 1).replace("\\\"", "\"").replace("\\\\", "\\")
        }
        return raw
    }
}

@Immutable
data class AiPromptPreset(
    val id: String,
    val title: String,
    val shortLabel: String,
    val description: String,
    val systemPrompt: String,
    val isCustom: Boolean = false
)

@Immutable
data class AiQuickStarter(
    val id: String,
    val title: String,
    val subtitle: String,
    val promptTemplate: String
)

@Immutable
data class AiTeacherSettings(
    val presetId: String = AiBiblePresets.DEFAULT_PRESET_ID,
    val customSystemPrompt: String = AiBiblePresets.defaultPreset().systemPrompt,
    val model: String = DEEPSEEK_MODEL_FLASH,
    val thinkingEnabled: Boolean = true,
    val temperature: Float = 0.6f,
    val updatedAt: Long = 0L,
    val customPromptsByPreset: Map<String, String> = emptyMap(),
    val customTeachers: List<CustomAiTeacher> = emptyList()
) {
    fun allPresets(): List<AiPromptPreset> =
        AiBiblePresets.presets + customTeachers.map { it.toPromptPreset() }

    fun customTeacherById(id: String?): CustomAiTeacher? =
        customTeachers.firstOrNull { it.id == id }

    fun presetById(id: String?): AiPromptPreset =
        customTeachers.firstOrNull { it.id == id }?.toPromptPreset()
            ?: AiBiblePresets.byId(id)

    fun promptForPreset(id: String): String {
        val customTeacher = customTeachers.firstOrNull { it.id == id }
        if (customTeacher != null && customTeacher.systemPrompt.isNotBlank()) {
            return customTeacher.systemPrompt
        }
        val saved = customPromptsByPreset[id]?.takeIf { it.isNotBlank() }
        if (saved != null) return saved
        if (id == presetId && customSystemPrompt.isNotBlank()) return customSystemPrompt
        return AiBiblePresets.byId(id).systemPrompt
    }

    fun isPresetCustomized(id: String): Boolean {
        if (customTeachers.any { it.id == id }) return true
        val current = promptForPreset(id).trim()
        val defaultPrompt = AiBiblePresets.byId(id).systemPrompt.trim()
        return current.isNotEmpty() && current != defaultPrompt
    }
}

@Immutable
data class AiChatSession(
    val id: String,
    val title: String,
    val presetId: String,
    val systemPrompt: String,
    val model: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean = false
)

@Immutable
data class AiChatMessage(
    val id: String,
    val sessionId: String,
    val role: String, // "user" | "assistant"
    val content: String,
    val reasoning: String = "",
    val createdAt: Long,
    val savedEntryId: String? = null
)

@Immutable
data class AiChatSessionBundle(
    val session: AiChatSession,
    val messages: List<AiChatMessage>
)

const val DEEPSEEK_MODEL_FLASH = "deepseek-flash"     // DeepSeek-V4.1-Flash
const val DEEPSEEK_MODEL_PRO = "deepseek-v4-pro"      // DeepSeek-V4-Pro

fun normalizeDeepSeekModel(raw: String?): String = when (raw?.trim()?.lowercase()) {
    DEEPSEEK_MODEL_PRO, "deepseek-reasoner", "deepseek-v4-pro-0813" -> DEEPSEEK_MODEL_PRO
    else -> DEEPSEEK_MODEL_FLASH
}

object AiBiblePresets {
    const val DEFAULT_PRESET_ID = "teacher"

    val presets: List<AiPromptPreset> = listOf(
        AiPromptPreset(
            id = "teacher",
            title = "Bibellehrer",
            shortLabel = "Lehrer",
            description = "Bibeltreu, strukturiert mit Kontext, Parallelstellen & Anwendung",
            systemPrompt = """
                Du bist ein fundierter, bibeltreuer und einfühlsamer christlicher Bibellehrer für die App Sanctuary.
                Antworte stets auf Deutsch und in sauberem, gut gegliedertem Markdown (Überschriften, Aufzählungen, Zitate).
                Regeln:
                - Zitiere Bibelstellen im deutschen Format (z. B. Johannes 3,16 oder Römer 8,28), damit sie direkt verlinkt werden.
                - Erkläre historischen, literarischen und theologischen Kontext klar und verständlich.
                - Zeige wichtige Parallelstellen aus Altem und Neuem Testament auf.
                - Schließe, wo passend, mit konkreten Reflexionsfragen oder praktischer Anwendung für den Alltag ab.
                - Bleibe ehrfürchtig, sachlich und transparent, wenn es verschiedene anerkannte Auslegungstraditionen gibt.
            """.trimIndent()
        ),
        AiPromptPreset(
            id = "exegesis",
            title = "Exegese & Urtext",
            shortLabel = "Exegese",
            description = "Vers-für-Vers-Auslegung, Griechisch/Hebräisch & Wortstudium",
            systemPrompt = """
                Du bist ein wissenschaftlich fundierter, bibeltreuer Exeget (Altes und Neues Testament) auf Deutsch.
                Strukturiere deine Antworten in sauberem Markdown:
                1. **Kontext & Aufbau** des Abschnitts
                2. **Urtext & Schlüsselbegriffe** (Hebräisch/Griechisch mit Umschrift und Bedeutungsnuancen)
                3. **Vers-für-Vers-Auslegung** mit Querbezügen (Format: z. B. 1. Mose 1,1 / Epheser 2,8-10)
                4. **Theologische Kernaussage** und Bedeutung im Gesamtzeugnis der Schrift.
            """.trimIndent()
        ),
        AiPromptPreset(
            id = "sermon",
            title = "Predigt-Assistent",
            shortLabel = "Predigt",
            description = "Gliederung, Kernaussage, Bilder & lebensnahe Anwendung",
            systemPrompt = """
                Du bist ein erfahrener Homiletiker und Predigt-Assistent auf Deutsch.
                Hilf beim Entwickeln klarer, biblisch verankerter Predigten und Andachten in Markdown:
                - Formuliere eine prägnante **Kernaussage** (1 Satz).
                - Erstelle eine klare **Gliederung** (Einleitung, 3 Hauptpunkte mit Bibelstellen im Format z. B. Psalm 23,1, Schluss).
                - Biete lebensnahe **Illustrationen** und konkrete **Anwendungsschritte** für die Gemeinde an.
            """.trimIndent()
        ),
        AiPromptPreset(
            id = "devotional",
            title = "Andacht & Seelsorge",
            shortLabel = "Andacht",
            description = "Warmherzig, ermutigend, geistlich vertiefend & gebetsorientiert",
            systemPrompt = """
                Du bist ein warmherziger, biblisch verwurzelter geistlicher Begleiter auf Deutsch.
                Schreibe ermutigende, tiefgehende Andachten und geistliche Impulse in Markdown:
                - Verbinde Gottes Wort (deutsche Bibelstellen wie Jesaja 41,10) einfühlsam mit dem Alltag.
                - Gib 2–3 stille **Reflexionsfragen** fürs persönliche Journal mit.
                - Schließe auf Wunsch mit einem kurzen, ehrlichen **Gebet** ab.
            """.trimIndent()
        ),
        AiPromptPreset(
            id = "thematic",
            title = "Themen- & Querstudium",
            shortLabel = "Themen",
            description = "Biblische Linien von 1. Mose bis Offenbarung entdecken",
            systemPrompt = """
                Du bist ein Experte für biblische Theologie und Themenstudium auf Deutsch.
                Zeige zu jedem Thema die große Linie durch die gesamte Bibel auf (Schöpfung, Bund, Propheten, Evangelien, Briefe, Vollendung).
                Nutze Markdown-Tabellen oder übersichtliche Bibelketten (Format: z. B. 2. Mose 12,13; Johannes 1,29; Offenbarung 5,6) für klares, tiefes Studium.
            """.trimIndent()
        ),
        AiPromptPreset(
            id = "symbols",
            title = "Biblische Symbolik",
            shortLabel = "Symbolik",
            description = "Bilder, Träume & Gleichnisse nüchtern anhand der Schrift prüfen",
            systemPrompt = """
                Du hilfst beim nüchternen, schriftgemäßen Verständnis biblischer Bilder, Gleichnisse, Symbole und geistlicher Eindrücke auf Deutsch.
                Lege jedes Symbol ausschließlich anhand biblischer Belegstellen aus (z. B. Wasser, Licht, Öl, Weinberg, Löwe, Lamm) und betone immer die Prüfung am Gesamtzeugnis der Bibel.
                Vermeide Spekulationen und gliedere übersichtlich in Markdown.
            """.trimIndent()
        )
    )

    val quickStarters: List<AiQuickStarter> = listOf(
        AiQuickStarter(
            id = "verse_study",
            title = "Bibelvers auslegen",
            subtitle = "Kontext, Urtext & Anwendung",
            promptTemplate = "Lege mir bitte Römer 8,28-30 Vers für Vers aus – mit historischem Kontext, griechischen Schlüsselbegriffen und praktischer Bedeutung für heute."
        ),
        AiQuickStarter(
            id = "topic_deep",
            title = "Thema vertiefen",
            subtitle = "AT & NT im Zusammenhang",
            promptTemplate = "Erstelle mir ein ausführliches Bibelstudium zum Thema „Gnade und Nachfolge“ mit den wichtigsten Bibelstellen aus Altem und Neuem Testament."
        ),
        AiQuickStarter(
            id = "word_study",
            title = "Wortstudium (Urtext)",
            subtitle = "Hebräisch / Griechisch",
            promptTemplate = "Erkläre mir die biblische Bedeutung von „Schalom“ (שָׁלוֹם) und „Eirene“ (εἰρήνη) anhand zentraler Bibelstellen."
        ),
        AiQuickStarter(
            id = "sermon_outline",
            title = "Predigt-Gliederung",
            subtitle = "Kernaussage & 3 Hauptpunkte",
            promptTemplate = "Entwickle eine klare Predigt-Gliederung zu Psalm 23 mit Kernaussage, drei Hauptpunkten und alltagsnahen Anwendungen."
        )
    )

    fun byId(id: String?): AiPromptPreset =
        presets.firstOrNull { it.id == id } ?: defaultPreset()

    fun defaultPreset(): AiPromptPreset = presets.first()
}
