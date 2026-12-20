package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiTeacherSettings
import com.example.ai.DeepSeekStreamResult
import com.example.data.BibleRef
import com.example.data.DomainType
import com.example.ui.components.SanctuaryGlassCard
import com.example.ui.components.SanctuaryMarkdownContent
import com.example.ui.components.compactTouchEnvelope
import com.example.ui.theme.LocalSanctuaryColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private data class QuickVersePrompt(
    val id: String,
    val label: String,
    val question: String
)

private val QUICK_VERSE_PROMPTS = listOf(
    QuickVersePrompt(
        id = "exegesis",
        label = "Auslegung",
        question = "Erkläre diesen Bibelvers klar im historischen und biblisch-theologischen Zusammenhang."
    ),
    QuickVersePrompt(
        id = "original",
        label = "Grundtext & Wörter",
        question = "Untersuche die zentralen Schlüsselbegriffe im Grundtext (Hebräisch/Griechisch) und ihre Bedeutung."
    ),
    QuickVersePrompt(
        id = "crossrefs",
        label = "Querverweise",
        question = "Welche wichtigen biblischen Querverweise und Parallelen beleuchten diesen Vers besonders stark?"
    ),
    QuickVersePrompt(
        id = "application",
        label = "Anwendung",
        question = "Welche konkreten geistlichen Impulse und praktische Anwendung ergeben sich aus diesem Vers für heute?"
    )
)

