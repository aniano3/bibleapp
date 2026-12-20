package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiBiblePresets
import com.example.ai.AiChatMessage
import com.example.ai.AiChatSession
import com.example.ai.AiTeacherSettings
import com.example.ai.CustomAiTeacher
import com.example.ai.DEEPSEEK_MODEL_PRO
import com.example.ai.normalizeDeepSeekModel
import com.example.data.BibleRef
import com.example.data.CollectionItem
import com.example.data.DomainType
import com.example.data.JournalEntry
import com.example.data.PersonItem
import com.example.ui.components.AiChatHistorySheet
import com.example.ui.components.AiSavePayload
import com.example.ui.components.AiSystemPromptSheet
import com.example.ui.components.SanctuaryCard
import com.example.ui.components.SanctuaryControlTokens
import com.example.ui.components.SanctuaryDropdown
import com.example.ui.components.SanctuaryDropdownOption
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.components.SanctuaryMarkdownContent
import com.example.ui.components.SaveAiAnswerToEntrySheet
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.PlusJakartaFontFamily

@Composable
fun AiBibleTeacherScreen(
    isApiKeyConfigured: Boolean,
    settings: AiTeacherSettings,
    sessions: List<AiChatSession>,
    activeSession: AiChatSession?,
    messages: List<AiChatMessage>,
    isStreaming: Boolean,
    streamingContent: String,
    streamingReasoning: String,
    errorMessage: String?,
    allEntries: List<JournalEntry>,
    collections: List<CollectionItem>,
    people: List<PersonItem>,
    bottomDockPaddingDp: Int = 8,
    onSendMessage: (String) -> Unit,
    onStopStreaming: () -> Unit,
    onRegenerateLast: () -> Unit,
    onSelectPreset: (String) -> Unit,
    onSaveSettings: (AiTeacherSettings) -> Unit,
    onSaveCustomTeacher: (CustomAiTeacher) -> Unit = {},
    onDeleteCustomTeacher: (String) -> Unit = {},
    onExportCustomTeacher: (CustomAiTeacher) -> Unit = {},
    onImportCustomTeacher: () -> Unit = {},
    onNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onTogglePinSession: (String) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onCreateEntryFromAi: (
        payload: AiSavePayload,
        title: String,
        domain: DomainType,
        collectionId: String?,
        includeQuestion: Boolean,
        openAfterSave: Boolean
    ) -> Unit,
    onAppendToEntryFromAi: (
        payload: AiSavePayload,
        targetEntry: JournalEntry,
        sectionTitle: String,
        includeQuestion: Boolean,
        openAfterSave: Boolean
    ) -> Unit,
    onOpenSavedEntry: (String) -> Unit,
    onVerseClick: (BibleRef) -> Unit,
    onPersonClick: (PersonItem) -> Unit,
    onCreateCollection: (CollectionItem) -> Unit = {}
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var showPromptSheet by remember { mutableStateOf(false) }
    var openPromptSheetInCreateMode by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var pendingSavePayload by remember { mutableStateOf<AiSavePayload?>(null) }

    val activePreset = remember(settings) { settings.presetById(settings.presetId) }

    // Auto-scroll smoothly as messages arrive or stream
    LaunchedEffect(messages.size, streamingContent.length / 80, isStreaming) {
        val total = messages.size + (if (isStreaming) 1 else 0)
        if (total > 0) {
            runCatching { listState.animateScrollToItem(total - 1) }
        }
    }

    fun buildWholeChatPayload(): AiSavePayload {
        val md = buildString {
            messages.forEachIndexed { idx, msg ->
                if (idx > 0) append("\n\n---\n\n")
                if (msg.role == "user") {
                    append("> **Frage:** ${msg.content.trim()}")
                } else {
                    append(msg.content.trim())
                }
            }
        }
        return AiSavePayload(
            messageId = null,
            suggestedTitle = activeSession?.title ?: "Bibelstudium-Notizen",
            questionText = null,
            answerMarkdown = md,
            isWholeChat = true
        )
    }

    var isInputFocused by remember { mutableStateOf(false) }
    val bottomSystemAndImeInsets = WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom)
    val animatedBottomGap by animateDpAsState(
        targetValue = bottomDockPaddingDp.dp,
        animationSpec = ExpressiveMotion.fastSpatial(),
        label = "aiComposerBottomGap"
    )

    // Kontext-Sidebar (RightSidebarSpec wie BibleReader)
    val aiRightSidebarController = com.example.ui.components.LocalRightSidebarController.current
    val aiSidebarSpec = com.example.ui.components.RightSidebarSpec(
        title = "Bibellehrer",
        subtitle = activePreset.title,
        sections = listOf(
            "UNTERHALTUNG" to buildList {
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "ai_history",
                        label = "Verlauf öffnen",
                        icon = Icons.Outlined.History,
                        badgeText = if (sessions.isNotEmpty()) sessions.size.toString() else null,
                        onClick = { showHistorySheet = true }
                    )
                )
                add(
                    com.example.ui.components.RightSidebarItem(
                        id = "ai_api_key",
                        label = "DeepSeek API-Key",
                        icon = Icons.Outlined.History,
                        onClick = { showApiKeyDialog = true }
                    )
                )
                if (messages.isNotEmpty()) {
                    add(
                        com.example.ui.components.RightSidebarItem(
                            id = "ai_save_chat",
                            label = "Gesamten Chat speichern",
                            icon = Icons.Outlined.History,
                            onClick = { pendingSavePayload = buildWholeChatPayload() }
                        )
                    )
                }
            }
        )
    )
    androidx.compose.runtime.LaunchedEffect(aiRightSidebarController, aiSidebarSpec) {
        aiRightSidebarController?.publish(aiSidebarSpec)
    }
    androidx.compose.runtime.DisposableEffect(aiRightSidebarController) {
        onDispose {
            if (aiRightSidebarController?.spec?.title == "Bibellehrer") {
                aiRightSidebarController.publish(null)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(bottomSystemAndImeInsets)
    ) {
        // Standalone Page Header + Unified Action Bar
        val modelLabel = if (normalizeDeepSeekModel(settings.model) == DEEPSEEK_MODEL_PRO) "V4 Pro" else "V4.1 Flash"
        val thinkingSuffix = if (settings.thinkingEnabled) " · Thinking" else ""
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SanctuaryPageHeader(
                title = activeSession?.title ?: "KI-Bibellehrer",
                maxLines = 1
            )
            SanctuaryUnifiedActionBar(scrollableCenter = true) {
                // Group 1: Active Persona & Model
                SanctuaryGlassPill(containerColor = palette.surfaceFloating) {
                    SanctuaryPillTabItem(
                        label = "${activePreset.shortLabel} · $modelLabel$thinkingSuffix",
                        icon = Icons.Outlined.Psychology,
                        selected = true,
                        onClick = {
                            openPromptSheetInCreateMode = false
                            showPromptSheet = true
                        }
                    )
                }

                // Group 2: Session & Chat Actions
                SanctuaryGlassPill(containerColor = palette.surface) {
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.PersonAddAlt,
                        contentDescription = "Neuer KI-Lehrer",
                        onClick = {
                            openPromptSheetInCreateMode = true
                            showPromptSheet = true
                        },
                        size = 34.dp,
                        iconSize = 17.dp,
                        standalone = false,
                        modifier = Modifier.testTag("ai_new_teacher_header_button")
                    )
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.History,
                        contentDescription = "Chatverlauf",
                        onClick = { showHistorySheet = true },
                        size = 34.dp,
                        iconSize = 17.dp,
                        standalone = false,
                        modifier = Modifier.testTag("ai_history_button")
                    )
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.Tune,
                        contentDescription = "System-Prompt & Modell",
                        onClick = {
                            openPromptSheetInCreateMode = false
                            showPromptSheet = true
                        },
                        size = 34.dp,
                        iconSize = 17.dp,
                        standalone = false,
                        modifier = Modifier.testTag("ai_prompt_settings_button")
                    )
                    if (messages.any { it.role == "assistant" } && !isStreaming) {
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.DriveFileMove,
                            contentDescription = "Gesamten Chat in Eintrag speichern",
                            onClick = { pendingSavePayload = buildWholeChatPayload() },
                            tint = palette.accent,
                            size = 34.dp,
                            iconSize = 17.dp,
                            standalone = false,
                            modifier = Modifier.testTag("ai_export_chat_button")
                        )
                    }
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.AddComment,
                        contentDescription = "Neuer Chat",
                        onClick = onNewChat,
                        size = 34.dp,
                        iconSize = 17.dp,
                        standalone = false,
                        modifier = Modifier.testTag("ai_new_chat_button")
                    )
                }
            }
        }

        // Notice if DEEPSEEK_API_KEY is not yet configured in AI Studio Secrets
        if (!isApiKeyConfigured) {
            Surface(
                shape = RoundedCornerShape(11.dp),
                color = palette.accent.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("ai_missing_key_notice")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Outlined.Key,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "DeepSeek API-Key fehlt",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = palette.text,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        }

        // Error banner if last request failed
        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
            errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = palette.danger.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.danger),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Main Chat / Welcome Area
        if (messages.isEmpty() && !isStreaming) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SanctuaryCard(containerColor = palette.surface) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.ctaBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        tint = palette.ctaText,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        "KI-Bibellehrer",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            color = palette.text,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        "KI-Bibellehrer",
                                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact Preset & Custom Teacher Selector Dropdown
                item {
                    val allPresets = remember(settings.customTeachers) { settings.allPresets() }
                    SanctuaryDropdown(
                        label = "KI-Lehrer & Modus (System-Prompt)",
                        selected = settings.presetId,
                        options = allPresets.map { preset ->
                            val custom = settings.customTeacherById(preset.id)
                            SanctuaryDropdownOption(
                                value = preset.id,
                                label = if (custom != null) "${custom.name} (.${custom.fileFormat.ext})" else preset.title,
                                dotColor = if (preset.isCustom) palette.accent else null
                            )
                        },
                        onSelect = onSelectPreset,
                        actionLabel = "Neuer KI-Lehrer",
                        onActionClick = {
                            openPromptSheetInCreateMode = true
                            showPromptSheet = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Quick Study Starters
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Schnellstart fürs Bibelstudium",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = palette.text,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        AiBiblePresets.quickStarters.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { starter ->
                                    Surface(
                                        onClick = { onSendMessage(starter.promptTemplate) },
                                        shape = RoundedCornerShape(11.dp),
                                        color = palette.surface,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("ai_starter_${starter.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Outlined.MenuBook,
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                starter.title,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    color = palette.text,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                starter.subtitle,
                                                style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Recent Chats shortcut if history exists
                if (sessions.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Zuletzt studiert",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            sessions.take(3).forEach { s ->
                                Surface(
                                    onClick = { onSelectSession(s.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.History,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Text(
                                            s.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = palette.text,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(messages, key = { _, m -> m.id }) { idx, msg ->
                    val isLastAssistant = idx == messages.lastIndex && msg.role == "assistant" && !isStreaming
                    val precedingQuestion = if (msg.role == "assistant" && idx > 0 && messages[idx - 1].role == "user") {
                        messages[idx - 1].content
                    } else null

                    if (msg.role == "user") {
                        UserChatBubble(content = msg.content)
                    } else {
                        AssistantChatBubble(
                            message = msg,
                            people = people,
                            isLatest = isLastAssistant,
                            onSaveToEntry = {
                                val firstHeading = msg.content.lines()
                                    .firstOrNull { it.trim().startsWith("#") }
                                    ?.trim()?.trimStart('#', ' ')
                                val titleSuggestion = firstHeading?.take(64)
                                    ?: precedingQuestion?.trim()?.take(64)
                                    ?: activeSession?.title
                                    ?: "Bibelstudium"
                                pendingSavePayload = AiSavePayload(
                                    messageId = msg.id,
                                    suggestedTitle = titleSuggestion,
                                    questionText = precedingQuestion,
                                    answerMarkdown = msg.content,
                                    isWholeChat = false
                                )
                            },
                            onOpenSavedEntry = { entryId -> onOpenSavedEntry(entryId) },
                            onCopy = { onCopyText(msg.content) },
                            onRegenerate = onRegenerateLast,
                            onFollowUp = { prompt -> onSendMessage(prompt) },
                            onVerseClick = onVerseClick,
                            onPersonClick = onPersonClick
                        )
                    }
                }

                if (isStreaming) {
                    item(key = "streaming_bubble") {
                        StreamingAssistantBubble(
                            content = streamingContent,
                            reasoning = streamingReasoning,
                            people = people,
                            onVerseClick = onVerseClick,
                            onPersonClick = onPersonClick
                        )
                    }
                }
            }
        }

        // Tonal Paperism Composer Bar (sits flush above keyboard when IME is open, or above floating dock when closed)
        val canSend = inputText.isNotBlank() && !isStreaming
        val submitCurrentInput: () -> Unit = {
            if (canSend) {
                val toSend = inputText.trim()
                inputText = ""
                onSendMessage(toSend)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = animatedBottomGap)
        ) {
            Surface(
                color = palette.surfaceFloating,
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(start = 16.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .padding(vertical = 9.dp)
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                "Biblische Frage, Vers oder Thema eingeben…",
                                style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.text),
                            cursorBrush = SolidColor(palette.accent),
                            maxLines = 5,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = { submitCurrentInput() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isInputFocused = it.isFocused }
                                .testTag("ai_chat_input")
                        )
                    }

                    if (isStreaming) {
                        Surface(
                            onClick = onStopStreaming,
                            shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius),
                            color = palette.danger,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(SanctuaryControlTokens.ControlHeight)
                                .testTag("ai_stop_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.Stop,
                                    contentDescription = "Antwort stoppen",
                                    tint = palette.ctaText,
                                    modifier = Modifier.size(SanctuaryControlTokens.StandaloneIconSize)
                                )
                            }
                        }
                    } else {
                        val sendBg by animateColorAsState(
                            targetValue = if (canSend) palette.ctaBg else palette.surface,
                            animationSpec = ExpressiveMotion.fastEffects(),
                            label = "aiSendBg"
                        )
                        val sendFg by animateColorAsState(
                            targetValue = if (canSend) palette.ctaText else palette.muted,
                            animationSpec = ExpressiveMotion.fastEffects(),
                            label = "aiSendFg"
                        )
                        Surface(
                            onClick = submitCurrentInput,
                            enabled = canSend,
                            shape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius),
                            color = sendBg,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(SanctuaryControlTokens.ControlHeight)
                                .testTag("ai_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Send,
                                    contentDescription = "Senden",
                                    tint = sendFg,
                                    modifier = Modifier.size(SanctuaryControlTokens.StandaloneIconSize)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPromptSheet) {
        AiSystemPromptSheet(
            settings = settings,
            initialCreateMode = openPromptSheetInCreateMode,
            onSaveSettings = onSaveSettings,
            onSaveCustomTeacher = onSaveCustomTeacher,
            onDeleteCustomTeacher = onDeleteCustomTeacher,
            onExportCustomTeacher = onExportCustomTeacher,
            onImportCustomTeacher = onImportCustomTeacher,
            onDismiss = {
                showPromptSheet = false
                openPromptSheetInCreateMode = false
            }
        )
    }

    if (showApiKeyDialog) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        var keyDraft by remember { mutableStateOf(com.example.ai.DeepSeekKeyStore.get(ctx)) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showApiKeyDialog = false },
            title = { Text("DeepSeek API-Key") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    placeholder = { Text("sk-...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        com.example.ai.DeepSeekKeyStore.set(ctx, keyDraft)
                        showApiKeyDialog = false
                    }
                ) { Text("Speichern") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showApiKeyDialog = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }

    if (showHistorySheet) {
        AiChatHistorySheet(
            sessions = sessions,
            activeSessionId = activeSession?.id,
            settings = settings,
            onSelectSession = onSelectSession,
            onNewChat = onNewChat,
            onTogglePin = onTogglePinSession,
            onRenameSession = onRenameSession,
            onDeleteSession = onDeleteSession,
            onDismiss = { showHistorySheet = false }
        )
    }

    pendingSavePayload?.let { payload ->
        SaveAiAnswerToEntrySheet(
            payload = payload,
            entries = allEntries,
            collections = collections,
            onCreateNewEntry = { title, domain, colId, includeQ, openAfter ->
                onCreateEntryFromAi(payload, title, domain, colId, includeQ, openAfter)
            },
            onAppendToExistingEntry = { target, secTitle, includeQ, openAfter ->
                onAppendToEntryFromAi(payload, target, secTitle, includeQ, openAfter)
            },
            onCreateCollection = onCreateCollection,
            onDismiss = { pendingSavePayload = null }
        )
    }
}

@Composable
private fun UserChatBubble(content: String) {
    val palette = LocalSanctuaryColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp, 12.dp, 4.dp, 12.dp),
            color = palette.navActiveBg,
            modifier = Modifier.fillMaxWidth(0.86f)
        ) {
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = palette.text,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun AssistantChatBubble(
    message: AiChatMessage,
    people: List<PersonItem>,
    isLatest: Boolean,
    onSaveToEntry: () -> Unit,
    onOpenSavedEntry: (String) -> Unit,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onFollowUp: (String) -> Unit,
    onVerseClick: (BibleRef) -> Unit,
    onPersonClick: (PersonItem) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    var showReasoning by remember(message.id) { mutableStateOf(false) }

    SanctuaryCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Optional collapsible DeepSeek R1 Reasoning block
            if (message.reasoning.isNotBlank()) {
                Surface(
                    onClick = { showReasoning = !showReasoning },
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surfaceFloating
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Gedankengang (Thinking-Modus)",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = palette.accent,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Icon(
                                if (showReasoning) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = "Gedankengang umschalten",
                                tint = palette.muted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        AnimatedVisibility(visible = showReasoning) {
                            Text(
                                text = message.reasoning,
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }

            // Full Sanctuary Markdown Rendering with clickable Bible verses!
            SanctuaryMarkdownContent(
                markdown = message.content,
                scopeBook = null,
                people = people,
                domain = DomainType.BIBELNOTIZ,
                onVerseClick = onVerseClick,
                onPersonClick = onPersonClick
            )

            // Icon-first Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onSaveToEntry,
                        shape = RoundedCornerShape(8.dp),
                        color = palette.navActiveBg,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_move_to_entry_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Outlined.DriveFileMove,
                                contentDescription = "In Eintrag übernehmen",
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "In Eintrag",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = palette.accent,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }

                    if (message.savedEntryId != null) {
                        Surface(
                            onClick = { onOpenSavedEntry(message.savedEntryId) },
                            shape = RoundedCornerShape(8.dp),
                            color = palette.success.copy(alpha = 0.14f),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = "Gespeicherten Eintrag öffnen",
                                    tint = palette.success,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    "Gespeichert",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = palette.success,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCopy) {
                        Icon(
                            Icons.Outlined.ContentCopy,
                            contentDescription = "Antwort kopieren",
                            tint = palette.muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (isLatest) {
                        IconButton(onClick = onRegenerate) {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = "Neu generieren",
                                tint = palette.muted,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // 1-Tap Study Deepening Follow-Up Chips on latest reply
            if (isLatest) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "Vertiefen" to "Bitte vertiefe diesen Gedanken noch weiter mit historischem und theologischem Hintergrund.",
                        "Parallelstellen" to "Welche wichtigen Parallelstellen aus Altem und Neuem Testament gehören noch dazu?",
                        "Anwendung" to "Gib mir 3 konkrete Fragen zur persönlichen Reflexion und Anwendung für den Alltag.",
                        "Als Gebet" to "Formuliere dazu bitte ein kurzes, biblisches Gebet."
                    ).forEach { (chipLabel, followUpPrompt) ->
                        Surface(
                            onClick = { onFollowUp(followUpPrompt) },
                            shape = RoundedCornerShape(8.dp),
                            color = palette.surfaceFloating,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(
    content: String,
    reasoning: String,
    people: List<PersonItem>,
    onVerseClick: (BibleRef) -> Unit,
    onPersonClick: (PersonItem) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    SanctuaryCard(containerColor = palette.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 2.dp,
                    color = palette.accent
                )
                Text(
                    text = if (content.isBlank() && reasoning.isNotBlank()) "Bibellehrer denkt nach…"
                    else if (content.isBlank()) "Verbinde mit DeepSeek…"
                    else "Bibellehrer schreibt…",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = palette.accent,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            if (reasoning.isNotBlank() && content.isBlank()) {
                Text(
                    text = reasoning.takeLast(400),
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                )
            }
            if (content.isNotBlank()) {
                SanctuaryMarkdownContent(
                    markdown = content,
                    scopeBook = null,
                    people = people,
                    domain = DomainType.BIBELNOTIZ,
                    onVerseClick = onVerseClick,
                    onPersonClick = onPersonClick
                )
            }
        }
    }
}
