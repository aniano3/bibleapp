package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CollectionItem
import com.example.data.JournalEntry
import com.example.ui.theme.CollectionColorSwatches
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.parseHexColor

private val EBOOK_FOLDER_TYPES = listOf(
    "Theologie" to Icons.Outlined.LocalLibrary,
    "Studium" to Icons.Outlined.School,
    "Autor" to Icons.Outlined.Person,
    "Thema" to Icons.Outlined.FolderSpecial,
    "Kommentar" to Icons.Outlined.MenuBook,
    "Andacht" to Icons.Outlined.Spa
)

fun ebookFolderIcon(description: String, name: String = ""): ImageVector {
    val probe = "${description.trim()} ${name.trim()}".lowercase()
    return when {
        probe.contains("autor") || probe.contains("verfasser") || probe.contains("biografi") -> Icons.Outlined.Person
        probe.contains("studium") || probe.contains("bibelstud") || probe.contains("exegese") -> Icons.Outlined.School
        probe.contains("theolog") || probe.contains("dogma") || probe.contains("lehre") -> Icons.Outlined.LocalLibrary
        probe.contains("kommentar") || probe.contains("ausleg") -> Icons.Outlined.MenuBook
        probe.contains("andacht") || probe.contains("gebet") || probe.contains("geistlich") -> Icons.Outlined.Spa
        else -> Icons.Outlined.Folder
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EbookFolderEditDialog(
    initial: CollectionItem?,
    onSave: (CollectionItem) -> Unit,
    onDelete: ((CollectionItem) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current

    val initialCategory = remember(initial?.description) {
        val desc = initial?.description?.trim().orEmpty()
        EBOOK_FOLDER_TYPES.firstOrNull { (label, _) ->
            desc.equals(label, ignoreCase = true) || desc.startsWith("$label ·", ignoreCase = true)
        }?.first ?: ""
    }
    val initialNote = remember(initial?.description, initialCategory) {
        val desc = initial?.description?.trim().orEmpty()
        if (initialCategory.isNotEmpty()) {
            desc.removePrefix(initialCategory).trim().removePrefix("·").trim()
        } else desc
    }

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initialCategory) }
    var note by remember { mutableStateOf(initialNote) }
    var color by remember {
        mutableStateOf(
            initial?.color?.ifBlank { CollectionColorSwatches.first() } ?: CollectionColorSwatches.first()
        )
    }

    val dialogShape = RoundedCornerShape(14.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(dialogShape)
                .background(palette.surface)
                .border(1.dp, palette.border, dialogShape)
                .testTag("ebook_folder_edit_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initial == null) "Neuer eBook-Ordner" else "Ordner bearbeiten",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = LoraFontFamily,
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (initial != null && onDelete != null) {
                            SanctuaryGlassIconButton(
                                icon = Icons.Outlined.DeleteOutline,
                                contentDescription = "Ordner löschen",
                                onClick = {
                                    onDelete(initial)
                                    onDismiss()
                                },
                                tint = palette.danger,
                                size = 34.dp,
                                iconSize = 17.dp
                            )
                        }
                        SanctuaryGlassIconButton(
                            icon = Icons.Outlined.Close,
                            contentDescription = "Schließen",
                            onClick = onDismiss,
                            size = 34.dp,
                            iconSize = 17.dp
                        )
                    }
                }

                // Category / Folder Kind quick chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Kategorie",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.muted,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EBOOK_FOLDER_TYPES.forEach { (label, icon) ->
                            val selected = category.equals(label, ignoreCase = true)
                            val pillShape = RoundedCornerShape(8.dp)
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(pillShape)
                                    .background(
                                        if (selected) palette.navActiveBg
                                        else palette.surfaceFloating
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) palette.accent.copy(alpha = 0.35f) else palette.border,
                                        pillShape
                                    )
                                    .clickable {
                                        category = if (selected) "" else label
                                        if (name.isBlank() && !selected && label != "Autor") {
                                            name = label
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) palette.accent else palette.muted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (selected) palette.accent else palette.text,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }
                }

                SanctuaryCompactInput(
                    value = name,
                    onValueChange = { name = it },
                    inlineLabel = "Name:",
                    placeholder = if (category == "Autor") "z. B. C. H. Spurgeon" else "z. B. Theologie, Bibelstudium…",
                    dotColor = parseHexColor(color, palette.accent),
                    testTag = "ebook_folder_name_input"
                )

                SanctuaryCompactInput(
                    value = note,
                    onValueChange = { note = it },
                    inlineLabel = "Notiz:",
                    placeholder = "Optionale Beschreibung",
                    testTag = "ebook_folder_note_input"
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Farbpunkt",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.muted,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CollectionColorSwatches.forEach { hex ->
                            val active = color.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(parseHexColor(hex))
                                    .clickable { color = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Icon(
                                        Icons.Outlined.Check,
                                        contentDescription = "Gewählt",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Abbrechen", color = palette.muted)
                    }
                    Spacer(Modifier.width(6.dp))
                    val canSave = name.isNotBlank()
                    val saveShape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(saveShape)
                            .background(
                                if (canSave) palette.ctaBg else palette.surfaceFloating
                            )
                            .clickable(enabled = canSave) {
                                val combinedDesc = listOf(category.trim(), note.trim())
                                    .filter { it.isNotEmpty() }
                                    .joinToString(" · ")
                                onSave(
                                    CollectionItem(
                                        id = initial?.id ?: "ebook-col-${System.currentTimeMillis()}",
                                        name = name.trim(),
                                        kind = "ebook",
                                        color = color,
                                        description = combinedDesc
                                    )
                                )
                                onDismiss()
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .testTag("ebook_folder_save_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = null,
                            tint = if (canSave) palette.ctaText else palette.muted.copy(alpha = 0.45f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Speichern",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (canSave) palette.ctaText else palette.muted.copy(alpha = 0.45f),
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EbookOrganizeDialog(
    entry: JournalEntry,
    ebookFolders: List<CollectionItem>,
    existingAuthors: List<String>,
    onSave: (collectionId: String?, author: String) -> Unit,
    onCreateFolder: (CollectionItem) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current

    var selectedFolderId by remember(entry.id) { mutableStateOf(entry.collectionId) }
    var author by remember(entry.id) { mutableStateOf(entry.subtitle) }
    var showCreateFolder by remember { mutableStateOf(false) }

    val dialogShape = RoundedCornerShape(14.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(dialogShape)
                .background(palette.surface)
                .border(1.dp, palette.border, dialogShape)
                .testTag("ebook_organize_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "eBook einordnen",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = LoraFontFamily,
                                color = palette.text,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Text(
                            text = entry.title.ifBlank { "Ohne Titel" },
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.Close,
                        contentDescription = "Schließen",
                        onClick = onDismiss,
                        size = 34.dp,
                        iconSize = 17.dp
                    )
                }

                // Inline Author Input
                SanctuaryCompactInput(
                    value = author,
                    onValueChange = { author = it },
                    inlineLabel = "Autor:",
                    placeholder = "Verfasser eintragen…",
                    leadingIcon = Icons.Outlined.Person,
                    clearable = true,
                    testTag = "ebook_organize_author_input"
                )

                // Existing author quick picks
                val suggestedAuthors = remember(existingAuthors, author) {
                    existingAuthors.filter { it.isNotBlank() && !it.equals(author.trim(), ignoreCase = true) }.take(8)
                }
                if (suggestedAuthors.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suggestedAuthors.forEach { a ->
                            val chipShape = RoundedCornerShape(8.dp)
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(chipShape)
                                    .background(palette.surfaceFloating)
                                    .border(1.dp, palette.border, chipShape)
                                    .clickable { author = a }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = palette.muted,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = a,
                                    style = MaterialTheme.typography.labelSmall.copy(color = palette.text),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Folder Selection Header + New Folder button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ORDNER",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.muted,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showCreateFolder = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Neuer Ordner",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.accent,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 230.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EbookFolderChoiceRow(
                        name = "Ohne Ordner",
                        subtitle = "Direkt in der Hauptbibliothek",
                        dotColor = palette.muted,
                        icon = Icons.Outlined.FolderOff,
                        selected = selectedFolderId.isNullOrBlank(),
                        onClick = { selectedFolderId = null }
                    )
                    ebookFolders.forEach { folder ->
                        EbookFolderChoiceRow(
                            name = folder.name,
                            subtitle = folder.description,
                            dotColor = parseHexColor(folder.color, palette.accent),
                            icon = ebookFolderIcon(folder.description, folder.name),
                            selected = selectedFolderId == folder.id,
                            onClick = { selectedFolderId = folder.id }
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Abbrechen", color = palette.muted)
                    }
                    Spacer(Modifier.width(6.dp))
                    val saveShape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(saveShape)
                            .background(palette.ctaBg)
                            .clickable {
                                onSave(selectedFolderId, author.trim())
                                onDismiss()
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .testTag("ebook_organize_save_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = null,
                            tint = palette.ctaText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Übernehmen",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = palette.ctaText,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }

    if (showCreateFolder) {
        EbookFolderEditDialog(
            initial = null,
            onSave = { created ->
                onCreateFolder(created)
                selectedFolderId = created.id
            },
            onDismiss = { showCreateFolder = false }
        )
    }
}

@Composable
private fun EbookFolderChoiceRow(
    name: String,
    subtitle: String,
    dotColor: Color,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val rowShape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(
                if (selected) palette.navActiveBg
                else palette.surfaceFloating
            )
            .border(
                1.dp,
                if (selected) palette.accent.copy(alpha = 0.35f) else palette.border,
                rowShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) palette.accent else palette.muted,
            modifier = Modifier.size(17.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = palette.text,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "Gewählt",
                tint = palette.accent,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}