@Composable
fun VerseAiStudyTabContent(
    ref: BibleRef,
    verseText: String,
    translationBadge: String,
    aiSettings: AiTeacherSettings,
    isApiKeyConfigured: Boolean,
    onStreamVerseAi: suspend (
        systemPrompt: String,
        userPrompt: String,
        model: String,
        thinkingEnabled: Boolean,
        temperature: Float,
        onDelta: (String, String) -> Unit
    ) -> DeepSeekStreamResult,
    onSaveAsBibleNote: (ref: BibleRef, question: String, answerMarkdown: String, presetLabel: String) -> Unit,
    onCopyText: (String) -> Unit,
    onBibleRefClick: (BibleRef) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val scope = rememberCoroutineScope()
    val presets = remember(aiSettings) { aiSettings.allPresets() }

    var selectedPresetId by remember(aiSettings.presetId) { mutableStateOf(aiSettings.presetId) }
    val activePreset = remember(presets, selectedPresetId) {
        presets.firstOrNull { it.id == selectedPresetId } ?: presets.first()
    }

    var presetMenuOpen by remember { mutableStateOf(false) }
    var customQuestion by remember(ref) { mutableStateOf("") }
    var lastAskedQuestion by remember(ref) { mutableStateOf("") }
    var isStreaming by remember(ref) { mutableStateOf(false) }
    var answerMarkdown by remember(ref) { mutableStateOf("") }
    var reasoningText by remember(ref) { mutableStateOf("") }
    var showReasoning by remember(ref) { mutableStateOf(false) }
    var errorMsg by remember(ref) { mutableStateOf<String?>(null) }
    var savedDone by remember(ref) { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(ref) {
        onDispose {
            activeJob?.cancel()
            activeJob = null
        }
    }

    fun triggerQuestion(questionText: String) {
        val cleanQ = questionText.trim()
        if (cleanQ.isEmpty() || isStreaming) return
        activeJob?.cancel()
        lastAskedQuestion = cleanQ
        answerMarkdown = ""
        reasoningText = ""
        errorMsg = null
        savedDone = false
        isStreaming = true

        val systemPrompt = aiSettings.promptForPreset(activePreset.id)
        val fullUserPrompt = buildString {
            append("Bibelstelle: ${ref.longLabel}")
            if (translationBadge.isNotBlank()) append(" ($translationBadge)")
            if (verseText.isNotBlank()) {
                append("\nVerstext: „${verseText.trim()}“")
            }
            append("\n\nFrage / Fokus:\n")
            append(cleanQ)
        }

        activeJob = scope.launch {
            try {
                val res = onStreamVerseAi(
                    systemPrompt,
                    fullUserPrompt,
                    aiSettings.model,
                    aiSettings.thinkingEnabled,
                    aiSettings.temperature
                ) { contentSoFar, reasoningSoFar ->
                    answerMarkdown = contentSoFar
                    reasoningText = reasoningSoFar
                }
                if (res.content.isNotBlank()) answerMarkdown = res.content
                if (res.reasoning.isNotBlank()) reasoningText = res.reasoning
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                errorMsg = t.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Verbindung zu DeepSeek fehlgeschlagen."
            } finally {
                isStreaming = false
                activeJob = null
            }
        }
    }

    fun stopStreaming() {
        activeJob?.cancel()
        activeJob = null
        isStreaming = false
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("verse_ai_study_tab"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Teacher Profile Selector + Quick Study Chips
        SanctuaryGlassCard(cornerRadius = 10.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .compactTouchEnvelope(30.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "KI-Bibelstudium",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = palette.text,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        )
                    }

                    Box(modifier = Modifier.compactTouchEnvelope(28.dp)) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(palette.surfaceFloating)
                                .border(0.7.dp, palette.border, RoundedCornerShape(7.dp))
                                .clickable { presetMenuOpen = true }
                                .padding(horizontal = 9.dp)
                                .testTag("verse_ai_preset_dropdown"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = activePreset.title,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Outlined.ExpandMore,
                                contentDescription = "KI-Profil wählen",
                                tint = palette.muted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = presetMenuOpen,
                            onDismissRequest = { presetMenuOpen = false },
                            containerColor = palette.surfaceFloating
                        ) {
                            presets.forEach { preset ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = preset.title,
                                                color = if (preset.id == activePreset.id) palette.accent else palette.text,
                                                fontWeight = if (preset.id == activePreset.id) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                            if (preset.description.isNotBlank()) {
                                                Text(
                                                    text = preset.description,
                                                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    },
                                    trailingIcon = if (preset.id == activePreset.id) {
                                        {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        selectedPresetId = preset.id
                                        presetMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (!isApiKeyConfigured) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accent.copy(alpha = 0.08f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "DeepSeek API-Key fehlt",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.text)
                        )
                    }
                }

                // Quick study prompt chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .compactTouchEnvelope(28.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QUICK_VERSE_PROMPTS.forEach { qp ->
                        Box(modifier = Modifier.compactTouchEnvelope(28.dp)) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(palette.surfaceFloating)
                                    .border(0.7.dp, palette.border, RoundedCornerShape(7.dp))
                                    .clickable(enabled = !isStreaming) {
                                        customQuestion = qp.question
                                        triggerQuestion(qp.question)
                                    }
                                    .padding(horizontal = 10.dp)
                                    .testTag("verse_ai_quick_${qp.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = qp.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = palette.text,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.5.sp
                                    )
                                )
                            }
                        }
                    }
                }

                // Custom question input + Send/Stop
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .compactTouchEnvelope(40.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(palette.surfaceFloating)
                        .border(0.7.dp, palette.border, RoundedCornerShape(9.dp))
                        .padding(start = 11.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (customQuestion.isEmpty()) {
                            Text(
                                text = "Eigene Frage zu ${ref.label} stellen…",
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                            )
                        }
                        BasicTextField(
                            value = customQuestion,
                            onValueChange = { customQuestion = it },
                            textStyle = TextStyle(
                                color = palette.text,
                                fontSize = 13.5.sp
                            ),
                            cursorBrush = SolidColor(palette.accent),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = { triggerQuestion(customQuestion) }
                            ),
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verse_ai_question_input")
                        )
                    }

                    if (isStreaming) {
                        IconButton(
                            onClick = { stopStreaming() },
                            modifier = Modifier.testTag("verse_ai_stop_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Stop,
                                contentDescription = "Antwort anhalten",
                                tint = palette.accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = { triggerQuestion(customQuestion) },
                            enabled = customQuestion.isNotBlank(),
                            modifier = Modifier.testTag("verse_ai_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = "Frage senden",
                                tint = if (customQuestion.isNotBlank()) palette.accent else palette.muted.copy(alpha = 0.45f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Error card
        if (!errorMsg.isNullOrBlank()) {
            SanctuaryGlassCard(
                cornerRadius = 11.dp,
                borderColor = palette.accent.copy(alpha = 0.45f)
            ) {
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.text),
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Streaming / Answer card
        if (isStreaming || answerMarkdown.isNotBlank() || reasoningText.isNotBlank()) {
            SanctuaryGlassCard(cornerRadius = 10.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isStreaming) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 1.8.dp,
                                    color = palette.accent
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = activePreset.title,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = palette.accent,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!isStreaming && answerMarkdown.isNotBlank()) {
                            IconButton(
                                onClick = { onCopyText(answerMarkdown) },
                                modifier = Modifier.testTag("verse_ai_copy_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Antwort kopieren",
                                    tint = palette.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    if (reasoningText.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.surfaceFloating)
                                .clickable { showReasoning = !showReasoning }
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Psychology,
                                    contentDescription = null,
                                    tint = palette.muted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (showReasoning) "Gedankengang ausblenden" else "Gedankengang anzeigen",
                                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                                )
                            }
                            Icon(
                                imageVector = if (showReasoning) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                tint = palette.muted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        AnimatedVisibility(visible = showReasoning) {
                            Text(
                                text = reasoningText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = palette.muted,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surfaceFloating.copy(alpha = 0.6f))
                                    .padding(9.dp)
                            )
                        }
                    }

                    if (answerMarkdown.isNotBlank()) {
                        SanctuaryMarkdownContent(
                            markdown = answerMarkdown,
                            scopeBook = ref.book,
                            people = emptyList(),
                            domain = DomainType.BIBELNOTIZ,
                            onVerseClick = onBibleRefClick
                        )
                    }

                    if (!isStreaming && answerMarkdown.isNotBlank()) {
                        HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .compactTouchEnvelope(30.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Box(modifier = Modifier.compactTouchEnvelope(30.dp)) {
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (savedDone) palette.accent.copy(alpha = 0.16f)
                                            else palette.accent.copy(alpha = 0.11f)
                                        )
                                        .border(
                                            0.7.dp,
                                            palette.accent.copy(alpha = 0.35f),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable(enabled = !savedDone) {
                                            onSaveAsBibleNote(ref, lastAskedQuestion, answerMarkdown, activePreset.title)
                                            savedDone = true
                                        }
                                        .padding(horizontal = 11.dp)
                                        .testTag("verse_ai_save_note_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (savedDone) Icons.Outlined.Check else Icons.Outlined.BookmarkAdd,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (savedDone) "Als Bibelnotiz gespeichert" else "Als Bibelnotiz speichern",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = palette.accent,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
