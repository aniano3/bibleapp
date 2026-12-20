package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiBiblePresets
import com.example.ai.AiChatSession
import com.example.ai.AiTeacherFileFormat
import com.example.ai.AiTeacherSettings
import com.example.ai.CustomAiTeacher
import com.example.ai.DEEPSEEK_MODEL_FLASH
import com.example.ai.DEEPSEEK_MODEL_PRO
import com.example.ai.normalizeDeepSeekModel
import com.example.ai.sanitizeAiTeacherFileBase
import com.example.data.CollectionItem
import com.example.data.DomainType
import com.example.data.JournalEntry
import com.example.domain.BibleParser
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.parseHexColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AiSavePayload(
    val messageId: String?, // null when exporting full chat
    val suggestedTitle: String,
    val questionText: String?,
    val answerMarkdown: String,
    val isWholeChat: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSystemPromptSheet(
    settings: AiTeacherSettings,
    initialCreateMode: Boolean = false,
    onSaveSettings: (AiTeacherSettings) -> Unit,
    onSaveCustomTeacher: (CustomAiTeacher) -> Unit = {},
    onDeleteCustomTeacher: (String) -> Unit = {},
    onExportCustomTeacher: (CustomAiTeacher) -> Unit = {},
    onImportCustomTeacher: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isCreatingTeacher by remember(initialCreateMode) { mutableStateOf(initialCreateMode) }
    var newTeacherName by remember { mutableStateOf("") }
    var newTeacherDesc by remember { mutableStateOf("") }
    var newTeacherPrompt by remember { mutableStateOf("") }
    var newTeacherFormat by remember { mutableStateOf(AiTeacherFileFormat.MARKDOWN) }
    var deleteConfirmTeacher by remember { mutableStateOf<CustomAiTeacher?>(null) }

    var selectedPresetId by remember(settings) { mutableStateOf(settings.presetId) }
    var draftPromptsByPreset by remember(settings) {
        val initial = LinkedHashMap<String, String>()
        settings.allPresets().forEach { preset ->
            initial[preset.id] = settings.promptForPreset(preset.id)
        }
        mutableStateOf<Map<String, String>>(initial)
    }
    var promptText by remember(settings) {
        mutableStateOf(settings.promptForPreset(settings.presetId))
    }
    val selectedCustomTeacher = remember(settings.customTeachers, selectedPresetId) {
        settings.customTeacherById(selectedPresetId)
    }
    var customEditName by remember(selectedCustomTeacher?.id, selectedCustomTeacher?.name) {
        mutableStateOf(selectedCustomTeacher?.name.orEmpty())
    }
    var customEditDesc by remember(selectedCustomTeacher?.id, selectedCustomTeacher?.description) {
        mutableStateOf(selectedCustomTeacher?.description.orEmpty())
    }
    var customEditFormat by remember(selectedCustomTeacher?.id, selectedCustomTeacher?.fileFormat) {
        mutableStateOf(selectedCustomTeacher?.fileFormat ?: AiTeacherFileFormat.MARKDOWN)
    }

    var selectedModel by remember(settings) { mutableStateOf(normalizeDeepSeekModel(settings.model)) }
    var thinkingEnabled by remember(settings) { mutableStateOf(settings.thinkingEnabled) }
    var temperature by remember(settings) { mutableFloatStateOf(settings.temperature) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = palette.surface,
        contentColor = palette.text,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (isCreatingTeacher) "Neuer KI-Lehrer" else "KI-Lehrer & Modell",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = LoraFontFamily,
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        if (isCreatingTeacher) "Eigene Rolle anlegen · wird als .md oder .json Datei gespeichert"
                        else "Rolle, eigene KI-Lehrer & DeepSeek-Modell verwalten",
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Schließen", tint = palette.muted)
                }
            }

            // Quick bar: Create new AI teacher or Import .md/.json file
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { isCreatingTeacher = !isCreatingTeacher },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isCreatingTeacher) palette.ctaBg else palette.navActiveBg,
                    border = BorderStroke(1.dp, if (isCreatingTeacher) palette.ctaBg else palette.accent.copy(alpha = 0.30f)),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_toggle_create_teacher_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (isCreatingTeacher) Icons.Outlined.Tune else Icons.Outlined.PersonAddAlt,
                            contentDescription = null,
                            tint = if (isCreatingTeacher) palette.ctaText else palette.accent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isCreatingTeacher) "Zur Übersicht" else "Neuer KI-Lehrer",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (isCreatingTeacher) palette.ctaText else palette.accent,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    onClick = onImportCustomTeacher,
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surfaceFloating,
                    border = BorderStroke(1.dp, palette.border),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_import_teacher_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.FileUpload,
                            contentDescription = "KI-Lehrer aus Datei importieren",
                            tint = palette.text,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "Import",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = palette.text,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            if (isCreatingTeacher) {
                SanctuaryCard(containerColor = palette.surfaceFloating) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SanctuaryTonalTextField(
                            value = newTeacherName,
                            onValueChange = { newTeacherName = it },
                            label = { Text("Name des KI-Lehrers") },
                            placeholder = { Text("z. B. Griechisch-Coach, Psalmen-Begleiter") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_new_teacher_name_input")
                        )

                        SanctuaryTonalTextField(
                            value = newTeacherDesc,
                            onValueChange = { newTeacherDesc = it },
                            label = { Text("Kurzbeschreibung (optional)") },
                            placeholder = { Text("z. B. Fokus auf Urtext und Wortstudien") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_new_teacher_desc_input")
                        )

                        // File format picker (.md or .json)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Dateiformat zum Speichern",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AiTeacherFileFormat.entries.forEach { fmt ->
                                    val selected = newTeacherFormat == fmt
                                    Surface(
                                        onClick = { newTeacherFormat = fmt },
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (selected) palette.navActiveBg else palette.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) palette.accent.copy(alpha = 0.35f) else palette.border
                                        ),
                                        shadowElevation = 0.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("ai_new_teacher_format_${fmt.ext}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                Icons.Outlined.Description,
                                                contentDescription = null,
                                                tint = if (selected) palette.accent else palette.muted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                fmt.label,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    color = if (selected) palette.accent else palette.text,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                            val previewBase = sanitizeAiTeacherFileBase(newTeacherName.ifBlank { "mein_ki_lehrer" })
                            Text(
                                "Datei: KI-Lehrer/$previewBase.${newTeacherFormat.ext}",
                                style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                            )
                        }

                        SanctuaryTonalTextField(
                            value = newTeacherPrompt,
                            onValueChange = { newTeacherPrompt = it },
                            label = { Text("System-Prompt") },
                            placeholder = { Text("Beschreibe Rolle, Tonfall, Fokus und Antwortstruktur deines KI-Lehrers…") },
                            minLines = 5,
                            maxLines = 10,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_new_teacher_prompt_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { isCreatingTeacher = false },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.surface,
                                    contentColor = palette.text
                                ),
                                border = BorderStroke(1.dp, palette.border),
                                shape = RoundedCornerShape(10.dp),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_create_teacher_cancel_button")
                            ) {
                                Text("Abbrechen")
                            }
                            val canSaveNew = newTeacherName.isNotBlank() && newTeacherPrompt.isNotBlank()
                            Button(
                                onClick = {
                                    val cleanName = newTeacherName.trim()
                                    val teacher = CustomAiTeacher(
                                        id = "",
                                        name = cleanName,
                                        systemPrompt = newTeacherPrompt.trim(),
                                        description = newTeacherDesc.trim(),
                                        fileFormat = newTeacherFormat,
                                        fileName = "${sanitizeAiTeacherFileBase(cleanName)}.${newTeacherFormat.ext}",
                                        updatedAt = System.currentTimeMillis()
                                    )
                                    onSaveCustomTeacher(teacher)
                                    onDismiss()
                                },
                                enabled = canSaveNew,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.ctaBg,
                                    contentColor = palette.ctaText
                                ),
                                shape = RoundedCornerShape(10.dp),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_create_teacher_save_button")
                            ) {
                                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Erstellen & speichern", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                // DeepSeek Model selector
                SanctuaryCard(containerColor = palette.surfaceFloating) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "DeepSeek-Modell",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = palette.text,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isFlash = selectedModel == DEEPSEEK_MODEL_FLASH
                            Surface(
                                onClick = { selectedModel = DEEPSEEK_MODEL_FLASH },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isFlash) palette.navActiveBg else palette.surface,
                                border = BorderStroke(1.dp, if (isFlash) palette.accent.copy(alpha = 0.35f) else palette.border),
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_model_flash_button")
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(
                                        "V4.1 Flash",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = if (isFlash) palette.accent else palette.text,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        "Schnell · 1M Kontext",
                                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                                    )
                                }
                            }
                            Surface(
                                onClick = { selectedModel = DEEPSEEK_MODEL_PRO },
                                shape = RoundedCornerShape(10.dp),
                                color = if (!isFlash) palette.navActiveBg else palette.surface,
                                border = BorderStroke(1.dp, if (!isFlash) palette.accent.copy(alpha = 0.35f) else palette.border),
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_model_pro_button")
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(
                                        "V4 Pro",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = if (!isFlash) palette.accent else palette.text,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        "Tiefste Exegese · 1M",
                                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Thinking-Modus (Gedankengang)",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = palette.text,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Text(
                                    if (thinkingEnabled) "Gründliche schrittweise Reflexion vor der Antwort"
                                    else "Direkte, besonders schnelle Antwort ohne Denkphase",
                                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                                )
                            }
                            Switch(
                                checked = thinkingEnabled,
                                onCheckedChange = { thinkingEnabled = it },
                                modifier = Modifier.testTag("ai_thinking_switch")
                            )
                        }

                        if (!thinkingEnabled) {
                            val selectedTempPreset = when {
                                temperature < 0.45f -> 0.3f
                                temperature > 0.8f -> 1.0f
                                else -> 0.6f
                            }
                            SanctuaryDropdown(
                                label = "Antwort-Stil",
                                selected = selectedTempPreset,
                                options = listOf(
                                    SanctuaryDropdownOption(0.3f, "Präzise"),
                                    SanctuaryDropdownOption(0.6f, "Ausgewogen"),
                                    SanctuaryDropdownOption(1.0f, "Kreativ")
                                ),
                                onSelect = { temperature = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Preset dropdown (built-in modes + custom AI teachers)
                val allPresets = remember(settings.customTeachers) { settings.allPresets() }
                SanctuaryDropdown(
                    label = "KI-Lehrer & Modus",
                    selected = selectedPresetId,
                    options = allPresets.map { preset ->
                        val active = preset.id == selectedPresetId
                        val modeDraft = (if (active) promptText else draftPromptsByPreset[preset.id]).orEmpty().trim()
                        val customTeacher = settings.customTeacherById(preset.id)
                        val label = when {
                            customTeacher != null -> "${customTeacher.name} (.${customTeacher.fileFormat.ext})"
                            modeDraft.isNotEmpty() && modeDraft != preset.systemPrompt.trim() -> "${preset.title} •"
                            else -> preset.title
                        }
                        SanctuaryDropdownOption(
                            value = preset.id,
                            label = label,
                            dotColor = if (preset.isCustom) palette.accent else null
                        )
                    },
                    onSelect = { newId ->
                        if (newId != selectedPresetId) {
                            val updatedDrafts = draftPromptsByPreset.toMutableMap()
                            updatedDrafts[selectedPresetId] = promptText
                            draftPromptsByPreset = updatedDrafts
                            selectedPresetId = newId
                            promptText = updatedDrafts[newId]?.takeIf { it.isNotBlank() }
                                ?: settings.promptForPreset(newId)
                        }
                    },
                    actionLabel = "Neuer KI-Lehrer",
                    onActionClick = { isCreatingTeacher = true },
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedCustomTeacher != null) {
                    // Custom teacher metadata & file controls
                    SanctuaryTonalTextField(
                        value = customEditName,
                        onValueChange = { customEditName = it },
                        label = { Text("Name des KI-Lehrers") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_custom_teacher_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AiTeacherFileFormat.entries.forEach { fmt ->
                            val selected = customEditFormat == fmt
                            Surface(
                                onClick = { customEditFormat = fmt },
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) palette.navActiveBg else palette.surfaceFloating,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) palette.accent.copy(alpha = 0.35f) else palette.border
                                ),
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_edit_teacher_format_${fmt.ext}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        fmt.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (selected) palette.accent else palette.text,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    val resolvedEditFile = "${sanitizeAiTeacherFileBase(customEditName.ifBlank { selectedCustomTeacher.name })}.${customEditFormat.ext}"
                    Text(
                        text = "Datei: KI-Lehrer/$resolvedEditFile",
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.accent)
                    )
                } else {
                    val activeBuiltIn = AiBiblePresets.byId(selectedPresetId)
                    val isCurrentCustomized = promptText.trim().isNotEmpty() && promptText.trim() != activeBuiltIn.systemPrompt.trim()
                    Text(
                        text = buildString {
                            append(activeBuiltIn.description)
                            if (isCurrentCustomized) append(" · Eigener Prompt aktiv")
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (isCurrentCustomized) palette.accent else palette.muted
                        )
                    )
                }

                // Editable System-Prompt for the currently selected mode or custom teacher
                val activeTitle = selectedCustomTeacher?.let { customEditName.ifBlank { it.name } }
                    ?: settings.presetById(selectedPresetId).title
                SanctuaryTonalTextField(
                    value = promptText,
                    onValueChange = { next ->
                        promptText = next
                        draftPromptsByPreset = draftPromptsByPreset + (selectedPresetId to next)
                    },
                    label = { Text("System-Prompt für „$activeTitle“") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_system_prompt_input")
                )

                if (selectedCustomTeacher != null) {
                    // Export / Delete bar for custom teacher
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                val updatedDraftTeacher = selectedCustomTeacher.copy(
                                    name = customEditName.trim().ifBlank { selectedCustomTeacher.name },
                                    description = customEditDesc.trim(),
                                    systemPrompt = promptText.trim().ifBlank { selectedCustomTeacher.systemPrompt },
                                    fileFormat = customEditFormat,
                                    fileName = "${sanitizeAiTeacherFileBase(customEditName.trim().ifBlank { selectedCustomTeacher.name })}.${customEditFormat.ext}"
                                )
                                onExportCustomTeacher(updatedDraftTeacher)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = palette.surfaceFloating,
                            border = BorderStroke(1.dp, palette.border),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_export_teacher_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.FileDownload,
                                    contentDescription = null,
                                    tint = palette.text,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Datei exportieren",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = palette.text,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            onClick = { deleteConfirmTeacher = selectedCustomTeacher },
                            shape = RoundedCornerShape(10.dp),
                            color = palette.danger.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.25f)),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ai_delete_teacher_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "KI-Lehrer löschen",
                                    tint = palette.danger,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Löschen",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = palette.danger,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedCustomTeacher == null) {
                        Button(
                            onClick = {
                                val defaultText = AiBiblePresets.byId(selectedPresetId).systemPrompt
                                promptText = defaultText
                                draftPromptsByPreset = draftPromptsByPreset + (selectedPresetId to defaultText)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.surfaceFloating,
                                contentColor = palette.text
                            ),
                            border = BorderStroke(1.dp, palette.border),
                            shape = RoundedCornerShape(10.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ai_reset_prompt_button")
                        ) {
                            Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Standard")
                        }
                    }
                    Button(
                        onClick = {
                            val allDrafts = draftPromptsByPreset + (selectedPresetId to promptText)
                            val customMap = LinkedHashMap<String, String>()
                            AiBiblePresets.presets.forEach { p ->
                                val value = allDrafts[p.id]?.trim().orEmpty()
                                if (value.isNotEmpty() && value != p.systemPrompt.trim()) {
                                    customMap[p.id] = value
                                }
                            }
                            val updatedCustomTeachers = settings.customTeachers.map { existing ->
                                if (existing.id == selectedCustomTeacher?.id) {
                                    val cleanName = customEditName.trim().ifBlank { existing.name }
                                    val cleanPrompt = promptText.trim().ifBlank { existing.systemPrompt }
                                    existing.copy(
                                        name = cleanName,
                                        description = customEditDesc.trim(),
                                        systemPrompt = cleanPrompt,
                                        fileFormat = customEditFormat,
                                        fileName = "${sanitizeAiTeacherFileBase(cleanName)}.${customEditFormat.ext}",
                                        updatedAt = System.currentTimeMillis()
                                    )
                                } else {
                                    existing
                                }
                            }
                            val cleanedPrompt = promptText.trim()
                                .ifBlank { settings.presetById(selectedPresetId).systemPrompt }
                            onSaveSettings(
                                AiTeacherSettings(
                                    presetId = selectedPresetId,
                                    customSystemPrompt = cleanedPrompt,
                                    model = selectedModel,
                                    thinkingEnabled = thinkingEnabled,
                                    temperature = temperature,
                                    customPromptsByPreset = customMap,
                                    customTeachers = updatedCustomTeachers
                                )
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.ctaBg,
                            contentColor = palette.ctaText
                        ),
                        shape = RoundedCornerShape(10.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("ai_save_prompt_button")
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Übernehmen", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    deleteConfirmTeacher?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTeacher = null },
            shape = RoundedCornerShape(14.dp),
            containerColor = palette.surface,
            tonalElevation = 0.dp,
            title = { Text("KI-Lehrer löschen?", color = palette.text) },
            text = {
                Text(
                    "„${target.name}“ (${target.resolvedFileName()}) wird dauerhaft entfernt.",
                    color = palette.muted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomTeacher(target.id)
                        deleteConfirmTeacher = null
                        selectedPresetId = AiBiblePresets.DEFAULT_PRESET_ID
                        promptText = settings.promptForPreset(AiBiblePresets.DEFAULT_PRESET_ID)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.danger, contentColor = palette.ctaText),
                    shape = RoundedCornerShape(10.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
                ) {
                    Text("Löschen", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTeacher = null }) {
                    Text("Abbrechen", color = palette.muted)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatHistorySheet(
    sessions: List<AiChatSession>,
    activeSessionId: String?,
    settings: AiTeacherSettings = AiTeacherSettings(),
    onSelectSession: (String) -> Unit,
    onNewChat: () -> Unit,
    onTogglePin: (String) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<AiChatSession?>(null) }
    var renameInput by remember { mutableStateOf("") }

    val filtered = remember(sessions, query, settings.customTeachers) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) sessions
        else sessions.filter {
            it.title.contains(q, ignoreCase = true) ||
                settings.presetById(it.presetId).title.contains(q, ignoreCase = true)
        }
    }
    val dateFormat = remember { SimpleDateFormat("dd.MM.yy · HH:mm", Locale.GERMAN) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = palette.surface,
        contentColor = palette.text,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Chatverlauf (${sessions.size})",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = LoraFontFamily,
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        "Alle gespeicherten Bibelstudien-Gespräche",
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                    )
                }
                Button(
                    onClick = {
                        onNewChat()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.ctaBg,
                        contentColor = palette.ctaText
                    ),
                    shape = RoundedCornerShape(10.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                    modifier = Modifier.testTag("ai_history_new_chat_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Neuer Chat", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Neu", fontWeight = FontWeight.Bold)
                }
            }

            if (sessions.size >= 3) {
                SanctuaryTonalTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Chats durchsuchen...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (sessions.isEmpty()) "Noch keine gespeicherten Chats." else "Keine Treffer.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { session ->
                        val isActive = session.id == activeSessionId
                        val preset = settings.presetById(session.presetId)
                        Surface(
                            onClick = {
                                onSelectSession(session.id)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isActive) palette.navActiveBg else palette.surfaceFloating,
                            border = BorderStroke(1.dp, if (isActive) palette.accent.copy(alpha = 0.35f) else palette.border),
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = palette.text,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${preset.shortLabel} · ${dateFormat.format(Date(session.updatedAt))}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                                        maxLines = 1
                                    )
                                }
                                IconButton(
                                    onClick = { onTogglePin(session.id) }
                                ) {
                                    Icon(
                                        Icons.Outlined.PushPin,
                                        contentDescription = "Anpinnen",
                                        tint = if (session.pinned) palette.accent else palette.muted.copy(alpha = 0.55f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        renameTarget = session
                                        renameInput = session.title
                                    }
                                ) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Umbenennen",
                                        tint = palette.muted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteSession(session.id) }
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Löschen",
                                        tint = palette.danger.copy(alpha = 0.85f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            shape = RoundedCornerShape(14.dp),
            containerColor = palette.surface,
            tonalElevation = 0.dp,
            title = { Text("Chat umbenennen", color = palette.text) },
            text = {
                SanctuaryTonalTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    label = { Text("Titel") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameInput.isNotBlank()) {
                            onRenameSession(target.id, renameInput.trim())
                        }
                        renameTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.ctaBg, contentColor = palette.ctaText),
                    shape = RoundedCornerShape(10.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
                ) {
                    Text("Speichern", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Abbrechen", color = palette.muted)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveAiAnswerToEntrySheet(
    payload: AiSavePayload,
    entries: List<JournalEntry>,
    collections: List<CollectionItem>,
    onCreateNewEntry: (
        title: String,
        domain: DomainType,
        collectionId: String?,
        includeQuestion: Boolean,
        openAfterSave: Boolean
    ) -> Unit,
    onAppendToExistingEntry: (
        targetEntry: JournalEntry,
        sectionTitle: String,
        includeQuestion: Boolean,
        openAfterSave: Boolean
    ) -> Unit,
    onCreateCollection: ((CollectionItem) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var modeTab by remember { mutableIntStateOf(0) } // 0 = Neu anlegen, 1 = An bestehenden anhängen
    var title by remember(payload) { mutableStateOf(payload.suggestedTitle) }
    var selectedDomain by remember { mutableStateOf(DomainType.JOURNAL) }
    var selectedCollectionId by remember { mutableStateOf<String?>(null) }
    var showCreateJournalDialog by remember { mutableStateOf(false) }
    var includeQuestion by remember(payload) { mutableStateOf(!payload.isWholeChat && !payload.questionText.isNullOrBlank()) }
    var entryQuery by remember { mutableStateOf("") }

    val journalCollections = remember(collections) {
        collections.filter { it.isJournal }.sortedBy { it.name.lowercase() }
    }

    val detectedRef = remember(payload.answerMarkdown, payload.questionText) {
        BibleParser.findRefSpans("${payload.questionText.orEmpty()} ${payload.answerMarkdown}").firstOrNull()?.ref
    }

    val filteredEntries = remember(entries, entryQuery) {
        val q = entryQuery.trim().lowercase()
        val base = entries.sortedByDescending { it.updated }
        if (q.isEmpty()) base.take(30)
        else base.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.domain.label.contains(q, ignoreCase = true) ||
                it.date.contains(q, ignoreCase = true)
        }.take(30)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = palette.surface,
        contentColor = palette.text,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (payload.isWholeChat) "Gesamten Chat übernehmen" else "Antwort übernehmen",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = LoraFontFamily,
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        "In Journal, Bibelnotiz, Predigt oder bestehenden Eintrag verschieben",
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Schließen", tint = palette.muted)
                }
            }

            // Mode switch: New entry vs Append to existing
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { modeTab = 0 },
                    shape = RoundedCornerShape(10.dp),
                    color = if (modeTab == 0) palette.navActiveBg else palette.surfaceFloating,
                    border = BorderStroke(1.dp, if (modeTab == 0) palette.accent.copy(alpha = 0.35f) else palette.border),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_save_mode_new")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.NoteAdd,
                            contentDescription = null,
                            tint = if (modeTab == 0) palette.accent else palette.muted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Neuer Eintrag",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (modeTab == 0) palette.accent else palette.text
                        )
                    }
                }
                Surface(
                    onClick = { modeTab = 1 },
                    shape = RoundedCornerShape(10.dp),
                    color = if (modeTab == 1) palette.navActiveBg else palette.surfaceFloating,
                    border = BorderStroke(1.dp, if (modeTab == 1) palette.accent.copy(alpha = 0.35f) else palette.border),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_save_mode_append")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.DriveFileMove,
                            contentDescription = null,
                            tint = if (modeTab == 1) palette.accent else palette.muted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "An Eintrag anhängen",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (modeTab == 1) palette.accent else palette.text
                        )
                    }
                }
            }

            if (!payload.isWholeChat && !payload.questionText.isNullOrBlank()) {
                val questionToggleShape = RoundedCornerShape(10.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(questionToggleShape)
                        .background(palette.surfaceFloating)
                        .border(1.dp, palette.border, questionToggleShape)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Eigene Frage als Zitat mit übernehmen",
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.text),
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = includeQuestion,
                        onCheckedChange = { includeQuestion = it }
                    )
                }
            }

            if (modeTab == 0) {
                SanctuaryTonalTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titel des Eintrags") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_save_title_input")
                )

                // Target Domain + Journal Dropdowns
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SanctuaryDropdown(
                        label = "Ziel-Bereich",
                        selected = selectedDomain,
                        options = DomainType.entries.map { d ->
                            SanctuaryDropdownOption(
                                value = d,
                                label = d.label,
                                dotColor = palette.domainColors(d).bar
                            )
                        },
                        onSelect = { selectedDomain = it },
                        modifier = Modifier.weight(1f)
                    )

                    if (selectedDomain == DomainType.JOURNAL) {
                        SanctuaryDropdown(
                            label = "Unter-Journal",
                            selected = selectedCollectionId,
                            options = buildList {
                                add(
                                    SanctuaryDropdownOption(
                                        value = null,
                                        label = "Ohne Zuordnung",
                                        dotColor = palette.muted
                                    )
                                )
                                journalCollections.forEach { col ->
                                    add(
                                        SanctuaryDropdownOption(
                                            value = col.id,
                                            label = col.name,
                                            dotColor = parseHexColor(col.color, palette.accent)
                                        )
                                    )
                                }
                            },
                            onSelect = { selectedCollectionId = it },
                            actionLabel = if (onCreateCollection != null) "Neues Unter-Journal" else null,
                            onActionClick = if (onCreateCollection != null) {
                                { showCreateJournalDialog = true }
                            } else null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (detectedRef != null && (selectedDomain == DomainType.BIBELNOTIZ || selectedDomain == DomainType.GESICHT || selectedDomain == DomainType.EINDRUCK)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            "Erkannte Bibelstelle wird automatisch verknüpft: ${detectedRef.label}",
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.accent)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onCreateNewEntry(
                                title.trim().ifBlank { payload.suggestedTitle },
                                selectedDomain,
                                if (selectedDomain == DomainType.JOURNAL) selectedCollectionId else null,
                                includeQuestion,
                                false
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.surfaceFloating,
                            contentColor = palette.text
                        ),
                        border = BorderStroke(1.dp, palette.border),
                        shape = RoundedCornerShape(10.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("ai_save_new_stay_button")
                    ) {
                        Text("Speichern", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            onCreateNewEntry(
                                title.trim().ifBlank { payload.suggestedTitle },
                                selectedDomain,
                                if (selectedDomain == DomainType.JOURNAL) selectedCollectionId else null,
                                includeQuestion,
                                true
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.ctaBg,
                            contentColor = palette.ctaText
                        ),
                        shape = RoundedCornerShape(10.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("ai_save_new_open_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Speichern & öffnen", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            } else {
                // Append to existing entry
                SanctuaryTonalTextField(
                    value = entryQuery,
                    onValueChange = { entryQuery = it },
                    placeholder = { Text("Bestehenden Eintrag suchen...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filteredEntries.isEmpty()) {
                        Text(
                            "Keine passenden Einträge gefunden.",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        filteredEntries.forEach { entry ->
                            Surface(
                                onClick = {
                                    onAppendToExistingEntry(
                                        entry,
                                        title.trim().ifBlank { payload.suggestedTitle },
                                        includeQuestion,
                                        true
                                    )
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = palette.surfaceFloating,
                                border = BorderStroke(1.dp, palette.border),
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title.ifBlank { "Ohne Titel" },
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = palette.text,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${entry.domain.label} · ${entry.date}",
                                            style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.navActiveBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.Add,
                                            contentDescription = "Anhängen",
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    if (showCreateJournalDialog && onCreateCollection != null) {
        JournalCollectionEditDialog(
            initial = null,
            onSave = { col ->
                onCreateCollection(col)
                selectedCollectionId = col.id
            },
            onDismiss = { showCreateJournalDialog = false }
        )
    }
}
