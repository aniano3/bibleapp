package com.example.widget

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.widgetPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sanctuary_widget_prefs"
)

enum class SanctuaryWidgetKind(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultSizeHint: String
) {
    VERSE(
        id = "verse",
        title = "Bibelvers & Tagesimpuls",
        subtitle = "Tagesvers, Zufallsverse oder gemerkte Bibelstellen direkt aus deiner Offline-Bibel",
        defaultSizeHint = "4×2"
    ),
    QUICK_CAPTURE(
        id = "quick_capture",
        title = "Schnellnotiz & Bereiche",
        subtitle = "Blitzschnell Träume, Eindrücke, Gesichte, Predigten oder Notizen erfassen",
        defaultSizeHint = "4×1"
    ),
    LIBRARY(
        id = "library",
        title = "Zuletzt & Angeheftet",
        subtitle = "Direkt an der letzten Leseposition weiterlesen oder angeheftete Einträge öffnen",
        defaultSizeHint = "4×3"
    );

    companion object {
        fun fromId(id: String?): SanctuaryWidgetKind =
            entries.firstOrNull { it.id == id } ?: VERSE
    }
}

enum class WidgetThemeChoice(val id: String, val label: String) {
    FOLLOW_APP("follow_app", "App-Design"),
    SYSTEM("system", "System (Tag/Nacht)"),
    LIGHT("light", "Hell"),
    SEPIA("sepia", "Sepia"),
    DARK("dark", "Dunkel");

    companion object {
        fun fromId(id: String?): WidgetThemeChoice =
            entries.firstOrNull { it.id == id } ?: FOLLOW_APP
    }
}

enum class WidgetFontStyle(val id: String, val label: String) {
    SERIF("serif", "Serif (Buch)"),
    SANS("sans", "Sans (Modern)");

    companion object {
        fun fromId(id: String?): WidgetFontStyle =
            entries.firstOrNull { it.id == id } ?: SERIF
    }
}

enum class WidgetCornerStyle(
    val id: String,
    val label: String,
    val radiusDp: Int
) {
    COMPACT("compact", "Dezent (14dp)", 14),
    ROUNDED("rounded", "Standard (22dp)", 22),
    PILL("pill", "Weich (28dp)", 28);

    companion object {
        fun fromId(id: String?): WidgetCornerStyle =
            entries.firstOrNull { it.id == id } ?: ROUNDED
    }
}

enum class VerseWidgetSource(val id: String, val label: String) {
    DAILY_ALL("daily_all", "Tagesvers (Ganze Bibel)"),
    RANDOM_ALL("random_all", "Zufallsvers (Ganze Bibel)"),
    RANDOM_FAMILIAR("random_familiar", "Vertraute Bücher"),
    RANDOM_AT("random_at", "Altes Testament"),
    RANDOM_NT("random_nt", "Neues Testament"),
    SAVED_ONLY("saved_only", "Bibleraten-Merkliste");

    companion object {
        fun fromId(id: String?): VerseWidgetSource =
            entries.firstOrNull { it.id == id } ?: DAILY_ALL
    }
}

enum class WidgetVerseLength(
    val id: String,
    val label: String,
    val maxVerses: Int
) {
    SINGLE("single", "1 Vers", 1),
    SHORT_SECTION("short", "Kurz (2–3)", 3),
    LONG_SECTION("long", "Lang (4–6)", 6);

    companion object {
        fun fromId(id: String?): WidgetVerseLength =
            entries.firstOrNull { it.id == id } ?: SINGLE
    }
}

enum class QuickWidgetPreset(val id: String, val label: String) {
    ALL("all", "Gemischt (Alle Wichtigsten)"),
    SPIRITUAL("spiritual", "Erfassung (Traum, Eindruck, Gesicht, Predigt)"),
    STUDY("study", "Studium (Notiz, Bibel, Bibleraten, Merker)");

