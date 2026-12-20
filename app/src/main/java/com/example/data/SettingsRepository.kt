package com.example.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.AiBiblePresets
import com.example.ai.AiTeacherFileCodec
import com.example.ai.AiTeacherFileFormat
import com.example.ai.AiTeacherSettings
import com.example.ai.CustomAiTeacher
import com.example.ai.normalizeDeepSeekModel
import com.example.ai.sanitizeAiTeacherFileBase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

private val Context.sanctuaryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sanctuary_prefs"
)

data class FolderSyncConfig(
    val treeUri: String = "",
    val folderLabel: String = "",
    val enabled: Boolean = false,
    val bidirectional: Boolean = true,
    val lastSyncedAt: Long = 0L,
    val lastSummary: String = ""
) {
    val isConfigured: Boolean get() = treeUri.isNotBlank()
}

data class BibleSyncMeta(
    val translation: String = "",
    val passageCount: Int = 0,
    val hash: String = "",
    val updatedAt: Long = 0L
)

@androidx.compose.runtime.Immutable
data class BibleReaderPosition(
    val bookName: String = "Johannes",
    val chapter: Int = 1,
    val verse: Int = 1,
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0,
    val selectedVerse: Int? = null,
    val secondaryModuleFile: String? = null,
    val paragraphModeAtSave: Boolean = false
)

object DisplaySettingsCodec {

    fun encodeDisplaySettingsJson(s: DisplaySettings): JSONObject = JSONObject().apply {
        put("themeMode", s.themeMode.id)
        put("appZoom", DisplaySettings.snapAppZoom(s.appZoom).toDouble())
        put("scale", s.scale.toDouble())
        put("lineHeight", s.lineHeight.toDouble())
        put("stackGapDp", s.stackGapDp)
        put("glassEnabled", s.glassEnabled)
        put("editorGrow", s.editorGrow)
        put("activeTranslation", s.activeTranslation)
        put("readingFont", s.readingFont.id)
        if (!s.customFontId.isNullOrBlank()) put("customFontId", s.customFontId)
        val cfArr = JSONArray()
        s.customFonts.forEach { cf ->
            cfArr.put(JSONObject().apply {
                put("id", cf.id)
                put("name", cf.name)
                put("fileName", cf.fileName)
            })
        }
        put("customFonts", cfArr)
        put("readingMode", s.readingMode.id)
        put("libraryView", s.libraryView.id)
        val pvObj = JSONObject()
        s.pageViewModes.forEach { (k, v) -> if (k.isNotBlank()) pvObj.put(k, v.id) }
        put("pageViewModes", pvObj)
        put("chapterSplitLevel", s.chapterSplitLevel)
        put("justifyText", s.justifyText)
        put("textWidthLevel", s.textWidthLevel)
        put("keepLineBreaks", s.keepLineBreaks)
        put("bibleParagraphMode", s.bibleParagraphMode)
        put("showStrongsInBible", s.showStrongsInBible)
        put("strongsChoiceMade", s.strongsChoiceMade)
    }