    companion object {
        fun fromId(id: String?): QuickWidgetPreset =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

enum class LibraryWidgetFilter(val id: String, val label: String) {
    RECENT_READ("recent_read", "Zuletzt gelesen"),
    PINNED("pinned", "Angeheftete (★)"),
    LATEST("latest", "Neueste Einträge"),
    EBOOKS("ebooks", "Nur eBooks"),
    SERMONS("sermons", "Nur Predigten"),
    DREAMS("dreams", "Träume & Gesichte");

    companion object {
        fun fromId(id: String?): LibraryWidgetFilter =
            entries.firstOrNull { it.id == id } ?: RECENT_READ
    }
}

@Immutable
data class SanctuaryWidgetConfig(
    val kind: SanctuaryWidgetKind = SanctuaryWidgetKind.VERSE,
    val themeChoice: WidgetThemeChoice = WidgetThemeChoice.FOLLOW_APP,
    val backgroundOpacity: Float = 0.84f,
    val fontSizeSp: Int = 15,
    val fontStyle: WidgetFontStyle = WidgetFontStyle.SERIF,
    val cornerStyle: WidgetCornerStyle = WidgetCornerStyle.ROUNDED,
    val showGlassBorder: Boolean = false,
    val showHeader: Boolean = true,
    val showActions: Boolean = true,
    val showMetadata: Boolean = true,
    val centerAlignVerse: Boolean = false,
    val verseSource: VerseWidgetSource = VerseWidgetSource.DAILY_ALL,
    val verseLength: WidgetVerseLength = WidgetVerseLength.SINGLE,
    val translationOverride: String = "",
    val showVerseNumbers: Boolean = true,
    val quickPreset: QuickWidgetPreset = QuickWidgetPreset.ALL,
    val quickShowLabels: Boolean = true,
    val libraryFilter: LibraryWidgetFilter = LibraryWidgetFilter.RECENT_READ,
    val libraryMaxItems: Int = 6,
    val cachedVerseRefLabel: String = "",
    val cachedVerseBook: String = "",
    val cachedVerseChapter: Int = 0,
    val cachedVerseNumber: Int = 0,
    val cachedVerseText: String = "",
    val cachedVerseDayKey: String = "",
    val cachedVerseTranslation: String = "",
    val cachedVerseLengthId: String = "",
    val cachedShowVerseNumbers: Boolean = true
) {
    fun normalized(): SanctuaryWidgetConfig = copy(
        backgroundOpacity = backgroundOpacity.coerceIn(0f, 1f),
        fontSizeSp = fontSizeSp.coerceIn(10, 24),
        libraryMaxItems = libraryMaxItems.coerceIn(3, 12)
    )

    companion object {
        fun defaultFor(kind: SanctuaryWidgetKind): SanctuaryWidgetConfig = when (kind) {
            SanctuaryWidgetKind.VERSE -> SanctuaryWidgetConfig(
                kind = kind,
                fontSizeSp = 15,
                fontStyle = WidgetFontStyle.SERIF,
                backgroundOpacity = 0.84f
            )
            SanctuaryWidgetKind.QUICK_CAPTURE -> SanctuaryWidgetConfig(
                kind = kind,
                fontSizeSp = 12,
                fontStyle = WidgetFontStyle.SANS,
                backgroundOpacity = 0.84f
            )
            SanctuaryWidgetKind.LIBRARY -> SanctuaryWidgetConfig(
                kind = kind,
                fontSizeSp = 14,
                fontStyle = WidgetFontStyle.SANS,
                backgroundOpacity = 0.86f
            )
        }
    }
}

object WidgetConfigCodec {
    fun encode(cfg: SanctuaryWidgetConfig): String = JSONObject().apply {
        val n = cfg.normalized()
        put("kind", n.kind.id)
        put("themeChoice", n.themeChoice.id)
        put("backgroundOpacity", n.backgroundOpacity.toDouble())
        put("fontSizeSp", n.fontSizeSp)
        put("fontStyle", n.fontStyle.id)
        put("cornerStyle", n.cornerStyle.id)
        put("showGlassBorder", n.showGlassBorder)
        put("showHeader", n.showHeader)
        put("showActions", n.showActions)
        put("showMetadata", n.showMetadata)
        put("centerAlignVerse", n.centerAlignVerse)
        put("verseSource", n.verseSource.id)
        put("verseLength", n.verseLength.id)
        if (n.translationOverride.isNotBlank()) put("translationOverride", n.translationOverride)
        put("showVerseNumbers", n.showVerseNumbers)
        put("quickPreset", n.quickPreset.id)
        put("quickShowLabels", n.quickShowLabels)
        put("libraryFilter", n.libraryFilter.id)
        put("libraryMaxItems", n.libraryMaxItems)
        if (n.cachedVerseRefLabel.isNotBlank()) put("cachedVerseRefLabel", n.cachedVerseRefLabel)
        if (n.cachedVerseBook.isNotBlank()) put("cachedVerseBook", n.cachedVerseBook)
        if (n.cachedVerseChapter > 0) put("cachedVerseChapter", n.cachedVerseChapter)
        if (n.cachedVerseNumber > 0) put("cachedVerseNumber", n.cachedVerseNumber)
        if (n.cachedVerseText.isNotBlank()) put("cachedVerseText", n.cachedVerseText)
        if (n.cachedVerseDayKey.isNotBlank()) put("cachedVerseDayKey", n.cachedVerseDayKey)
        if (n.cachedVerseTranslation.isNotBlank()) put("cachedVerseTranslation", n.cachedVerseTranslation)
        if (n.cachedVerseLengthId.isNotBlank()) put("cachedVerseLengthId", n.cachedVerseLengthId)
        put("cachedShowVerseNumbers", n.cachedShowVerseNumbers)
    }.toString()

    fun decode(raw: String?, fallbackKind: SanctuaryWidgetKind): SanctuaryWidgetConfig {
        val base = SanctuaryWidgetConfig.defaultFor(fallbackKind)
        if (raw.isNullOrBlank()) return base
        return runCatching {
            val o = JSONObject(raw)
            val resolvedKind = if (o.has("kind")) SanctuaryWidgetKind.fromId(o.optString("kind")) else fallbackKind
            SanctuaryWidgetConfig(
                kind = resolvedKind,
                themeChoice = WidgetThemeChoice.fromId(o.optString("themeChoice", base.themeChoice.id)),
                backgroundOpacity = o.optDouble("backgroundOpacity", base.backgroundOpacity.toDouble()).toFloat(),
                fontSizeSp = o.optInt("fontSizeSp", base.fontSizeSp),
                fontStyle = WidgetFontStyle.fromId(o.optString("fontStyle", base.fontStyle.id)),
                cornerStyle = WidgetCornerStyle.fromId(o.optString("cornerStyle", base.cornerStyle.id)),
                showGlassBorder = o.optBoolean("showGlassBorder", base.showGlassBorder),
                showHeader = o.optBoolean("showHeader", base.showHeader),
                showActions = o.optBoolean("showActions", base.showActions),
                showMetadata = o.optBoolean("showMetadata", base.showMetadata),
                centerAlignVerse = o.optBoolean("centerAlignVerse", base.centerAlignVerse),
                verseSource = VerseWidgetSource.fromId(o.optString("verseSource", base.verseSource.id)),
                verseLength = WidgetVerseLength.fromId(o.optString("verseLength", base.verseLength.id)),
                translationOverride = o.optString("translationOverride", ""),
                showVerseNumbers = o.optBoolean("showVerseNumbers", base.showVerseNumbers),
                quickPreset = QuickWidgetPreset.fromId(o.optString("quickPreset", base.quickPreset.id)),
                quickShowLabels = o.optBoolean("quickShowLabels", base.quickShowLabels),
                libraryFilter = LibraryWidgetFilter.fromId(o.optString("libraryFilter", base.libraryFilter.id)),
                libraryMaxItems = o.optInt("libraryMaxItems", base.libraryMaxItems),
                cachedVerseRefLabel = o.optString("cachedVerseRefLabel", ""),
                cachedVerseBook = o.optString("cachedVerseBook", ""),
                cachedVerseChapter = o.optInt("cachedVerseChapter", 0),
                cachedVerseNumber = o.optInt("cachedVerseNumber", 0),
                cachedVerseText = o.optString("cachedVerseText", ""),
                cachedVerseDayKey = o.optString("cachedVerseDayKey", ""),
                cachedVerseTranslation = o.optString("cachedVerseTranslation", ""),
                cachedVerseLengthId = o.optString("cachedVerseLengthId", ""),
                cachedShowVerseNumbers = o.optBoolean("cachedShowVerseNumbers", true)
            ).normalized()
        }.getOrElse { base }
    }
}

class SanctuaryWidgetPrefsStore(private val context: Context) {

    private val ds get() = context.applicationContext.widgetPrefsDataStore

    private fun instanceKey(appWidgetId: Int) = stringPreferencesKey("widget_cfg_$appWidgetId")
    private fun templateKey(kind: SanctuaryWidgetKind) = stringPreferencesKey("widget_template_${kind.id}")
    private val versionKey = longPreferencesKey("widget_revision_ts")

    suspend fun loadDefaultTemplate(kind: SanctuaryWidgetKind): SanctuaryWidgetConfig {
        val prefs = ds.data.first()
        return WidgetConfigCodec.decode(prefs[templateKey(kind)], kind)
    }

    suspend fun saveDefaultTemplate(kind: SanctuaryWidgetKind, config: SanctuaryWidgetConfig) {
        val clean = config.copy(kind = kind).normalized()
        val encoded = WidgetConfigCodec.encode(clean)
        ds.edit { prefs ->
            if (prefs[templateKey(kind)] == encoded) return@edit
            prefs[templateKey(kind)] = encoded
            prefs[versionKey] = System.currentTimeMillis()
        }
    }

    suspend fun loadConfig(appWidgetId: Int, kind: SanctuaryWidgetKind): SanctuaryWidgetConfig {
        val prefs = ds.data.first()
        val instanceRaw = prefs[instanceKey(appWidgetId)]
        return if (!instanceRaw.isNullOrBlank()) {
            WidgetConfigCodec.decode(instanceRaw, kind).copy(kind = kind)
        } else {
            WidgetConfigCodec.decode(prefs[templateKey(kind)], kind).copy(kind = kind)
        }
    }

    suspend fun saveConfig(appWidgetId: Int, kind: SanctuaryWidgetKind, config: SanctuaryWidgetConfig) {
        val clean = config.copy(kind = kind).normalized()
        val encoded = WidgetConfigCodec.encode(clean)
        ds.edit { prefs ->
            if (prefs[instanceKey(appWidgetId)] == encoded) return@edit
            prefs[instanceKey(appWidgetId)] = encoded
            prefs[versionKey] = System.currentTimeMillis()
        }
    }

    suspend fun deleteConfigs(appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        ds.edit { prefs ->
            var removedAny = false
            appWidgetIds.forEach { id ->
                val key = instanceKey(id)
                if (prefs.contains(key)) {
                    prefs.remove(key)
                    removedAny = true
                }
            }
            if (removedAny) {
                prefs[versionKey] = System.currentTimeMillis()
            }
        }
    }

    fun observeRevision(): Flow<Long> = ds.data.map { it[versionKey] ?: 0L }
}