    fun decodeDisplaySettingsJson(o: JSONObject): DisplaySettings {
        val customFonts = mutableListOf<CustomFontItem>()
        val cfArr = o.optJSONArray("customFonts")
        if (cfArr != null) {
            for (i in 0 until cfArr.length()) {
                val itemObj = cfArr.optJSONObject(i) ?: continue
                val id = itemObj.optString("id", "").trim()
                val name = itemObj.optString("name", "").trim()
                val fileName = itemObj.optString("fileName", "").trim()
                if (id.isNotEmpty() && name.isNotEmpty() && fileName.isNotEmpty()) {
                    customFonts.add(CustomFontItem(id = id, name = name, fileName = fileName))
                }
            }
        }
        val pvMap = LinkedHashMap<String, LibraryViewMode>()
        val pvObj = o.optJSONObject("pageViewModes")
        if (pvObj != null) {
            val keys = pvObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = pvObj.optString(k, "")
                if (k.isNotBlank() && v.isNotBlank()) {
                    pvMap[k] = LibraryViewMode.fromId(v)
                }
            }
        }
        val rawCustomId = o.optString("customFontId", "").trim().ifBlank { null }
        val validCustomId = rawCustomId?.takeIf { id -> customFonts.any { it.id == id } }
        return DisplaySettings(
            themeMode = ThemeMode.fromId(o.optString("themeMode", "light")),
            appZoom = DisplaySettings.snapAppZoom(o.optDouble("appZoom", 1.0).toFloat()),
            scale = o.optDouble("scale", 1.0).toFloat().coerceIn(0.85f, 1.35f),
            lineHeight = o.optDouble("lineHeight", 1.68).toFloat().coerceIn(1.1f, 2.5f),
            stackGapDp = o.optInt("stackGapDp", 6).coerceIn(0, 32),
            glassEnabled = o.optBoolean("glassEnabled", true),
            editorGrow = o.optBoolean("editorGrow", false),
            activeTranslation = o.optString("activeTranslation", "").trim(),
            readingFont = ReadingFont.fromId(o.optString("readingFont", "serif")),
            customFontId = validCustomId,
            customFonts = customFonts,
            readingMode = ReadingMode.fromId(o.optString("readingMode", "scroll")),
            libraryView = LibraryViewMode.fromId(o.optString("libraryView", "list")),
            pageViewModes = pvMap,
            chapterSplitLevel = o.optInt("chapterSplitLevel", 0).coerceIn(0, 6),
            justifyText = o.optBoolean("justifyText", false),
            textWidthLevel = o.optInt("textWidthLevel", 1).coerceIn(0, 2),
            keepLineBreaks = o.optBoolean("keepLineBreaks", false),
            bibleParagraphMode = o.optBoolean("bibleParagraphMode", false),
            showStrongsInBible = o.optBoolean("showStrongsInBible", true),
            strongsChoiceMade = o.optBoolean("strongsChoiceMade", false)
        )
    }

    fun encodeCustomTeachersJson(list: List<CustomAiTeacher>): JSONArray = JSONArray().apply {
        list.forEach { t ->
            put(JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("systemPrompt", t.systemPrompt)
                if (t.description.isNotBlank()) put("description", t.description)
                put("fileFormat", t.fileFormat.ext)
                put("fileName", t.resolvedFileName())
                put("updatedAt", t.updatedAt)
            })
        }
    }

    fun decodeCustomTeachersJson(arr: JSONArray?): List<CustomAiTeacher> {
        if (arr == null) return emptyList()
        val out = ArrayList<CustomAiTeacher>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").trim()
            val name = obj.optString("name", "").trim()
            val prompt = obj.optString("systemPrompt", "").trim()
            if (id.isNotEmpty() && name.isNotEmpty() && prompt.isNotEmpty()) {
                val fmt = AiTeacherFileFormat.fromExt(obj.optString("fileFormat", "md"))
                val rawFileName = obj.optString("fileName", "").trim()
                out.add(
                    CustomAiTeacher(
                        id = id,
                        name = name,
                        systemPrompt = prompt,
                        description = obj.optString("description", "").trim(),
                        fileFormat = fmt,
                        fileName = rawFileName,
                        updatedAt = obj.optLong("updatedAt", 0L)
                    )
                )
            }
        }
        return out
    }

    fun encodeAiSettingsJson(s: AiTeacherSettings): JSONObject = JSONObject().apply {
        put("presetId", s.presetId)
        put("customSystemPrompt", s.customSystemPrompt)
        put("model", s.model)
        put("thinkingEnabled", s.thinkingEnabled)
        put("temperature", s.temperature.toDouble())
        put("updatedAt", s.updatedAt)
        val promptsObj = JSONObject()
        s.customPromptsByPreset.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) promptsObj.put(k, v)
        }
        put("customPromptsByPreset", promptsObj)
        put("customTeachers", encodeCustomTeachersJson(s.customTeachers))
    }

    fun decodeAiSettingsJson(o: JSONObject?): AiTeacherSettings? {
        if (o == null) return null
        val updatedAt = o.optLong("updatedAt", 0L)
        if (updatedAt <= 0L) return null
        val promptsMap = LinkedHashMap<String, String>()
        val promptsObj = o.optJSONObject("customPromptsByPreset")
        if (promptsObj != null) {
            val keys = promptsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = promptsObj.optString(k, "").trim()
                if (k.isNotBlank() && v.isNotEmpty()) {
                    promptsMap[k] = v
                }
            }
        }
        val customTeachers = decodeCustomTeachersJson(o.optJSONArray("customTeachers"))
        return AiTeacherSettings(
            presetId = o.optString("presetId", "teacher"),
            customSystemPrompt = o.optString("customSystemPrompt", ""),
            model = normalizeDeepSeekModel(o.optString("model", "")),
            thinkingEnabled = o.optBoolean("thinkingEnabled", true),
            temperature = o.optDouble("temperature", 0.6).toFloat().coerceIn(0.0f, 1.5f),
            updatedAt = updatedAt,
            customPromptsByPreset = promptsMap,
            customTeachers = customTeachers
        )
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val IS_DARK = booleanPreferencesKey("is_dark")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_ZOOM = floatPreferencesKey("app_zoom")
        val SCALE = floatPreferencesKey("ui_scale")
        val LINE_HEIGHT = floatPreferencesKey("line_height")
        val STACK_GAP_DP = intPreferencesKey("stack_gap_dp")
        val GLASS_ENABLED = booleanPreferencesKey("glass_enabled")
        val EDITOR_GROW = booleanPreferencesKey("editor_grow")
        val ACTIVE_TRANSLATION = stringPreferencesKey("active_translation")
        val READING_FONT = stringPreferencesKey("reading_font")
        val CUSTOM_FONT_ID = stringPreferencesKey("custom_font_id")
        val CUSTOM_FONTS_JSON = stringPreferencesKey("custom_fonts_json")
        val READING_MODE = stringPreferencesKey("reading_mode")
        val LIBRARY_VIEW = stringPreferencesKey("library_view")
        val PAGE_VIEW_MODES_JSON = stringPreferencesKey("page_view_modes_json")
        val CHAPTER_SPLIT_LEVEL = intPreferencesKey("chapter_split_level")
        val JUSTIFY_TEXT = booleanPreferencesKey("justify_text")
        val TEXT_WIDTH_LEVEL = intPreferencesKey("text_width_level")
        val KEEP_LINE_BREAKS = booleanPreferencesKey("keep_line_breaks")
        val BIBLE_PARAGRAPH_MODE = booleanPreferencesKey("bible_paragraph_mode")
        val SHOW_STRONGS_IN_BIBLE = booleanPreferencesKey("show_strongs_in_bible")
        val STRONGS_CHOICE_MADE = booleanPreferencesKey("strongs_choice_made")
        val DISPLAY_UPDATED_AT = longPreferencesKey("display_updated_at")
        val SEEDED = booleanPreferencesKey("initial_seeded")
        val BIBLE_TRANSLATION = stringPreferencesKey("bible_translation")
        val BIBLE_COUNT = intPreferencesKey("bible_count")
        val BIBLE_HASH = stringPreferencesKey("bible_hash")
        val BIBLE_UPDATED_AT = longPreferencesKey("bible_updated_at")
        val LAST_SYNCED_UID = stringPreferencesKey("last_synced_uid")
        val PREFER_LOCAL_WITHOUT_SIGNIN = booleanPreferencesKey("prefer_local_without_signin")
        val AI_PRESET_ID = stringPreferencesKey("ai_preset_id")
        val AI_SYSTEM_PROMPT = stringPreferencesKey("ai_system_prompt")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_THINKING_ENABLED = booleanPreferencesKey("ai_thinking_enabled")
        val AI_TEMPERATURE = floatPreferencesKey("ai_temperature")
        val AI_UPDATED_AT = longPreferencesKey("ai_updated_at")
        val AI_CUSTOM_PROMPTS_JSON = stringPreferencesKey("ai_custom_prompts_json")
        val AI_CUSTOM_TEACHERS_JSON = stringPreferencesKey("ai_custom_teachers_json")
        val FOLDER_SYNC_URI = stringPreferencesKey("folder_sync_uri")
        val FOLDER_SYNC_LABEL = stringPreferencesKey("folder_sync_label")
        val FOLDER_SYNC_ENABLED = booleanPreferencesKey("folder_sync_enabled")
        val FOLDER_SYNC_BIDIRECTIONAL = booleanPreferencesKey("folder_sync_bidirectional")
        val FOLDER_SYNC_LAST_AT = longPreferencesKey("folder_sync_last_at")
        val FOLDER_SYNC_LAST_SUMMARY = stringPreferencesKey("folder_sync_last_summary")
        val BIBLE_EXPLORER_JSON = stringPreferencesKey("bible_explorer_state_json")
        val BIBLE_EXPLORER_UPDATED_AT = longPreferencesKey("bible_explorer_updated_at")
        val BIBLE_READER_POSITION_JSON = stringPreferencesKey("bible_reader_position_json")
    }

    private val biblePosPrefs by lazy {
        context.getSharedPreferences("sanctuary_bible_pos", Context.MODE_PRIVATE)
    }

    private fun encodeBibleReaderPosition(pos: BibleReaderPosition): String = JSONObject().apply {
        put("bookName", pos.bookName.ifBlank { "Johannes" })
        put("chapter", pos.chapter.coerceAtLeast(1))
        put("verse", pos.verse.coerceAtLeast(1))
        put("scrollIndex", pos.scrollIndex.coerceAtLeast(0))
        put("scrollOffset", pos.scrollOffset.coerceAtLeast(0))
        if (pos.selectedVerse != null && pos.selectedVerse > 0) {
            put("selectedVerse", pos.selectedVerse)
        }
        if (!pos.secondaryModuleFile.isNullOrBlank()) {
            put("secondaryModuleFile", pos.secondaryModuleFile)
        }
        put("paragraphModeAtSave", pos.paragraphModeAtSave)
    }.toString()

    private fun decodeBibleReaderPosition(raw: String?): BibleReaderPosition? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val book = o.optString("bookName", "").trim().ifBlank { "Johannes" }
            val chapter = o.optInt("chapter", 1).coerceAtLeast(1)
            val verse = o.optInt("verse", 1).coerceAtLeast(1)
            val scrollIdx = o.optInt("scrollIndex", 0).coerceAtLeast(0)
            val scrollOff = o.optInt("scrollOffset", 0).coerceAtLeast(0)
            val selVerse = if (o.has("selectedVerse")) o.optInt("selectedVerse", 0).takeIf { it > 0 } else null
            val secMod = o.optString("secondaryModuleFile", "").trim().ifBlank { null }
            val paraMode = o.optBoolean("paragraphModeAtSave", false)
            BibleReaderPosition(
                bookName = book,
                chapter = chapter,
                verse = verse,
                scrollIndex = scrollIdx,
                scrollOffset = scrollOff,
                selectedVerse = selVerse,
                secondaryModuleFile = secMod,
                paragraphModeAtSave = paraMode
            )
        }.getOrNull()
    }

    /** Instant synchronous read for zero-flash restoration on cold start and re-entry. */
    fun getLastBiblePositionSync(): BibleReaderPosition {
        val fromSp = decodeBibleReaderPosition(biblePosPrefs.getString("pos_json", null))
        return fromSp ?: BibleReaderPosition()
    }

    fun saveLastBiblePositionSync(pos: BibleReaderPosition) {
        val json = encodeBibleReaderPosition(pos)
        biblePosPrefs.edit().putString("pos_json", json).apply()
    }

    suspend fun getLastBiblePositionOnce(): BibleReaderPosition {
        decodeBibleReaderPosition(biblePosPrefs.getString("pos_json", null))?.let { return it }
        val raw = runCatching { context.sanctuaryDataStore.data.first()[Keys.BIBLE_READER_POSITION_JSON] }.getOrNull()
        val decoded = decodeBibleReaderPosition(raw) ?: BibleReaderPosition()
        saveLastBiblePositionSync(decoded)
        return decoded
    }

    suspend fun saveLastBiblePosition(pos: BibleReaderPosition) {
        val json = encodeBibleReaderPosition(pos)
        biblePosPrefs.edit().putString("pos_json", json).apply()
        runCatching {
            context.sanctuaryDataStore.edit { prefs ->
                prefs[Keys.BIBLE_READER_POSITION_JSON] = json
            }
        }
    }

    private fun readSettings(prefs: Preferences): DisplaySettings {
        val savedTheme = prefs[Keys.THEME_MODE]
        val themeMode = if (savedTheme != null) {
            ThemeMode.fromId(savedTheme)
        } else if (prefs[Keys.IS_DARK] == true) {
            ThemeMode.DARK
        } else {
            ThemeMode.LIGHT
        }
        val customFonts = decodeCustomFonts(prefs[Keys.CUSTOM_FONTS_JSON])
        val rawCustomId = prefs[Keys.CUSTOM_FONT_ID]?.takeIf { it.isNotBlank() }
        val validCustomId = rawCustomId?.takeIf { id -> customFonts.any { it.id == id } }
        return DisplaySettings(
            themeMode = themeMode,
            appZoom = DisplaySettings.snapAppZoom(prefs[Keys.APP_ZOOM] ?: 1.0f),
            scale = (prefs[Keys.SCALE] ?: 1.0f).coerceIn(0.85f, 1.35f),
            lineHeight = prefs[Keys.LINE_HEIGHT] ?: 1.68f,
            stackGapDp = prefs[Keys.STACK_GAP_DP] ?: 6,
            glassEnabled = prefs[Keys.GLASS_ENABLED] ?: true,
            editorGrow = prefs[Keys.EDITOR_GROW] ?: false,
            activeTranslation = prefs[Keys.ACTIVE_TRANSLATION] ?: "",
            readingFont = ReadingFont.fromId(prefs[Keys.READING_FONT]),
            customFontId = validCustomId,
            customFonts = customFonts,
            readingMode = ReadingMode.fromId(prefs[Keys.READING_MODE]),
            libraryView = LibraryViewMode.fromId(prefs[Keys.LIBRARY_VIEW]),
            pageViewModes = decodePageViewModes(prefs[Keys.PAGE_VIEW_MODES_JSON]),
            chapterSplitLevel = (prefs[Keys.CHAPTER_SPLIT_LEVEL] ?: 0).coerceIn(0, 6),
            justifyText = prefs[Keys.JUSTIFY_TEXT] ?: false,
            textWidthLevel = (prefs[Keys.TEXT_WIDTH_LEVEL] ?: 1).coerceIn(0, 2),
            keepLineBreaks = prefs[Keys.KEEP_LINE_BREAKS] ?: false,
            bibleParagraphMode = prefs[Keys.BIBLE_PARAGRAPH_MODE] ?: false,
            showStrongsInBible = prefs[Keys.SHOW_STRONGS_IN_BIBLE] ?: true,
            strongsChoiceMade = prefs[Keys.STRONGS_CHOICE_MADE] ?: false
        )
    }

    private fun decodeCustomFonts(rawJson: String?): List<CustomFontItem> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val name = obj.optString("name", "").trim()
                    val fileName = obj.optString("fileName", "").trim()
                    if (id.isNotEmpty() && name.isNotEmpty() && fileName.isNotEmpty()) {
                        add(CustomFontItem(id = id, name = name, fileName = fileName))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeCustomFonts(list: List<CustomFontItem>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("fileName", item.fileName)
                }
            )
        }
        return arr.toString()
    }

    private fun decodePageViewModes(rawJson: String?): Map<String, LibraryViewMode> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(rawJson)
            val out = LinkedHashMap<String, LibraryViewMode>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "")
                if (k.isNotBlank() && v.isNotBlank()) {
                    out[k] = LibraryViewMode.fromId(v)
                }
            }
            out
        }.getOrDefault(emptyMap())
    }

    private fun encodePageViewModes(map: Map<String, LibraryViewMode>): String {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            if (k.isNotBlank()) obj.put(k, v.id)
        }
        return obj.toString()
    }

    val displaySettingsFlow: Flow<DisplaySettings> = context.sanctuaryDataStore.data.map { prefs ->
        readSettings(prefs)
    }

    suspend fun getLastSyncedUidOnce(): String =
        context.sanctuaryDataStore.data.first()[Keys.LAST_SYNCED_UID].orEmpty()

    suspend fun setLastSyncedUid(uid: String) {
        context.sanctuaryDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNCED_UID] = uid
        }
    }

    val folderSyncConfigFlow: Flow<FolderSyncConfig> = context.sanctuaryDataStore.data.map { prefs ->
        FolderSyncConfig(
            treeUri = prefs[Keys.FOLDER_SYNC_URI] ?: "",
            folderLabel = prefs[Keys.FOLDER_SYNC_LABEL] ?: "",
            enabled = prefs[Keys.FOLDER_SYNC_ENABLED] ?: false,
            bidirectional = prefs[Keys.FOLDER_SYNC_BIDIRECTIONAL] ?: true,
            lastSyncedAt = prefs[Keys.FOLDER_SYNC_LAST_AT] ?: 0L,
            lastSummary = prefs[Keys.FOLDER_SYNC_LAST_SUMMARY] ?: ""
        )
    }

    private fun decodeCustomPromptsMap(rawJson: String?): Map<String, String> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(rawJson)
            val out = LinkedHashMap<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "").trim()
                if (k.isNotBlank() && v.isNotEmpty()) {
                    out[k] = v
                }
            }
            out
        }.getOrDefault(emptyMap())
    }

    private fun encodeCustomPromptsMap(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            val trimmed = v.trim()
            if (k.isNotBlank() && trimmed.isNotEmpty()) {
                obj.put(k, trimmed)
            }
        }
        return obj.toString()
    }

    private fun decodeCustomTeachers(rawJson: String?): List<CustomAiTeacher> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            DisplaySettingsCodec.decodeCustomTeachersJson(JSONArray(rawJson))
        }.getOrDefault(emptyList())
    }

    private fun encodeCustomTeachers(list: List<CustomAiTeacher>): String =
        DisplaySettingsCodec.encodeCustomTeachersJson(list).toString()

    private fun normalizeCustomTeachers(list: List<CustomAiTeacher>): List<CustomAiTeacher> {
        val usedFileNames = HashSet<String>()
        val seenIds = HashSet<String>()
        val out = ArrayList<CustomAiTeacher>(list.size)
        for (raw in list) {
            val id = raw.id.trim().ifBlank { "custom_${UUID.randomUUID().toString().take(8)}" }
            val name = raw.name.trim()
            val prompt = raw.systemPrompt.trim()
            if (name.isEmpty() || prompt.isEmpty() || !seenIds.add(id)) continue
            val ext = raw.fileFormat.ext
            val preferredFile = raw.resolvedFileName()
            val baseName = preferredFile.substringBeforeLast('.')
                .ifBlank { sanitizeAiTeacherFileBase(name) }
            var candidate = "$baseName.$ext"
            var suffix = 2
            while (!usedFileNames.add(candidate.lowercase())) {
                candidate = "${baseName}_$suffix.$ext"
                suffix++
            }
            out.add(
                raw.copy(
                    id = id,
                    name = name,
                    systemPrompt = prompt,
                    description = raw.description.trim(),
                    fileName = candidate
                )
            )
        }
        return out
    }

    fun getAiTeachersDir(): File =
        File(context.filesDir, "ai_teachers").apply { mkdirs() }

    suspend fun syncLocalAiTeacherFiles(teachers: List<CustomAiTeacher>) = withContext(Dispatchers.IO) {
        runCatching {
            val dir = getAiTeachersDir()
            val expectedNames = HashSet<String>()
            for (teacher in teachers) {
                val fileName = teacher.resolvedFileName()
                expectedNames.add(fileName.lowercase())
                val file = File(dir, fileName)
                val encoded = AiTeacherFileCodec.encode(teacher)
                val unchanged = file.exists() && runCatching {
                    file.readText(Charsets.UTF_8) == encoded
                }.getOrDefault(false)
                if (!unchanged) {
                    val tmp = File(dir, "$fileName.tmp")
                    tmp.writeText(encoded, Charsets.UTF_8)
                    if (file.exists()) file.delete()
                    if (!tmp.renameTo(file)) {
                        tmp.copyTo(file, overwrite = true)
                        tmp.delete()
                    }
                }
            }
            dir.listFiles()?.forEach { existing ->
                if (existing.isFile) {
                    val lower = existing.name.lowercase()
                    if ((lower.endsWith(".md") || lower.endsWith(".json")) && lower !in expectedNames) {
                        existing.delete()
                    }
                }
            }
        }
    }

    private fun readAiTeacherSettings(prefs: Preferences): AiTeacherSettings {
        val customTeachers = decodeCustomTeachers(prefs[Keys.AI_CUSTOM_TEACHERS_JSON])
        val presetId = prefs[Keys.AI_PRESET_ID] ?: AiBiblePresets.DEFAULT_PRESET_ID
        val storedMap = decodeCustomPromptsMap(prefs[Keys.AI_CUSTOM_PROMPTS_JSON]).toMutableMap()
        val legacyPrompt = prefs[Keys.AI_SYSTEM_PROMPT]?.trim().orEmpty()
        val activeCustomTeacher = customTeachers.firstOrNull { it.id == presetId }
        // Backwards-compatible migration: preserve any already customized built-in prompt under its active mode
        if (activeCustomTeacher == null &&
            storedMap[presetId].isNullOrBlank() &&
            legacyPrompt.isNotEmpty() &&
            legacyPrompt != AiBiblePresets.byId(presetId).systemPrompt.trim()
        ) {
            storedMap[presetId] = legacyPrompt
        }
        val activePrompt = activeCustomTeacher?.systemPrompt?.takeIf { it.isNotBlank() }
            ?: storedMap[presetId]?.takeIf { it.isNotBlank() }
            ?: legacyPrompt.takeIf { it.isNotBlank() }
            ?: AiBiblePresets.byId(presetId).systemPrompt
        return AiTeacherSettings(
            presetId = presetId,
            customSystemPrompt = activePrompt,
            model = normalizeDeepSeekModel(prefs[Keys.AI_MODEL]),
            thinkingEnabled = prefs[Keys.AI_THINKING_ENABLED] ?: true,
            temperature = (prefs[Keys.AI_TEMPERATURE] ?: 0.6f).coerceIn(0.0f, 1.5f),
            updatedAt = prefs[Keys.AI_UPDATED_AT] ?: 0L,
            customPromptsByPreset = storedMap,
            customTeachers = customTeachers
        )
    }

    val aiTeacherSettingsFlow: Flow<AiTeacherSettings> = context.sanctuaryDataStore.data.map { prefs ->
        readAiTeacherSettings(prefs)
    }

    suspend fun getAiTeacherSettingsOnce(): AiTeacherSettings =
        readAiTeacherSettings(context.sanctuaryDataStore.data.first())

    suspend fun updateAiTeacherSettings(
        bumpTimestamp: Boolean = true,
        transform: (AiTeacherSettings) -> AiTeacherSettings
    ): AiTeacherSettings {
        var saved = AiTeacherSettings()
        context.sanctuaryDataStore.edit { prefs ->
            val current = readAiTeacherSettings(prefs)
            val updated = transform(current)
            val cleanedTeachers = normalizeCustomTeachers(updated.customTeachers)
            val cleanedMap = updated.customPromptsByPreset
                .mapValues { it.value.trim() }
                .filterValues { it.isNotEmpty() }
            val currentNormalized = current.copy(
                model = normalizeDeepSeekModel(current.model),
                temperature = current.temperature.coerceIn(0.0f, 1.5f),
                customPromptsByPreset = current.customPromptsByPreset
                    .mapValues { it.value.trim() }
                    .filterValues { it.isNotEmpty() },
                customTeachers = normalizeCustomTeachers(current.customTeachers)
            )
            val updatedNoTs = updated.copy(
                model = normalizeDeepSeekModel(updated.model),
                temperature = updated.temperature.coerceIn(0.0f, 1.5f),
                updatedAt = current.updatedAt,
                customPromptsByPreset = cleanedMap,
                customTeachers = cleanedTeachers
            )
            if (updatedNoTs == currentNormalized && prefs.contains(Keys.AI_PRESET_ID)) {
                saved = current
                return@edit
            }
            val nextUpdatedAt = if (bumpTimestamp) {
                maxOf(System.currentTimeMillis(), current.updatedAt + 1L)
            } else {
                updated.updatedAt
            }
            val normalized = updatedNoTs.copy(updatedAt = nextUpdatedAt)
            prefs[Keys.AI_PRESET_ID] = normalized.presetId
            prefs[Keys.AI_SYSTEM_PROMPT] = normalized.customSystemPrompt
            prefs[Keys.AI_MODEL] = normalized.model
            prefs[Keys.AI_THINKING_ENABLED] = normalized.thinkingEnabled
            prefs[Keys.AI_TEMPERATURE] = normalized.temperature
            prefs[Keys.AI_UPDATED_AT] = normalized.updatedAt
            prefs[Keys.AI_CUSTOM_PROMPTS_JSON] = encodeCustomPromptsMap(normalized.customPromptsByPreset)
            prefs[Keys.AI_CUSTOM_TEACHERS_JSON] = encodeCustomTeachers(normalized.customTeachers)
            saved = normalized
        }
        syncLocalAiTeacherFiles(saved.customTeachers)
        return saved
    }

    suspend fun upsertCustomAiTeacher(
        teacher: CustomAiTeacher,
        selectAfter: Boolean = true,
        bumpTimestamp: Boolean = true
    ): Pair<AiTeacherSettings, CustomAiTeacher> {
        val now = System.currentTimeMillis()
        val desiredId = teacher.id.trim().ifBlank { "custom_${UUID.randomUUID().toString().take(8)}" }
        val stamped = teacher.copy(
            id = desiredId,
            name = teacher.name.trim(),
            systemPrompt = teacher.systemPrompt.trim(),
            description = teacher.description.trim(),
            updatedAt = if (teacher.updatedAt > 0L) teacher.updatedAt else now
        )
        val savedSettings = updateAiTeacherSettings(bumpTimestamp = bumpTimestamp) { current ->
            val existingIndex = current.customTeachers.indexOfFirst { it.id == desiredId }
            val nextList = if (existingIndex >= 0) {
                current.customTeachers.toMutableList().apply { set(existingIndex, stamped) }
            } else {
                current.customTeachers + stamped
            }
            if (selectAfter || current.presetId == desiredId) {
                current.copy(
                    presetId = desiredId,
                    customSystemPrompt = stamped.systemPrompt,
                    customTeachers = nextList
                )
            } else {
                current.copy(customTeachers = nextList)
            }
        }
        val resolved = savedSettings.customTeacherById(desiredId) ?: stamped
        return savedSettings to resolved
    }

    suspend fun deleteCustomAiTeacher(
        teacherId: String,
        bumpTimestamp: Boolean = true
    ): AiTeacherSettings = updateAiTeacherSettings(bumpTimestamp = bumpTimestamp) { current ->
        val remaining = current.customTeachers.filterNot { it.id == teacherId }
        if (current.presetId == teacherId) {
            val fallbackId = AiBiblePresets.DEFAULT_PRESET_ID
            current.copy(
                presetId = fallbackId,
                customSystemPrompt = current.promptForPreset(fallbackId),
                customTeachers = remaining
            )
        } else {
            current.copy(customTeachers = remaining)
        }
    }

    suspend fun mergeExternalCustomAiTeachers(
        upserts: List<CustomAiTeacher>,
        deletedIds: Set<String> = emptySet()
    ): Boolean {
        if (upserts.isEmpty() && deletedIds.isEmpty()) return false
        var changed = false
        val saved = updateAiTeacherSettings(bumpTimestamp = false) { current ->
            val byId = LinkedHashMap<String, CustomAiTeacher>()
            current.customTeachers.forEach { byId[it.id] = it }
            for (delId in deletedIds) {
                if (byId.remove(delId) != null) changed = true
            }
            for (incoming in upserts) {
                val existing = byId[incoming.id]
                if (existing == null ||
                    incoming.updatedAt > existing.updatedAt ||
                    (incoming.updatedAt == existing.updatedAt &&
                        (incoming.name != existing.name ||
                            incoming.systemPrompt != existing.systemPrompt ||
                            incoming.description != existing.description ||
                            incoming.fileFormat != existing.fileFormat))
                ) {
                    byId[incoming.id] = incoming
                    changed = true
                }
            }
            if (!changed) return@updateAiTeacherSettings current
            val nextTeachers = byId.values.toList()
            val activeDeleted = current.presetId in deletedIds
            val activeUpdated = byId[current.presetId]
            when {
                activeDeleted -> current.copy(
                    presetId = AiBiblePresets.DEFAULT_PRESET_ID,
                    customSystemPrompt = current.promptForPreset(AiBiblePresets.DEFAULT_PRESET_ID),
                    customTeachers = nextTeachers
                )
                activeUpdated != null -> current.copy(
                    customSystemPrompt = activeUpdated.systemPrompt,
                    customTeachers = nextTeachers
                )
                else -> current.copy(customTeachers = nextTeachers)
            }
        }
        if (changed) syncLocalAiTeacherFiles(saved.customTeachers)
        return changed
    }

    suspend fun mergeRemoteAiTeacherSettings(remote: AiTeacherSettings): Boolean {
        if (remote.updatedAt <= 0L) return false
        var applied = false
        var finalTeachers: List<CustomAiTeacher> = emptyList()
        context.sanctuaryDataStore.edit { prefs ->
            val localTs = prefs[Keys.AI_UPDATED_AT] ?: 0L
            if (remote.updatedAt > localTs) {
                val localTeachers = decodeCustomTeachers(prefs[Keys.AI_CUSTOM_TEACHERS_JSON])
                val mergedTeachers = normalizeCustomTeachers(
                    if (remote.customTeachers.isNotEmpty()) remote.customTeachers else localTeachers
                )
                val presetId = remote.presetId.ifBlank { AiBiblePresets.DEFAULT_PRESET_ID }
                val mergedMap = remote.customPromptsByPreset
                    .mapValues { it.value.trim() }
                    .filterValues { it.isNotEmpty() }
                    .toMutableMap()
                val matchedCustom = mergedTeachers.firstOrNull { it.id == presetId }
                val activePrompt = matchedCustom?.systemPrompt?.takeIf { it.isNotBlank() }
                    ?: remote.customSystemPrompt.trim().ifBlank {
                        mergedMap[presetId] ?: AiBiblePresets.byId(presetId).systemPrompt
                    }
                if (matchedCustom == null &&
                    mergedMap[presetId].isNullOrBlank() &&
                    activePrompt != AiBiblePresets.byId(presetId).systemPrompt.trim()
                ) {
                    mergedMap[presetId] = activePrompt
                }
                prefs[Keys.AI_PRESET_ID] = presetId
                prefs[Keys.AI_SYSTEM_PROMPT] = activePrompt
                prefs[Keys.AI_MODEL] = normalizeDeepSeekModel(remote.model)
                prefs[Keys.AI_THINKING_ENABLED] = remote.thinkingEnabled
                prefs[Keys.AI_TEMPERATURE] = remote.temperature.coerceIn(0.0f, 1.5f)
                prefs[Keys.AI_UPDATED_AT] = remote.updatedAt
                prefs[Keys.AI_CUSTOM_PROMPTS_JSON] = encodeCustomPromptsMap(mergedMap)
                prefs[Keys.AI_CUSTOM_TEACHERS_JSON] = encodeCustomTeachers(mergedTeachers)
                finalTeachers = mergedTeachers
                applied = true
            }
        }
        if (applied) {
            syncLocalAiTeacherFiles(finalTeachers)
        }
        return applied
    }

    suspend fun resetUserScopedTimestampsForAccountSwitch() {
        context.sanctuaryDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_UPDATED_AT] = 0L
            prefs[Keys.AI_UPDATED_AT] = 0L
            prefs[Keys.BIBLE_EXPLORER_UPDATED_AT] = 0L
            prefs.remove(Keys.BIBLE_EXPLORER_JSON)
        }
    }

    suspend fun getFolderSyncConfigOnce(): FolderSyncConfig {
        val prefs = context.sanctuaryDataStore.data.first()
        return FolderSyncConfig(
            treeUri = prefs[Keys.FOLDER_SYNC_URI] ?: "",
            folderLabel = prefs[Keys.FOLDER_SYNC_LABEL] ?: "",
            enabled = prefs[Keys.FOLDER_SYNC_ENABLED] ?: false,
            bidirectional = prefs[Keys.FOLDER_SYNC_BIDIRECTIONAL] ?: true,
            lastSyncedAt = prefs[Keys.FOLDER_SYNC_LAST_AT] ?: 0L,
            lastSummary = prefs[Keys.FOLDER_SYNC_LAST_SUMMARY] ?: ""
        )
    }

    suspend fun setFolderSyncTarget(treeUri: String, label: String) {
        context.sanctuaryDataStore.edit { prefs ->
            prefs[Keys.FOLDER_SYNC_URI] = treeUri
            prefs[Keys.FOLDER_SYNC_LABEL] = label
            prefs[Keys.FOLDER_SYNC_ENABLED] = true
        }
    }

    suspend fun setFolderSyncEnabled(enabled: Boolean) {
        context.sanctuaryDataStore.edit { prefs ->
            prefs[Keys.FOLDER_SYNC_ENABLED] = enabled
        }
    }

    suspend fun setFolderSyncBidirectional(bidirectional: Boolean) {
        context.sanctuaryDataStore.edit { prefs ->
            prefs[Keys.FOLDER_SYNC_BIDIRECTIONAL] = bidirectional
        }
    }

    suspend fun updateFolderSyncStatus(lastSyncedAt: Long, summary: String) {
        context.sanctuaryDataStore.edit { prefs ->
            if (prefs[Keys.FOLDER_SYNC_LAST_AT] == lastSyncedAt &&
                prefs[Keys.FOLDER_SYNC_LAST_SUMMARY] == summary
            ) {
                return@edit
            }
            prefs[Keys.FOLDER_SYNC_LAST_AT] = lastSyncedAt
            prefs[Keys.FOLDER_SYNC_LAST_SUMMARY] = summary
        }
    }

    suspend fun clearFolderSyncTarget() {
        context.sanctuaryDataStore.edit { prefs ->
            prefs[Keys.FOLDER_SYNC_URI] = ""
            prefs[Keys.FOLDER_SYNC_LABEL] = ""
            prefs[Keys.FOLDER_SYNC_ENABLED] = false
            prefs[Keys.FOLDER_SYNC_LAST_AT] = 0L
            prefs[Keys.FOLDER_SYNC_LAST_SUMMARY] = ""
        }
    }

    val preferLocalWithoutSignInFlow: Flow<Boolean> = context.sanctuaryDataStore.data.map { prefs ->
        prefs[Keys.PREFER_LOCAL_WITHOUT_SIGNIN] ?: false
    }

    suspend fun setPreferLocalWithoutSignIn(enabled: Boolean) {
        context.sanctuaryDataStore.edit { prefs ->
            prefs[Keys.PREFER_LOCAL_WITHOUT_SIGNIN] = enabled
        }
    }

    suspend fun isSeeded(): Boolean =
        context.sanctuaryDataStore.data.first()[Keys.SEEDED] ?: false

    suspend fun markSeeded() {
        context.sanctuaryDataStore.edit { it[Keys.SEEDED] = true }
    }

    suspend fun getDisplaySettingsOnce(): DisplaySettings =
        readSettings(context.sanctuaryDataStore.data.first())

    suspend fun getDisplaySettingsWithTimestampOnce(): Pair<DisplaySettings, Long> {
        val prefs = context.sanctuaryDataStore.data.first()
        return readSettings(prefs) to (prefs[Keys.DISPLAY_UPDATED_AT] ?: 0L)
    }

    suspend fun getBibleSyncMetaOnce(): BibleSyncMeta {
        val prefs = context.sanctuaryDataStore.data.first()
        return BibleSyncMeta(
            translation = prefs[Keys.BIBLE_TRANSLATION]?.ifBlank { null }
                ?: prefs[Keys.ACTIVE_TRANSLATION]?.ifBlank { null }
                ?: "",
            passageCount = prefs[Keys.BIBLE_COUNT] ?: 0,
            hash = prefs[Keys.BIBLE_HASH] ?: "",
            updatedAt = prefs[Keys.BIBLE_UPDATED_AT] ?: 0L
        )
    }

    suspend fun updateBibleSyncMeta(
        translation: String,
        passageCount: Int,
        hash: String,
        updatedAt: Long
    ) {
        context.sanctuaryDataStore.edit { prefs ->
            prefs[Keys.BIBLE_TRANSLATION] = translation.trim()
            prefs[Keys.BIBLE_COUNT] = passageCount.coerceAtLeast(0)
            prefs[Keys.BIBLE_HASH] = hash
            prefs[Keys.BIBLE_UPDATED_AT] = updatedAt.coerceAtLeast(0L)
        }
    }

    suspend fun updateSettings(
        bumpTimestamp: Boolean = true,
        transform: (DisplaySettings) -> DisplaySettings
    ): Pair<DisplaySettings, Long> {
        var resultSettings = DisplaySettings()
        var resultTs = 0L
        context.sanctuaryDataStore.edit { prefs ->
            val current = readSettings(prefs)
            val rawUpdated = transform(current)
            val updated = rawUpdated.copy(
                appZoom = DisplaySettings.snapAppZoom(rawUpdated.appZoom),
                scale = rawUpdated.scale.coerceIn(0.85f, 1.35f),
                chapterSplitLevel = rawUpdated.chapterSplitLevel.coerceIn(0, 6),
                textWidthLevel = rawUpdated.textWidthLevel.coerceIn(0, 2)
            )
            val currentTs = prefs[Keys.DISPLAY_UPDATED_AT] ?: 0L
            if (updated == current && prefs.contains(Keys.THEME_MODE)) {
                resultSettings = current
                resultTs = currentTs
                return@edit
            }
            val nextTs = if (bumpTimestamp) {
                maxOf(System.currentTimeMillis(), currentTs + 1L)
            } else {
                currentTs
            }
            writeDisplayPrefs(prefs, updated, nextTs)
            resultSettings = readSettings(prefs)
            resultTs = nextTs
        }
        return resultSettings to resultTs
    }

    private fun writeDisplayPrefs(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        updated: DisplaySettings,
        updatedAt: Long
    ) {
        prefs[Keys.THEME_MODE] = updated.themeMode.id
        prefs[Keys.IS_DARK] = updated.isDark
        prefs[Keys.APP_ZOOM] = DisplaySettings.snapAppZoom(updated.appZoom)
        prefs[Keys.SCALE] = updated.scale.coerceIn(0.85f, 1.35f)
        prefs[Keys.LINE_HEIGHT] = updated.lineHeight
        prefs[Keys.STACK_GAP_DP] = updated.stackGapDp
        prefs[Keys.GLASS_ENABLED] = updated.glassEnabled
        prefs[Keys.EDITOR_GROW] = updated.editorGrow
        prefs[Keys.ACTIVE_TRANSLATION] = updated.activeTranslation
        prefs[Keys.READING_FONT] = updated.readingFont.id
        prefs[Keys.CUSTOM_FONT_ID] = updated.customFontId ?: ""
        prefs[Keys.CUSTOM_FONTS_JSON] = encodeCustomFonts(updated.customFonts)
        prefs[Keys.READING_MODE] = updated.readingMode.id
        prefs[Keys.LIBRARY_VIEW] = updated.libraryView.id
        prefs[Keys.PAGE_VIEW_MODES_JSON] = encodePageViewModes(updated.pageViewModes)
        prefs[Keys.CHAPTER_SPLIT_LEVEL] = updated.chapterSplitLevel.coerceIn(0, 6)
        prefs[Keys.JUSTIFY_TEXT] = updated.justifyText
        prefs[Keys.TEXT_WIDTH_LEVEL] = updated.textWidthLevel.coerceIn(0, 2)
        prefs[Keys.KEEP_LINE_BREAKS] = updated.keepLineBreaks
        prefs[Keys.BIBLE_PARAGRAPH_MODE] = updated.bibleParagraphMode
        prefs[Keys.SHOW_STRONGS_IN_BIBLE] = updated.showStrongsInBible
        prefs[Keys.STRONGS_CHOICE_MADE] = updated.strongsChoiceMade
        if (updatedAt > 0L) {
            prefs[Keys.DISPLAY_UPDATED_AT] = updatedAt
        }
    }

    private fun customFontsDir(): File =
        File(context.filesDir, "custom_fonts").apply { mkdirs() }

    private fun sanitizeFontFileName(raw: String): String {
        val base = File(raw).name.replace(Regex("""[^A-Za-z0-9._-]"""), "_")
        return base.trim('.').ifBlank { "" }
    }

    fun getCustomFontFile(fileName: String): File? {
        val safe = sanitizeFontFileName(fileName)
        if (safe.isEmpty()) return null
        return File(customFontsDir(), safe)
    }

    suspend fun readCustomFontBytes(fileName: String): ByteArray? = withContext(Dispatchers.IO) {
        val file = getCustomFontFile(fileName) ?: return@withContext null
        if (!file.exists() || !file.isFile) return@withContext null
        runCatching { file.readBytes() }.getOrNull()
    }

    suspend fun readCustomFontsBase64Map(fonts: List<CustomFontItem>): Map<String, String> = withContext(Dispatchers.IO) {
        val out = LinkedHashMap<String, String>()
        for (font in fonts) {
            val safe = sanitizeFontFileName(font.fileName)
            if (safe.isEmpty()) continue
            val bytes = readCustomFontBytes(safe) ?: continue
            if (bytes.size <= 12L * 1024L * 1024L) {
                out[safe] = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            }
        }
        out
    }

    suspend fun writeCustomFontBytes(fileName: String, bytes: ByteArray): Boolean = withContext(Dispatchers.IO) {
        val safe = sanitizeFontFileName(fileName)
        if (safe.isEmpty() || bytes.size <= 128 || bytes.size > 25 * 1024 * 1024) return@withContext false
        if (!hasValidFontMagicBytes(bytes)) return@withContext false

        val dir = customFontsDir()
        val targetFile = File(dir, safe)
        if (targetFile.exists() &&
            targetFile.length() == bytes.size.toLong() &&
            runCatching { targetFile.readBytes().contentEquals(bytes) }.getOrDefault(false)
        ) {
            return@withContext true
        }
        val tempFile = File(dir, "$safe.tmp")
        try {
            tempFile.writeBytes(bytes)
            Typeface.createFromFile(tempFile) ?: return@withContext false
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            true
        } catch (_: Throwable) {
            tempFile.delete()
            false
        }
    }

    suspend fun mergeRemoteDisplaySettings(
        remote: DisplaySettings,
        remoteUpdatedAt: Long,
        fontFilesBytes: Map<String, ByteArray> = emptyMap()
    ): Boolean = withContext(Dispatchers.IO) {
        if (remoteUpdatedAt <= 0L) return@withContext false

        // Install any transferred custom font binaries first so Typeface loading works immediately
        fontFilesBytes.forEach { (fileName, bytes) ->
            writeCustomFontBytes(fileName, bytes)
        }

        var applied = false
        context.sanctuaryDataStore.edit { prefs ->
            val localTs = prefs[Keys.DISPLAY_UPDATED_AT] ?: 0L
            if (remoteUpdatedAt > localTs) {
                val installedCustomFonts = remote.customFonts.filter { cf ->
                    getCustomFontFile(cf.fileName)?.exists() == true
                }
                val validCustomId = remote.customFontId?.takeIf { cid ->
                    installedCustomFonts.any { it.id == cid }
                }
                val sanitizedRemote = remote.copy(
                    customFonts = installedCustomFonts,
                    customFontId = validCustomId
                )
                writeDisplayPrefs(prefs, sanitizedRemote, remoteUpdatedAt)
                applied = true
            }
        }
        applied
    }

    suspend fun importCustomFont(uri: Uri): CustomFontItem = withContext(Dispatchers.IO) {
        val rawName = resolveDisplayName(uri)
        val ext = when {
            rawName.endsWith(".otf", ignoreCase = true) -> ".otf"
            rawName.endsWith(".ttf", ignoreCase = true) -> ".ttf"
            else -> ".ttf"
        }
        val baseLabel = rawName
            .substringBeforeLast('.')
            .replace(Regex("""[_-]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(32)
            .ifBlank { "Eigene Schrift" }

        val dir = customFontsDir()
        val id = "cfont-${UUID.randomUUID().toString().take(8)}"
        val safeFileName = "${id}$ext"
        val tempFile = File(dir, "$safeFileName.tmp")
        val targetFile = File(dir, safeFileName)

        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error("Die Schriftdatei konnte nicht geöffnet werden.")
            stream.use { input ->
                tempFile.outputStream().use { out ->
                    val bytesCopied = input.copyTo(out)
                    if (bytesCopied <= 128L) {
                        error("Die gewählte Datei ist zu klein oder leer.")
                    }
                    if (bytesCopied > 25L * 1024L * 1024L) {
                        error("Die Schriftdatei ist größer als 25 MB.")
                    }
                }
            }

            if (!hasValidFontMagicBytes(tempFile)) {
                error("Bitte eine gültige TrueType- (.ttf) oder OpenType-Schrift (.otf) wählen.")
            }

            // Validate Android can parse it as a Typeface
            Typeface.createFromFile(tempFile)
                ?: error("Die Schriftart konnte nicht geladen werden.")

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            val item = CustomFontItem(
                id = id,
                name = baseLabel,
                fileName = safeFileName
            )
            updateSettings { current ->
                current.copy(
                    customFonts = current.customFonts + item,
                    customFontId = item.id
                )
            }
            item
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    suspend fun deleteCustomFont(font: CustomFontItem): Pair<DisplaySettings, Long> = withContext(Dispatchers.IO) {
        getCustomFontFile(font.fileName)?.let { runCatching { it.delete() } }
        updateSettings { current ->
            val remaining = current.customFonts.filterNot { it.id == font.id }
            val nextCustomId = if (current.customFontId == font.id) null else current.customFontId
            current.copy(
                customFonts = remaining,
                customFontId = nextCustomId
            )
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "EigeneSchrift.ttf"
    }

    private fun hasValidFontMagicBytes(file: File): Boolean {
        val buf = ByteArray(4)
        val read = file.inputStream().use { it.read(buf) }
        if (read < 4) return false
        return hasValidFontMagicBytes(buf)
    }

    private fun hasValidFontMagicBytes(buf: ByteArray): Boolean {
        if (buf.size < 4) return false
        val isTtf = buf[0] == 0x00.toByte() && buf[1] == 0x01.toByte() && buf[2] == 0x00.toByte() && buf[3] == 0x00.toByte()
        val tag = String(buf, 0, 4, Charsets.US_ASCII)
        return isTtf || tag == "OTTO" || tag == "true" || tag == "typ1" || tag == "ttcf"
    }

    suspend fun resetDisplayDefaults(): Pair<DisplaySettings, Long> =
        updateSettings {
            it.copy(
                appZoom = 1.0f,
                scale = 1.0f,
                lineHeight = 1.68f,
                stackGapDp = 6,
                glassEnabled = true,
                editorGrow = false,
                readingFont = ReadingFont.SERIF,
                customFontId = null,
                readingMode = ReadingMode.SCROLL,
                chapterSplitLevel = 0,
                justifyText = false,
                textWidthLevel = 1,
                keepLineBreaks = false
            )
        }

    // -------------------------------------------------------------------------
    // Bibleraten (Zufallsverse-Explorer) State Persistence
    // -------------------------------------------------------------------------
    val bibleExplorerStateFlow: Flow<BibleExplorerState> = context.sanctuaryDataStore.data.map { prefs ->
        decodeBibleExplorerState(prefs[Keys.BIBLE_EXPLORER_JSON])
    }

    suspend fun getBibleExplorerSyncBundleOnce(): Pair<BibleExplorerState, Long> {
        val prefs = context.sanctuaryDataStore.data.first()
        return decodeBibleExplorerState(prefs[Keys.BIBLE_EXPLORER_JSON]) to
            (prefs[Keys.BIBLE_EXPLORER_UPDATED_AT] ?: 0L)
    }

    suspend fun saveBibleExplorerState(state: BibleExplorerState, bumpTimestamp: Boolean = true): Long {
        val jsonStr = encodeBibleExplorerState(state)
        var nextTs = 0L
        context.sanctuaryDataStore.edit { prefs ->
            val curTs = prefs[Keys.BIBLE_EXPLORER_UPDATED_AT] ?: 0L
            if (prefs[Keys.BIBLE_EXPLORER_JSON] == jsonStr) {
                nextTs = curTs
                return@edit
            }
            prefs[Keys.BIBLE_EXPLORER_JSON] = jsonStr
            nextTs = if (bumpTimestamp) {
                maxOf(System.currentTimeMillis(), curTs + 1L)
            } else {
                curTs
            }
            if (nextTs > 0L) {
                prefs[Keys.BIBLE_EXPLORER_UPDATED_AT] = nextTs
            }
        }
        return nextTs
    }

    suspend fun mergeRemoteBibleExplorerState(remote: BibleExplorerState, remoteUpdatedAt: Long): Boolean {
        if (remoteUpdatedAt <= 0L) return false
        var applied = false
        context.sanctuaryDataStore.edit { prefs ->
            val localTs = prefs[Keys.BIBLE_EXPLORER_UPDATED_AT] ?: 0L
            if (remoteUpdatedAt > localTs) {
                prefs[Keys.BIBLE_EXPLORER_JSON] = encodeBibleExplorerState(remote)
                prefs[Keys.BIBLE_EXPLORER_UPDATED_AT] = remoteUpdatedAt
                applied = true
            }
        }
        return applied
    }

    fun encodeBibleExplorerJson(state: BibleExplorerState): JSONObject {
        val root = JSONObject()
        val p = state.prefs
        root.put("prefs", JSONObject().apply {
            put("mode", p.mode)
            put("testament", p.testament)
            put("bookScope", p.bookScope)
            put("bookNumber", p.bookNumber)
            put("length", p.length)
            put("difficulty", p.difficulty)
        })
        val savedArr = JSONArray()
        state.saved.forEach { item ->
            savedArr.put(JSONObject().apply {
                put("ref", item.refLabel)
                put("book", item.bookName)
                put("bookNum", item.myBibleNumber)
                put("testament", item.testament)
                put("chapter", item.chapter)
                put("verse", item.verse)
                put("text", item.text)
                put("savedAt", item.savedAt)
            })
        }
        root.put("saved", savedArr)

        val seenArr = JSONArray()
        state.seen.take(50).forEach { item ->
            seenArr.put(JSONObject().apply {
                put("ref", item.refLabel)
                put("book", item.bookName)
                put("bookNum", item.myBibleNumber)
                put("testament", item.testament)
                put("chapter", item.chapter)
                put("verse", item.verse)
                put("text", item.text)
                put("savedAt", item.savedAt)
            })
        }
        root.put("seen", seenArr)
        return root
    }

    fun decodeBibleExplorerJson(root: JSONObject?): BibleExplorerState {
        if (root == null) return BibleExplorerState()
        return runCatching {
            val pObj = root.optJSONObject("prefs")
            val prefs = if (pObj != null) {
                BibleExplorerPrefs(
                    mode = pObj.optString("mode", "verse").takeIf { it in setOf("verse", "chapter", "blind") } ?: "verse",
                    testament = pObj.optString("testament", "all").takeIf { it in setOf("all", "at", "nt") } ?: "all",
                    bookScope = pObj.optString("bookScope", "all").takeIf { it in setOf("all", "at", "nt", "single") } ?: "all",
                    bookNumber = pObj.optInt("bookNumber", 500),
                    length = pObj.optString("length", "any").takeIf { it in setOf("any", "short", "medium", "long") } ?: "any",
                    difficulty = pObj.optString("difficulty", "normal").takeIf { it in setOf("easy", "normal", "hard") } ?: "normal"
                )
            } else {
                BibleExplorerPrefs()
            }

            fun parseList(arr: JSONArray?): List<BibleExplorerSavedVerse> {
                if (arr == null) return emptyList()
                val list = ArrayList<BibleExplorerSavedVerse>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val ref = o.optString("ref", "").trim()
                    val book = o.optString("book", "").trim()
                    val chapter = o.optInt("chapter", 0)
                    val verse = o.optInt("verse", 0)
                    val text = o.optString("text", "")
                    if (ref.isNotEmpty() && book.isNotEmpty() && chapter > 0 && verse > 0) {
                        list.add(
                            BibleExplorerSavedVerse(
                                refLabel = ref,
                                bookName = book,
                                myBibleNumber = o.optInt("bookNum", 0),
                                testament = o.optString("testament", "nt"),
                                chapter = chapter,
                                verse = verse,
                                text = text,
                                savedAt = o.optLong("savedAt", 0L)
                            )
                        )
                    }
                }
                return list
            }

            BibleExplorerState(
                prefs = prefs,
                saved = parseList(root.optJSONArray("saved")),
                seen = parseList(root.optJSONArray("seen")).take(50)
            )
        }.getOrElse { BibleExplorerState() }
    }

    private fun encodeBibleExplorerState(state: BibleExplorerState): String =
        encodeBibleExplorerJson(state).toString()

    private fun decodeBibleExplorerState(raw: String?): BibleExplorerState {
        if (raw.isNullOrBlank()) return BibleExplorerState()
        return runCatching { decodeBibleExplorerJson(JSONObject(raw)) }.getOrElse { BibleExplorerState() }
    }
}

